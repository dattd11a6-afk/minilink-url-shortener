FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B clean package -DskipTests

FROM tomcat:10.1-jdk21-temurin
RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=build /app/target/minilink.war /usr/local/tomcat/webapps/ROOT.war
ENV TZ=Asia/Ho_Chi_Minh
EXPOSE 8080
CMD ["catalina.sh", "run"]