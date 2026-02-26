# -------- Stage 1: Build --------
FROM eclipse-temurin:17-jdk AS build

WORKDIR /app
COPY . .
RUN chmod +x gradlew
RUN ./gradlew shadowJar --no-daemon

# -------- Stage 2: Run --------
FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY --from=build /app/build/libs/*-all.jar app.jar

EXPOSE 8080

CMD ["sh", "-c", "java -DPORT=$PORT -jar app.jar"]
