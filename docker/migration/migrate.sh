#!/bin/sh
set -eu

migrator_secret=/run/secrets/database-migrator-password

if [ ! -s "$migrator_secret" ]; then
	echo "Falta el secreto del rol de migraciones" >&2
	exit 1
fi

FLYWAY_PASSWORD=$(cat "$migrator_secret")
if [ -z "$FLYWAY_PASSWORD" ]; then
	echo "El secreto del rol de migraciones no puede estar vacío" >&2
	exit 1
fi

export FLYWAY_PASSWORD
exec flyway migrate
