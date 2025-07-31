# Swap Docker Hub -> ECR Public mirror
FROM public.ecr.aws/docker/library/eclipse-temurin:21-jre-alpine

WORKDIR /app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+UseContainerSupport -XX:+UseG1GC"
ARG JAR_FILE=target/POC-0.0.1-SNAPSHOT.jar
COPY ${JAR_FILE} app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/app.jar"]
