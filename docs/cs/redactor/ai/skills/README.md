# Dovednosti

Pokud má více asistentů používat stejný postup, vytvořte jej jednou v **AI nástroje → Dovednosti**. Změna uložené dovednosti se pak projeví u všech asistentů ve stejné doméně, kteří na ni odkazují.

Hotové dovednosti můžete [importovat nebo aktualizovat z GitHubu](../github/README.md).

![Seznam dovedností s tlačítkem pro import z GitHubu](skills-datatable.png)

## Vytvoření a přiřazení dovednosti

1. V seznamu **Dovednosti** klikněte na **Přidat**.
2. Na kartě **Základní** zadejte jedinečný název, například `Tvorba pracovnej verzie`. Do pole **Opis** napište, kdy má asistent dovednost použít. Máte k dispozici 512 znaků. Příklad popisu je „Použijte, když chce redaktor připravit změny stránky bez jejich zveřejnění.“
3. Na kartě **Instrukce** popište, kdy má asistent postup použít, co si má zeptat od uživatele a co má provést. Nástroje vložte z panelu **Odkazy na nástroje**.
4. Dovednost uložte. V seznamu **Asistenti** otevřete požadovaného asistenta a přejděte na kartu [Instrukce](../settings/README.md#karta---instrukce).
5. V panelu **Odkazy** vyberte kartu **Dovednosti**, vyhledejte název a klepněte na řádek. Do textu se vloží například `@skill(Tvorba pracovnej verzie)`.
6. Uložte asistenta a ověřte postup v [novém četě](../chat/README.md#volání-nástrojů).

V textu dovednosti můžete odkazovat na [nástroje](../tools/README.md) a skupiny. Odkazy na skupiny mají světle žluté pozadí. Barva nástroje odpovídá štítku jeho HTTP metody (zelená pro `GET`, modrá pro `POST`, červená pro `DELETE`). Další dovednosti přiřazujte přímo asistentovi.

![Instrukce dovednosti s odkazy na nástroj a skupinu operací](skill-instructions.png)

Při vytváření nebo úpravě dovednosti se na kartě **Instrukce** automaticky zobrazí panel **Odkazy na nástroje**. Klepnutím na ikonu postranního panelu<i class="ti ti-layout-sidebar-right" aria-hidden="true"></i> vpravo nad instrukcemi jej můžete skrýt a znovu otevřít. Klepněte do pole **Vyhledat skupinu** a vyberte skupinu ze seznamu. Pokud začnete psát její název, nabídka se zúží na odpovídající skupiny. Nástroje vybrané skupiny můžete filtrovat podle HTTP metody, například na nástroje `GET` ve skupině **Konfigurace**. Vymazáním názvu skupiny zobrazíte nástroje zvolené metody ze všech skupin.

Klepnutím na řádek vložíte na místo kurzoru odkaz na nástroj, například `@tool(configuration_get_autocomplete_detail)`. Tlačítko **Vložit skupinu** v hlavičce panelu vloží odkaz na všechny nástroje vybrané skupiny, například `@group(configuration)`, i když máte zapnutý filtr metody.

Při kontrole jedinečnosti názvu v doméně, importu i načtení dovednosti WebJET nerozlišuje velká a malá písmena. Odkazy `@skill(PageBuilder_1.0)` a `@skill(pagebuilder_1.0)` proto načtou stejnou dovednost. Pokud změníte název i jinak než velikostí písmen, upravte jej i v odkazech v instrukcích asistentů.

Asistent obdrží stručný seznam přiřazených dovedností s názvem, popisem a verzí. Pokud popis chybí, v tomto seznamu se zobrazí prvních 160 znaků instrukcí. Úplné instrukce si vyžádá až tehdy, když je potřebuje ke splnění požadavku. Nástroj `ai_tools_load_skill` se zpřístupní automaticky; do instrukcí stačí vložit odkaz `@skill(...)`.

V pokračujícím četě může asistent použít již načtenou dovednost z kontextu rozhovoru. Po úpravě instrukcí se změní její verze v seznamu a asistent má před dalším použitím načíst aktuální text. Samostatný požadavek bez historie potřebuje dovednost načíst znovu. Nástroje, na které dovednost odkazuje, zůstávají dostupné podle oprávnění uživatele.

Načítání podle potřeby šetří tokeny při požadavcích, které dovednost nepoužijí. I již načtený text v kontextu rozhovoru však může vstupovat do spotřeby tokenů poskytovatele.

Pokud asistent v četě nemá přiřazeny konkrétní nástroje, skupiny ani dovednosti, může vyhledat vhodnou dovednost v aktuální doméně. Uživatel musí mít oprávnění ke správě AI nástrojů (`cmp_ai_tools`). Pomocí `ai_skill_preview` asistent získá názvy a popisy dovedností. Vybraný postup načte přes `ai_tools_load_skill` spolu se schématy přímo uvedených nástrojů, které smí uživatel použít. Další povolené nástroje může vyhledat přes `ai_tools_preview` a jejich parametry načíst přes `ai_tools_details`.

Při ručním přiřazení nástrojů, skupin nebo dovedností může asistent přes `ai_tools_load_skill` načíst pouze přiřazené dovednosti. Chcete-li také umožnit prohlížení ostatních dovedností, přidejte `@tool(ai_skill_preview)` a `@tool(ai_skill_get_by_name)`. Pokud jste nepřiřadili žádnou dovednost, WebJET tyto nástroje zpřístupní automaticky. I zde uživatel potřebuje oprávnění `cmp_ai_tools`. Přečtení uložených instrukcí přes `ai_skill_get_by_name` nerozšíří seznam přiřazených nástrojů.
