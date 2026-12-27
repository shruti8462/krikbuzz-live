# Krikbuzz Live

A real-time cricket match centre: live score, ball-by-ball feed, over predictions, fan chat and "Ask the match".
Java 21, Spring Boot 3.5, React, Postgres (H2 locally), native WebSockets, optional Redis.

## Run locally
```bash
cd backend && mvn spring-boot:run          # http://localhost:8080
cd frontend && npm ci && npm run dev       # http://localhost:5173
```
Or everything in one container: `docker build -t krikbuzz . && docker run -p 8080:8080 krikbuzz`.
Two instances with Redis: `docker compose up --build`.

## Configuration
See `.env.example`. Set the values as environment variables; the app does not read a `.env` file by itself.

## Test
```bash
cd backend && mvn verify                                   # unit and contract tests
cd scripts && npm ci
node smoke.mjs http://localhost:8080                       # required contract
node loadtest.mjs http://localhost:8080 50 30              # 50 clients, 30 s
```

## Deploy (one service)
1. Create a Postgres database that stays awake (for example Supabase; use its session pooler connection).
2. Create a Docker web service from this repo (Render, Railway, Fly), in the same region as the database.
3. Set the variables from `.env.example`. Health check path: `/api/health`.
4. If the host sleeps idle services, ping `/api/health` every 5 minutes or use an always-on plan.

## Test logins
| Role | Email | Password |
|------|-------|----------|
| admin | _fill in_ | _fill in: a password used only for this demo_ |
| fan | _sign up on the live link, then fill in_ | _fill in_ |

## API notes
- Overs are numbered 1 to 20. Only the next over with no delivery bowled is open for predictions.
- `GET /api/matches` returns `{"matches": [...]}`.
- `POST /api/matches/:id/simulate` accepts an optional `{"count": n}` (admin only).
- Match ids: `demo` (simulated continuously) and `practice` (moves only via simulate).

## Feature status
| Item | Status |
|------|--------|
| M1 auth and roles | Built |
| M2 sequenced live feed | Built |
| M3 WebSocket with replay | Built |
| M4 predictions and leaderboard | Built |
| M5 chat, rate limit, moderation | Built (LLM moderation needs a key) |
| M6 commentary and Ask | Built. LLM commentary runs only while fans are connected and within a daily quota; other balls get a template line |
| M7 mobile UI | Built |
| G1 Redis pub/sub | Built; verify with docker compose |
| G2 innings summary | Built |
| Bonus: voice Ask | Built (browsers with speech recognition) |
| Bonus: offline scorecard (PWA) | Built |
| Bonus: push notifications | Not done. Wicket alerts work only while the app is running |

## AI usage log
| Date | Tool | What it did |
|------|------|-------------|
| 26 Dec | Claude | Wrote the initial backend, frontend, tests and docs from the problem statement |
| _fill in_ | | _your changes_ |
