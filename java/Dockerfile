# Build context: the root of the repository. The screens and the initial data come from ../app.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src/java
COPY java/gradlew java/settings.gradle.kts java/build.gradle.kts ./
COPY java/gradle gradle
RUN ./gradlew --no-daemon dependencies --configuration runtimeClasspath > /dev/null
COPY app/bms ../app/bms
COPY app/jcl/DUSRSECJ.jcl ../app/jcl/
COPY app/data ../app/data
COPY java/src src
RUN ./gradlew --no-daemon installDist

FROM eclipse-temurin:25-jre
RUN useradd --system --no-create-home carddemo
COPY --from=build /src/java/build/install/carddemo-batch /opt/carddemo
ENV PATH="/opt/carddemo/bin:${PATH}"
USER carddemo
EXPOSE 8080
CMD ["carddemo-web"]
