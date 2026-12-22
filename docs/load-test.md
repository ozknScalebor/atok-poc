# Load test

`backend/load-test` is a Gatling simulation of field operations:

- **field personnel** (default 10,000): sign in (password + one-time code, Android device), read config, then
  repeatedly send a GNSS position, read tasks every 5th iteration and send a message once (20 % of users);
- **AYM operators** (20): sign in on the web, poll the map positions in a bounding box, nearest-personnel
  analysis and the integration status.

SLOs (the run fails otherwise): error ratio ≤ 1 %, p95 response time < 2 s.

```bash
# server and simulator must be running (see README)
mvn -pl load-test gatling:test -Dusers=10000 -DrampSeconds=120 -Diterations=20 -DpauseSeconds=10
```

In GitHub Actions run **load-test → Run workflow** (inputs: users, ramp, iterations). It also runs on pushes to
`main` that touch the backend and weekly. The job page shows a summary; the full HTML report is an artifact.

Reference run (cloud container, 4 vCPU, server heap 3 GB, H2 in memory, 22 Dec 2026):

| Users | Requests | Failed | p50 | p95 | p99 | Throughput |
|---|---|---|---|---|---|---|
| 10,000 | 274,342 | 0 | 1 ms | 4 ms | 38 ms | 826 req/s |

This proves the request path and the in-memory location store, not the target sizing (40,000 concurrent users,
~667 positions/s with a 60 s interval). The production estimate needs PostgreSQL/PostGIS, a separate real-time
layer and a multi-node run.
