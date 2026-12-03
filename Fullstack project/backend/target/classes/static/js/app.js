(() => {
    const state = {
        user: null,
        profile: null,
        events: [],
        selectedEventId: null,
        matches: [],
        activeMatch: null,
        activeSubscription: null,
        teams: [],
        invitations: [],
        stomp: new TeamUpStompClient(),
        deck: null
    };

    const $ = (id) => document.getElementById(id);

    function esc(val) {
        return String(val ?? '')
            .replaceAll('&', '&amp;')
            .replaceAll('<', '&lt;')
            .replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;');
    }

    function toast(message, type = 'info') {
        const el = document.createElement('div');
        el.className = `toast ${type}`;
        el.textContent = message;
        $('toast-container').appendChild(el);
        setTimeout(() => el.remove(), 4200);
    }

    function switchTab(tabName) {
        document.querySelectorAll('.nav-btn').forEach(btn => {
            btn.classList.toggle('active', btn.dataset.tab === tabName);
        });
        document.querySelectorAll('.tab-panel').forEach(panel => {
            panel.classList.toggle('hidden', panel.id !== `tab-${tabName}`);
        });
        if (tabName === 'matches') loadMatches();
        if (tabName === 'teams') loadTeamsAndInvitations();
        if (tabName === 'profile') loadProfileAndBlocks();
        if (tabName === 'admin') loadAdminData();
    }

    async function bootstrapSession() {
        const token = Api.getToken();
        if (!token) {
            showAuth();
            return;
        }
        try {
            const [user, profile] = await Promise.all([
                Api.get('/api/auth/me'),
                Api.get('/api/profiles/me')
            ]);
            state.user = user;
            state.profile = profile;
            showWorkspace();
            connectWebSocket(token);
            await Promise.all([loadEvents(), loadMatches(), loadTeamsAndInvitations()]);
        } catch {
            Api.setToken(null);
            showAuth();
        }
    }

    function showAuth() {
        state.stomp.disconnect();
        $('auth-view').classList.remove('hidden');
        $('workspace-view').classList.add('hidden');
        $('main-nav').classList.add('hidden');
        $('user-pill').classList.add('hidden');
    }

    function showWorkspace() {
        $('auth-view').classList.add('hidden');
        $('workspace-view').classList.remove('hidden');
        $('main-nav').classList.remove('hidden');
        $('user-pill').classList.remove('hidden');

        $('header-user-name').textContent = state.profile?.fullName || state.user.email;
        $('header-user-role').textContent = state.user.role;
        $('admin-nav-btn').classList.toggle('hidden', state.user.role !== 'ADMIN');
    }

    function connectWebSocket(token) {
        state.stomp.onStatusChange = (online) => {
            const badge = $('ws-status');
            badge.textContent = online ? 'STOMP Live' : 'STOMP Offline';
            badge.className = `ws-badge ${online ? 'online' : 'offline'}`;
        };
        state.stomp.connect(token).catch(() => {
            // REST fallback remains operational if WS fails
        });
    }

    // ==================== EVENTS & CANDIDATES ====================
    async function loadEvents() {
        state.events = await Api.get('/api/events');
        const selects = ['discover-event-select', 'team-event-select', 'teams-filter-event'];
        for (const id of selects) {
            const sel = $(id);
            sel.innerHTML = state.events.map(e =>
                `<option value="${e.id}">${esc(e.title)} (${e.participantCount} builders${e.joined ? ' · Joined' : ''})</option>`
            ).join('');
        }
        if (state.events.length > 0) {
            if (!state.selectedEventId) {
                const joined = state.events.find(e => e.joined);
                state.selectedEventId = (joined || state.events[0]).id;
            }
            $('discover-event-select').value = state.selectedEventId;
            $('team-event-select').value = state.selectedEventId;
            $('teams-filter-event').value = state.selectedEventId;
            await loadCandidates();
        }
    }

    async function loadCandidates() {
        const eventId = Number($('discover-event-select').value);
        if (!eventId) return;
        state.selectedEventId = eventId;
        const candidates = await Api.get(`/api/events/${eventId}/candidates`);
        state.deck.setCandidates(candidates);
    }

    function renderExplanationSidebar(candidate) {
        const panel = $('explanation-panel');
        if (!candidate) {
            panel.innerHTML = '<p class="muted">No active candidate card selected.</p>';
            return;
        }
        const b = candidate.breakdown;
        panel.innerHTML = `
            <div class="breakdown-row">
                <strong>Match Score: ${candidate.matchScore}%</strong>
                <p class="muted" style="margin-top:4px;">${esc(candidate.explanation)}</p>
            </div>
            <div class="breakdown-row">
                <strong>Complementary Skills (${b.complementarySkills.length})</strong>
                <div class="chips">${b.complementarySkills.map(s => `<span class="chip comp">+ ${esc(s)}</span>`).join('') || '<span class="muted">None new</span>'}</div>
            </div>
            <div class="breakdown-row">
                <strong>Shared Skills (${b.sharedSkills.length})</strong>
                <div class="chips">${b.sharedSkills.map(s => `<span class="chip shared">${esc(s)}</span>`).join('') || '<span class="muted">No overlap</span>'}</div>
            </div>
            <div class="breakdown-row"><strong>Role Synergy:</strong> ${esc(b.roleSynergy)}</div>
            <div class="breakdown-row"><strong>Availability:</strong> ${esc(b.availabilityOverlap)}</div>
            <div class="breakdown-row"><strong>Mode:</strong> ${esc(b.modeCompatibility)}</div>
        `;
    }

    async function handleSwipe(candidate, direction) {
        const res = await Api.post('/api/swipes', {
            eventId: state.selectedEventId,
            targetUserId: candidate.userId,
            direction
        });
        if (res.mutualMatch) {
            toast(`It's a mutual match with ${candidate.fullName}! Open Matches & Chat to connect.`, 'success');
            await loadMatches();
        }
    }

    // ==================== MATCHES & STOMP CHAT ====================
    async function loadMatches() {
        state.matches = await Api.get('/api/matches');
        const badge = $('match-badge');
        badge.textContent = state.matches.length;
        badge.classList.toggle('hidden', state.matches.length === 0);

        const listEl = $('matches-list');
        if (state.matches.length === 0) {
            listEl.innerHTML = '<div style="padding:18px;" class="muted">No mutual matches yet. Swipe right on Discover!</div>';
            return;
        }

        listEl.innerHTML = state.matches.map(m => `
            <button class="match-item ${state.activeMatch?.matchId === m.matchId ? 'active' : ''}" data-match-id="${m.matchId}">
                <strong>${esc(m.partnerName)}</strong> · <span style="color:var(--accent)">${esc(m.partnerPrimaryRole)}</span>
                <small>${esc(m.eventTitle)}</small>
                ${m.lastMessagePreview ? `<small>"${esc(m.lastMessagePreview.slice(0, 48))}"</small>` : '<small>Say hello!</small>'}
            </button>
        `).join('');

        listEl.querySelectorAll('.match-item').forEach(btn => {
            btn.addEventListener('click', () => {
                const match = state.matches.find(x => x.matchId === Number(btn.dataset.matchId));
                if (match) openChat(match);
            });
        });
    }

    async function openChat(match) {
        state.activeMatch = match;
        $('chat-empty').classList.add('hidden');
        $('chat-active').classList.remove('hidden');
        $('chat-partner-name').textContent = match.partnerName;
        $('chat-partner-meta').textContent = `${match.partnerPrimaryRole} · ${match.partnerAvailabilityHours}h/day (${match.partnerTimezone}) · ${match.eventTitle}`;

        document.querySelectorAll('.match-item').forEach(el => {
            el.classList.toggle('active', Number(el.dataset.matchId) === match.matchId);
        });

        const messages = await Api.get(`/api/matches/${match.matchId}/messages`);
        const container = $('chat-messages');
        container.innerHTML = '';
        messages.forEach(appendChatBubble);

        if (state.activeSubscription) {
            state.activeSubscription();
            state.activeSubscription = null;
        }
        if (state.stomp.connected) {
            state.activeSubscription = state.stomp.subscribe(`/topic/matches/${match.matchId}`, (msg) => {
                appendChatBubble(msg);
            });
        }
    }

    function appendChatBubble(msg) {
        const container = $('chat-messages');
        if (container.querySelector(`[data-msg-id="${msg.id}"]`)) return;
        const mine = msg.senderId === state.user.id;
        const div = document.createElement('div');
        div.className = `msg-bubble ${mine ? 'mine' : ''}`;
        div.dataset.msgId = msg.id;
        div.innerHTML = `
            <div class="msg-meta">${esc(msg.senderName)}</div>
            <div>${esc(msg.content)}</div>
        `;
        container.appendChild(div);
        container.scrollTop = container.scrollHeight;
    }

    async function sendChatMessage(text) {
        if (!state.activeMatch) return;
        const matchId = state.activeMatch.matchId;
        if (state.stomp.connected) {
            state.stomp.send(`/app/matches/${matchId}/chat`, { content: text });
        } else {
            const saved = await Api.post(`/api/matches/${matchId}/messages`, { content: text });
            appendChatBubble(saved);
        }
    }

    // ==================== TEAMS & INVITATIONS ====================
    async function loadTeamsAndInvitations() {
        const filterEventId = $('teams-filter-event').value || state.selectedEventId || '';
        const [invitations, teams] = await Promise.all([
            Api.get('/api/invitations/me'),
            Api.get(`/api/teams${filterEventId ? `?eventId=${filterEventId}` : ''}`)
        ]);
        state.invitations = invitations;
        state.teams = teams;

        const pendingCount = invitations.filter(i => i.status === 'PENDING').length;
        const badge = $('invite-badge');
        badge.textContent = pendingCount;
        badge.classList.toggle('hidden', pendingCount === 0);

        renderInvitations();
        renderTeams();
    }

    function renderInvitations() {
        const el = $('my-invitations-list');
        if (state.invitations.length === 0) {
            el.innerHTML = '<p class="muted">No team invitations yet.</p>';
            return;
        }
        el.innerHTML = state.invitations.map(inv => `
            <div class="list-item-card">
                <div>
                    <strong>${esc(inv.teamName)}</strong> (${inv.teamCurrentSize}/${inv.teamMaxSize} slots)
                    <div class="muted">${esc(inv.eventTitle)} · Invited by ${esc(inv.inviterName)}</div>
                    ${inv.message ? `<div style="font-size:0.84rem; margin-top:4px;">"${esc(inv.message)}"</div>` : ''}
                </div>
                <div>
                    ${inv.status === 'PENDING' ? `
                        <button class="btn btn-primary btn-sm" data-accept-inv="${inv.id}">Accept</button>
                        <button class="btn btn-ghost btn-sm" data-decline-inv="${inv.id}">Decline</button>
                    ` : `<span class="chip">${inv.status}</span>`}
                </div>
            </div>
        `).join('');

        el.querySelectorAll('[data-accept-inv]').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    const updated = await Api.post(`/api/invitations/${btn.dataset.acceptInv}/accept`);
                    toast(`Joined team ${updated.name}!`, 'success');
                    await loadTeamsAndInvitations();
                } catch (err) {
                    toast(err.message, 'error');
                }
            });
        });

        el.querySelectorAll('[data-decline-inv]').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await Api.post(`/api/invitations/${btn.dataset.declineInv}/decline`);
                    toast('Invitation declined.');
                    await loadTeamsAndInvitations();
                } catch (err) {
                    toast(err.message, 'error');
                }
            });
        });
    }

    function renderTeams() {
        const el = $('teams-list');
        if (state.teams.length === 0) {
            el.innerHTML = '<p class="muted">No teams created in this event yet.</p>';
            return;
        }
        el.innerHTML = state.teams.map(t => {
            const isCaptain = t.captainId === state.user.id;
            const isMember = t.members.some(m => m.userId === state.user.id);
            const pct = Math.min(100, Math.round((t.currentSize / t.maxSize) * 100));
            const otherMembers = t.members.filter(m => m.userId !== t.captainId);

            return `
                <div class="team-card">
                    <div class="team-card-head">
                        <div>
                            <h4>${esc(t.name)} <span class="chip">${t.currentSize} / ${t.maxSize} members</span></h4>
                            <p class="muted">${esc(t.description || t.eventTitle)} · Captain: <strong>${esc(t.captainName)}</strong></p>
                        </div>
                        <div style="display:flex; gap:8px; flex-wrap:wrap;">
                            ${isMember ? `<button class="btn btn-ghost btn-sm" data-leave-team="${t.id}">Leave Team</button>` : ''}
                        </div>
                    </div>

                    <div class="capacity-bar"><div class="capacity-fill" style="width:${pct}%"></div></div>

                    <div>
                        ${t.members.map(m => `
                            <div class="member-row">
                                <div>
                                    <strong>${esc(m.fullName)}</strong>
                                    <span class="muted"> · ${esc(m.primaryRole)}</span>
                                </div>
                                <span class="chip ${m.roleInTeam === 'CAPTAIN' ? 'comp' : ''}">${m.roleInTeam}</span>
                            </div>
                        `).join('')}
                    </div>

                    ${isCaptain ? `
                        <div style="margin-top:14px; padding-top:12px; border-top:1px solid var(--border); display:grid; gap:10px;">
                            ${t.currentSize < t.maxSize ? `
                                <form class="form-row invite-member-form" data-team-id="${t.id}">
                                    <select name="inviteeId" required>
                                        <option value="">Invite a matched teammate...</option>
                                        ${state.matches.map(m => `<option value="${m.partnerUserId}">${esc(m.partnerName)} (${esc(m.partnerPrimaryRole)})</option>`).join('')}
                                    </select>
                                    <button type="submit" class="btn btn-secondary btn-sm">Send Invitation</button>
                                </form>
                            ` : '<div class="muted">Team is at maximum capacity (${t.maxSize}/${t.maxSize}).</div>'}

                            ${otherMembers.length > 0 ? `
                                <form class="form-row transfer-captain-form" data-team-id="${t.id}">
                                    <select name="newCaptainId" required>
                                        <option value="">Transfer Captaincy to...</option>
                                        ${otherMembers.map(m => `<option value="${m.userId}">${esc(m.fullName)}</option>`).join('')}
                                    </select>
                                    <button type="submit" class="btn btn-ghost btn-sm">Transfer Captain</button>
                                </form>
                            ` : ''}
                        </div>
                    ` : ''}
                </div>
            `;
        }).join('');

        el.querySelectorAll('.invite-member-form').forEach(form => {
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                const inviteeId = Number(form.querySelector('[name="inviteeId"]').value);
                if (!inviteeId) return;
                try {
                    await Api.post(`/api/teams/${form.dataset.teamId}/invitations`, {
                        inviteeId,
                        message: 'Join our hackathon squad!'
                    });
                    toast('Invitation sent!', 'success');
                    await loadTeamsAndInvitations();
                } catch (err) {
                    toast(err.message, 'error');
                }
            });
        });

        el.querySelectorAll('.transfer-captain-form').forEach(form => {
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                const newCaptainId = Number(form.querySelector('[name="newCaptainId"]').value);
                if (!newCaptainId) return;
                try {
                    await Api.post(`/api/teams/${form.dataset.teamId}/transfer-captain`, { newCaptainId });
                    toast('Captaincy transferred!', 'success');
                    await bootstrapSession();
                    switchTab('teams');
                } catch (err) {
                    toast(err.message, 'error');
                }
            });
        });

        el.querySelectorAll('[data-leave-team]').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await Api.del(`/api/teams/${btn.dataset.leaveTeam}/leave`);
                    toast('Left team.');
                    await loadTeamsAndInvitations();
                } catch (err) {
                    toast(err.message, 'error');
                }
            });
        });
    }

    async function runConcurrencyRaceDemo() {
        const logEl = $('concurrency-demo-log');
        logEl.classList.remove('hidden');
        logEl.textContent = 'Logging in Alex & Sofia and preparing concurrent invitation acceptances...\n';

        try {
            const [alexAuth, sofiaAuth] = await Promise.all([
                Api.post('/api/auth/login', { email: 'alex@teamup.dev', password: 'Password123!' }),
                Api.post('/api/auth/login', { email: 'sofia@teamup.dev', password: 'Password123!' })
            ]);
            const [alexInvites, sofiaInvites] = await Promise.all([
                Api.get('/api/invitations/me', alexAuth.token),
                Api.get('/api/invitations/me', sofiaAuth.token)
            ]);
            const invAlex = alexInvites.find(i => i.status === 'PENDING');
            const invSofia = sofiaInvites.find(i => i.status === 'PENDING');

            if (!invAlex || !invSofia) {
                logEl.textContent += 'Pending seeded invitations on ByteForce were already consumed in this session.\nReset DB or create two new pending invites on a 3/4 team to re-run.';
                return;
            }

            logEl.textContent += `Firing POST /api/invitations/${invAlex.id}/accept (Alex) and POST /api/invitations/${invSofia.id}/accept (Sofia) simultaneously via Promise.all...\n`;

            const attempt = async (label, invId, token) => {
                try {
                    const team = await Api.post(`/api/invitations/${invId}/accept`, null, token);
                    return `${label}: HTTP 200 OK -> Joined '${team.name}' (size now ${team.currentSize}/${team.maxSize})`;
                } catch (err) {
                    return `${label}: HTTP ${err.status || 409} CONFLICT -> Rejected cleanly: "${err.message}"`;
                }
            };

            const results = await Promise.all([
                attempt('Alex', invAlex.id, alexAuth.token),
                attempt('Sofia', invSofia.id, sofiaAuth.token)
            ]);

            logEl.textContent += results.join('\n') + '\n';
            const teamAfter = await Api.get(`/api/teams/${invAlex.teamId}`, alexAuth.token);
            logEl.textContent += `Verified Final DB State -> Team '${teamAfter.name}': ${teamAfter.currentSize}/${teamAfter.maxSize} members (never overfilled!).`;
            await loadTeamsAndInvitations();
        } catch (err) {
            logEl.textContent += `Demo error: ${err.message}`;
        }
    }

    // ==================== PROFILE & SAFETY ====================
    async function loadProfileAndBlocks() {
        const [profile, blocks] = await Promise.all([
            Api.get('/api/profiles/me'),
            Api.get('/api/safety/blocks')
        ]);
        state.profile = profile;
        $('prof-name').value = profile.fullName || '';
        $('prof-role').value = profile.primaryRole || 'BACKEND';
        $('prof-headline').value = profile.headline || '';
        $('prof-bio').value = profile.bio || '';
        $('prof-skills').value = (profile.skills || []).join(', ');
        $('prof-hours').value = profile.availabilityHours || 8;
        $('prof-tz').value = profile.timezone || 'UTC+5:30';
        $('prof-exp').value = profile.experienceLevel || 'INTERMEDIATE';
        $('prof-mode').value = profile.preferredMode || 'HYBRID';
        $('prof-github').value = profile.githubUrl || '';
        $('prof-portfolio').value = profile.portfolioUrl || '';

        const blocksEl = $('blocked-users-list');
        if (blocks.length === 0) {
            blocksEl.innerHTML = '<p class="muted">You have not blocked anyone.</p>';
        } else {
            blocksEl.innerHTML = blocks.map(b => `
                <div class="list-item-card">
                    <div>
                        <strong>${esc(b.blockedUserName)}</strong>
                        <div class="muted">${esc(b.reason || 'Blocked by user')}</div>
                    </div>
                    <button class="btn btn-ghost btn-sm" data-unblock="${b.blockedUserId}">Unblock</button>
                </div>
            `).join('');
            blocksEl.querySelectorAll('[data-unblock]').forEach(btn => {
                btn.addEventListener('click', async () => {
                    await Api.del(`/api/safety/blocks/${btn.dataset.unblock}`);
                    toast('User unblocked.');
                    loadProfileAndBlocks();
                });
            });
        }
    }

    async function blockParticipant(userId, name) {
        try {
            await Api.post('/api/safety/blocks', { blockedUserId: userId, reason: 'User initiated block' });
            toast(`Blocked ${name}. They are now hidden from discovery and chat.`);
            if (state.activeMatch?.partnerUserId === userId) {
                state.activeMatch = null;
                $('chat-active').classList.add('hidden');
                $('chat-empty').classList.remove('hidden');
            }
            await Promise.all([loadCandidates(), loadMatches()]);
        } catch (err) {
            toast(err.message, 'error');
        }
    }

    function openReportModal(userId, name, matchId = null) {
        $('report-target-id').value = userId;
        $('report-match-id').value = matchId || '';
        $('report-target-label').textContent = `Reporting ${name}`;
        $('report-description').value = '';
        $('report-modal').classList.remove('hidden');
    }

    // ==================== ADMIN ====================
    async function loadAdminData() {
        if (state.user?.role !== 'ADMIN') return;
        const [stats, reports] = await Promise.all([
            Api.get('/api/admin/stats'),
            Api.get('/api/admin/reports')
        ]);

        $('admin-stats-grid').innerHTML = `
            <div class="stat-card"><strong>${stats.totalUsers}</strong><span>Users</span></div>
            <div class="stat-card"><strong>${stats.totalEvents}</strong><span>Hackathons</span></div>
            <div class="stat-card"><strong>${stats.totalMatches}</strong><span>Mutual Matches</span></div>
            <div class="stat-card"><strong>${stats.totalTeams}</strong><span>Teams</span></div>
            <div class="stat-card"><strong>${stats.openReports}</strong><span>Open Reports</span></div>
        `;

        const el = $('admin-reports-list');
        if (reports.length === 0) {
            el.innerHTML = '<p class="muted">No safety reports submitted.</p>';
            return;
        }
        el.innerHTML = reports.map(r => `
            <div class="list-item-card" style="align-items:flex-start; flex-direction:column;">
                <div style="width:100%; display:flex; justify-content:space-between;">
                    <strong>${esc(r.reportedName)} (${esc(r.category)})</strong>
                    <span class="chip">${r.status}</span>
                </div>
                <div class="muted">Reported by ${esc(r.reporterName)}: "${esc(r.description)}"</div>
                ${r.status === 'OPEN' ? `
                    <div style="display:flex; gap:8px;">
                        <button class="btn btn-secondary btn-sm" data-resolve="${r.id}" data-suspend="false">Resolve</button>
                        <button class="btn btn-danger btn-sm" data-resolve="${r.id}" data-suspend="true">Resolve &amp; Suspend User</button>
                        <button class="btn btn-ghost btn-sm" data-dismiss="${r.id}">Dismiss</button>
                    </div>
                ` : ''}
            </div>
        `).join('');

        el.querySelectorAll('[data-resolve]').forEach(btn => {
            btn.addEventListener('click', async () => {
                await Api.patch(`/api/admin/reports/${btn.dataset.resolve}`, {
                    status: 'RESOLVED',
                    adminNotes: 'Reviewed by admin',
                    suspendReportedUser: btn.dataset.suspend === 'true'
                });
                toast('Report resolved.', 'success');
                loadAdminData();
            });
        });

        el.querySelectorAll('[data-dismiss]').forEach(btn => {
            btn.addEventListener('click', async () => {
                await Api.patch(`/api/admin/reports/${btn.dataset.dismiss}`, {
                    status: 'DISMISSED',
                    adminNotes: 'Dismissed by admin',
                    suspendReportedUser: false
                });
                toast('Report dismissed.');
                loadAdminData();
            });
        });
    }

    // ==================== WIRING ====================
    function initEvents() {
        state.deck = new SwipeDeckController({
            deckEl: $('swipe-deck'),
            onSwipe: handleSwipe,
            onBlock: (c) => blockParticipant(c.userId, c.fullName),
            onReport: (c) => openReportModal(c.userId, c.fullName),
            onActiveChange: renderExplanationSidebar
        });

        document.querySelectorAll('.nav-btn').forEach(btn => {
            btn.addEventListener('click', () => switchTab(btn.dataset.tab));
        });

        $('show-login-tab').addEventListener('click', () => {
            $('show-login-tab').classList.add('active');
            $('show-register-tab').classList.remove('active');
            $('login-form').classList.remove('hidden');
            $('register-form').classList.add('hidden');
        });

        $('show-register-tab').addEventListener('click', () => {
            $('show-register-tab').classList.add('active');
            $('show-login-tab').classList.remove('active');
            $('register-form').classList.remove('hidden');
            $('login-form').classList.add('hidden');
        });

        document.querySelectorAll('.demo-card').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    const res = await Api.post('/api/auth/login', {
                        email: btn.dataset.email,
                        password: 'Password123!'
                    });
                    Api.setToken(res.token);
                    await bootstrapSession();
                    toast(`Signed in as ${res.user.email}`, 'success');
                } catch (err) {
                    toast(err.message, 'error');
                }
            });
        });

        $('login-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const res = await Api.post('/api/auth/login', {
                    email: $('login-email').value,
                    password: $('login-password').value
                });
                Api.setToken(res.token);
                await bootstrapSession();
            } catch (err) {
                toast(err.message, 'error');
            }
        });

        $('register-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const res = await Api.post('/api/auth/register', {
                    fullName: $('reg-name').value,
                    email: $('reg-email').value,
                    password: $('reg-password').value,
                    primaryRole: $('reg-primary-role').value,
                    role: $('reg-role').value
                });
                Api.setToken(res.token);
                await bootstrapSession();
                toast('Account created! Complete your skills on Profile & Safety.', 'success');
            } catch (err) {
                toast(err.message, 'error');
            }
        });

        $('logout-btn').addEventListener('click', () => {
            Api.setToken(null);
            showAuth();
        });

        $('discover-event-select').addEventListener('change', loadCandidates);
        $('refresh-candidates-btn').addEventListener('click', loadCandidates);
        $('join-event-btn').addEventListener('click', async () => {
            const eventId = Number($('discover-event-select').value);
            await Api.post(`/api/events/${eventId}/join`);
            toast('Joined hackathon event!', 'success');
            await loadEvents();
        });

        $('btn-like').addEventListener('click', () => state.deck.triggerSwipe('LIKE'));
        $('btn-pass').addEventListener('click', () => state.deck.triggerSwipe('PASS'));
        $('btn-block').addEventListener('click', () => {
            const c = state.deck.getCurrentCandidate();
            if (c) blockParticipant(c.userId, c.fullName);
        });
        $('btn-report').addEventListener('click', () => {
            const c = state.deck.getCurrentCandidate();
            if (c) openReportModal(c.userId, c.fullName);
        });

        $('chat-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const input = $('chat-input');
            const text = input.value.trim();
            if (!text) return;
            input.value = '';
            try {
                await sendChatMessage(text);
            } catch (err) {
                toast(err.message, 'error');
            }
        });

        $('chat-block-btn').addEventListener('click', () => {
            if (state.activeMatch) {
                blockParticipant(state.activeMatch.partnerUserId, state.activeMatch.partnerName);
            }
        });
        $('chat-report-btn').addEventListener('click', () => {
            if (state.activeMatch) {
                openReportModal(state.activeMatch.partnerUserId, state.activeMatch.partnerName, state.activeMatch.matchId);
            }
        });
        $('chat-invite-btn').addEventListener('click', async () => {
            if (!state.activeMatch) return;
            const myCapTeam = state.teams.find(t => t.captainId === state.user.id && t.eventId === state.activeMatch.eventId);
            if (!myCapTeam) {
                toast('Create a team as Captain in this event first (Teams & Invites tab).', 'error');
                return;
            }
            try {
                await Api.post(`/api/teams/${myCapTeam.id}/invitations`, {
                    inviteeId: state.activeMatch.partnerUserId,
                    message: `Join ${myCapTeam.name}!`
                });
                toast(`Invited ${state.activeMatch.partnerName} to ${myCapTeam.name}!`, 'success');
            } catch (err) {
                toast(err.message, 'error');
            }
        });

        $('teams-filter-event').addEventListener('change', loadTeamsAndInvitations);
        $('create-team-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const created = await Api.post('/api/teams', {
                    eventId: Number($('team-event-select').value),
                    name: $('team-name-input').value,
                    description: $('team-desc-input').value,
                    maxSize: Number($('team-size-input').value)
                });
                toast(`Created team ${created.name} as Captain!`, 'success');
                $('team-name-input').value = '';
                $('team-desc-input').value = '';
                await bootstrapSession();
                switchTab('teams');
            } catch (err) {
                toast(err.message, 'error');
            }
        });

        $('run-concurrency-demo-btn').addEventListener('click', runConcurrencyRaceDemo);

        $('profile-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const skills = $('prof-skills').value.split(',').map(s => s.trim()).filter(Boolean);
            try {
                const updated = await Api.put('/api/profiles/me', {
                    fullName: $('prof-name').value,
                    primaryRole: $('prof-role').value,
                    headline: $('prof-headline').value,
                    bio: $('prof-bio').value,
                    skills,
                    availabilityHours: Number($('prof-hours').value),
                    timezone: $('prof-tz').value,
                    experienceLevel: $('prof-exp').value,
                    preferredMode: $('prof-mode').value,
                    githubUrl: $('prof-github').value || null,
                    portfolioUrl: $('prof-portfolio').value || null
                });
                state.profile = updated;
                $('header-user-name').textContent = updated.fullName;
                toast('Profile updated!', 'success');
            } catch (err) {
                toast(err.message, 'error');
            }
        });

        $('report-cancel-btn').addEventListener('click', () => $('report-modal').classList.add('hidden'));
        $('report-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await Api.post('/api/safety/reports', {
                    reportedUserId: Number($('report-target-id').value),
                    matchId: $('report-match-id').value ? Number($('report-match-id').value) : null,
                    category: $('report-category').value,
                    description: $('report-description').value
                });
                $('report-modal').classList.add('hidden');
                toast('Report submitted for admin review.', 'success');
            } catch (err) {
                toast(err.message, 'error');
            }
        });

        $('admin-event-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await Api.post('/api/admin/events', {
                    title: $('ev-title').value,
                    theme: $('ev-theme').value,
                    location: $('ev-location').value,
                    startDate: $('ev-start').value,
                    endDate: $('ev-end').value,
                    maxTeamSize: Number($('ev-max-size').value),
                    description: $('ev-desc').value
                });
                toast('Hackathon event published!', 'success');
                e.target.reset();
                await Promise.all([loadEvents(), loadAdminData()]);
            } catch (err) {
                toast(err.message, 'error');
            }
        });
    }

    initEvents();
    bootstrapSession();
})();

