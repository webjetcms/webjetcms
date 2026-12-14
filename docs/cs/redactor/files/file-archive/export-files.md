# Export dokumentů

Upravený export slouží k exportování dokumentů z [Manažéru dokumentů](./README.md) do `ZIP` souboru. Přednastavené, exportují se **pouze** hlavní dokumenty včetně vzorů. Pro práci s exportem potřebujete právo Manažer dokumentů-Export dokumentů (`menuFileArchivExportFiles`).

![](export_base.png)

## Exportování hlavních dokumentů/vzorů

Pro exportování hlavních souborů (včetně vzorů) Vám stačí zmáčknout tlačítko s názvem `OK`. Tímto se spustí přednastavený export, který může trvat i několik minut při velkém množství dat. V okně se vypíše seznam jednotlivých exportovaných **hlavních** dokumentů a to včetně i hlavních dokumentů typu **Vzor**.

!>**Upozornění:** historické a čekající verze dokumentů se **neexportují**

![](export_main_only.png)

## Exportování hlavních a čekajících dokumentů/vzorů

Pro exportování hlavních dokumentů/vzorů **včetně čekajících**, musíte zvolit možnost **Zahrnout v exportu i čekající dokumenty** a následně stisknout tlačítko s názvem `OK`. Tímto se spustí export, který může trvat i několik minut při velkém množství dat. V okně se vypíše seznam jednotlivých exportovaných dokumentů/vzorů. čekající dokumenty/vzory jsou zvýrazněny červenou barvou pro lepší přehled.

![](export_with_awaiting.png)

## Exportování hlavních a historických dokumentů/vzorů

Pro exportování hlavních dokumentů/vzorů **včetně historických** verzí, musíte zvolit možnost **Zahrnout v exportu i historické verze dokumentů** a následně stisknout tlačítko s názvem `OK`. Tímto se spustí export, který může trvat i několik minut při velkém množství dat. V okně se vypíše seznam jednotlivých exportovaných dokumentů/vzorů tak, aby k hlavnímu dokumentu byly vizuálně přiřazeny jeho historické verze.

![](export_with_history.png)

## Exportování všech dokumentů/vzorů

Pro exportování všech dokumentů musíte zvolit obě možnosti **Zahrnout v exportu i čekající dokumenty** a **Zahrnout v exportu i historické verze dokumentů**. Následně stisknout tlačítko s názvem `OK`. Tímto se spustí export, který může trvat i několik minut při velkém množství dat.

![](export_all.png)

## Stažení souboru

Hotový ZIP stáhnete kliknutím na odkaz ve výsledku exportu. Odkaz můžete použít opakovaně. Při každém stažení WebJET ověří, zda máte právo na export dokumentů a zda jste v doméně, ve které export vznikl. ZIP se ukládá do soukromého adresáře nastaveného v `syncExportStorageDir`.

## Vymazání souboru

ZIP můžete hned odstranit tlačítkem **Vymazat ZIP archiv**. Denní úloha `AiTempFileRemover` automaticky odstraní hotové ZIP soubory starší 24 hodin.

![](export_removed.png)
