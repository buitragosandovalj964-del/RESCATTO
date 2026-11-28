# RESCATTO: una sola imagen. Etapa 1: frontend (node) -> etapa 2: backend (maven, con el frontend dentro) -> etapa 3: JRE mínimo.
# Spring Boot sirve la API y el frontend compilado desde el mismo origen (sin CORS, cookie SameSite=Strict funcional).

FROM node:22-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM eclipse-temurin:21-jdk AS backend
WORKDIR /app/backend
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY backend/src src
COPY --from=frontend /app/frontend/dist src/main/resources/static
RUN ./mvnw -q -B -DskipTests package && cp target/rescatto-*.jar /app/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 rescatto
COPY --from=backend /app/app.jar app.jar
USER rescatto
# Memoria acotada y recolector simple: caben en 512 MB (plan gratuito de Render).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
