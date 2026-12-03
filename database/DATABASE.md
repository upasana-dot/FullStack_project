# TeamUp — Database Architecture & PostgreSQL Setup

## Entity-Relationship Overview

```mermaid
erDiagram
    USERS ||--|| PROFILES : has
    PROFILES ||--o{ PROFILE_SKILLS : lists
    EVENTS ||--o{ EVENT_PARTICIPANTS : enrolls
    USERS ||--o{ EVENT_PARTICIPANTS : joins
    EVENTS ||--o{ SWIPES : scopes
    EVENTS ||--o{ MATCHES : scopes
    MATCHES ||--o{ MESSAGES : contains
    EVENTS ||--o{ TEAMS : hosts
    TEAMS ||--o{ TEAM_MEMBERS : includes
    TEAMS ||--o{ INVITATIONS : sends
    USERS ||--o{ USER_BLOCKS : blocks
    USERS ||--o{ USER_REPORTS : files
```

## Critical Integrity & Concurrency Guarantees

1. **Duplicate Swipe Prevention**:
   - `swipes` enforces `UNIQUE (event_id, swiper_id, target_id)` and `CHECK (swiper_id <> target_id)`.
2. **Exactly-One Mutual Match Guarantee**:
   - `matches` stores participants in canonical order (`user_low_id < user_high_id`) enforced by `CHECK (user_low_id < user_high_id)` and `UNIQUE (event_id, user_low_id, user_high_id)`.
   - Even if two users swipe `LIKE` simultaneously in parallel transactions, PostgreSQL's unique constraint guarantees at most one match row is ever created.
3. **Atomic Team-Size Enforcement**:
   - `teams` carries `current_size`, `max_size`, optimistic `version`, and `CHECK (current_size >= 1 AND current_size <= max_size)`.
   - Combined with pessimistic row locking (`SELECT ... FOR UPDATE`) during invitation acceptance in the backend, concurrent invitations racing for the final team slot serialize cleanly so a team can never exceed `max_size`.
   - `team_members` enforces `UNIQUE (event_id, user_id)` so a participant belongs to at most one team per hackathon.
4. **Partial Unique Index on Pending Invitations**:
   - `CREATE UNIQUE INDEX uq_pending_team_invite ON invitations (team_id, invitee_id) WHERE status = 'PENDING';` prevents duplicate active invitations while permitting re-inviting after a decline or cancellation.

## Running PostgreSQL via Docker

```bash
cd database
docker compose up -d
```

To apply manually on an existing PostgreSQL instance:

```bash
createdb teamup
psql -d teamup -f schema.sql
psql -d teamup -f seed.sql
```

