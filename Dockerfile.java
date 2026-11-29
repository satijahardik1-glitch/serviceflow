# Spring Boot backend + built React frontend in one image.
#   docker build -f Dockerfile.java -t serviceflow-java .

# ---- 1. build the React frontend
FROM node:20-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# ---- 2. build the Spring Boot jar
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY backend-java/pom.xml .
RUN mvn -B -q dependency:go-offline
COPY backend-java/src ./src
RUN mvn -B -q -DskipTests package

# ---- 3. runtime
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/target/serviceflow.jar app.jar
COPY --from=web /web/dist /app/frontend-dist
ENV ENVIRONMENT=production FRONTEND_DIST=/app/frontend-dist JAVA_OPTS="-XX:MaxRAMPercentage=75"
USER app
EXPOSE 8000
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s \
  CMD wget -qO- http://127.0.0.1:${PORT:-8000}/api/health || exit 1
# Render/Railway/Fly inject PORT; the app reads it (default 8000).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
