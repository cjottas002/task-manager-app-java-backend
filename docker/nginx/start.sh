#!/bin/sh
set -eu

case "${APP_HOST:-}" in
	""|.*|*.|*..*|*[!A-Za-z0-9.-]*)
		echo "APP_HOST debe ser un hostname DNS canónico" >&2
		exit 1
		;;
esac

envsubst '${APP_HOST}' \
	< /opt/task-manager/nginx.conf.template \
	> /tmp/nginx.conf

exec nginx -c /tmp/nginx.conf -g 'daemon off;'
