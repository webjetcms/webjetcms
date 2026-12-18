# WebJET CMS Database Containers
<!-- spellcheck-off -->

This directory contains Docker configurations for running test databases for WebJET CMS development. All ports are prefixed by number 1, so it will normally not conflict with your local instances of DB servers.

In VS Code you can directly run `Debug Docker [DBTYPE]` to start Docker DB instance and debug WebJET CMS. So you don't need to start DB instance manually. For first run follow info in [Database Connection Details](#database-connection-details) section.

For the first start with an empty database, explicitly enable the protected setup mode. Generate a token and set these variables in the environment from which you start VS Code or `bootRun`:

```bash
export WEBJET_SETUP_ENABLED=true
export WEBJET_SETUP_TOKEN="$(openssl rand -base64 32)"
```

Start `Debug Docker [DBTYPE]`, open [the WebJET CMS setup page](https://localhost/wjerrorpages/setup/setup), and sign in with username `setup` and the generated token as the password. Connection details may be populated from `poolman-docker-DBNAME.xml`, but passwords are never prefilled. Enter `${WEBJET_DB_PASS}` in the database password field; WebJET resolves this placeholder from the server environment.

After setup succeeds, stop WebJET, remove the setup variables, and start the application again:

```bash
unset WEBJET_SETUP_ENABLED WEBJET_SETUP_TOKEN
```

The full manual restart is required to switch from the setup bean graph to production. More information is in the [setup documentation](../../docs/sk/install/setup/README.md).

## Usage

### Environment Variable

Set the database password environment variable:

```bash
export WEBJET_DB_PASS="your_password_here"
```

## Notes

- MariaDB 11.8.9 uses the `utf8mb4` charset and its built-in vector storage for RAG
- PostgreSQL creates tables in the `webjet_cms` schema
- Oracle may take longer to start (large image ~4GB) and initialization scripts may need manual execution
- Persistent volumes are created for each database to maintain data between container restarts

## Available Databases

### MariaDB

- **Files**: `docker-compose-mariadb.yml`, `Dockerfile-mariadb`
- **Version**: 11.8.9
- **Port**: 13306/3306
- **VS Code Tasks**: "Docker DB MariaDB Start", "Docker DB MariaDB Stop"
- **RAG storage**: native MariaDB `VECTOR`; like the PostgreSQL profile, the development pool defines a separate `rag_jpa` datasource pointing to the same database as `iwcm`. Keep this second connection so its driver, URL, and credentials can be changed independently to use another supported vector database.

### Microsoft SQL Server

- **Files**: `docker-compose-mssql.yml`, `Dockerfile-mssql`
- **Version**: SQL Server 2025 Developer with Full-Text Search
- **RAG storage**: Both `iwcm` and `rag_jpa` point to SQL Server. After switching from the PostgreSQL sidecar, run a full semantic reindex to populate the SQL Server database.
- **Port**: 11433/1433
- **VS Code Tasks**: "Docker DB MSSQL Start", "Docker DB MSSQL Stop"

### Oracle Database Express Edition

- **Files**: `docker-compose-oracle.yml`, `Dockerfile-oracle`
- **Ports**: 11521 (database), 15500 (web console)
- **VS Code Tasks**: "Docker DB Oracle Start", "Docker DB Oracle Stop"

### PostgreSQL

- **Files**: `docker-compose-pgsql.yml`, `Dockerfile-pgsql`
- **Port**: 15432
- **VS Code Tasks**: "Docker DB PgSQL Start", "Docker DB PgSQL Stop"

### Starting Databases

#### Using VS Code Tasks

1. Open Command Palette (Ctrl+Shift+P / Cmd+Shift+P)
2. Run "Tasks: Run Task"
3. Select the appropriate database start task

#### Using Command Line

```bash
cd .devcontainer/db/
export WEBJET_DB_PASS="your_password"

# MariaDB
docker compose -f docker-compose-mariadb.yml up -d

# PostgreSQL
docker compose -f docker-compose-pgsql.yml up -d

# Oracle
docker compose -f docker-compose-oracle.yml up -d

# Microsoft SQL Server
docker compose -f docker-compose-mssql.yml up -d
```

### Testing SQL Server embeddings

With the MSSQL container running and `WEBJET_DB_PASS` exported, run the JUnit tests from the repository root on the Docker host:

```bash
WEBJET_MSSQL_TEST_PORT=11433 ./gradlew test --rerun --tests 'sk.iway.iwcm.rag.vectorstore.*'
```

The port enables the live MSSQL tests. They create a temporary database for the test run and drop it afterwards. To test a stock SQL Server 2025 instance without Full-Text Search, also set `WEBJET_MSSQL_TEST_FTS=0`.

### Stopping Databases

Use the corresponding VS Code stop tasks or:

```bash
docker compose -f docker-compose-[database].yml down
```

## Database Connection Details

### MariaDB

- **Host**: host.docker.internal
- **Port**: 13306
- **Database**: webjetcms_autotest_web
- **Username**: root
- **Password**: ${WEBJET_DB_PASS}

### Microsoft SQL Server

- **Host**: host.docker.internal
- **Port**: 11433
- **Username**: sa
- **Password**: ${WEBJET_DB_PASS}

#### Microsoft SQL Initialization Notes

When upgrading an existing 2022 development container, back up its database, then run `docker compose -f docker-compose-mssql.yml up -d --build` from this directory to rebuild the image.

When you setup WebJET you need to check `Use different user for "CREATE DATABASE" command` and set username `sa` and password `${WEBJET_DB_PASS}`, setup will create new database using `sa` credentials. You can directly set `${WEBJET_DB_PASS}`, it will be replaced with real ENV variable value.

### Oracle

- **Host**: host.docker.internal
- **Port**: 11521
- **Service**: XEPDB1
- **Username**: webjetcms_autotest_web
- **Password**: ${WEBJET_DB_PASS}

#### Oracle Initialization Notes

Oracle containers work differently than MySQL/PostgreSQL for script initialization, so you need to execute following commands manually.

IMPORTANT: replace `${WEBJET_DB_PASS}` with real password, because your ENV variables are not populated inside container.

```bash
# After container is running
docker exec -it webjetcms-oracle bash
sqlplus system/${WEBJET_DB_PASS}@localhost/XEPDB1
```

Then create user and schema (paste commands **line by line**, do not forget to change `${WEBJET_DB_PASS}` to real password):

```sql
CREATE USER webjetcms_autotest_web IDENTIFIED BY "${WEBJET_DB_PASS}";
GRANT CONNECT, RESOURCE TO webjetcms_autotest_web;
ALTER USER webjetcms_autotest_web DEFAULT TABLESPACE users;
ALTER USER webjetcms_autotest_web QUOTA UNLIMITED ON users;
EXIT;
```

### PostgreSQL

- **Host**: host.docker.internal
- **Port**: 15432
- **Database**: webjetcms_autotest_web
- **Username**: webjetcms_autotest_web
- **Password**: ${WEBJET_DB_PASS}
- **Schema**: webjet_cms
