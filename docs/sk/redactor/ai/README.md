# AI asistent

V dnešnom svete je umelá inteligencia všade okolo nás a samozrejme, WebJET ako moderný redakčný systém integruje pokročilé AI nástroje.

Tieto funkcie vám zjednodušia tvorbu a úpravu obsahu – od opravy gramatiky, cez preklady textov, návrhy titulkov, generovanie ilustračných obrázkov až po kompletný návrh stránky z PageBuilder blokov.

V [AI Čete](chat/README.md) môžete zadanie postupne spresňovať a pracovať s priloženými dokumentmi. Samostatný rozhovor otvoríte cez **Hľadať… → AI Čet**, pri poli alebo v editore stránky môžete odpoveď asistenta priamo pridať do obsahu alebo ňou obsah nahradiť. Ak má asistent priradené [nástroje](tools/README.md), môžete ho požiadať aj o vyhľadanie alebo uloženie záznamu, napríklad o vytvorenie pracovnej verzie stránky v zvolenom priečinku.

Správca môže vytvoriť [zručnosti so spoločnými postupmi](skills/README.md), priradiť asistentovi [nástroje](settings/README.md#karta---inštrukcie) a [importovať alebo aktualizovať asistentov aj zručnosti z GitHubu](github/README.md). Návody obsahujú postupy a snímky príslušných obrazoviek.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/LhXo7zx7bEc" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

Na vyskúšanie môžete použiť [AI v prehliadači](settings/README.md#prehliadač) alebo získať zdarma API kľúče pre [Gemini](settings/README.md#gemini) alebo [OpenRouter](settings/README.md#openrouter).

Ako serveroví asistenti spracujú podozrivý vstup a kde správca nájde záznam o detekcii, opisuje [Ochrana proti zneužitiu AI](settings/README.md#ochrana-proti-zneužitiu-ai).

## Vylúčenie zodpovednosti

AI nástroje v WebJET CMS sú navrhnuté ako užitoční pomocníci, ktorí urýchľujú tvorbu a úpravu obsahu. Avšak, vždy pamätajte: výstupy umelej inteligencie môžu obsahovať chyby, nepresnosti alebo nevhodný obsah. Preto je nevyhnutné, aby každý používateľ vždy skontroloval a overil výsledky pred ich publikáciou.

Ďalej, ako tvorcovia WebJET CMS, sa zriekame zodpovednosti za prípadné problémy spôsobené zmenami v API poskytovateľov AI služieb, ako napríklad OpenAI. Vývoj v oblasti AI je extrémne dynamický – čo funguje dnes, môže byť o pol roka nedostupné alebo zmenené. Aby ste sa vyhli problémom, odporúčame pravidelne aktualizovať WebJET CMS na najnovšie verzie, kde budeme tieto zmeny promptne reflektovať a zabezpečovať kompatibilitu.

Poskytnuté inštrukcie pre AI asistentov sú ukážkové, zmena modelov a API poskytovateľov môže zmeniť odpoveď a jej formát a nemusí byť vždy správne spracovaná. Inštrukcie odporúčame upraviť podľa vašich požiadaviek a spôsobu použitia. Od použitého modelu závisí aj počet tokenov a teda cena odpovede, asistenta môžete optimalizovať zmenou modelu a úpravou inštrukcií. Napríklad môžete zmeniť model `gpt-5` na nižší `gpt-5-mini` a podobne.
