# Docker Image

Docker Compose example for building and running WebJET CMS with a fresh MariaDB database.

## Basic information

- Base image `tomcat:11-jre17-temurin-noble`
- Java 17 and Node.js 22 for building WebJET
- MariaDB 11.8 for the example database
- CATALINA_HOME `/usr/local/tomcat`
- JAVA_HOME `/opt/java/openjdk`
- WebJET doc base `/home/tomcat/app`
- WebJET static files `/home/tomcat/static_files`
- User `tomcat`

## Build

Set `GPR_USER` and `GPR_API_KEY` for GitHub Packages in your environment. The Compose build also reads them from its environment file. A core build requires the licensed `Editor-2.5.2.zip` at `src/main/webapp/admin/v9/src/js/plugins/`. Docker runs Gradle and npm during the build. [GitHub Packages authentication](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-gradle-registry)

```bash
/bin/bash ./build.sh
```

In WebJET CMS core, the script builds the standard WAR and tags the image `webjetcms/webjetcms-admin:local`. With a basecms project that uses the Jakarta edition, it runs `buildAllArtifacts` to build both images for that project.

- `webjetcms/basecms-public:local` for public node deployment
- `webjetcms/basecms-admin:local` for an admin node or single-node deployment

### Set specific image name and version

Image name is composed of following parts:

- `webjetcms` - image name prefix, script variable `IMAGE_NAME_PREFIX`
- `basecms` - project name, script variable `PROJECT_NAME`
- `admin` or `public` - this is the type of image
- `local` - default tag of the image, script variable `IMAGE_VERSION`

In your forked project you should edit the `build.sh` script and change variable `IMAGE_NAME_PREFIX`.
Variable `PROJECT_NAME` is parsed from `settings.gradle` file from `rootProject.name` property.
Version of the image can be set as a parameter of the script `./build.sh`. When not set, it will use default value from `build.sh` script.

Example:

[settings.gradle](../settings.gradle)

```groovy
rootProject.name = 'my-project'
```

[build.sh](./build.sh)

```bash
# ...
IMAGE_NAME_PREFIX="my-client"
# ...
```

run

```bash
./build.sh "v12.23.1"
```

It will build images:

- `my-client/my-project-admin:v12.23.1`
- `my-client/my-project-public:v12.23.1`

## Configuration

### Container configuration

- use `ENV` variables to configure the image
- for configuration properties use prefix `webjet_`
- for secrets use prefix `BASE64_` and encode the value in base64 (see [setenv.sh](./tomcat/conf/setenv.sh) for example)
- for more information see https://docs.webjetcms.sk/latest/sk/install/external-configuration

## Simple deployment example

From the repository root, build and start the web application and database.

```bash
./docker/start-webjet.sh
```

The script uses [.env.example](./.env.example) for defaults. Set local overrides such as ports or GitHub Packages credentials in `docker/.env`.

- MariaDB imports [create_db.sql](./db/create_db.sql) when it initializes the database volume. WebJET runs its schema updates at startup.
- WebJET is available at [http://localhost](http://localhost) and [https://localhost](https://localhost). The image generates a self-signed certificate for local HTTPS.
- Sign in to the [administration](http://localhost/admin/) with `admin` and `heslo`. WebJET prompts you to change the password.
- MariaDB is available on port `3307`. The ports and database credentials are set in [.env.example](./.env.example).
- When copying the example to basecms, set `ARTIFACT_NAME` to its Gradle `rootProject.name`. The build prefers the `-plain.war` produced by migrated basecms projects.

### Redis sessions

Use `--redis` to run the same example with Redis-backed Tomcat sessions.

```bash
./docker/start-webjet.sh --redis
```

To connect to an existing Redis instance, set `REDIS_HOST` and optionally `REDIS_PORT` (defaults to `6379`) in the WebJET container. Use the JVM property `redis.key.prefix` to set the key prefix.
