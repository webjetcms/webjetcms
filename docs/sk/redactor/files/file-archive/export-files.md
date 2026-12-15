# Export dokumentov

Upravený export slúži na exportovanie dokumentov z [Manažéra dokumentov](./README.md) do `ZIP` súboru. Prednastavené, exportujú sa **iba** hlavné dokumenty vrátane vzorov. Pre prácu s exportom potrebujete právo Manažér dokumentov-Export dokumentov (`menuFileArchivExportFiles`).

![](export_base.png)

## Exportovanie hlavných dokumentov/vzorov

Pre exportovanie hlavných súborov (vrátane vzorov) Vám stačí stlačiť tlačidlo s názvom `OK`. Týmto sa spustí prednastavený export, ktorý môže trvať aj niekoľko minút pri veľkom množstve dát. V okne sa vypíše zoznam jednotlivých exportovaných **hlavných** dokumentov a to vrátane aj hlavných dokumentov typu **Vzor**.

!>**Upozornenie:** historické a čakajúce verzie dokumentov sa **neexportujú**

![](export_main_only.png)

## Exportovanie hlavných a čakajúcich dokumentov/vzorov

Pre exportovanie hlavných dokumentov/vzorov **vrátane čakajúcich**, musíte zvoliť možnosť **Zahrnúť v exporte aj čakajúce dokumenty** a následne stlačiť tlačidlo s názvom `OK`. Týmto sa spustí export, ktorý môže trvať aj niekoľko minút pri veľkom množstve dát. V okne sa vypíše zoznam jednotlivých exportovaných dokumentov/vzorov. čakajúce dokumenty/vzory sú zvýraznené červenou farbou pre lepší prehľad.

![](export_with_awaiting.png)

## Exportovanie hlavných a historických dokumentov/vzorov

Pre exportovanie hlavných dokumentov/vzorov **vrátane historických** verzií, musíte zvoliť možnosť **Zahrnúť v exporte aj historické verzie dokumentov** a následne stlačiť tlačidlo s názvom `OK`. Týmto sa spustí export, ktorý môže trvať aj niekoľko minút pri veľkom množstve dát. V okne sa vypíše zoznam jednotlivých exportovaných dokumentov/vzorov tak, aby k hlavnému dokumentu boli vizuálne priradené jeho historické verzie.

![](export_with_history.png)

## Exportovanie všetkých dokumentov/vzorov

Pre exportovanie všetkých dokumentov musíte zvoliť obe možnosti **Zahrnúť v exporte aj čakajúce dokumenty** a **Zahrnúť v exporte aj historické verzie dokumentov**. Následne stlačiť tlačidlo s názvom `OK`. Týmto sa spustí export, ktorý môže trvať aj niekoľko minút pri veľkom množstve dát.

![](export_all.png)

## Stiahnutie súboru

Hotový ZIP stiahnete kliknutím na odkaz vo výsledku exportu. Odkaz môžete použiť opakovane. Pri každom stiahnutí WebJET overí, či máte právo na export dokumentov a či ste v doméne, v ktorej export vznikol. ZIP sa ukladá do súkromného adresára nastaveného v `syncExportStorageDir`.

## Vymazanie súboru

ZIP môžete hneď odstrániť tlačidlom **Vymazať ZIP archív**. Denná úloha `AiTempFileRemover` automaticky odstráni hotové ZIP súbory staršie ako 24 hodín.

![](export_removed.png)
