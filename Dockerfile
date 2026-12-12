# syntax=docker/dockerfile:1

# ---------- Etapa 1: compilación (JDK + Gradle + Node que descarga el plugin de Vaadin) ----------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Capa de caché de dependencias: solo cambia si cambia el build.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

# Código fuente y build de producción (empaqueta el frontend de Vaadin).
COPY src ./src
RUN ./gradlew --no-daemon bootJar -Pvaadin.productionMode=true -x test \
    && cp build/libs/gestion-equipos-controlados-*-SNAPSHOT.jar /workspace/app.jar

# ---------- Etapa 2: runtime (solo JRE, sin código fuente ni JDK) ----------
FROM eclipse-temurin:25-jre
RUN groupadd --system --gid 10001 gec \
    && useradd --system --uid 10001 --gid gec --home-dir /app --shell /usr/sbin/nologin gec
WORKDIR /app
COPY --from=build --chown=gec:gec /workspace/app.jar /app/app.jar

USER gec
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75" \
    TZ=America/Santo_Domingo
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /actuator/health HTTP/1.0\\r\\nHost: localhost\\r\\n\\r\\n' >&3 && grep -q '\"status\":\"UP\"' <&3"]

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
