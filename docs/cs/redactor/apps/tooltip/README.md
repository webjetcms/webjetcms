# Nápovědy

Aplikace **Nápovědy** slouží jako slovník odborných výrazů na veřejném webu. V editoru propojíte výraz v textu s jeho vysvětlením ve slovníku. Když návštěvník projde kurzorem přes označený výraz, zobrazí se mu vysvětlení v bublině (tooltip). Text upravíte jednou ve slovníku a změna se projeví všude, kde jste tuto nápovědu použili.

Pokud jako redaktor hledáte návod k otevřené obrazovce administrace, použijte [Nápověda → Nápověda k této stránce](../../admin/README.md#nápověda).

![](webpage-tooltip.png)

## Kontextová nápověda při vyplňování formuláře

Kontextová nápověda dává uživateli pokyn při poli nebo v kroku, ve kterém jej potřebuje. V [krocích vícekrokového formuláře](../multistep-form/README.md#kroky-formuláře) můžete například do **Úvodního textu** napsat, jaké podklady si má návštěvník připravit. U pole **Číslo smlouvy** mu v nastavení **Nápověda** vysvětlíte, kde tento údaj najde.

Pokud proces potřebuje podrobnější návod, vytvořte jej jako samostatnou webovou stránku a do nápovědy u pole vložte odkaz. Při změně procesu aktualizujte pokyny i návod spolu s nasazením nové verze aplikace.

## Vytvoření nápovědy

![](tooltip-dataTable.png)

Klepnutím na ikonu „Přidat“ se vám zobrazí dialogové okno pro vytvoření tooltipu.

V tomto okně definujete následující parametry:

- Název – jednoznačný identifikátor pro danou nápovědu / odborný výraz
- Jazyková verze - SK / CZ / EN ...
- Doména – volba, na které doméně se má daná nápověda použít
- Text – textový obsah tooltipu

![](tooltip-editor.png)

Rovněž vypadá i dialogové okno pro editaci stávající nápovědy.

V tabulce máte k dispozici tlačítko „Duplikovat“, pokud chcete existující nápovědu zkopírovat a uložit pod jiným názvem, pro jinou jazykovou verzi, nebo pro jinou doménu.

## Import nápovědy

V záložce Import se nachází formulář pro nahrání excelu s nápovědami. Formát excelu by měl být totožný s formátem, který získáte při exportu aktuálního seznamu do Excelu. Ikonka pro export se nachází v levé horní části.

![](tooltip-import-editor.png)

## Vložení nápovědy do stránky

Vytvoření bubliny nad odborným výrazem je možné přímo v editoru označením odborného výrazu a následným kliknutím na ikonu:

- <button type="button" class="editor-button" disabled aria-label="Vložit nápovědu"><i class="ti ti-help-circle" aria-hidden="true"></i></button> Vložit nápovědu

Otevře se dialogové okno, v poli Tooltip (klíč) zadejte začátek odborného výrazu. Ze serveru se načte seznam výrazů obsahujících zadaný text, kliknutím myší vyberte přesný výraz:

![](editor-tooltip-dialog.png)

Následně v HTML kódu stránky vznikne kód typu:

```html
<p>Toto je <span class="wjtooltip" title="!REQUEST(wjtooltip:TestFinal)!">odborný výraz</span>.</p>
```

který je na serveru zpracován a je vloženo aktuální znění textu. Pro hezké zobrazení "bubliny" je třeba v šabloně (nebo přes aplikaci skripty, nebo v nejhorším případě přes pole HTML kód do hlavičky v editoru stránky v kartě Šablona) doplnit následující JavaScript kód:

```javascript
<script type="text/javascript">
    $(document).ready(function() {
        $(".wjtooltip").tooltip();
    });
</script>
```

![](webpage-tooltip.png)

použito je rozšíření [Bootstrap Tooltip](https://getbootstrap.com/docs/4.0/components/tooltips/).