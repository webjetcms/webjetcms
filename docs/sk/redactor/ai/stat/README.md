# Štatistika

Sekcia **Štatistika** poskytuje prehľad o využívaní AI asistentov v systéme. Nájdete tu vizuálne prehľady, ktoré zobrazujú najčastejšie používaných asistentov, asistentov s najvyššou spotrebou tokenov (teda s najväčšími nákladmi), ako aj detailné informácie o využití jednotlivých AI asistentov a ich spotrebe tokenov v konkrétnych dňoch.

Údaje sa zobrazujú za obdobie, ktoré si zvolíte (predvolený rozsah je posledných 30 dní). Filter v hlavičke umožňuje obmedziť zobrazenie podľa:

- **Typ požiadavky** (napr. Vygenerovať text, Vygenerovať obrázok, Čet)
- **Poskytovateľ** (napr. Prehliadač, OpenAI, Gemini)
- **Skupina** (napr. Generovanie, Analýza, Úprava)

Typ požiadavky, poskytovateľa a skupinu môžete kombinovať. Tieto filtre sa po potvrdení použijú v koláčových a denných grafoch aj v tabuľke volaní. Rebríček používateľov a tabuľka ich celkovej spotreby zohľadňujú iba zvolené obdobie.

Viac o parametroch nájdete v časti [nastavenia](../settings/README.md).

![](all.png)

## Koláčové grafy

Koláčové grafy znázorňujú rozdelenie TOP 5 (vrátane zvyšných ako kombinácie **Ostatné**) najčastejšie používaných AI asistentov a tých s najvyššou spotrebou tokenov v rámci zvoleného obdobia. Tieto vizualizácie vám umožnia rýchlo identifikovať najpoužívanejších asistentov a oblasti s najväčším čerpaním zdrojov.

![](graph-1.png)

## Použitie AI asistentov za jednotlivé dni

Tento graf zobrazuje počet využití jednotlivých AI asistentov v konkrétnych dňoch počas zvoleného obdobia. Umožňuje sledovať trendy v používaní asistentov a vyhodnotiť, ako sa ich využitie mení v čase.

![](graph-2.png)

## Počet použitých tokenov AI asistentmi za jednotlivé dni

Pri odpovedi s nástrojmi sa do spotreby započítajú aj predchádzajúce volania modelu pri tej istej otázke, napríklad opis priloženého obrázka alebo oprava neplatných argumentov. Ak neskorší krok zlyhá, tokeny už spotrebované v dokončených volaniach zostanú zaevidované. Pokračovanie započíta len novú spotrebu.

Tento graf zobrazuje, koľko tokenov (zdrojov) jednotliví AI asistenti spotrebovali počas jednotlivých dní v danom období. Spotreba tokenov nemusí priamo súvisieť s počtom využití – graf vám však pomôže odhaliť asistentov s nadmernou spotrebou a zvážiť optimalizáciu ich inštrukcií na zníženie nákladov.

![](graph-3.png)

## Tabuľka 1

Sekcia štatistika ďalej ponúka aj tabuľku, kde je prehľad všetkých volaní asistentov za zvolené obdobie. Obsahuje aj stĺpec používateľ, takže si viete pozrieť aj to, kto najčastejšie a na čo používa AI asistentov.

![](datatable.png)

## TOP 10 používateľov s najvyššou spotrebou tokenov

Graf aj tabuľka používateľov sčítajú tokeny všetkých asistentov za zvolené obdobie. Graf zobrazí prvých desať používateľov podľa tohto súčtu. Pri rovnakej spotrebe určuje poradie v grafe ID používateľa.

![](graph-4.png)

## Tabuľka 2

Na záver je k dispozícii tabuľka s prehľadom všetkých používateľov, ktorí v zvolenom období využili AI asistentov, spolu s celkovou spotrebou tokenov. Táto tabuľka vám poskytuje detailný pohľad na to, ako jednotliví používatelia prispievajú k celkovému využívaniu AI asistentov v systéme.

![](datatable_2.png)
