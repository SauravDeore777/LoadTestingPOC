FROM public.ecr.aws/docker/library/openjdk:21-slim

WORKDIR /app
ARG JAR_FILE=target/*.jar
COPY ${JAR_FILE} app.jar

# Keep the JVM inside container RAM budget
ENV JAVA_TOOL_OPTIONS="-XX:+UseG1GC -XX:MaxRAMPercentage=75"

EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/app.jar"]
