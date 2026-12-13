#!/bin/sh
# Each backend service owns its own database (and schema ownership boundary).
set -e
for db in transactions rewards; do
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres -c "CREATE DATABASE $db"
done
