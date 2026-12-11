FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

# Copy Maven wrapper
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# ✅ QUAN TRỌNG: Cấp quyền execute
RUN chmod +x mvnw

# Download dependencies
RUN ./mvnw dependency:go-offline -B

# Copy source
COPY src/ src/

# Build
RUN ./mvnw clean package -DskipTests -B

# Runtime stage
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Render cấp PORT qua env variable
ENV PORT=8080

# Tạo thư mục cho uploads và apks
RUN mkdir -p /app/uploads /app/apks

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
  CMD wget -qO- http://localhost:8080/api/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]