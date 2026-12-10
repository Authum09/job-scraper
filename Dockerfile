# Stufe 1: bauen
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -B package -DskipTests

# Stufe 2: ausführen
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/job-tracker-0.0.1-SNAPSHOT.jar app.jar
ENV SERVER_ADDRESS=0.0.0.0
ENTRYPOINT ["java", "-jar", "app.jar"]