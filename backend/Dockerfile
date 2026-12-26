# Multi-stage image (build context: repository root)
FROM eclipse-temurin:17-jdk AS builder

WORKDIR /workspace/backend

# Copy wrapper and POM first to cache Maven dependencies across source changes
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn ./.mvn
RUN chmod +x mvnw && ./mvnw -B -DskipTests dependency:go-offline

COPY backend/src ./src
# backend/pom.xml packages ${project.basedir}/../frontend into static/
COPY frontend /workspace/frontend
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:17-jre-alpine

RUN addgroup -S app && adduser -S app -G app

WORKDIR /app

COPY --from=builder --chown=app:app /workspace/backend/target/selab-0.1.0.jar /app/app.jar

USER app

EXPOSE 8080

ARG APP_VERSION=dev
ENV APP_VERSION=${APP_VERSION}

# Align JVM heap with the 512 MB container limit, leaving headroom for metaspace and threads
ENV JAVA_TOOL_OPTIONS="-XX:InitialRAMPercentage=25.0 -XX:MaxRAMPercentage=70.0 -XX:+ExitOnOutOfMemoryError"

HEALTHCHECK --interval=10s --timeout=3s --start-period=45s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
