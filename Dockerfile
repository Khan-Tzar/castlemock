# Container image of Castle Mock: the war file on Tomcat, the same layout as the
# images that were published on Docker Hub as castlemock/castlemock.
#
# Build the war first (mvn clean install), then:
#   docker build --build-arg WAR_FILE=deploy/deploy-tomcat/deploy-tomcat-war/target/castlemock.war -t castlemock .
#
# The application is served on http://localhost:8080/castlemock and keeps its
# data in /root/.castlemock (mount a volume there to keep it).
#
# Tomcat runs as the user "castlemock" (uid 10001), not as root: see docker/entrypoint.sh.
# The build context needs the war file and docker/entrypoint.sh of the same commit as this file.
# Pinned by digest: the tag can be moved, the digest cannot. Take both from Docker Hub together.
# The image is named in the FROM line itself, so that Dependabot can move the tag and the digest.
FROM tomcat:11.0.30-jdk21-temurin-noble@sha256:3a1baca1cc67573781586cd16dd1b5343d55f9c6faca35c115f8a37b71ea6149

ARG WAR_FILE=deploy/deploy-tomcat/deploy-tomcat-war/target/castlemock.war

# No default Tomcat applications next to Castle Mock
RUN rm -rf /usr/local/tomcat/webapps/*

# The access log of Tomcat (CASTLEMOCK-0075): one line per request with the time, the address of
# the client, the X-Forwarded-For value a proxy sent ("-" without one), the method, the path
# without the query (it can carry keys), the status, the bytes sent and the time taken in ms.
# A new file every day in /usr/local/tomcat/logs; files older than CASTLEMOCK_ACCESS_LOG_DAYS
# days (14 by default, see docker/entrypoint.sh) are deleted, so the log cannot fill the disk.
# The build stops if the line of the base image has changed and the edit would not apply.
RUN sed -i \
        -e 's#prefix="localhost_access_log" suffix=".txt"#prefix="localhost_access_log" suffix=".txt" maxDays="${castlemock.accessLogDays}"#' \
        -e 's#pattern="%h %l %u %t \&quot;%r\&quot; %s %b"#pattern="%{yyyy-MM-dd HH:mm:ss.SSS Z}t %a \&quot;%{X-Forwarded-For}i\&quot; %m \&quot;%U\&quot; %s %b %{ms}Tms"#' \
        /usr/local/tomcat/conf/server.xml \
    && grep -q 'maxDays="${castlemock.accessLogDays}"' /usr/local/tomcat/conf/server.xml \
    && grep -q '%{X-Forwarded-For}i' /usr/local/tomcat/conf/server.xml

COPY ${WAR_FILE} /usr/local/tomcat/webapps/castlemock.war

# The user that Tomcat runs as. Its home folder is /root, so that the data stays in
# /root/.castlemock, where every installation has its volume. The user may pass through
# /root (711) and owns the data folder and what Tomcat writes: the unpacked application and
# its own settings folder. Everything else of the image stays root's and cannot be changed
# by Castle Mock. The two Tomcat folders are open like logs, temp and work of the base image
# (1777), so that a container started with another user (docker run --user, runAsUser)
# works too.
RUN groupadd --gid 10001 castlemock \
    && useradd --uid 10001 --gid 10001 --home-dir /root --no-create-home --shell /usr/sbin/nologin castlemock \
    && chmod 711 /root \
    && mkdir -p /root/.castlemock /usr/local/tomcat/conf/Catalina \
    && chown -R castlemock:castlemock /root/.castlemock /usr/local/tomcat/webapps /usr/local/tomcat/conf/Catalina \
    && chmod 1777 /usr/local/tomcat/webapps /usr/local/tomcat/conf/Catalina

COPY docker/entrypoint.sh /usr/local/bin/castlemock-entrypoint
RUN chmod 755 /usr/local/bin/castlemock-entrypoint

# Starts as root only to hand the data folder over, then runs the command as "castlemock"
ENTRYPOINT ["/usr/local/bin/castlemock-entrypoint"]
CMD ["catalina.sh", "run"]

EXPOSE 8080
# The gRPC mocks (CASTLEMOCK_GRPC_PORT)
EXPOSE 9090

# Healthy while /castlemock/actuator/health answers 200 with "status":"UP". Spring answers 503 when
# the status is DOWN, so curl -f fails then; the grep also refuses an answer without the status.
# The start of Tomcat and Castle Mock takes about a minute, longer on a slow host.
HEALTHCHECK --start-period=2m --interval=30s --timeout=10s --retries=3 \
    CMD curl -fsS --max-time 8 http://localhost:8080/castlemock/actuator/health | grep -q '"status":"UP"' || exit 1
