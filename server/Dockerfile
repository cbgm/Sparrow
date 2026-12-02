# syntax=docker/dockerfile:1.7

FROM gradle:9.6.1-jdk21 AS build

WORKDIR /workspace

COPY --chown=gradle:gradle . .

# The build runs on the server next to running services (Coolify): the project's 4 GB Gradle and 3 GB Kotlin daemon
# heaps would take all memory of a small machine and get services killed, so this build keeps to about 2 GB.
RUN --mount=type=cache,target=/home/gradle/.gradle,sharing=locked \
    gradle \
    -Dorg.gradle.jvmargs="-Xmx1536m -Dfile.encoding=UTF-8" \
    -Pkotlin.compiler.execution.strategy=in-process \
    :server:node-registry:installDist \
    :server:presence-directory:installDist \
    :server:mailbox:installDist \
    :server:federation:installDist \
    :server:gateway:installDist \
    --no-daemon \
    --no-configuration-cache \
    --no-parallel \
    --max-workers=2

FROM eclipse-temurin:21-jre

ARG SERVICE

ENV SERVICE=${SERVICE}
# Without a limit every JVM may take a quarter of the machine's memory; several services on one server then run it out
# of memory. Override in the compose file when a service needs more.
ENV JAVA_TOOL_OPTIONS="-Xmx512m -XX:MaxMetaspaceSize=192m -XX:+UseSerialGC"

WORKDIR /app

COPY --from=build "/workspace/server/${SERVICE}/build/install/${SERVICE}/" /app/

RUN mkdir -p /data && \
    chown -R 65532:65532 /app /data && \
    if [ "$SERVICE" = "gateway" ]; then \
        mkdir -p /var/lib/sparrow/blobs && \
        chown -R 65532:65532 /var/lib/sparrow; \
    fi

USER 65532:65532

ENTRYPOINT ["/bin/sh", "-c", "exec /app/bin/$SERVICE"]
