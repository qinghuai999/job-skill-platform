#!/usr/bin/env bash
#
# load_seed.sh - load the synthetic dataset into the local docker compose MySQL and clear
#                the cached dashboard analytics in Redis.
#
# Usage (from any directory):
#     database/seed/load_seed.sh
#
# Steps:
#   1. Check that docker, the seed file, the running mysql container and the migrated
#      schema are all there, and stop with a clear message if one is missing.
#   2. Feed job_seed.sql to the mysql client inside the container, connected as job_svc.
#      job_svc is the job-service account: it only has privileges on job_db, so the load
#      cannot touch the other services' schemas. root is never used.
#   3. Delete the three dashboard cache keys in Redis so the API recomputes them.
#   4. Print the row counts.
#
# The load REPLACES every company and job posting: job_seed.sql deletes them and inserts
# the dataset again inside one transaction. Running the script again is therefore safe, and
# it is also how the relative posting dates are made current again.
#
# No password is read or typed on the host. The job_svc password already exists inside the
# mysql container as the environment variable JOB_DB_PASSWORD (see docker-compose.yml).

# set: change shell options for the rest of the script.
#   -e           exit as soon as a command fails
#   -u           treat the use of an unset variable as an error
#   -o pipefail  a pipeline fails if any command in it fails, not only the last one
set -euo pipefail

# fail MESSAGE: report an error and stop.
#   echo ... >&2  print the message to standard error instead of standard output
#   exit 1        end the script with a non-zero (failure) status
fail() {
  echo "ERROR: $*" >&2
  exit 1
}

# Absolute path of the directory this script lives in, whatever the caller's current
# directory is.
#   ${BASH_SOURCE[0]}  the path this script was started with
#   dirname            strips the file name and leaves the directory
#   cd DIR && pwd      enters that directory and prints it as an absolute path
#   --                 marks the end of options, so a path that starts with "-" is safe
#   $( ... )           captures what the commands inside print
SEED_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

# The repository root is two levels above database/seed.
REPO_ROOT="$(cd -- "$SEED_DIR/../.." && pwd)"

# The generated SQL file that will be loaded.
SEED_FILE="$SEED_DIR/job_seed.sql"

# command -v NAME: succeeds only if the shell can find a program called NAME.
#   >/dev/null 2>&1  discard normal output and error output; only the status matters
#   A || B           run B only when A failed
command -v docker >/dev/null 2>&1 \
  || fail "docker was not found on PATH. Install Docker Desktop and start it."

# docker compose version: prints the Compose version; fails if the Compose plugin is missing.
docker compose version >/dev/null 2>&1 \
  || fail "'docker compose' is not available. Install the Docker Compose plugin."

# [ -f FILE ]: true when FILE exists and is a regular file.
[ -f "$SEED_FILE" ] \
  || fail "$SEED_FILE does not exist. Generate it with: python3 \"$SEED_DIR/generate_seed.py\""
[ -f "$REPO_ROOT/docker-compose.yml" ] \
  || fail "docker-compose.yml was not found in $REPO_ROOT."

# cd: work from the repository root. docker compose looks in the current directory for
# docker-compose.yml and for .env, which is what makes the script independent of where it
# was called from.
cd -- "$REPO_ROOT"

# docker compose ps: list the containers of this compose project.
#   --status running  only containers that are running right now
#   --services        print the service names only, one per line
#   2>&1              capture error output too, so it can be shown in the message
running_services="$(docker compose ps --status running --services 2>&1)" \
  || fail "'docker compose ps' failed. Is Docker running, and does $REPO_ROOT/.env exist? Output: $running_services"

# grep: look for the mysql service in that list.
#   -q        print nothing; the exit status says whether there was a match
#   -x        the whole line must be exactly "mysql"
#   <<< TEXT  pass TEXT to the command as its standard input
grep -q -x mysql <<< "$running_services" \
  || fail "the mysql container is not running. Start it from $REPO_ROOT with: docker compose up -d"

# job_mysql [MYSQL OPTIONS]: run the mysql client inside the mysql container as job_svc.
# SQL comes from standard input (or from --execute).
#   docker compose exec mysql  run a command inside the running container of service "mysql"
#   -T                         do not allocate a terminal, so input can be redirected from a file
#   sh -c '...' sh "$@"        run the quoted text in the container's shell. It is in single
#                              quotes so that $JOB_DB_PASSWORD is expanded INSIDE the container,
#                              not on the host. The arguments after it become $0 and "$@"
#                              there, which passes this function's options through unchanged.
#   MYSQL_PWD="..."            hands the password to the client through its environment, so
#                              it never appears on a command line or in the process list
#   exec                       replace the shell with the mysql client, so its exit status
#                              is what the caller sees
#   --user=job_svc             connect as the least-privileged job-service account
#   --default-character-set=utf8mb4  send and receive text as UTF-8
#   job_db                     the schema (database) to use
job_mysql() {
  docker compose exec -T mysql sh -c \
    'MYSQL_PWD="$JOB_DB_PASSWORD" exec mysql --user=job_svc --default-character-set=utf8mb4 "$@" job_db' \
    sh "$@"
}

# The seed refers to role ids 1-11 and skill ids 1-46 from the job-service migrations
# (V2 and V3). Check that they exist before deleting anything.
#   --batch              plain tab-separated output without a table border
#   --skip-column-names  no header line, so the output is just the value
#   --execute=SQL        run this statement and exit
reference_rows="$(job_mysql --batch --skip-column-names --execute="
  SELECT CONCAT((SELECT COUNT(*) FROM job_roles WHERE id BETWEEN 1 AND 11), ' roles, ',
                (SELECT COUNT(*) FROM skills WHERE id BETWEEN 1 AND 46), ' skills');")" \
  || fail "could not read job_db as job_svc. Start job-service once so that Flyway creates the schema, then run this script again."

# [ A = B ]: true when the two strings are equal.
[ "$reference_rows" = "11 roles, 46 skills" ] \
  || fail "job_db has $reference_rows, but the seed needs the 11 roles and 46 skills of the job-service migrations (start job-service once to apply them)."

echo "Loading $SEED_FILE into job_db as job_svc ..."

# SECONDS: bash counts elapsed whole seconds in this variable; setting it to 0 restarts the count.
SECONDS=0

# Load the dataset.
#   < FILE  send the file on the host to the mysql client's standard input
# The client stops at the first error. The file is one transaction, so a failed load is
# rolled back when the connection closes and the previous data is still there.
job_mysql < "$SEED_FILE" \
  || fail "the load failed (see the MySQL error above). The transaction was rolled back; nothing changed."

echo "Loaded in ${SECONDS}s."

# Clear the cached dashboard analytics, otherwise the API keeps serving the old figures
# until the cache expires (5 minutes). Redis is only a cache, so a failure here is a
# warning and not an error.
#   docker compose exec -T redis  run a command inside the redis container, without a terminal
#   redis-cli                     the Redis command-line client; connects to localhost:6379
#   DEL key [key ...]             delete the keys and print how many of them existed
#   2>&1                          capture error output too
#   if ...; then ... else ... fi  the else branch runs when the command failed
if deleted_keys="$(docker compose exec -T redis redis-cli \
    DEL dashboard:popular-roles dashboard:trending-roles dashboard:popular-skills 2>&1)"; then
  echo "Dashboard cache cleared ($deleted_keys cached key(s) deleted)."
else
  echo "WARNING: could not clear the dashboard cache in Redis ($deleted_keys)." >&2
  echo "         The dashboard may show the old figures for up to 5 minutes." >&2
fi

# Print what is in the database now.
#   --table  draw the result as a bordered table (the default only in an interactive terminal)
job_mysql --table --execute="
  SELECT 'companies' AS table_name, COUNT(*) AS row_count FROM companies
  UNION ALL SELECT 'job_postings', COUNT(*) FROM job_postings
  UNION ALL SELECT 'job_posting_skills', COUNT(*) FROM job_posting_skills;
  SELECT MIN(posted_date) AS oldest_posting, MAX(posted_date) AS newest_posting,
         DATE(UTC_TIMESTAMP() + INTERVAL 10 HOUR) AS today_in_brisbane
  FROM job_postings;" \
  || fail "the data was loaded, but the row counts could not be read."

echo "Done."
