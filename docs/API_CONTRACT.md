# API Contract

This is the agreed interface between the React frontend and the three backend services, and
between interaction-service and job-service. `docs/PROJECT_SPEC.md` defines the business
behaviour; this file pins down the details the spec leaves open. Where they differ, this file
wins and the difference is listed under [Decisions beyond the spec](#decisions-beyond-the-spec).

## Conventions

| Topic | Rule |
| --- | --- |
| Base path | Every endpoint starts with `/api`. |
| Format | JSON request and response bodies, UTF-8. |
| Dates | `postedDate` is an ISO date (`2026-10-09`). Timestamps are ISO-8601 instants, written in UTC (`2026-10-09T10:30:00Z`). |
| Time zone | The business time zone is `Australia/Brisbane` (`APP_TIME_ZONE`). It decides which day is "today" and is the zone the frontend displays times in. Instants on the wire stay in UTC; only their presentation uses the business zone. |
| Enums | Sent as names (`FULL_TIME`), never as the integer codes stored in the database. |
| Money | `salaryMin` / `salaryMax` are annual amounts as JSON numbers, or `null` when not advertised. |
| Authentication | `Authorization: Bearer <token>`. Required on **every** endpoint except `POST /api/auth/register`, `POST /api/auth/login` and `/actuator/health/**`. |
| Authorisation | `ADMIN` is required only where stated. The check is done by the backend from the token's `role` claim. |

### Access token

HS256 JWT signed with the shared `JWT_SECRET`. Each service verifies it locally.

| Claim | Value |
| --- | --- |
| `iss` | `job-skill-platform` |
| `sub` | User id as a string, e.g. `"42"` |
| `role` | `USER` or `ADMIN` |
| `iat`, `exp` | Issued-at and expiry; lifetime is 604800 seconds (7 days, `JWT_TTL`) |

### Error response

Every error from every service has this shape.

```json
{
  "timestamp": "2026-10-09T10:30:00Z",
  "status": 404,
  "error": "JOB_NOT_FOUND",
  "message": "Job posting 123 does not exist",
  "path": "/api/jobs/123",
  "fieldErrors": [{ "field": "title", "message": "must not be blank" }]
}
```

`fieldErrors` is present only on request-validation failures.

| Status | `error` | When |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Invalid body, parameter or reference to a non-existent role/skill in a request body |
| 401 | `UNAUTHENTICATED` | Missing, malformed, expired or wrongly signed token |
| 401 | `INVALID_CREDENTIALS` | Wrong email or password at login |
| 403 | `FORBIDDEN` | Authenticated but lacking the required role |
| 404 | `USER_NOT_FOUND`, `JOB_NOT_FOUND`, `ROLE_NOT_FOUND`, `NOT_FOUND` | Resource or path does not exist |
| 409 | `EMAIL_ALREADY_REGISTERED`, `FAVOURITE_ALREADY_EXISTS` | Uniqueness conflict |
| 500 | `INTERNAL_ERROR` | Unexpected failure; the message never contains internal details |
| 503 | `JOB_SERVICE_UNAVAILABLE` | interaction-service could not reach job-service |

### Pagination

```json
{ "content": [], "page": 0, "size": 20, "totalElements": 10000, "totalPages": 500 }
```

`page` is zero-based (default `0`). `size` defaults to `20`, minimum `1`, maximum `100`.

---

## User service (port 8081)

### `POST /api/auth/register` — public

```json
{ "email": "user@example.com", "password": "Password123", "displayName": "Kiki" }
```

| Field | Rule |
| --- | --- |
| `email` | Required, valid email, at most 255 characters. Stored and compared lower-case. |
| `password` | Required, 8 to 72 characters (72 is BCrypt's limit). |
| `displayName` | Required, not blank, at most 100 characters. |

`201 Created` with a [User](#user). New accounts always get role `USER`.
`409 EMAIL_ALREADY_REGISTERED` if the email is taken.

### `POST /api/auth/login` — public

```json
{ "email": "user@example.com", "password": "Password123" }
```

`200 OK`:

```json
{
  "accessToken": "...",
  "expiresIn": 604800,
  "user": { "id": 1, "email": "user@example.com", "displayName": "Kiki", "role": "USER" }
}
```

`401 INVALID_CREDENTIALS` for an unknown email or a wrong password (same response for both).

### `GET /api/users/me`

`200 OK` with the caller's [User](#user), read from the database using the token's `sub`.
`404 USER_NOT_FOUND` if the account no longer exists.

### User

```json
{ "id": 1, "email": "user@example.com", "displayName": "Kiki", "role": "USER" }
```

### Bootstrap administrator

There is no API that grants `ADMIN`. On startup user-service creates one administrator from
`ADMIN_EMAIL`, `ADMIN_PASSWORD` and `ADMIN_DISPLAY_NAME` if no account with that email exists.
If `ADMIN_EMAIL` or `ADMIN_PASSWORD` is blank, nothing is created.

---

## Job service (port 8082)

### JobSummary

Used in lists, in the batch lookup and as the base of JobDetail.

```json
{
  "id": 12,
  "title": "Backend Developer",
  "roleId": 1,
  "roleName": "Backend Developer",
  "companyId": 7,
  "companyName": "ABC Technology",
  "location": "Sydney",
  "salaryMin": 110000,
  "salaryMax": 140000,
  "employmentType": "FULL_TIME",
  "postedDate": "2026-10-01",
  "skills": [{ "id": 1, "name": "Java" }, { "id": 11, "name": "Spring Boot" }]
}
```

`skills` is ordered by skill name. `employmentType` is one of `FULL_TIME`, `PART_TIME`,
`CONTRACT`, `CASUAL`.

### JobDetail

All JobSummary fields plus `"description": "..."` (may be `null`).

### `GET /api/jobs` — search

| Parameter | Meaning |
| --- | --- |
| `keyword` | Case-insensitive match by word: a word in the job title or in the company name starts with the keyword, or the job requires a skill whose name contains the keyword as whole words. The description is not searched |
| `location` | Case-insensitive substring match on location |
| `skill` | Exact skill name, case-insensitive (e.g. `Java`) |
| `minSalary` | Keeps jobs whose `salaryMin` is at least this value; jobs without a salary are excluded |
| `employmentType` | Enum name |
| `page`, `size` | See [Pagination](#pagination) |

All filters are optional and combined with AND. Blank values are ignored.

The keyword is treated as one phrase and never matches inside a word: `java` finds titles such
as "Java Developer" and jobs requiring the skill Java, but not JavaScript; `ai` finds
"AI Engineer" and the skill "AI Agents", but not "Retail". In titles and company names a word
begins after a space, `(`, `-` or `/`; in skill names words are separated by spaces.
Sorted by `postedDate` descending, then `id` descending.
`200 OK` with a page of [JobSummary](#jobsummary). Unknown `employmentType` gives `400`.

### `GET /api/jobs/recent`

Optional `limit` (default `10`, 1 to 50). `200 OK` with an array of [JobSummary](#jobsummary),
newest `postedDate` first.

### `GET /api/jobs/{id}`

`200 OK` with a [JobDetail](#jobdetail). `404 JOB_NOT_FOUND`.

### `POST /api/jobs` — ADMIN

```json
{
  "roleId": 1,
  "title": "Backend Developer",
  "companyName": "ABC Technology",
  "location": "Sydney",
  "salaryMin": 110000,
  "salaryMax": 140000,
  "employmentType": "FULL_TIME",
  "postedDate": "2026-10-01",
  "description": "...",
  "skillIds": [1, 11, 18]
}
```

| Field | Rule |
| --- | --- |
| `roleId` | Required; must exist |
| `title` | Required, not blank, at most 200 characters |
| `companyName` | Required, not blank, at most 200 characters. Matched to an existing company by trimmed, case-insensitive name; a new company is created if there is no match |
| `location` | Required, not blank, at most 150 characters |
| `salaryMin`, `salaryMax` | Optional, each at least 0. If both are given, `salaryMax` must be at least `salaryMin` |
| `employmentType` | Required enum name |
| `postedDate` | Required |
| `description` | Optional, at most 10000 characters |
| `skillIds` | Required array (may be empty), no nulls; every id must exist. Duplicates are ignored |

`201 Created` with the [JobDetail](#jobdetail). The posting, a newly created company and the
skill links are written in one transaction. `400 VALIDATION_ERROR` for rule violations,
including an unknown `roleId` or skill id. `403 FORBIDDEN` for a non-admin caller.

### `PUT /api/jobs/{id}` — ADMIN

Same body and rules as create; replaces every field and the full set of skills in one
transaction. `200 OK` with the [JobDetail](#jobdetail). `404 JOB_NOT_FOUND`.

Create and update both evict the three dashboard caches.

### Lookups

| Endpoint | Response (array, sorted by name) |
| --- | --- |
| `GET /api/roles` | `{ "id": 1, "name": "Backend Developer", "category": "SOFTWARE_DEVELOPMENT" }` |
| `GET /api/skills` | `{ "id": 1, "name": "Java", "category": "PROGRAMMING_LANGUAGE" }` |
| `GET /api/companies` | `{ "id": 7, "name": "ABC Technology", "industry": "Software" }` (`industry` may be `null`) |

### Analytics

"Today" is the current date in the business time zone (Brisbane). The **current period** is the 30 days ending today
(`today-29 .. today`); the **previous period** is the 30 days before that
(`today-59 .. today-30`).

`growthRate = (currentCount - previousCount) / previousCount`, as a fraction rounded to four
decimal places (`0.18` means +18%). When `previousCount` is `0` and `currentCount` is positive
the role is **new**: `growthRate` is `null` and `isNew` is `true`.

#### `GET /api/roles/popular` — cached

Top 10 roles by number of postings over all data, most postings first. There are 11 roles, so
the one with the fewest postings is not listed.

```json
[{ "roleId": 1, "roleName": "Backend Developer", "jobCount": 1420 }]
```

#### `GET /api/roles/trending` — cached

Up to 10 roles. New roles come first (by `currentCount` descending), then the rest by
`growthRate` descending. Roles with no postings in either period are omitted.

```json
[{ "roleId": 3, "roleName": "Data Engineer", "currentCount": 236, "previousCount": 200, "growthRate": 0.18, "isNew": false }]
```

#### `GET /api/skills/popular` — cached

Top 10 skills by number of postings that require them.

```json
[{ "skillId": 2, "skillName": "Python", "category": "PROGRAMMING_LANGUAGE", "jobCount": 1830 }]
```

#### `GET /api/roles/compare?ids=3,7`

Exactly two distinct role ids; anything else is `400 VALIDATION_ERROR`. An unknown id is
`404 ROLE_NOT_FOUND`. Not cached. `roles` is in the order requested.

```json
{
  "roles": [
    {
      "roleId": 3,
      "roleName": "Data Engineer",
      "jobCount": 1280,
      "averageSalary": 135000.00,
      "currentCount": 236,
      "previousCount": 200,
      "growthRate": 0.18,
      "isNew": false,
      "topSkills": [{ "skillId": 2, "skillName": "Python", "jobCount": 1100 }]
    }
  ]
}
```

- `averageSalary`: mean of `(salaryMin + salaryMax) / 2` over the role's postings that have
  both bounds, rounded to two decimals; `null` if none do.
- `topSkills`: the role's three most required skills, most required first.

#### Cache

| Key | Endpoint |
| --- | --- |
| `dashboard:popular-roles` | `GET /api/roles/popular` |
| `dashboard:trending-roles` | `GET /api/roles/trending` |
| `dashboard:popular-skills` | `GET /api/skills/popular` |

TTL 5 minutes. Any Redis failure (read, write or evict) is logged and the request is answered
from MySQL. Creating or updating a job evicts all three keys.

### `POST /api/internal/jobs/batch` — service-to-service

Called by interaction-service with the end user's token forwarded. Not routed by the public
load balancer.

```json
{ "ids": [12, 45, 81] }
```

`ids`: required, 1 to 200 entries, no nulls. `200 OK` with an array of
[JobSummary](#jobsummary) for the ids that exist, in no guaranteed order; unknown ids are
silently left out. Must load everything in a fixed number of queries, not one per id.

---

## Interaction service (port 8083)

Everything here is scoped to the caller: the user id always comes from the token, never from
the request.

### `POST /api/interactions/favourites/{jobId}`

`201 Created`:

```json
{ "jobId": 12, "createdAt": "2026-10-09T10:30:00Z" }
```

The job's existence is confirmed with one batch-lookup call first.
`404 JOB_NOT_FOUND`, `409 FAVOURITE_ALREADY_EXISTS`, `503 JOB_SERVICE_UNAVAILABLE`.

### `GET /api/interactions/favourites`

The caller's 100 most recent favourites, newest first, each with displayable job data obtained
through **one** batch call to job-service.

```json
[{ "jobId": 12, "createdAt": "2026-10-09T10:30:00Z", "job": { "...": "JobSummary" } }]
```

An entry whose job is no longer returned by job-service is left out.
`503 JOB_SERVICE_UNAVAILABLE` if job-service cannot be reached. An empty list makes no call.

### `GET /api/interactions/favourites/ids`

`200 OK` with the ids of all the caller's favourite jobs, e.g. `[12, 45, 81]`. Makes no call to
job-service; the frontend uses it to draw the favourite toggle.

### `DELETE /api/interactions/favourites/{jobId}`

`204 No Content`, also when the job was not a favourite (idempotent).

### `POST /api/interactions/history/{jobId}`

Records a view: inserts on the first view, otherwise updates `lastViewedAt`. Implemented as a
single atomic upsert. Does not call job-service.

`200 OK`:

```json
{ "jobId": 12, "lastViewedAt": "2026-10-09T10:30:00Z" }
```

### `GET /api/interactions/history`

The caller's 100 most recently viewed jobs, most recent first. Same enrichment and failure
behaviour as the favourites list.

```json
[{ "jobId": 12, "lastViewedAt": "2026-10-09T10:30:00Z", "job": { "...": "JobSummary" } }]
```

### `DELETE /api/interactions/history/{jobId}`

`204 No Content`, idempotent.

---

## Routing

The frontend calls one origin and paths are routed by prefix. In development the Vite dev
server proxies them; in the cloud an Ingress does.

| Prefix | Target |
| --- | --- |
| `/api/auth`, `/api/users` | user-service |
| `/api/jobs`, `/api/roles`, `/api/skills`, `/api/companies` | job-service |
| `/api/interactions` | interaction-service |
| `/api/internal` | not exposed publicly |
| everything else | frontend |

## Decisions beyond the spec

| Decision | Reason |
| --- | --- |
| Added `GET /api/roles`, `GET /api/skills`, `GET /api/companies` | The comparison page and the admin job form need the lists to choose from |
| Added `GET /api/interactions/favourites/ids` | Lets the UI show favourite state without a cross-service call |
| All endpoints except register and login require a token | Matches the spec's list of what a registered `USER` can do; simplest rule to reason about |
| The admin form sends `companyName`, not a company id | Lets an admin add a job for a company that does not exist yet |
| Favourites and history lists return at most 100 entries, unpaginated | Bounds the size of the batch call |
| Adding a favourite verifies the job exists; recording a view does not | A favourite is a deliberate action worth validating; a view happens on every page load |
| `idx_favourites_user_created (user_id, created_at)` replaces the spec's `idx_favourites_user (user_id)` | The spec's index duplicates the leading column of the unique key; this one serves the newest-first listing |
| Trending puts new roles first with `growthRate: null` | Avoids dividing by zero while still surfacing them |
| No logout endpoint | Tokens are stateless; the frontend discards the token |
| `keyword` matches words in the title, company name and skill names, not substrings and not the description | Requested by the project owner. Substring matching made short keywords useless: `ai` matched "Retail" and "maintain" |
| Added an eleventh role, AI Engineer, and six AI skills (LLM, LangChain, RAG, Prompt Engineering, AI Agents, Vector Database) | Requested by the project owner, to show demand for AI agent work. The dashboard rankings still list the top 10, so one role is not shown in each |
| Access tokens last 7 days instead of the spec's 1 hour | Requested by the project owner. There is no refresh token, so the token lifetime is how long a user stays signed in. The cost: a token cannot be revoked, and a role change takes effect only at the next login |
| "Today" is the Brisbane date, not the server's or UTC's | Requested by the project owner. Containers usually run in UTC, where the date changes at 10 am Brisbane time |
