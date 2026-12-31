# Zapomenuté heslo

V případě, že jste zapomněli své heslo můžete ho obnovit následujícím způsobem.

## Admin sekce

Pokud jste zapomněli své heslo pro admin sekci, můžete požádat o obnovení hesla na přihlašovací stránce.

Klepnutím na možnost ![](admin-recover-password-btn.png ":no-zoom") se zobrazí formulář pro obnovu hesla.

![](admin-recovery-page.png)

Zadejte **e-mailovou adresu** nebo **přihlašovací jméno** a stiskněte ![](admin-send-btn.png ":no-zoom"). Formulář zobrazí stejné potvrzení pro známý i neznámý účet. Pokud zadané údaje patří aktivnímu správci a odkaz na obnovu hesla směřuje na důvěryhodnou doménu, WebJET odešle e-mail na adresu uvedenou v jeho účtu.

![](admin-recovery-page-notif.png)

## Zákaznická zóna

Pokud jste zapomněli své heslo pro zákaznickou zónu, můžete požádat o obnovení hesla na přihlašovací stránce.

Klepnutím na možnost **Zapomněli jste heslo?** se zobrazí pole pro obnovu hesla.

Před | Po
:------------------------------:|:-------------------------:

![](user-recovery-page-1.png)

 | ![](user-recovery-page-2.png)

Zadejte svou **e-mailovou adresu** nebo **přihlašovací jméno**. Žádost odešlete stisknutím tlačítka ![](user-send-btn.png ":no-zoom"). Zobrazí se potvrzení o přijetí žádosti.

![](user-recovery-page-notif.png)

## Pokud e-mail nepřišel

Zkontrolujte složku s nevyžádanou poštou. Pokud e-mail nenajdete ani tam, pošlete správci webu adresu přihlašovací stránky, ze které jste požádali o obnovu hesla.

WebJET odešle e-mail pouze tehdy, když **odkaz na obnovu hesla směřuje na [důvěryhodnou doménu](../../../sysadmin/pentests/README.md#pravidla-hesel) **. Pokud není nastavena žádná důvěryhodná doména, e-mail neodešle. Platí to pro administraci i zákaznickou zónu.

Pokud v seznamu chybí doména přihlašovací stránky, ** správce webu** ji doplní do proměnné `passwordResetAllowedHosts` v části [Nastavení > Konfigurace](../../../admin/setup/configuration/README.md). Uvádí se přesný název domény bez protokolu, portu a cesty. Více domén oddělte čárkou, například. `cms.domena.sk,portal.domena.sk`.

Po uložení nastavení požádejte o obnovu hesla znovu.

## Email ke změně hesla

Zaslaný email obsahuje 2 odkazy:

- odkaz pro změnu hesla, **Chcete-li si změnit heslo, klikněte sem do 30 minut.**
- odkaz na zrušení akce změny hesla, **Pokud jste nepožádali o změnu hesla můžete tuto akci zrušit kliknutím zde.**

![](email.png)

Jméno a email adresu ze které je odeslán email s odkazem na změnu hesla lze nastavit přes konfigurační proměnné `passwordResetDefaultSenderEmail` a `passwordResetDefaultSenderName`.

### Akce změny hesla

Klepnutím na první odkaz, **Chcete-li si změnit heslo, klikněte sem do 30 minut.**, se dostanete na stránku ke změně hesla.

Admin sekce | Uživatelská sekce
:------------------------------:|:-------------------------:

![](admin-recovery-form-1.png)

 | ![](user-recovery-form-1.png)

!> **Upozornění:** přihlašovací jméno je typu výběrové pole z důvodu možnosti registrace více přihlašovacích jmen se stejným emailem (např. přihlášení do administrace a zákaznické konto). Výběrové pole tak obsahuje všechna přihlašovací jména, která sdílejí zadanou emailovou adresu. **Heslo bude změněno pouze uživateli, jehož přihlašovací jméno zvolíte.**

Následně musíte zadat nové heslo a znovu jej zadat pro ověření. Pokud se hesla nebudou shodovat nebo nebudou splňovat minimální požadavky na kvalitu hesla, budete upozorněni.

Heslo se neshoduje | Slabé heslo
:-------------------------------:|:--------------------------------:

![](admin-recovery-form-2.png)

 | ![](admin-recovery-form-3.png)

![](user-recovery-form-2.png)

 | ![](user-recovery-form-3.png)

Pokud se heslo pro zvoleného uživatele úspěšně změní, zobrazí se následující hlášení.

Admin sekce | Uživatelská sekce
:------------------------------:|:-------------------------:

![](admin-recovery-form-4.png)

 | ![](user-recovery-form-4.png)

!> **Upozornění:** po úspěšné změně hesla se odkaz, kterým jste se dostali k formuláři na změnu **stává nefunkčním**, čili nebude možné použít k opětovné změně hesla pro stejného nebo jiného uživatele. Odkaz se stává také nefunkční, pokud jste akci neprovedli do 30 minut od přijetí emailu.

Admin sekce | Uživatelská sekce
:--------------------------------------:|:---------------------------------:

![](admin-recovery-form-notWorking.png)

 | ![](user-recovery-form-notWorking.png)

### Akce zrušení změny

Kliknutím na druhý odkaz **Pokud jste nepožádali o změnu hesla můžete tuto akci zrušit kliknutím sem.** se opět dostanete na stránku, která Vám sdělí že akce změny hesla byla zrušena, čímž se první odkaz na změnu hesla **stala nefunkční**.

Admin sekce | Uživatelská sekce
:----------------------------------:|:---------------------------------:

![](admin-recovery-form-cancel.png)

 | ![](user-recovery-form-cancel.png)

## Poznámky k implementaci

- změna hesla funguje přes záznam auditu, kde při žádosti o změnu hesla se vytvoří záznam typu `USER_CHANGE_PASSWORD`, který má v popisu text `Vyžiadanie zmeny hesla`
- při akci o změnu hesla se ověří, zda tento auditní záznam existuje a zda není starší 30 minut, pokud neexistuje nebo je starší, odkaz ke změně hesla již nebude fungovat a záznam zůstane existovat
- při použití odkazu ke zrušení změny hesla se vymaže tento záznam z auditu
- pokud email použitý pro změnu hesla je spojen s více účty, v auditním záznamu je vždy přihlašovací jméno nejnovějšího uživatele, kterým lze přes tento email změnit heslo
- po úspěšné akci změny hesla se záznam z auditu vymaže
