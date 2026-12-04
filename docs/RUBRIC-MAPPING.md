# Rubric mapping

Where each required capability is implemented and how it is verified.

| Requirement | Implementation | Verification |
| --- | --- | --- |
| Java fundamentals (types, collections, generics) | `Backend` domain, services, `util/Leaderboard`, `util/TTLCache` | `LeaderboardTest`, `TTLCacheTest`, `UserHierarchyTest` |
| OOP: encapsulation, inheritance, polymorphism | Entities, records/DTOs, custom exception hierarchy in `exception/` | `ExceptionsStatusTest`, `UserHierarchyTest` |
| Collections framework | `LinkedHashMap` analytics payloads, `BlockingQueue`, `ConcurrentHashMap`, `ConcurrentLinkedQueue`, streams | Analytics endpoints, concurrency tests |
| Exception handling | `ApiExceptionHandler`, `exception/` custom types, `ResponseStatusException` in controllers | `ExceptionsStatusTest`, integration tests |
| Multithreading and synchronisation | `concurrent/AnalyticsAggregator` (`ScheduledExecutorService`), `ReportJobService` (`ExecutorService`), `NotificationService` (`LinkedBlockingQueue` + worker), `LiveClassroomTracker` (`ConcurrentHashMap` + `AtomicLong` + `synchronized` ledger) | `LiveClassroomTrackerTest`, `NotificationServiceTest`, `ReportJobServiceTest` |
| JDBC: DAO, PreparedStatement, transactions | `jdbc/BaseJdbcDao`, `UserDao`/`ContentDao`/`ProgressDao`/`QuizResultDao`, `QuizSubmissionJdbcService` with `setAutoCommit(false)` / `commit` / `rollback` | `JdbcDaoIntegrationTest`, `QuizSubmissionJdbcServiceTest` |
| Servlets / JSP-style server rendering + session | `classic/ClassicAuthServlet`, `ClassicDashboardServlet`, `ClassicTeacherRosterServlet`, `SessionAuthFilter`, `HttpSession` | `ClassicPortalIntegrationTest` |
| Spring Boot REST API | `web/*Controller`, layered services/repositories, validation, security | `ApplicationContextTest` + manual smoke |
| Security | BCrypt `PasswordUtil`, JJWT `JwtService`, `SecurityConfig` (stateless, method security), ownership checks, classic `SessionAuthFilter` | `PasswordUtilSelfTest`, `ClassicPortalIntegrationTest`, manual 401/403 probes |
| Database design | JPA entities + relations (`docs/DESIGN.md` ER diagram); H2/PostgreSQL profiles | Context test, JDBC/H2 tests, seed summary |
| Frontend (React/TS) | `frontend/src` pages/components; role-aware routing; `useApi` hook; authenticated `downloadFile` | `npm run build` (tsc + Vite) |
| AR integration | `<model-viewer>` viewer, three.js, jsQR marker scan, model CDN assets | Manual: open `/ar/1` |
| File export | `concurrent/CsvWriter` + `GET /api/analytics/class/{id}/export.csv`, frontend Export CSV button | `CsvWriterTest`, manual download |
| Async processing | report jobs (`POST .../report-jobs`, poll), scheduled analytics cache (`GET /api/analytics/cache`) | `ReportJobServiceTest`, manual Reports page |
| Testing | JUnit 5 + Mockito + MockMvc; 40 backend tests; frontend build | `mvn test`, `npm run build` |
| Documentation | root `README.md`, `docs/*` incl. Mermaid diagrams | review |
| Deployment | `Dockerfile`, `application-prod.yml`, `render.yaml`, `docker-compose.yml`, `vercel.json` + `api/[...all].js`, `docs/DEPLOYMENT.md` | build image / deploy guide |
| Git / collaboration | feature commits, fork + PR, CI workflow | `git log`, `.github/workflows/ci.yml` |

## Notes for reviewers

- Analytics intentionally avoid automated student judgements: every low-activity entry includes a
  `note` stating it is an engagement indicator only (`AnalyticsService`).
- The exported CSV is generated server-side and downloaded with an `Authorization` header, so the
  token never appears in a URL.
- The classic portal exists alongside the SPA to satisfy the Servlet/`HttpSession` requirement.
