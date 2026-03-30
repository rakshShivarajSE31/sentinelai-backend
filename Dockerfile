FROM eclipse-temurin:17-jdk-alpine
WORKDIR /app

# Step 1 — Copy ONLY pom.xml first
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Step 2 — Download dependencies (cached as long as pom.xml doesn't change)
RUN ./mvnw dependency:go-offline -B

# Step 3 — Copy source code (this layer rebuilds when code changes)
COPY src ./src

# Step 4 — Build the JAR
RUN ./mvnw clean package -DskipTests -B

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "target/sentinelai-backend-0.0.1-SNAPSHOT.jar"]