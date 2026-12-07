# UR InternLink API

> **Human-Centred Design course project** · School of ICT, University of Rwanda. The design approach is described in the [web app's README](https://github.com/cyusasnave/internlink-web#human-centred-design).

Spring Boot backend for **UR InternLink**. It connects School of ICT students at the University of Rwanda with companies that offer ICT internships: one profile, many applications, and every status in one place.

The web app lives in [internlink-web](https://github.com/cyusasnave/internlink-web).

## Stack

Java 21, Spring Boot 3.3 (Web, Security, Data JPA, Validation, WebSocket/STOMP, Mail), PostgreSQL 16, Flyway, JWT (jjwt), springdoc OpenAPI, plus Testcontainers for tests.

## Run it locally

You need Java 21, Maven 3.9+ and Docker.

```bash
cp .env.example .env            # then edit the values you want to change
docker compose up -d db mailpit # Postgres on 5432, test inbox on http://localhost:8025
set -a; source .env; set +a     # load the variables into your shell
mvn spring-boot:run
```

You can also run everything in Docker with `docker compose up -d --build`. To include the web app too, clone `internlink-web` next to this folder and run `docker compose --profile full up -d --build`.

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health
- Test inbox (all emails when using mailpit): http://localhost:8025

Run the tests (Docker must be running, since Testcontainers starts Postgres):

```bash
mvn verify
```

## Environment variables

| Variable | Default | What it does |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/internlink` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `internlink` / `internlink` | Database login |
| `JWT_SECRET` | dev value | Signing key, **at least 32 characters**. Change it. |
| `JWT_EXPIRATION_MS` | `86400000` | Sign-in lifetime (24 h) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | Comma-separated web origins (also used for WebSocket) |
| `FRONTEND_URL` | `http://localhost:3000` | Used for links in emails |
| `UPLOAD_DIR` | `./uploads` | Where CVs and logos are stored |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` / `ADMIN_NAME` | `admin@internlink.local` / `Admin@12345` | First super admin, created on start if missing |
| `SEED_DEMO` | `true` | Adds demo accounts and internships to an empty database |
| `MAIL_ENABLED` | `false` | `true` sends real email over SMTP; `false` only logs it |
| `MAIL_HOST` / `MAIL_PORT` | `smtp.gmail.com` / `587` | SMTP server |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | empty | SMTP login (for Gmail, use an app password) |
| `MAIL_SMTP_AUTH` / `MAIL_STARTTLS` | `true` / `true` | Set both to `false` for mailpit |
| `MAIL_FROM` | `UR InternLink <no-reply@internlink.local>` | Sender |
| `PORT` | `8080` | HTTP port |

## Demo accounts (when `SEED_DEMO=true`)

| Role | Email | Password |
| --- | --- | --- |
| Super admin | `admin@internlink.local` (or your `ADMIN_EMAIL`) | `Admin@12345` (or your `ADMIN_PASSWORD`) |
| Coordinator (internship office) | `coordinator@ur.ac.rw` | `Coordinator@123` |
| Company (verified) | `company@inzira.rw` | `Company@123` |
| Company (verified) | `hr@akageradata.rw`, `ops@kivunetworks.rw` | `Company@123` |
| Company (waiting for verification) | `info@huyehealth.rw` | `Company@123` |
| Student | `student@ur.ac.rw` (Aline, with 2 internships in My list) | `Student@123` |
| Student | `eric@ur.ac.rw`, `divine@ur.ac.rw` | `Student@123` |

## Roles

- **Student**: builds a profile in four steps (Personal, Academic, Skills, CV), searches internships, adds them to *My list*, sends them all with *Review and send*, tracks each status, withdraws with Undo, and chats with the company.
- **Company**: posts internships once the internship office verifies it, reviews applicants, shortlists, schedules interviews, accepts or declines, and chats with students.
- **Coordinator** (School of ICT internship office): verifies companies, sees every student, internship and application, posts announcements and exports CSV reports.
- **Super admin**: everything a coordinator can do, plus every account (create staff, turn accounts off, change staff roles, delete) and the audit log.

## API overview

All endpoints are under `/api`; see Swagger for the full list.

| Area | Endpoints |
| --- | --- |
| Auth | `POST /auth/register/student`, `/auth/register/company`, `/auth/login`, `/auth/forgot-password`, `/auth/reset-password`, `/auth/verify-email` |
| Account | `GET/PATCH /account`, `POST /account/password`, `GET /notifications`, `GET /announcements` |
| Public | `GET /meta`, `/internships`, `/internships/{id}`, `/stats/public`, `/announcements/public` |
| Student | `/student/dashboard`, `/student/profile` (+ `/skills`, `/cv`), `/student/list` (+ `/send`), `/student/saved`, `/student/applications` (+ `/withdraw`, `/undo-withdraw`) |
| Company | `/company/dashboard`, `/company/profile` (+ `/logo`), `/company/internships` (+ `/close`, `/reopen`), `/company/applications` (+ `/status`, `/interview`, `/shortlist`, `/cv`) |
| Messages | `/messages/threads`, `/messages/threads/{applicationId}`, `/messages/unread-count` |
| Office | `/manage/stats`, `/manage/companies` (+ `/verify`, `/reject`), `/manage/students`, `/manage/internships`, `/manage/applications`, `/manage/announcements`, `/manage/export/{applications,placements,students,companies,internships}.csv` |
| Super admin | `/admin/users` (+ `/enable`, `/disable`, `/role`), `/admin/audit` |

### Live updates (WebSocket)

STOMP over a plain WebSocket at `ws://localhost:8080/ws`. Send `Authorization: Bearer <token>` in the CONNECT frame, then subscribe to:

- `/user/queue/messages`: new chat messages
- `/user/queue/notifications`: new notifications
- `/user/queue/read`: the other side read your messages
