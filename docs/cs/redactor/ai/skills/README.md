# Dovednosti

Má-li několik asistentů používat stejný postup, vytvořte jej jednou v **AI nástroje → Dovednosti**. Změna uložené dovednosti se projeví u všech asistentů ve stejné doméně, kteří na ni odkazují.

Hotové dovednosti můžete [importovat nebo aktualizovat z GitHubu](../github/README.md).

![Seznam dovedností s tlačítkem pro import z GitHubu](skills-datatable.png)

## Vytvoření a přiřazení dovednosti

1. V seznamu **Dovednosti** klikněte na **Přidat**.
2. Na kartě **Základní** zadejte jedinečný název, například `Tvorba pracovní verze`. Do pole **Popis** napište, kdy má asistent dovednost použít. Máte k dispozici 512 znaků. Například „Použijte, když chce redaktor připravit změny stránky bez zveřejnění.“
3. Na kartě **Instrukce** popište, kdy postup použít, na co se uživatele zeptat a co provést. Nástroje vložte z panelu **Odkazy na nástroje**.
4. Dovednost uložte. V seznamu **Asistenti** otevřete požadovaného asistenta a přejděte na kartu [Instrukce](../settings/README.md#karta-instrukce).
5. V panelu **Odkazy** vyberte **Dovednosti**, vyhledejte název a klikněte na řádek. Do textu se vloží například `@skill(Tvorba pracovní verze)`.
6. Uložte asistenta a ověřte postup v [novém chatu](../chat/README.md#volání-nástrojů).

V textu dovednosti můžete odkazovat na [nástroje](../tools/README.md) a skupiny. Odkazy na skupiny mají světle žluté pozadí. Barva nástroje odpovídá štítku jeho HTTP metody (zelená pro `GET`, modrá pro `POST`, červená pro `DELETE`). Další dovednosti přiřazujte přímo asistentovi.

![Instrukce dovednosti s otevřeným panelem odkazů na nástroje](skill-instructions.png)

Při vytváření nebo úpravě dovednosti se na kartě **Instrukce** automaticky otevře panel **Odkazy na nástroje**. Ikonou bočního panelu <i class="ti ti-layout-sidebar-right" aria-hidden="true"></i> vpravo nad instrukcemi jej skryjete nebo znovu otevřete. Klikněte do pole **Vyhledat skupinu** a vyberte ze seznamu, případně napište část názvu. Nástroje skupiny můžete filtrovat podle HTTP metody, například `GET` v **Konfiguraci**. Vymazáním názvu zobrazíte nástroje zvolené metody ze všech skupin.

Kliknutím na řádek vložíte na místo kurzoru odkaz na nástroj, například `@tool(configuration_get_autocomplete_detail)`. Tlačítko **Vložit skupinu** v hlavičce vloží odkaz na celou vybranou skupinu, například `@group(configuration)`, i při zapnutém filtru metody.

Při kontrole jedinečnosti názvu v doméně, importu i načítání dovednosti se nerozlišuje velikost písmen. Odkazy `@skill(PageBuilder_1.0)` a `@skill(pagebuilder_1.0)` proto načtou stejnou dovednost. Pokud název změníte jinak než velikostí písmen, upravte také odkazy v instrukcích asistentů.

Asistent dostane stručný seznam přiřazených dovedností s názvem, popisem a verzí. Chybí-li popis, zobrazí se prvních 160 znaků instrukcí. Úplné instrukce si vyžádá až podle potřeby. Nástroj `ai_tools_load_skill` se zpřístupní automaticky, stačí vložit odkaz `@skill(...)`.

V pokračujícím chatu může asistent znovu použít načtenou dovednost z kontextu. Změna instrukcí změní její verzi a před dalším použitím má načíst aktuální text. Samostatný požadavek bez historie potřebuje dovednost načíst znovu. Na odkazované nástroje nadále platí oprávnění uživatele.

Načítání podle potřeby šetří tokeny u požadavků, které dovednost nepoužijí. Již načtený text v kontextu rozhovoru se však může započítat do spotřeby tokenů poskytovatele.

Pokud asistent v chatu nemá přiřazené nástroje, skupiny ani dovednosti, může vyhledat vhodnou dovednost v aktuální doméně. Uživatel potřebuje právo ke správě AI nástrojů (`cmp_ai_tools`). Přes `ai_skill_preview` asistent získá názvy a popisy. Pomocí `ai_tools_load_skill` načte vybraný postup a schémata přímo uvedených nástrojů, které smí uživatel spustit. Další povolené nástroje vyhledá přes `ai_tools_preview` a parametry načte přes `ai_tools_details`.

Při ručním přiřazení nástrojů, skupin nebo dovedností může asistent přes `ai_tools_load_skill` načíst jen přiřazené dovednosti. Pro procházení ostatních přidejte `@tool(ai_skill_preview)` a `@tool(ai_skill_get_by_name)`. Pokud žádná dovednost přiřazena není, WebJET tyto nástroje zpřístupní automaticky. Uživatel i zde potřebuje právo `cmp_ai_tools`. Přečtením uložených instrukcí přes `ai_skill_get_by_name` se seznam přiřazených nástrojů nerozšíří.
