# Build from the repository root: docker build -f backend/Dockerfile -t energyhub-backend .
FROM eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:e1a6ad3d4280bd8c0e501c240b51c85534caf2322a2ae9156fc64ed263f3892f AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts settings-gradle.lockfile build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY backend backend
RUN ./gradlew --no-daemon :backend:bootJar

FROM eclipse-temurin:25.0.5.1_2-jre-noble@sha256:22979b66470fe2b26bfe2716793388ddcc131cc6965772f1d0383c8154138fdd
RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin energyhub
COPY --from=build --chown=root:root /workspace/backend/build/libs/energyhub-backend.jar /app/energyhub-backend.jar
USER 10001
# Inside a container the application must listen on all interfaces; publish the port to loopback only.
ENV ENERGYHUB_SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/energyhub-backend.jar"]
