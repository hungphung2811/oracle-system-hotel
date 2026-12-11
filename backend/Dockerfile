# syntax=docker/dockerfile:1
# Build: chạy test đơn vị rồi đóng gói jar.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# Cache thư mục ~/.m2 giữa các lần build để không tải lại thư viện.
RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && ./mvnw -B -q package && cp target/hotel-backend-*.jar /app.jar

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app.jar app.jar
# Kết nối ORDS truyền qua biến môi trường ORDS_BASE_URL, ORDS_CLIENT_ID, ORDS_CLIENT_SECRET.
EXPOSE 8080
USER 1000
ENTRYPOINT ["java", "-jar", "app.jar"]
