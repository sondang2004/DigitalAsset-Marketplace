# ======================
# Stage 1: Build
# ======================
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn -N install

WORKDIR /app/download-service
COPY download-service/pom.xml pom.xml

RUN mvn dependency:go-offline -B

# Copy source
COPY download-service/src /app/download-service/src

# Build the application
RUN mvn clean package -DskipTests

# ======================
# Stage 2: Runtime
# ======================
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN apk add --no-cache curl

RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=builder /app/download-service/target/download-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8085
# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD curl --fail --silent http://localhost:8085/download/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
