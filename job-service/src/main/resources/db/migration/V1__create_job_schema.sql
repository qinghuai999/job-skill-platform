CREATE TABLE job_roles (
    id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Unique job role identifier',
    name     VARCHAR(100) NOT NULL COMMENT 'Career direction, e.g. Backend Developer. Not an individual vacancy',
    category TINYINT      NOT NULL COMMENT 'Job role category: 0=SOFTWARE_DEVELOPMENT, 1=DATA_AI, 2=CLOUD_INFRASTRUCTURE, 3=CYBER_SECURITY, 4=BUSINESS_ANALYSIS',
    PRIMARY KEY (id),
    UNIQUE KEY uk_job_roles_name (name)
) COMMENT = 'Career directions that job postings are grouped and compared by';

CREATE TABLE companies (
    id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Unique company identifier',
    name     VARCHAR(200) NOT NULL COMMENT 'Company display name',
    industry VARCHAR(100)          COMMENT 'Industry the company belongs to; unknown when NULL',
    PRIMARY KEY (id),
    UNIQUE KEY uk_companies_name (name)
) COMMENT = 'Companies that publish job postings';

CREATE TABLE skills (
    id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'Unique skill identifier',
    name     VARCHAR(100) NOT NULL COMMENT 'Skill display name, e.g. Java',
    category TINYINT      NOT NULL COMMENT 'Skill category: 0=PROGRAMMING_LANGUAGE, 1=FRAMEWORK, 2=DATABASE, 3=CLOUD, 4=DEVOPS, 5=DATA, 6=AI_ML',
    PRIMARY KEY (id),
    UNIQUE KEY uk_skills_name (name)
) COMMENT = 'Skills that a job posting can require';

CREATE TABLE job_postings (
    id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT 'Unique job posting identifier; referenced logically by interaction_db',
    role_id         BIGINT        NOT NULL COMMENT 'Career direction this vacancy belongs to',
    title           VARCHAR(200)  NOT NULL COMMENT 'Vacancy title as advertised',
    company_id      BIGINT        NOT NULL COMMENT 'Company that published the vacancy',
    location        VARCHAR(150)  NOT NULL COMMENT 'City or region of the vacancy',
    salary_min      DECIMAL(12,2)          COMMENT 'Lower bound of the annual salary; NULL when not advertised',
    salary_max      DECIMAL(12,2)          COMMENT 'Upper bound of the annual salary; NULL when not advertised',
    employment_type TINYINT       NOT NULL COMMENT 'Employment type: 0=FULL_TIME, 1=PART_TIME, 2=CONTRACT, 3=CASUAL',
    posted_date     DATE          NOT NULL COMMENT 'Date the vacancy was published; drives recency and trend analytics',
    description     TEXT                   COMMENT 'Free-text vacancy description',
    PRIMARY KEY (id),
    CONSTRAINT fk_job_role FOREIGN KEY (role_id) REFERENCES job_roles (id),
    CONSTRAINT fk_job_company FOREIGN KEY (company_id) REFERENCES companies (id)
) COMMENT = 'One row per advertised vacancy';

CREATE INDEX idx_job_role ON job_postings (role_id);
CREATE INDEX idx_job_posted_date ON job_postings (posted_date);
CREATE INDEX idx_job_location ON job_postings (location);
CREATE INDEX idx_job_salary_min ON job_postings (salary_min);

CREATE TABLE job_posting_skills (
    job_posting_id BIGINT NOT NULL COMMENT 'Job posting that requires the skill',
    skill_id       BIGINT NOT NULL COMMENT 'Required skill',
    PRIMARY KEY (job_posting_id, skill_id),
    CONSTRAINT fk_jps_job FOREIGN KEY (job_posting_id) REFERENCES job_postings (id) ON DELETE CASCADE,
    CONSTRAINT fk_jps_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
) COMMENT = 'Many-to-many link between job postings and the skills they require';

-- The primary key is ordered by posting; skill popularity is counted the other way round.
CREATE INDEX idx_jps_skill ON job_posting_skills (skill_id);
