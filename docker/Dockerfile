FROM eclipse-temurin:21-jre-alpine
ARG SERVICE
WORKDIR /app
RUN addgroup -S capto && adduser -S capto -G capto
COPY ${SERVICE}/target/${SERVICE}.jar app.jar
USER capto
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
