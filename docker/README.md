# Docker Image

Docker Compose example for deploying a prepared WebJET CMS WAR on Tomcat 11 with MariaDB.

## Basic information

- Base image `tomcat:11-jre17-temurin-noble`
- Java 17 for running WebJET
- MariaDB 11.8 for the example database
- CATALINA_HOME `/usr/local/tomcat`
- JAVA_HOME `/opt/java/openjdk`
- WebJET doc base `/home/tomcat/app`
- WebJET static files `/home/tomcat/static_files`
- User `tomcat`

## WAR archive

Place the complete Tomcat-ready WAR at `build/libs/webjetcms.war`. To deploy a different archive from `build/libs/`, set `WAR_FILE` in `docker/.env` to its path relative to the repository root.

For example, for basecms with a separate plain WAR, use:

```dotenv
ARTIFACT_NAME=basecms
WAR_FILE=build/libs/basecms-plain.war
```

Docker unpacks the archive into Tomcat's configured application directory. The Compose database settings use a separate Poolman configuration file.

### Build images separately

From the repository root, run `./docker/build.sh` to package the prepared WAR into an image. Pass an optional tag as the first argument. The default tag is `local`.

The script gets the image name from `rootProject.name`. It prefers `build/libs/<project>-plain.war` when present, or uses `build/libs/<project>.war`. Set `WAR_FILE` in the shell to override this path. For basecms, the script also packages the prepared `build/libs/<project>-public.war` into the public image.

## Configuration

### Container configuration

- use `ENV` variables to configure the image
- for configuration properties use prefix `webjet_`
- for secrets use prefix `BASE64_` and encode the value in base64 (see [setenv.sh](./tomcat/conf/setenv.sh) for example)
- for more information see https://docs.webjetcms.sk/latest/sk/install/external-configuration

## Simple deployment example

From the repository root, start the prepared WAR and the database.

```bash
./docker/start-webjet.sh
```

The script uses [.env.example](./.env.example) for defaults. Set overrides such as the WAR path or ports in `docker/.env`.

- MariaDB imports [create_db.sql](./db/create_db.sql) when it initializes the database volume. WebJET runs its schema updates at startup.
- The sample homepage uses `templates/basecms/test/home-page.jsp` from the deployed WAR.
- WebJET is available at [http://localhost](http://localhost) and [https://localhost](https://localhost). The image generates a self-signed certificate for local HTTPS.
- Sign in to the [administration](http://localhost/admin/) with `admin` and `heslo`. WebJET prompts you to change the password.
- MariaDB is available on port `3307`. The ports and database credentials are set in [.env.example](./.env.example).

### Redis sessions

Use `--redis` to run the same example with Redis-backed Tomcat sessions.

```bash
./docker/start-webjet.sh --redis
```

To connect to an existing Redis instance, set `REDIS_HOST` and optionally `REDIS_PORT` (defaults to `6379`) in the WebJET container. Use the JVM property `redis.key.prefix` to set the key prefix.
