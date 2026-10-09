-- user_id and job_posting_id are logical references to user_db.users.id and job_db.job_postings.id.
-- There are deliberately no foreign keys: those tables belong to other services, and a
-- cross-schema constraint would couple this service's database to theirs.

CREATE TABLE favourites (
    id             BIGINT    NOT NULL AUTO_INCREMENT COMMENT 'Unique favourite identifier',
    user_id        BIGINT    NOT NULL COMMENT 'Logical reference to user_db.users.id; no foreign key across services',
    job_posting_id BIGINT    NOT NULL COMMENT 'Logical reference to job_db.job_postings.id; job details are fetched from job-service, never copied here',
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'When the user saved the job (UTC)',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_job (user_id, job_posting_id)
) COMMENT = 'Job postings a user has saved. A user can save a given job at most once';

-- Serves "list my favourites, newest first". The lookup by user alone is already
-- covered by the leading column of uk_user_job.
CREATE INDEX idx_favourites_user_created ON favourites (user_id, created_at);

CREATE TABLE browsing_history (
    id             BIGINT    NOT NULL AUTO_INCREMENT COMMENT 'Unique history entry identifier',
    user_id        BIGINT    NOT NULL COMMENT 'Logical reference to user_db.users.id; no foreign key across services',
    job_posting_id BIGINT    NOT NULL COMMENT 'Logical reference to job_db.job_postings.id; job details are fetched from job-service, never copied here',
    last_viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'Most recent time the user opened the job (UTC); refreshed on every repeat view',
    PRIMARY KEY (id),
    UNIQUE KEY uk_history_user_job (user_id, job_posting_id)
) COMMENT = 'One row per user and job: a repeat view updates last_viewed_at instead of adding a row';

CREATE INDEX idx_history_user_time ON browsing_history (user_id, last_viewed_at);
