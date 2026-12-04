# AR EduVision frontend

React + TypeScript + Vite single-page app for the AR EduVision platform.

## Scripts

```bash
npm ci          # install exact dependency tree
npm run dev     # Vite dev server (default http://localhost:5173)
npm run build   # tsc -b type-check + production build into dist/
npm run preview # serve the production build locally
```

## API wiring

- In development Vite proxies `/api` (and `/classic`) to `http://127.0.0.1:8081`; see `vite.config.ts`.
- A small dev-only mock plugin answers `/api/health` and a few endpoints when the real backend
  is not running, so the UI still renders for design work.
- All authenticated calls go through `src/api/client.ts`, which attaches the JWT
  (`Authorization: Bearer ...`) from `localStorage` and handles 401 by redirecting to `/login`.

## Structure

```
src/
├─ api/          client.ts (fetch wrapper, downloadFile), useApi hook, DTO types
├─ components/   AppShell, DataTable, charts, cards, banners
├─ pages/        role dashboards, AR viewer, quiz, live classroom, analytics, reports
└─ utils/        formatting helpers
```

## Key screens

| Route | Purpose |
| --- | --- |
| `/teacher` | Teacher dashboard: classes, roster, assignments |
| `/teacher/analytics` | Engagement analytics + CSV export |
| `/teacher/reports` | Asynchronous report jobs and CSV download |
| `/teacher/live` | Start a live session, join code, student presence |
| `/student` | Student dashboard and assignments |
| `/student/live` | Join a live session with a code |
| `/classic/login` | Server-rendered classic portal (Servlet + HttpSession) |

Build output is static; `vercel.json` at the repo root rewrites unknown paths to `index.html`.
