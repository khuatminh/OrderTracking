FROM maven:3.9-amazoncorretto-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package

FROM amazoncorretto:21-alpine-jdk
WORKDIR /application
RUN adduser -D app && mkdir -p /data/uploads && chown app /data/uploads
COPY --from=build /src/target/*.jar application.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
