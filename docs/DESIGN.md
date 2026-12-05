# Design

## 1. Architecture overview

The system is a classic layered web application.

```
Browser (React SPA)  ──HTTP/JSON──▶  Spring Boot API
        │                                 │
        │  /classic (server HTML)         ├─ web/         REST controllers
        └─────────────────────────────▶   ├─ classic/     Servlet + Filter + HttpSession
                                          ├─ service/     business logic (AnalyticsService, ...)
                                          ├─ concurrent/  schedulers, executors, queues, maps
                                          ├─ jdbc/        plain JDBC DAOs + manual transaction
                                          ├─ repository/  Spring Data JPA
                                          └─ domain/      JPA entities
                                                   │
                                          H2 (dev) / PostgreSQL (prod)
```

- **Presentation** - React + Vite SPA for the modern UI; a Servlet portal (`/classic`) for the
  server-rendered requirement.
- **API** - stateless JWT security; DTOs are records or maps with stable field names.
- **Domain/service** - JPA entities and a reusable `AnalyticsService` that is auth-free so it can
  be called from controllers, scheduled tasks, report jobs, and CSV export.
- **Data access** - Spring Data repositories for CRUD, plus a plain-JDBC layer for the rubric
  requirement (PreparedStatements and explicit transactions).

## 2. Data model

```mermaid
erDiagram
    USER ||--o{ EDU_CLASS : teaches
    USER ||--o{ CLASS_MEMBER : joins
    EDU_CLASS ||--o{ CLASS_MEMBER : has
    EDU_CLASS ||--o{ ASSIGNMENT : receives
    AR_CONTENT ||--o{ AR_PART : contains
    AR_CONTENT ||--o{ QUIZ_QUESTION : contains
    AR_CONTENT ||--o{ ASSIGNMENT : assigned_as
    USER ||--o{ PROGRESS : tracks
    AR_CONTENT ||--o{ PROGRESS : measured_on
    ASSIGNMENT ||--o{ PROGRESS : relates_to
    USER ||--o{ QUIZ_RESULT : submits
    AR_CONTENT ||--o{ QUIZ_RESULT : about
    EDU_CLASS ||--o{ LIVE_SESSION : runs
    LIVE_SESSION ||--o{ LIVE_PARTICIPANT : includes
    USER ||--o{ LIVE_PARTICIPANT : attends
```

Key entities: `User`, `EduClass`, `ClassMember`, `Assignment`, `ArContent`, `ArPart`,
`QuizQuestion`, `Progress`, `QuizResult`, `LiveSession`, `LiveParticipant`, `ClassSchedule`.

## 3. Use cases

```mermaid
flowchart LR
    T([Teacher]) --> UC1[Manage classes and roster]
    T --> UC2[Author AR lessons]
    T --> UC3[Start live session]
    T --> UC4[View analytics]
    T --> UC5[Export CSV / run report]
    S([Student]) --> UC6[Join live session]
    S --> UC7[Explore AR lesson]
    S --> UC8[Take quiz]
    S --> UC9[View progress]
    D([Developer]) --> UC10[System overview]
```

## 4. Class diagram (core)

```mermaid
classDiagram
    class AnalyticsController {
      +classAnalytics(classId)
      +overview()
      +analyticsCache()
      +exportCsv(classId)
      +createReportJob(classId)
      +reportJob(jobId)
      +enqueueNotification(req)
    }
    class AnalyticsService {
      +compute(EduClass c) Map
    }
    class AnalyticsAggregator {
      -ScheduledExecutorService scheduler
      -ConcurrentHashMap cache
      +refreshNow()
      +current()
    }
    class ReportJobService {
      -ExecutorService pool
      -ConcurrentHashMap jobs
      +submit(classId) String
      +get(id)
      +list()
    }
    class NotificationService {
      -BlockingQueue queue
      -Thread worker
      +enqueue(type, message)
      +drain(max)
    }
    class LiveClassroomTracker {
      -ConcurrentHashMap sessions
      -AtomicLong joins
      -AtomicLong heartbeats
      +join(sessionId, studentId)
      +heartbeat(sessionId, studentId, status, completion)
      +activeCount(sessionId, window)
    }
    class CsvWriter {
      +toBytes(headers, rows, keys) byte[]
    }
    AnalyticsController --> AnalyticsService
    AnalyticsController --> AnalyticsAggregator
    AnalyticsController --> ReportJobService
    AnalyticsController --> NotificationService
    ReportJobService --> AnalyticsService
    AnalyticsAggregator --> AnalyticsService
    AnalyticsController --> CsvWriter
    LiveSessionController --> LiveClassroomTracker
```

## 5. Concurrency design

| Component | Primitive | Why |
| --- | --- | --- |
| `AnalyticsAggregator` | `ScheduledExecutorService` (single daemon), `ConcurrentHashMap` | Recompute expensive aggregates off the request path; readers see a stable snapshot. |
| `ReportJobService` | fixed `ExecutorService` (2 daemon threads), `ConcurrentHashMap` | Report generation is long; jobs return immediately and can be polled. |
| `NotificationService` | bounded `LinkedBlockingQueue` + one consumer thread | Decouples producers from consumers; back-pressure via a capacity limit. |
| `LiveClassroomTracker` | `ConcurrentHashMap` of per-session maps + `AtomicLong`; tiny `synchronized` ledger | Heartbeats hit different buckets so they never serialise; counters stay exact. |
| `Progress`/quiz counters | database transactions, JDBC manual `commit`/`rollback` | Durable state is consistent even when a request fails mid-way. |

All worker threads are daemon threads and are stopped in `@PreDestroy` methods.

## 6. Key sequences

### 6.1 Login and authenticated request

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as AuthController
    participant S as SecurityFilter
    B->>A: POST /api/auth/login {email,password}
    A->>A: BCrypt verify
    A-->>B: {token, user}
    B->>S: GET /api/analytics/overview (Bearer token)
    S->>S: validate JWT, load role
    S-->>B: 200 JSON
```

### 6.2 Quiz submission (manual JDBC transaction)

```mermaid
sequenceDiagram
    participant B as Browser
    participant Q as QuizController
    participant J as QuizSubmissionJdbcService
    participant DB as Database
    B->>Q: POST /api/quiz/submit
    Q->>J: submit(answers)
    J->>DB: setAutoCommit(false)
    J->>DB: INSERT quiz_result
    J->>DB: UPDATE progress
    alt success
        J->>DB: commit
    else failure
        J->>DB: rollback
    end
    J-->>Q: result
    Q-->>B: score + feedback
```

### 6.3 CSV export

```mermaid
sequenceDiagram
    participant B as Browser
    participant C as AnalyticsController
    participant S as AnalyticsService
    participant W as CsvWriter
    B->>C: GET /api/analytics/class/{id}/export.csv
    C->>C: verify teacher owns class
    C->>S: compute(class)
    S-->>C: perStudent rows
    C->>W: toBytes(headers, rows)
    W-->>C: UTF-8 bytes (RFC-4180 escaped)
    C-->>B: attachment; filename="...-analytics.csv"
```

### 6.4 Live session heartbeat

```mermaid
sequenceDiagram
    participant St as Student SPA
    participant L as LiveSessionController
    participant T as LiveClassroomTracker
    participant DB as Database
    loop every 20s
        St->>L: POST /api/live/sessions/{id}/heartbeat
        L->>DB: update LiveParticipant
        L->>T: heartbeat(sessionId, studentId, ...)
        T-->>L: (atomic counters)
        L-->>St: 200
    end
    St->>L: GET /api/live/sessions/{id}
    L->>T: activeCount / snapshot
    L-->>St: state incl. trackerActive
```

### 6.5 Asynchronous report job

```mermaid
sequenceDiagram
    participant B as Browser
    participant C as AnalyticsController
    participant R as ReportJobService
    B->>C: POST /api/analytics/class/{id}/report-jobs
    C->>R: submit(classId)
    R-->>C: jobId (PENDING)
    C-->>B: 202 {jobId}
    R->>R: worker computes rows (RUNNING)
    loop poll every 3s
        B->>C: GET /api/analytics/report-jobs/{jobId}
        C->>R: get(jobId)
        R-->>C: status/rows
        C-->>B: 200
    end
```

## 7. Security design

- Passwords hashed with BCrypt; never returned by the API.
- JWT (HS256) signed with a configurable secret; short TTL.
- Stateless sessions for the SPA; `SecurityConfig` denies by default and permits auth/health.
- Teacher ownership is checked in controllers before analytics/export access.
- Servlet portal uses `HttpSession` + a `SessionAuthFilter` that redirects unauthenticated users
  and returns `403` for role violations.
- CORS origins are configurable in production so the deployed frontend can call the API.
