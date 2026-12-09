# WebJET CMS in Docker

Place the prepared Tomcat 11 WAR at `build/libs/webjetcms.war` and run from the project root:

```sh
./docker/start-webjet.sh
```

The example starts Tomcat and MariaDB, imports sample data on the first database startup, and waits for WebJET to be ready. Sign in at [http://localhost/admin/](http://localhost/admin/) with `admin` and `heslo`, then change the password.

- Set `WAR_FILE` in `docker/.env` to deploy another archive from `build/libs/`. Other defaults, including the ports, are listed in [.env.example](.env.example).
- Run `./docker/start-webjet.sh --redis` to add Redis for Tomcat sessions.
- Run `./docker/build.sh` to package a prepared WAR into an image without starting the services. Pass an optional image tag as the first argument.

See the English installation guide for [basecms deployment](../docs/en/install/versions.md#optional-files-for-vs-code-and-docker) and [external configuration](../docs/en/install/external-configuration.md).
