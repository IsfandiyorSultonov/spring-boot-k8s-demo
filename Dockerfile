FROM openjdk:25-ea-jdk

COPY /target/spring-boot-k8s-demo-0.0.1-SNAPSHOT.jar /app/application.jar

ENTRYPOINT ["java",  "-jar", "/app/application.jar"]