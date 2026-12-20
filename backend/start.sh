#!/bin/sh
set -eu

# Render supplies a postgres URI. JDBC accepts credentials separately.
if [ -z "${SPRING_DATASOURCE_URL:-}" ] && [ -n "${RENDER_DATABASE_URL:-}" ]; then
    case "$RENDER_DATABASE_URL" in
        postgresql://*@*/*|postgres://*@*/*)
            address=${RENDER_DATABASE_URL##*@}
            export SPRING_DATASOURCE_URL="jdbc:postgresql://${address%%\?*}?sslmode=require"
            ;;
        *) echo "Invalid Render database URI" >&2; exit 1 ;;
    esac
fi
unset RENDER_DATABASE_URL
exec java -jar /app/campusnest.jar
