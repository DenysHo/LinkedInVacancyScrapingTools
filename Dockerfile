# Build stage: the jar is built inside Docker, a local "mvn package" is not needed
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre

# Google Chrome for Selenium (the scanner cannot run without a browser in the container)
RUN apt-get update \
    && apt-get install -y --no-install-recommends wget gnupg ca-certificates \
    && wget -q -O /tmp/chrome.deb https://dl.google.com/linux/direct/google-chrome-stable_current_amd64.deb \
    && apt-get install -y --no-install-recommends /tmp/chrome.deb \
    && rm -rf /tmp/chrome.deb /var/lib/apt/lists/*

WORKDIR /app

COPY --from=build /build/target/*.jar app.jar

# there is no display in the container
ENV SCANNER_HEADLESS=true
ENV SCANNER_EXCEL_FOLDER=/app/excel
ENV SCANNER_DEBUG_FOLDER=/app/scan-failures

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
