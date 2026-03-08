# syntax=docker/dockerfile:1.7

FROM node:22-alpine AS frontend-build
WORKDIR /frontend

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-21 AS backend-build
WORKDIR /workspace

COPY pom.xml ./
COPY src ./src
COPY data/products.json ./src/main/resources/data/products.json

RUN mkdir -p src/main/resources/static
COPY --from=frontend-build /frontend/dist/ ./src/main/resources/static/

RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S app && adduser -S app -G app \
    && mkdir -p /app/data \
    && chown -R app:app /app

COPY --from=backend-build /workspace/target/catalog-0.0.1-SNAPSHOT.jar /app/app.jar

ENV SPRING_DATASOURCE_URL=jdbc:sqlite:/app/data/figai.db
EXPOSE 9090
VOLUME ["/app/data"]

USER app
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
