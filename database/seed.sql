-- ============================================================================
-- TeamUp — Hackathon Teammate Matching
-- Seed Data for Demo & Development (Password for all accounts: Password123!)
-- ============================================================================

-- BCrypt hash of "Password123!" (cost 10)
INSERT INTO users (id, email, password_hash, role, enabled, suspended) VALUES
    (1, 'admin@teamup.dev', '$2a$10$kWZ0ryA83JUI26utw0Nlt.9TOn2.5PBBwJWTjf2asTHaoBShVFuXC', 'ADMIN', TRUE, FALSE),
    (2, 'maya@teamup.dev', '$2a$10$kWZ0ryA83JUI26utw0Nlt.9TOn2.5PBBwJWTjf2asTHaoBShVFuXC', 'CAPTAIN', TRUE, FALSE),
    (3, 'alex@teamup.dev', '$2a$10$kWZ0ryA83JUI26utw0Nlt.9TOn2.5PBBwJWTjf2asTHaoBShVFuXC', 'PARTICIPANT', TRUE, FALSE),
    (4, 'priya@teamup.dev', '$2a$10$kWZ0ryA83JUI26utw0Nlt.9TOn2.5PBBwJWTjf2asTHaoBShVFuXC', 'PARTICIPANT', TRUE, FALSE),
    (5, 'liam@teamup.dev', '$2a$10$kWZ0ryA83JUI26utw0Nlt.9TOn2.5PBBwJWTjf2asTHaoBShVFuXC', 'PARTICIPANT', TRUE, FALSE),
    (6, 'sofia@teamup.dev', '$2a$10$kWZ0ryA83JUI26utw0Nlt.9TOn2.5PBBwJWTjf2asTHaoBShVFuXC', 'PARTICIPANT', TRUE, FALSE),
    (7, 'noah@teamup.dev', '$2a$10$kWZ0ryA83JUI26utw0Nlt.9TOn2.5PBBwJWTjf2asTHaoBShVFuXC', 'PARTICIPANT', TRUE, FALSE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO profiles (user_id, full_name, headline, bio, primary_role, availability_hours, timezone, experience_level, preferred_mode, github_url, portfolio_url) VALUES
    (1, 'Avery Chen', 'Hackathon Organizer & Admin', 'Managing platform events, safety moderation, and team rules.', 'PRODUCT', 8, 'UTC+5:30', 'ADVANCED', 'HYBRID', 'https://github.com/teamup-admin', NULL),
    (2, 'Maya Lin', 'Distributed Systems & Spring Boot Captain', 'Building resilient Java/Spring Boot APIs, PostgreSQL locking, and WebSocket services.', 'BACKEND', 10, 'UTC+5:30', 'ADVANCED', 'HYBRID', 'https://github.com/mayalin-dev', 'https://mayalin.dev'),
    (3, 'Alex Rivera', 'React, TypeScript & Motion UI Engineer', 'Crafting swipeable touch-first UIs, design systems, and live collaborative dashboards.', 'FRONTEND', 10, 'UTC+5:30', 'INTERMEDIATE', 'HYBRID', 'https://github.com/alexrivera-ui', 'https://alexrivera.design'),
    (4, 'Priya Nair', 'Applied AI & LLM Pipeline Builder', 'FastAPI, PyTorch, RAG retrieval, and real-time inference optimization for hackathons.', 'ML_AI', 8, 'UTC+5:30', 'ADVANCED', 'REMOTE', 'https://github.com/priyanair-ai', NULL),
    (5, 'Liam O''Connor', 'Cloud, Docker & Kubernetes Engineer', 'Zero-downtime CI/CD, Postgres tuning, observability, and Terraform.', 'DEVOPS', 9, 'UTC+0', 'INTERMEDIATE', 'REMOTE', 'https://github.com/liam-cloud', NULL),
    (6, 'Sofia Martinez', 'Product Designer & UX Researcher', 'Figma prototyping, accessibility, user flows, and pitch deck storytelling.', 'DESIGN', 7, 'UTC+5:30', 'INTERMEDIATE', 'HYBRID', 'https://github.com/sofiam-ux', 'https://sofiamartinez.design'),
    (7, 'Noah Kim', 'Full-Stack Mobile & Flutter Developer', 'Cross-platform mobile apps, WebSockets, and offline-first sync.', 'MOBILE', 6, 'UTC+9', 'BEGINNER', 'REMOTE', 'https://github.com/noahkim-dev', NULL)
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO profile_skills (profile_user_id, skill) VALUES
    (1, 'Product Strategy'), (1, 'Moderation'),
    (2, 'Java'), (2, 'Spring Boot'), (2, 'PostgreSQL'), (2, 'WebSocket'), (2, 'Docker'),
    (3, 'React'), (3, 'TypeScript'), (3, 'CSS'), (3, 'WebSocket'), (3, 'Figma'),
    (4, 'Python'), (4, 'PyTorch'), (4, 'FastAPI'), (4, 'LLM'), (4, 'PostgreSQL'),
    (5, 'Docker'), (5, 'Kubernetes'), (5, 'AWS'), (5, 'PostgreSQL'), (5, 'CI/CD'),
    (6, 'Figma'), (6, 'UI/UX'), (6, 'Design Systems'), (6, 'User Research'), (6, 'Pitching'),
    (7, 'Flutter'), (7, 'Dart'), (7, 'Firebase'), (7, 'REST APIs')
ON CONFLICT DO NOTHING;

INSERT INTO events (id, title, description, theme, location, start_date, end_date, max_team_size, active, created_by) VALUES
    (1, 'Global AI & Civic Hack 2026', '48-hour sprint building human-centered AI tools and resilient community platforms.', 'AI & Civic Tech', 'Hybrid · Bengaluru & Online', '2026-12-18', '2026-12-20', 4, TRUE, 1),
    (2, 'FinTech & Cloud Resilience Jam', 'Build fault-tolerant payment, concurrency, and observability solutions in 36 hours.', 'FinTech & Cloud', 'Online Global', '2027-01-15', '2027-01-17', 4, TRUE, 1)
ON CONFLICT (id) DO NOTHING;

INSERT INTO event_participants (event_id, user_id) VALUES
    (1, 2), (1, 3), (1, 4), (1, 5), (1, 6), (1, 7),
    (2, 2), (2, 3), (2, 5)
ON CONFLICT DO NOTHING;

-- Pre-seeded mutual match between Maya (2) and Alex (3) in Event 1
INSERT INTO swipes (event_id, swiper_id, target_id, direction) VALUES
    (1, 2, 3, 'LIKE'),
    (1, 3, 2, 'LIKE'),
    (1, 3, 4, 'LIKE')
ON CONFLICT DO NOTHING;

INSERT INTO matches (id, event_id, user_low_id, user_high_id, active) VALUES
    (1, 1, 2, 3, TRUE)
ON CONFLICT DO NOTHING;

INSERT INTO messages (match_id, sender_id, content) VALUES
    (1, 2, 'Hey Alex! Loved your React + WebSocket portfolio. Want to build an AI civic platform together?'),
    (1, 3, 'Definitely Maya! Your Spring Boot + Postgres concurrency background complements my frontend stack.')
ON CONFLICT DO NOTHING;

-- Team "ByteForce" in Event 1 has 3/4 members (1 slot remaining) to demonstrate atomic team-size enforcement
INSERT INTO teams (id, event_id, name, description, captain_id, max_size, current_size, version) VALUES
    (1, 1, 'ByteForce', 'Full-stack AI civic resilience squad — 1 slot left!', 2, 4, 3, 0)
ON CONFLICT DO NOTHING;

INSERT INTO team_members (team_id, event_id, user_id, role_in_team) VALUES
    (1, 1, 2, 'CAPTAIN'),
    (1, 1, 4, 'MEMBER'),
    (1, 1, 5, 'MEMBER')
ON CONFLICT DO NOTHING;

-- Pending invitations for Alex (3) and Sofia (6) competing for the 4th and final slot in ByteForce
INSERT INTO invitations (id, team_id, event_id, inviter_id, invitee_id, status, message) VALUES
    (1, 1, 1, 2, 3, 'PENDING', 'Join ByteForce as our Frontend Lead — 1 slot left!'),
    (2, 1, 1, 2, 6, 'PENDING', 'Join ByteForce as our Product Designer — 1 slot left!')
ON CONFLICT DO NOTHING;

-- Advance sequences past seeded explicit IDs
SELECT setval(pg_get_serial_sequence('users', 'id'), COALESCE((SELECT MAX(id) FROM users), 1));
SELECT setval(pg_get_serial_sequence('events', 'id'), COALESCE((SELECT MAX(id) FROM events), 1));
SELECT setval(pg_get_serial_sequence('matches', 'id'), COALESCE((SELECT MAX(id) FROM matches), 1));
SELECT setval(pg_get_serial_sequence('teams', 'id'), COALESCE((SELECT MAX(id) FROM teams), 1));
SELECT setval(pg_get_serial_sequence('invitations', 'id'), COALESCE((SELECT MAX(id) FROM invitations), 1));

