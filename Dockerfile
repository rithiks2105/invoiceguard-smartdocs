FROM node:24-alpine AS frontend
WORKDIR /app
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN VITE_HOSTED_DEMO=true npm run build

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY backend/pom.xml ./
COPY backend/src ./src
COPY --from=frontend /app/dist ./src/main/resources/static/
COPY sample-invoices/*.pdf sample-invoices/*.jpg ./src/main/resources/static/samples/
RUN mvn -B package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/invoiceguard-0.1.0.jar /app/app.jar
ENV SERVER_ADDRESS=0.0.0.0 PORT=10000 JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50.0 -XX:+UseSerialGC -XX:ActiveProcessorCount=2"
EXPOSE 10000
USER 10001
ENTRYPOINT ["java","-jar","/app/app.jar"]
