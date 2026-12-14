# AI asistent

V dnešním světě je umělá inteligence všude kolem nás a samozřejmě WebJET jako moderní redakční systém integruje pokročilé AI nástroje.

Tyto funkce vám usnadní tvorbu a úpravu obsahu – od opravy gramatiky, přes překlady textů, návrhy titulků, generování ilustračních obrázků až po kompletní návrh stránky z PageBuilder bloků.

V [AI chatu](chat/README.md) můžete upřesňovat zadání a pracovat s přiloženými dokumenty. Samostatný rozhovor otevřete přes **Hledat… → AI Chat**. U pole nebo v editoru stránky můžete odpověď přidat do obsahu nebo jí obsah nahradit. Asistent s [nástroji](tools/README.md) může také vyhledat nebo uložit záznam, například vytvořit pracovní verzi stránky ve vybrané složce.

Správce může vytvořit [dovednosti se sdílenými postupy](skills/README.md), přiřadit asistentovi [nástroje](settings/README.md#karta-instrukce) a [importovat nebo aktualizovat asistenty a dovednosti z GitHubu](github/README.md). Návody obsahují postupy a snímky příslušných obrazovek.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/LhXo7zx7bEc" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

K vyzkoušení můžete použít [AI v prohlížeči](settings/README.md#prohlížeč) nebo získat zdarma API klíče pro [Gemini](settings/README.md#gemini) nebo [OpenRouter](settings/README.md#openrouter).

Jako serveroví asistenti zpracují podezřelý vstup a kde správce najde záznam o detekci, popisuje [Ochrana proti zneužití AI](settings/README.md#ochrana-proti-zneužití-ai).

## Vyloučení odpovědnosti

AI nástroje v WebJET CMS jsou navrženy jako užiteční pomocníci, kteří urychlují tvorbu a úpravu obsahu. Nicméně, vždy pamatujte: výstupy umělé inteligence mohou obsahovat chyby, nepřesnosti nebo nevhodný obsah. Proto je nezbytné, aby každý uživatel vždy zkontroloval a ověřil výsledky před jejich publikací.

Dále, jako tvůrci WebJET CMS, se zříkáme odpovědnosti za případné problémy způsobené změnami v API poskytovatelů AI služeb, jako například OpenAI. Vývoj v oblasti AI je extrémně dynamický – co funguje dnes, může být za půl roku nedostupné nebo změněno. Abyste se vyhnuli problémům, doporučujeme pravidelně aktualizovat WebJET CMS na nejnovější verze, kde budeme tyto změny promptně reflektovat a zajišťovat kompatibilitu.

Poskytnuté instrukce pro AI asistenty jsou ukázkové, změna modelů a API poskytovatelů může změnit odpověď a její formát a nemusí být vždy správně zpracována. Instrukce doporučujeme upravit dle vašich požadavků a způsobu použití. Na použitém modelu závisí také počet tokenů a tedy cena odpovědi, asistenta můžete optimalizovat změnou modelu a úpravou instrukcí. Například můžete změnit model `gpt-5` na nižší `gpt-5-mini` a podobně.
