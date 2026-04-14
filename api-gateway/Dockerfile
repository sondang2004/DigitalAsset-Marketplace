FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY api-gateway /app/api-gateway
COPY pom.xml /app

WORKDIR /app/api-gateway
RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# 👇 COPY JAR
COPY --from=builder /app/api-gateway/target/*.jar app.jar

# 👇 QUAN TRỌNG: copy config vào container
COPY api-gateway/src/main/resources/application.yml /app/application.yml
COPY api-gateway/src/main/resources/application-docker.yml /app/application-docker.yml

EXPOSE 8080

# 👇 ép Spring dùng config ngoài
ENTRYPOINT ["java", "-jar", "app.jar", "--spring.config.location=file:/app/application.yml,file:/app/application-docker.yml"]