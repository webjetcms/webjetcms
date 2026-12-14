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

## Share WebJET on your local network

By default, the web and database ports are accessible only from the computer running Docker. If your existing `docker/.env` sets any `EXPOSED_*` value to a port number alone, Docker publishes that port on all interfaces. Remove those overrides to use the local defaults, or prefix each port with `127.0.0.1:` to keep a custom port local.

To share WebJET, first change the demo administrator password at `http://localhost/admin/`. Then set the two web ports in `docker/.env`, replacing `192.168.1.50` with the Docker host's LAN address. Keep MariaDB bound to `127.0.0.1`.

```dotenv
EXPOSED_APP_HTTP_PORT=192.168.1.50:80
EXPOSED_APP_HTTPS_PORT=192.168.1.50:443
```

Run `./docker/start-webjet.sh` again, adding `--redis` if you use Redis. With the example address, you can now open the administration at `http://192.168.1.50/admin/` from another computer on the LAN.
