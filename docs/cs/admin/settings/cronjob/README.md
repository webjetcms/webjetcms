# Automatizované úkoly

V části **Nastavení → Automatizované úlohy** můžete naplánovat vestavěnou úlohu WebJET CMS i vlastní dávkovou operaci zákaznického projektu. Plánovač spustí úlohu na serveru v určeném čase, aniž by uživatel musel mít otevřenou stránku.

![](dataTable.png)

V okně editoru záznamu lze nastavit:

- **Název úkolu** - Zadejte název úlohy, který bude popisovat, co úkol dělá (váš vlastní název).
- **Role** - zadejte úplný název Java třídy včetně balíku. Plánovač zavolá její metodu `public static void main(String[] args)`. Vlastní třídu nasaďte jako součást aplikace na uzly, na kterých má běžet. Příkladem vestavěné úlohy je [cs.iway.iwcm.system.cron.DownloadURL](../../../../../src/main/java/sk/iway/iwcm/system/cron/DownloadURL.java).
- **Parametry úlohy** - parametry prodané pro zadanou úlohu oddělené znakem `|`. V případě úlohy `DownloadURL` jsou parametry:
  - `URL-adresa|[fromEmail]|[toEmail]|[subject]`
  - Povinný parametr **URL-adresa** musí být kompletní adresa včetně `http://`.
  - Nepovinné parametry `fromEmail,toEmail,subject` umožňují po stažení stránky její zaslání na zadaný email (pro kontrolu).
- **Rok, den v měsíci, den v týdnu, měsíc, hodina, minuta, sekunda** - časový interval, kdy se má zadaný úkol provést. Možné hodnoty jsou například:
  - `*` - ​​provede se vždy.
  - `*/10` - ​​každých 10 (nebo jiné zadané číslo).
  - `20` - ​​má-li daný typ hodnotu 20.
  - `3-5` - ​​3., 4. a 5. časovou jednotku. Počítá se od nuly, takže každá vteřina se dá zapsat jako rozpětí 0-59.
  - Pokud například. chcete událost spouštět každých 10 minut, zadáte všude znak `*` a do pole **Minuty** zadáte `*/10`.
- **Spouštění po startu** - Určuje, zda se má úloha spustit automaticky po startu WebJET (např. pro aktualizaci údajů).
- **Povoleno** - Určuje, zda je úloha aktuálně povolena nebo zakázána. Je-li povolena, bude se provádět podle zadaného časového harmonogramu. Pokud je zakázána, nebude se spouštět vůbec.
- **Auditováno** - Určuje, zda jsou záznamy o provedení úlohy zaznamenávány v auditu. Tato možnost je užitečná pro sledování a kontrolu provádění úkolů.
- **Běží na uzlu** - Určuje, na kterém uzlu nebo serveru se má úloha provádět, pokud pracujete v prostředí s více uzly clusteru. Hodnota `all` spustí úlohu na všech uzlech, `all-admin` pouze na uzlech v plné konfiguraci a `all-public` pouze na uzlech typu veřejný uzel (bez administrace).

![](editor.png)

## Manuální spuštění

Po označení jedné nebo více úloh je můžete ručně spustit pomocí tlačítek v nástrojové liště:

- tlačítko přehrávání spustí úlohu na aktuálním uzlu,
- tlačítko serveru spustí úlohu podle hodnoty **Běží na uzlu**. Hodnota `all` ji spustí na všech uzlech, `all-admin` na administračních uzlech, `all-public` na veřejných uzlech a konkrétní název pouze na zadaném uzlu.

Požadavek na vzdálené spuštění se přenáší přes cluster a provede se nejpozději při další kontrole nastavené konfigurační proměnnou `clusterRefreshTimeout`. Mimo cluster režimu se úloha spustí lokálně.

Změny pro časování úloh se aplikují okamžitě, ale již odstartované úlohy zůstanou běžet dokud neskončí.

### Slučování historických kliknutí

V části **Nastavení → Automatizované úlohy** přidejte úlohu s třídou `sk.iway.iwcm.stat.heat_map.HeatMapAggregationCronJob`. Pokud chcete zpracovat pouze říjen 2025, do pole **Parametry úlohy** zadejte `year=2025|month=10` (případně `2025_10` nebo `2025|10`). Uložte úlohu, označte ji v seznamu a spusťte ji tlačítkem přehrávání na aktuálním uzlu.

Bez parametrů úloha vybere všechny ukončené měsíce. Plánovač takto zpracuje i pole obsahující pouze mezery nebo oddělovače `|`. Úloha zpracuje měsíc nejdříve 24 hodin po jeho skončení, aby prohlížeče stihly odeslat poslední kliknutí. Pro pravidelné zpracování nastavte den v měsíci na `3`, hodinu na `2`, minutu a sekundu na `0` a ostatní časová pole na `*`.

Úloha sečte kliknutí ze stejného dne, domény a stránky v jedné buňce mapy. Velikost buňky určuje konfigurační proměnná `statHeatMapCellSize`: výchozí hodnota `5` znamená 5 × 5 CSS pixely, `4` znamená 4 × 4 a `10` znamená 10 × 10. Platné hodnoty jsou 1 až 1024; při neplatné hodnotě se použije 4. Stejnou velikost používá i vykreslování mapy. Změna se použije při dalším spuštění úlohy a načtení mapy bez restartu serveru. Již spuštěná úloha dokončí zpracování s původní velikostí.

Úloha zachová členění podle režimu souřadnic, šířky rozložení a skutečné šířky okna. Počet řádků v databázi se tím sníží a mapa nadále zobrazuje všechna započítaná kliknutí. Větší buňka umožní sloučit více řádků, ale sníží přesnost polohy. Zmenšení buňky neobnoví souřadnice již sloučených kliknutí. Výsledek pro každou zpracovanou tabulku najdete v protokolu serveru.

Při aktualizaci WebJET se existující měsíční tabulky kliknutí v MySQL/MariaDB s úložištěm MyISAM převedou na InnoDB. Slučování tak může používat transakce i u starších tabulek. Úloha podporu transakcí předem nekontroluje; případnou databázovou chybu zapíše do protokolu serveru.

Pokud používáte `statTableCreateProcedureName`, upravte vlastní proceduru tak, aby v nových měsíčních tabulkách vytvořila sloupec `count` s výchozí hodnotou jedna. Pro rychlé vyhledávání řádků při slučování přidejte index na `stat_click_id`. Pokud je `stat_click_id` primárním klíčem nebo prvním sloupcem indexu bez filtru, další index není potřeba. Podívejte se na [příklad procedury pro Oracle](../../../install/config/ro-user.md#oracle).

## Standardní úkoly

[cs.iway.iwcm.system.cron.Echo](../../../../../src/main/java/sk/iway/iwcm/system/cron/Echo.java) - Diagnostická úloha - svůj první parametr vypíše do konzole.

**Parametry:**

1. Text, který chcete vypsat.

[cs.iway.iwcm.system.cron.DownloadURL](../../../../../src/main/java/sk/iway/iwcm/system/cron/DownloadURL.java) - Stáhne zadané URL a pošle jej na email.

**Parametry:**

1. URL, včetně `http://` předpony, například. `https://www.interway.sk/`.
2. Email odesílatele.
3. Přijímatel (možná i více oddělených čárkou).
4. Předmět zprávy.

[cs.iway.iwcm.system.cron.SqlBatchRunner](../../../../../src/main/java/sk/iway/iwcm/system/cron/SqlBatchRunner.java) - Spustí SQL příkazy zadané jako parametry.

**Parametry:**

SQL příkazy, oddělené znakem `|`.

[cs.iway.iwcm.filebrowser.UnusedFilesCleaner](../../../../../src/main/java/sk/iway/iwcm/filebrowser/UnusedFilesCleaner.java) - Přezkum zadaný adresář (souborový), zda neobsahuje zruší publikování takových souborů. Takové nepoužité soubory by se totiž mohly zobrazovat ve výsledcích vyhledávání. Automatické pročišťování má význam pouze při automatickém indexování, které se zapíná konfigurační proměnnou `fileIndexerIndexAllFiles`.

**Parametry:**

1. Adresář pro skenování, např.: `/files`.
2. Email, na který se pošle oznámení o zrušených souborech.
3. `true/false` hodnota. Je-li nastavena hodnota `true`, stránkám se zruší publikování. Pokud `false`, zašle se pouze oznámení.

[cs.iway.iwcm.doc.GroupPublisher](../../../../../src/main/java/sk/iway/iwcm/doc/GroupPublisher.java) - Publikuje naplánované změny ve složkách webových stránek.

**Parametry:**

- Nemá.

[cs.iway.iwcm.calendar.CalendarDB](../../../../../src/main/java/sk/iway/iwcm/calendar/CalendarDB.java) - Posílá oznámení na email o blížících se událostech v kalendáři událostí.

**Parametry:**

- Nemá.

[cs.iway.iwcm.components.seo.SeoManager](../../../../../src/main/java/sk/iway/iwcm/components/seo/SeoManager.java) - Zjišťuje pořadí stránky ve vyhledávačích podle klíčových slov.

**Parametry:**

- Nemá.

[cs.iway.iwcm.system.monitoring.MonitoringManager](../../../../../src/main/java/sk/iway/iwcm/system/monitoring/MonitoringManager.java) - Ukládá data pro monitorování serveru.

**Parametry:**

- Nemá.

[cs.iway.iwcm.stat.StatWriteBuffer](../../../../../src/main/java/sk/iway/iwcm/stat/StatWriteBuffer.java) - Údaje o statistikách návštěvnosti web stránky se sbírají do paměti. Při spuštění této třídy se paměť vyčistí a zapíše se do databáze.

**Parametry:**

- Nemá.

[cs.iway.iwcm.stat.heat_map.HeatMapCleaner](../../../../../src/main/java/sk/iway/iwcm/stat/heat_map/HeatMapCleaner.java) - Maže generované obrázky teplotních map kliknutí ve statistice.

**Parametry:**

- Nemá.

[cs.iway.iwcm.system.ConfPreparedPublisher](../../../../../src/main/java/sk/iway/iwcm/system/ConfPreparedPublisher.java) - Publikuje naplánované změny v konfiguračních proměnných.

**Parametry:**

- Nemá.

[cs.iway.iwcm.components.file_archiv.FileArchivatorInsertLater](../../../../../src/main/java/sk/iway/iwcm/components/file_archiv/FileArchivatorInsertLater.java) - Publikuje naplánované změny.

**Parametry:**

- Nemá.

[cs.iway.iwcm.components.ai.rest.AiTokenUsageReset](../../../../../src/main/java/sk/iway/iwcm/components/ai/rest/AiTokenUsageReset.java) - Vynuluje počítadlo použitých tokenů ve všech počítamenech použitých tokenů. Nastavené limity a historické statistiky zachová. Aktualizace přidá denní reset o půlnoci na administrátorských nodech. Časování můžete změnit podle [nastavení limitů AI asistentů](../../../redactor/ai/settings/README.md#automatické-vynulování-tokenů).

**Parametry:**

- Nemá.
