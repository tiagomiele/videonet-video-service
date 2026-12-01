# syntax=docker/dockerfile:1.7
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace

COPY pom.xml ./
# O Maven Central às vezes responde 429; sem retry, a falha fica gravada no ~/.m2 da camada.
RUN for tentativa in 1 2 3; do \
      mvn -B -q -U -DskipTests dependency:go-offline && break; \
      [ "$tentativa" = 3 ] && exit 1; sleep 20; \
    done

COPY src/ src/
RUN mvn -B -U -DskipTests package

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app
COPY --from=builder /workspace/target/videonet-video-service.jar /app/app.jar
USER 10001:10001
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD wget -qO- "http://localhost:${SERVER_PORT:-8080}/actuator/health/liveness" || exit 1
ENTRYPOINT ["sh","-c","exec java $JAVA_OPTS -jar /app/app.jar"]
