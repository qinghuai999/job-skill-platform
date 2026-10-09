#!/bin/bash
# Creates one schema and one database account per microservice.
#
# Each account is granted privileges on its own schema only, so a service cannot read
# another service's tables even though all three schemas share one MySQL server.
# Tables are NOT created here: each service owns its schema and migrates it with Flyway.
#
# Executed by the MySQL container entrypoint the first time the data volume is initialised.
set -euo pipefail

: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD is required}"
: "${USER_DB_PASSWORD:?USER_DB_PASSWORD is required}"
: "${JOB_DB_PASSWORD:?JOB_DB_PASSWORD is required}"
: "${INTERACTION_DB_PASSWORD:?INTERACTION_DB_PASSWORD is required}"

create_schema_and_user() {
  local schema="$1" user="$2" password="$3"
  MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot <<SQL
CREATE DATABASE IF NOT EXISTS \`${schema}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '${user}'@'%' IDENTIFIED BY '${password}';
GRANT ALL PRIVILEGES ON \`${schema}\`.* TO '${user}'@'%';
SQL
}

create_schema_and_user user_db        user_svc        "$USER_DB_PASSWORD"
create_schema_and_user job_db         job_svc         "$JOB_DB_PASSWORD"
create_schema_and_user interaction_db interaction_svc "$INTERACTION_DB_PASSWORD"

MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -e "FLUSH PRIVILEGES;"
