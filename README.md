# AR EduVision

An AR-based classroom platform for schools. Teachers create classes, assign AR lessons,
run live classroom sessions and read engagement analytics; students explore interactive 3D
models in the browser (WebAR / 3D viewer), answer quizzes, and track their progress.

Everything in this repository runs locally with a single command and needs no paid services:
the backend uses an embedded H2 database in dev mode, and the 3D models stream from public CDNs.

---

## Highlights

| Area | What is implemented |
| --- | --- |
| Auth | Register / login, BCrypt passwords, stateless JWT, role-based access (TEACHER, STUDENT, DEVELOPER) |
| Classes | Create classes, manage rosters, schedules, assignments |
| AR content | Content authoring, parts/hotspots, question bank, publish workflow, marker lookup |
| AR viewer | `<model-viewer>` with WebXR / Scene Viewer fallback, three.js viewer, jsQR marker scan |
| Quizzes | Timed quiz attempts, auto-grading, per-class leaderboard |
| Live classroom | Join codes, student heartbeats, server-side presence |
| Analytics | Engagement and quiz indicators, low-activity nudges (never automated judgements) |
| Multithreading | Scheduled analytics cache, async report jobs, blocking-queue notifications, `ConcurrentHashMap` live tracker |
| Data export | Authenticated CSV download (RFC-4180 escaping, streamed with `BufferedWriter`) |
| JDBC layer | Plain JDBC DAOs with `PreparedStatement` + a manual `commit`/`rollback` transaction |
| Classic portal | Server-rendered Servlet + `HttpSession` + auth `Filter` portal at `/classic` |
| Ops | Docker image, production profile, CI, Vercel mock/proxy, deployment guide |

---

## Tech stack

| Layer | Technology |
| --- | --- |
| Backend | Java 21+, Spring Boot 3.5.16, Spring Web / Security / Data JPA, jjwt, plain JDBC, Servlets |
| Database | H2 (dev, file mode) or PostgreSQL 16 (prod / docker compose) |
| Frontend | React 18, Vite 6, TypeScript, TailwindCSS, react-router |
| 3D / AR | Google `<model-viewer>`, three.js, jsQR |
| Build | Maven, npm |
| Deploy | Docker, Render/Railway, Vercel (SPA + serverless mock/proxy) |

---

## Repository layout

```
EDUVISION/
├─ backend/                 Spring Boot API (Maven)
│  ├─ src/main/java/com/eduvision/
│  │  ├─ web/               REST controllers
│  │  ├─ classic/           Servlet + HttpSession portal (/classic)
│  │  ├─ concurrent/        ScheduledExecutorService, ExecutorService, BlockingQueue, ConcurrentHashMap
│  │  ├─ jdbc/              plain JDBC DAOs + manual transaction
│  │  ├─ service/ domain/ repository/ security/ util/
│  │  └─ Application.java
│  └─ src/test/java/         JUnit 5 + Mockito + MockMvc integration tests
├─ frontend/                React + Vite SPA
├─ api/                     Vercel serverless API (mock mode or proxy to a live backend)
├─ docs/                    Requirements, design, API, testing, rubric mapping, demo script
├─ docker-compose.yml       Local PostgreSQL (+ optional pgAdmin)
├─ start-app.ps1/.cmd       One-command local start (backend + frontend)
└─ vercel.json              SPA rewrite config
```

---

## Prerequisites

| Tool | Version |
| --- | --- |
| JDK | 21 or newer (JDK 25 is installed on this machine) |
| Maven | 3.9+ |
| Node.js | 20+ (v24 used locally) |
| npm | 10+ |
| Docker (optional) | only for PostgreSQL / container deployment |

> `mvn` must be on `PATH` (or use your IDE's bundled Maven). The Windows helper scripts call
> `java`/`npm` from `PATH` and fall back to `JAVA_HOME` if set.

---

## Quick start (Windows)

```powershell
# 1. build the backend jar (first run only)
cd backend
mvn -DskipTests package

# 2. start backend (:8081) + frontend (:5173), then open the app
cd ..
powershell -NoProfile -ExecutionPolicy Bypass -File .\start-app.ps1
```

Or double-click `start-app.cmd`.

Open <http://localhost:5173>. The API health check is <http://127.0.0.1:8081/api/health>.
Port 8081 is used because port 8080 is reserved for this machine's network proxy; override with
`-BackendPort <port>` on the script.

### Manual start

```powershell
# backend (dev profile -> embedded H2, port 8081)
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# frontend (new terminal)
cd frontend
npm ci
npm run dev
```

### Demo accounts (seeded on first run)

| Role | Email | Password |
| --- | --- | --- |
| Developer | `developer@eduvision.com` | `Developer@123` |
| Teacher | `teacher@eduvision.com` | `Teacher@123` |
| Student | `student1@eduvision.com` | `Student@123` |

Students are seeded as `student1..student10@eduvision.com` with `Student@123`.

---

## Tests

```powershell
# backend: unit + integration (H2), includes classic-portal and concurrency tests
cd backend
mvn test

# frontend: type-check + production build
cd frontend
npm run build
```

The backend suite covers services, JDBC DAOs/transaction rollback, the Servlet portal,
password/JWT utilities, caches, leaderboard, and multithreading primitives.

---

## Production / deployment

- `Dockerfile` builds the Spring Boot jar and serves the API.
- `application-prod.yml` reads every secret from environment variables and accepts an
  external database URL (`EDUVISION_DB_URL`) so it works with Render/Railway managed Postgres.
- `vercel.json` + `api/[...all].js` deploy the SPA. Set `EDUVISION_API_URL` to proxy to a live
  backend, or leave it unset to use the built-in mock API.
- Full step-by-step instructions: [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md).

---

## Documentation

| Document | Contents |
| --- | --- |
| [`docs/REQUIREMENTS.md`](docs/REQUIREMENTS.md) | Functional and non-functional requirements, user stories |
| [`docs/DESIGN.md`](docs/DESIGN.md) | Architecture, data model, Mermaid ER / use-case / class / sequence diagrams |
| [`docs/API.md`](docs/API.md) | REST endpoints, auth, examples |
| [`docs/TESTING.md`](docs/TESTING.md) | Test strategy, suites, how to run them |
| [`docs/RUBRIC-MAPPING.md`](docs/RUBRIC-MAPPING.md) | Where each rubric requirement lives in the code |
| [`docs/DEMO-SCRIPT.md`](docs/DEMO-SCRIPT.md) | A 10-minute walkthrough for reviewers |
| [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md) | Docker, Render, Vercel deployment |

---

## License

Academic project. Not affiliated with Google or `model-viewer`.
