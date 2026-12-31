# Zabudnuté heslo

V prípade ak ste zabudli svoje heslo môžete ho obnoviť nasledujúcim spôsobom.

## Admin sekcia

Ak ste zabudli svoje heslo pre admin sekciu, môžete požiadať o obnovenie hesla na prihlasovacej stránke.

Kliknutím na možnosť ![](admin-recover-password-btn.png ":no-zoom") sa zobrazí formulár na obnovu hesla.

![](admin-recovery-page.png)

Zadajte **e-mailovú adresu** alebo **prihlasovacie meno** a stlačte ![](admin-send-btn.png ":no-zoom"). Formulár zobrazí rovnaké potvrdenie pre známy aj neznámy účet. Ak zadané údaje patria aktívnemu správcovi a odkaz na obnovu hesla smeruje na dôveryhodnú doménu, WebJET odošle e-mail na adresu uvedenú v jeho účte.

![](admin-recovery-page-notif.png)

## Zákaznícka zóna

Ak ste zabudli svoje heslo pre zákaznícku zónu, môžete požiadať o obnovenie hesla na prihlasovacej stránke.

Kliknutím na možnosť **Zabudli ste vaše heslo?** sa zobrazí pole na obnovu hesla.

Pred                            |  Po
:------------------------------:|:-------------------------:
![](user-recovery-page-1.png)   |  ![](user-recovery-page-2.png)

Zadajte svoju **e-mailovú adresu** alebo **prihlasovacie meno**. Žiadosť odošlete stlačením tlačidla ![](user-send-btn.png ":no-zoom"). Zobrazí sa potvrdenie o prijatí žiadosti.

![](user-recovery-page-notif.png)

## Ak e-mail neprišiel

Skontrolujte priečinok s nevyžiadanou poštou. Ak e-mail nenájdete ani tam, pošlite správcovi webu adresu prihlasovacej stránky, z ktorej ste požiadali o obnovu hesla.

WebJET odošle e-mail len vtedy, keď **odkaz na obnovu hesla smeruje na [dôveryhodnú doménu](../../../sysadmin/pentests/README.md#pravidlá-hesiel)**. Ak nie je nastavená žiadna dôveryhodná doména, e-mail neodošle. Platí to pre administráciu aj zákaznícku zónu.

Ak v zozname chýba doména prihlasovacej stránky, **správca webu** ju doplní do premennej `passwordResetAllowedHosts` v časti [Nastavenia > Konfigurácia](../../../admin/setup/configuration/README.md). Uvádza sa presný názov domény bez protokolu, portu a cesty. Viac domén oddeľte čiarkou, napr. `cms.domena.sk,portal.domena.sk`.

Po uložení nastavenia požiadajte o obnovu hesla znova.

## Email k zmene hesla

Zaslaný email obsahuje 2 odkazy:

- odkaz pre zmenu hesla, **Ak si chcete zmeniť heslo, kliknite sem do 30 minút.**
- odkaz na zrušenie akcie zmeny hesla, **Ak ste nepožiadali o zmenu hesla môžete túto akciu zrušiť kliknutím sem.**

![](email.png)

Meno a email adresu z ktorej je odoslaný email s odkazom na zmenu hesla je možné nastaviť cez konfiguračné premenné `passwordResetDefaultSenderEmail` a `passwordResetDefaultSenderName`.

### Akcia zmeny hesla

Kliknutím na prvý odkaz, **Ak si chcete zmeniť heslo, kliknite sem do 30 minút.**, sa dostanete na stránku k zmene hesla.

Admin sekcia                    |  Používateľská sekcia
:------------------------------:|:-------------------------:
![](admin-recovery-form-1.png)  |  ![](user-recovery-form-1.png)

!> **Upozornenie:** prihlasovacie meno je typu výberové pole z dôvodu možnosti registrácie viacerých prihlasovacích mien s rovnakým emailom (napr. prihlásenie do administrácie a zákaznícke konto). Výberové pole tak obsahuje všetky prihlasovacie mená, ktoré zdieľajú zadanú emailovú adresu. **Heslo bude zmenené iba používateľovi, ktorého prihlasovacie meno zvolíte.**

Následne musíte zadať nové heslo a znovu ho zadať pre overenie. Ak sa hesla nebudú zhodovať alebo nebudú spĺňať minimálne požiadavky na kvalitu hesla, budete upozornení.

Heslo sa nezhoduje               |  Slabé heslo
:-------------------------------:|:--------------------------------:
![](admin-recovery-form-2.png)   |  ![](admin-recovery-form-3.png)
![](user-recovery-form-2.png)    |  ![](user-recovery-form-3.png)

Ak sa heslo pre zvoleného používateľa úspešne zmení, zobrazí sa nasledujúce hlásenie.

Admin sekcia                    |  Používateľská sekcia
:------------------------------:|:-------------------------:
![](admin-recovery-form-4.png)  | ![](user-recovery-form-4.png)

!> **Upozornenie:** po úspešnej zmene hesla sa odkaz, ktorým ste sa dostali k formuláru na zmenu **stáva nefunkčným**, čiže nebude sa dať použiť na opätovnú zmenu hesla pre toho istého alebo iného používateľa. Odkaz sa stáva taktiež nefunkčný, ak ste akciu nevykonali do 30 minút od prijatia emailu.

Admin sekcia                            |  Používateľská sekcia
:--------------------------------------:|:---------------------------------:
![](admin-recovery-form-notWorking.png) | ![](user-recovery-form-notWorking.png)

### Akcia zrušenia zmeny

Kliknutím na druhý odkaz **Ak ste nepožiadali o zmenu hesla môžete túto akciu zrušiť kliknutím sem.** sa opäť dostanete na stránku, ktorá Vám oznámi že akcia zmeny hesla bola zrušená, čím sa prvý odkaz na zmenu hesla **stala nefunkčná**.

Admin sekcia                        |  Používateľská sekcia
:----------------------------------:|:---------------------------------:
![](admin-recovery-form-cancel.png) | ![](user-recovery-form-cancel.png)

## Poznámky k implementácii

- zmena hesla funguje cez záznam auditu, kde pri žiadosti o zmenu hesla sa vytvorí záznam typu `USER_CHANGE_PASSWORD`, ktorý má v popise text `Vyžiadanie zmeny hesla`
- pri akcii o zmenu hesla sa overí, či tento auditný záznam existuje a či nie je starší ako 30 minút, ak neexistuje alebo je starší, odkaz k zmene hesla už nebude fungovať a záznam ostane existovať
- pri použití odkazu k zrušeniu zmeny hesla sa vymaže tento záznam z auditu
- ak email použitý pre zmenu hesla je spojený s viacerými účtami, v auditnom zázname je vždy prihlasovacie meno najnovšieho používateľa, ktorým je možné cez tento email zmeniť heslo
- po úspešnej akcii zmeny hesla sa záznam z auditu vymaže
