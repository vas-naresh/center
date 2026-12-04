FROM node:20-alpine AS desk
WORKDIR /src
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /src/target/center-1.0.0.jar app.jar
COPY --from=desk /src/dist /app/public
ENV PORT=8080
EXPOSE 8080
CMD ["java", "-jar", "/app/app.jar"]
