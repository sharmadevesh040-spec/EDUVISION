# Demo script (about 10 minutes)

A reviewer walkthrough that touches every rubric area. Run the app first:

```powershell
cd backend; mvn -DskipTests package
cd ..
powershell -NoProfile -ExecutionPolicy Bypass -File .\start-app.ps1
```

Open <http://localhost:5173>.

Demo accounts:

| Role | Email | Password |
| --- | --- | --- |
| Teacher | `teacher@eduvision.com` | `Teacher@123` |
| Student | `student1@eduvision.com` | `Student@123` |
| Developer | `developer@eduvision.com` | `Developer@123` |

---

## 1. Authentication and roles (1 min)

1. Log in as the teacher.
2. Point out the role-aware sidebar and the user badge.
3. Open DevTools -> Application -> Local Storage: the JWT is stored, never the password.
4. Mention `GET /api/auth/me` drives permissions and the dashboard view.

## 2. Classes and roster (1 min)

1. Dashboard lists seeded classes with student/assignment counts.
2. Open a class roster: completion %, quiz average, time on task.
3. Explain that all values come from the API, not hardcoded.

## 3. AR lesson and quiz (2 min)

1. Log out, log in as `student1@eduvision.com`.
2. Open **AR lessons** -> a lesson -> the `<model-viewer>` loads a public 3D model.
3. Tap a labelled part to read its explanation.
4. Take the quiz; submit. Show the score and the class leaderboard.

## 4. Live classroom and concurrency (2 min)

1. As teacher: **Live classroom** -> **Start live session**; note the join code.
2. In a second browser profile, log in as a student -> **Live classroom** -> enter the code.
3. Back on the teacher view: joined/active counts update; the **live tracker** badge reflects the
   `ConcurrentHashMap` presence tracker (heartbeats every 20 s).
4. End the session and confirm both sides reset.

## 5. Analytics and async workflows (2 min)

1. As teacher: **Class analytics** -> charts, low-activity nudges with the "indicator only" note.
2. Click **Export CSV**; open the downloaded file (escaped names, one row per student).
3. **Class reports** -> **Generate report** -> watch status move `PENDING -> RUNNING -> DONE`.
4. Mention the server components behind this: `ScheduledExecutorService` cache,
   `ExecutorService` jobs, `BlockingQueue` notifications.

## 6. Classic portal (1 min)

1. Click **Classic portal** (or open `/classic/login`).
2. Log in; show the server-rendered dashboard and roster page.
3. Click logout; it redirects to the login page (`HttpSession` invalidated).

## 7. Code and tests (1 min)

Show in a terminal:

```powershell
cd backend
mvn test
cd ..\frontend
npm run build
git log --oneline -10
```

Point at `docs/RUBRIC-MAPPING.md` for file-level evidence and `docs/DESIGN.md` for the diagrams.

---

## Troubleshooting

- Backend not ready: check `backend/target/backend.log`; confirm port 8081 is free.
- Stale data: delete `backend/data/` and restart (dev H2 is file-based) to re-seed.
- "Session expired": log in again; tokens have a 12-hour TTL.
