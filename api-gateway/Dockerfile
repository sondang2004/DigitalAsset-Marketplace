# ======================
# Stage 1: Build
# ======================
FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app

# Cài Maven thủ công
RUN apt-get update \
 && apt-get install -y maven \
 && mvn -v

# Copy parent pom
COPY pom.xml ./parent-pom.xml

# Copy pom của api-gateway
COPY api-gateway/pom.xml pom.xml

# Resolve dependencies
RUN mvn dependency:go-offline -B

# Copy source
COPY api-gateway/src src

# Build jar
RUN mvn clean package -DskipTests

# ======================
# Stage 2: Runtime
# ======================
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
