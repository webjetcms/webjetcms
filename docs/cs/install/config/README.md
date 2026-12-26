# Základní konfigurace

Nejčastěji používané [konfigurační proměnné](../../admin/setup/configuration/README.md).

## Logování

K logování se používá knihovna [Logback](http://logback.qos.ch/), která umožňuje detailní nastavení logování pro jednotlivé java balíky. Používá se [ConsoleAppender](https://logback.qos.ch/manual/appenders.html#ConsoleAppender), lze ale nastavit i [FileAppender](https://logback.qos.ch/manual/appenders.html#FileAppender) nebo [RollingFileAppender](https://logback.qos.ch/manual/app) Konfigurační soubor je v `WEB-INF/classes/logback.xml`, avšak pro základní nastavení lze použít následující konfigurační proměnné:

- `logLevel` - ​​základní úroveň logování, může mít hodnotu `debug` pro podrobné logování, nebo `normal` pro produkční nasazení.
- `logLevels` - ​​seznam java balíků s úrovní logování (každý na novém řádku), např.:

```txt
sk.iway=DEBUG
sk.iway.iwcm=WARN
org.springframework=WARN
```

V případě potřeby je možné nastavit/implementovat vlastní [Appender](https://logback.qos.ch/manual/appenders.html). Ten může odesílat logy například do externího systému pro analýzu logů. Přímo `Logback` mimo jiné poskytuje `Appender` pro [Syslog](https://logback.qos.ch/manual/appenders.html#SyslogAppender) nebo [SMTP](https://logback.qos.ch/manual/appenders.html#SMTPAppender). V případě potřeby je možné vytvořit [vlastní Appender](https://logback.qos.ch/manual/appenders.html#WriteYourOwnAppender).

## HTTP/HTTPS proxy

Pokud server přistupuje k Internetu prostřednictvím proxy, nastavte konfigurační proměnné `proxyHost` a `proxyPort`, případně `proxyUser` a `proxyPassword`. Pro samostatnou HTTPS proxy slouží `proxyHostHttps` a `proxyPortHttps` ; bez samostatného nastavení se použije HTTP proxy. Změny těchto nastavení i výjimek vyžadují restart aplikačního serveru.

Proměnná `proxyHostsException` určuje hosty, ke kterým se WebJET připojuje přímo. Výjimky platí rovněž pro HTTP i HTTPS. Položky oddělujte čárkou nebo znakem `|`, případně jejich kombinací. Mezery kolem položek se odstraní a prázdné položky se ignorují. Například:

```text
localhost, *.firma.sk | 127.*
```

Porovnává se celý host bez rozlišování velikosti písmen; port, cesta a parametry URL shodu neovlivňují. Zástupné vzory odpovídají [Java 17 `http.nonProxyHosts`](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/net/doc-files/net-properties.html#http.nonProxyHosts):

| Vzor | Připojení přímo |
| --- | --- |
| `api.firma.sk` | Jen host `api.firma.sk`, i při zápisu `API.FIRMA.SK`. |
| `*.firma.cz` | Subdomény, Např. `api.firma.sk` ; ne `firma.sk` ani `api.firma.sk.evil.sk`. |
| `127.*` | Hosty začínající na `127.`, například. `127.0.0.1`. |
| `*firma*` | Hosty obsahující `firma`. |
| Všechny platné hosty. | `[::1]` |
| IPv6 loopback adresa; IPv6 adresy zapisujte v hranatých závorkách. | IPv6 loopback adresa; IPv6 adresy zapisujte v hranatých zátvorkách. |

Zástupný význam má jedna hvězdička na začátku a jedna na konci vzoru, případně samostatná `*`. hvězdičky uvnitř jsou doslovné: `api*service.sk` se neshoduje s `api-service.sk`. Nejedná se o obecné regulární výrazy; tečka, hranaté závorky, `+`, `?` a ostatní znaky se vyhodnocují doslovně.

WebJET nepřidává automatické výjimky pro `localhost` ani loopback adresy. Prázdný seznam znamená, že WebJET selector směřuje i tyto požadavky přes nakonfigurovanou proxy. Neprázdný normalizovaný seznam se při inicializaci zapíše i do JVM property `http.nonProxyHosts` s oddělovačem `|`. Prázdný seznam existující JVM hodnotu nepřepíše. Klienti používající výchozí Java selector mohou navíc uplatnit jeho automatické loopback výjimky.

## Povolené domény pro přesměrování

V nastavení `allowedExternalHosts` můžete povolit externí HTTP a HTTPS adresy pro návrat z aplikací Otázky a odpovědi, Anketa, klasické formuláře a ze stránky na vypnutí antispamové ochrany. Při prázdném seznamu jsou povoleny pouze místní cesty. Seznam platí i pro sledované odkazy v hromadných e-mailech při zapnutém `replaceExternalLinks`.

Zadejte názvy domén bez protokolu a cesty. Následující příklad používá jednu doménu na řádek. Domény můžete oddělit také čárkou.

```text
example.com
portal.example.net
```

Každá položka povoluje uvedenou doménu i její subdomény. První položka tak povolí i `https://www.example.com/kontakt/`. Druhá povolí například `help.portal.example.net`. K přesměrování na `shop.example.net` byste potřebovali samostatnou položku.

## Odesílání emailů

SMTP se nastavuje konfiguračními proměnnými WebJET CMS. Při startu lze použít i parametry s prefixem `webjet.`, například `-Dwebjet.smtpServer=smtp.example.com`. Přímé JVM properties `mail.smtp.*` se nepřebírají. Každé odeslání používá vlastní nastavení a mailovou session, aby se aplikace na společném aplikačním serveru navzájem neovlivňovaly.

Pro odesílání emailů je třeba nastavit korektně SMTP server:

- `smtpServer` - ​​adresa SMTP serveru pro odesílání emailů.
- `smtpUseSSL` - ​​nastavením na `true` aktivujete použití SSL.
- `smtpUseTLS` - ​​`TLS` autentifikace - pokud je port 587, `smtpUseTLS` musí být `true`.
- `smtpTLSVersion` - ​​verze `TLS` pro smtp spojení.
- `smtpAuthMechanism` - ​​autorizační mechanismus pro SMTP server (např. `NTLM XOAUTH2`), je-li prázdný, použije se výchozí mechanismus knihovny JavaMail. Nastavuje hodnotu `mail.smtp.auth.mechanisms`. Pro vynucení použití `NTLM/v2` před `BASIC` nastavte hodnotu na `NTLM`. Pro podporu `OAuth` nastavte hodnotu na `XOAUTH2`.
- `smtpUser` - ​​přihlašovací jméno.
- `smtpPassword` - ​​heslo.
- `smtpPort` - ​​port pro připojení na SMTP server.
- `useSMTPServer` - ​​vypnutí odesílání emailů (např. pro uzly clusteru, které nemají dostupný SMTP server).
- `sendMailSaveEmail` - ​​pokud je nastaveno na `true`, systémové emaily i emaily z [klasických a vícekrokových formulářů](../../redactor/apps/form/README.md#možné-konfigurační-proměnné) se místo odeslání přes SMTP ukládají jako soubory `.eml`. U `useSMTPServer=false` má přednost odložené odeslání.
- `sendMailSaveEmailPath` - ​​adresář pro uložené soubory `.eml`, ve výchozím nastavení `/WEB-INF/tmp/emails` ; pro vývojové prostředí můžete použít například `/files/protected/emails`. Pokud adresář chybí, vytvoří se; nelze-li do něj zapsat, odeslání formuláře se nahlásí jako neúspěšné.
- `smtpConnectionTimeoutMillis` - ​​počet milisekund pro čekání na vytvoření SMTP spojení.
- `emailProtectionSenderEmail` - ​​nastavte email adresu, která se použije jako email odesílatele pro všechny emaily, pokud SMTP nemá nastaven `OPEN RELAY`. Typická hodnota je `noreply@domena.sk`. Při nastavení se zadaná emailová adresa nastaví do každého emailu do hlavičky `FROM` a původně nastavená hodnota z `FROM` se nastaví do `REPLY-TO`.

Pro hromadný email lze ještě nastavit:

- `dmailWaitTimeout` - ​​rychlost odesílání emailů z hromadného emailu v milisekundách. Standardně nastaveno na 5000, což znamená, že se email odešle jednou za 5 sekund. Pokud hodnotu snížíte tak při odesílání emailů bude více zatížen web server a SMTP server. Hodnota se projeví až po restartu serveru.
- `dmailBadEmailSmtpReplyStatuses` - ​​seznam čárkou oddělených výrazů vrácených ze SMTP serveru pro které se email nebude znovu pokoušet odeslat.

Pro různé systémové notifikace lze nastavit jméno a email odesílatele:

- `defaultSenderName` - ​​jméno odesílatele - například jméno firmy
- `defaultSenderEmail` - ​​email adresa odesílatele - například `no-reply@company-name.com`

konfigurační hodnotu lze nastavit speciálně pro moduly pomocí prefixu, jako například `reservationDefaultSenderEmail`. Pokud taková hodnota existuje použije se prioritně před hodnotou `defaultSenderEmail`. Lze použít následující prefixy:

- `dmail` - ​​odesílatel nového hromadného emailu.
- `formmail` - ​​odesílatel notifikace pro návštěvníka, který vyplnil formulář.
- `reservation` - ​​odesílatel schválení/zamítnutí rezervace.
- `passwordReset` - ​​odesílatel emailu pro změnu hesla uživatele.

### Nastavení Amazon SES

Pro hromadný email doporučujeme použít službu [Amazon Simple Email Services/SES](https://aws.amazon.com/ses/) pro lepší doručování emailů. Původně WebJET CMS používal API přístup, který se aktivoval nastavením konf. proměnné `useAmazonSES` na hodnotu `true`, aktuálně již je ale používán [standardní SMTP protokol](https://docs.aws.amazon.com/ses/latest/dg/send-email-smtp.html) ve službě Amazon SES:

- Vyberte [adresu SMTP serveru](https://docs.aws.amazon.com/general/latest/gr/ses.html) pro váš region a nastavte ji do konf. proměnné `smtpServer`, Např. `email-smtp.eu-west-1.amazonaws.com`. Tabulky jsou na stránce rolovatelné, vidět nejprve jen US region, nebojte se tabulku rolovat.
- Vytvořte [přihlašovací údaje](https://docs.aws.amazon.com/ses/latest/dg/smtp-credentials.html) na SMTP server a nastavte je do konf. proměnných `smtpUser` a `smtpPassword`, pro heslo zvolte možnost Šifrovat.
- Na stránce [Amazon SES](https://console.aws.amazon.com/ses/) v sekci `SMTP settings` je pro zvolený region vidět i jednotlivé porty, přes které komunikuje, typicky je třeba na `firewall` povolit komunikaci na port 587.
- Pro nový projekt po otestování požádejte o navýšení limitů odesílání emailů, standardně jsou nastaveny nízko.
- Nastavte konf. proměnnou `smtpUseTLS` na `true`.
- V [Amazon SES](https://console.aws.amazon.com/ses/) v sekci `Identities` je třeba verifikovat identitu domény a nastavit `DKIM` klíče.
- Smažte konf. proměnnou `useAmazonSES` pokud ji máte nastavenou (u starších projektů kde se původně používal API přístup).
- Restartujte aplikační server.
- Vyzkoušejte odeslat email, ověřte v hlavičkách emailu, že byl skutečně odeslán přes službu Amazon SES.

Odesílání přes Amazon SES nastaví `DKIM` hlavičky a zajistí vyšší doručitelnost emailů.

## Clustr

V případě cluster instalace WebJET potřebuje vědět, že je provozován v clusteru a má synchronizovat interní cache paměti.

Umí běžet v módu `auto`, kdy nepotřebuje seznam uzlů, nebo v režimu, kdy je mě přesně jmenováno.

### Režim auto

Nejjednodušší je běžet v režimu auto, konf. proměnnou `clusterNames` nastavte na hodnotu `auto` a restartujte server. V takovém případě se jako jméno uzlu/`nodu` použije první nalezená hodnota z:

- ENV proměnná `HOSTNAME` serveru
- hodnota volání `InetAddress.getLocalHost().getHostName()` - ​​doménové jméno počítače
- hodnota volání `InetAddress.getLocalHost().getHostAddress()` - ​​IP adresa počítače
- hodnota `"auto-"+Tools.getNow()`

WebJET CMS použije prvních 16 znaků. Pokud se názvy podů v Kubernetes liší až na konci, nastavte `clusterHostnameTrimFromEnd=true`. Použije se posledních 16 znaků.

Zkontrolujte, zda má každý uzel i po zkrácení **jedinečné jméno**. U `luceneIndexDir=auto` a nastaveném globálním `cloudStaticFilesDir` určuje toto jméno také [adresář indexu Lucene](../../redactor/apps/search/README.md#Úložiště-indexu-lucene). Pokud se při [výměně podu v Kubernetes](../../redactor/apps/search/README.md#výměna-podů-v-kubernetes) změní jméno uzlu, v novém adresáři je třeba index vytvořit nebo do něj přenést původní index. Adresáře zaniklých uzlů na trvalém úložišti pravidelně kontrolujte a čistěte.

Při obnově konfigurace nebo cache naleznete odesílatele ve sloupci `node_source` tabulky `cluster_refresher` ve formátu `menoUzla:UUID`. Jméno odesílatele obsahuje nejvýše prvních 16 znaků hodnoty `clusterMyNodeName`. Pro doručení adresního oznámení se ve sloupci `node_name` používá celé jméno příjemce. Každá instance WebJETu obdrží při startu vlastní UUID. Díky tomu přeskočí vlastní oznámení a převezme změnu i od jiného uzlu se stejným jménem. Starší oznámení bez UUID zpracují všechny příslušné uzly.

Konfigurační proměnná `clusterAutoRandomDelay` nastavuje maximální čas náhodného zpoždění v milisekundách přidaný v režimu `clusterNames=auto` při startu `ClusterRefresher`, `Sender` a před spuštěním `CRON` úloh. Pomáhá rozložit start úloh mezi uzly clusteru a snížit riziko databázového `deadlock`. Hodnota `0` zpoždění zcela vypne.

### Přesný seznam uzlů

Pokud máte stabilní konfiguraci běžících uzlů/`nodes` nastavte konf. proměnnou:

- `clusterNames=node1,node2,node3` - ​​čárkou oddělený seznam nodů od 1 po N

Jednotlivým uzlem potřebujete externě definovat `ID` uzly, nemůžete to udělat přes Nastavení->Konfigurace, protože by všechny uzly měly stejný název.

Hodnotu doporučujeme nastavit přes parametr `-DwebjetNodeId=1`, případně jiným způsobem přes [externí konfiguraci](../external-configuration.md).

### Další konf. proměnné

- `clusterRefreshTimeout` - ​​interval synchronizace uzlů v ms, ve výchozím nastavení `5000ms`. Pro produkci obvykle postačuje hodnota 60000 (1 minuta) pro snížení zatížení.
- `clusterMyNodeType` - ​​typ uzlu - `full` = administrace i prezentační část, `public`=pouze prezentační část bez administrace.
- `senderRunOnNode` - ​​pokud je nastaveno na jinou než prázdnou hodnotu obsahuje seznam nodů clusteru na kterých se spouští odesílání hromadných emailů (např. node1 nebo node1, node2). Doporučujeme odesílání spouštět pouze na administračním uzlu.

## Generátor primárních klíčů

Pro některé části se historicky používá generátor primárních klíčů, lze je nastavit následující hodnoty:

- `pkeyGenIncrement` - ​​hodnota o kterou se zvyšuje.
- `pkeyGenOffset` - ​​hodnota posunu pro cluster.
- `pkeyGenBlockSize` - ​​velikost výběru bloku pro generátor primárních klíčů. Standardně nastaveno na hodnotu 10, pro server s vysokou zátěží doporučujeme nastavit na vyšší hodnotu (100 - 1000).

Aby nedocházelo ke konfliktu v cluster konfiguraci používá se hodnota `pkeyGenOffset` pro posun podle nodů. Např. hodnota `pkeyGenIncrement` je nastavena na 5 a `offset` na 0-5 pro jednotlivé uzly.

Při režimu `auto` clustra nelze použít `pkeyGenOffset`, proto se alokuje zadaný blok v transakci a pokud nastane `deadlock`, pokus se opakuje maximálně 5krát s exponenciálně rostoucím zpožděním od 50 ms (`50 * 2^attempt`) as náhodnou složkou (jitter).

## Licence

Pro některé knihovny může být nutné zakoupit dodatečné licence k jejich použití:

- `amchartLicense` - ​​licenční číslo pro knihovnu [amCharts](https://www.amcharts.com) pro zobrazení grafů, po nastavení licenčního klíče se nebude v grafu zobrazovat logo amCharts.
