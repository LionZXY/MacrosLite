FROM eclipse-temurin:17-jre
WORKDIR /app
COPY build/libs/macros-server.jar /app/macros-server.jar
ENV MACROS_DB_PATH=/data/macros.db
VOLUME /data
EXPOSE 8080
CMD ["java", "-jar", "/app/macros-server.jar"]
