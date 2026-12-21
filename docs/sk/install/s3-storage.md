# S3 úložisko

WebJET CMS môže ukladať súbory a obrázky do úložiska s rozhraním S3. Redaktori používajú existujúci prieskumník, upload aj galériu. Aplikácia pristupuje k súborom cez `IwcmFile`, `IwcmInputStream` a `IwcmOutputStream`; URL súborov zostávajú rovnaké.

S3 je určené pre nové projekty, ktoré ho používajú od začiatku. Existujúce projekty ponechávajú svoje lokálne alebo databázové úložisko; predvolená hodnota `s3Enabled=false` sa nemení.

## Lokálny server

Pre vývoj je pripravený [SeaweedFS](https://github.com/seaweedfs/seaweedfs) s licenciou Apache-2.0. Docker konfigurácia používa verziu `4.55`. Premenná `S3_BUCKET` určuje názov bucketu, ktorý SeaweedFS vytvorí pri štarte. Predvolený názov `webjet-autotest` používa aj profil **Debug Docker S3**.

```sh
docker compose -f .devcontainer/s3/docker-compose-s3.yml up -d --wait
```

API je dostupné na `http://localhost:9000`, prístupový kľúč je `webjet-local` a tajný kľúč `webjet-local-secret`. Nahrané súbory si môžete pozrieť v prehliadači cez [Filer UI pre predvolený bucket](http://127.0.0.1:8888/buckets/webjet-autotest/). Oba porty sú dostupné len na lokálnom rozhraní. Dáta zostávajú v pomenovanom Docker volume aj po zastavení kontajnera.

Integračná vrstva používa [MinIO Java SDK](https://github.com/minio/minio-java) s licenciou Apache-2.0. Klient nevyžaduje MinIO server. MinIO server má samostatný licenčný a distribučný režim; jeho aktuálny stav je uvedený v [repozitári MinIO](https://github.com/minio/minio).

## Konfigurácia WebJETu

Bucket vytvorte pred zapnutím integrácie. Prihlasovacie údaje odporúčame dodávať cez [externú konfiguráciu](external-configuration.md). Príklad hodnôt pre lokálny Docker:

```java
Constants.setString("s3Url", "http://localhost:9000");
Constants.setString("s3AccessKey", "webjet-local");
Constants.setString("s3SecretKey", "webjet-local-secret");
Constants.setString("s3BucketName", "webjet-autotest");
Constants.setString("s3UseForDirs", "/files,/images,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/");
Constants.setBoolean("s3Enabled", true);
```

| Premenná | Predvolená hodnota | Význam |
| --- | --- | --- |
| `s3Enabled` | `false` | Zapne úložisko pre vybrané priečinky. |
| `s3UseForDirs` | `/files,/images,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/` | Zoznam virtuálnych priečinkov oddelených čiarkou. Platí pre priečinok aj jeho potomkov, nie pre podobné prefixy, napr. `/files-old`. |
| `s3Url` | prázdna | URL S3 API vrátane protokolu a prípadného portu. |
| `s3AccessKey` | prázdna | Prístupový kľúč pri statickom prihlasovaní. |
| `s3SecretKey` | prázdna | Tajný kľúč pri statickom prihlasovaní. |
| `s3BucketName` | prázdna | Existujúci bucket. |
| `s3AwsEnable` | `false` | Použije AWS IAM poskytovateľa prihlasovacích údajov z SDK namiesto statických kľúčov. |
| `s3AwsRegion` | `eu-central-1` | Región S3 API. |
| `s3MetaCacheTtlSec` | `5` | Platnosť metadát priečinka v sekundách. Nula vypne cache. |
| `s3MetaCacheMaxDirs` | `500` | Maximálny počet priečinkov v cache. Nula vypne cache. |

Po zmene pripojenia, prihlasovacích údajov alebo parametrov cache reštartujte WebJET. Dočasné uploady v `/WEB-INF/tmp`, administrácia a spustiteľné JSP/class súbory zostávajú lokálne. Neukladajte celé webové sídlo zadaním koreňa `/`.

S3 funguje aj s prázdnou hodnotou `cloudStaticFilesDir`. Nastavenie `enableStaticFilesExternalDir` ovplyvňuje okrem súborov aj delenie databázových údajov galérie a ďalších aplikácií podľa domény.

### Domény a kľúče objektov

Pri `enableStaticFilesExternalDir=false` používajú všetky domény prefix `defaulthost/`. Ak dva weby odkazujú na rovnakú virtuálnu cestu `/files/manual.pdf`, čítajú aj upravujú ten istý objekt `defaulthost/files/manual.pdf`. Prefix `defaulthost/` sa používa aj pri vypnutom `multiDomainEnabled`.

Ak sú `multiDomainEnabled` aj `enableStaticFilesExternalDir` zapnuté, každý web má vlastný prefix. Napríklad na `www.example.org` sa súbor uloží ako `example.org/files/manual.pdf`. WebJET názov domény prevedie na malé písmená a odstráni úvodné `www.`. Cloudová inštalácia pridáva aj podpriečinky podľa prvých troch písmen. Priečinok `/shared` a jeho náhľady sú spoločné pre všetky domény. Pri práci s doménovými súbormi mimo HTTP požiadavky nastavte v `RequestBean` doménu ešte pred otvorením súboru alebo streamu.

Pri [zmazaní súborov spolu so stránkou](../redactor/webpages/README.md#zmazanie-súborov-stránky) WebJET overí, či pôvodná doména stránky používa rovnaký prefix S3 ako aktuálna doména. Ak sa prefixy líšia alebo sa pôvodný prefix nedá určiť, súbory v S3 ponechá.

Zmenou režimu sa zmenia kľúče, pod ktorými WebJET hľadá súbory. Ak už bucket obsahuje súbory pod pôvodnými prefixmi, pred prepnutím ich treba presunúť. Pri zlúčení domén do `defaulthost/` najprv skontrolujte, či majú súbory s rovnakou cestou aj rovnaký obsah.

### Prázdny bucket

Pri zapnutom S3 WebJET pri štarte vytvorí v buckete `s3BucketName` chýbajúce priečinky zo `s3UseForDirs`. Pri predvolenom nastavení tak v Prieskumníku hneď uvidíte `/files`, `/images` a `/shared`. WebJET rozpozná aj priečinky, v ktorých už sú uložené objekty. Pri doménových prefixoch pripraví priečinky každej nakonfigurovanej domény a spoločný priečinok `/shared` vytvorí raz.

Pre vnorené S3 cesty pripraví WebJET aj chýbajúce lokálne nadradené priečinky. Napríklad pri `s3UseForDirs=/files/customer/assets` vytvorí na disku `/files/customer` a v S3 priečinok `assets`. Lokálne súbory sa pri inicializácii do S3 nekopírujú.

### Prevádzka

Účet potrebuje minimálne oprávnenia na zoznam objektov v buckete a na čítanie, zápis a mazanie objektov používaných WebJETom. Presun v S3 kopíruje objekty na nové kľúče a až potom maže zdroj. Presun celého priečinka nie je transakcia: pri výpadku môžu zostať aj čiastočné cieľové kópie, pričom chyba sa oznámi volajúcemu.

Pri kolízii názvov v prieskumníku voľba **Zálohovať** skopíruje pôvodný objekt na prvý voľný očíslovaný názov v rovnakom úložisku. Pôvodný súbor zostáva dostupný až do jeho nahradenia novým obsahom. Ak záloha zlyhá alebo na ňu používateľ nemá právo, upload sa zastaví pred prepísaním pôvodného súboru.

Voľba **Aktualizovať súbor** nahradí obsah vybraného S3 súboru a zachová jeho názov aj pri uploade po častiach. Pri zapnutom `iwfs_useVersioning` sa po úspešnom zápise uloží aj história súboru cez existujúcu konfiguráciu `fileHistoryPath`. Prerušený alebo neúspešný S3 zápis novú verziu histórie nevytvorí.

[Plánované publikovanie](../redactor/webpages/planned-publishing.md) podporuje S3 aj kopírovanie medzi S3 a lokálnym úložiskom. Uchováva zálohy pôvodných súborov a pri chybe ponechá pracovné podklady na opakovanie publikovania.

Zápis sa najprv uloží do jedinečného dočasného súboru JVM a publikuje pri úspešnom `close()`. Lokálny dočasný disk musí mať kapacitu na súbežné uploady. RAM sa nepoužíva na celý súbor. Kód, ktorý pri kopírovaní zachytí chybu vstupu, musí zavolať `IwcmOutputStream.abort()`, aby nepublikoval neúplný obsah; `FileTools.copyFile` to rieši automaticky.

Zmeny vykonané týmto uzlom rušia cache metadát. Iný uzol alebo externý S3 klient môže zmenu vidieť až po uplynutí `s3MetaCacheTtlSec`. Chyba spojenia alebo oprávnení sa nesmie považovať za prázdny priečinok či chýbajúci súbor. WebJET v nakonfigurovanej S3 vetve nehľadá starú lokálnu kópiu. HTTP sťahovanie podporuje `HEAD`, `ETag`, podmienené požiadavky a bajtové rozsahy.

Vlastné rozšírenia používajúce priamo `java.io.File`, `FileInputStream` alebo `FileOutputStream` treba upraviť na WebJET API. Externé nástroje potrebujú dočasnú lokálnu kópiu. Jadro ju vytvára pre obrazové operácie vrátane JPEG/PNG vodotlače aj pre konverziu videí a tvorbu náhľadov. Dokončené výsledky uloží späť do S3 a dočasné súbory odstráni. Na serveri musia byť dostupné nakonfigurované ImageMagick a ffmpeg. Pri zlyhaní konverzie zostáva zdrojové video zachované.

## Testovanie

```sh
./gradlew test --tests 'sk.iway.iwcm.io.s3.*'
./gradlew s3IntegrationTest
```

Úloha `s3IntegrationTest` vyžaduje spustený S3 server; bežné `test` ju nespúšťa. Predvolené pripojenie zodpovedá uvedenému Dockeru. Iné testovacie úložisko zadáte premennými `S3_ENDPOINT`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET`. Používajte vyhradený testovací bucket. Testy vytvárajú a mažú jedinečné priečinky `autotest-s3-*`.

Testy kontrolujú reálne objekty v buckete, diakritiku, nulové súbory, multipart zápis, viac ako 1 000 objektov, implicitné aj prázdne priečinky, presuny, domény, chyby čítania a prístupu, HTTP rozsahy, chunk upload, úpravu obrázkov a náhľady. Overenie proti SeaweedFS nenahrádza akceptačné testy konkrétneho produkčného S3 poskytovateľa ani nasadenia AWS IAM.

Prehliadačové scenáre sú v priečinku `src/test/webapp/tests/s3`. Pri spustení testov sa pred prvým S3 scenárom overí aktuálna hodnota `s3Enabled` z konfigurácie WebJETu. Ak je `false`, testy z tohto priečinka sa preskočia. Pri hodnote `true` použijú nakonfigurované S3 pripojenie a bucket, vytvoria izolované testovacie priečinky a po overení obnovia pôvodné `s3UseForDirs`. Spúšťajte ich na lokálnom testovacom WebJETe, celý súbor vrátane čistiacich scenárov, bez súbežnej kompilácie servera:

```sh
cd src/test/webapp
CODECEPT_URL='http://iwcm.interway.sk:8080' CODECEPT_SHOW=false npx codeceptjs run tests/s3/s3-storage.js
```

Prihlásenie používa štandardnú premennú `CODECEPT_DEFAULT_PASSWORD`. Po testoch reštartujte WebJET, aby sa obnovila konfigurácia z databázy. Test presunu DB ↔ S3 používa dočasné tabuľky `file_fat` a `file_data` v jednej relácii lokálnej testovacej MariaDB; nemení schému inštalácie. IAM poskytovateľ sa overuje proti lokálnej simulácii IMDSv2.
