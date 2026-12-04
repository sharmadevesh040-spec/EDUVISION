# API reference

Base URL (dev): `http://127.0.0.1:8081`. All bodies are JSON unless noted. Protected endpoints
require `Authorization: Bearer <jwt>`.

## Auth - `/api/auth`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/register` | public | Create a user, returns `{token, expiresInSeconds, user}` |
| POST | `/login` | public | Email + password, returns the same payload |
| GET | `/me` | any | Current user + permissions/dashboard view |

```bash
curl -s -X POST http://127.0.0.1:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"teacher@eduvision.com","password":"Teacher@123"}'
```

## Classes - `/api/classes`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| GET | `/` | teacher/developer | Classes for the caller |
| POST | `/` | teacher | Create a class |
| GET | `/{id}` | teacher/developer | Class detail |
| POST | `/{id}/members` | teacher | Add a student |
| DELETE | `/{id}/members/{studentId}` | teacher | Remove a student |
| GET | `/{id}/roster` | teacher | Roster with completion/quiz/time |
| GET | `/{id}/schedule` | any | Weekly schedule |
| POST | `/{id}/schedule` | teacher | Add a slot |
| PUT | `/{id}/schedule/{slotId}` | teacher | Update a slot |
| DELETE | `/{id}/schedule/{slotId}` | teacher | Delete a slot |
| GET | `/api/schedule/day/{day}` | any | Slots for one weekday |

## AR content - `/api/ar-content` and `/api/contents`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| GET | `/api/ar-content` | any | List content |
| GET | `/api/ar-content/{id}` | any | Content detail incl. parts + (teacher) questions |
| GET | `/api/ar-content/marker/{markerId}` | any | Lookup by AR marker |
| POST | `/api/ar-content` | teacher/developer | Create content |
| PUT | `/api/ar-content/{id}` | teacher/developer | Update content |
| POST | `/api/ar-content/{id}/parts` | teacher/developer | Add a part/hotspot |
| POST | `/api/ar-content/{id}/questions` | teacher/developer | Add a question |
| POST | `/api/ar-content/{id}/publish` | teacher/developer | Publish |
| POST | `/api/ar-content/{id}/tracking-test` | teacher/developer | Record tracking test |
| POST/GET | `/api/ar-content/{id}/feedback` | any | Submit / list feedback |
| GET | `/api/contents/search?q=` | any | Search (returns `ContentSummary`, no email leak) |

## Assignments - `/api/assignments`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/` | teacher | Create an assignment |
| GET | `/` | teacher | Teacher's assignments |
| GET | `/student` | student | Student's assignments |
| GET | `/{id}` | any | Assignment detail |
| PATCH | `/{id}/status` | student | Update own status |

## Progress - `/api/progress`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/` | student | Record a progress event |
| POST | `/heartbeat` | student | Add time/completion heartbeat |
| GET | `/me` | student | Own progress |
| GET | `/content/{contentId}` | student | Progress for one content item |

## Quiz - `/api/quiz`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/submit` | student | Submit answers (JDBC transaction) |
| GET | `/results/me` | student | Own results |
| GET | `/assignment/{assignmentId}` | student | Quiz for an assignment |
| GET | `/leaderboard/class/{classId}` | any | Class leaderboard |

## Live classroom - `/api/live`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/sessions` | teacher | Start a session (returns join code) |
| POST | `/sessions/{joinCode}/join` | student | Join with a code |
| POST | `/sessions/{sessionId}/heartbeat` | student | Presence + optional status/completion |
| GET | `/sessions/{sessionId}` | any | Live state (includes `trackerActive`, `tracker`) |
| POST | `/sessions/{sessionId}/end` | teacher | End the session |
| GET | `/sessions` | teacher | Recent sessions |

## Analytics - `/api/analytics` (TEACHER / DEVELOPER)

| Method | Path | Description |
| --- | --- | --- |
| GET | `/overview` | Compact per-class summary |
| GET | `/class/{classId}` | Full class analytics (topics, per-student, low-activity) |
| GET | `/class/{classId}/export.csv` | CSV attachment (RFC-4180 escaped) |
| GET | `/cache` | Scheduled aggregator snapshot |
| POST | `/cache/refresh` | Force a synchronous cache refresh |
| POST | `/class/{classId}/report-jobs` | Queue an async report (202 + `jobId`) |
| GET | `/report-jobs/{jobId}` | Job status + rows |
| GET | `/report-jobs` | List jobs |
| POST | `/notifications` | Enqueue a notification (blocking-queue worker) |
| GET | `/notifications?max=20` | Drain delivered notifications |

```bash
# CSV export (token required)
curl -s -H "Authorization: Bearer $TOKEN" \
  -o class-1-analytics.csv \
  http://127.0.0.1:8081/api/analytics/class/1/export.csv
```

## AI tutor - `/api/ai`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| POST | `/ask` | any | Ask the tutor (offline fallback without API key) |
| POST | `/generate-questions` | teacher | Draft questions from a passage |

## Developer - `/api/dev`

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| GET | `/seed-summary` | developer | Counts of seeded entities |

## Classic portal (server-rendered)

| Method | Path | Description |
| --- | --- | --- |
| GET/POST | `/classic/login` | Login form + submit (HttpSession) |
| GET | `/classic/dashboard` | Role-aware dashboard |
| GET | `/classic/teacher/roster?classId=` | Teacher roster view |
| GET | `/classic/logout` | Invalidate session + redirect |

## Errors

Errors use a consistent JSON shape with `status`, `error`, `message`, `path`. Common codes:
`400` validation, `401` missing/expired token or bad login, `403` wrong role/not owner,
`404` missing resource, `409` duplicate email/class.
