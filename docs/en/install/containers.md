# Running WebJET CMS in containers

The example in the `docker/` folder deploys a ready-made WAR archive to Tomcat 11 with Java 17 and runs a standalone MariaDB 11.8 container. Optionally, you can add Redis to store Tomcat sessions.

## Prerequisites

You need Docker with Docker Compose, a `docker/` folder in the root of your project, and a ready-made WAR designed for Tomcat 11. The example loads `build/libs/webjetcms.war` by default. The application and its frontend files are built before the Docker image is created.

When using the `basecms` project, put the finished archive in `build/libs/` and set the project name and path to the WAR in the `docker/.env` file. If the project creates a separate archive for an external Tomcat, use, for example:

```dotenv
ARTIFACT_NAME=basecms
WAR_FILE=build/libs/basecms-plain.war
```

## First start

From the project root directory, run:

```sh
./docker/start-webjet.sh
```

Compose creates a WebJET image from the prepared WAR. When building the image, the archive is unpacked to `/home/tomcat/app`. The database connection is set up by a separate file `poolman.xml` and service variables `webjet` in Compose.

When creating the database volume, MariaDB imports `docker/db/create_db.sql`. After starting WebJET, it performs database migrations and the script waits for the readiness checks of both services to pass.

Open [administration](http://localhost/admin/) and log in as `admin` with password `heslo`. WebJET will prompt you to change your password. [HTTPS](https://localhost/) uses a self-signed certificate that is generated when the image is built.

The sample public page uses the `templates/basecms/test/home-page.jsp` template from the deployed WAR.

## Settings

The script loads default values ​​from file `docker/.env.example`. Write custom values ​​to file `docker/.env`. The path `WAR_FILE` is relative to the project root and the archive must be in folder `build/libs/`.

| Variable | Purpose | Default value |
| --- | --- | --- |
| `WAR_FILE` | Path to the WAR archive | `build/libs/<ARTIFACT_NAME> .war` |
| `ARTIFACT_NAME` | Project name used in image name and default WAR path | `webjetcms` |
| `IMAGE_VERSION` | Image tag | `local` |
| `PROJECT_NAME` | Compose project name, which is also used in volume names | `webjet-deployment-example` |
| `EXPOSED_APP_HTTP_PORT` | HTTP address and port on the host computer | `127.0.0.1:80` |
| `EXPOSED_APP_HTTPS_PORT` | HTTPS address and port on the host computer | `127.0.0.1:443` |
| `EXPOSED_MYSQL_PORT` | MariaDB address and port on the host computer | `127.0.0.1:3307` |
| `LOCAL_TIME_ZONE` | WebJET and MariaDB container time zone | `Europe/Bratislava` |
| `MYSQL_DATABASE`, `MYSQL_USER` | Database and user name for WebJET | `wj_demo_web` |
| `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Database user and administrator passwords | Values ​​from `docker/.env.example` |

WebJET connects to `mariadb:3306` on the Compose network. MariaDB creates a database and user when initializing a new volume.

Variables prefixed with `webjet_` set the WebJET configuration. The Tomcat startup script decodes the values ​​of the `BASE64_<názov>` variables and exports them under the name `<názov>`. See [external configuration](external-configuration.md) for details.

## Access from local network

By default, both the website and the database are only accessible from the machine running Docker. If you already have a port number in `docker/.env` in any of the `EXPOSED_*` variables, Docker will make it available on all network interfaces. Removing this setting will use the default value. If you want to keep your own port number for local access only, precede it with `127.0.0.1:`.

To make WebJET available on your local network, first change the sample admin password to `http://localhost/admin/`. Then set both web ports in the `docker/.env` file. Instead of `192.168.1.50`, use the IP address that your Docker machine has on your local network. Leave MariaDB at `127.0.0.1`.

```dotenv
EXPOSED_APP_HTTP_PORT=192.168.1.50:80
EXPOSED_APP_HTTPS_PORT=192.168.1.50:443
```

Restart `./docker/start-webjet.sh`. If you are using Redis, add `--redis`. With the example setup, you will open the administration from another computer on the network at `http://192.168.1.50/admin/`.

## Compiling the image yourself

The `start-webjet.sh` script will build the image and start the services. If you need to build the image yourself, run from the root of the project:

```sh
./docker/build.sh
```

The script takes the project name from `settings.gradle` and tags the image with `local`. For the WebJET CMS core, `webjetcms/webjetcms-admin:local` is created. In the `basecms` project, it also creates the image `webjetcms/basecms-public:local` from the prepared `build/libs/basecms-public.war`. For the administration image, it prefers `build/libs/<projekt>-plain.war`, if it exists. You can specify the path to the administration archive with the environment variable `WAR_FILE`.

You can specify the tag as an argument, for example `./docker/build.sh demo`. Then set the same value in `IMAGE_VERSION` when running via Compose.

## Sessions in Redis

From the project root, run:

```sh
./docker/start-webjet.sh --redis
```

The script adds the configuration from `docker/docker-compose.redis.yml` and starts a standalone Redis service. Login sessions will survive a WebJET container restart as long as Redis is available.

When using an existing Redis, set the `REDIS_HOST` variable in the WebJET container environment and optionally `REDIS_PORT` with the default value `6379`. Set the key prefix with the JVM system property `redis.key.prefix`.

## Logs, Stopping and Updating

Run commands for normal operation from the `docker/` folder.

```sh
docker compose --env-file .env.example logs -f webjet
docker compose --env-file .env.example down
```

If you are using your own `.env`, add `--env-file .env` before the subcommand after `--env-file .env.example`. If you have also started Redis, add `-f docker-compose.yml -f docker-compose.redis.yml`.

The command `down` will remove the containers and leave the database and uploaded files and images in the volumes named `mariadb-data` and `static-files`. When upgrading, replace the WAR and run `./docker/start-webjet.sh` again from the project root with the same settings.
