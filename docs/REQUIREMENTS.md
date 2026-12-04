# Requirements

## 1. Scope

AR EduVision is a web platform for AR-assisted classroom teaching. It supports three roles:

- **Teacher** - manages classes, rosters, assignments, live sessions and analytics.
- **Student** - joins classes, explores AR lessons, takes quizzes, tracks progress.
- **Developer** - system overview, content studio and verification tools.

## 2. Functional requirements

| ID | Requirement |
| --- | --- |
| FR-1 | Register and log in with email + password; issue a JWT; expose `GET /api/auth/me`. |
| FR-2 | Enforce role-based access to every protected endpoint (TEACHER / STUDENT / DEVELOPER). |
| FR-3 | Teachers create classes, add/remove students, and view a roster. |
| FR-4 | Teachers create and schedule lessons (day/time slots). |
| FR-5 | Teachers author AR content: title, subject, grade, model URL, marker, parts/hotspots, questions. |
| FR-6 | Content has a draft/publish lifecycle and version counter. |
| FR-7 | Students view assigned AR content in a 3D/AR viewer and scan AR markers. |
| FR-8 | Students answer quizzes; the server grades them and stores attempts. |
| FR-9 | A per-class leaderboard ranks students by best quiz percentage. |
| FR-10 | Student progress (completion %, time on task, sessions) is recorded. |
| FR-11 | Teachers start a live session with a short join code; students join and heartbeat. |
| FR-12 | Teachers see live presence and per-student status, then end the session. |
| FR-13 | Teachers see engagement analytics per class: completion, quiz averages, topic performance, low-activity indicators. |
| FR-14 | Analytics flags are indicators only and must carry a non-judgement note. |
| FR-15 | Teachers export a class analytics CSV; download must be authenticated. |
| FR-16 | Teachers can queue asynchronous report jobs and poll their status. |
| FR-17 | The system exposes an analytics cache refreshed by a scheduled task. |
| FR-18 | A server-rendered classic portal (Servlet + `HttpSession` + filter) is available at `/classic`. |
| FR-19 | The AI tutor answers questions offline when no API key is configured. |
| FR-20 | Developer tools expose a seed summary for verification. |

## 3. Non-functional requirements

| ID | Requirement |
| --- | --- |
| NFR-1 Security | BCrypt password hashing; stateless JWT; ownership checks on class data; no secrets committed; CORS configurable per environment. |
| NFR-2 Performance | Analytics reads served from a periodically refreshed cache; CSV streamed via buffered writer; report generation off the request thread. |
| NFR-3 Concurrency | No lost updates under concurrent heartbeats; bounded notification queue; daemon worker threads shut down cleanly. |
| NFR-4 Reliability | Transactions roll back on failure; live presence never blocks on a global lock. |
| NFR-5 Usability | Responsive dark UI, keyboard-accessible forms, explicit empty/loading/error states. |
| NFR-6 Portability | Dev runs on embedded H2; prod uses PostgreSQL via environment variables; Docker image provided. |
| NFR-7 Maintainability | Layered packages, DTOs at the API boundary, documented endpoints, CI on push. |
| NFR-8 Testability | Automated backend tests for services, JDBC, security, portal and concurrency; frontend type-check + build. |

## 4. User stories (selected)

- **US-1** As a teacher, I can create a class and add students so I can assign work.
- **US-2** As a teacher, I can open analytics and immediately see which students may need help,
  understanding that the flags are indicators, not grades.
- **US-3** As a teacher, I can export a class report as CSV to share in a staff meeting.
- **US-4** As a teacher, I can run a live session and watch students join in real time.
- **US-5** As a student, I can explore an AR model and its labelled parts.
- **US-6** As a student, I can take a quiz and see my score and class rank.
- **US-7** As a developer, I can verify the seeded dataset and system health.

## 5. Acceptance criteria (examples)

- Logging in with a wrong password returns `401` with a generic message (no account enumeration).
- A student calling a teacher-only analytics endpoint receives `403`.
- A CSV export response includes `Content-Disposition: attachment` and escaped cells.
- A queued report job moves `PENDING -> RUNNING -> DONE` and returns rows.
- Concurrent heartbeats from many threads produce no lost increments (covered by tests).
- The classic portal redirects unauthenticated users to `/classic/login`.
