FROM gradle:8.14.3-jdk21 AS build
WORKDIR /app
COPY . .
RUN gradle installDist --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/install/sababa-core-mcp /app
ENV PORT=8081
EXPOSE 8081
USER 1000
ENTRYPOINT ["/app/bin/sababa-core-mcp"]
