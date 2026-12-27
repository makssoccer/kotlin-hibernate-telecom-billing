FROM docker.io/library/maven:3.10.2-eclipse-temurin-21-noble AS build
WORKDIR /workspace
COPY pom.xml ./
COPY src/main src/main
RUN mvn -B package -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre-noble
WORKDIR /app
COPY --from=build /workspace/target/warehouse-service-*.jar /app/app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
