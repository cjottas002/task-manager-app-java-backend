# Task Manager

Backend API para gestionar tareas personales. Expone un contrato REST versionado,
autenticación JWT y persistencia PostgreSQL. El frontend no forma parte de este
proyecto: se desarrollará como una aplicación Angular independiente.

## Funcionalidades

- Creación, edición, consulta, filtrado y eliminación de tareas.
- Estados pendiente y completada.
- Identificadores UUID y control de concurrencia optimista.
- Aislamiento de tareas por usuario.
- API REST v1 documentada con OpenAPI.
- Autenticación de API mediante JWT RS256 y refresh tokens rotatorios.
- CORS configurable, preparado para Angular en `http://localhost:4200`.
- Migraciones versionadas de PostgreSQL con Flyway.
- Probes de salud para despliegues y monitorización.

## Tecnologías

- Java 21
- Spring Boot 4
- Spring Web MVC
- Spring Data JPA e Hibernate
- Spring Security y OAuth2 Resource Server
- PostgreSQL 18
- Flyway
- Maven Wrapper
- Docker y Docker Compose
- JUnit, Mockito y Testcontainers

Coordenadas Maven: `org.taskmanager.jlortega:task-manager-app-java-backend:1.0.0`.

## Arquitectura

El código está organizado por funcionalidad y cada módulo separa sus
responsabilidades:

```text
src/main/java/org/taskmanager/jlortega
├── config
├── identity
│   ├── domain
│   ├── application
│   ├── infrastructure
│   └── presentation
├── shared
└── task
    ├── domain
    ├── application
    ├── infrastructure
    └── presentation
```

El dominio no depende de Spring ni de Hibernate. Las entidades JPA permanecen en
infraestructura y se convierten mediante mappers explícitos. Los controllers
trabajan con formularios, view models o DTOs y nunca exponen las entidades de
persistencia.

```text
Cliente HTTP → REST Controller → Application Service → Repository Port
                                                    ↓
                                           JPA Adapter → PostgreSQL
```

## Requisitos

Para ejecutar todo con contenedores solamente se necesita:

- Docker con Docker Compose.

Para ejecutar la aplicación desde el equipo se necesita además:

- JDK 21.
- OpenSSL para generar las claves RSA locales.

No es necesario instalar Maven: el repositorio incluye Maven Wrapper.

## Inicio rápido con Docker

Levanta PostgreSQL, genera las claves JWT locales e inicia la aplicación:

```bash
docker compose up --build
```

Cuando los contenedores estén saludables estarán disponibles:

- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- OpenAPI: [http://localhost:8080/v3/api-docs/task-manager-v1](http://localhost:8080/v3/api-docs/task-manager-v1)
- Readiness: [http://localhost:8080/readyz](http://localhost:8080/readyz)
- Liveness: [http://localhost:8080/livez](http://localhost:8080/livez)

Credenciales del perfil de demostración:

```text
Usuario: demo
Contraseña: demo1234
```

La contraseña puede cambiarse mediante la variable `DEMO_PASSWORD`.

El origen permitido para el futuro frontend Angular se configura con
`CORS_ALLOWED_ORIGINS`; en desarrollo vale `http://localhost:4200` por defecto.

Para detener el entorno:

```bash
docker compose down
```

Los datos se conservan en volúmenes. Para eliminarlos expresamente:

```bash
docker compose down --volumes
```

## Desarrollo local

Levanta únicamente PostgreSQL:

```bash
docker compose up -d postgres
```

Genera un par de claves RSA para JWT:

```bash
mkdir -p .local/jwt
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 \
  -out .local/jwt/private.pem
openssl pkey -in .local/jwt/private.pem -pubout \
  -out .local/jwt/public.pem
chmod 600 .local/jwt/private.pem
```

Ejecuta Spring Boot con el perfil de demostración:

```bash
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

La configuración local puede personalizarse copiando `.env.example` o
exportando sus variables en el entorno.

### IntelliJ IDEA

El repositorio incluye la configuración compartida `Task Manager Java Backend`. IntelliJ
debe importar el proyecto desde `pom.xml` y utilizar el JDK 21.

Antes del primer arranque, inicia PostgreSQL y genera las claves RSA con los
comandos de la sección anterior. Después selecciona `Task Manager Java Backend` en la
barra de configuraciones y pulsa **Run** o **Debug**.

Si la aplicación está levantada mediante Compose, detén únicamente su contenedor
para liberar el puerto 8080 sin apagar PostgreSQL:

```bash
docker compose stop app
```

## API REST

La API utiliza el prefijo `/api/v1` y responde con errores
`application/problem+json` conforme a RFC 9457.

### Autenticación

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/api/v1/auth/login` | Inicia sesión y emite access y refresh token |
| `POST` | `/api/v1/auth/refresh` | Rota el refresh token y emite un nuevo par |
| `POST` | `/api/v1/auth/logout` | Revoca el refresh token |
| `GET` | `/api/v1/auth/me` | Devuelve el usuario autenticado |

### Tareas

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/api/v1/tasks` | Lista paginada con filtro opcional por estado |
| `GET` | `/api/v1/tasks/{id}` | Obtiene una tarea |
| `POST` | `/api/v1/tasks` | Crea una tarea |
| `PUT` | `/api/v1/tasks/{id}` | Actualiza una tarea |
| `PATCH` | `/api/v1/tasks/{id}/status` | Cambia el estado de una tarea |
| `DELETE` | `/api/v1/tasks/{id}` | Elimina una tarea usando `If-Match` |

Salvo login y refresh, las peticiones requieren un access token:

```http
Authorization: Bearer <access-token>
```

El fichero [http/task-manager-api.http](http/task-manager-api.http) contiene
peticiones preparadas para probar el flujo completo.

## Base de datos y migraciones

PostgreSQL es la fuente de datos de la aplicación. Hibernate valida el modelo y
Flyway aplica las migraciones SQL de `src/main/resources/db/migration` al iniciar
el perfil local.

En producción las migraciones se ejecutan mediante un contenedor independiente.
La aplicación utiliza un rol con permisos DML y no recibe credenciales para
modificar el esquema ni el historial de Flyway.

## Pruebas

Ejecutar los tests unitarios y slices:

```bash
./mvnw test
```

Ejecutar la verificación completa:

```bash
./mvnw clean verify
```

La suite completa contiene tests unitarios, de integración y E2E. Los tests de
integración crean un PostgreSQL efímero mediante Testcontainers, por lo que
requieren Docker en ejecución.

## Empaquetado

Generar el JAR ejecutable:

```bash
./mvnw clean package
```

Ejecutarlo con un entorno y perfil previamente configurados:

```bash
java -jar target/task-manager-app-java-backend-1.0.0.jar
```

## Configuración de producción

El fichero `compose.prod.yaml` define un despliegue autocontenido con Nginx,
aplicación, PostgreSQL, aprovisionamiento de roles y migraciones. Solamente Nginx
publica puertos; la aplicación y la base de datos permanecen en redes internas.

Preparación básica:

```bash
cp .env.prod.example .env.prod
umask 077
mkdir -p -m 700 secrets/prod
openssl rand -base64 32 > secrets/prod/database-bootstrap-password.txt
openssl rand -base64 32 > secrets/prod/database-migrator-password.txt
openssl rand -base64 32 > secrets/prod/database-app-password.txt
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 \
  -out secrets/prod/jwt-private.pem
openssl pkey -in secrets/prod/jwt-private.pem -pubout \
  -out secrets/prod/jwt-public.pem
chmod 700 secrets/prod
chmod 444 secrets/prod/*
```

También deben copiarse el certificado y la clave TLS correspondientes a
`APP_HOST`. Los nombres de todos los secretos esperados están documentados en
[secrets/SECRET_NAMES.md](secrets/SECRET_NAMES.md).

Después se configuran `APP_HOST`, `APP_IMAGE` y `MIGRATION_IMAGE` en `.env.prod`.
Las imágenes deben fijarse por digest:

```text
registry.example.com/task-manager-app-java-backend@sha256:...
```

El entorno se inicia con:

```bash
docker compose --env-file .env.prod -f compose.prod.yaml up -d
```

## Seguridad

- La API es completamente stateless y utiliza JWT RS256 de corta duración.
- No se crean sesiones HTTP y CSRF está deshabilitado porque la autenticación no
  utiliza cookies.
- Los refresh tokens son opacos, se rotan con cada uso y sólo se almacena su hash
  SHA-256. La reutilización de un token revocado invalida los tokens activos del
  usuario.
- El propietario de una tarea se obtiene siempre del usuario autenticado; nunca
  se acepta desde un formulario o DTO.
- Nginx termina TLS 1.2/1.3, valida el hostname, limita login y refresh por IP y
  restringe tamaño y tiempo de las peticiones.
- PostgreSQL separa los roles bootstrap, migrador y aplicación siguiendo el
  principio de mínimo privilegio.
- Contraseñas, certificados, claves privadas, JWT y refresh tokens no deben
  versionarse ni registrarse en logs.
- La clave privada JWT de producción debe estar en formato PKCS#8 y la pública en
  formato X.509. Cambiar la clave invalida los access tokens existentes.
- Swagger y los detalles internos de Actuator están deshabilitados en producción.

Los ficheros reales de configuración y secretos están excluidos por `.gitignore`;
el repositorio sólo incluye ejemplos y la lista de nombres esperados.

## Licencia

Este repositorio no declara actualmente una licencia de distribución.
