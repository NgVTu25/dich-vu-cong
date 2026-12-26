# Build from the repo root (dockerContext: .) so the image can bundle database/migrations.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY backend/citizen-api/ .
COPY infra/gradle-mirror.init.gradle /tmp/
RUN sed -i "s/\r$//" gradlew && sh ./gradlew bootJar --no-daemon --init-script /tmp/gradle-mirror.init.gradle

FROM flyway/flyway:13.15.0 AS flyway

FROM eclipse-temurin:21-jre
COPY --from=flyway /flyway /flyway
COPY database/migrations /flyway/sql
COPY --from=build /src/build/libs/citizen-api-*.jar /app/app.jar
# Flyway takes a Postgres lock, so both APIs may run migrate at the same time safely.
CMD export DB_URL="jdbc:postgresql://$DB_HOST:$DB_PORT/$DB_NAME" \
 && /flyway/flyway -url="$DB_URL" -user="$DB_USER" -password="$DB_PASSWORD" -connectRetries=10 migrate \
 && exec java -XX:MaxRAMPercentage=75 -jar /app/app.jar
