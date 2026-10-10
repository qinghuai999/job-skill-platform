# Cloud-based Job Skill Analysis Platform

## 业务与数据库设计说明 / Codex 开发规格 V3

> **当前阶段范围**：本文只确定业务功能、微服务边界、数据库表结构、核心
> API、权限规则和 Codex 实现要求。\
> **暂不实现**：Kubernetes、GKE、Cloud SQL HA、自建 MySQL
> HA、Ingress、云端部署和最终基础设施成本。这些将在业务功能稳定后单独设计。\
> **目标**：先得到一个可以在本地通过 React + Spring Boot + MySQL + Redis
> 完整运行的系统，再进入容器化与 Kubernetes 阶段。

------------------------------------------------------------------------

# 1. 项目背景

本项目是一个 **Cloud-based Job Skill Analysis
Platform（云端招聘技能分析平台）**。

系统并不是单纯的招聘信息 CRUD
网站，而是希望基于招聘职位数据，为用户提供：

-   招聘职位浏览与搜索；
-   热门职位分析；
-   职位趋势分析；
-   热门技能分析；
-   不同职业方向之间的比较；
-   收藏职位与浏览历史；
-   管理员维护招聘数据。

系统最终会作为 Cloud Computing Type I Project
部署到云端，并使用微服务、Docker、Kubernetes、负载均衡、多副本、滚动更新等技术。

但当前开发阶段应优先完成 **业务系统本身**，不要提前把 Kubernetes
逻辑耦合到业务代码中。

------------------------------------------------------------------------

# 2. 项目核心目标

系统主要回答以下问题：

1.  当前有哪些招聘职位？
2.  用户可以通过关键词、地点、技能、薪资等条件找到哪些职位？
3.  当前哪些职业方向招聘数量最多？
4.  最近哪些职业方向增长最快？
5.  市场中哪些技能需求最高？
6.  某两个职业方向在招聘数量、薪资、趋势和技能需求方面有什么区别？
7.  用户可以收藏哪些职位？
8.  用户最近浏览过哪些职位？
9.  管理员如何新增和修改招聘职位？

------------------------------------------------------------------------

# 3. 用户角色

系统只有两个角色。

## 3.1 USER

普通注册用户。

可以：

-   注册；
-   登录；
-   查看个人信息；
-   浏览 Dashboard；
-   搜索职位；
-   筛选职位；
-   查看职位详情；
-   比较职业方向；
-   收藏职位；
-   取消收藏；
-   查看收藏列表；
-   记录浏览历史；
-   查看浏览历史；
-   删除浏览历史。

不能：

-   新增职位；
-   修改职位；
-   删除职位；
-   修改用户角色。

------------------------------------------------------------------------

## 3.2 ADMIN

管理员拥有 USER 的所有能力，并额外可以：

-   新增 Job Posting；
-   修改 Job Posting；
-   维护职位关联的 Skills。

管理员功能直接集成在 Job 页面中，不额外设计完全独立的后台系统。

例如：

普通 USER：

``` text
Jobs
------------------------------------------------
Backend Developer     Sydney      $100k-$130k
Data Engineer         Melbourne   $110k-$140k
```

ADMIN：

``` text
Jobs                                      [+ Add Job]
------------------------------------------------------
Backend Developer     Sydney      $100k-$130k   [Edit]
Data Engineer         Melbourne   $110k-$140k   [Edit]
```

前端是否显示按钮只能改善 UI，**真正的 ADMIN 权限必须由后端验证**。

------------------------------------------------------------------------

# 4. 最终业务模块

系统分为六个主要业务模块。

## 4.1 Authentication

功能：

-   Register
-   Login
-   Get Current User

采用 JWT。

登录成功后返回 Access Token。

初始版本：

``` text
Access Token TTL = 7 days
```

暂不实现：

-   Refresh Token；
-   Redis Session；
-   OAuth；
-   第三方登录。

后端必须验证：

-   JWT Signature；
-   Expiration；
-   User ID；
-   Role。

------------------------------------------------------------------------

# 5. Dashboard

Dashboard 是平台的数据分析入口。

首页包含四个独立 Widget。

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

四个 Widget 分别请求独立 API。

前端应并行请求，而不是串行等待：

``` text
Popular Roles
Trending Roles
Popular Skills
Recent Jobs
```

某个 Widget 请求失败时，不应该导致整个 Dashboard 白屏。

------------------------------------------------------------------------

## 5.1 Popular Roles

定义：

> 在指定统计范围内，按照 Job Posting 数量排序。

例如：

``` text
Backend Developer      1420
Data Engineer          1280
DevOps Engineer         950
Frontend Developer      870
```

主要数据：

``` text
job_postings
GROUP BY role_id
COUNT(*)
```

------------------------------------------------------------------------

## 5.2 Trending Roles

Trending 与 Popular 不相同。

Popular：

> 总招聘数量最多。

Trending：

> 最近一段时间相对于之前一段时间增长最快。

建议 V1 定义：

``` text
current period  = 最近 30 天
previous period = 前 30 天
```

“今天”按业务时区 Australia/Brisbane 的日期计算；日志时间和界面显示的时间也使用该时区，不随服务器或容器所在时区变化。

增长率：

``` text
growthRate =
(currentCount - previousCount)
/
previousCount
```

如果 previousCount = 0，需要避免除零错误。

可以采用：

-   previousCount = 0 且 currentCount \> 0 时单独标记为 new；
-   或者在排行榜中要求 previousCount \> 0。

实现时保持逻辑清晰即可。

------------------------------------------------------------------------

## 5.3 Popular Skills

统计招聘职位中 Skill 出现次数。

例如：

``` text
Python       1830
SQL          1650
AWS          1420
Java         1300
Docker       1120
```

主要通过：

``` text
job_posting_skills
JOIN skills
GROUP BY skill_id
COUNT(*)
```

------------------------------------------------------------------------

## 5.4 Recent Job Postings

按照：

``` text
posted_date DESC
```

返回最近招聘职位。

默认返回前 10 条。

------------------------------------------------------------------------

# 6. Job Search

Jobs 页面提供完整职位列表。

支持：

-   Pagination；
-   Keyword Search；
-   Location；
-   Skill；
-   Minimum Salary；
-   Employment Type。

示例：

``` text
Keyword: backend
Location: Sydney
Skill: Java
Min Salary: 100000
Employment Type: FULL_TIME
```

返回：

``` text
Backend Developer
ABC Technology
Sydney
$110,000 - $140,000
Java / Spring Boot / AWS
```

------------------------------------------------------------------------

## 6.1 Keyword Search

keyword 可以匹配：

-   title（职位标题中某个单词的开头）；
-   company_name（公司名中某个单词的开头）；
-   skill（职位要求的技能名中的完整单词）。

keyword 按单词匹配，不在单词内部匹配，也不搜索 description：按子串匹配时，短关键词会误中无关内容，例如
“ai”会匹配到 “Retail” 和 “maintain”。

V1 使用 SQL LIKE 即可。

不需要 Elasticsearch。

------------------------------------------------------------------------

## 6.2 Pagination

禁止一次返回所有 Job Postings。

推荐：

``` text
page = 0
size = 20
```

响应至少包含：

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

点击职位进入详情页。

展示：

-   Job Title；
-   Role；
-   Company；
-   Location；
-   Salary；
-   Employment Type；
-   Posted Date；
-   Description；
-   Required Skills。

例如：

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

登录用户访问 Job Details 时，前端应通知 Interaction Service
记录一次浏览。

------------------------------------------------------------------------

# 8. Role Comparison

这是本项目区别于普通招聘 CRUD 系统的重要功能。

用户选择两个职业方向：

``` text
Backend Developer
VS
Data Engineer
```

比较：

  Metric             Backend Developer   Data Engineer
  ---------------- ------------------- ---------------
  Job Count                       1420            1280
  Average Salary                \$125k          \$135k
  30-day Growth                   +10%            +18%
  Top Skill 1                     Java          Python
  Top Skill 2              Spring Boot             SQL
  Top Skill 3                      AWS           Spark

API 不应该由前端分别调用大量接口再拼装。

由 Job Service 提供一个 Comparison API，在后端完成聚合。

------------------------------------------------------------------------

# 9. Favourites

登录用户可以收藏 Job Posting。

规则：

-   同一用户不能重复收藏同一个职位；
-   收藏只保存 Job ID，不复制 Job 详情；
-   Job 详情属于 Job Service；
-   Interaction Service 不允许直接读取 Job Service 的数据库。

流程：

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

必须避免：

``` text
for each jobId:
    GET /jobs/{jobId}
```

这种 N+1 请求。

应该使用：

``` text
POST /internal/jobs/batch
```

一次获取所有 Job Details。

------------------------------------------------------------------------

# 10. Browsing History

当登录用户查看 Job Details 时：

``` text
POST /history/{jobId}
```

如果第一次查看：

``` text
INSERT
```

如果之前查看过：

``` text
UPDATE last_viewed_at
```

因此同一个用户对同一个 Job 只保留一条 history。

展示时按照：

``` text
last_viewed_at DESC
```

排序。

与 Favourite 一样：

Interaction Service 只保存：

``` text
user_id
job_posting_id
last_viewed_at
```

不复制 Job Title、Company、Salary 等信息。

------------------------------------------------------------------------

# 11. Admin Job Management

ADMIN 可以：

## Add Job

填写：

-   Role；
-   Title；
-   Company；
-   Location；
-   Salary Min；
-   Salary Max；
-   Employment Type；
-   Posted Date；
-   Description；
-   Skills。

创建 Job Posting 后，同时创建对应的 `job_posting_skills` 关系。

整个操作必须在 Job Service 内使用数据库事务。

------------------------------------------------------------------------

## Update Job

ADMIN 可以修改：

-   Role；
-   Title；
-   Company；
-   Location；
-   Salary；
-   Employment Type；
-   Posted Date；
-   Description；
-   Skills。

如果 Skills 被修改，需要同步更新关联表。

推荐在一个 Transaction 中：

``` text
update job_postings
delete old job_posting_skills
insert new job_posting_skills
commit
```

失败则 rollback。

------------------------------------------------------------------------

# 12. 微服务边界

最终后端固定为三个业务微服务。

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

负责：

``` text
Authentication
User Account
Authorization Identity
```

主要功能：

``` text
Register
Login
Current User
```

不负责：

``` text
Jobs
Skills
Favourite
History
Analytics
```

------------------------------------------------------------------------

# 14. Job Service

这是业务最核心的 Service。

负责：

``` text
Job Posting
Job Role
Skill
Job Search
Dashboard Analytics
Role Comparison
Admin Job Management
```

它拥有：

``` text
job_db
```

只有 Job Service 可以直接访问 job_db。

------------------------------------------------------------------------

# 15. Interaction Service

负责：

``` text
Favourite
Browsing History
```

拥有：

``` text
interaction_db
```

Interaction Service 可以通过 REST 调用 Job Service。

但禁止：

``` text
Interaction Service
        |
        X
        |
      job_db
```

这是微服务设计必须保持的边界。

------------------------------------------------------------------------

# 16. 数据库总体设计

逻辑上使用三个 Database / Schema：

``` text
MySQL Instance
|
+-- user_db
|
+-- job_db
|
+-- interaction_db
```

即使开发阶段运行在同一个 MySQL Server 中，也必须保持逻辑隔离。

这样未来可以：

``` text
user_db          -> independent database
job_db           -> independent database
interaction_db   -> independent database
```

而不需要重写业务模型。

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

role：

``` text
USER
ADMIN
```

不要保存明文 Password。

Spring Security 使用 BCrypt。

------------------------------------------------------------------------

# 18. job_db

## 18.1 job_roles

表示职业方向，而不是具体招聘记录。

例如：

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

表：

``` sql
CREATE TABLE job_roles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL UNIQUE,
    category TINYINT NOT NULL COMMENT 'Job role category: 0=SOFTWARE_DEVELOPMENT, 1=DATA_AI, 2=CLOUD_INFRASTRUCTURE, 3=CYBER_SECURITY, 4=BUSINESS_ANALYSIS'
);
```

------------------------------------------------------------------------

## 18.2 companies

公司作为独立实体维护，避免在每条招聘记录中重复存储公司名称，并为后续扩展
industry、website 等公司属性保留空间。

``` sql
CREATE TABLE companies (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'Unique company identifier',
    name VARCHAR(200) NOT NULL UNIQUE COMMENT 'Company display name',
    industry VARCHAR(100) COMMENT 'Industry the company belongs to'
) COMMENT='Companies that publish job postings';
```

一个 Company 可以发布多个 Job Posting。`job_postings` 通过 `company_id`
引用公司。

------------------------------------------------------------------------

## 18.3 job_postings

每一行代表一个招聘职位。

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

建议增加索引：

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

例如：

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

category 可以是：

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

Job Posting 和 Skill 是多对多关系。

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

表：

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

增加反向统计索引：

``` sql
CREATE INDEX idx_jps_skill
ON job_posting_skills(skill_id);
```

------------------------------------------------------------------------

# 19. interaction_db

这里有一个非常重要的微服务原则：

**interaction_db 不建立到 user_db 或 job_db 的数据库 Foreign Key。**

例如：

``` text
favourites.user_id
```

逻辑上对应：

``` text
user_db.users.id
```

但数据库层面不创建：

``` sql
FOREIGN KEY user_id REFERENCES user_db.users(id)
```

因为这会造成跨服务数据库耦合。

同理：

``` text
job_posting_id
```

只作为逻辑 ID。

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

索引：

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

索引：

``` sql
CREATE INDEX idx_history_user_time
ON browsing_history(user_id, last_viewed_at);
```

------------------------------------------------------------------------

# 20. 最终数据库 ER 关系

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

统一 API prefix：

``` text
/api
```

------------------------------------------------------------------------

## 21.1 User Service

### Register

``` http
POST /api/auth/register
```

Request：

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

Request：

``` json
{
  "email": "user@example.com",
  "password": "Password123"
}
```

Response：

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

Authentication：

``` text
Bearer JWT
```

------------------------------------------------------------------------

# 22. Job Service APIs

## Search Jobs

``` http
GET /api/jobs
```

Query Parameters：

``` text
keyword
location
skill
minSalary
employmentType
page
size
```

Example：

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

Role：

``` text
ADMIN only
```

------------------------------------------------------------------------

## Update Job

``` http
PUT /api/jobs/{id}
```

Role：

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

V1 限制：

``` text
exactly two role IDs
```

------------------------------------------------------------------------

## Internal Batch Job Lookup

``` http
POST /api/internal/jobs/batch
```

Request：

``` json
{
  "ids": [12, 45, 81]
}
```

Response：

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

该 API 主要供 Interaction Service 调用。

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

必须返回可直接展示的 Job 信息，而不是只返回 jobId。

Interaction Service 应：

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

重复访问执行：

``` text
update last_viewed_at
```

而不是插入重复数据。

------------------------------------------------------------------------

## Get History

``` http
GET /api/interactions/history
```

排序：

``` text
last_viewed_at DESC
```

------------------------------------------------------------------------

## Delete History Item

``` http
DELETE /api/interactions/history/{jobId}
```

------------------------------------------------------------------------

# 24. JWT 在微服务之间的处理

三个后端 Service 都应该可以验证 JWT。

逻辑：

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

Job Service 和 Interaction Service 不需要每个请求都向 User Service 查询
Session。

它们本地验证：

``` text
signature
expiration
role
userId
```

因此后端是 Stateless。

------------------------------------------------------------------------

# 25. Redis 当前用途

Redis **不用于 Session**。

当前只用于 Job Service 的 Analytics Cache。

适合缓存：

``` text
Popular Roles
Trending Roles
Popular Skills
```

例如：

``` text
dashboard:popular-roles
dashboard:trending-roles
dashboard:popular-skills
```

TTL：

``` text
5 minutes
```

模式：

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

Redis 故障：

``` text
Redis unavailable
       |
       v
fallback to MySQL
```

因此 Redis 不应该成为系统 Single Point of Failure。

ADMIN 修改招聘数据后，应主动删除相关 Dashboard Cache，避免等待 TTL
才刷新。

------------------------------------------------------------------------

# 26. Synthetic Dataset

当前项目不依赖外部招聘网站实时数据。

使用 Synthetic Dataset。

建议规模：

``` text
Job Postings: ~10,000
Job Roles: ~11
Skills: ~45
Time Range: latest 6 months
```

数据不能完全随机。

必须保证分析结果有意义。

例如：

``` text
Data Engineer
recent postings increase

Backend Developer
stable high volume

DevOps Engineer
moderate growth
```

技能也应该与 Role 有合理相关性。

例如：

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

生成数据时应设置随机种子，使 dataset 可以重复生成。

------------------------------------------------------------------------

# 27. 推荐项目目录

建议使用 Monorepo：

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

当前阶段 Docker Compose 可以用于本地开发。

Kubernetes manifests 后续再增加：

``` text
k8s/
```

当前不要提前生成复杂 K8s 配置。

------------------------------------------------------------------------

# 27.1 整数枚举与数据库注释规范

为提高数据库可读性、可维护性和长期扩展能力，固定业务分类使用整数 code
存储，并在 Java 层通过 Enum 显式映射。禁止依赖 Enum 声明顺序进行持久化。

当前映射：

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

所有使用整数枚举的数据库字段必须通过 SQL `COMMENT` 写明完整 code
mapping。Java Enum 必须保存显式 numeric code，并通过 JPA
`AttributeConverter` 完成双向映射；不要使用
`@Enumerated(EnumType.ORDINAL)`。

当映射发生变化时，必须同步更新：

``` text
Java Enum
+ JPA AttributeConverter
+ Database migration / SQL COMMENT
+ PROJECT_SPEC.md
```

数据库表、外键以及业务含义不明显的字段也应提供有意义的注释，避免无信息量的注释。目标是让后续开发者仅查看
schema 也能理解字段含义。

------------------------------------------------------------------------

# 28. 后端技术要求

推荐：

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

所有 Service 保持独立：

``` text
user-service/pom.xml
job-service/pom.xml
interaction-service/pom.xml
```

禁止把三个服务写成一个 Spring Boot Application。

------------------------------------------------------------------------

# 29. 前端技术要求

``` text
React
React Router
Axios / Fetch
```

页面至少包括：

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

ADMIN 不需要独立 `/admin` 页面。

管理员 Add / Edit Job 集成在 `/jobs` 和 Job Form 中即可。

------------------------------------------------------------------------

# 30. Error Handling

所有 Service 使用统一错误响应格式。

例如：

``` json
{
  "timestamp": "2026-10-09T10:30:00",
  "status": 404,
  "error": "JOB_NOT_FOUND",
  "message": "Job posting 123 does not exist"
}
```

至少处理：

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

必须进行后端 Validation。

例如：

Register：

``` text
email valid
password non-empty / minimum length
displayName non-empty
```

Job：

``` text
title required
company required
role required
salaryMin >= 0
salaryMax >= salaryMin
postedDate required
```

不要依赖前端 Validation 作为安全保证。

------------------------------------------------------------------------

# 32. Transaction Rules

必须使用 Transaction 的业务：

``` text
Create Job + Skills relationship
Update Job + Skills relationship
```

例如：

``` text
BEGIN

UPDATE job_postings

DELETE FROM job_posting_skills

INSERT INTO job_posting_skills ...

COMMIT
```

任何一步失败：

``` text
ROLLBACK
```

------------------------------------------------------------------------

# 33. Codex 实现原则

Codex 在实现项目时必须遵循以下原则。

### 原则 1：不要擅自改变架构

固定三个后端服务：

``` text
User Service
Job Service
Interaction Service
```

不要新增：

``` text
API Gateway
Kafka
RabbitMQ
Elasticsearch
Service Discovery
Config Server
```

除非后续明确要求。

------------------------------------------------------------------------

### 原则 2：保持数据库 ownership

``` text
User Service        -> user_db
Job Service         -> job_db
Interaction Service -> interaction_db
```

禁止跨数据库 Repository。

------------------------------------------------------------------------

### 原则 3：服务间通过 REST

当前唯一明确需要的同步服务调用：

``` text
Interaction Service
       |
       v
Job Service
```

用于 Favourite / History 的 Job Details 查询。

------------------------------------------------------------------------

### 原则 4：避免 N+1 Service Calls

禁止：

``` text
GET job 1
GET job 2
GET job 3
GET job 4
...
```

使用：

``` text
POST /api/internal/jobs/batch
```

------------------------------------------------------------------------

### 原则 5：先完成业务，再处理 Kubernetes

当前实现顺序：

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

不要反过来。

------------------------------------------------------------------------

# 34. 推荐 Codex 开发顺序

## Phase 1 --- Project Skeleton

创建：

``` text
frontend
user-service
job-service
interaction-service
database
```

确保三个 Spring Boot Service 可以分别启动。

------------------------------------------------------------------------

## Phase 2 --- Database

完成：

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

完成 migration / initialization scripts。

------------------------------------------------------------------------

## Phase 3 --- User Service

优先完成：

``` text
Register
Login
JWT
/users/me
Role
Spring Security
```

测试：

``` text
USER token
ADMIN token
expired token
invalid token
```

------------------------------------------------------------------------

## Phase 4 --- Job Service Core

完成：

``` text
Job List
Search
Filter
Pagination
Job Details
```

然后完成：

``` text
ADMIN Add Job
ADMIN Update Job
```

------------------------------------------------------------------------

## Phase 5 --- Dataset

生成约 10,000 条 Job Postings。

确认：

``` text
Role distribution meaningful
Skill distribution meaningful
Dates distributed across 6 months
Salary ranges realistic enough for demonstration
```

------------------------------------------------------------------------

## Phase 6 --- Analytics

实现：

``` text
Popular Roles
Trending Roles
Popular Skills
Recent Jobs
Role Comparison
```

必须通过 SQL/JPA 聚合动态计算。

禁止在代码里硬编码 Dashboard 数字。

------------------------------------------------------------------------

## Phase 7 --- Interaction Service

实现：

``` text
Favourite
History
Batch Job lookup integration
```

测试 Job Service 不可用时的错误处理。

------------------------------------------------------------------------

## Phase 8 --- Redis

只在核心 SQL Analytics 已经正确后加入 Redis。

不要先写缓存再写业务。

------------------------------------------------------------------------

## Phase 9 --- Frontend

实现完整用户流程：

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

ADMIN：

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

最终至少验证：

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

全部稳定后，再进入 Docker / Kubernetes / Cloud Deployment 阶段。

------------------------------------------------------------------------

# 35. Codex 首轮任务指令

把本文件提供给 Codex 后，第一轮不要让它直接生成整个项目。

建议第一条任务：

> Read PROJECT_SPEC.md completely before making any changes.\
> This file is the authoritative business and architecture specification
> for the project.\
> Do not introduce technologies or services that are not specified.\
> First inspect the existing repository and report: 1. the current
> project structure, 2. which required modules already exist, 3. which
> parts conflict with PROJECT_SPEC.md, 4. a phased implementation plan.
> Do not modify any code in this first step.

确认 Codex 理解项目后，再让它逐 Phase 实现。

------------------------------------------------------------------------

# 36. Codex 第二轮任务建议

如果仓库为空：

> Implement Phase 1 and Phase 2 only from PROJECT_SPEC.md. Create the
> monorepo skeleton for the React frontend and the three independent
> Spring Boot services. Create the MySQL schema/migration files for the
> seven specified tables. Do not implement Kubernetes, cloud deployment,
> Redis caching, or unrelated infrastructure yet. After implementation,
> show the resulting directory structure and explain how to run the
> database and each backend service locally.

之后每完成一个 Phase：

``` text
run
test
review
commit
```

再进入下一阶段。

不要一次让 Codex 实现：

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

否则很难定位问题。

------------------------------------------------------------------------

# 37. 当前冻结的业务设计

除非后续明确修改，以下内容视为已经确定：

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

# 38. 当前尚未冻结的基础设施设计

以下内容后续单独决定，不应该影响当前业务代码：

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

业务代码必须保持足够独立，使上述基础设施方案改变时，不需要重写核心业务逻辑。

------------------------------------------------------------------------

# 39. Definition of Done --- 当前业务阶段

进入 Kubernetes 阶段之前，系统至少应满足：

-   三个 Spring Boot 服务均可独立启动；
-   React 前端可以完整运行；
-   八张表正确创建；
-   Register/Login/JWT 正常；
-   USER/ADMIN 权限正确；
-   Job Search/Filter/Pagination 正常；
-   Job Detail 正常；
-   Dashboard 四类数据动态计算；
-   Role Comparison 正常；
-   Favourite 正常；
-   Browsing History 正常；
-   Interaction Service 不直接访问 job_db；
-   Batch Job API 避免 N+1；
-   ADMIN 可以新增和修改职位；
-   Redis 缓存正常；
-   Redis 失效时 Analytics 可以回退到 MySQL；
-   Synthetic Dataset 能稳定生成；
-   本地完整业务流程可以 Demo；
-   核心逻辑有基本测试；
-   没有把 Kubernetes 或 Cloud Provider 逻辑写死在业务代码中。

达到以上状态后，再开始下一阶段：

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

# 40. 工业级工程实现要求（前后端）

虽然本项目是课程项目，但前端和后端均必须按照**现代生产环境中常见的工程实践**进行设计和实现。

这里的"工业级"不是要求为了复杂而复杂，也不是要求堆叠大量中间件或企业框架，而是要求项目具备：

-   清晰的架构边界；
-   合理的职责分离；
-   一致的代码规范；
-   良好的可读性和可维护性；
-   可测试性；
-   可扩展性；
-   安全性；
-   配置外部化；
-   基本可观测性；
-   为后续 Docker、Kubernetes 和云端部署做好准备。

Codex **不得把本项目当作简单的课程 CRUD Demo
实现**，同时也不得以"工业级"为理由擅自增加没有明确业务价值的技术组件。

## 40.1 后端工程结构

三个 Spring Boot 微服务都应保持清晰、统一的工程结构。推荐：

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

各层职责必须明确：

``` text
Controller
→ 处理 HTTP 请求、参数和响应，不承载核心业务逻辑

Service
→ 业务规则、业务编排、事务边界

Repository
→ 数据持久化访问

Entity
→ 数据库持久化模型

DTO
→ 对外 API 输入/输出模型

Mapper
→ Entity 与 DTO 之间的转换

Client
→ 微服务之间的 REST 调用

Security
→ JWT、Authentication、Authorization

Exception
→ 统一异常模型与全局异常处理

Config
→ Framework / Infrastructure configuration
```

禁止：

``` text
Controller 直接访问 Repository
Controller 堆积业务逻辑
Repository 承担业务判断
REST API 直接暴露 JPA Entity
```

Entity 与 API Contract 必须解耦。

## 40.2 Dependency Injection

Spring Bean 默认使用 Constructor Injection。

推荐：

``` java
public JobService(JobRepository jobRepository) {
    this.jobRepository = jobRepository;
}
```

不要使用：

``` java
@Autowired
private JobRepository jobRepository;
```

这样可以提高依赖关系的可见性、可测试性和可维护性。

## 40.3 DTO 与 API Contract

所有对外 API 使用明确的 Request / Response DTO。

例如：

``` text
CreateJobRequest
UpdateJobRequest
JobSummaryResponse
JobDetailResponse
RoleComparisonResponse
LoginRequest
LoginResponse
```

不要直接把数据库 Entity 返回给前端。

数据库结构未来发生变化时，不应该被迫改变前端 API Contract。

## 40.4 Validation

使用 Bean Validation 对输入进行服务端校验，例如：

``` text
@NotBlank
@NotNull
@Email
@Size
@Min
@PositiveOrZero
```

前端 Validation 只用于用户体验。

**服务端 Validation 才是最终约束。**

## 40.5 Exception Handling

所有后端 Service 使用统一异常处理。

推荐：

``` text
@RestControllerAdvice
```

统一错误格式，例如：

``` json
{
  "timestamp": "2026-10-09T10:30:00",
  "status": 404,
  "error": "JOB_NOT_FOUND",
  "message": "Job posting 123 does not exist",
  "path": "/api/jobs/123"
}
```

禁止不同 Controller 自己随意设计不同错误结构。

## 40.6 Configuration Management

以下内容禁止硬编码在 Java / React 源代码中：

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

应通过：

``` text
application.yml
application-{profile}.yml
environment variables
```

进行外部配置。

开发、测试和未来生产环境应能够使用不同配置。

密码、JWT Secret 等敏感数据不得提交到 Git。

## 40.7 Logging

后端使用标准 Logging Framework，例如 SLF4J + Logback。

禁止：

``` java
System.out.println(...)
```

作为正式应用日志。

日志应该能够帮助定位：

``` text
request failure
authentication failure
downstream service failure
database failure
cache failure
important business operation
```

但禁止记录：

``` text
plain-text password
JWT token
database password
secret
```

日志应提供有意义的上下文，但不能泄露敏感数据。

## 40.8 Transaction

多步骤写操作必须明确事务边界。

例如：

``` text
Create Job
├── insert job_postings
└── insert job_posting_skills

Update Job
├── update job_postings
├── delete old relationships
└── insert new relationships
```

必须保证：

``` text
all succeed → COMMIT
any failure → ROLLBACK
```

事务逻辑应放在 Service 层。

## 40.9 数据库工程规范

数据库设计必须重视：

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

所有非显而易见的表和字段应提供有意义的 SQL `COMMENT`。

尤其是所有整数编码 Enum 字段，必须在数据库 Schema
中明确记录完整映射，例如：

``` sql
role TINYINT NOT NULL
    COMMENT 'User role: 0=USER, 1=ADMIN';
```

对应 Java Enum 必须维护显式 code。

禁止依赖：

``` java
Enum.ordinal()
@Enumerated(EnumType.ORDINAL)
```

推荐使用：

``` text
Enum explicit code
+
JPA AttributeConverter
```

Enum 映射发生变化时，必须同步更新：

``` text
Java Enum
JPA Converter
Database Migration
SQL COMMENT
PROJECT_SPEC.md
```

避免出现数据库中只有
`category = 2`，但后续开发人员无法理解其业务含义的情况。

## 40.10 Database Migration

数据库 Schema 必须可版本化、可重复创建。

不要依赖开发人员手工在本地修改数据库。

数据库结构变化必须通过版本化 migration 或明确的 schema scripts 管理。

后续选择 Flyway 等 migration 工具时，应保持：

``` text
V1
V2
V3
...
```

能够追踪数据库结构变化。

## 40.11 前端工程结构

React 前端也必须采用模块化、可维护的工程结构，而不是把业务全部写入
`App.jsx` 或少数大型组件。

推荐：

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

职责建议：

``` text
app/
→ 应用级配置和初始化

pages/
→ 页面级组件

components/
→ 可复用 UI 组件

features/
→ 按业务功能组织代码

services/
→ API / HTTP communication

hooks/
→ 可复用 React hooks

context/
→ 必要的全局状态，例如 Authentication

routes/
→ 路由和访问控制

types/
→ 共享数据类型

utils/
→ 无业务状态的通用工具
```

页面组件主要负责组合功能，不应该包含大量底层
HTTP、数据转换和复杂业务逻辑。

## 40.12 前端 API Layer

禁止在大量 React Components 中散落：

``` text
fetch(...)
axios.get(...)
axios.post(...)
```

HTTP 通信必须集中到统一 API / Service Layer。

例如：

``` text
services/
├── authApi
├── jobApi
├── interactionApi
└── httpClient
```

统一处理：

``` text
Base URL
Authorization header
Common error handling
Timeout
Response handling
```

这样未来 API 地址变化、加入 Kubernetes Ingress 或修改 Authentication
方式时，不需要修改大量组件。

## 40.13 前端状态处理

每个数据驱动页面都应明确处理：

``` text
loading
success
empty
error
```

不能只考虑成功情况。

例如 Dashboard 四个 Widget 应独立处理自己的状态。

一个 Widget 请求失败：

``` text
Trending Roles failed
```

不应该导致：

``` text
entire Dashboard failed
```

## 40.14 前端组件设计

组件应：

``` text
single-purpose
reasonably small
reusable where appropriate
easy to understand
```

避免：

``` text
1000-line App.jsx
巨大页面组件
重复 UI
重复 API logic
重复 authorization logic
```

但也不要为了"组件化"把一个简单页面拆成大量没有意义的小组件。

## 40.15 Authentication / Authorization

前端可以根据用户角色控制 UI：

``` text
USER
→ hide Add/Edit Job buttons

ADMIN
→ show Add/Edit Job buttons
```

但前端权限判断**绝不能作为真正的安全边界**。

后端必须再次验证：

``` text
JWT
Role
Endpoint permission
```

即使普通用户手工构造 ADMIN API 请求，后端也必须返回：

``` text
403 Forbidden
```

## 40.16 Security

项目至少遵循：

``` text
password hashing
JWT signature validation
JWT expiration validation
server-side authorization
server-side validation
no committed secrets
safe error responses
```

不要自行实现密码加密算法。

使用成熟框架提供的能力，例如 BCrypt。

不要在错误响应中暴露：

``` text
SQL statement
stack trace
database credential
secret
internal implementation detail
```

## 40.17 Testing

架构必须允许核心业务被独立测试。

测试重点包括：

``` text
business service logic
authorization
validation
repository queries
analytics calculation
REST endpoints
inter-service integration
```

尤其需要覆盖：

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

测试目标是验证有意义的业务行为，而不是单纯追求测试数量。

## 40.18 Code Quality

代码必须使用有业务意义的命名。

避免：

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

共享业务概念应该拥有明确的定义位置。

例如：

``` text
UserRole
JobRoleCategory
SkillCategory
EmploymentType
CacheKeys
```

不能在不同模块中重复写：

``` text
if (role == 1)
```

而应该通过 Enum / domain semantics 表达。

## 40.19 注释与可维护性

注释的目标是帮助未来维护者理解：

``` text
WHY
business meaning
non-obvious design decision
mapping
constraint
trade-off
```

不要写没有信息量的注释，例如：

``` java
// Get user
getUser();
```

但以下内容必须明确记录：

``` text
integer enum mapping
non-obvious SQL query
analytics calculation definition
cache invalidation reason
service boundary decision
important workaround
```

项目应达到这样的目标：

> 一个没有参与最初开发的队友，在阅读项目结构、代码、数据库 Schema 和
> PROJECT_SPEC
> 后，能够理解主要业务含义和设计原因，而不需要猜测数字、字段或隐含约定。

## 40.20 Observability 与后续 Kubernetes 准备

虽然当前阶段暂不实现 Kubernetes，但业务代码必须为未来容器化和 Kubernetes
部署做好准备。

后端应提供适合后续：

``` text
liveness
readiness
monitoring
```

使用的 Health Endpoint。

服务不能依赖本地文件系统保存核心业务状态。

应用实例应尽量保持 Stateless。

配置必须能够通过环境变量注入。

业务代码不得依赖：

``` text
specific GKE node
specific Pod name
specific Cloud SQL implementation
specific Kubernetes API
```

基础设施改变不应该迫使我们重写业务层。

## 40.21 Dependency Management

可以使用成熟、稳定、维护活跃的 Library / Framework 来解决明确问题。

例如不应该自行实现：

``` text
password hashing
JSON serialization
connection pooling
JWT cryptography primitives
```

但禁止为了让项目"看起来高级"而增加：

``` text
Kafka
RabbitMQ
Elasticsearch
Service Mesh
Spring Cloud Gateway
Config Server
复杂 DDD Framework
```

除非后续业务或基础设施设计明确需要。

每个重要 Dependency 都必须有明确用途。

## 40.22 工业级 ≠ 过度设计

本项目的工程决策优先级为：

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

而不是：

``` text
minimum code
```

也不是：

``` text
maximum technology count
```

本项目中的"工业级"定义为：

> 在与项目规模相匹配的前提下，采用专业软件工程中成熟的架构组织、代码规范、测试、安全、配置、日志、数据库和可维护性实践。

Codex 不得因为本要求而擅自扩大系统边界或增加不必要的基础设施。

------------------------------------------------------------------------

# 41. Codex 对本规范的执行要求

在修改或生成代码前，Codex 必须先完整阅读本文件。

本文件是当前阶段的业务和工程架构基准。

如果现有代码与本文冲突，Codex 应：

``` text
1. 明确指出冲突
2. 解释影响
3. 提出修改方案
4. 再进行实现
```

不要静默改变已经冻结的业务设计。

如果 Codex 认为某个设计存在明显技术问题，应先说明：

``` text
current specification
problem
recommended change
trade-off
```

再等待确认或按照明确指令修改。

不得自行新增业务、数据库表、微服务或基础设施组件。

工程实现必须同时满足：

``` text
Business correctness
+
Industrial-grade maintainability
+
Project-scale simplicity
```
