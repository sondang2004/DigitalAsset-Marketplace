# ======================
# Stage 1: Build
# ======================
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn -N install

# Build product-service
WORKDIR /app/product-service
COPY product-service/pom.xml pom.xml

# Resolve dependencies
RUN mvn dependency:go-offline -B

# Copy source
COPY product-service/src /app/product-service/src

# Build the application
RUN mvn clean package -DskipTests

# ======================
# Stage 2: Runtime
# ======================
FROM eclipse-temurin:21-jre
WORKDIR /app

# Cập nhật và cài đặt ClamAV, FFmpeg, fonts và các gói cần thiết
RUN apt-get update && \
    apt-get install -y \
        clamav clamav-daemon \
        ffmpeg \
        fonts-dejavu-core \
        fonts-freefont-ttf \
        curl \
    && freshclam \
    && rm -rf /var/lib/apt/lists/*

# Tạo user không root để chạy ứng dụng
RUN addgroup --system spring && adduser --system spring --ingroup spring
USER spring:spring

# Copy JAR file từ stage build
COPY --from=builder /app/product-service/target/*.jar app.jar

EXPOSE 8083

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD curl --fail --silent http://localhost:8083/product/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]