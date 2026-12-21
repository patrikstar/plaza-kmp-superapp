# The server as a container image, for deployment. Built from the distribution Gradle has made:
#   ./gradlew :server:app:installDist
#   docker build -t plaza-server server
FROM eclipse-temurin:21-jre-alpine

RUN adduser -S plaza
USER plaza

COPY app/build/install/plaza-server /opt/plaza-server

# In a container the server must listen on every interface, or nobody outside can reach it.
ENV PLAZA_HOST=0.0.0.0
# Its password is public; only a local server wants it.
ENV PLAZA_DEMO_ACCOUNT=false
EXPOSE 8080

ENTRYPOINT ["/opt/plaza-server/bin/plaza-server"]
