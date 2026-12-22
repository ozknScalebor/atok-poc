# Builds both backend images from one context:
#   docker build -f backend/Dockerfile --target server -t atok-server backend
#   docker build -f backend/Dockerfile --target simulator -t aydes-simulator backend
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY . .
RUN mvn -B -ntp -DskipTests -pl atok-server,aydes-simulator -am package

FROM eclipse-temurin:25-jre AS server
RUN useradd --system --uid 10001 atok && mkdir -p /data/media && chown atok /data/media
USER atok
COPY --from=build /src/atok-server/target/atok-server-*.jar /app/atok-server.jar
ENV ATOK_MEDIA_DIR=/data/media JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/atok-server.jar"]

FROM eclipse-temurin:25-jre AS simulator
RUN useradd --system --uid 10001 aydes
USER aydes
COPY --from=build /src/aydes-simulator/target/aydes-simulator-*-exec.jar /app/aydes-simulator.jar
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "/app/aydes-simulator.jar"]
