# Nápovedy

Aplikácia **Nápovedy** slúži ako slovník odborných výrazov na verejnom webe. V editore prepojíte výraz v texte s jeho vysvetlením v slovníku. Keď návštevník prejde kurzorom ponad označený výraz, zobrazí sa mu vysvetlenie v bubline (tooltip). Text upravíte raz v slovníku a zmena sa prejaví všade, kde ste túto nápovedu použili.

Ak ako redaktor hľadáte návod k otvorenej obrazovke administrácie, použite [Pomocník → Pomoc k tejto stránke](../../admin/README.md#pomocník).

![](webpage-tooltip.png)

## Kontextová nápoveda pri vypĺňaní formulára

Kontextová nápoveda dáva používateľovi pokyn pri poli alebo v kroku, v ktorom ho potrebuje. V [krokoch viackrokového formulára](../multistep-form/README.md#kroky-formuláru) môžete napríklad do **Úvodného textu** napísať, aké podklady si má návštevník pripraviť. Pri poli **Číslo zmluvy** mu v nastavení **Nápoveda** vysvetlíte, kde tento údaj nájde.

Ak proces potrebuje podrobnejší návod, vytvorte ho ako samostatnú webovú stránku a do nápovedy pri poli vložte odkaz. Pri zmene procesu aktualizujte pokyny aj návod spolu s nasadením novej verzie aplikácie.

## Vytvorenie nápovedy

![](tooltip-dataTable.png)

Kliknutím na ikonu „Pridať“ sa vám zobrazí dialógové okno pre vytvorenie tooltip-u.

V tomto okne definujete nasledujúce parametre:

-	Názov – jednoznačný identifikátor pre danú nápovedu / odborný výraz
-	Jazyková verzia – SK / CZ / EN ...
-	Doména – voľba, na ktorej doméne sa má daná nápoveda použiť
-	Text – textový obsah tooltip-u

![](tooltip-editor.png)

Rovnako vyzerá aj dialógové okno pre editáciu existujúcej nápovedy.

V tabuľke máte k dispozícii tlačidlo „Duplikovať“, pokiaľ chcete existujúcu nápovedu skopírovať a uložiť pod iným názvom, pre inú jazykovú verziu, alebo pre inú doménu.

## Import nápovedy

V záložke Import sa nachádza formulár pre nahratie excelu s nápovedami. Formát excelu by mal byť totožný s formátom, ktorý získate pri exporte aktuálneho zoznamu do Excelu. Ikonka pre export sa nachádza v ľavej hornej časti.

![](tooltip-import-editor.png)

## Vloženie nápovedy do stránky

Vytvorenie bubliny nad odborným výrazom je možné priamo v editore označením odborného výrazu a následným kliknutím na ikonu:

- <button type="button" class="editor-button" disabled aria-label="Vložiť Tooltip"><i class="ti ti-help-circle" aria-hidden="true"></i></button> Vložiť nápovedu

Otvorí sa dialógové okno, v poli Tooltip (kľúč) zadajte začiatok odborného výrazu. Zo servera sa načíta zoznam výrazov obsahujúcich zadaný text, kliknutím myšou vyberte presný výraz:

![](editor-tooltip-dialog.png)

Následne v HTML kóde stránky vznikne kód typu:

```html
<p>Toto je <span class="wjtooltip" title="!REQUEST(wjtooltip:TestFinal)!">odborný výraz</span>.</p>
```

ktorý je na serveri spracovaný a je vložené aktuálne znenie textu. Pre pekné zobrazenie "bubliny" je potrebné v šablóne (alebo cez aplikáciu skripty, alebo v najhoršom prípade cez pole HTML kód do hlavičky v editore stránky v karte Šablóna) doplniť nasledovný JavaScript kód:

```javascript
<script type="text/javascript">
    $(document).ready(function() {
        $(".wjtooltip").tooltip();
    });
</script>
```

![](webpage-tooltip.png)

použité je rozšírenie [Bootstrap Tooltip](https://getbootstrap.com/docs/4.0/components/tooltips/).