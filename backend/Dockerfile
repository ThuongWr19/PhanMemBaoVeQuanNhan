FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw dependency:go-offline -B
COPY src/ src/
RUN ./mvnw clean package -DskipTests -B

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Tạo user không root
RUN addgroup -S app && adduser -S app -G app

# Tạo thư mục cho uploads và apks
RUN mkdir -p /data/uploads /data/apks && chown -R app:app /data

COPY --from=build /app/target/*.jar app.jar

USER app
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD wget -qO- http://localhost:8080/api/health || exit 1

# Cho phép dùng profile render
ENV SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE:-render}

ENTRYPOINT ["java","-jar","app.jar"]