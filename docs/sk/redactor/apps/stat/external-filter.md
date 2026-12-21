# Externý filter

Externý filter je špeciálny druh filtra, ktorý využívajú sekcie **Štatistika** a **SEO**. Údaje je možné v hornej časti pod nadpisom stránky filtrovať podľa nižšie uvedených možností. Tento filter pracuje inak, ako v ostatných datatabuľkách. V hornej časti pri nadpise je hlavný filter, ktorý filtruje načítanie dát zo servera. Následne v datatabuľkách je možné filtrovať v zobrazených dátach podľa ďalších stĺpcov, filtrovanie sa ale už deje len nad dátami načítanými podľa hlavného filtra.

![](ext-filter-1.png)

V prípade, že externý filter obsahuje filtrovanie podľa stĺpca, ktorý je aj v datatabuľke, filtrovanie nad týmto stĺpcom je automaticky znemožnené. Dôvod je aby sa zabránilo viacnásobnému filtrovaniu pre ten istý parameter.

Takýto prípad môžete vidieť na nasledujúcom obrázku, kde externý filter obsahuje filtrovanie podľa dátumu a to isté filtrovanie v datatabuľke je znemožnené.

![](ext-filter-2.png)

> Zvolené obdobie si prehliadač pamätá aj po zatvorení. Keď prejdete na inú kartu v sekcii **Štatistika** alebo **SEO**, použije sa tam rovnaký rozsah dátumov. Ostatné nastavenia hlavného filtra, napríklad vybraný priečinok, sa prenášajú v rámci relácie.

## Filter dátumu

Filter dátumu umožňuje nastaviť rozsah dátumov pre zobrazenie dát (napr. návštevnosti u Štatistiky). Kliknutím na krížik pri štítku **Dátum** nad tabuľkou vymažete obe hranice rozsahu. Údaje sa znova načítajú za predvolené obdobie.

Ak nevyberiete dátumy, v sekciách **Štatistika** a **SEO** sa zobrazia údaje za posledný mesiac až do dneška. Pri zoskupení návštevnosti podľa mesiacov je predvolené obdobie šesť mesiacov.

- Ak vyplníte iba **Od**, uvidíte údaje od zvoleného dátumu do dneška.
- Ak vyplníte iba **Do**, predvolené obdobie sa končí zvoleným dátumom.

![](stats-extFilter.png)

## Zobraziť z priečinka

Môžete filtrovať dáta len pre určitý priečinok, napr. pri jazykových mutáciách, alebo produktových mikro stránkach. Predstaviť si pod tým môžeme návštevnosť u štatistiky. Možnosť **Všetky (zo všetkých domén)** je prednastavená hodnota a zobrazí dáta bez ohľadu na priečinok a doménu, čo v prípade Štatistiky reprezentuje **kompletnú návštevnosť**.

![](stats-domainSelect.png)

Ak prihlásený používateľ má limitované práva na priečinky sa nezobrazí **kompletná návštevnosť**, ale sa nastaví prvý priečinok, na ktorý má používateľ udelené právo.

![](stats-groupSelect.png)

Priečinky, na ktoré používateľ nemá právo sa zobrazia s ikonou ![](groupNonActiveIcon.png ":no-zoom"), takýto priečinok nie je možné zvoliť. Priečinok ale môže obsahovať pod priečinok na ktorý používateľ právo má a bude ho samozrejme vedieť zvoliť.

![](groupSelect_noAllRights.png)

V situácií ak chcete používateľovi umožniť zobraziť **kompletnú návštevnosť** štatistiky, ale chcete ponechať obmedzenie práv, využite prístupové právo **Zobraziť štatistiku pre všetky priečinky**. Používatelia s týmto právom budú schopný vidieť **kompletnú návštevnosť** v sekcia štatistiky aj napriek obmedzeným právam k priečinkom. Toto právo ovplyvní iba výber priečinka v sekcií štatistika.

## Filter web stránok

Filtrovanie web stránok (napr. v sekcii Vyhľadávače) umožňuje vybrať konkrétnu web stránku zo zvoleného priečinka. Ak žiaden priečinok nie je zvolený (filtrovanie priečinka ma zvolenú hodnotu **Všetky (zo všetkých domén)**), nie je zobrazená žiadna web stránka k výberu.

Prednastavená možnosť je **Všetky web stránky** a zobrazí dáta všetkých web stránok, ktoré vyhovujú ostatným parametrom.

![](ext-filter-webPageSelect.png)

## Filter vyhľadávača

Filter na základe vybraného vyhľadávača.

**Štatistika**

V tejto sekcií je filtrovanie využité napr. k odfiltrovaniu vyhľadaných výrazov iba pre konkrétny vyhľadávač, čo umožňuje overiť, ktorý vyhľadávač sa použil najviac k prístupu na náš web.

**SEO**

V tejto sekcií je filtrovanie využité napr. na špecifikovanie vyhľadávača k overeniu najviac vyhľadávaných kľúčových slov.

Ponúkané vyhľadávače k filtrovaniu sú závislé od zvoleného časového rozsahu, zvoleného priečinka a filtrovanej web stránky.

Prednastavená možnosť je **Všetky vyhľadávače** a zobrazí dáta všetkých vyhľadávačov.

![](ext-filter-searchEngineSelect.png)

## Prepínač odfiltrovať botov

Ak nechcete v štatistike zobrazovať údaje od botov (vyhľadávacie roboty, spam boty) môžete ich v zobrazení odfiltrovať. Pre určenie záťaže na server je potrebné rátať aj s botmi, ale pre marketingové účely je vhodné ich filtrovať.

![](stats-filterBotsOut.png)