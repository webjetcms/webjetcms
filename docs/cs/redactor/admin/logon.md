# Přihlášení a odhlášení

## Přihlášení

Do administrace WebJET CMS se přihlásíte na adrese `https://vasa-domena.sk/admin/`. Zobrazí se přihlašovací obrazovka:

![](logon.png)

ve které zadejte vaše přihlašovací jméno a heslo. Do přihlašovacího dialogu je integrovaná kontrola kvality hesla, pokud vaše heslo nedosahuje kvality minimálně 4 je třeba heslo po přihlášení změnit na bezpečnější heslo (musí obsahovat několik velká a malá písmena, číslice a speciální znaky jako `.-_?/`).

Klepnutím na odkaz **Zapomenuté heslo** se zobrazí formulář pro změnu hesla. Zadejte vaši emailovou adresu, pokud je evidována v systému dostanete na email odkaz na změnu hesla. Klikněte na odkaz v mailu, který jste obdrželi pro zobrazení formuláře na změnu hesla.

Podle nastavení systému může uplynout platnost vašeho hesla, nebo nemusí již splňovat bezpečnostní požadavky. Tehdy se po zadání správného hesla zobrazí výzva k zadání nového hesla:

![](logon-weak-password.png)

Zadejte nové heslo tak, aby splňovalo požadovaná kritéria.

## Odhlášení

Odkaz na odhlášení se nachází v hlavičce administrace v pravé horní části jako ikona ![](icon-logoff.png ":no-zoom"):

![](header-logoff.png)

Klepnutím na ikonu odhlášení se odhlásíte z WebJET CMS. Z důvodu bezpečnosti doporučujeme, abyste se **vždy po skončení práce odhlásili** a nejen zavřeli okno v prohlížeči.

!>**Upozornění:** při menší velikosti okna se nezobrazuje hlavička, klikněte na ikonu hamburger menu ![](icon-hamburger.png ":no-zoom") pro zobrazení hlavičky.

## Dvoustupňové ověřování

**Dvoustupňové ověřování** také známé jako **Dvoufaktorová autorizace (2FA)** pomocí aplikace `Google Authenticator` (nebo `Microsoft Authenticator`) zvyšuje bezpečnost vašeho účtu, protože kromě hesla je pro přihlášení třeba zadat i kód z vašeho mobilního zařízení.

!>**Upozornění:** Doporučujeme nastavit na všechny účty, přes které lze spravovat uživatelské účty a práva.

Při výchozím nastavení `2factorAuthEnabled=true` mohou administrátoři spravovat dvoustupňové ověřování ve svém profilu. Pokud ověřování zajišťuje například externí poskytovatel identity prostřednictvím SSO, můžete nastavit `2factorAuthEnabled=false`. WebJET skryje položku **Dvoustupňové ověřování** a zablokuje také přístup k REST rozhraní pro správu zařízení.

!> **Přihlášení do WebJETu se tím nemění.** Pokud už máte nastavené zařízení, WebJET bude při přihlášení nadále vyžadovat kód. Při `isGoogleAuthRequiredForAdmin=true` je ověřování povinné pro všechny administrátory. Těm, kteří ještě nemají nastavené zařízení, WebJET při přihlášení zobrazí QR kód.

### Nastavení dvoustupňového ověřování

Nastavení `2FA` naleznete kliknutím na uživatelské jméno v pravé horní části

![](2fa_part_1.png)

následně se zobrazí menu, ve které zvolíte možnost **Dvoustupňové ověřování**

![](2fa_part_2.png)

Zobrazí se Vám okno s nastavením dvoustupňového ověřování.

![](2fa_part_3.png)

Pro další krok, budete potřebovat nainstalovanou aplikaci. V okně již jsou připraveny linky pro aplikaci `Google Authenticator`

- <a href="https://itunes.apple.com/us/app/google-authenticator/id388497605" target="_blank">Google Authenticator pro iOS</a>
- <a href="https://play.google.com/store/apps/details?id=com.google.android.apps.authenticator2" target="_blank">Google Authenticator pro Android</a>

ale můžete používat také `Microsoft Authenticator` nebo jinou aplikaci podporující `TOTP` kódy.

- <a href="https://apps.apple.com/us/app/microsoft-authenticator/id983156458" target="_blank">Microsoft Authenticator pro iOS</a>
- <a href="https://play.google.com/store/search?q=microsoft%20auth&c=apps" target="_blank">Microsoft Authenticator pro Android</a>

Zaškrtněte **Povolit dvoustupňové ověřování**. V mobilní aplikaci naskenujte QR kód zobrazený ve svém profilu nebo ručně zadejte klíč pod ním. QR kód a klíč na snímku slouží pouze jako příklad.

![Nastavení dvoustupňového ověřování s poli pro aktuální heslo a kód z nového zařízení](2fa_part_4.png)

Zadejte **aktuální heslo do WebJETu** a **šestimístný kód z nové aplikace**. Pokud správce nastavil `2factorAuthAllowEnrollmentWithoutPassword=true`, pole pro heslo se nezobrazí. Kód z aplikace zadejte vždy.

Nastavení potvrďte tlačítkem **OK**. Na dokončení nastavení máte 10 minut od zobrazení QR kódu. Pokud čas vyprší, obnovte stránku a naskenujte nový QR kód.

### Výměna zařízení a vypnutí ověřování

Pokud přecházíte na nový telefon, ponechte si přístup k původní aplikaci. V nastavení dvoustupňového ověřování klikněte na **Vyměnit zařízení**. Naskenujte QR kód novým telefonem, zadejte kódy z původního i nového zařízení a klikněte na **OK**. Původní nastavení zůstává platné až do potvrzení změny.

Chcete-li dvoustupňové ověřování vypnout, zrušte zaškrtnutí možnosti **Povolit dvoustupňové ověřování**, zadejte kód z aktuálního zařízení a klikněte na **OK**. Pokud je ověřování povinné, můžete zařízení vyměnit, ale ověřování nelze vypnout.

### Přihlášení se zadáním kódu

Při následujícím přihlášení zadáte své standardní přihlašovací údaje

![](2fa_part_5.png)

a pokud se **dvoustupňové ověřování** úspěšně nastavilo, po zadání jména a hesla budete ještě vyzváni k zadání kódu z autentifikační aplikace.

![](2fa_part_6.png)

Může nastat situace, kdy zadanému kód vyprší platnost, než se stihnete přihlásit. V takovém případě musíte zadat nový kód vygenerovaný aplikací.

![](2fa_part_7.png)

Zadáte-li platný kód, budete úspěšně přihlášeni.

### Ztráta mobilního zařízení

Při ztrátě zařízení můžete ztratit přístup k účtu, proto doporučujeme v aplikaci nastavit zálohování dat pro jejich jednoduchou obnovu na novém zařízení. Pokud používáte více zařízení, je možné QR kód při nastavení dvou faktorové autentizace přidat do více zařízení, nebo různých aplikací najednou.
