# Backend image: Spring Boot API + FFmpeg (the background video processing runs inside this container)

# ---- build: compiles the jar with the project's own Maven wrapper ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
# Keeps the build inside the memory of a small server (the swap file covers the rest)
ENV MAVEN_OPTS="-Xmx450m"
COPY .mvn .mvn
COPY mvnw pom.xml ./
# The wrapper may have Windows line endings when the project was cloned on Windows
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
# Dependencies first, so a change in the code does not download them again
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package && cp target/*.jar app.jar

# ---- run ----
FROM eclipse-temurin:25-jre
# ffmpeg and ffprobe (HLS, thumbnails), curl (health check)
RUN apt-get update \
    && apt-get install -y --no-install-recommends ffmpeg curl \
    && rm -rf /var/lib/apt/lists/*
# Not root; the same user owns the video folder, so a new volume is writable
RUN useradd --system --uid 10001 --create-home app \
    && mkdir -p /app/storage \
    && chown -R app:app /app
USER app
WORKDIR /app
COPY --from=build --chown=app:app /build/app.jar app.jar

# Videos, thumbnails and HLS output: mount a volume here (docker-compose.yml does)
ENV STORAGE_ROOT=/app/storage
VOLUME /app/storage
EXPOSE 8090

HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fs http://localhost:8090/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
