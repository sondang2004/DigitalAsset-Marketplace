# ======================
# Stage 1: Build
# ======================
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn -N install

# Build user-service
WORKDIR /app/user-service
COPY user-service/pom.xml pom.xml

# Resolve dependencies
RUN mvn dependency:go-offline -B

# Copy source
COPY user-service/src /app/user-service/src

# Build the application
RUN mvn clean package -DskipTests

# ======================
# Stage 2: Runtime
# ======================
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN apk add --no-cache curl

RUN addgroup -S spring && adduser -S spring -G spring
RUN mkdir -p /app/uploads/avatars \
    && chown -R spring:spring /app/uploads
USER spring:spring

COPY --from=builder /app/user-service/target/*.jar app.jar

EXPOSE 8082
# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD curl --fail --silent http://localhost:8082/user/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
