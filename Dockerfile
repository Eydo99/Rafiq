FROM node:22-bookworm-slim AS frontend-build
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/tsconfig.json ./
COPY frontend/public/ public/
COPY frontend/src/ src/
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend-build
WORKDIR /app/backend
COPY backend/pom.xml ./
COPY backend/src/ src/
COPY --from=frontend-build /app/frontend/build/ src/main/resources/static/
RUN mvn -B -DskipTests package && cp target/rafiq-*.jar /app/rafiq.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system rafiq && useradd --system --gid rafiq rafiq && chown rafiq:rafiq /app
COPY --from=backend-build /app/rafiq.jar /app/rafiq.jar
USER rafiq
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/rafiq.jar"]
