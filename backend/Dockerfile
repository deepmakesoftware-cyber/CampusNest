FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/main/ src/main/
RUN sh mvnw -B -ntp -DskipTests package

FROM eclipse-temurin:25-jre-noble
WORKDIR /app
RUN mkdir -p /var/data/uploads && chown -R 10001:10001 /var/data
COPY --from=build /build/target/*.jar /app/campusnest.jar
COPY start.sh /app/start.sh
ENV SPRING_PROFILES_ACTIVE=prod
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["sh", "/app/start.sh"]
