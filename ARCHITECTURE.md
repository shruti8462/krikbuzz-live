# Architecture

```mermaid
flowchart LR
  C[React PWA] -- REST --> API[Spring controllers]
  C <-- WebSocket --> H[Hub: one queue per fan]
  S[Simulator, every 2.8 s] --> M[Matches service]
  API --> M
  M -- 1. store --> DB[(Postgres)]
  M -- 2. publish --> B[Bus: local or Redis]
  B --> H
  M -. 3. async .-> AI[Commentary and summary]
  AI -.-> LLM[LLM API]
  AI -.-> B
```

## Data model
- `users(id, email, name, password_hash, role)`
- `balls(match_id, seq, game, innings, over_no, ball_no, ..., score, wickets, legal_balls, commentary)`, key `(match_id, seq)`.
  Each row carries the scoreboard after that ball, so the simulator resumes after a restart.
- `predictions(match_id, game, innings, over_no, user_id, bucket, points)`; the primary key stops double predictions.
- `chat`, `summaries`.

A "game" is one two-innings match; the demo starts a new one when it ends and keeps the last five.

## Key decisions
**Missed balls.** A ball is stored before it is published. On `/ws?since=N` the hub registers the client,
holds live messages, reads every ball after N, queues those, then the held ones. Anything with `seq` at or
below the last one queued is dropped, so there are no gaps or duplicates. The client reconnects with
exponential backoff and jitter, and also reconnects if it sees a jump in `seq`.

**No invented stats.** "Ask" answers are written by Java from stored balls. The LLM may only pick one label
from a fixed list. Commentary and summaries are LLM text, so they are rejected if they contain a number that
is not in the input; commentary is also rejected for claiming a four, six or wicket that did not happen.
These checks reduce errors in free text but cannot catch every wrong wording.

**Locking.** Ball recording and predictions share a per-match lock.

## Trade-offs and limits
- The lock is per instance. With two instances, a prediction sent to the non-simulator instance in the same
  few milliseconds as the over's first ball could slip through. A database row lock would close this.
- Rate limits are in memory, so they apply per instance.
- Exactly one instance may run the simulator.
- Redis pub/sub does not store messages; a fan recovers from a lost ball by the sequence check and replay.
- Chat messages missed while offline appear only after a reload.

## What breaks first at 100,000 fans
1. One instance cannot hold that many sockets: add instances behind a load balancer (Redis already fans out).
2. Outbound bandwidth: a ball of about 400 bytes to 100,000 fans is about 40 MB. Send smaller deltas.
3. A network blip causes a reconnect storm that hits the database. Keep the last few hundred balls in memory
   or Redis and serve replay from there.
4. Chat fan-out grows with fans times messages: batch it and sample in large rooms.
