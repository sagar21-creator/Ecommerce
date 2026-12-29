# Build stage: compiles the jar. Run from the backend folder (see docker-compose.prod.yml).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package && cp target/*.jar /app.jar

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* && useradd --system --create-home --uid 10001 shop && mkdir -p /data/uploads /data/private && chown -R shop /data
USER shop
WORKDIR /home/shop
COPY --from=build /app.jar app.jar
ENV UPLOAD_DIR=/data/uploads PRIVATE_DIR=/data/private SPRING_PROFILES_ACTIVE=prod JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s CMD curl -fs http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java","-jar","app.jar"]
