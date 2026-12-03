/**
 * Renders the candidate swipe deck and handles Touch, Mouse drag/click, and Keyboard swipes.
 */
class SwipeDeckController {
    constructor({ deckEl, onSwipe, onBlock, onReport, onActiveChange }) {
        this.deckEl = deckEl;
        this.onSwipe = onSwipe;
        this.onBlock = onBlock;
        this.onReport = onReport;
        this.onActiveChange = onActiveChange;
        this.candidates = [];
        this.currentIndex = 0;
        this.isSwiping = false;

        this._bindKeyboard();
    }

    setCandidates(list) {
        this.candidates = list || [];
        this.currentIndex = 0;
        this.render();
    }

    getCurrentCandidate() {
        return this.candidates[this.currentIndex] || null;
    }

    render() {
        this.deckEl.innerHTML = '';
        const current = this.getCurrentCandidate();
        this.onActiveChange?.(current);

        if (!current) {
            this.deckEl.innerHTML = `
                <div class="candidate-card" style="cursor:default; justify-content:center; text-align:center; gap:12px;">
                    <h3>No more candidates right now</h3>
                    <p class="muted">You have reviewed every eligible participant in this event, or switch events above.</p>
                </div>
            `;
            return;
        }

        // Render next card underneath for depth, then current card on top
        const next = this.candidates[this.currentIndex + 1];
        if (next) {
            const under = this._buildCard(next, false);
            under.style.transform = 'scale(0.96) translateY(10px)';
            under.style.opacity = '0.6';
            under.style.pointerEvents = 'none';
            this.deckEl.appendChild(under);
        }

        const topCard = this._buildCard(current, true);
        this.deckEl.appendChild(topCard);
    }

    async triggerSwipe(direction) {
        if (this.isSwiping) return;
        const candidate = this.getCurrentCandidate();
        const topCard = this.deckEl.querySelector('.candidate-card.active-card');
        if (!candidate || !topCard) return;

        this.isSwiping = true;
        const xOffset = direction === 'LIKE' ? 420 : -420;
        const rot = direction === 'LIKE' ? 18 : -18;
        topCard.style.transform = `translateX(${xOffset}px) rotate(${rot}deg)`;
        topCard.style.opacity = '0';

        try {
            await this.onSwipe(candidate, direction);
            this.currentIndex++;
            setTimeout(() => {
                this.isSwiping = false;
                this.render();
            }, 220);
        } catch (err) {
            topCard.style.transform = '';
            topCard.style.opacity = '1';
            this.isSwiping = false;
            throw err;
        }
    }

    _buildCard(c, interactive) {
        const card = document.createElement('div');
        card.className = `candidate-card${interactive ? ' active-card' : ''}`;

        const compChips = (c.breakdown?.complementarySkills || [])
            .map(s => `<span class="chip comp">+ ${this._esc(s)}</span>`).join('');
        const sharedChips = (c.breakdown?.sharedSkills || [])
            .map(s => `<span class="chip shared">${this._esc(s)}</span>`).join('');

        card.innerHTML = `
            <div class="swipe-stamp like">LIKE</div>
            <div class="swipe-stamp pass">PASS</div>
            <div>
                <div class="card-top-row">
                    <span class="score-pill">${c.matchScore}% Match</span>
                    ${c.likedYouAlready ? '<span class="liked-you-pill">Liked You!</span>' : ''}
                    ${c.currentTeamName ? `<span class="chip">Team: ${this._esc(c.currentTeamName)}</span>` : ''}
                </div>
                <h3 class="candidate-name">${this._esc(c.fullName)}</h3>
                <div class="candidate-role">${this._esc(c.primaryRole)} · ${this._esc(c.experienceLevel)} · ${c.availabilityHours}h/day (${this._esc(c.timezone)})</div>
                <p class="candidate-bio">${this._esc(c.headline || c.bio || 'Ready to build in this hackathon.')}</p>
                <div class="chips">${compChips}${sharedChips}</div>
            </div>
            <div>
                <div class="explanation-box">${this._esc(c.explanation)}</div>
            </div>
        `;

        if (interactive) {
            this._attachPointerDrag(card);
        }
        return card;
    }

    _attachPointerDrag(card) {
        let startX = 0;
        let currentX = 0;
        let dragging = false;

        const likeStamp = card.querySelector('.swipe-stamp.like');
        const passStamp = card.querySelector('.swipe-stamp.pass');

        const onStart = (clientX) => {
            if (this.isSwiping) return;
            dragging = true;
            startX = clientX;
            currentX = 0;
            card.classList.add('dragging');
        };

        const onMove = (clientX) => {
            if (!dragging) return;
            currentX = clientX - startX;
            const rotate = currentX * 0.06;
            card.style.transform = `translateX(${currentX}px) rotate(${rotate}deg)`;
            likeStamp.style.opacity = currentX > 25 ? Math.min(1, currentX / 110) : 0;
            passStamp.style.opacity = currentX < -25 ? Math.min(1, -currentX / 110) : 0;
        };

        const onEnd = () => {
            if (!dragging) return;
            dragging = false;
            card.classList.remove('dragging');
            likeStamp.style.opacity = 0;
            passStamp.style.opacity = 0;

            if (currentX > 95) {
                this.triggerSwipe('LIKE');
            } else if (currentX < -95) {
                this.triggerSwipe('PASS');
            } else {
                card.style.transform = '';
            }
        };

        // Mouse events
        card.addEventListener('mousedown', (e) => onStart(e.clientX));
        window.addEventListener('mousemove', (e) => onMove(e.clientX));
        window.addEventListener('mouseup', onEnd);

        // Touch events
        card.addEventListener('touchstart', (e) => onStart(e.touches[0].clientX), { passive: true });
        card.addEventListener('touchmove', (e) => onMove(e.touches[0].clientX), { passive: true });
        card.addEventListener('touchend', onEnd);
    }

    _bindKeyboard() {
        window.addEventListener('keydown', (e) => {
            const activeTab = document.querySelector('#tab-discover:not(.hidden)');
            const modalOpen = !document.getElementById('report-modal').classList.contains('hidden');
            const tag = document.activeElement?.tagName;
            if (!activeTab || modalOpen || tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') {
                return;
            }
            const current = this.getCurrentCandidate();
            if (!current) return;

            if (e.key === 'ArrowRight' || e.key.toLowerCase() === 'd') {
                e.preventDefault();
                this.triggerSwipe('LIKE');
            } else if (e.key === 'ArrowLeft' || e.key.toLowerCase() === 'a') {
                e.preventDefault();
                this.triggerSwipe('PASS');
            } else if (e.key.toLowerCase() === 'b') {
                e.preventDefault();
                this.onBlock?.(current);
            } else if (e.key.toLowerCase() === 'r') {
                e.preventDefault();
                this.onReport?.(current);
            }
        });
    }

    _esc(val) {
        return String(val ?? '')
            .replaceAll('&', '&amp;')
            .replaceAll('<', '&lt;')
            .replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;');
    }
}

