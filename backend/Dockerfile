# Build stage: use Maven and JDK 25 to compile the Spring Boot API.
FROM maven:3.9-eclipse-temurin-25 AS build
# Keep the build context and generated artifact under one predictable directory.
WORKDIR /workspace
# Copy dependency metadata first so Docker can cache the dependency layer.
COPY backend/pom.xml backend/pom.xml
# Include the shared Flyway migration source in the build context.
COPY database/migrations database/migrations
# Resolve dependencies before copying source files, preserving the cache when only code changes.
RUN cd backend && mvn -B -q dependency:go-offline
# Add application source and resources after the cacheable dependency step.
COPY backend/src backend/src
# Package the executable Spring Boot jar.
RUN cd backend && mvn -B -DskipTests package

# Runtime stage: use a smaller JRE-only image without the build toolchain.
FROM eclipse-temurin:25-jre
# Set the runtime working directory.
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 app \
    && mkdir -p /app/data/fleet-photos && chown -R app:app /app
# Copy only the packaged API artifact from the build stage.
COPY --from=build /workspace/backend/target/edudrive-api-0.1.0-SNAPSHOT.jar /app/app.jar
USER app
# Document the HTTP port used by the Spring Boot API.
EXPOSE 8080
# Start the API and let the JVM size its heap from the container memory limit.
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75.0","-jar","/app/app.jar"]
