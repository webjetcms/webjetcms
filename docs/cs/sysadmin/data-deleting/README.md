# Čištění databáze

Aplikace **Čištění databáze** vám umožňuje odstranit nepotřebná data z databáze, čímž můžete zvýšit výkon serveru a uvolnit místo na disku.
Tento nástroj naleznete v sekci **Nastavení** pod položkou **Čištění databáze**.

## Cache objekty

Zobrazuje seznam objektů uložených v aplikační cache paměti a umožňuje jejich jednotlivé vymazání, čímž můžete snížit spotřebu paměti, nebo vyvolat obnovení dat v cache paměti serveru. Klepnutím na název lze pro vybrané datové typy zobrazit obsah záznamu. Pro práci se používá objekt [Cache](../../../../src/main/java/sk/iway/iwcm/Cache.java)

![](cache-objects.png)

## Databázové záznamy

Mazání dat z vybraných databázových tabulek, mazání je možné z následujících skupin:

- **Statistika**: Odstraňuje statistická data. Smazání starších dat může významně zlepšit výkon serveru, ztratíte ale informace o návštěvnosti webu za zvolené období.
- **E-maily**: Umožňuje odstranit odeslané e-maily z aplikace Hromadný e-mail a emaily odeslané s časovým zpožděním (případně emaily odeslané v rámci více uzlového clusteru).
- **Historie stránek** – období se vztahuje k datu vytvoření verze. Čištění trvale odstraní starší publikované verze, **pracovní verze** i verze se zrušeným plánem publikování.
  - Při výpočtu počtu i při mazání se vynechají aktuálně publikované verze, naplánované verze a verze čekající na schválení.
  - Naplánovaná verze zůstává chráněná i po termínu, dokud čeká na publikování. Pokud chcete plán zrušit, smažte konkrétní verzi na kartě [Historie](../../redactor/webpages/history.md) v editoru stránky.
- **Monitorování serveru**: Odstraňuje zaznamenaná data z monitorování serveru, jako jsou výkonnostní metriky a logy.
- **Audit**: Maže záznamy auditu, které monitorují aktivity uživatelů a systémové události, smazat lze pouze vybrané typy záznamů.
- **Koš webových stránek**: Umožňuje trvale odstranit Webové stránky v koši a Složky webových stránek v koši nacházející se v Koši. Mazání je trvalé a odstraněné položky již nebude možné z Koše obnovit. Automatické mazání lze nastavit také v aplikaci [GDPR / Mazání dat](../../redactor/apps/gdpr/data-deleting.md).
  - Položka **Webové stránky v koši** maže stránky v koši, které byly vytvořeny ve zvoleném období.
  - Položka **Složky webových stránek v koši** maže:
    - staré složky v koši, které byly vytvořeny ve zvoleném období včetně podsložek a stránek v nich
    - složky v koši, které jsou prázdné, nebo ty, které zůstanou prázdné po smazání starých stránek a složek v nich

Při každém smazání se provádí i optimalizace dané databázové tabulky, aby se fyzicky uvolnilo místo na disku a optimalizovalo se pořadí záznamů v databázové tabulce.

![](database-delete.png)

## Persistent cache objekty

V této části můžete prohlížet a mazat textová data uložená v Persistent Cache. Data zůstávají v databázi i po restartu serveru. Aplikace je může načítat z externí URL metodou `downloadUrl(String url, int cacheInMinutes)`. [PersistentCacheDB](../../../../src/main/java/sk/iway/iwcm/system/cache/PersistentCacheDB.java)

Při prvním volání pro URL bez záznamu v cache metoda stáhne obsah ve stejném vláknu. Volající aplikace tak čeká na odpověď externí služby. Při dalších voláních může použít uložený text i po uplynutí intervalu `cacheInMinutes`. O obnovu na pozadí se stará naplánovaná úloha `sk.iway.iwcm.system.cache.PersistentCacheDB`, která při svém běhu aktualizuje záznamy s uplynulým termínem obnovy. Její rozvrh a uzel spuštění naleznete v [automatizovaných úlohách](../../admin/settings/cronjob/README.md).

![](persistent-cache-objects.png)
