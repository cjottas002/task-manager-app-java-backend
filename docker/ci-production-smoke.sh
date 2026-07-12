#!/usr/bin/env bash
set -Eeuo pipefail

if [[ "${ALLOW_DESTRUCTIVE_PRODUCTION_SMOKE:-}" != "1" ]]; then
	echo "Define ALLOW_DESTRUCTIVE_PRODUCTION_SMOKE=1 para usar el entorno efímero" >&2
	exit 1
fi

project_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$project_root"

secrets_dir=$(mktemp -d)
umask 077

export APP_IMAGE=${APP_IMAGE:-task-manager-app-java-backend:local}
export MIGRATION_IMAGE=${MIGRATION_IMAGE:-task-manager-migrations:local}
export APP_HOST=${APP_HOST:-task-manager.local}
export HTTP_PORT=${HTTP_PORT:-18080}
export HTTPS_PORT=${HTTPS_PORT:-18443}
export POSTGRES_DB=${POSTGRES_DB:-task_manager}
export DB_BOOTSTRAP_PASSWORD_SECRET_FILE="$secrets_dir/database-bootstrap-password.txt"
export DB_MIGRATOR_PASSWORD_SECRET_FILE="$secrets_dir/database-migrator-password.txt"
export DB_APP_PASSWORD_SECRET_FILE="$secrets_dir/database-app-password.txt"
export JWT_PRIVATE_KEY_SECRET_FILE="$secrets_dir/jwt-private.pem"
export JWT_PUBLIC_KEY_SECRET_FILE="$secrets_dir/jwt-public.pem"
export TLS_CERTIFICATE_SECRET_FILE="$secrets_dir/tls-certificate.pem"
export TLS_PRIVATE_KEY_SECRET_FILE="$secrets_dir/tls-private-key.pem"

compose=(docker compose -f compose.prod.yaml)

cleanup() {
	local exit_code=$?
	trap - EXIT
	if [[ $exit_code -ne 0 ]]; then
		"${compose[@]}" ps -a || true
		"${compose[@]}" logs --no-color || true
	fi
	"${compose[@]}" down --volumes --remove-orphans >/dev/null 2>&1 || true
	rm -rf "$secrets_dir"
	exit "$exit_code"
}
trap cleanup EXIT

bootstrap_password=$(openssl rand -hex 32)
migrator_password=$(openssl rand -hex 32)
app_password=$(openssl rand -hex 32)
printf '%s' "$bootstrap_password" > "$DB_BOOTSTRAP_PASSWORD_SECRET_FILE"
printf '%s' "$migrator_password" > "$DB_MIGRATOR_PASSWORD_SECRET_FILE"
printf '%s' "$app_password" > "$DB_APP_PASSWORD_SECRET_FILE"

openssl genpkey \
	-algorithm RSA \
	-pkeyopt rsa_keygen_bits:3072 \
	-out "$JWT_PRIVATE_KEY_SECRET_FILE" >/dev/null 2>&1
openssl pkey \
	-in "$JWT_PRIVATE_KEY_SECRET_FILE" \
	-pubout \
	-out "$JWT_PUBLIC_KEY_SECRET_FILE" >/dev/null 2>&1
openssl req \
	-x509 \
	-newkey rsa:2048 \
	-nodes \
	-days 1 \
	-subj "/CN=$APP_HOST" \
	-addext "subjectAltName=DNS:$APP_HOST" \
	-keyout "$TLS_PRIVATE_KEY_SECRET_FILE" \
	-out "$TLS_CERTIFICATE_SECRET_FILE" >/dev/null 2>&1
chmod 700 "$secrets_dir"
chmod 444 "$secrets_dir"/*

"${compose[@]}" down --volumes --remove-orphans >/dev/null 2>&1 || true
"${compose[@]}" config --quiet
"${compose[@]}" up --detach

edge_health=starting
for _ in $(seq 1 90); do
	edge_health=$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' task-manager-edge 2>/dev/null || true)
	if [[ "$edge_health" == "healthy" ]]; then
		break
	fi
	if [[ "$edge_health" == "unhealthy" ]]; then
		break
	fi
	sleep 1
done
[[ "$edge_health" == "healthy" ]]

canonical_curl=(curl --silent --show-error --insecure --resolve "$APP_HOST:$HTTPS_PORT:127.0.0.1")
ready_body=$("${canonical_curl[@]}" "https://$APP_HOST:$HTTPS_PORT/readyz")
[[ "$ready_body" == *'"status":"UP"'* ]]

headers=$("${canonical_curl[@]}" --dump-header - --output /dev/null "https://$APP_HOST:$HTTPS_PORT/login")
grep -qi '^Strict-Transport-Security: max-age=31536000; includeSubDomains' <<<"$headers"
grep -qi '^Content-Security-Policy:' <<<"$headers"

openapi_code=$("${canonical_curl[@]}" --output /dev/null --write-out '%{http_code}' "https://$APP_HOST:$HTTPS_PORT/v3/api-docs")
[[ "$openapi_code" == "404" ]]

redirect_headers=$(curl --silent --show-error --dump-header - --output /dev/null -H "Host: $APP_HOST" "http://127.0.0.1:$HTTP_PORT/probe")
grep -q '^HTTP/1.1 308' <<<"$redirect_headers"
grep -qi "^Location: https://$APP_HOST/probe" <<<"$redirect_headers"

unknown_host_code=$(curl --silent --insecure --output /dev/null --write-out '%{http_code}' -H 'Host: attacker.invalid' "https://127.0.0.1:$HTTPS_PORT/readyz" || true)
[[ "$unknown_host_code" == "000" ]]

rate_codes=""
for _ in $(seq 1 8); do
	code=$("${canonical_curl[@]}" \
		--output /dev/null \
		--write-out '%{http_code}' \
		-H 'Content-Type: application/json' \
		-d '{"username":"nobody","password":"incorrect"}' \
		"https://$APP_HOST:$HTTPS_PORT/api/v1/auth/login")
	rate_codes+=" $code"
done
[[ " $rate_codes " == *" 429 "* ]]

role_state=$("${compose[@]}" exec -T postgres psql -X -P pager=off -U task_manager -d "$POSTGRES_DB" -Atc \
	"SELECT rolname || '|' || rolsuper || '|' || rolcreatedb || '|' || rolcreaterole FROM pg_roles WHERE rolname IN ('task_manager_app', 'task_manager_migrator') ORDER BY rolname")
grep -qx 'task_manager_app|false|false|false' <<<"$role_state"
grep -qx 'task_manager_migrator|false|false|false' <<<"$role_state"

wrong_owner_count=$("${compose[@]}" exec -T postgres psql -X -P pager=off -U task_manager -d "$POSTGRES_DB" -Atc \
	"SELECT COUNT(*) FROM pg_tables WHERE schemaname = 'public' AND tablename IN ('tasks', 'app_users', 'refresh_tokens', 'flyway_schema_history') AND tableowner <> 'task_manager_migrator'")
[[ "$wrong_owner_count" == "0" ]]

privileges=$("${compose[@]}" exec -T postgres psql -X -P pager=off -U task_manager -d "$POSTGRES_DB" -Atc \
	"SELECT has_table_privilege('task_manager_app','app_users','SELECT'), has_table_privilege('task_manager_app','app_users','UPDATE'), has_table_privilege('task_manager_app','tasks','INSERT'), has_table_privilege('task_manager_app','flyway_schema_history','SELECT'), has_schema_privilege('task_manager_app','public','CREATE'), has_database_privilege('task_manager_app',current_database(),'CONNECT'), has_database_privilege('task_manager_app',current_database(),'TEMP')")
[[ "$privileges" == "t|f|t|f|f|t|f" ]]

if "${compose[@]}" exec -T -e PGPASSWORD="$app_password" postgres \
	psql -X -v ON_ERROR_STOP=1 -h 127.0.0.1 -U task_manager_app -d "$POSTGRES_DB" \
	-c 'CREATE TABLE privilege_probe(id integer)' >/dev/null 2>&1; then
	echo "El rol runtime ha podido crear tablas" >&2
	exit 1
fi

app_identity=$("${compose[@]}" exec -T app id -u)
[[ "$app_identity" == "10001" ]]
if "${compose[@]}" exec -T app sh -c 'touch /app/should-not-write' >/dev/null 2>&1; then
	echo "El filesystem de la aplicación no es de sólo lectura" >&2
	exit 1
fi
"${compose[@]}" exec -T app sh -c 'touch /tmp/write-probe && rm /tmp/write-probe'

app_secrets=$("${compose[@]}" exec -T app sh -c 'ls -1 /run/secrets')
[[ "$app_secrets" != *bootstrap* ]]
[[ "$app_secrets" != *migrator* ]]
[[ -z "$(docker port task-manager-postgres)" ]]
[[ "$(docker inspect --format '{{.State.ExitCode}}|{{.Config.User}}' task-manager-db-bootstrap)" == "0|70:70" ]]
[[ "$(docker inspect --format '{{.State.ExitCode}}|{{.Config.User}}' task-manager-migration)" == "0|10002:10002" ]]

echo "Smoke de producción correcto: TLS, rate limit, migraciones, roles y contenedores"
