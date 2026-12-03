
FROM eclipse-temurin:21-jdk

WORKDIR /app

COPY lib ./lib
COPY src ./src
COPY web ./web
COPY database ./database

RUN mkdir -p out && javac -cp "lib/*" -d out $(find src -name "*.java")

ENV PORT=8080

EXPOSE 8080

CMD ["java", "-cp", "out:lib/*", "com.library.Main"]
