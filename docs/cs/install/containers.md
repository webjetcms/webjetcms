# Spuštění WebJET CMS v kontejnerech

Příklad ve složce `docker/` nasadí hotový WAR archiv na Tomcat 11 s Javou 17 a spustí samostatný kontejner MariaDB 11.8. Volitelně můžete přidat Redis pro ukládání pořadů Tomcatu.

## Předpoklady

Potřebujete Docker s Docker Compose, složku `docker/` v kořenovém adresáři projektu a hotový WAR určený pro Tomcat 11. Příklad standardně načte `build/libs/webjetcms.war`. Sestavení aplikace a jejích frontendových souborů probíhá před vytvořením Docker obrazu.

Při použití projektu `basecms` vložte hotový archiv do `build/libs/` av souboru `docker/.env` nastavte název projektu a cestu k WAR. Pokud projekt vytváří samostatný archiv pro externí Tomcat, použijte například:

```dotenv
ARTIFACT_NAME=basecms
WAR_FILE=build/libs/basecms-plain.war
```

## První spuštění

Z kořenového adresáře projektu spusťte:

```sh
./docker/start-webjet.sh
```

Compose vytvoří obraz WebJETu z připraveného WAR. Při sestavení obrazu se archiv rozbalí do `/home/tomcat/app`. Databázové připojení nastavuje samostatný soubor `poolman.xml` a proměnné služby `webjet` v Compose.

Při vytváření databázového svazku MariaDB importuje `docker/db/create_db.sql`. Po startu WebJET provede databázové migrace a skript počká, než kontroly připravenosti obou služeb projdou.

Otevřete [administraci](http://localhost/admin/) a přihlaste se jako `admin` s heslem `heslo`. WebJET vás vyzve ke změně hesla. [HTTPS](https://localhost/) používá certifikát s vlastním podpisem, který se vygeneruje při sestavení obrazu.

Ukázková veřejná stránka používá šablonu `templates/basecms/test/home-page.jsp` z nasazeného WAR.

## Nastavení

Skript načte výchozí hodnoty ze souboru `docker/.env.example`. Vlastní hodnoty zapište do souboru `docker/.env`. Cesta `WAR_FILE` je relativní vůči kořenu projektu a archiv musí být ve složce `build/libs/`.

| Proměnná | Účel | Výchozí hodnota |
| --- | --- | --- |
| `WAR_FILE` | Cesta k archivu WAR | `build/libs/<ARTIFACT_NAME> .war` |
| `ARTIFACT_NAME` | Název projektu použitý v názvu obrazu a výchozí cestě k WAR | `webjetcms` |
| `IMAGE_VERSION` | Značka obrazu | `local` |
| `PROJECT_NAME` | Název projektu Compose, který se používá také v názvech svazků | `webjet-deployment-example` |
| `EXPOSED_APP_HTTP_PORT` | Adresa a port HTTP na hostitelském počítači | `127.0.0.1:80` |
| `EXPOSED_APP_HTTPS_PORT` | Adresa a port HTTPS na hostitelském počítači | `127.0.0.1:443` |
| `EXPOSED_MYSQL_PORT` | Adresa a port MariaDB na hostitelském počítači | `127.0.0.1:3307` |
| `LOCAL_TIME_ZONE` | Časové pásmo kontejnerů WebJET a MariaDB | `Europe/Praha` |
| `MYSQL_DATABASE`, `MYSQL_USER` | Název databáze a uživatele pro WebJET | `wj_demo_web` |
| `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Hesla databázového uživatele a správce | Hodnoty z `docker/.env.example` |

WebJET se v síti Compose připojuje na `mariadb:3306`. MariaDB vytvoří databázi a uživatele při inicializaci nového svazku.

Proměnné s předponou `webjet_` nastavují konfiguraci WebJETu. Startovací skript Tomcatu dekóduje hodnoty proměnných `BASE64_<názov>` a exportuje je pod názvem `<názov>`. Podrobnosti naleznete v [externí konfiguraci](external-configuration.md).

## Přístup z lokální sítě

Ve výchozím nastavení jsou web i databáze dostupné pouze z počítače, na kterém běží Docker. Pokud již máte v `docker/.env` v některé z proměnných `EXPOSED_*` pouze číslo portu, Docker jej zpřístupní na všech síťových rozhraních. Odstraněním takového nastavení použijete výchozí hodnotu. Chcete-li zachovat vlastní číslo portu pouze pro lokální přístup, uveďte před ním `127.0.0.1:`.

Chcete-li zpřístupnit WebJET v místní síti, nejprve změňte ukázkové heslo správce na `http://localhost/admin/`. Potom v souboru `docker/.env` nastavte oba webové porty. Namísto `192.168.1.50` použijte IP adresu, kterou má váš počítač s Dockerem v lokální síti. MariaDB ponechte na `127.0.0.1`.

```dotenv
EXPOSED_APP_HTTP_PORT=192.168.1.50:80
EXPOSED_APP_HTTPS_PORT=192.168.1.50:443
```

Znovu spusťte `./docker/start-webjet.sh`. Pokud používáte Redis, přidejte `--redis`. Při nastavení z příkladu otevřete administraci z dalšího počítače v síti na adrese `http://192.168.1.50/admin/`.

## Sestavení obrazu samostatně

Skript `start-webjet.sh` sestaví obraz a spustí služby. Pokud potřebujete vytvořit obraz samostatně, spusťte z kořene projektu:

```sh
./docker/build.sh
```

Skript převezme název projektu z `settings.gradle` a označí obraz značkou `local`. Pro jádro WebJET CMS vznikne `webjetcms/webjetcms-admin:local`. V projektu `basecms` vytvoří také obraz `webjetcms/basecms-public:local` z připraveného `build/libs/basecms-public.war`. Pro obraz administrace upřednostní `build/libs/<projekt>-plain.war`, pokud existuje. Cestu k archivu administrace můžete určit proměnnou prostředí `WAR_FILE`.

Můžete zadat značku jako argument, například `./docker/build.sh demo`. Při spuštění přes Compose pak nastavte stejnou hodnotu v `IMAGE_VERSION`.

## Relace v Redise

Z kořene projektu spusťte:

```sh
./docker/start-webjet.sh --redis
```

Skript přidá konfiguraci z `docker/docker-compose.redis.yml` a spustí samostatnou službu Redis. Přihlašovací pořady přežijí restart kontejneru WebJET, pokud je Redis dostupný.

Při použití existujícího Redisu nastavte v prostředí kontejneru WebJET proměnnou `REDIS_HOST` a podle potřeby `REDIS_PORT` s výchozí hodnotou `6379`. Předponu klíčů nastavíte systémovou vlastností JVM `redis.key.prefix`.

## Logy, zastavení a aktualizace

Příkazy pro běžný provoz spouštějte ze složky `docker/`.

```sh
docker compose --env-file .env.example logs -f webjet
docker compose --env-file .env.example down
```

Pokud používáte vlastní `.env`, přidejte před podpíkaz `--env-file .env` za `--env-file .env.example`. Pokud jste spustili i Redis, přidejte `-f docker-compose.yml -f docker-compose.redis.yml`.

Příkaz `down` odstraní kontejnery a ponechá databázi i nahrané soubory a obrázky v pojmenovaných svazcích `mariadb-data` a `static-files`. Při aktualizaci nahraďte WAR az kořene projektu opět spusťte `./docker/start-webjet.sh` se stejnými nastaveními.
