# S3 úložiště

WebJET CMS může ukládat soubory a obrázky do úložiště s rozhraním S3. Redaktoři používají stávající průzkumník, upload i galerii. Aplikace přistupuje k souborům přes `IwcmFile`, `IwcmInputStream` a `IwcmOutputStream` ; URL souborů zůstávají stejné.

S3 je určeno pro nové projekty, které jej používají od začátku. Stávající projekty ponechávají své lokální nebo databázové úložiště; výchozí hodnota `s3Enabled=false` se nemění.

## Lokální server

Pro vývoj je připraven [SeaweedFS](https://github.com/seaweedfs/seaweedfs) s licencí Apache-2.0. Docker konfigurace používá verzi `4.55`. Proměnná `S3_BUCKET` určuje název bucketu, který SeaweedFS vytvoří při startu. Výchozí název `webjet-autotest` používá také profil **Debug Docker S3**.

```sh
docker compose -f .devcontainer/s3/docker-compose-s3.yml up -d --wait
```

API je dostupné na `http://localhost:9000`, přístupový klíč je `webjet-local` a tajný klíč `webjet-local-secret`. Nahrané soubory si můžete prohlédnout v prohlížeči přes [Filer UI pro výchozí bucket](http://127.0.0.1:8888/buckets/webjet-autotest/). Oba porty jsou dostupné jen na lokálním rozhraní. Data zůstávají v pojmenovaném Docker volume i po zastavení kontejneru.

Integrační vrstva používá [MinIO Java SDK](https://github.com/minio/minio-java) s licencí Apache-2.0. Klient nevyžaduje MinIO server. MinIO server má samostatný licenční a distribuční režim; jeho aktuální stav je uveden v [repozitáři MinIO](https://github.com/minio/minio).

## Konfigurace WebJETu

Bucket vytvořte před zapnutím integrace. Přihlašovací údaje doporučujeme dodávat přes [externí konfiguraci](external-configuration.md). Příklad hodnot pro lokální Docker:

```java
Constants.setString("s3Url", "http://localhost:9000");
Constants.setString("s3AccessKey", "webjet-local");
Constants.setString("s3SecretKey", "webjet-local-secret");
Constants.setString("s3BucketName", "webjet-autotest");
Constants.setString("s3UseForDirs", "/files,/images,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/");
Constants.setBoolean("s3Enabled", true);
```

| Proměnná | Výchozí hodnota | Význam |
| --- | --- | --- |
| `s3Enabled` | `false` | Zapne úložiště pro vybrané složky. |
| `s3UseForDirs` | `/files,/images,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/` | Seznam virtuálních složek oddělených čárkou. Platí pro složku i její potomky, ne pro podobné prefixy. `/files-old`. |
| `s3Url` | prázdná | URL S3 API včetně protokolu a případného portu. |
| `s3AccessKey` | prázdná | Přístupový klíč při statickém přihlašování. |
| `s3SecretKey` | prázdná | Tajný klíč při statickém přihlašování. |
| `s3BucketName` | prázdná | Stávající bucket. |
| `s3AwsEnable` | `false` | Použije AWS IAM poskytovatele přihlašovacích údajů z SDK namísto statických klíčů. |
| `s3AwsRegion` | `eu-central-1` | Region S3 API. |
| `s3MetaCacheTtlSec` | `5` | Platnost metadat složky v sekundách. Nula vypne cache. |
| `s3MetaCacheMaxDirs` | `500` | Maximální počet složek v cache. Nula vypne cache. |

Po změně připojení, přihlašovacích údajů nebo parametrů cache restartujte WebJET. Dočasné uploady v `/WEB-INF/tmp`, administrace a spustitelné JSP/class soubory zůstávají lokální. Neukládejte celé webové sídlo zadáním kořene `/`.

S3 funguje také s prázdnou hodnotou `cloudStaticFilesDir`. Nastavení `enableStaticFilesExternalDir` ovlivňuje kromě souborů i dělení databázových dat galerie a dalších aplikací podle domény.

### Domény a klíče objektů

U `enableStaticFilesExternalDir=false` používají všechny domény prefix `defaulthost/`. Pokud dva weby odkazují na stejnou virtuální cestu `/files/manual.pdf`, čtou i upravují tentýž objekt `defaulthost/files/manual.pdf`. Prefix `defaulthost/` se používá i při vypnutém `multiDomainEnabled`.

Pokud jsou `multiDomainEnabled` i `enableStaticFilesExternalDir` zapnuty, každý web má vlastní prefix. Například na `www.example.org` se soubor uloží jako `example.org/files/manual.pdf`. WebJET název domény převede na malá písmena a odstraní úvodní `www.`. Cloudová instalace přidává také podsložky podle prvních tří písmen. Složka `/shared` a jeho náhledy jsou společné pro všechny domény. Při práci s doménovými soubory mimo HTTP požadavky nastavte v `RequestBean` doménu ještě před otevřením souboru nebo streamu.

Při [smazání souborů spolu se stránkou](../redactor/webpages/README.md#smazání-souborů-stránky) WebJET ověří, zda původní doména stránky používá stejný prefix S3 jako aktuální doména. Pokud se prefixy liší nebo nelze původní prefix určit, soubory v S3 ponechá.

Změnou režimu se změní klíče, pod kterými WebJET hledá soubory. Pokud již bucket obsahuje soubory pod původními prefixy, před přepnutím je třeba je přesunout. Při sloučení domén do `defaulthost/` nejprve zkontrolujte, zda mají soubory se stejnou cestou i stejný obsah.

### Prázdný bucket

Při zapnutém S3 WebJET při startu vytvoří v bucketu `s3BucketName` chybějící složky ze `s3UseForDirs`. Při výchozím nastavení tak v Průzkumníku hned uvidíte `/files`, `/images` a `/shared`. WebJET také rozpozná složky, ve kterých již jsou uloženy objekty. U doménových prefixů připraví složky každé nakonfigurované domény a společná složka `/shared` vytvoří jednou.

Pro vnořené S3 cesty připraví WebJET i chybějící lokálně nadřazené složky. Například při `s3UseForDirs=/files/customer/assets` vytvoří na disku `/files/customer` av S3 složku `assets`. Lokální soubory se při inicializaci do S3 nekopírují.

### Provoz

Účet potřebuje minimální oprávnění pro seznam objektů v bucketu a pro čtení, zápis a mazání objektů používaných WebJETem. Přesun v S3 kopíruje objekty na nové klíče a teprve potom maže zdroj. Přesun celé složky není transakce: při výpadku mohou zůstat i částečné cílové kopie, přičemž chyba se oznámí volajícímu.

Při kolizi názvů v průzkumníku volba **Zálohovat** zkopíruje původní objekt na první volný očíslovaný název ve stejném úložišti. Původní soubor zůstává dostupný až do jeho nahrazení novým obsahem. Pokud záloha selže nebo na ni uživatel nemá právo, upload se zastaví před přepsáním původního souboru.

Volba **Aktualizovat soubor** nahradí obsah vybraného S3 souboru a zachová jeho název i při uploadu po částech. Při zapnutém `iwfs_useVersioning` se po úspěšném zápisu uloží i historie souboru přes existující konfiguraci `fileHistoryPath`. Přerušený nebo neúspěšný S3 zápis novou verzi historie nevytvoří.

[Plánované publikování](../redactor/webpages/planned-publishing.md) podporuje S3 i kopírování mezi S3 a lokálním úložištěm. Uchovává zálohy původních souborů a při chybě ponechá pracovní podklady pro opakování publikování.

Zápis se nejprve uloží do jedinečného dočasného souboru JVM a publikuje při úspěšném `close()`. Lokální dočasný disk musí mít kapacitu pro souběžné uploady. RAM se nepoužívá na celý soubor. Kód, který při kopírování zachytí chybu vstupu, musí zavolat `IwcmOutputStream.abort()`, aby nepublikoval neúplný obsah; `FileTools.copyFile` to řeší automaticky.

Změny provedené tímto uzlem ruší cache metadat. Jiný uzel nebo externí S3 klient může změnu vidět až po uplynutí `s3MetaCacheTtlSec`. Chyba spojení nebo oprávnění nesmí být považována za prázdnou složku či chybějící soubor. WebJET v nakonfigurované S3 větvi nehledá starou lokální kopii. HTTP stahování podporuje `HEAD`, `ETag`, podmíněné požadavky a bajtové rozsahy.

Vlastní rozšíření používající přímo `java.io.File`, `FileInputStream` nebo `FileOutputStream` je třeba upravit na WebJET API. Externí nástroje potřebují dočasnou lokální kopii. Jádro ji vytváří pro obrazové operace včetně JPEG/PNG vodotisku i pro konverzi videí a tvorbu náhledů. Dokončené výsledky uloží zpět do S3 a dočasné soubory odstraní. Na serveru musí být dostupné nakonfigurovány ImageMagick a ffmpeg. Při selhání konverze zůstává zdrojové video zachováno.

## Testování

```sh
./gradlew test --tests 'sk.iway.iwcm.io.s3.*'
./gradlew s3IntegrationTest
```

Úloha `s3IntegrationTest` vyžaduje spuštěný S3 server; běžné `test` ji nespouští. Výchozí připojení odpovídá uvedenému Dockeru. Jiné testovací úložiště zadáte proměnnými `S3_ENDPOINT`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET`. Používejte vyhrazený testovací bucket. Testy vytvářejí a mažou jedinečné složky `autotest-s3-*`.

Testy kontrolují reálné objekty v bucketu, diakritiku, nulové soubory, multipart zápis, více než 1 000 objektů, implicitní i prázdné složky, přesuny, domény, chyby čtení a přístupu, HTTP rozsahy, chunk upload, úpravu obrázků a náhledy. Ověření proti SeaweedFS nenahrazuje akceptační testy konkrétního produkčního S3 poskytovatele ani nasazení AWS IAM.

Prohlížečové scénáře jsou ve složce `src/test/webapp/tests/s3`. Při spuštění testů se před prvním S3 scénářem ověří aktuální hodnota `s3Enabled` z konfigurace WebJETu. Pokud je `false`, testy z této složky se přeskočí. Při hodnotě `true` použijí nakonfigurované S3 připojení a bucket, vytvoří izolované testovací složky a po ověření obnoví původní `s3UseForDirs`. Spouštějte je na lokálním testovacím WebJETu, celý soubor včetně čistících scénářů, bez souběžné kompilace serveru:

```sh
cd src/test/webapp
CODECEPT_URL='http://iwcm.interway.sk:8080' CODECEPT_SHOW=false npx codeceptjs run tests/s3/s3-storage.js
```

Přihlášení používá standardní proměnnou `CODECEPT_DEFAULT_PASSWORD`. Po testech restartujte WebJET, aby se obnovila konfigurace z databáze. Test přesunu DB ↔ S3 používá dočasné tabulky `file_fat` a `file_data` v jedné relaci lokální testovací MariaDB; nemění schéma instalace. IAM poskytovatel se ověřuje proti lokální simulaci IMDSv2.
