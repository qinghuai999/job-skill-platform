# Job Skill Analysis Platform

A web application that analyses job postings: which roles are advertised most, which are
growing fastest, which skills are in demand, and how two career directions compare. Users can
search and save jobs; administrators maintain the postings.

The backend is three independent Spring Boot microservices, each owning its own MySQL schema.
The frontend is a React single-page application.

```text
                     React frontend
                           |
        +------------------+------------------+
        |                  |                  |
   user-service       job-service    interaction-service
   (accounts, JWT)   (jobs, search,   (favourites, history)
        |             analytics)              |
        |                  |   <--- REST ---  |
     user_db            job_db          interaction_db
                           |
                         Redis (analytics cache)
```

| Component | Port | Responsibility |
| --- | --- | --- |
| `frontend` | 5173 (dev) | React + TypeScript single-page application |
| `user-service` | 8081 | Register, login, issue JWT access tokens |
| `job-service` | 8082 | Job postings, search, dashboard analytics, role comparison, admin job management |
| `interaction-service` | 8083 | Favourites and browsing history; fetches job details from job-service |
| MySQL 8.4 | 3306 | Three schemas, one per service, each with its own restricted account |
| Redis 7 | 6379 | Cache for the three dashboard analytics endpoints |

Documentation:

- [docs/API_CONTRACT.md](docs/API_CONTRACT.md): every endpoint, request, response and error.
- [docs/ENGINEERING_NOTES.md](docs/ENGINEERING_NOTES.md): conventions used in the backend code.
- [docs/PROJECT_SPEC.md](docs/PROJECT_SPEC.md): the business and architecture specification.
- [database/seed/README.md](database/seed/README.md): the synthetic dataset.

Deployment:

- [deploy/Deployment_Commands.ipynb](deploy/Deployment_Commands.ipynb): every command used to build, deploy and demonstrate the application on GKE, with comments.
- [k8s/](k8s/): Kubernetes manifests for the configuration, MySQL, Redis, the four applications, autoscaling and the Ingress.
- Dockerfiles: [user-service](user-service/Dockerfile), [job-service](job-service/Dockerfile), [interaction-service](interaction-service/Dockerfile), [frontend](frontend/Dockerfile) (with [frontend/nginx.conf](frontend/nginx.conf)).

AI declaration:

- [AI Declaration.md](AI%20Declaration.md): which AI and machine translation tools were used, where, and what I did myself.

## Prerequisites

- JDK 17 or newer (Maven is not required; each service ships the Maven Wrapper)
- Node.js 20 or newer
- Docker with Docker Compose

## Run locally

All commands start from the repository root.

```bash
# 1. Create your local configuration, then edit .env and replace every "change-me" value.
#    JWT_SECRET must be at least 32 characters. Set MYSQL_PORT if 3306 is already in use.
cp .env.example .env

# 2. Start MySQL and Redis. On first start MySQL creates the three schemas and accounts.
#    -d runs the containers in the background.
docker compose up -d

# 3. Start the three services, each in its own terminal.
#    Each one migrates its own schema with Flyway on startup.
(cd user-service && ./mvnw spring-boot:run)
(cd job-service && ./mvnw spring-boot:run)
(cd interaction-service && ./mvnw spring-boot:run)

# 4. Load the synthetic dataset (about 10,000 job postings) into job_db.
#    Run it after job-service has started once, so the tables exist.
./database/seed/load_seed.sh

# 5. Start the frontend and open http://localhost:5173
(cd frontend && npm install && npm run dev)
```

Sign in as the administrator with `ADMIN_EMAIL` / `ADMIN_PASSWORD` from your `.env`, or
register a normal account from the login page.

Posting dates in the dataset are relative to the day it is loaded (Brisbane date), because the trend analytics
compare the last 30 days with the 30 days before. Re-run step 4 to refresh them. Loading
replaces every company and job posting, including ones added through the admin form.

## Tests

Backend tests start MySQL (and Redis for job-service) in Docker through Testcontainers.

```bash
(cd user-service && ./mvnw test)
(cd job-service && ./mvnw test)
(cd interaction-service && ./mvnw test)
(cd frontend && npm test -- --run)
```

## Configuration

Nothing environment-specific is hard-coded. Each service reads environment variables; for
local development they come from the root `.env` file, which is never committed.

| Variable | Used by | Purpose |
| --- | --- | --- |
| `JWT_SECRET` | all services | HS256 signing key shared by the three services (at least 32 bytes) |
| `JWT_TTL` | user-service | Optional. How long a login lasts, as an ISO-8601 duration (default `P7D`, 7 days) |
| `APP_TIME_ZONE` | all services | Optional. Business time zone: decides which day is "today" and the zone of log timestamps (default `Australia/Brisbane`) |
| `USER_DB_URL`, `USER_DB_USERNAME`, `USER_DB_PASSWORD` | user-service | Connection to `user_db` |
| `JOB_DB_URL`, `JOB_DB_USERNAME`, `JOB_DB_PASSWORD` | job-service | Connection to `job_db` |
| `INTERACTION_DB_URL`, `INTERACTION_DB_USERNAME`, `INTERACTION_DB_PASSWORD` | interaction-service | Connection to `interaction_db` |
| `REDIS_HOST`, `REDIS_PORT` | job-service | Analytics cache |
| `DASHBOARD_CACHE_TTL` | job-service | Optional. Lifetime of cached analytics as an ISO-8601 duration (default `PT5M`) |
| `JOB_SERVICE_URL` | interaction-service | Base URL of job-service |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_DISPLAY_NAME` | user-service | Administrator created on first startup |
| `SERVER_PORT` | all services | HTTP port (defaults 8081, 8082, 8083) |
| `MYSQL_ROOT_PASSWORD`, `MYSQL_PORT` | docker compose | Local MySQL container |

The `*_DB_URL` defaults point at `localhost:${MYSQL_PORT}`. Keep the two query parameters
(`connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`) when overriding a URL.

## Notes for deployment

The services are written to run as stateless containers behind a load balancer:

- No server-side sessions: every request is authenticated by a JWT that each service verifies
  locally, so any replica can serve any request.
- No state on the local file system.
- Health endpoints for probes: `/actuator/health/liveness` and `/actuator/health/readiness`.
- Graceful shutdown is enabled, so in-flight requests finish during a rolling update.
- Flyway takes a database lock while migrating, so several replicas can start at once.
- Redis is optional at runtime: if it is unreachable, analytics are computed from MySQL.
- Time does not depend on the container's zone: "today", log timestamps and displayed times use
  `APP_TIME_ZONE` (default `Australia/Brisbane`). If you change it, build the frontend with the
  same value in `VITE_TIME_ZONE` and adjust the offset in `database/seed/generate_seed.py`.
- Route by path prefix as listed in [docs/API_CONTRACT.md](docs/API_CONTRACT.md#routing);
  `/api/internal` must not be reachable from outside.

## Repository layout

```text
frontend/               React application
user-service/           Spring Boot service, owns user_db
job-service/            Spring Boot service, owns job_db
interaction-service/    Spring Boot service, owns interaction_db
database/init/          Creates the schemas and per-service accounts in the MySQL container
database/seed/          Synthetic dataset generator, generated SQL and loader
docs/                   Specification, API contract, engineering notes
k8s/                    Kubernetes manifests for GKE: configuration, MySQL, Redis, the four components, HPA, Ingress
deploy/                 Deployment_Commands.ipynb: every command used to build, deploy and demonstrate on GKE, with explanations
docker-compose.yml      Local MySQL and Redis
```
