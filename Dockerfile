FROM eclipse-temurin:21-jdk-alpine@sha256:1ff763083f2993d57d0bf374ab10bb3e2cb873af6c13a04458ebbd3e0337dc76 AS build

WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw \
	&& ./mvnw --no-transfer-progress -Dmaven.test.skip=true dependency:go-offline

COPY src src
RUN ./mvnw --no-transfer-progress -Dmaven.test.skip=true clean package

FROM flyway/flyway:12.11.0-alpine@sha256:6bf3a713f52c4d803a88501f8409dda2191e9ccba1454358a6de2c4cc65f71b0 AS migration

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

FROM eclipse-temurin:21-jre-alpine@sha256:3f08b13888f595cc49edabea7250ba69499ba25602b267da591720769400e08c AS runtime

WORKDIR /app
RUN addgroup -S -g 10001 spring \
	&& adduser -S -D -H -u 10001 -G spring -s /sbin/nologin spring
COPY --from=build --chown=10001:10001 /workspace/target/task-manager-app-java-backend-1.0.0.jar app.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
