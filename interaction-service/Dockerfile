# ---- Stage 1: build the jar ----
# BUILDPLATFORM = the machine doing the build. A jar runs on any CPU,
# so this stage never needs emulation, even when the final image is
# built for another architecture.
FROM --platform=$BUILDPLATFORM eclipse-temurin:17-jdk AS build
WORKDIR /app

# Maven wrapper and project definition
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/

# Build the jar. Tests are skipped here because they need Docker (Testcontainers).
# The cache mount keeps downloaded dependencies between builds.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -q -B package -DskipTests

# ---- Stage 2: runtime image ----
# Only the JRE and the jar: no JDK, no Maven, no source code.
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Do not run as root.
USER 1000:1000

# Documents the port the service listens on (8081 user, 8082 job, 8083 interaction).
EXPOSE 8083

# Let the JVM use up to 75% of the container's memory limit for the heap.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]