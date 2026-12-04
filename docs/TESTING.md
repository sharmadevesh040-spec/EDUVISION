# Testing

## 1. Strategy

- **Unit tests** for pure logic (password/JWT utilities, CSV escaping, leaderboard, cache, tracker).
- **Integration tests** with a real Spring context and H2 for repositories, JDBC DAOs, transactions,
  security rules, and the classic Servlet portal.
- **Concurrency tests** that drive many threads through the shared structures and assert exact counts.
- **Build checks** for the frontend (`tsc -b` + `vite build`).
- **Manual smoke tests** against a running backend for endpoints that depend on seeded data.

All commands are bounded by a timeout when run in CI/scripts.

## 2. Backend

```powershell
cd backend
mvn test                 # full suite
mvn test -Dtest="com.eduvision.concurrent.*Test"     # concurrency only
mvn -DskipTests package  # fat jar
```

Current result: **40 tests, 0 failures, 0 errors**.

| Suite | Tests | What it proves |
| --- | --- | --- |
| `ApplicationContextTest` | 1 | The full Spring context starts with all beans wired |
| `ClassicPortalIntegrationTest` | 9 | Servlet login/dashboard/roster/logout, role filter, 403/404 |
| `CsvWriterTest` | 2 | RFC-4180 escaping + header/row rendering as UTF-8 |
| `LiveClassroomTrackerTest` | 1 | 8 threads x 500 heartbeats: no lost increments, exact counters |
| `NotificationServiceTest` | 1 | Blocking-queue worker delivers all queued items |
| `ReportJobServiceTest` | 1 | Async job reaches `DONE` and returns rows |
| `UserHierarchyTest` | 3 | User factories / role rules |
| `ExceptionsStatusTest` | 2 | Custom exception -> HTTP status mapping |
| `JdbcDaoIntegrationTest` | 2 | PreparedStatement CRUD against H2 |
| `QuizSubmissionJdbcServiceTest` | 2 | Manual transaction commit + rollback |
| `ClassServiceTest` | 3 | Class creation / membership rules |
| `LeaderboardTest` | 4 | Ranking, tie-breaking, best-score selection |
| `PasswordUtilSelfTest` | 4 | BCrypt hash/verify and malformed input |
| `TTLCacheTest` | 5 | Expiry, eviction, concurrency safety |

### Concurrency test detail

`LiveClassroomTrackerTest` starts 8 threads, each performing 500 heartbeats plus one join for the
same session, then asserts:

- `heartbeats == 4000`, `joins == 8`, `totalEvents == 4008`
- `activeCount` equals 8 within the activity window
- `clear` empties the session without touching global counters

`ReportJobServiceTest` mocks the repository and `AnalyticsService`, submits a job, polls until
terminal status, and asserts `DONE` with the expected row count.

## 3. Frontend

```powershell
cd frontend
npm ci
npm run build   # tsc -b type-check + Vite production build
```

Expected: `tsc` exits 0 and Vite reports `built in ...`. The only warning is the large chunk size
(acceptable for this project; routes can be code-split later).

## 4. Manual smoke tests

With the app running (`start-app.ps1`):

```powershell
# health
curl.exe -s --max-time 10 http://127.0.0.1:8081/api/health

# login as teacher
curl.exe -s --max-time 10 -X POST http://127.0.0.1:8081/api/auth/login `
  -H "Content-Type: application/json" `
  -d '{"email":"teacher@eduvision.com","password":"Teacher@123"}'
```

Then in the browser (<http://localhost:5173>):

1. Log in as teacher -> dashboard lists classes.
2. Analytics -> pick a class -> charts render; click **Export CSV** -> file downloads.
3. Reports -> **Generate report** -> status moves to `DONE`; rows table appears.
4. Live -> start a session -> in a second browser profile, log in as a student and join with the
   code -> teacher sees joined/active counts and the live tracker badge.
5. Classic portal link -> server-rendered login -> dashboard -> logout redirects to login.
6. Student account -> open an AR lesson -> model loads -> take a quiz -> score + leaderboard.

## 5. CI

`.github/workflows/ci.yml` runs on push/PR:

- backend: JDK 21 + `mvn -B test`
- frontend: Node 20 + `npm ci` + `npm run build`
