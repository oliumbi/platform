# Base images are pinned as tag@digest; bump tag and digest together.
# Run the image with `--migrate` as a one-shot job before starting the service;
# application startup Flyway is disabled by default.
FROM maven:3.10.0-eclipse-temurin-25-alpine@sha256:908342738213796918a85cffc2065924ba82e4a9ab87d2756073e01da6b05d78 AS build
WORKDIR /workspace
COPY pom.xml checkstyle.xml pmd-ruleset.xml ./
COPY src src
RUN for attempt in 1 2 3; do \
      mvn -B -ntp -DskipTests package && break; \
      if [ "$attempt" = 3 ]; then exit 1; fi; \
      sleep $((attempt * 20)); \
    done

FROM eclipse-temurin:25-jre-alpine@sha256:e1898fd6a11fc965a994d8ace186fd3585aeb636cf8f05f47a723fcfee0b0918
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
RUN mkdir -p /media && chown app:app /media
COPY --from=build /workspace/target/platform.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
