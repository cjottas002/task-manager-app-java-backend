FROM eclipse-temurin:25-jdk-alpine@sha256:5ecfde8e5ecde5954ea3721155b345ef56c1d579b940c761318ad4c05959a151 AS build

WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw \
	&& ./mvnw --no-transfer-progress -Dmaven.test.skip=true dependency:go-offline

COPY src src
RUN ./mvnw --no-transfer-progress -Dmaven.test.skip=true clean package

FROM flyway/flyway:12.4.0-alpine@sha256:b43c3d9b7227687682a9124451ac3dbc9b0003eca65290ad1dcda760345bc680 AS migration

USER root
RUN addgroup -S -g 10002 migration \
	&& adduser -S -D -H -u 10002 -G migration -s /sbin/nologin migration
COPY src/main/resources/db/migration/*.sql /flyway/migrations/
COPY docker/migration/afterMigrate.sql /flyway/migrations/afterMigrate.sql
COPY --chmod=0555 docker/migration/migrate.sh /usr/local/bin/task-manager-migrate

ENV HOME=/tmp \
	FLYWAY_LOCATIONS=filesystem:/flyway/migrations
USER 10002:10002
ENTRYPOINT ["/usr/local/bin/task-manager-migrate"]

FROM eclipse-temurin:25-jre-alpine@sha256:28db6fdf60e38945e43d840c0333aeaec66c15943070104f7586fd3c9d1665b0 AS runtime

WORKDIR /app
RUN addgroup -S -g 10001 spring \
	&& adduser -S -D -H -u 10001 -G spring -s /sbin/nologin spring
COPY --from=build --chown=10001:10001 /workspace/target/task-manager-app-java-backend-1.0.0.jar app.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
