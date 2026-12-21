# Čistenie databázy

Aplikácia **Čistenie databázy** vám umožňuje odstrániť nepotrebné dáta z databázy, čím môžete zvýšiť výkon servera a uvoľniť miesto na disku.
Tento nástroj nájdete v sekcii **Nastavenia** pod položkou **Čistenie databázy**.

## Cache objekty

Zobrazuje zoznam objektov uložených v aplikačnej cache pamäti a umožňuje ich jednotlivé vymazanie, čím môžete znížiť spotrebu pamäte, alebo vyvolať obnovenie dát v cache pamäti servera. Kliknutím na názov je možné pre vybrané dátové typy zobraziť obsah záznamu. Pre prácu sa používa objekt [Cache](../../../../src/main/java/sk/iway/iwcm/Cache.java)

![](cache-objects.png)

## Databázové záznamy

Mazanie dát z vybraných databázových tabuliek, mazanie je možné z nasledovných skupín:

- **Štatistika**: Odstraňuje štatistické dáta. Zmazanie starších dát môže významne zlepšiť výkon servera, stratíte ale informácie o návštevnosti webu za zvolené obdobie.
- **E-maily**: Umožňuje odstrániť odoslané e-maily z aplikácie Hromadný e-mail a emaily odoslané s časovým oneskorením (prípadne emaily odoslané vrámci viac uzlového clustra).
- **História stránok**: Maže zaznamenané historické verzie webových stránok, tie sa ukladajú pri každom publikovaní web stránky. Sú zobrazené v karte História pri editácii web stránky. Zmazanie neovplyvní aktuálne zobrazené stránky, zmažú sa historické verzie.
- **Monitorovanie servera**: Odstraňuje zaznamenané údaje z monitorovania servera, ako sú výkonnostné metriky a logy.
- **Audit**: Maže záznamy auditu, ktoré monitorujú aktivity používateľov a systémové udalosti, zmazať je možné len vybrané typy záznamov.
- **Kôš webových stránok**: Umožňuje trvalo odstrániť Webové stránky v koši a Priečinky webových stránok v koši nachádzajúce sa v Koši. Mazanie je trvalé a odstránené položky už nebude možné z Koša obnoviť. Automatické mazanie je možné nastaviť aj v aplikácii [GDPR / Mazanie dát](../../redactor/apps/gdpr/data-deleting.md).
  - Položka **Webové stránky v koši** zmaže stránky vytvorené vo zvolenom období. Ich súbory ponechá.
  - Položka **Priečinky webových stránok v koši** maže:
    - staré priečinky v koši, ktoré boli vytvorené v zvolenom období vrátane podpriečinkov a stránok v nich
    - priečinky v koši, ktoré sú prázdne, alebo tie, ktoré ostanú prázdne po zmazaní starých stránok a priečinkov v nich

!> Ak ručne zmažete celý priečinok a `editorDeleteUnusedPageFilesDefault` má predvolenú hodnotu `true`, WebJET bez ďalšieho potvrdenia zmaže aj [nepoužívané súbory stránok](../../redactor/webpages/README.md#zmazanie-súborov-stránky) v ňom a jeho podpriečinkoch. Potrebujete právo mazať priečinky, prístup k správe súborov a právo na zápis do príslušných priečinkov. Pri hodnote `false` zostanú súbory zachované.

Pri každom zmazaní sa vykonáva aj optimalizácia danej databázovej tabuľky, aby sa fyzicky uvoľnilo miesto na disku a optimalizovalo sa poradie záznamov v databázovej tabuľke.

![](database-delete.png)

## Persistent cache objekty

V tejto časti môžete prezerať a mazať textové údaje uložené v Persistent Cache. Údaje zostávajú v databáze aj po reštarte servera. Aplikácia ich môže načítať z externej URL metódou `downloadUrl(String url, int cacheInMinutes)`. [PersistentCacheDB](../../../../src/main/java/sk/iway/iwcm/system/cache/PersistentCacheDB.java)

Pri prvom volaní pre URL bez záznamu v cache metóda stiahne obsah v tom istom vlákne. Volajúca aplikácia tak čaká na odpoveď externej služby. Pri ďalších volaniach môže použiť uložený text aj po uplynutí intervalu `cacheInMinutes`. O obnovu na pozadí sa stará naplánovaná úloha `sk.iway.iwcm.system.cache.PersistentCacheDB`, ktorá pri svojom behu aktualizuje záznamy s uplynutým termínom obnovy. Jej rozvrh a uzol spustenia nájdete v [automatizovaných úlohách](../../admin/settings/cronjob/README.md).

![](persistent-cache-objects.png)
