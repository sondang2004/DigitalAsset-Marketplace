# ======================
# Stage 1: Build
# ======================
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn -N install

WORKDIR /app/payment-service
COPY payment-service/pom.xml pom.xml

RUN mvn dependency:go-offline -B

# Copy source
COPY payment-service/src /app/payment-service/src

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

COPY --from=builder /app/payment-service/target/*.jar app.jar

EXPOSE 8086
# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD curl --fail --silent http://localhost:8086/payment/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
