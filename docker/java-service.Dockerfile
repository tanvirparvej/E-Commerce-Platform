# Multi-stage build for any Spring Boot module in the monorepo
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
ARG MODULE_DIR
ARG ARTIFACT_ID

WORKDIR /workspace
COPY pom.xml .
COPY libs ./libs
COPY platform ./platform
COPY bff ./bff
COPY services ./services

RUN mvn -B -pl ${MODULE_DIR} -am package -DskipTests -Dmaven.test.skip=true && \
    cp ${MODULE_DIR}/target/${ARTIFACT_ID}-*.jar /app.jar

FROM eclipse-temurin:21-jre-alpine
ARG SERVER_PORT=8080
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
USER appuser

ENV JAVA_OPTS="-XX:+UseZGC -XX:+ZGenerational -Xms128m -Xmx384m"
EXPOSE ${SERVER_PORT}

HEALTHCHECK --interval=15s --timeout=5s --retries=6 --start-period=30s \
  CMD wget -qO- http://localhost:${SERVER_PORT}/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
