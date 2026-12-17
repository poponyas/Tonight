#!/bin/sh
set -eu

: "${POSTGRES_HOST:?Set POSTGRES_HOST}"
: "${POSTGRES_DB:?Set POSTGRES_DB}"
: "${POSTGRES_USER:?Set POSTGRES_USER}"
: "${POSTGRES_PASSWORD:?Set POSTGRES_PASSWORD}"
: "${APP_POSTGRES_USER:?Set APP_POSTGRES_USER}"
: "${APP_POSTGRES_PASSWORD:?Set APP_POSTGRES_PASSWORD}"
: "${CHAT_POSTGRES_USER:?Set CHAT_POSTGRES_USER}"
: "${CHAT_POSTGRES_PASSWORD:?Set CHAT_POSTGRES_PASSWORD}"

if [ "$APP_POSTGRES_USER" = "$POSTGRES_USER" ] ||
   [ "$CHAT_POSTGRES_USER" = "$POSTGRES_USER" ] ||
   [ "$APP_POSTGRES_USER" = "$CHAT_POSTGRES_USER" ]; then
    echo 'Administrative, Go and chat roles must have different names' >&2
    exit 1
fi

export PGPASSWORD="$POSTGRES_PASSWORD"
exec psql --no-psqlrc --host="$POSTGRES_HOST" --port=5432 \
    --username="$POSTGRES_USER" --dbname="$POSTGRES_DB" \
    --set=ON_ERROR_STOP=on --file=/security/app_role.sql
