# Základná konfigurácia

Najčastejšie používané [konfiguračné premenné](../../admin/setup/configuration/README.md).

## Logovanie

Na logovanie sa používa knižnica [Logback](http://logback.qos.ch/), ktorá umožňuje detailné nastavenie logovania pre jednotlivé java balíky. Používa sa [ConsoleAppender](https://logback.qos.ch/manual/appenders.html#ConsoleAppender), je ale možné nastaviť aj [FileAppender](https://logback.qos.ch/manual/appenders.html#FileAppender) alebo [RollingFileAppender](https://logback.qos.ch/manual/appenders.html#RollingFileAppender). Konfiguračný súbor je v `WEB-INF/classes/logback.xml`, avšak pre základné nastavenie je možné použiť nasledovné konfiguračné premenné:

- `logLevel` - základná úroveň logovania, môže mať hodnotu `debug` pre podrobné logovanie, alebo `normal` pre produkčné nasadenie.
- `logLevels` - zoznam java balíkov s úrovňou logovania (každý na novom riadku), napr:

```txt
sk.iway=DEBUG
sk.iway.iwcm=WARN
org.springframework=WARN
```

V prípade potreby je možné nastaviť/implementovať vlastný [Appender](https://logback.qos.ch/manual/appenders.html). Ten môže odosielať logy napríklad do externého systému na analýzu logov. Priamo `Logback` okrem iných poskytuje `Appender` pre [Syslog](https://logback.qos.ch/manual/appenders.html#SyslogAppender) alebo [SMTP](https://logback.qos.ch/manual/appenders.html#SMTPAppender). V prípade potreby je možné vytvoriť [vlastný Appender](https://logback.qos.ch/manual/appenders.html#WriteYourOwnAppender).

## HTTP/HTTPS proxy

Ak server pristupuje do internetu cez proxy, nastavte konfiguračné premenné `proxyHost` a `proxyPort`, prípadne `proxyUser` a `proxyPassword`. Pre samostatnú HTTPS proxy slúžia `proxyHostHttps` a `proxyPortHttps`; bez samostatného nastavenia sa použije HTTP proxy. Zmeny týchto nastavení aj výnimiek vyžadujú reštart aplikačného servera.

Premenná `proxyHostsException` určuje hosty, ku ktorým sa WebJET pripája priamo. Výnimky platia rovnako pre HTTP aj HTTPS. Položky oddeľujte čiarkou alebo znakom `|`, prípadne ich kombináciou. Medzery okolo položiek sa odstránia a prázdne položky sa ignorujú. Napríklad:

```text
localhost, *.firma.sk | 127.*
```

Porovnáva sa celý host bez rozlišovania veľkosti písmen; port, cesta a parametre URL zhodu neovplyvňujú. Zástupné vzory zodpovedajú [Java 17 `http.nonProxyHosts`](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/net/doc-files/net-properties.html#http.nonProxyHosts):

| Vzor | Pripojenie priamo |
| --- | --- |
| `api.firma.sk` | Len host `api.firma.sk`, aj pri zápise `API.FIRMA.SK`. |
| `*.firma.sk` | Subdomény, napr. `api.firma.sk`; nie `firma.sk` ani `api.firma.sk.evil.sk`. |
| `127.*` | Hosty začínajúce na `127.`, napr. `127.0.0.1`. |
| `*firma*` | Hosty obsahujúce `firma`. |
| `*` | Všetky platné hosty. |
| `[::1]` | IPv6 loopback adresa; IPv6 adresy zapisujte v hranatých zátvorkách. |

Zástupný význam má jedna hviezdička na začiatku a jedna na konci vzoru, prípadne samostatná `*`. Hviezdičky vo vnútri sú doslovné: `api*service.sk` sa nezhoduje s `api-service.sk`. Nejde o všeobecné regulárne výrazy; bodka, hranaté zátvorky, `+`, `?` a ostatné znaky sa vyhodnocujú doslovne.

WebJET nepridáva automatické výnimky pre `localhost` ani loopback adresy. Prázdny zoznam znamená, že WebJET selector smeruje aj tieto požiadavky cez nakonfigurovanú proxy. Neprázdny normalizovaný zoznam sa pri inicializácii zapíše aj do JVM property `http.nonProxyHosts` s oddeľovačom `|`. Prázdny zoznam existujúcu JVM hodnotu neprepíše. Klienti používajúci predvolený Java selector môžu navyše uplatniť jeho automatické loopback výnimky.

## Povolené domény pre presmerovania

V nastavení `allowedExternalHosts` môžete povoliť externé HTTP a HTTPS adresy pre návrat z aplikácií Otázky a odpovede, Anketa, klasické formuláre a zo stránky na vypnutie antispamovej ochrany. Pri prázdnom zozname sú povolené iba lokálne cesty. Zoznam platí aj pre sledované odkazy v hromadných e-mailoch pri zapnutom `replaceExternalLinks`.

Zadajte názvy domén bez protokolu a cesty. Nasledujúci príklad používa jednu doménu na riadok. Domény môžete oddeliť aj čiarkou.

```text
example.com
portal.example.net
```

Každá položka povoľuje uvedenú doménu aj jej subdomény. Prvá položka tak povolí aj `https://www.example.com/kontakt/`. Druhá povolí napríklad `help.portal.example.net`. Na presmerovanie na `shop.example.net` by ste potrebovali samostatnú položku.

## Odosielanie emailov

SMTP sa nastavuje konfiguračnými premennými WebJET CMS. Pri štarte je možné použiť aj parametre s prefixom `webjet.`, napríklad `-Dwebjet.smtpServer=smtp.example.com`. Priame JVM properties `mail.smtp.*` sa nepreberajú. Každé odoslanie používa vlastné nastavenia a mailovú session, aby sa aplikácie na spoločnom aplikačnom serveri navzájom neovplyvňovali.

Pre odosielanie emailov je potrebné nastaviť korektne SMTP server:

- `smtpServer` - adresa SMTP servera pre odosielanie emailov.
- `smtpUseSSL` - nastavením na `true` aktivujete použitie SSL.
- `smtpUseTLS` - `TLS` autentifikácia - ak je port 587, `smtpUseTLS` musí byť `true`.
- `smtpTLSVersion` - verzia `TLS` pre smtp spojenie.
- `smtpAuthMechanism` - autorizačný mechanizmus pre SMTP server (napr. `NTLM XOAUTH2`), ak je prázdne, použije sa predvolený mechanizmus knižnice JavaMail. Nastavuje hodnotu `mail.smtp.auth.mechanisms`. Pre vynútenie použitia `NTLM/v2` pred `BASIC` nastavte hodnotu na `NTLM`. Pre podporu `OAuth` nastavte hodnotu na `XOAUTH2`.
- `smtpUser` - prihlasovacie meno.
- `smtpPassword` - heslo.
- `smtpPort` - port pre pripojenie na SMTP server.
- `useSMTPServer` - vypnutie odosielania emailov (napr. pre uzly clustra, ktoré nemajú dostupný SMTP server).
- `sendMailSaveEmail` - ak je nastavené na `true`, systémové emaily aj emaily z [klasických a viackrokových formulárov](../../redactor/apps/form/README.md#možné-konfiguračné-premenné) sa namiesto odoslania cez SMTP ukladajú ako súbory `.eml`. Pri `useSMTPServer=false` má prednosť odložené odoslanie.
- `sendMailSaveEmailPath` - adresár pre uložené súbory `.eml`, predvolene `/WEB-INF/tmp/emails`; pre vývojové prostredie môžete použiť napríklad `/files/protected/emails`. Ak adresár chýba, vytvorí sa; ak sa doň nedá zapísať, odoslanie formulára sa nahlási ako neúspešné.
- `smtpConnectionTimeoutMillis` - počet milisekúnd pre čakanie na vytvorenie SMTP spojenia.
- `emailProtectionSenderEmail` - nastavte email adresu, ktorá sa použije ako email odosielateľa pre všetky emaily, ak SMTP nemá nastavený `OPEN RELAY`. Typická hodnota je `noreply@domena.sk`. Pri nastavení sa zadaná emailová adresa nastaví do každého emailu do hlavičky `FROM` a pôvodne nastavená hodnota z `FROM` sa nastaví do `REPLY-TO`.

Pre hromadný email je možné ešte nastaviť:

- `dmailWaitTimeout` - rýchlosť odosielania emailov z hromadného emailu v milisekundách. Štandardne nastavené na 5000, čo znamená že sa email odošle raz za 5 sekúnd. Ak hodnotu znížite tak pri odosielaní emailov bude viac zaťažený web server a SMTP server. Hodnota sa prejaví až po reštarte servera.
- `dmailBadEmailSmtpReplyStatuses` - zoznam čiarkou oddelených výrazov vrátených zo SMTP servera pre ktoré sa email nebude znova pokúšať odoslať.

Pre rôzne systémové notifikácie je možné nastaviť meno a email odosielateľa:

- `defaultSenderName` - meno odosielateľa - napríklad meno firmy
- `defaultSenderEmail` - email adresa odosielateľa - napríklad `no-reply@company-name.com`

konfiguračnú hodnotu je možné nastaviť špeciálne pre moduly pomocou prefixu, ako napríklad `reservationDefaultSenderEmail`. Ak takáto hodnota existuje použije sa prioritne pred hodnotou `defaultSenderEmail`. Je možné použiť nasledovné prefixy:

- `dmail` - odosielateľ nového hromadného emailu.
- `formmail` - odosielateľ notifikácie pre návštevníka, ktorý vyplnil formulár.
- `reservation` - odosielateľ schválenia/zamietnutia rezervácie.
- `passwordReset` - odosielateľ emailu pre zmenu hesla používateľa.

### Nastavenie Amazon SES

Pre hromadný email odporúčame použiť službu [Amazon Simple Email Services/SES](https://aws.amazon.com/ses/) pre lepšie doručovanie emailov. Pôvodne WebJET CMS používal API prístup, ktorý sa aktivoval nastavením konf. premennej `useAmazonSES` na hodnotu `true`, aktuálne už je ale používaný [štandardný SMTP protokol](https://docs.aws.amazon.com/ses/latest/dg/send-email-smtp.html) v službe Amazon SES:

- Vyberte [adresu SMTP servera](https://docs.aws.amazon.com/general/latest/gr/ses.html) pre váš región a nastavte ju do konf. premennej `smtpServer`, napr. `email-smtp.eu-west-1.amazonaws.com`. Tabuľky sú na stránke rolovateľné, vidno najskôr len US región, nebojte sa tabuľku rolovať.
- Vytvorte [prihlasovacie údaje](https://docs.aws.amazon.com/ses/latest/dg/smtp-credentials.html) na SMTP server a nastavte ich do konf. premenných `smtpUser` a `smtpPassword`, pre heslo zvoľte možnosť Šifrovať.
- Na stránke [Amazon SES](https://console.aws.amazon.com/ses/) v sekcii `SMTP settings` je pre zvolený región vidno aj jednotlivé porty, cez ktoré komunikuje, typicky je potrebné na `firewall` povoliť komunikáciu na port 587.
- Pre nový projekt po otestovaní požiadajte o navýšenie limitov odosielania emailov, štandardne sú nastavené nízko.
- Nastavte konf. premennú `smtpUseTLS` na `true`.
- V [Amazon SES](https://console.aws.amazon.com/ses/) v sekcii `Identities` je potrebné verifikovať identitu domény a nastaviť `DKIM` kľúče.
- Zmažte konf. premennú `useAmazonSES` ak ju máte nastavenú (pri starších projektoch kde sa pôvodne používal API prístup).
- Reštartnite aplikačný server.
- Vyskúšajte odoslať email, overte v hlavičkách emailu, že bol skutočne odoslaný cez službu Amazon SES.

Odosielanie cez Amazon SES nastaví `DKIM` hlavičky a zabezpečí vyššiu doručiteľnosť emailov.

## Cluster

V prípade cluster inštalácie WebJET potrebuje vedieť, že je prevádzkovaný v clustri a ma synchronizovať interné cache pamäte.

Vie bežať v móde `auto`, kedy nepotrebuje zoznam uzlov, alebo v režime, kedy ich ma presne vymenované.

### Režim auto

Najjednoduchšie je bežať v režime auto, konf. premennú `clusterNames` nastavte na hodnotu `auto` a reštartnite server. V takomto prípade sa ako meno uzla/`nodu` použije prvá nájdená hodnota z:

- ENV premenná `HOSTNAME` servera
- hodnota volania `InetAddress.getLocalHost().getHostName()` - doménové meno počítača
- hodnota volania `InetAddress.getLocalHost().getHostAddress()` - IP adresa počítača
- hodnota `"auto-"+Tools.getNow()`

WebJET CMS použije prvých 16 znakov. Ak sa názvy podov v Kubernetes líšia až na konci, nastavte `clusterHostnameTrimFromEnd=true`. Použije sa posledných 16 znakov.

Skontrolujte, či má každý uzol aj po skrátení **jedinečné meno**. Pri `luceneIndexDir=auto` a nastavenom globálnom `cloudStaticFilesDir` určuje toto meno aj [adresár indexu Lucene](../../redactor/apps/search/README.md#úložisko-indexu-lucene). Ak sa pri [výmene podu v Kubernetes](../../redactor/apps/search/README.md#výmena-podov-v-kubernetes) zmení meno uzla, v novom adresári treba index vytvoriť alebo doň preniesť pôvodný index. Adresáre zaniknutých uzlov na trvalom úložisku pravidelne kontrolujte a čistite.

Pri obnove konfigurácie alebo cache nájdete odosielateľa v stĺpci `node_source` tabuľky `cluster_refresher` vo formáte `menoUzla:UUID`. Meno odosielateľa obsahuje najviac prvých 16 znakov hodnoty `clusterMyNodeName`. Na doručenie adresného oznámenia sa v stĺpci `node_name` používa celé meno príjemcu. Každá inštancia WebJETu dostane pri štarte vlastné UUID. Vďaka tomu preskočí vlastné oznámenie a prevezme zmenu aj od iného uzla s rovnakým menom. Staršie oznámenia bez UUID spracujú všetky príslušné uzly.

Konfiguračná premenná `clusterAutoRandomDelay` nastavuje maximálny čas náhodného oneskorenia v milisekundách pridaný v režime `clusterNames=auto` pri štarte `ClusterRefresher`, `Sender` a pred spustením `CRON` úloh. Pomáha rozložiť štart úloh medzi uzly clustra a znížiť riziko databázového `deadlock`. Hodnota `0` oneskorenie úplne vypne.

### Presný zoznam uzlov

Ak mate stabilnú konfiguráciu bežiacich uzlov/`nodes` nastavte konf. premennú:

- `clusterNames=node1,node2,node3` - čiarkou oddelený zoznam nodov od 1 po N

Jednotlivým uzlom potrebujete externe definovať `ID` uzla, nemôžete to spraviť cez Nastavenia->Konfigurácia, pretože by všetky uzly mali rovnaký názov.

Hodnotu odporúčame nastaviť cez parameter `-DwebjetNodeId=1`, prípadne iným spôsobom cez [externú konfiguráciu](../external-configuration.md).

### Ďalšie konf. premenné

- `clusterRefreshTimeout` - interval synchronizácie uzlov v ms, predvolene `5000ms`. Pre produkciu zvyčajne postačuje hodnota 60000 (1 minúta) pre zníženie zaťaženia.
- `clusterMyNodeType` - typ uzla - `full` = administrácia aj prezentačná časť, `public`=iba prezentačná časť bez administrácie.
- `senderRunOnNode` - ak je nastavené na inú ako prázdnu hodnotu obsahuje zoznam nodov clustra na ktorých sa spúšťa odosielanie hromadných emailov (napr. node1 alebo node1,node2). Odporúčame odosielanie spúšťať len na administračnom uzle.

## Generátor primárnych kľúčov

Pre niektoré časti sa historicky používa generátor primárnych kľúčov, možné je nastaviť nasledovné hodnoty:

- `pkeyGenIncrement` - hodnota o ktorú sa zvyšuje.
- `pkeyGenOffset` - hodnota posunu pre cluster.
- `pkeyGenBlockSize` - veľkosť výberu bloku pre generátor primárnych kľúčov. Štandardne nastavené na hodnotu 10, pre server s vysokou záťažou odporúčame nastaviť na vyššiu hodnotu (100 - 1000).

Aby nedochádzalo ku konfliktu v cluster konfigurácii používa sa hodnota `pkeyGenOffset` pre posun podľa nodov. Napr. hodnota `pkeyGenIncrement` je nastavená na 5 a `offset` na 0-5 pre jednotlivé uzly.

Pri režime `auto` clustra nie je možné použiť `pkeyGenOffset`, preto sa alokuje zadaný blok v transakcii a ak nastane `deadlock`, pokus sa opakuje maximálne 5-krát s exponenciálne rastúcim oneskorením od 50 ms (`50 * 2^attempt`) a s náhodnou zložkou (jitter).

## Licencie

Pre niektoré knižnice môže byť potrebné zakúpiť dodatočné licencie na ich použitie:

- `amchartLicense` - licenčné číslo pre knižnicu [amCharts](https://www.amcharts.com) pre zobrazenie grafov, po nastavení licenčného kľúča sa nebude v grafe zobrazovať logo amCharts.
