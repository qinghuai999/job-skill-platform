# Cloud-based Job Skill Analysis Platform

## Business and Database Design / Codex Development Specification V3

> **Scope of this stage**: this document only defines the business features, microservice boundaries, database tables, core APIs, permission rules and Codex implementation requirements.\
> **Not implemented yet**: Kubernetes, GKE, Cloud SQL HA, self-managed MySQL HA, Ingress, cloud deployment and the final infrastructure cost. These will be designed separately after the business features are stable.\
> **Goal**: first build a system that runs completely on a local machine with React + Spring Boot + MySQL + Redis, and only then move on to containerisation and Kubernetes.

------------------------------------------------------------------------

# 1. Project Background

This project is a **Cloud-based Job Skill Analysis Platform**.

The system is not just a CRUD website for job postings. Based on job posting data, it provides users with:

-   Browsing and searching job postings
-   Popular role analysis
-   Role trend analysis
-   Popular skill analysis
-   Comparison between different career directions
-   Favourite jobs and browsing history
-   Job data maintenance by administrators

The system will finally be deployed to the cloud as a Cloud Computing Type I Project, using microservices, Docker, Kubernetes, load balancing, multiple replicas, rolling updates and other technologies.

However, the current development stage should first complete **the business system itself**, and must not couple Kubernetes logic into the business code too early.

------------------------------------------------------------------------

# 2. Core Goals of the Project

The system mainly answers the following questions:

1.  What job postings are currently available?
2.  Which jobs can users find by keyword, location, skill, salary and other conditions?
3.  Which career directions currently have the most job postings?
4.  Which career directions have grown fastest recently?
5.  Which skills are in the highest demand in the market?
6.  How do two career directions differ in number of postings, salary, trend and skill demand?
7.  Which jobs can users save as favourites?
8.  Which jobs has a user viewed recently?
9.  How do administrators add and edit job postings?

------------------------------------------------------------------------

# 3. User Roles

The system has only two roles.

## 3.1 USER

A normal registered user.

Can:

-   Register
-   Log in
-   View their own profile
-   Browse the Dashboard
-   Search jobs
-   Filter jobs
-   View job details
-   Compare career directions
-   Save jobs as favourites
-   Remove favourites
-   View the favourites list
-   Record browsing history
-   View browsing history
-   Delete browsing history

Cannot:

-   Add jobs
-   Edit jobs
-   Delete jobs
-   Change user roles

------------------------------------------------------------------------

## 3.2 ADMIN

An administrator has all the abilities of USER, and can also:

-   Add a Job Posting
-   Edit a Job Posting
-   Maintain the Skills linked to a job

The administrator features are built into the Job pages. There is no separate, fully independent admin system.

For example:

Normal USER:

``` text
Jobs
------------------------------------------------
Backend Developer     Sydney      $100k-$130k
Data Engineer         Melbourne   $110k-$140k
```

ADMIN:

``` text
Jobs                                      [+ Add Job]
------------------------------------------------------
Backend Developer     Sydney      $100k-$130k   [Edit]
Data Engineer         Melbourne   $110k-$140k   [Edit]
```

Showing or hiding buttons in the frontend only improves the UI. **The real ADMIN permission must be checked by the backend.**

------------------------------------------------------------------------

# 4. Final Business Modules

The system is divided into six main business modules.

## 4.1 Authentication

Features:

-   Register
-   Login
-   Get Current User

Uses JWT.

After a successful login, an Access Token is returned.

Initial version:

``` text
Access Token TTL = 7 days
```

Not implemented yet:

-   Refresh Token
-   Redis Session
-   OAuth
-   Third-party login

The backend must verify:

-   JWT Signature
-   Expiration
-   User ID
-   Role

------------------------------------------------------------------------

# 5. Dashboard

The Dashboard is the entry point to the data analysis of the platform.

The home page contains four independent widgets.

``` text
+---------------------------------------------------+
| Job Skill Analysis Dashboard                     |
+---------------------------------------------------+

+----------------------+ +--------------------------+
| Popular Roles        | | Trending Roles           |
| 1 Backend Developer  | | 1 Data Engineer +18%    |
| 2 Data Engineer      | | 2 DevOps +14%           |
+----------------------+ +--------------------------+

+----------------------+ +--------------------------+
| Popular Skills       | | Recent Job Postings      |
| Java                 | | Backend Developer        |
| Python               | | Data Engineer            |
| AWS                  | | DevOps Engineer          |
+----------------------+ +--------------------------+
```

The four widgets each call their own API.

The frontend should send the requests in parallel instead of waiting for them one by one:

``` text
Popular Roles
Trending Roles
Popular Skills
Recent Jobs
```

If one widget's request fails, the whole Dashboard must not go blank.

------------------------------------------------------------------------

## 5.1 Popular Roles

Definition:

> Sorted by the number of Job Postings within the given statistical range.

For example:

``` text
Backend Developer      1420
Data Engineer          1280
DevOps Engineer         950
Frontend Developer      870
```

Main data:

``` text
job_postings
GROUP BY role_id
COUNT(*)
```

------------------------------------------------------------------------

## 5.2 Trending Roles

Trending is not the same as Popular.

Popular:

> The highest total number of postings.

Trending:

> The fastest growth in a recent period compared with the period before it.

Suggested V1 definition:

``` text
current period  = last 30 days
previous period = the 30 days before that
```

"Today" is the date in the business time zone, Australia/Brisbane. Log timestamps and the times shown in the UI also use this time zone, and they do not change with the time zone of the server or container.

Growth rate:

``` text
growthRate =
(currentCount - previousCount)
/
previousCount
```

If previousCount = 0, division by zero must be avoided.

Possible approaches:

-   When previousCount = 0 and currentCount \> 0, mark the role separately as new
-   Or require previousCount \> 0 in the ranking

Keep the logic clear when implementing it.

------------------------------------------------------------------------

## 5.3 Popular Skills

Counts how many times each Skill appears in job postings.

For example:

``` text
Python       1830
SQL          1650
AWS          1420
Java         1300
Docker       1120
```

Mainly through:

``` text
job_posting_skills
JOIN skills
GROUP BY skill_id
COUNT(*)
```

------------------------------------------------------------------------

## 5.4 Recent Job Postings

Ordered by:

``` text
posted_date DESC
```

Returns the most recent job postings.

Returns the first 10 by default.

------------------------------------------------------------------------

# 6. Job Search

The Jobs page provides the complete list of job postings.

Supports:

-   Pagination
-   Keyword Search
-   Location
-   Skill
-   Minimum Salary
-   Employment Type

Example:

``` text
Keyword: backend
Location: Sydney
Skill: Java
Min Salary: 100000
Employment Type: FULL_TIME
```

Returns:

``` text
Backend Developer
ABC Technology
Sydney
$110,000 - $140,000
Java / Spring Boot / AWS
```

------------------------------------------------------------------------

## 6.1 Keyword Search

The keyword can match:

-   title (the start of a word in the job title)
-   company_name (the start of a word in the company name)
-   skill (a whole word in the name of a skill the job requires)

The keyword is matched by word, never inside a word, and the description is not searched: with substring matching, short keywords hit unrelated content, for example "ai" would match "Retail" and "maintain".

V1 uses SQL LIKE.

Elasticsearch is not needed.

------------------------------------------------------------------------

## 6.2 Pagination

Returning all Job Postings at once is not allowed.

Recommended:

``` text
page = 0
size = 20
```

The response must contain at least:

``` json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 10000,
  "totalPages": 500
}
```

------------------------------------------------------------------------

# 7. Job Details

Clicking a job opens its detail page.

Shows:

-   Job Title
-   Role
-   Company
-   Location
-   Salary
-   Employment Type
-   Posted Date
-   Description
-   Required Skills

For example:

``` text
Backend Developer
ABC Technology

Sydney
$110,000 - $140,000
Full Time

Skills
Java
Spring Boot
MySQL
Docker
AWS

Description
...
```

When a logged-in user opens Job Details, the frontend should notify the Interaction Service to record one view.

------------------------------------------------------------------------

# 8. Role Comparison

This is an important feature that makes this project different from a normal job CRUD system.

The user selects two career directions:

``` text
Backend Developer
VS
Data Engineer
```

Comparison:

  Metric             Backend Developer   Data Engineer
  ---------------- ------------------- ---------------
  Job Count                       1420            1280
  Average Salary                \$125k          \$135k
  30-day Growth                   +10%            +18%
  Top Skill 1                     Java          Python
  Top Skill 2              Spring Boot             SQL
  Top Skill 3                      AWS           Spark

The frontend should not call many APIs separately and combine the results itself.

The Job Service provides one Comparison API, and the aggregation is done in the backend.

------------------------------------------------------------------------

# 9. Favourites

A logged-in user can save a Job Posting as a favourite.

Rules:

-   The same user cannot save the same job twice
-   A favourite only stores the Job ID and does not copy the job details
-   Job details belong to the Job Service
-   The Interaction Service must not read the Job Service's database directly

Flow:

``` text
User
  |
  v
Interaction Service
  |
  | query interaction_db
  v
[jobId=12, jobId=45, jobId=81]
  |
  | one batch REST request
  v
Job Service
  |
  v
Job Details
  |
  v
Interaction Service combines result
  |
  v
Frontend
```

Must avoid:

``` text
for each jobId:
    GET /jobs/{jobId}
```

That is, N+1 requests.

Should use:

``` text
POST /internal/jobs/batch
```

This gets all Job Details in one request.

------------------------------------------------------------------------

# 10. Browsing History

When a logged-in user views Job Details:

``` text
POST /history/{jobId}
```

If it is the first view:

``` text
INSERT
```

If the user has viewed it before:

``` text
UPDATE last_viewed_at
```

So one user keeps only one history entry for the same Job.

Sorted by:

``` text
last_viewed_at DESC
```


Like Favourite:

The Interaction Service only stores:

``` text
user_id
job_posting_id
last_viewed_at
```

It does not copy the Job Title, Company, Salary or other information.

------------------------------------------------------------------------

# 11. Admin Job Management

ADMIN can:

## Add Job

Fill in:

-   Role
-   Title
-   Company
-   Location
-   Salary Min
-   Salary Max
-   Employment Type
-   Posted Date
-   Description
-   Skills

After a Job Posting is created, the matching `job_posting_skills` links are created at the same time.

The whole operation must use a database transaction inside the Job Service.

------------------------------------------------------------------------

## Update Job

ADMIN can edit:

-   Role
-   Title
-   Company
-   Location
-   Salary
-   Employment Type
-   Posted Date
-   Description
-   Skills

If the Skills are changed, the link table must be updated as well.

Recommended, in one Transaction:

``` text
update job_postings
delete old job_posting_skills
insert new job_posting_skills
commit
```

If anything fails, roll back.

------------------------------------------------------------------------

# 12. Microservice Boundaries

The backend is fixed as three business microservices.

``` text
                    React Frontend
                           |
        +------------------+------------------+
        |                  |                  |
        v                  v                  v
   User Service       Job Service      Interaction Service
        |                  |                  |
        v                  v                  v
     user_db            job_db         interaction_db
```

------------------------------------------------------------------------

# 13. User Service

Responsible for:

``` text
Authentication
User Account
Authorization Identity
```

Main features:

``` text
Register
Login
Current User
```

Not responsible for:

``` text
Jobs
Skills
Favourite
History
Analytics
```

------------------------------------------------------------------------

# 14. Job Service

This is the most central service of the business.

Responsible for:

``` text
Job Posting
Job Role
Skill
Job Search
Dashboard Analytics
Role Comparison
Admin Job Management
```

It owns:

``` text
job_db
```

Only the Job Service can access job_db directly.

------------------------------------------------------------------------

# 15. Interaction Service

Responsible for:

``` text
Favourite
Browsing History
```

Owns:

``` text
interaction_db
```

The Interaction Service can call the Job Service through REST.

But this is not allowed:

``` text
Interaction Service
        |
        X
        |
      job_db
```

This is a boundary that the microservice design must keep.

------------------------------------------------------------------------

# 16. Overall Database Design

Logically there are three Databases / Schemas:

``` text
MySQL Instance
|
+-- user_db
|
+-- job_db
|
+-- interaction_db
```

Even if they run on the same MySQL Server during development, they must stay logically isolated.

So that in the future:

``` text
user_db          -> independent database
job_db           -> independent database
interaction_db   -> independent database
```

This can be done without rewriting the business model.

------------------------------------------------------------------------

# 17. user_db

## 17.1 users

``` sql
CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    role TINYINT NOT NULL DEFAULT 0 COMMENT 'User role: 0=USER, 1=ADMIN',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP
);
```

role:

``` text
USER
ADMIN
```

Do not store plain-text passwords.

Spring Security uses BCrypt.

------------------------------------------------------------------------

# 18. job_db

## 18.1 job_roles

Represents a career direction, not an individual job posting.

For example:

``` text
Backend Developer
Frontend Developer
Data Engineer
Data Scientist
DevOps Engineer
Cloud Engineer
Software Engineer
Machine Learning Engineer
Cybersecurity Engineer
Business Analyst
AI Engineer
```

Table:

``` sql
CREATE TABLE job_roles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL UNIQUE,
    category TINYINT NOT NULL COMMENT 'Job role category: 0=SOFTWARE_DEVELOPMENT, 1=DATA_AI, 2=CLOUD_INFRASTRUCTURE, 3=CYBER_SECURITY, 4=BUSINESS_ANALYSIS'
);
```

------------------------------------------------------------------------

## 18.2 companies

Companies are kept as a separate entity. This avoids repeating the company name in every job posting and leaves room for more company attributes later, such as industry and website.

``` sql
CREATE TABLE companies (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'Unique company identifier',
    name VARCHAR(200) NOT NULL UNIQUE COMMENT 'Company display name',
    industry VARCHAR(100) COMMENT 'Industry the company belongs to'
) COMMENT='Companies that publish job postings';
```

One Company can publish many Job Postings. `job_postings` references the company through `company_id`.

------------------------------------------------------------------------

## 18.3 job_postings

Each row is one job posting.

``` sql
CREATE TABLE job_postings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    role_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    company_id BIGINT NOT NULL,
    location VARCHAR(150) NOT NULL,
    salary_min DECIMAL(12,2),
    salary_max DECIMAL(12,2),
    employment_type TINYINT NOT NULL COMMENT 'Employment type: 0=FULL_TIME, 1=PART_TIME, 2=CONTRACT, 3=CASUAL',
    posted_date DATE NOT NULL,
    description TEXT,
    CONSTRAINT fk_job_role
        FOREIGN KEY (role_id)
        REFERENCES job_roles(id),
    CONSTRAINT fk_job_company
        FOREIGN KEY (company_id)
        REFERENCES companies(id)
);
```

Suggested indexes:

``` sql
CREATE INDEX idx_job_role
ON job_postings(role_id);

CREATE INDEX idx_job_posted_date
ON job_postings(posted_date);

CREATE INDEX idx_job_location
ON job_postings(location);

CREATE INDEX idx_job_salary_min
ON job_postings(salary_min);
```

------------------------------------------------------------------------

## 18.4 skills

``` sql
CREATE TABLE skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL UNIQUE,
    category TINYINT NOT NULL COMMENT 'Skill category: 0=PROGRAMMING_LANGUAGE, 1=FRAMEWORK, 2=DATABASE, 3=CLOUD, 4=DEVOPS, 5=DATA, 6=AI_ML'
);
```

For example:

``` text
Java
Python
SQL
Spring Boot
React
AWS
GCP
Azure
Docker
Kubernetes
Redis
MySQL
Spark
Kafka
TensorFlow
LLM
AI Agents
RAG
```

category can be:

``` text
Programming Language
Framework
Database
Cloud
DevOps
Data
AI/ML
```

------------------------------------------------------------------------

## 18.5 job_posting_skills

Job Posting and Skill have a many-to-many relationship.

``` text
Job Posting
     |
     | many
     |
Job Posting Skill
     |
     | many
     |
Skill
```

Table:

``` sql
CREATE TABLE job_posting_skills (
    job_posting_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,

    PRIMARY KEY (job_posting_id, skill_id),

    CONSTRAINT fk_jps_job
        FOREIGN KEY (job_posting_id)
        REFERENCES job_postings(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_jps_skill
        FOREIGN KEY (skill_id)
        REFERENCES skills(id)
);
```

Add an index for the reverse direction, used for counting:

``` sql
CREATE INDEX idx_jps_skill
ON job_posting_skills(skill_id);
```

------------------------------------------------------------------------

# 19. interaction_db

There is a very important microservice principle here:

**interaction_db does not create database Foreign Keys to user_db or job_db.**

For example:

``` text
favourites.user_id
```

Logically it corresponds to:

``` text
user_db.users.id
```

But at the database level we do not create:

``` sql
FOREIGN KEY user_id REFERENCES user_db.users(id)
```

This would couple the databases of different services.

In the same way:

``` text
job_posting_id
```

It is only a logical ID.

------------------------------------------------------------------------

## 19.1 favourites

``` sql
CREATE TABLE favourites (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    job_posting_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    UNIQUE KEY uk_user_job (
        user_id,
        job_posting_id
    )
);
```

Index:

``` sql
CREATE INDEX idx_favourites_user
ON favourites(user_id);
```

------------------------------------------------------------------------

## 19.2 browsing_history

``` sql
CREATE TABLE browsing_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    job_posting_id BIGINT NOT NULL,
    last_viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    UNIQUE KEY uk_history_user_job (
        user_id,
        job_posting_id
    )
);
```

Index:

``` sql
CREATE INDEX idx_history_user_time
ON browsing_history(user_id, last_viewed_at);
```

------------------------------------------------------------------------

# 20. Final Database ER Relationships

``` text
user_db

users
+----------------+
| id PK          |
| email          |
| password_hash  |
| display_name   |
| role           |
+----------------+


job_db

job_roles
+-------------+
| id PK       |
| name        |
| category    |
+-------------+
       |
       | 1:N
       v
job_postings
+-----------------+
| id PK           |
| role_id FK      |
| title           |
| company_id FK   |
| location        |
| salary_min      |
| salary_max      |
| employment_type |
| posted_date     |
| description     |
+-----------------+
       |
       | 1:N
       v
job_posting_skills
+---------------------+
| job_posting_id PK/FK|
| skill_id PK/FK      |
+---------------------+
       |
       | N:1
       v
skills
+-------------+
| id PK       |
| name        |
| category    |
+-------------+


interaction_db

favourites
+----------------+
| id PK          |
| user_id        | ---- logical reference
| job_posting_id | ---- logical reference
| created_at     |
+----------------+

browsing_history
+----------------+
| id PK          |
| user_id        | ---- logical reference
| job_posting_id | ---- logical reference
| last_viewed_at |
+----------------+
```

------------------------------------------------------------------------

# 21. API Specification

Common API prefix:

``` text
/api
```

------------------------------------------------------------------------

## 21.1 User Service

### Register

``` http
POST /api/auth/register
```

Request:

``` json
{
  "email": "user@example.com",
  "password": "Password123",
  "displayName": "Kiki"
}
```

------------------------------------------------------------------------

### Login

``` http
POST /api/auth/login
```

Request:

``` json
{
  "email": "user@example.com",
  "password": "Password123"
}
```

Response:

``` json
{
  "accessToken": "...",
  "expiresIn": 604800,
  "user": {
    "id": 1,
    "email": "user@example.com",
    "displayName": "Kiki",
    "role": "USER"
  }
}
```

------------------------------------------------------------------------

### Current User

``` http
GET /api/users/me
```

Authentication:

``` text
Bearer JWT
```

------------------------------------------------------------------------

# 22. Job Service APIs

## Search Jobs

``` http
GET /api/jobs
```

Query Parameters:

``` text
keyword
location
skill
minSalary
employmentType
page
size
```

Example:

``` text
/api/jobs?keyword=backend&location=Sydney&skill=Java&page=0&size=20
```

------------------------------------------------------------------------

## Job Detail

``` http
GET /api/jobs/{id}
```

------------------------------------------------------------------------

## Add Job

``` http
POST /api/jobs
```

Role:

``` text
ADMIN only
```

------------------------------------------------------------------------

## Update Job

``` http
PUT /api/jobs/{id}
```

Role:

``` text
ADMIN only
```

------------------------------------------------------------------------

## Popular Roles

``` http
GET /api/roles/popular
```

------------------------------------------------------------------------

## Trending Roles

``` http
GET /api/roles/trending
```

------------------------------------------------------------------------

## Popular Skills

``` http
GET /api/skills/popular
```

------------------------------------------------------------------------

## Recent Jobs

``` http
GET /api/jobs/recent
```

------------------------------------------------------------------------

## Role Comparison

``` http
GET /api/roles/compare?ids=3,7
```

V1 limit:

``` text
exactly two role IDs
```

------------------------------------------------------------------------

## Internal Batch Job Lookup

``` http
POST /api/internal/jobs/batch
```

Request:

``` json
{
  "ids": [12, 45, 81]
}
```

Response:

``` json
[
  {
    "id": 12,
    "title": "Backend Developer",
    "companyName": "ABC",
    "location": "Sydney"
  }
]
```

This API is mainly called by the Interaction Service.

------------------------------------------------------------------------

# 23. Interaction Service APIs

## Add Favourite

``` http
POST /api/interactions/favourites/{jobId}
```

------------------------------------------------------------------------

## Get Favourites

``` http
GET /api/interactions/favourites
```

It must return job information that can be displayed directly, not only the jobId.

The Interaction Service should:

``` text
1. Query favourite job IDs
2. Batch call Job Service
3. Combine favourite metadata + job information
4. Return response
```

------------------------------------------------------------------------

## Delete Favourite

``` http
DELETE /api/interactions/favourites/{jobId}
```

------------------------------------------------------------------------

## Add / Update History

``` http
POST /api/interactions/history/{jobId}
```

A repeated visit runs:

``` text
update last_viewed_at
```

It does not insert a duplicate row.

------------------------------------------------------------------------

## Get History

``` http
GET /api/interactions/history
```

Order:

``` text
last_viewed_at DESC
```

------------------------------------------------------------------------

## Delete History Item

``` http
DELETE /api/interactions/history/{jobId}
```

------------------------------------------------------------------------

# 24. JWT Handling Between Microservices

All three backend services should be able to verify the JWT.

Logic:

``` text
Login
  |
  v
User Service
  |
  | generate JWT
  v
Frontend
  |
  | Authorization: Bearer <token>
  |
  +------> User Service
  |
  +------> Job Service
  |
  +------> Interaction Service
```

The Job Service and Interaction Service do not need to ask the User Service about a Session on every request.

They verify locally:

``` text
signature
expiration
role
userId
```

So the backend is Stateless.

------------------------------------------------------------------------

# 25. Current Use of Redis

Redis is **not used for Sessions**.

It is currently used only as the Analytics Cache of the Job Service.

Suitable for caching:

``` text
Popular Roles
Trending Roles
Popular Skills
```

For example:

``` text
dashboard:popular-roles
dashboard:trending-roles
dashboard:popular-skills
```

TTL:

``` text
5 minutes
```

Pattern:

``` text
Request
   |
   v
Redis
   |
   +-- HIT --> Return
   |
   +-- MISS
          |
          v
        MySQL
          |
          v
       Calculate
          |
          v
       Cache result
```

Redis failure:

``` text
Redis unavailable
       |
       v
fallback to MySQL
```

So Redis must not become a Single Point of Failure of the system.

After ADMIN changes job data, the related Dashboard Cache should be deleted at once, instead of waiting for the TTL to refresh it.

------------------------------------------------------------------------

# 26. Synthetic Dataset

The project does not depend on real-time data from external job websites.

It uses a Synthetic Dataset.

Suggested size:

``` text
Job Postings: ~10,000
Job Roles: ~11
Skills: ~45
Time Range: latest 6 months
```

The data must not be completely random.

The analysis results must be meaningful.

For example:

``` text
Data Engineer
recent postings increase

Backend Developer
stable high volume

DevOps Engineer
moderate growth
```

Skills should also be reasonably related to the Role.

For example:

``` text
Backend Developer:
Java
Spring Boot
MySQL
Redis
Docker
AWS

Data Engineer:
Python
SQL
Spark
Kafka
AWS

Frontend Developer:
JavaScript
TypeScript
React
HTML
CSS
```

Set a random seed when generating the data, so the dataset can be generated again in the same way.

------------------------------------------------------------------------

# 27. Recommended Project Structure

A Monorepo is recommended:

``` text
job-skill-platform/
|
+-- frontend/
|
+-- user-service/
|
+-- job-service/
|
+-- interaction-service/
|
+-- database/
|   |
|   +-- init/
|   +-- seed/
|   +-- schema/
|
+-- docker/
|
+-- docs/
|
+-- README.md
|
+-- docker-compose.yml
```

In the current stage Docker Compose can be used for local development.

Kubernetes manifests will be added later:

``` text
k8s/
```

Do not create complex K8s configuration in advance.

------------------------------------------------------------------------

# 27.1 Integer Enums and Database Comments

To make the database readable, maintainable and easy to extend in the long term, fixed business categories are stored as integer codes and mapped explicitly to Java Enums. Persisting values must never depend on the declaration order of an Enum.

Current mapping:

``` text
UserRole
0 = USER
1 = ADMIN

JobRoleCategory
0 = SOFTWARE_DEVELOPMENT
1 = DATA_AI
2 = CLOUD_INFRASTRUCTURE
3 = CYBER_SECURITY
4 = BUSINESS_ANALYSIS

SkillCategory
0 = PROGRAMMING_LANGUAGE
1 = FRAMEWORK
2 = DATABASE
3 = CLOUD
4 = DEVOPS
5 = DATA
6 = AI_ML

EmploymentType
0 = FULL_TIME
1 = PART_TIME
2 = CONTRACT
3 = CASUAL
```

Every database column that stores an integer enum must state the full code mapping in an SQL `COMMENT`. Java Enums must keep an explicit numeric code and map both ways through a JPA `AttributeConverter`; do not use `@Enumerated(EnumType.ORDINAL)`.

When a mapping changes, update all of these together:

``` text
Java Enum
+ JPA AttributeConverter
+ Database migration / SQL COMMENT
+ PROJECT_SPEC.md
```

Tables, foreign keys and columns whose business meaning is not obvious should also have meaningful comments, and comments without information should be avoided. The goal is that a later developer can understand the columns just by reading the schema.

------------------------------------------------------------------------

# 28. Backend Technical Requirements

Recommended:

``` text
Java 17+
Spring Boot
Spring Web
Spring Data JPA
Spring Security
MySQL
Redis
Maven
```

All services stay independent:

``` text
user-service/pom.xml
job-service/pom.xml
interaction-service/pom.xml
```

The three services must not be written as one Spring Boot Application.

------------------------------------------------------------------------

# 29. Frontend Technical Requirements

``` text
React
React Router
Axios / Fetch
```

The pages include at least:

``` text
/login
/register
/dashboard
/jobs
/jobs/:id
/compare
/favourites
/history
```

ADMIN does not need a separate `/admin` page.

The admin Add / Edit Job features are built into `/jobs` and the Job Form.

------------------------------------------------------------------------

# 30. Error Handling

All services use one common error response format.

For example:

``` json
{
  "timestamp": "2026-10-09T10:30:00",
  "status": 404,
  "error": "JOB_NOT_FOUND",
  "message": "Job posting 123 does not exist"
}
```

Handle at least:

``` text
400 Validation Error
401 Unauthenticated
403 Forbidden
404 Resource Not Found
409 Duplicate Favourite / Email
500 Internal Server Error
503 Downstream Service Unavailable
```

------------------------------------------------------------------------

# 31. Validation

Backend validation is required.

For example:

Register:

``` text
email valid
password non-empty / minimum length
displayName non-empty
```

Job:

``` text
title required
company required
role required
salaryMin >= 0
salaryMax >= salaryMin
postedDate required
```

Do not rely on frontend validation for security.

------------------------------------------------------------------------

# 32. Transaction Rules

Operations that must use a Transaction:

``` text
Create Job + Skills relationship
Update Job + Skills relationship
```

For example:

``` text
BEGIN

UPDATE job_postings

DELETE FROM job_posting_skills

INSERT INTO job_posting_skills ...

COMMIT
```

If any step fails:

``` text
ROLLBACK
```

------------------------------------------------------------------------

# 33. Codex Implementation Principles

Codex must follow these principles when it implements the project.

### Principle 1: Do not change the architecture on your own

The three backend services are fixed:

``` text
User Service
Job Service
Interaction Service
```

Do not add:

``` text
API Gateway
Kafka
RabbitMQ
Elasticsearch
Service Discovery
Config Server
```

Unless this is clearly requested later.

------------------------------------------------------------------------

### Principle 2: Keep database ownership

``` text
User Service        -> user_db
Job Service         -> job_db
Interaction Service -> interaction_db
```

Repositories across databases are not allowed.

------------------------------------------------------------------------

### Principle 3: Services talk through REST

The only synchronous service call that is clearly needed now:

``` text
Interaction Service
       |
       v
Job Service
```

It is used to look up Job Details for Favourite / History.

------------------------------------------------------------------------

### Principle 4: Avoid N+1 Service Calls

Not allowed:

``` text
GET job 1
GET job 2
GET job 3
GET job 4
...
```

Use:

``` text
POST /api/internal/jobs/batch
```

------------------------------------------------------------------------

### Principle 5: Finish the business first, then deal with Kubernetes

Current implementation order:

``` text
Business Logic
      ↓
Database
      ↓
API
      ↓
Frontend
      ↓
Local Integration
      ↓
Docker
      ↓
Kubernetes
```

Not the other way round.

------------------------------------------------------------------------

# 34. Recommended Codex Development Order

## Phase 1 --- Project Skeleton

Create:

``` text
frontend
user-service
job-service
interaction-service
database
```

Make sure the three Spring Boot services can each be started on their own.

------------------------------------------------------------------------

## Phase 2 --- Database

Complete:

``` text
users
companies
job_roles
job_postings
skills
job_posting_skills
favourites
browsing_history
```

Complete the migration / initialization scripts.

------------------------------------------------------------------------

## Phase 3 --- User Service

Complete first:

``` text
Register
Login
JWT
/users/me
Role
Spring Security
```

Test:

``` text
USER token
ADMIN token
expired token
invalid token
```

------------------------------------------------------------------------

## Phase 4 --- Job Service Core

Complete:

``` text
Job List
Search
Filter
Pagination
Job Details
```

Then complete:

``` text
ADMIN Add Job
ADMIN Update Job
```

------------------------------------------------------------------------

## Phase 5 --- Dataset

Generate about 10,000 Job Postings.

Check:

``` text
Role distribution meaningful
Skill distribution meaningful
Dates distributed across 6 months
Salary ranges realistic enough for demonstration
```

------------------------------------------------------------------------

## Phase 6 --- Analytics

Implement:

``` text
Popular Roles
Trending Roles
Popular Skills
Recent Jobs
Role Comparison
```

They must be calculated dynamically with SQL/JPA aggregation.

Hard-coding Dashboard numbers in the code is not allowed.

------------------------------------------------------------------------

## Phase 7 --- Interaction Service

Implement:

``` text
Favourite
History
Batch Job lookup integration
```

Test the error handling when the Job Service is unavailable.

------------------------------------------------------------------------

## Phase 8 --- Redis

Add Redis only after the core SQL analytics are correct.

Do not write the cache before the business logic.

------------------------------------------------------------------------

## Phase 9 --- Frontend

Implement the complete user flow:

``` text
Register
   ↓
Login
   ↓
Dashboard
   ↓
Search Jobs
   ↓
Job Details
   ↓
Favourite
   ↓
History
   ↓
Role Comparison
```

ADMIN:

``` text
Login
  ↓
Jobs
  ↓
Add / Edit
  ↓
Dashboard data updates
```

------------------------------------------------------------------------

## Phase 10 --- Integration Test

Finally, verify at least:

``` text
Register -> Login
Search -> Detail
Detail -> History
Favourite -> Favourite List
Role Comparison
Admin Add Job
Admin Update Job
Dashboard Analytics
Redis Cache Hit/Miss
Redis Failure Fallback
```

After everything is stable, move on to the Docker / Kubernetes / Cloud Deployment stage.

------------------------------------------------------------------------

# 35. First Task Instruction for Codex

After giving this file to Codex, do not let it generate the whole project in the first round.

Suggested first task:

> Read PROJECT_SPEC.md completely before making any changes.\
> This file is the authoritative business and architecture specification
> for the project.\
> Do not introduce technologies or services that are not specified.\
> First inspect the existing repository and report: 1. the current
> project structure, 2. which required modules already exist, 3. which
> parts conflict with PROJECT_SPEC.md, 4. a phased implementation plan.
> Do not modify any code in this first step.

After confirming that Codex understands the project, let it implement one Phase at a time.

------------------------------------------------------------------------

# 36. Suggested Second Task for Codex

If the repository is empty:

> Implement Phase 1 and Phase 2 only from PROJECT_SPEC.md. Create the
> monorepo skeleton for the React frontend and the three independent
> Spring Boot services. Create the MySQL schema/migration files for the
> seven specified tables. Do not implement Kubernetes, cloud deployment,
> Redis caching, or unrelated infrastructure yet. After implementation,
> show the resulting directory structure and explain how to run the
> database and each backend service locally.

After each Phase is finished, do:

``` text
run
test
review
commit
```

Then move on to the next stage.

Do not let Codex implement all of these at once:

``` text
frontend
+
3 services
+
database
+
redis
+
docker
+
kubernetes
+
cloud
```

Otherwise it is very hard to find where a problem comes from.

------------------------------------------------------------------------

# 37. Frozen Business Design

Unless it is clearly changed later, the following is treated as decided:

``` text
3 backend microservices

User Service
Job Service
Interaction Service

7 database tables

users
companies
job_roles
job_postings
skills
job_posting_skills
favourites
browsing_history

2 roles

USER
ADMIN

Core features

Authentication
Dashboard
Job Search
Job Details
Role Comparison
Favourite
Browsing History
Admin Add/Update Job

JWT stateless authentication

Redis analytics cache

REST service communication

Synthetic dataset
```

------------------------------------------------------------------------

# 38. Infrastructure Design Not Yet Frozen

The following will be decided separately later and must not affect the current business code:

``` text
Exact GKE node count
Exact GKE machine type
Cloud SQL HA vs self-managed MySQL HA
Database failover architecture
Kubernetes manifests
Ingress
Load Balancer
Cloud cost
Cloud region topology
Production Redis deployment
```

The business code must stay independent enough that changing the infrastructure plan above does not require rewriting the core business logic.

------------------------------------------------------------------------

# 39. Definition of Done --- Current Business Stage

Before entering the Kubernetes stage, the system must at least:

-   Start each of the three Spring Boot services on its own
-   Run the React frontend completely
-   Create the eight tables correctly
-   Have working Register/Login/JWT
-   Have correct USER/ADMIN permissions
-   Have working Job Search/Filter/Pagination
-   Have a working Job Detail
-   Calculate the four kinds of Dashboard data dynamically
-   Have a working Role Comparison
-   Have working Favourites
-   Have working Browsing History
-   Not let the Interaction Service access job_db directly
-   Avoid N+1 with the Batch Job API
-   Let ADMIN add and edit jobs
-   Have a working Redis cache
-   Fall back to MySQL for Analytics when Redis fails
-   Generate the Synthetic Dataset reliably
-   Demo the complete business flow locally
-   Have basic tests for the core logic
-   Not hard-code any Kubernetes or Cloud Provider logic in the business code

After reaching this state, start the next stage:

``` text
Docker
→ Kubernetes
→ HA
→ Load Balancing
→ Scaling
→ Rolling Update / Rollback
→ GCP Deployment
```

------------------------------------------------------------------------

# 40. Industrial-Grade Engineering Requirements (Frontend and Backend)

Although this is a course project, both the frontend and the backend must be designed and implemented following **engineering practices that are common in modern production environments**.

"Industrial-grade" here does not mean being complex for its own sake or stacking many middleware products or enterprise frameworks. It means the project has:

-   Clear architectural boundaries
-   Sensible separation of responsibilities
-   Consistent coding conventions
-   Good readability and maintainability
-   Testability
-   Extensibility
-   Security
-   Externalised configuration
-   Basic observability
-   Readiness for later Docker, Kubernetes and cloud deployment

Codex **must not implement this project as a simple course CRUD demo**, and must not use "industrial-grade" as a reason to add technical components with no clear business value.

## 40.1 Backend Project Structure

The three Spring Boot microservices should all keep a clear and consistent project structure. Recommended:

``` text
src/main/java/.../
├── controller/
├── service/
├── repository/
├── entity/
├── dto/
│   ├── request/
│   └── response/
├── mapper/
├── config/
├── security/
├── exception/
├── client/
└── common/
```

The responsibility of each layer must be clear:

``` text
Controller
→ Handles HTTP requests, parameters and responses; holds no core business logic

Service
→ Business rules, business orchestration, transaction boundaries

Repository
→ Data persistence access

Entity
→ Database persistence model

DTO
→ Input/output model of the external API

Mapper
→ Conversion between Entity and DTO

Client
→ REST calls between microservices

Security
→ JWT, Authentication, Authorization

Exception
→ Common exception model and global exception handling

Config
→ Framework / Infrastructure configuration
```

Not allowed:

``` text
Controller accessing a Repository directly
Controller piling up business logic
Repository making business decisions
REST API exposing JPA Entities directly
```

Entities and the API Contract must be decoupled.

## 40.2 Dependency Injection

Spring Beans use Constructor Injection by default.

Recommended:

``` java
public JobService(JobRepository jobRepository) {
    this.jobRepository = jobRepository;
}
```

Do not use:

``` java
@Autowired
private JobRepository jobRepository;
```

This makes dependencies more visible and improves testability and maintainability.

## 40.3 DTOs and the API Contract

Every external API uses explicit Request / Response DTOs.

For example:

``` text
CreateJobRequest
UpdateJobRequest
JobSummaryResponse
JobDetailResponse
RoleComparisonResponse
LoginRequest
LoginResponse
```

Do not return database Entities directly to the frontend.

When the database structure changes in the future, the frontend API Contract should not be forced to change.

## 40.4 Validation

Use Bean Validation for server-side validation of input, for example:

``` text
@NotBlank
@NotNull
@Email
@Size
@Min
@PositiveOrZero
```

Frontend validation is only for user experience.

**Server-side validation is the final constraint.**

## 40.5 Exception Handling

All backend services use one common exception handling approach.

Recommended:

``` text
@RestControllerAdvice
```

One common error format, for example:

``` json
{
  "timestamp": "2026-10-09T10:30:00",
  "status": 404,
  "error": "JOB_NOT_FOUND",
  "message": "Job posting 123 does not exist",
  "path": "/api/jobs/123"
}
```

Different Controllers must not design their own error structures.

## 40.6 Configuration Management

The following must not be hard-coded in Java / React source code:

``` text
Database URL
Database username/password
Redis host/port
JWT secret
Service URL
Frontend API base URL
Ports
Environment-specific configuration
```

Configure them externally through:

``` text
application.yml
application-{profile}.yml
environment variables
```


Development, test and future production environments should be able to use different configuration.

Sensitive data such as passwords and the JWT Secret must not be committed to Git.

## 40.7 Logging

The backend uses a standard Logging Framework, such as SLF4J + Logback.

Do not use this for formal application logs:

``` java
System.out.println(...)
```


Logs should help to locate:

``` text
request failure
authentication failure
downstream service failure
database failure
cache failure
important business operation
```

But must never record:

``` text
plain-text password
JWT token
database password
secret
```

Logs should give meaningful context without leaking sensitive data.

## 40.8 Transaction

Multi-step write operations must have clear transaction boundaries.

For example:

``` text
Create Job
├── insert job_postings
└── insert job_posting_skills

Update Job
├── update job_postings
├── delete old relationships
└── insert new relationships
```

Must guarantee:

``` text
all succeed → COMMIT
any failure → ROLLBACK
```

Transaction logic belongs in the Service layer.

## 40.9 Database Engineering Rules

The database design must pay attention to:

``` text
normalization
constraints
indexes
transactions
naming consistency
documentation
service ownership
migration reproducibility
```

Every table and column whose meaning is not obvious should have a meaningful SQL `COMMENT`.

In particular, every integer-coded Enum column must record its full mapping in the database schema, for example:

``` sql
role TINYINT NOT NULL
    COMMENT 'User role: 0=USER, 1=ADMIN';
```

The matching Java Enum must keep an explicit code.

Do not rely on:

``` java
Enum.ordinal()
@Enumerated(EnumType.ORDINAL)
```

Recommended:

``` text
Enum explicit code
+
JPA AttributeConverter
```

When an Enum mapping changes, update all of these together:

``` text
Java Enum
JPA Converter
Database Migration
SQL COMMENT
PROJECT_SPEC.md
```

Avoid the situation where the database only has `category = 2` and later developers cannot understand its business meaning.

## 40.10 Database Migration

The database schema must be versioned and reproducible.

Do not rely on developers changing the database by hand on their own machines.

Changes to the database structure must be managed through versioned migrations or clear schema scripts.

When a migration tool such as Flyway is chosen later, keep the versions in order so that changes to the database structure can be traced:

``` text
V1
V2
V3
...
```


## 40.11 Frontend Project Structure

The React frontend must also use a modular, maintainable structure, instead of putting all the business into `App.jsx` or a few large components.

Recommended:

``` text
src/
├── app/
├── pages/
├── components/
├── features/
├── services/
├── hooks/
├── context/
├── routes/
├── types/
├── utils/
└── assets/
```

Suggested responsibilities:

``` text
app/
→ Application-level configuration and initialisation

pages/
→ Page-level components

components/
→ Reusable UI components

features/
→ Code organised by business feature

services/
→ API / HTTP communication

hooks/
→ Reusable React hooks

context/
→ Necessary global state, such as Authentication

routes/
→ Routing and access control

types/
→ Shared data types

utils/
→ General utilities without business state
```

Page components mainly combine features and should not contain a lot of low-level HTTP, data conversion or complex business logic.

## 40.12 Frontend API Layer

Do not scatter these across many React Components:

``` text
fetch(...)
axios.get(...)
axios.post(...)
```

HTTP communication must be centralised in one API / Service Layer.

For example:

``` text
services/
├── authApi
├── jobApi
├── interactionApi
└── httpClient
```

Handled in one place:

``` text
Base URL
Authorization header
Common error handling
Timeout
Response handling
```

Then, when the API address changes, a Kubernetes Ingress is added or the Authentication method changes, many components do not need to be changed.

## 40.13 Frontend State Handling

Every data-driven page should explicitly handle:

``` text
loading
success
empty
error
```

Do not only think about the success case.

For example, each of the four Dashboard widgets should handle its own state.

When one widget's request fails:

``` text
Trending Roles failed
```

This must not cause:

``` text
entire Dashboard failed
```

## 40.14 Frontend Component Design

Components should be:

``` text
single-purpose
reasonably small
reusable where appropriate
easy to understand
```

Avoid:

``` text
1000-line App.jsx
huge page components
duplicated UI
duplicated API logic
duplicated authorization logic
```

But do not split a simple page into many meaningless small components just for the sake of "componentisation".

## 40.15 Authentication / Authorization

The frontend can control the UI according to the user role:

``` text
USER
→ hide Add/Edit Job buttons

ADMIN
→ show Add/Edit Job buttons
```

But the frontend permission check **must never be treated as the real security boundary**.

The backend must verify again:

``` text
JWT
Role
Endpoint permission
```

Even if a normal user builds an ADMIN API request by hand, the backend must return:

``` text
403 Forbidden
```

## 40.16 Security

The project follows at least:

``` text
password hashing
JWT signature validation
JWT expiration validation
server-side authorization
server-side validation
no committed secrets
safe error responses
```

Do not implement your own password hashing algorithm.

Use the features of a mature framework, such as BCrypt.

Do not expose these in error responses:

``` text
SQL statement
stack trace
database credential
secret
internal implementation detail
```

## 40.17 Testing

The architecture must allow the core business to be tested independently.

The main areas to test include:

``` text
business service logic
authorization
validation
repository queries
analytics calculation
REST endpoints
inter-service integration
```

In particular, cover:

``` text
USER cannot access ADMIN operation
duplicate favourite
history upsert
job creation transaction
job update transaction
role comparison
trending calculation
Redis fallback
batch job lookup
```

The goal of testing is to check meaningful business behaviour, not to chase the number of tests.

## 40.18 Code Quality

Code must use names with business meaning.

Avoid:

``` text
magic numbers
magic strings
duplicated logic
dead code
commented-out old implementation
very large classes
very large methods
unnecessary abstraction
```

Shared business concepts should have one clear place where they are defined.

For example:

``` text
UserRole
JobRoleCategory
SkillCategory
EmploymentType
CacheKeys
```

Do not repeat this in different modules:

``` text
if (role == 1)
```

Express it through an Enum / domain semantics instead.

## 40.19 Comments and Maintainability

The goal of comments is to help future maintainers understand:

``` text
WHY
business meaning
non-obvious design decision
mapping
constraint
trade-off
```

Do not write comments without information, for example:

``` java
// Get user
getUser();
```

But the following must be documented clearly:

``` text
integer enum mapping
non-obvious SQL query
analytics calculation definition
cache invalidation reason
service boundary decision
important workaround
```

The project should reach this goal:

> A teammate who was not part of the original development can understand the main business meaning and the design reasons after reading the project structure, code, database schema and PROJECT_SPEC, without guessing numbers, fields or hidden conventions.

## 40.20 Observability and Preparation for Kubernetes

Although Kubernetes is not implemented in the current stage, the business code must be ready for future containerisation and Kubernetes deployment.

The backend should provide Health Endpoints that can later be used for:

``` text
liveness
readiness
monitoring
```


Services must not keep core business state on the local file system.

Application instances should be Stateless as far as possible.

Configuration must be injectable through environment variables.

The business code must not depend on:

``` text
specific GKE node
specific Pod name
specific Cloud SQL implementation
specific Kubernetes API
```

Infrastructure changes should not force us to rewrite the business layer.

## 40.21 Dependency Management

Mature, stable and actively maintained libraries / frameworks can be used to solve clear problems.

For example, do not implement these yourself:

``` text
password hashing
JSON serialization
connection pooling
JWT cryptography primitives
```

But do not add these just to make the project "look advanced":

``` text
Kafka
RabbitMQ
Elasticsearch
Service Mesh
Spring Cloud Gateway
Config Server
complex DDD frameworks
```

Unless later business or infrastructure design clearly needs them.

Every important dependency must have a clear purpose.

## 40.22 Industrial-Grade ≠ Over-Engineering

The priority of engineering decisions in this project is:

``` text
Correctness
    ↓
Readability
    ↓
Maintainability
    ↓
Testability
    ↓
Extensibility
    ↓
Operational Reliability
```

Not:

``` text
minimum code
```

And not:

``` text
maximum technology count
```

In this project, "industrial-grade" is defined as:

> Using mature professional software engineering practices for architecture, coding conventions, testing, security, configuration, logging, databases and maintainability, at a level that matches the size of the project.

Codex must not use this requirement as a reason to enlarge the system boundary or add unnecessary infrastructure.

------------------------------------------------------------------------

# 41. How Codex Must Apply This Specification

Codex must read this whole file before changing or generating any code.

This file is the baseline for the business and engineering architecture of the current stage.

If existing code conflicts with this document, Codex should:

``` text
1. Point out the conflict clearly
2. Explain the impact
3. Propose a change
4. Then implement it
```

Do not silently change the frozen business design.

If Codex thinks a design has an obvious technical problem, it should first explain:

``` text
current specification
problem
recommended change
trade-off
```

Then wait for confirmation, or follow a clear instruction to change it.

Do not add business features, database tables, microservices or infrastructure components on your own.

The engineering implementation must satisfy all of these at the same time:

``` text
Business correctness
+
Industrial-grade maintainability
+
Project-scale simplicity
```
