# Container image of Castle Mock: the war file on Tomcat, the same layout as the
# images that were published on Docker Hub as castlemock/castlemock.
#
# Build the war first (mvn clean install), then:
#   docker build --build-arg WAR_FILE=deploy/deploy-tomcat/deploy-tomcat-war/target/castlemock.war -t castlemock .
#
# The application is served on http://localhost:8080/castlemock and keeps its
# data in /root/.castlemock (mount a volume there to keep it).
ARG TOMCAT_IMAGE=tomcat:11.0.29-jdk21-temurin-noble
FROM ${TOMCAT_IMAGE}

ARG WAR_FILE=deploy/deploy-tomcat/deploy-tomcat-war/target/castlemock.war

# No default Tomcat applications next to Castle Mock
RUN rm -rf /usr/local/tomcat/webapps/*

COPY ${WAR_FILE} /usr/local/tomcat/webapps/castlemock.war

EXPOSE 8080
# The gRPC mocks (CASTLEMOCK_GRPC_PORT)
EXPOSE 9090
