# Ficheros de secretos de producción

El despliegue espera estos ficheros fuera del control de versiones:

- `secrets/prod/database-bootstrap-password.txt`
- `secrets/prod/database-migrator-password.txt`
- `secrets/prod/database-app-password.txt`
- `secrets/prod/jwt-private.pem`
- `secrets/prod/jwt-public.pem`
- `secrets/prod/tls-certificate.pem`
- `secrets/prod/tls-private-key.pem`

Las tres contraseñas de PostgreSQL deben ser distintas, aleatorias y ocupar una
sola línea. Los nombres pueden cambiarse mediante las variables `*_SECRET_FILE`
de `.env.prod`.

La clave JWT privada debe ser PKCS#8, la pública X.509 y el certificado TLS debe
contener la cadena que corresponda al hostname configurado en `APP_HOST`. Este
documento no contiene valores de secretos.

Con Docker Compose local, los secretos `file:` conservan UID/GID del host. Usa el
directorio `secrets/prod` con modo `0700` y sus ficheros con `0444`: otros usuarios
del host no pueden atravesar el directorio, mientras los procesos no-root de cada
contenedor pueden leer exclusivamente los secretos que Compose les monta. En un
orquestador real, sustituye estos ficheros por su gestor nativo de secretos.
