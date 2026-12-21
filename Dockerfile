# syntax=docker/dockerfile:1
# One image: the React app is built and bundled into the Spring Boot jar,
# so the browser and the API share one origin (no CORS needed in production).

# ---- 1. Build the frontend ----
FROM node:22-alpine AS web
WORKDIR /web
COPY insurance-frontend/package.json insurance-frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY insurance-frontend/ ./
ARG VITE_SHOW_DEMO_LOGINS=false
ENV VITE_SHOW_DEMO_LOGINS=$VITE_SHOW_DEMO_LOGINS
RUN npm run build

# ---- 2. Build the backend (with the frontend inside) ----
FROM maven:3.10.2-eclipse-temurin-27 AS api
WORKDIR /api
COPY insurance-management-system/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY insurance-management-system/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -q -B -DskipTests package && cp target/insurance-management-system-*.jar app.jar

# ---- 3. Small runtime image ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
# Run as a normal user, never root.
RUN addgroup -S app && adduser -S app -G app
COPY --from=api --chown=app:app /api/app.jar app.jar
USER app
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    FORWARD_HEADERS=framework
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q UP || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
