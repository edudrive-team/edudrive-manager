# Construit le JAR Spring Boot puis le copie dans l'image d'exécution Java.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /project
COPY backend/pom.xml backend/pom.xml
COPY backend/src backend/src
COPY database/migrations database/migrations
RUN mvn -B -f backend/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /project/backend/target/*.jar /app/application.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/application.jar"]
