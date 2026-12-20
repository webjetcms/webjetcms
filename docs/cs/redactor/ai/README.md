# AI asistent

V dnešním světě je umělá inteligence všude kolem nás a samozřejmě WebJET jako moderní redakční systém integruje pokročilé AI nástroje.

Tyto funkce vám usnadní tvorbu a úpravu obsahu – od opravy gramatiky, přes překlady textů, návrhy titulků, generování ilustračních obrázků až po kompletní návrh stránky z PageBuilder bloků.

V [AI Čete](chat/README.md) můžete zadání postupně upřesňovat a pracovat s přiloženými dokumenty. Samostatný rozhovor otevřete přes **Hledat… → AI Čet**, u pole nebo v editoru stránky můžete odpověď asistenta přímo přidat do obsahu nebo jí obsah nahradit. Pokud má asistent přiřazeno [nástroje](tools/README.md), můžete ho požádat io vyhledání nebo uložení záznamu, například o vytvoření pracovní verze stránky ve zvolené složce.

Správce může vytvořit [dovednosti se společnými postupy](skills/README.md), přiřadit asistentovi [nástroje](settings/README.md#karta---instrukce) a [importovat nebo aktualizovat asistenty i dovednosti z GitHubu](github/README.md). Návody obsahují postupy a snímky příslušných obrazovek.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/LhXo7zx7bEc" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

K vyzkoušení můžete použít [AI v prohlížeči](settings/README.md#prohlížeč) nebo získat zdarma API klíče pro [Gemini](settings/README.md#gemini) nebo [OpenRouter](settings/README.md#openrouter).

Jako serveroví asistenti zpracují podezřelý vstup a kde správce najde záznam o detekci, popisuje [Ochrana proti zneužití AI](settings/README.md#ochrana-proti-zneužití-ai).

## Lidský dohled nad AI

AI asistenti a vyhledávání ve standardním WebJET CMS samostatně nepřijímají rozhodnutí s významným obchodním nebo právním dopadem. Provozovatel určuje rozsah lidské kontroly podle rizika použití. AI může například shrnout reklamační podmínky. O konkrétní reklamaci rozhodne pověřená osoba po ověření platných podmínek a údajů o reklamaci.

- **Obsah v editoru.** Odpověď z AI Četu vloží redaktor tlačítkem **Přidat** nebo **Nahradit obsah**. Při jednorázové úpravě textu může asistent vyplnit pole přímo. Před uložením může redaktor text upravit nebo vrátit původní hodnotu tlačítkem **Zrušit změnu**. U obrázku si prohlédne náhled a vybraný výsledek uloží tlačítkem **Uložit obrázek**. Podléhá-li publikování stránky schvalování, o zveřejnění rozhodne schvalovatel. [Schvalování změn](../webpages/approve/README.md)
- **Vyhledávání pro návštěvníky.** Je-li zapnuta odpověď RAG, návštěvník obdrží informativní odpověď sestavenou z nalezených stránek, aniž by ji před zobrazením četl nebo schvaloval redaktor. Provozovatel určuje, ze kterých stránek může AI čerpat a kde odpovědi povolí. [Dohled nad odpověďmi ve vyhledávání](../apps/semantic-search/README.md#dohled-nad-odpověďmi-ve-vyhľadávaní)
- **Připravované nástroje a dovednosti v AI Čete.** Dovednost popisuje postup pro asistenta. Nástroj může na pokyn uživatele provést operaci v rozsahu jeho oprávnění, například uložit pracovní verzi stránky již během rozhovoru. Uživatel vidí volání nástroje a jeho výsledek. Takový zápis může proběhnout bez dalšího potvrzení. Při požadavku na publikování platí pravidla schvalování pro danou složku a uživatele. [Připravované rozšíření AI Četu (PR 401)](https://github.com/webjetcms/webjetcms/pull/401)

## Vyloučení odpovědnosti

Výstupy AI mohou obsahovat chyby, nepřesnosti nebo nevhodný obsah. Před publikováním stránky ověřte údaje, které do ní stahujete od asistenta.

Dále, jako tvůrci WebJET CMS, se zříkáme odpovědnosti za případné problémy způsobené změnami v API poskytovatelů AI služeb, jako například OpenAI. Vývoj v oblasti AI je extrémně dynamický – co funguje dnes, může být za půl roku nedostupné nebo změněno. Abyste se vyhnuli problémům, doporučujeme pravidelně aktualizovat WebJET CMS na nejnovější verze, kde budeme tyto změny promptně reflektovat a zajišťovat kompatibilitu.

Poskytnuté instrukce pro AI asistenty jsou ukázkové, změna modelů a API poskytovatelů může změnit odpověď a její formát a nemusí být vždy správně zpracována. Instrukce doporučujeme upravit dle vašich požadavků a způsobu použití. Na použitém modelu závisí také počet tokenů a tedy cena odpovědi, asistenta můžete optimalizovat změnou modelu a úpravou instrukcí. Například můžete změnit model `gpt-5` na nižší `gpt-5-mini` a podobně.
