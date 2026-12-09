# syntax=docker/dockerfile:1

# Build app
FROM node:22-bookworm-slim AS node
FROM eclipse-temurin:17-jdk-noble AS build

ARG ARTIFACT_NAME=webjetcms

RUN apt-get update && \
    apt-get install -y --no-install-recommends git unzip && \
    rm -rf /var/lib/apt/lists/*

COPY --from=node /usr/local/bin/node /usr/local/bin/node
COPY --from=node /usr/local/lib/node_modules/npm /usr/local/lib/node_modules/npm
RUN ln -s ../lib/node_modules/npm/bin/npm-cli.js /usr/local/bin/npm && \
    ln -s ../lib/node_modules/npm/bin/npx-cli.js /usr/local/bin/npx

WORKDIR /home/app
COPY . .

# Core builds its administration assets from source. Basecms packages them from its dependencies.
RUN --mount=type=cache,target=/root/.npm \
    if [ "$ARTIFACT_NAME" = webjetcms ]; then \
        test -f src/main/webapp/admin/v9/src/js/plugins/Editor-2.5.2.zip || \
            { echo "Missing DataTables Editor ZIP. See docker/README.md."; exit 1; }; \
        npm --prefix src/main/webapp/admin/v9 ci && npm --prefix src/main/webapp/admin/v9 run prod; \
    fi

# Core uses Git to apply .gitignore during WAR packaging.
RUN --mount=type=secret,id=GPR_USER,env=GPR_USER \
    --mount=type=secret,id=GPR_API_KEY,env=GPR_API_KEY \
    --mount=type=cache,target=/root/.gradle,sharing=locked \
    if [ "$ARTIFACT_NAME" = webjetcms ]; then \
        git init --quiet --bare /tmp/webjet-build.git && \
        GIT_DIR=/tmp/webjet-build.git GIT_WORK_TREE="$PWD" \
            ./gradlew --no-daemon --max-workers=2 -Dorg.gradle.jvmargs=-Xmx2g war; \
    else \
        ./gradlew --no-daemon buildAllArtifacts; \
    fi

# Unpack the admin WAR. Migrated basecms builds a separate plain WAR for Tomcat.
RUN admin_war="build/libs/${ARTIFACT_NAME}-plain.war"; \
    if [ ! -f "$admin_war" ]; then admin_war="build/libs/${ARTIFACT_NAME}.war"; fi; \
    unzip -q "$admin_war" -d build/admin && \
    cp docker/webjet/poolman.xml build/admin/WEB-INF/classes/

# The imported demo database refers to the basecms template, which core does not ship.
RUN if [ "$ARTIFACT_NAME" = webjetcms ]; then \
        mkdir -p build/admin/templates/basecms/test && \
        cp build/admin/templates/aceintegration/jet/blank.jsp build/admin/templates/basecms/test/home-page.jsp; \
    fi

# Basecms builds a separate public WAR.
FROM build AS build-public
RUN unzip -q "build/libs/${ARTIFACT_NAME}-public.war" -d build/public && \
    cp docker/webjet/poolman.xml build/public/WEB-INF/classes/

########################################################################################

# Runtime base image
FROM tomcat:11-jre17-temurin-noble AS runtime-base

ARG TOMCAT_LOCAL_PATH=docker/tomcat
ARG REDISSON_VERSION=4.8.0

# Install ImageMagick
RUN apt-get update && \
    apt-get -y install curl imagemagick openssl --no-install-recommends  && \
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
COPY ${TOMCAT_LOCAL_PATH}/conf/server.xml ${TOMCAT_LOCAL_PATH}/conf/logging.properties ${TOMCAT_LOCAL_PATH}/conf/redisson.yaml ${CATALINA_HOME}/conf/
COPY ${TOMCAT_LOCAL_PATH}/conf-examples ${CATALINA_HOME}/conf-examples

# Copy setenv.sh
COPY ${TOMCAT_LOCAL_PATH}/conf/setenv.sh ${CATALINA_HOME}/bin/setenv.sh

# Generate a current self-signed localhost certificate for the demo.
RUN --mount=type=bind,source=docker/make-certs.sh,target=/tmp/make-certs.sh \
    bash /tmp/make-certs.sh "${CATALINA_HOME}/conf" && \
    chown -R tomcat:tomcat "${CATALINA_HOME}"

# change user to tomcat
USER tomcat

########################################################################################

# Runtime cms image
FROM runtime-base AS runtime-admin

# Copy built app
COPY --from=build --chown=tomcat:tomcat /home/app/build/admin/ /home/tomcat/app/

# Start tomcat
CMD ["catalina.sh", "run"]

########################################################################################

# Runtime app image
FROM runtime-base AS runtime-public

# Copy built app
COPY --from=build-public --chown=tomcat:tomcat /home/app/build/public/ /home/tomcat/app/

# Start tomcat
CMD ["catalina.sh", "run"]
