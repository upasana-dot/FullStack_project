# TeamUp — Hackathon Teammate Matching

**TeamUp** is a full-stack Spring Boot platform that matches hackathon participants based on complementary skills, primary roles, and daily/timezone availability inside each event. Participants can review ranked candidate cards with transparent match explanations, swipe via **touch, mouse, or keyboard**, form **exactly one mutual match** per pair, chat in real time over **WebSocket/STOMP**, manage **teams and captain transfers** with **atomic pessimistic locking** to prevent overfilling, and stay safe via **block & report** moderation controls.

---

## Technology Stack

- **Backend**: Java 21+, Spring Boot 3.5.6, Spring Web, Spring Data JPA, Spring WebSocket / STOMP, Bean Validation
- **Security & Auth**: Spring Security (Stateless JWT HS256, BCrypt password hashing, RBAC for `PARTICIPANT`, `CAPTAIN`, `ADMIN`, STOMP `ChannelInterceptor`)
- **Database**: PostgreSQL 16 (unique constraints, partial unique indexes, check constraints, pessimistic row locks `SELECT ... FOR UPDATE`), Flyway migrations, H2 (`MODE=PostgreSQL`) for zero-config test/demo profile
- **Frontend**: Responsive HTML5, CSS3, Vanilla ES6+ (Touch/Mouse/Keyboard Swipe Deck, Native WebSocket STOMP 1.2 Client)

---

## Mandatory Repository Folder Structure

```text
.
├── authentication/          # Member 1: Spring Security, JWT, Roles, STOMP Auth, Auth API
├── backend/                 # Member 2: Spring Boot Core, JPA Entities, Ranking, Teams, Chat, Tests
├── database/                # Member 3: PostgreSQL Schema, Flyway Migrations, Seed Data, Docker
├── frontend/                # Member 4: Swipe UI, Match Explanations, Live STOMP Chat, Admin UI
└── README.md                # Project documentation & setup guide
```

---

## Database Configuration Instructions

### Option A: PostgreSQL 16 via Docker (Recommended)

```bash
cd database
docker compose up -d
```

This initializes `teamup` database on `localhost:5432` (`teamup` / `teamup_pass`) and executes `schema.sql` and `seed.sql` automatically.

### Option B: Manual PostgreSQL Setup

```bash
createdb teamup
psql -d teamup -f database/schema.sql
psql -d teamup -f database/seed.sql
```

### Option C: Zero-Config H2 Demo Mode (PostgreSQL Compatibility)

If PostgreSQL is not installed locally, run the backend with the `h2` Spring profile (`MODE=PostgreSQL`):

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=h2
```

---

## Installation & Execution Commands

### 1. Run Authentication Unit Tests Standalone

```bash
cd authentication
../backend/mvnw test
```

### 2. Build & Run Full Integration Test Suite (Mutual Match, STOMP Chat, Atomic Team Concurrency)

```bash
cd backend
./mvnw test
```

### 3. Start the Full Integrated Application

With PostgreSQL running (default `postgres` profile):

```bash
cd backend
./mvnw spring-boot:run
```

Or with zero-config H2 demo mode:

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=h2
```

Open **http://localhost:8080** in your browser.

### Demo Accounts (Password: `Password123!`)

| Email | Role | Purpose |
| :--- | :--- | :--- |
| `alex@teamup.dev` | `PARTICIPANT` | Frontend builder; pre-matched with Maya; holds pending invite to ByteForce (`3/4`) |
| `maya@teamup.dev` | `CAPTAIN` | Captain of team **ByteForce** (`3/4` filled — 1 slot left) |
| `sofia@teamup.dev` | `PARTICIPANT` | Designer; holds competing pending invite to ByteForce (`3/4`) |
| `priya@teamup.dev` | `PARTICIPANT` | ML/AI builder |
| `admin@teamup.dev` | `ADMIN` | Platform admin (events, safety reports, user suspension) |

---

## API & WebSocket Route Reference

### Authentication (`authentication/`)
- `POST /api/auth/register` — Register (`PARTICIPANT` or `CAPTAIN`), issues JWT
- `POST /api/auth/login` — Authenticate and receive JWT
- `GET /api/auth/me` — Current user summary

### Profiles & Events (`backend/`)
- `GET /api/profiles/me`, `PUT /api/profiles/me`, `GET /api/profiles/{userId}`
- `GET /api/events` — List hackathons
- `POST /api/events/{id}/join` — Join a hackathon
- `GET /api/events/{id}/candidates` — Ranked candidates with `matchScore`, `explanation`, and structured `breakdown`

### Swipes, Matches & Real-Time Chat (`backend/`)
- `POST /api/swipes` — Record `LIKE` or `PASS` (creates **exactly one** mutual `Match`)
- `GET /api/matches` — List active mutual matches
- `GET /api/matches/{id}/messages`, `POST /api/matches/{id}/messages`
- **WebSocket STOMP Endpoint**: `/ws` (requires `Authorization: Bearer <token>` on `CONNECT`)
  - **Send**: `/app/matches/{id}/chat`
  - **Subscribe**: `/topic/matches/{id}`

### Teams, Invitations & Captain Transfer (`backend/`)
- `POST /api/teams` — Create team (promotes creator to `CAPTAIN`)
- `GET /api/teams?eventId={id}`, `GET /api/teams/{id}`
- `POST /api/teams/{id}/invitations` — Captain invites participant
- `GET /api/invitations/me` — List incoming invitations
- `POST /api/invitations/{id}/accept` — **Atomic pessimistic-locked** join (`409 Conflict` if full)
- `POST /api/invitations/{id}/decline` — Decline invitation
- `POST /api/teams/{id}/transfer-captain` — Transfer captaincy to a teammate
- `DELETE /api/teams/{id}/leave` — Leave team

### Safety & Admin (`backend/`)
- `POST /api/safety/blocks`, `DELETE /api/safety/blocks/{blockedUserId}`, `GET /api/safety/blocks`
- `POST /api/safety/reports`
- `POST /api/admin/events`, `GET /api/admin/reports`, `PATCH /api/admin/reports/{id}`, `PATCH /api/admin/users/{id}/suspend`, `GET /api/admin/stats`

---

## 4-Member Git Collaboration Workflow

Each teammate owns one top-level folder and works on an independent feature branch before merging into `main`:

1. **Member 1 (`feature/authentication`)** -> `authentication/`
2. **Member 2 (`feature/backend`)** -> `backend/`
3. **Member 3 (`feature/database`)** -> `database/`
4. **Member 4 (`feature/frontend`)** -> `frontend/`

When all four folders are merged, `backend/pom.xml` automatically compiles `../authentication/src/main/java`, serves `../frontend/`, and runs Flyway migrations from `../database/migrations`.

