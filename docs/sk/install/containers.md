# Spustenie WebJET CMS v kontajneroch

Príklad v priečinku `docker/` nasadí hotový WAR archív na Tomcat 11 s Javou 17 a spustí samostatný kontajner MariaDB 11.8. Voliteľne môžete pridať Redis na ukladanie relácií Tomcatu.

## Predpoklady

Potrebujete Docker s Docker Compose, priečinok `docker/` v koreňovom adresári projektu a hotový WAR určený pre Tomcat 11. Príklad štandardne načíta `build/libs/webjetcms.war`. Zostavenie aplikácie a jej frontendových súborov prebieha pred vytvorením Docker obrazu.

Pri použití projektu `basecms` vložte hotový archív do `build/libs/` a v súbore `docker/.env` nastavte názov projektu a cestu k WAR. Ak projekt vytvára samostatný archív pre externý Tomcat, použite napríklad:

```dotenv
ARTIFACT_NAME=basecms
WAR_FILE=build/libs/basecms-plain.war
```

## Prvé spustenie

Z koreňového adresára projektu spustite:

```sh
./docker/start-webjet.sh
```

Compose vytvorí obraz WebJETu z pripraveného WAR. Pri zostavení obrazu sa archív rozbalí do `/home/tomcat/app`. Databázové pripojenie nastavuje samostatný súbor `poolman.xml` a premenné služby `webjet` v Compose.

Pri vytvorení databázového zväzku MariaDB importuje `docker/db/create_db.sql`. Po štarte WebJET vykoná databázové migrácie a skript počká, kým kontroly pripravenosti oboch služieb prejdú.

Otvorte [administráciu](http://localhost/admin/) a prihláste sa ako `admin` s heslom `heslo`. WebJET vás vyzve na zmenu hesla. [HTTPS](https://localhost/) používa certifikát s vlastným podpisom, ktorý sa vygeneruje pri zostavení obrazu.

Ukážková verejná stránka používa šablónu `templates/basecms/test/home-page.jsp` z nasadeného WAR.

## Nastavenia

Skript načíta predvolené hodnoty zo súboru `docker/.env.example`. Vlastné hodnoty zapíšte do súboru `docker/.env`. Cesta `WAR_FILE` je relatívna voči koreňu projektu a archív musí byť v priečinku `build/libs/`.

| Premenná | Účel | Predvolená hodnota |
| --- | --- | --- |
| `WAR_FILE` | Cesta k archívu WAR | `build/libs/<ARTIFACT_NAME>.war` |
| `ARTIFACT_NAME` | Názov projektu použitý v názve obrazu a predvolenej ceste k WAR | `webjetcms` |
| `IMAGE_VERSION` | Značka obrazu | `local` |
| `PROJECT_NAME` | Názov projektu Compose, ktorý sa používa aj v názvoch zväzkov | `webjet-deployment-example` |
| `EXPOSED_APP_HTTP_PORT` | Adresa a port HTTP na hostiteľskom počítači | `127.0.0.1:80` |
| `EXPOSED_APP_HTTPS_PORT` | Adresa a port HTTPS na hostiteľskom počítači | `127.0.0.1:443` |
| `EXPOSED_MYSQL_PORT` | Adresa a port MariaDB na hostiteľskom počítači | `127.0.0.1:3307` |
| `LOCAL_TIME_ZONE` | Časové pásmo kontajnerov WebJET a MariaDB | `Europe/Bratislava` |
| `MYSQL_DATABASE`, `MYSQL_USER` | Názov databázy a používateľa pre WebJET | `wj_demo_web` |
| `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Heslá databázového používateľa a správcu | Hodnoty z `docker/.env.example` |

WebJET sa v sieti Compose pripája na `mariadb:3306`. MariaDB vytvorí databázu a používateľa pri inicializácii nového zväzku.

Premenné s predponou `webjet_` nastavujú konfiguráciu WebJETu. Štartovací skript Tomcatu dekóduje hodnoty premenných `BASE64_<názov>` a exportuje ich pod názvom `<názov>`. Podrobnosti nájdete v [externej konfigurácii](external-configuration.md).

## Prístup z lokálnej siete

V predvolenom nastavení sú web aj databáza dostupné iba z počítača, na ktorom beží Docker. Ak už máte v `docker/.env` v niektorej z premenných `EXPOSED_*` iba číslo portu, Docker ho sprístupní na všetkých sieťových rozhraniach. Odstránením takého nastavenia použijete predvolenú hodnotu. Ak chcete zachovať vlastné číslo portu iba pre lokálny prístup, uveďte pred ním `127.0.0.1:`.

Ak chcete sprístupniť WebJET v lokálnej sieti, najprv zmeňte ukážkové heslo správcu na `http://localhost/admin/`. Potom v súbore `docker/.env` nastavte oba webové porty. Namiesto `192.168.1.50` použite IP adresu, ktorú má váš počítač s Dockerom v lokálnej sieti. MariaDB ponechajte na `127.0.0.1`.

```dotenv
EXPOSED_APP_HTTP_PORT=192.168.1.50:80
EXPOSED_APP_HTTPS_PORT=192.168.1.50:443
```

Znova spustite `./docker/start-webjet.sh`. Ak používate Redis, pridajte `--redis`. Pri nastavení z príkladu otvoríte administráciu z ďalšieho počítača v sieti na adrese `http://192.168.1.50/admin/`.

## Zostavenie obrazu samostatne

Skript `start-webjet.sh` zostaví obraz a spustí služby. Ak potrebujete vytvoriť obraz samostatne, spustite z koreňa projektu:

```sh
./docker/build.sh
```

Skript prevezme názov projektu z `settings.gradle` a označí obraz značkou `local`. Pre jadro WebJET CMS vznikne `webjetcms/webjetcms-admin:local`. V projekte `basecms` vytvorí aj obraz `webjetcms/basecms-public:local` z pripraveného `build/libs/basecms-public.war`. Pre obraz administrácie uprednostní `build/libs/<projekt>-plain.war`, ak existuje. Cestu k archívu administrácie môžete určiť premennou prostredia `WAR_FILE`.

Značku môžete zadať ako argument, napríklad `./docker/build.sh demo`. Pri spustení cez Compose potom nastavte rovnakú hodnotu v `IMAGE_VERSION`.

## Relácie v Redise

Z koreňa projektu spustite:

```sh
./docker/start-webjet.sh --redis
```

Skript pridá konfiguráciu z `docker/docker-compose.redis.yml` a spustí samostatnú službu Redis. Prihlasovacie relácie prežijú reštart kontajnera WebJET, pokiaľ je Redis dostupný.

Pri použití existujúceho Redisu nastavte v prostredí kontajnera WebJET premennú `REDIS_HOST` a podľa potreby `REDIS_PORT` s predvolenou hodnotou `6379`. Predponu kľúčov nastavíte systémovou vlastnosťou JVM `redis.key.prefix`.

## Logy, zastavenie a aktualizácia

Príkazy pre bežnú prevádzku spúšťajte z priečinka `docker/`.

```sh
docker compose --env-file .env.example logs -f webjet
docker compose --env-file .env.example down
```

Ak používate vlastný `.env`, pridajte pred podpíkaz `--env-file .env` za `--env-file .env.example`. Ak ste spustili aj Redis, pridajte `-f docker-compose.yml -f docker-compose.redis.yml`.

Príkaz `down` odstráni kontajnery a ponechá databázu aj nahrané súbory a obrázky v pomenovaných zväzkoch `mariadb-data` a `static-files`. Pri aktualizácii nahraďte WAR a z koreňa projektu opäť spustite `./docker/start-webjet.sh` s rovnakými nastaveniami.
