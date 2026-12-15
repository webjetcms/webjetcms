# syntax=docker/dockerfile:1

FROM tomcat:11-jre17-temurin-noble

ARG WAR_FILE=build/libs/webjetcms.war
ARG REDISSON_VERSION=4.8.0

# Install runtime utilities
RUN apt-get update && \
    apt-get -y install curl imagemagick openssl unzip --no-install-recommends && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/* && \
    rm -rf ${CATALINA_HOME}/webapps.dist/*

# Copy redis libraries
RUN for artifact in redisson-all redisson-tomcat-11; do \
        curl --fail --silent --show-error --location --retry 3 \
            -o "${CATALINA_HOME}/lib/${artifact}-${REDISSON_VERSION}.jar" \
            "https://repo.maven.apache.org/maven2/org/redisson/${artifact}/${REDISSON_VERSION}/${artifact}-${REDISSON_VERSION}.jar" || exit 1; \
    done

# Create tomcat user
RUN groupadd tomcat
RUN useradd --create-home -g tomcat tomcat
RUN usermod -a -G www-data tomcat

# Create app directory
RUN mkdir -p /home/tomcat/static_files
RUN mkdir -p /home/tomcat/app
RUN chown -R tomcat:www-data /home/tomcat/static_files
RUN chown -R tomcat:tomcat /home/tomcat

# Copy tomcat configuration
COPY docker/tomcat/conf/server.xml docker/tomcat/conf/logging.properties docker/tomcat/conf/redisson.yaml ${CATALINA_HOME}/conf/
COPY docker/tomcat/conf-examples ${CATALINA_HOME}/conf-examples

# Copy setenv.sh
COPY docker/tomcat/conf/setenv.sh ${CATALINA_HOME}/bin/setenv.sh

# Generate a current self-signed localhost certificate for the demo.
RUN --mount=type=bind,source=docker/make-certs.sh,target=/tmp/make-certs.sh \
    bash /tmp/make-certs.sh "${CATALINA_HOME}/conf" && \
    chown -R tomcat:tomcat "${CATALINA_HOME}"

# Keep the demo database configuration separate from the deployed application.
COPY docker/webjet/poolman.xml ${CATALINA_HOME}/conf/poolman.xml

RUN --mount=type=bind,source=${WAR_FILE},target=/tmp/webjet.war \
    unzip -q /tmp/webjet.war -d /home/tomcat/app && \
    chown -R tomcat:tomcat /home/tomcat/app

USER tomcat
