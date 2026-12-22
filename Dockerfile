# Stage 1: build the jar inside Docker, so the only thing needed on the machine is Docker.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Download the dependencies first: Docker caches this layer while the code changes.
RUN ./mvnw -B -q dependency:go-offline
COPY src/ src/
# The tests run on your machine with ./mvnw verify, so they are skipped here to keep the image build fast.
RUN ./mvnw -B -q package -DskipTests

# Stage 2: an image with only the Java runtime and the jar.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --uid 1001 app && mkdir -p /app/data && chown app /app/data
COPY --from=build /workspace/target/animal-pictures-0.0.1-SNAPSHOT.jar app.jar
USER app
ENV PICTURES_DB_PATH=/app/data/animal-pictures
EXPOSE 8080
VOLUME /app/data
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
