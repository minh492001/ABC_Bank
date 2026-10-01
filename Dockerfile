# Stage 1: build application
FROM maven:3.9.6-eclipse-temurin-21-jammy AS builder

WORKDIR /app

# Copy the Project Object Model (POM) file from the host to the container's WORKDIR (/app).
COPY pom.xml .

# Download project dependencies
RUN mvn dependency:go-offline -B

# Copy the application's source code
COPY src ./src

# Package the Spring Boot application into a JAR file (skip unit tests for faster builds)
RUN mvn clean package -DskipTests

# Stage 2: build production ready image and run
# Set up runtime environemnt
FROM eclipse-temurin:21-jre-jammy

# Set the working directory inside the container
WORKDIR /app

# Create and run using a non-root user to avoid container takeover
RUN addgroup --system spring && adduser --system --ingroup spring spring
USER spring:spring

# Copy the final executable JAR file from the 'builder' stage's target directory
COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8090

# Define the command to run the application with JVM memory optimizations
ENTRYPOINT ["java", "-XX:+UseG1GC", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]