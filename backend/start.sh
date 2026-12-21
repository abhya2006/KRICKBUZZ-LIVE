#!/bin/sh
set -eu

# Render supplies the internal PostgreSQL connection string.
if [ -n "${DATABASE_URL:-}" ] && [ -z "${DB_URL:-}" ]; then
  address="${DATABASE_URL#*@}"
  export DB_URL="jdbc:postgresql://${address}"
fi
export SERVER_PORT="${SERVER_PORT:-${PORT:-8080}}"
exec java -jar /app/app.jar
