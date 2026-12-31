FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn --batch-mode -DskipTests package

FROM eclipse-temurin:17-jre-jammy
RUN apt-get update \
    && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system campusconnect \
    && useradd --system --gid campusconnect campusconnect
WORKDIR /app
COPY --from=build /build/target/CampusConnect-0.0.1-SNAPSHOT.jar /app/campusconnect.jar
USER campusconnect
ENV SPRING_PROFILES_ACTIVE=hosted
EXPOSE 8080
ENTRYPOINT ["java", "-Djava.awt.headless=true", "-XX:+UseSerialGC", "-XX:MaxRAMPercentage=50", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/campusconnect.jar"]
