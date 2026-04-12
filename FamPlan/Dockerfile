FROM eclipse-temurin:21-jdk

WORKDIR /app

COPY target/*.jar app.jar

EXPOSE 8080 5005

ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar /app/app.jar"]
