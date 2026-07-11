#!/bin/sh
set -eu

bootstrap_secret=/run/secrets/database-bootstrap-password
migrator_secret=/run/secrets/database-migrator-password
app_secret=/run/secrets/database-app-password

for secret_file in "$bootstrap_secret" "$migrator_secret" "$app_secret"; do
	if [ ! -s "$secret_file" ]; then
		echo "Falta un secreto de base de datos obligatorio" >&2
		exit 1
	fi
done

bootstrap_password=$(cat "$bootstrap_secret")
migrator_password=$(cat "$migrator_secret")
app_password=$(cat "$app_secret")

if [ -z "$bootstrap_password" ] || [ -z "$migrator_password" ] || [ -z "$app_password" ]; then
	echo "Los secretos de base de datos no pueden estar vacíos" >&2
	exit 1
fi

for role_password in "$migrator_password" "$app_password"; do
	if [ "$(printf '%s' "$role_password" | wc -l | tr -d ' ')" -ne 0 ]; then
		echo "Las contraseñas de roles deben ocupar una sola línea" >&2
		exit 1
	fi
done

escaped_migrator_password=$(printf '%s' "$migrator_password" | sed "s/'/''/g")
escaped_app_password=$(printf '%s' "$app_password" | sed "s/'/''/g")
export PGPASSWORD="$bootstrap_password"

psql -X -v ON_ERROR_STOP=1 <<SQL
DO \$\$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'task_manager_migrator') THEN
        CREATE ROLE task_manager_migrator;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'task_manager_app') THEN
        CREATE ROLE task_manager_app;
    END IF;
END
\$\$;

ALTER ROLE task_manager_migrator WITH
    LOGIN
    PASSWORD '$escaped_migrator_password'
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOINHERIT
    NOREPLICATION
    NOBYPASSRLS
    CONNECTION LIMIT 10;

ALTER ROLE task_manager_app WITH
    LOGIN
    PASSWORD '$escaped_app_password'
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOINHERIT
    NOREPLICATION
    NOBYPASSRLS
    CONNECTION LIMIT 50;

SELECT format(
    'ALTER DATABASE %I OWNER TO task_manager_migrator',
    current_database()
) \gexec

SELECT format(
    'REVOKE CONNECT, TEMPORARY ON DATABASE %I FROM PUBLIC',
    current_database()
) \gexec

SELECT format(
    'GRANT CONNECT ON DATABASE %I TO task_manager, task_manager_migrator, task_manager_app',
    current_database()
) \gexec

ALTER SCHEMA public OWNER TO task_manager_migrator;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO task_manager_migrator;

SELECT format(
    'ALTER TABLE %I.%I OWNER TO task_manager_migrator',
    schemaname,
    tablename
)
FROM pg_tables
WHERE schemaname = 'public'
  AND tableowner = 'task_manager'
\gexec

SELECT format(
    'ALTER SEQUENCE %I.%I OWNER TO task_manager_migrator',
    schemaname,
    sequencename
)
FROM pg_sequences
WHERE schemaname = 'public'
  AND sequenceowner = 'task_manager'
\gexec
SQL
