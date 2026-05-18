# ---------- Stage 1: Maven build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./
# Pre-fetch dependencies for caching
RUN mvn -B -q dependency:go-offline -DskipTests || true
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---------- Stage 2: runtime ----------
FROM eclipse-temurin:21-jre
WORKDIR /deployments
COPY --from=build /app/target/quarkus-app/lib/      /deployments/lib/
COPY --from=build /app/target/quarkus-app/*.jar     /deployments/
COPY --from=build /app/target/quarkus-app/app/      /deployments/app/
COPY --from=build /app/target/quarkus-app/quarkus/  /deployments/quarkus/

EXPOSE 8081 9001
ENV JAVA_OPTS_APPEND="-Dquarkus.http.host=0.0.0.0"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS_APPEND -jar /deployments/quarkus-run.jar"]
