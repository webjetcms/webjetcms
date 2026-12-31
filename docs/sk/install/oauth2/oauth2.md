# OAuth2 Autentifikácia v WebJET CMS

WebJET CMS podporuje OAuth2 autentifikáciu pre prihlasovanie používateľov prostredníctvom externých poskytovateľov ako sú Google, Facebook, GitHub, Keycloak a ďalších. Konfigurácia sa číta pri inicializácii WebJET CMS, po zmene hodnôt alebo prvotnom nastavení je potrebné reštartovať aplikačný server.

Pri prihlásení cez OAuth2 overí identitu používateľa externý poskytovateľ. WebJET CMS podľa jedinečného e-mailu vyhľadá lokálny používateľský profil, v ktorom eviduje skupiny a oprávnenia. Pri zapnutej synchronizácii priraďuje skupiny podľa zhody názvov. Pri vstupe do administrácie určuje administrátorské práva podľa členstva v skupine nastavenej v `NTLMAdminGroupName`.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/q8xs3qDq-G4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Firemné SSO a prihlásenie lokálnym heslom

Ak zamestnanci a zákazníci používajú rôzne systémy správy identít (IAM), každý zaregistrujte ako samostatného poskytovateľa v `oauth2_clients`. V `oauth2_clientsIncludeAdmin` určte, cez ktorých poskytovateľov sa môžu prihlásiť administrátori. V `oauth2_clientsIncludeUser` vyberte poskytovateľov, ktorých prihlasovacia stránka ponúkne zákazníkom. [Príklad oddelenia zamestnancov a zákazníkov v Keycloaku](#interný-a-zákaznícky-realm-v-keycloaku)

**Zapnutie OAuth2 ponechá prihlásenie lokálnym heslom aktívne.** Platí to aj pri automatickom presmerovaní z prihlasovacej stránky administrácie cez `oauth2_adminLogonAutoRedirect`.

Lokálny profil je potrebný aj pri firemnom SSO. Ak WebJET CMS nájde profil s rovnakým e-mailom, použije ho a ponechá mu doterajšie heslo. Ak vytvára nový profil, vygeneruje mu náhodné 32-znakové heslo. Firemné heslo sa z Keycloaku do WebJET CMS neprenáša. Štandardná obnova hesla vo WebJET CMS umožňuje používateľovi nastaviť si lokálne heslo aj po zapnutí OAuth2.

Ak firemná politika povoľuje **iba prihlásenie cez SSO**, v súčasnej verzii treba lokálne prihlásenie zakázať projektovou úpravou. Napríklad vlastný serverový filter môže odmietnuť prihlásenie lokálnym heslom v administrácii aj v zákazníckej zóne. Obnovu hesla v takom nasadení povoľte iba u poskytovateľa identity.

Pre obe zóny je v [pláne vývoja na rok 2027](../../ROADMAP.md#2027) spoločný prepínač. Po jeho implementácii bude môcť správca vynútiť výhradné prihlásenie cez firemné OAuth2 priamo v konfigurácii CMS. Aj v tomto režime bude WebJET potrebovať lokálny používateľský profil na evidenciu skupín a oprávnení.

Pre REST služby vypnite HTTP Basic odstránením hodnoty `basic` zo zoznamu `springSecurityAllowedAuths`. Ak politika vylučuje aj prístup cez API kľúč, odstráňte aj hodnotu `api-token`. Prihlásenie lokálnym prístupovým kľúčom vypnete nastavením `password_passKeyEnabled=false`. Po zmene nastavení reštartujte aplikačný server.

Ak firma používa Active Directory s protokolom Kerberos, overenie cez Kerberos/SPNEGO môže zabezpečiť Keycloak. WebJET CMS v tejto integrácii komunikuje s Keycloakom cez OpenID Connect (OIDC). [Nastavenie Kerberos v Keycloaku](https://www.keycloak.org/docs/latest/server_admin/#_kerberos)

## Konfigurácia

### Základná konfigurácia

Pre aktiváciu OAuth2 je potrebné nastaviť konfiguračnú premennú:

```properties
oauth2_clients=google,facebook,keycloak
```

Ak potrebujete zobraziť rôznych poskytovateľov v administrácii alebo v zákazníckej zóne môžete nastaviť `oauth2_clientsIncludeAdmin` a `oauth2_clientsIncludeUser`:

```properties
oauth2_clientsIncludeAdmin=keycloak
oauth2_clientsIncludeUser=google,facebook
```

v takomto prípade sa pre administráciu zobrazí iba `keycloak` a pre zákaznícku zónu `google` a `facebook`. Zadaný poskytovatelia musia byť nakonfigurovaní v `oauth2_clients` aby sa zobrazili v prihlasovacej stránke. Predvolene je nastavená hodnota `*`, čo znamená že sa zobrazí každý nakonfigurovaný poskytovateľ.

Hodnota `oauth2_clientsIncludeAdmin` sa vynucuje aj pri samotnom prihlásení, nielen pri zobrazení tlačidiel. Cez poskytovateľa, ktorý v nej nie je uvedený, sa nie je možné prihlásiť do administrácie a v zákazníckej zóne sa cez neho neprihlási ani používateľ s admin právami.

!> **Upozornenie:** ak používate poskytovateľa, v ktorom si môže účet vytvoriť ktokoľvek (napr. zákaznícky Keycloak realm, Google, Facebook), nastavte `oauth2_clientsIncludeAdmin` len na poskytovateľov pre administrátorov. Hodnota `*` aj prázdna hodnota povoľujú pre administráciu všetky nakonfigurované registrácie. [Príklad oddelenia interného a zákazníckeho realmu](#interný-a-zákaznícky-realm-v-keycloaku)

WebJET páruje účty podľa e-mailu a pri prihlásení vyžaduje `email_verified=true`. Ak poskytovateľ atribút neposiela a vlastníctvo adresy overuje iným spôsobom, môžete uviesť ID jeho registrácie v `oauth2_clientsAllowMissingEmailVerified`. Viaceré ID oddeľte čiarkou. Zoznam je predvolene prázdny. Ak poskytovateľ pošle `false` alebo neplatnú hodnotu, WebJET prihlásenie odmietne aj pri uvedenej registrácii.

### Preddefinovaní poskytovatelia

Pre preddefinovaných poskytovateľov stačí nastaviť `clientId` a `clientSecret`. V premennej `oauth2_{provider}DefaultGroups` môžete pre každého poskytovateľa zadať ID skupín používateľov oddelené čiarkou (napr. `1,3`). WebJET CMS ich priradí iba pri vytvorení používateľa. Ak má poskytovateľ zapnutú synchronizáciu členstva, už pri tom istom prihlásení môže tieto priradenia nahradiť podľa údajov od poskytovateľa. [Synchronizácia skupín](#synchronizácia-skupín)

#### Google

```properties
oauth2_googleClientId=your-google-client-id
oauth2_googleClientSecret=your-google-client-secret
oauth2_googleDefaultGroups=1,2
```

Požadované hodnoty získate cez [Google API Console](https://console.developers.google.com/) v sekcii Credentials. Pri registrácii OAuth2 klienta u Google je nutné nastaviť redirect URI vo formáte `https://your-domain.com/login/oauth2/code/google`.

#### Facebook

Pri prihlásení cez Facebook si WebJET predvolene vyžiada polia `id`, `name` a `email`. V odpovedi preto chýba `email_verified` a WebJET prihlásenie odmietne. Výnimku povoľte iba vtedy, ak máte overené, že vaša integrácia potvrdzuje vlastníctvo e-mailovej adresy iným spôsobom.

Ak už prihlásenie cez Facebook používate, v administrácii otvorte **Nastavenia → Konfigurácia** a nastavte premennú `oauth2_clientsAllowMissingEmailVerified` na hodnotu `facebook`.

**Príklad pre zákaznícku zónu.** Administrátori sa už prihlasujú cez `keycloak` a zákazníkom chcete pridať prihlásenie cez Facebook. Vo Facebook aplikácii nastavte návratovú adresu `https://vasa-domena.sk/login/oauth2/code/facebook` s vlastnou doménou. Hodnoty `App ID` a `App Secret` skopírujte z nastavení aplikácie. [Facebook for Developers](https://developers.facebook.com/docs/facebook-login)

Vo WebJETe nastavte tieto konfiguračné premenné a po pridaní registrácie reštartujte aplikačný server.

```properties
oauth2_clients=keycloak,facebook
oauth2_clientsIncludeAdmin=keycloak
oauth2_clientsIncludeUser=facebook
oauth2_facebookClientId=<App ID>
oauth2_facebookClientSecret=<App Secret>
oauth2_clientsAllowMissingEmailVerified=facebook
```

Pri tomto nastavení môže `email_verified` chýbať iba pri prihlásení cez Facebook. Pri prihlásení cez Keycloak WebJET vyžaduje `email_verified=true`. Ak chcete nových zákazníkov z Facebooku zaradiť napríklad do skupín s ID 1 a 3, pridajte `oauth2_facebookDefaultGroups=1,3`.

#### GitHub

```properties
oauth2_githubClientId=your-github-client-id
oauth2_githubClientSecret=your-github-client-secret
oauth2_githubDefaultGroups=1,4
```

#### Okta

```properties
oauth2_oktaClientId=your-okta-client-id
oauth2_oktaClientSecret=your-okta-client-secret
oauth2_oktaDefaultGroups=1,5
```

### Iný OAuth2 poskytovateľ

Pre vlastných poskytovateľov (napríklad `Keycloak`) je potrebné nastaviť všetky `OAuth2` parametre. Meno konfiguračnej premennej sa tvorí dynamicky z názvu poskytovateľa (napríklad `keycloak`):

```properties
oauth2_keycloakClientId=webjetcms-client
oauth2_keycloakClientSecret=your-client-secret
oauth2_keycloakAuthorizationUri=https://keycloak.local/realms/your-realm/protocol/openid-connect/auth
oauth2_keycloakTokenUri=https://keycloak.local/realms/your-realm/protocol/openid-connect/token
oauth2_keycloakUserInfoUri=https://keycloak.local/realms/your-realm/protocol/openid-connect/userinfo
oauth2_keycloakJwkSetUri=https://keycloak.local/realms/your-realm/protocol/openid-connect/certs
oauth2_keycloakIssuerUri=https://keycloak.local/realms/your-realm
oauth2_keycloakUserNameAttributeName=email
oauth2_keycloakScopes=openid,profile,email
oauth2_keycloakClientName=Keycloak
```

Ak by ste použili poskytovateľa s názvom `myprovider`, museli by ste nastaviť premenné s prefixom `oauth2_myprovider...`. Viete mať takto v systéme nastavených aj viacerých OAuth2 poskytovateľov súčasne (napríklad `keycloak-admins`, `keycloak-users`), každý s vlastnou konfiguráciou.

### Podporované OAuth2 atribúty

WebJET CMS pri OAuth2 autentifikácii extrahuje nasledujúce atribúty z OAuth2/OIDC providera:

#### Základné používateľské atribúty

- `email` - **Povinný** - Email používateľa (musí byť jedinečný)
- `given_name` - Krstné meno používateľa
- `family_name` - Priezvisko používateľa
- `preferred_username` - **Predvolený** atribút pre login (štandardný OIDC atribút, konfigurovateľný cez `oauth2_usernameAttribute`)
- `picture` - URL adresa profilového obrázku (ak je poskytovaný)

#### Atribúty pre skupiny a práva

Pre synchronizáciu skupín (iba pre nakonfigurovaných poskytovateľov v `oauth2_clientsWithPermissions`):

- `groups` - Jednoduchý zoznam skupín
- `roles` - Jednoduchý zoznam rolí
- `group_membership` - Alternatívny názov pre skupiny
- `resource_access.<client>.roles` - Keycloak client-specific roles
- `realm_access.roles` - Keycloak realm roles
- Spring Security authorities - Automaticky extrahované z autentifikácie

**Pravidlá pre extrakciu prihlasovacieho mena:**

1. **Prednostný atribút**: Hodnota konfiguračnej premennej `oauth2_usernameAttribute` (predvolene `preferred_username`) - ak je poskytnutý OAuth2 serverom, použije sa pre login
2. **Fallback**: Časť emailu pred zavináčom - ak atribút nie je dostupný

**Príklady:**

- Keycloak poskytuje `preferred_username: "john.doe"` - login bude `john.doe`
- Google neposkytuje `preferred_username` - login bude časť pred @ z emailu (napr. `john.doe` z `john.doe@gmail.com`)
- Ak je nastavené `oauth2_usernameAttribute=sub`, použije sa atribút `sub` namiesto `preferred_username`

Ak pri vytvorení nového používateľa existuje konflikt prihlasovacieho mena (napr. `john.doe` už existuje), použije sa emailová adresa ako prihlasovacie meno, aby sa predišlo chybe a umožnilo prihlásenie. Ak aj takéto konto existuje, vytvorí sa nové konto `oauth2.google.XXXXXX` kde `XXXXXX` je náhodný alfanumerický reťazec.

### Konfigurácia atribútu pre login (username)

Názov OAuth2 atribútu používaného pre login používateľa je konfigurovateľný:

```properties
oauth2_usernameAttribute=preferred_username
```

Ak premenná nie je nastavená, použije sa predvolená hodnota `preferred_username` (štandardný OIDC atribút). Hodnota tejto premennej určuje, z ktorého atribútu OAuth2 tokenu sa načíta login. Ak daný atribút v tokene neexistuje, použije sa ako fallback časť emailu pred zavináčom.

### Redirect URI

Pre všetkých poskytovateľov sa automaticky nastavuje redirect URI:

```text
{baseUrl}/login/oauth2/code/{registrationId}
```

Príklad: `https://your-domain.com/login/oauth2/code/google`

## Synchronizácia používateľov

### Vytvorenie nového používateľa

Ak pre e-mail od poskytovateľa ešte neexistuje profil a WebJET CMS môže vytvoriť nového používateľa, vykoná tieto kroky.

1. **Extrakcia údajov** - Z OAuth2 atribútov sa extrahuje email, meno, priezvisko a prihlasovacie meno (username)
2. **Vytvorenie používateľa** - Vytvorí sa nový používateľ v WebJET databáze
3. **Nastavenie prihlasovacieho mena** - Prihlasovacie meno sa nastaví prednostne z atribútu určeného konfiguračnou premennou `oauth2_usernameAttribute` (predvolene `preferred_username`), ak nie je dostupný použije sa časť emailu pred zavináčom
4. **Autorizácia** - Používateľ sa označí ako autorizovaný

Pri prihlásení do administrácie sa nový používateľ vytvorí iba pre poskytovateľa uvedeného v `oauth2_clientsWithPermissions`. Pre ostatných poskytovateľov by nový používateľ nikdy nezískal admin práva, preto sa nevytvorí a prihlásenie skončí chybou `accessDenied`.

Vytvorenie používateľa prebieha v `AbstractOAuth2SuccessHandler.createNewUserFromOAuth2()`:

```java
UserDetails userDetails = new UserDetails();
userDetails.setEmail(email);
userDetails.setFirstName(givenName);
userDetails.setLastName(familyName);

// Nastav prihlasovacie meno - prednostne z username atribútu, inak použij email pred zavináčom
String usernameAttr = getUsernameAttribute(); // oauth2_usernameAttribute alebo default "preferred_username"
String username = oauth2User.getAttribute(usernameAttr);
String login;
if (username != null && !username.trim().isEmpty()) {
    login = username;
} else {
    login = email.contains("@") ? email.substring(0, email.indexOf("@")) : email;
}
userDetails.setLogin(login);
userDetails.setAuthorized(true);
userDetails.setPassword(Password.generateStringHash(32));
boolean isUserSaved = UsersDB.saveUser(userDetails);
```

**Podporované atribúty pre login:**

- Konfigurovateľné cez `oauth2_usernameAttribute` (predvolene `preferred_username` - štandardný OIDC atribút)
- Fallback: časť emailu pred zavináčom

### Aktualizácia existujúceho používateľa

Pre existujúcich používateľov sa aktualizujú:

- Meno a priezvisko (ak sa zmenili v OAuth2 provideri)
- Login (ak OAuth2 provider poskytuje atribút definovaný v `oauth2_usernameAttribute` / predvolene `preferred_username` a ten sa zmenil)
- Skupinové priradenia (iba pre nakonfigurovaných poskytovateľov v `oauth2_clientsWithPermissions`)

Aktualizácia prebieha v `AbstractOAuth2SuccessHandler.updateExistingUserFromOAuth2()`.

## Synchronizácia skupín

WebJET CMS podporuje riadenie prístupu podľa rolí (RBAC). V centrálnom IAM, napríklad v Keycloaku, správca rozhoduje, kto má ktorú rolu alebo členstvo v skupine. Pri prihlásení cez poskytovateľa uvedeného v `oauth2_clientsWithPermissions` WebJET CMS podľa prijatých názvov aktualizuje členstvo používateľa vo svojich skupinách.

**Obsah skupiny práv spravuje správca vo WebJET CMS.** Určuje napríklad, ktoré aplikácie smie redaktor používať a ktoré stránky alebo priečinky môže upravovať. Integrácia OAuth2 z IAM neimportuje definície skupín ani zoznam ich oprávnení. Pri vyhodnocovaní prístupu WebJET CMS zohľadňuje aj individuálne práva nastavené priamo používateľovi. [Nastavenie skupín práv](../../admin/users/perm-groups.md)

### Rozdiely medzi Admin a User zónou

| Kde sa používateľ prihlasuje | Členstvo, ktoré WebJET CMS synchronizuje | Oprávnenie na vstup do administrácie |
| --- | --- | --- |
| Administrácia | Skupiny používateľov aj skupiny práv | Pri synchronizácii porovná prijaté názvy s nastaveným `NTLMAdminGroupName`. Na vstup používateľ potrebuje administrátorské oprávnenie. |
| Zákaznícka zóna | Iba skupiny používateľov, napríklad pre prístup do neverejnej časti webu | Pri tomto prihlásení WebJET CMS príznak administrátora ani členstvo v skupinách práv nemení. |

### Konfigurácia synchronizácie práv

Do `oauth2_clientsWithPermissions` zadajte ID registrácií poskytovateľov, ktorí majú určovať členstvo používateľov v skupinách. Predvolená hodnota je `keycloak`. Viaceré ID oddeľte čiarkou.

```properties
oauth2_clientsWithPermissions=keycloak,okta
```

Pri prihlásení cez poskytovateľa mimo zoznamu WebJET CMS synchronizáciu členstva preskočí.

### Detekcia poskytovateľa

Provider ID sa získava v `AbstractOAuth2SuccessHandler.getProviderId()`:

```java
protected String getProviderId(Authentication authentication) {
    if (authentication instanceof OAuth2AuthenticationToken) {
        OAuth2AuthenticationToken oauth2Token = (OAuth2AuthenticationToken) authentication;
        return oauth2Token.getAuthorizedClientRegistrationId();
    }
    return null;
}
```

Kontrola či sa majú synchronizovať práva prebieha v `AbstractOAuth2SuccessHandler.shouldSyncPermissions()`:

```java
protected boolean shouldSyncPermissions(String providerId) {
    if (providerId == null) return false;
    String configuredProviders = Constants.getString("oauth2_clientsWithPermissions");
    if (Tools.isEmpty(configuredProviders)) return false;
    List<String> providers = List.of(Tools.getTokens(configuredProviders, ","));
    return providers.contains(providerId);
}
```

### Extrakcia skupín

Extrakcia skupín prebieha v `AbstractOAuth2SuccessHandler.extractGroupsFromOAuth2()` a podporuje rôzne formáty:

1. **Základné atribúty**: `groups`, `roles`, `group_membership`
2. **Keycloak realm_access**: `realm_access.roles`
3. **Keycloak resource_access**: `resource_access.{client}.roles`
4. **Spring Security authorities**: Automaticky extrahované role (s odstránením prefixu `ROLE_`)

```java
// Príklad štruktúry Keycloak tokenov
{
  "realm_access": {
    "roles": ["admin", "user"]
  },
  "resource_access": {
    "webjetcms-client": {
      "roles": ["webjet-admin", "content-editor"]
    }
  }
}
```

Pomocné metódy pre extrakciu:

- `extractFromAttribute()` - extrahuje z jednoduchých atribútov
- `extractFromResourceAccess()` - extrahuje z Keycloak `resource_access`
- `extractFromRealmAccess()` - extrahuje z Keycloak `realm_access`
- `extractRolesFromClientResource()` - extrahuje role z konkrétneho klienta
- `extractRolesFromRolesObject()` - pomocná metóda pre extrakciu z roles objektu

### Mapovanie skupín

WebJET CMS porovná každý prijatý názov skupiny alebo roly s názvami existujúcich skupín. Musí sa zhodovať celý názov vrátane veľkosti písmen. Ak v administrácii nájde skupinu používateľov aj skupinu práv s rovnakým názvom, priradí používateľa do oboch. Neznámy názov novú skupinu nevytvorí.

Zmeny členstva v IAM sa prejavia pri ďalšom prihlásení cez OAuth2 do príslušnej zóny. WebJET CMS nahradí doterajšie členstvá synchronizovaných typov podľa aktuálnych zhôd vrátane členstiev predtým pridaných ručne. Ak z atribútov a oprávnení Spring Security nezíska žiadny názov, synchronizáciu preskočí. Ak získa názvy, ale žiadny sa nezhoduje s lokálnou skupinou, doterajšie členstvá synchronizovaných typov odstráni.

**Admin zóna** (`OAuth2AdminSuccessHandler.synchronizeUserGroups()`):

```java
// Odstránenie zo všetkých existujúcich skupín
removeAllGroupAssignments(userDetails); // odstráni user groups + permission groups

// Pridanie do nových user groups
for (UserGroupDetails group : newUserGroups) {
    userDetails.addToGroup(group.getUserGroupId());
}
UsersDB.saveUser(userDetails);

// Pridanie do permission groups
for (PermissionGroupBean group : newPermissionGroups) {
    UsersDB.addUserToPermissionGroup(userDetails.getUserId(), group.getUserPermGroupId());
}
```

**User zóna** (`OAuth2UserSuccessHandler.synchronizeUserGroups()`):

```java
// Odstránenie zo všetkých existujúcich skupín (iba user groups)
removeAllGroupAssignments(userDetails);

// Pridanie do nových user groups
for (UserGroupDetails group : newUserGroups) {
    userDetails.addToGroup(group.getUserGroupId());
}
UsersDB.saveUser(userDetails);
// Permission groups sa nesynchronizujú
```

## Admin práva

### Automatické nastavenie admin práv (iba admin zóna)

Pre nakonfigurovaných OAuth2 poskytovateľov (definovaných v `oauth2_clientsWithPermissions`) sa admin práva nastavujú automaticky v **admin zóne** na základe konfiguračnej premennej:

```properties
NTLMAdminGroupName=admin
```

Keď WebJET CMS pri synchronizácii nájde medzi prijatými názvami hodnotu `NTLMAdminGroupName`, povolí používateľovi vstup do administrácie. Ak má zoznam názvov, ale táto hodnota v ňom chýba, oprávnenie na vstup odoberie. Pri prázdnom nastavení `NTLMAdminGroupName` alebo prázdnom zozname názvov ponechá doterajší príznak administrátora. Na samotné porovnanie s `NTLMAdminGroupName` netreba vytvoriť rovnomennú lokálnu skupinu.

**Dôležité**: Admin práva sa kontrolujú po synchronizácii skupín. Ak používateľ nemá admin práva, prihlásenie do admin zóny je zamietnuté s chybou `accessDenied`.

**User zóna**: `OAuth2UserSuccessHandler` **nenastavuje** admin práva - toto je určené iba pre admin zónu.

## Bezpečnostné aspekty

### Obmedzenia OAuth2 procesov

1. **Konfigurovateľná synchronizácia** - Synchronizácia skupín a admin práv funguje iba pre OAuth2 poskytovateľov nakonfigurovaných v `oauth2_clientsWithPermissions`
2. **Email validácia** - Každý používateľ musí mať platný email atribút
3. **Jedinečnosť e-mailu** - Ak databáza nájde pre e-mail viac účtov, WebJET odmietne prihlásenie ešte pred vytvorením alebo aktualizáciou používateľa. Odporúčanie pre správcu nájdete v časti [Bezpečnostné testy](../../sysadmin/pentests/README.md#jedinečnosť-e-mailu-pri-prihlásení-cez-oauth2).
4. **Overený e-mail** - Poskytovateľ musí potvrdiť vlastníctvo e-mailovej adresy. Atribút `email_verified` môže chýbať iba pri registráciách uvedených v `oauth2_clientsAllowMissingEmailVerified`.
5. **Presná zhoda emailu** - Vyhľadanie v databáze nerozlišuje diakritiku (napr. PostgreSQL alebo MariaDB s kolaciou `utf8mb4_general_ci`). Prihlásenie sa preto odmietne, ak sa email nájdeného používateľa líši od emailu z OAuth2 inak ako veľkosťou písmen
6. **Poskytovatelia pre administráciu** - Pri prihlásení do administrácie cez OAuth2 WebJET CMS akceptuje iba poskytovateľov povolených v `oauth2_clientsIncludeAdmin`.
7. **Dvojstupňové overovanie administrátora** – Po prihlásení cez OAuth2 si WebJET vyžiada kód aj pri vstupe cez zákaznícku zónu, ak má administrátor na účte zapnuté dvojstupňové overovanie. Pri `isGoogleAuthRequiredForAdmin=true` WebJET vyžaduje kód od každého administrátora. Ak účet ešte nemá spárovaný autentifikátor, WebJET zobrazí QR kód na jeho nastavenie. Táto kontrola platí aj vtedy, keď druhý faktor vyžaduje samotný Keycloak. [Nastavenie dvojstupňového overovania na účte](../../redactor/admin/logon.md#nastavenie-dvojstupňového-overovania)

### Spracovanie chýb

OAuth2 integrácia obsahuje dva typy spracovania chýb:

**1. Chyby pri autentifikácii** (`OAuth2DynamicErrorHandler`):

Spracováva chyby, ktoré nastanú počas OAuth2 autentifikácie (napr. neplatný token, server error):

```java
public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                    AuthenticationException exception) throws IOException {
    // Určí či ide o admin alebo user prihlásenie
    boolean isAdminLogin = OAuth2LoginHelper.isAdminLogin(request);

    // Získa kód chyby z výnimky
    String errorCode = getErrorCodeFromException(exception);

    Logger.error(OAuth2DynamicErrorHandler.class, "OAuth2 authentication failed - isAdminLogin: " + isAdminLogin + ", error: " + errorCode);

    // Nastaví chybu a presmeruje
    OAuth2LoginHelper.handleError(request, response, errorCode, isAdminLogin);
}
```

**Mapovanie chýb na kódy:**

| Výnimka | Kód chyby |
| --------- | ---------- |
| `OAuth2AuthorizationCodeRequestTypeNotSupported` | `oauth2_provider_not_configured` |
| `OAuth2AuthenticationException` s `invalid_token`/`invalid_grant` | `oauth2_invalid_token` |
| `OAuth2AuthenticationException` s `access_denied` | `oauth2_access_denied` |
| `OAuth2AuthenticationException` s `server_error` | `oauth2_server_error` |
| `AuthorizationRequestNotFoundException` | `oauth2_authorization_request_not_found` |
| `ClientAuthorizationException` | `oauth2_client_authorization_failed` |
| Ostatné | `oauth2_authentication_failed` |

**2. Chyby v Success Handlers** (`handleError`):

Spoločná metóda v `AbstractOAuth2SuccessHandler` využívajúca `OAuth2LoginHelper`:

```java
// Pomocná metóda pre spracovanie OAuth2 chýb
protected void handleError(HttpServletRequest request, HttpServletResponse response,
                          String errorCode, String redirectUrl) throws IOException {
    HttpSession session = request.getSession();
    session.setAttribute("oauth2_logon_error", errorCode);
    response.sendRedirect(redirectUrl);
}
```

**Admin zóna** (`OAuth2AdminSuccessHandler`):

```java
// Chyby sa uložia do session a používateľ je presmerovaný na /admin/logon/
handleError(request, response, "oauth2_email_not_found", "/admin/logon/");
handleError(request, response, "oauth2_user_create_failed", "/admin/logon/");
handleError(request, response, "oauth2_exception", "/admin/logon/");

// Špeciálna chyba pre chýbajúce admin práva
if (!userDetails.isAdmin()) {
    session.setAttribute("oauth2_logon_error", "accessDenied");
    response.sendRedirect("/admin/logon/");
}
```

**User zóna** (`OAuth2UserSuccessHandler`):

```java
// Chyby sa uložia do session a používateľ je presmerovaný na /
handleError(request, response, "oauth2_email_not_found", "/");
handleError(request, response, "oauth2_user_create_failed", "/");
handleError(request, response, "oauth2_exception", "/");
```

### Spracovanie chýb v AdminLogonController

AdminLogonController číta chyby zo session a zobrazuje príslušné chybové hlášky:

```java
// Spracuj OAuth2 chyby zo session
String oauth2LogonError = (String)session.getAttribute("oauth2_logon_error");
if (oauth2LogonError != null) {
    Prop prop = Prop.getInstance(request);
    String errorMessage = switch (oauth2LogonError) {
        case "accessDenied" -> prop.getText("logon.err.noadmin");
        case "oauth2_email_not_found" -> prop.getText("logon.err.oauth2_email_not_found");
        case "oauth2_user_create_failed" -> prop.getText("logon.err.oauth2_user_create_failed");
        case "oauth2_exception" -> prop.getText("logon.err.oauth2_exception");
        case "oauth2_email_not_verified" -> prop.getText("logon.err.oauth2_email_not_verified");
        case "oauth2_login_not_allowed" -> prop.getText("logon.err.oauth2_login_not_allowed");
        default -> prop.getText("logon.err.oauth2_unknown");
    };
    model.addAttribute("errors", errorMessage);
    session.removeAttribute("oauth2_logon_error"); // Odstránenie po zobrazení
}
```

**Typy chýb:**

- `oauth2_email_not_found` - OAuth2 provider nevrátil email atribút
- `oauth2_user_create_failed` - Zlyhalo vytvorenie nového používateľa v databáze
- `oauth2_exception` - Všeobecná chyba počas OAuth2 procesu
- `accessDenied` - Používateľ nemá admin práva po synchronizácii práv, alebo neexistuje a poskytovateľ nesynchronizuje práva
- `oauth2_email_not_verified` - Atribút `email_verified` má hodnotu `false` alebo neplatnú hodnotu, prípadne chýba a registrácia nemá povolenú výnimku.
- `oauth2_login_not_allowed` - Poskytovateľ nemá povolené prihlásenie do administrácie, databáza našla viac účtov pre rovnaký e-mail alebo sa e-mail nájdeného používateľa líši od e-mailu z OAuth2 aj po zohľadnení veľkosti písmen.

### Prekladové kľúče

Pre správne zobrazenie chybových hlášok je potrebné mať definované nasledujúce prekladové kľúče v `text.properties` súboroch:

```properties
logon.err.noadmin=Zadaný používateľ nie je administrátor systému
logon.err.oauth2_email_not_found=OAuth2 prihlásenie zlyhalo: email sa nepodarilo získať
logon.err.oauth2_user_create_failed=OAuth2 prihlásenie zlyhalo: nepodarilo sa vytvoriť používateľa
logon.err.oauth2_exception=OAuth2 prihlásenie zlyhalo: vyskytla sa neočakávaná chyba
logon.err.oauth2_unknown=OAuth2 prihlásenie zlyhalo: neznáma chyba
logon.err.oauth2_email_not_verified=OAuth2 prihlásenie zlyhalo: poskytovateľ neoveril e-mailovú adresu
logon.err.oauth2_login_not_allowed=OAuth2 prihlásenie zlyhalo: prihlásenie týmto spôsobom nie je povolené
```

## OAuth2 Login Helper

`OAuth2LoginHelper` je pomocná trieda so zdieľanou funkcionalitou pre OAuth2 spracovanie. Poskytuje:

### Detekcia typu prihlásenia

```java
// Zistí, či ide o admin prihlásenie (na základe session atribútu)
boolean isAdminLogin = OAuth2LoginHelper.isAdminLogin(request);

// Zistí typ prihlásenia a odstráni session atribút (jednorazové použitie)
boolean isAdminLogin = OAuth2LoginHelper.isAdminLoginAndClear(request);
```

### Spracovanie chýb

```java
// Nastaví chybu do session a presmeruje podľa typu prihlásenia
OAuth2LoginHelper.handleError(request, response, "oauth2_error_code", isAdminLogin);

// Alebo s explicitnou redirect URL
OAuth2LoginHelper.handleError(request, response, "oauth2_error_code", "/custom/redirect/");
```

### Redirect URL konštanty

```java
OAuth2LoginHelper.getAdminRedirectUrl();  // "/admin/logon/"
OAuth2LoginHelper.getUserRedirectUrl();   // "/"
OAuth2LoginHelper.getErrorRedirectUrl(isAdminLogin);  // Podľa typu
```

## OAuth2 Dynamic Success Handler

### Princíp fungovania

`OAuth2DynamicSuccessHandler` rozhoduje, ktorý handler použiť na základe session atribútu `oauth2_is_admin_section` pomocou `OAuth2LoginHelper`:

```java
public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                    Authentication authentication) throws IOException {
    // Použije helper na zistenie typu prihlásenia a vyčistí session atribút
    boolean isAdminLogin = OAuth2LoginHelper.isAdminLoginAndClear(request);

    Logger.debug(OAuth2DynamicSuccessHandler.class, "OAuth2 login detected - isAdminLogin: " + isAdminLogin);

    if (isAdminLogin) {
        adminHandler.onAuthenticationSuccess(request, response, authentication);
    } else {
        userHandler.onAuthenticationSuccess(request, response, authentication);
    }
}
```

### Nastavenie session atribútu

**Admin zóna**: `AdminLogonController.showLogonForm()` nastavuje:

```java
session.setAttribute("oauth2_is_admin_section", true);
```

**User zóna**: Logon controller pre zákaznícku zónu nastavuje `false` alebo nenastavuje nič (default je user handler).

## Prihlasovacia stránka

### Zobrazenie OAuth2 tlačidiel

OAuth2 tlačidlá sa zobrazujú automaticky ak je nastavená konfiguračná premenná `oauth2_clients`:

```jsp
<c:if test="${isOAuth2Enabled}">
    <c:forEach var="url" items="${logonUrls}">
        <div class="form-group">
            <button type="button" name="oauth2-login-submit"
                    class="btn btn-primary"
                    onclick="window.location.href='${url.value}'">
                <iwcm:text key="button.oauth2Login"/> ${url.key}
                <i class="ti ti-arrow-right"></i>
            </button>
        </div>
    </c:forEach>
</c:if>
```

Na automatické presmerovanie z prihlasovacej stránky administrácie nastavte `oauth2_adminLogonAutoRedirect` na zobrazovaný názov klienta. Napríklad pri `oauth2_keycloakClientName=Keycloak Login` zadajte `oauth2_adminLogonAutoRedirect=Keycloak Login`. Rozsah tohto nastavenia vysvetľuje časť [Firemné SSO a prihlásenie lokálnym heslom](#firemné-sso-a-prihlásenie-lokálnym-heslom).

### Generovanie OAuth2 URL

`AdminLogonController` automaticky generuje OAuth2 URL pre všetkých nakonfigurovaných poskytovateľov:

```java
if (Tools.isNotEmpty(Constants.getString("oauth2_clients")) && clientRegistrationRepository != null) {
    // Nastav explicitný atribút pre OAuth2 admin login
    session.setAttribute("oauth2_is_admin_section", true);

    // Ak adminAfterLogonRedirect neexistuje, nastav defaultnú hodnotu
    if (session.getAttribute("adminAfterLogonRedirect") == null) {
        session.setAttribute("adminAfterLogonRedirect", "/admin/");
    }

    // Generuj URL pre všetkých OAuth2 providerov
    clientRegistrations.forEach(registration ->
        oauth2AuthenticationUrls.put(registration.getClientName(),
            authorizationRequestBaseUri + "/" + registration.getRegistrationId()));
    model.addAttribute("logonUrls", oauth2AuthenticationUrls);
}
```

## Diagnostika a ladenie

### Logovanie

Pri úspešnom prihlásení cez OAuth2 do administrácie aj do zákazníckej zóny nájdete lokálne prihlasovacie meno v audite `USER_LOGON`. Tento záznam vzniká aj pri bežnej úrovni prevádzkového logovania `INFO`.

Pri riešení problémov so spárovaním účtu alebo so synchronizáciou skupín zapnite úroveň `DEBUG` pre balík `sk.iway.iwcm.system.spring.oauth2`. V logu uvidíte poskytovateľa, názvy prijatých atribútov, prihlasovacie meno po spárovaní účtu a výsledok mapovania skupín. WebJET do týchto správ nepridáva samostatné pole s e-mailom. Ak je prihlasovacím menom e-mailová adresa, objaví sa v diagnostike aj v audite. [Nastavenie úrovní logovania](../../sysadmin/audit/audit-log-levels.md)

Pri odmietnutí prihlásenia WebJET zapíše dôvod na úrovni `WARN` alebo `ERROR`, napríklad že poskytovateľ neoveril e-mail. Pri chybe autentifikácie od poskytovateľa sa do prevádzkového logu aj auditu `USER_LOGON` zapíše interný kód chyby, napríklad `oauth2_access_denied`. Text výnimky od poskytovateľa sa do týchto záznamov neprenáša.

### Časté problémy

1. **Chýbajúci email** - OAuth2 provider nevracia email atribút
   - Skontrolujte scopes: `openid,profile,email`
   - Chyba: `oauth2_email_not_found`

2. **Neplatná konfigurácia** - Chybné OAuth2 endpoint URL
   - Skontrolujte všetky URI v konfigurácii
   - Pre vlastných  poskytovateľov musia byť nastavené všetky parametre

3. **Skupiny sa nesynchronizujú** - Provider nie je nakonfigurovaný v `oauth2_clientsWithPermissions` alebo chybné názvy skupín
   - Skontrolujte `oauth2_clientsWithPermissions` konfiguráciu
   - Overte názvy skupín v WebJET vs OAuth2 provider
   - Pozrite logy na úrovni DEBUG pre detaily extrakcie skupín

4. **Redirect URI** - Nesprávne nastavený redirect URI u poskytovateľa
   - Formát: `{baseUrl}/login/oauth2/code/{registrationId}`
   - Príklad: `https://your-domain.com/login/oauth2/code/keycloak`

5. **Admin zóna vs User zóna** - Prihlásenie smeruje na nesprávny handler
   - Skontrolujte nastavenie `oauth2_is_admin_section` session atribútu
   - Admin logon stránka musí nastaviť tento atribút

6. **Chýbajúce admin práva** - Používateľ nemôže pristúpiť do admin zóny
   - Skontrolujte `NTLMAdminGroupName` konfiguráciu
   - Overte prítomnosť admin skupiny v OAuth2 groups
   - Chyba: `accessDenied`

## Príklady konfigurácie

### Keycloak s WebJET

**Vytvorenie klienta v Keycloak:**

- Client ID: `webjetcms-client`
- Client Protocol: `openid-connect`
- Access Type: `confidential`
- Valid Redirect URIs: `https://your-domain.com/login/oauth2/code/keycloak`
- Standard Flow Enabled: `ON`
- Direct Access Grants Enabled: `OFF` (odporúčané)

**Konfigurácia v WebJET:**

```properties
oauth2_clients=keycloak
oauth2_clientsWithPermissions=keycloak
oauth2_keycloakClientId=webjetcms-client
oauth2_keycloakClientSecret=generated-secret-from-keycloak
oauth2_keycloakAuthorizationUri=https://keycloak.local/auth/realms/webjet/protocol/openid-connect/auth
oauth2_keycloakTokenUri=https://keycloak.local/auth/realms/webjet/protocol/openid-connect/token
oauth2_keycloakUserInfoUri=https://keycloak.local/auth/realms/webjet/protocol/openid-connect/userinfo
oauth2_keycloakJwkSetUri=https://keycloak.local/auth/realms/webjet/protocol/openid-connect/certs
oauth2_keycloakIssuerUri=https://keycloak.local/auth/realms/webjet
oauth2_keycloakUserNameAttributeName=email
oauth2_keycloakScopes=openid,profile,email
oauth2_keycloakClientName=Keycloak Login
NTLMAdminGroupName=webjet-admin
```

**Skupiny v Keycloak:**

- Vytvorte skupiny s názvami zhodnými s WebJET skupinami
- Priraďte používateľov do príslušných skupín
- Admin skupina: `webjet-admin` (podľa NTLMAdminGroupName)
- Mapujte skupiny na token (Client Scopes - dedicated scope - Add mapper - Group Membership)

**Testovanie:**

- Prihláste sa cez OAuth2 na admin stránke: `https://your-domain.com/admin/logon/`
- Overte synchronizáciu skupín v admin rozhraní WebJET
- Skontrolujte logy pre detailné informácie o synchronizácii

### Interný a zákaznícky realm v Keycloaku

Ak sa editori prihlasujú na `admin.example.sk` a zákazníci na `www.example.sk`, v každom realme vytvorte samostatného klienta. Vo WebJETe použite pre interný realm registráciu `keycloak` a pre zákaznícky realm registráciu `keycloakpublic`.

```properties
oauth2_clients=keycloak,keycloakpublic
oauth2_clientsIncludeAdmin=keycloak
oauth2_clientsIncludeUser=keycloakpublic
oauth2_clientsWithPermissions=keycloak
```

WebJET ponúkne zákazníkom na prihlasovacej stránke `keycloakpublic`. Pri prihlásení účtu s administrátorskými právami cez OAuth2 akceptuje iba registráciu `keycloak`, a to aj pri vstupe cez zákaznícku zónu. Iba z tejto registrácie sa synchronizujú skupiny a práva.

V Keycloaku nastavte každému klientovi v poli **Valid Redirect URIs** iba presnú návratovú adresu jeho hosta. Názvy domén nahraďte vlastnými.

| Klient v Keycloaku | Valid Redirect URIs |
| --- | --- |
| Klient v internom realme | `https://admin.example.sk/login/oauth2/code/keycloak` |
| Klient v zákazníckom realme | `https://www.example.sk/login/oauth2/code/keycloakpublic` |

### Google OAuth2

```properties
oauth2_clients=google
oauth2_googleClientId=your-google-client-id.apps.googleusercontent.com
oauth2_googleClientSecret=your-google-client-secret
```

**Poznámka**: Pre Google OAuth2 sa **nesynchronizujú** skupiny, pretože Google nie je v `oauth2_clientsWithPermissions`. Pre synchronizáciu skupín je potrebné použiť poskytovateľa ako Keycloak alebo Okta.

### OAuth2 pre zákaznícku zónu (User logon)

Štandardný prihlasovací formulár si pre OAuth2 zapamätá adresu stránky v atribúte relácie `oauth2_user_redirect`. Pri prihlásení heslom sa naďalej použije presmerovanie podľa skupiny používateľa (`afterLogonRedirectGroup_4` pre skupinu s ID 4), prípadne `successUrl`. Ak návštevník otvoril chránený súbor, jeho adresa v `afterLogonRedirect` má prednosť pri oboch spôsoboch prihlásenia.

Ak máte vlastnú hodnotu konfiguračnej premennej `logonPreservedSessionObjects`, doplňte do zoznamu `oauth2_user_redirect`. Používateľ sa tak vráti na pôvodnú stránku aj vtedy, keď po neúspešnom prihlásení heslom zvolí OAuth2.

Vo vlastnom kontroléri zákazníckej zóny môžete použiť rovnakú metódu ako štandardný formulár.

```java
@GetMapping("logon/")
public String showLogonForm(ModelMap model, HttpServletRequest request) {
    model.addAttribute("logonUrls", OAuth2LoginHelper.getLogonUrls(false, request));
    return USER_LOGON_FORM;
}
```

**Rozdiel oproti admin zóne:**

- **Nenastavuje** `oauth2_is_admin_section` session atribút (alebo nastavuje na `false`)
- Adresu prihlasovacej stránky v `oauth2_user_redirect` použije len pri prihlásení cez OAuth2 a iba raz.
- OAuth2UserSuccessHandler:
  - Synchronizuje iba user groups
  - Nenastavuje permission groups
  - Nenastavuje admin flag
  - Nevyžaduje admin práva

## Prehľad implementácie

OAuth2 integrácia je implementovaná pomocou Spring Security OAuth2 modulu a obsahuje:

- **Spring Security konfiguráciu** - Konfigurácia OAuth2 klientov a endpoints
- **OAuth2DynamicSuccessHandler** - Dynamické rozhodovanie medzi admin a user spracovateľom po úspešnej autentifikácii
- **OAuth2DynamicErrorHandler** - Spracovanie chýb pri OAuth2 autentifikácii s presmerovaním na správnu logon stránku
- **OAuth2LoginHelper** - Pomocná trieda so zdieľanou funkcionalitou pre OAuth2 spracovanie (detekcia typu prihlásenia, spracovanie chýb)
- **Dva typy Success Handlers**:
  - **OAuth2AdminSuccessHandler** - Pre admin zónu (synchronizuje user groups + permission groups + admin flag)
  - **OAuth2UserSuccessHandler** - Pre user zónu (synchronizuje iba user groups)
- **AbstractOAuth2SuccessHandler** - Spoločná base trieda s funkcionalitou pre oboch spracovateľov
- **Automatická synchronizácia skupín** - Mapovanie skupín z OAuth2 providera na WebJET skupiny (iba pre nakonfigurovaných poskytovateľov)
- **Admin práva z OAuth2** - Automatické nastavenie admin práv na základe skupín (iba admin zóna)

## Architektúra

### Hlavné komponenty

1. [SpringSecurityConf](../../../../src/main/java/sk/iway/iwcm/system/spring/SpringSecurityConf.java)
   - Konfigurácia OAuth2 klientov
   - Registrácia OAuth2DynamicSuccessHandler a OAuth2DynamicErrorHandler
   - Konfigurácia authorized client service

2. [OAuth2LoginHelper](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2LoginHelper.java)
   - Pomocná trieda so zdieľanou funkcionalitou pre OAuth2 spracovanie
   - Detekcia typu prihlásenia (admin/user)
   - Spracovanie chýb a presmerovanie

3. [OAuth2DynamicSuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2DynamicSuccessHandler.java)
   - Dynamické rozhodovanie medzi admin a user spracovateľom
   - Používa OAuth2LoginHelper pre rozlíšenie typu prihlásenia

4. [OAuth2DynamicErrorHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2DynamicErrorHandler.java)
   - Spracovanie chýb pri OAuth2 autentifikácii
   - Mapovanie výnimiek na chybové kódy
   - Presmerovanie na správnu logon stránku (admin/user)

5. [AbstractOAuth2SuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/AbstractOAuth2SuccessHandler.java)
   - Abstraktná base trieda pre OAuth2 Success Handlers
   - Spoločná funkcionalita pre extrakciu skupín a atribútov z OAuth2
   - Spracovanie chýb cez session

6. [OAuth2AdminSuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2AdminSuccessHandler.java)
   - Spracovanie úspešnej OAuth2 autentifikácie pre **admin zónu**
   - Vytvorenie alebo aktualizácia používateľa
   - Synchronizácia skupín a práv (user groups + permission groups)
   - Nastavenie admin práv

7. [OAuth2UserSuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2UserSuccessHandler.java)
   - Spracovanie úspešnej OAuth2 autentifikácie pre **zákaznícku zónu**
   - Synchronizácia iba user groups (nie permission groups)
   - Nenastavuje admin práva

8. [AdminLogonController](../../../../src/main/java/sk/iway/iwcm/logon/AdminLogonController.java)
   - Zobrazenie OAuth2 prihlasovacích odkazov na logon stránke
   - Generovanie URL pre OAuth2 poskytovateľov
   - Spracovanie OAuth2 chýb zo session
   - Nastavenie `oauth2_is_admin_section` atribútu

9. [Logon Template](../../../../src/main/webapp/admin/skins/webjet8/logon-spring.jsp)
   - Zobrazenie OAuth2 prihlasovacích tlačidiel

## API referencia

### OAuth2LoginHelper

Pomocná trieda so zdieľanou funkcionalitou:

- `isAdminLogin(request)` - Zistí, či ide o admin prihlásenie na základe session atribútu
- `isAdminLoginAndClear(request)` - Zistí typ prihlásenia a odstráni session atribút
- `getErrorRedirectUrl(isAdminLogin)` - Vráti redirect URL pre chybu podľa typu prihlásenia
- `getAdminRedirectUrl()` - Vráti redirect URL pre admin zónu (`/admin/logon/`)
- `getUserRedirectUrl()` - Vráti redirect URL pre user zónu (`/`)
- `handleError(request, response, errorCode, redirectUrl)` - Nastaví chybu do session a presmeruje
- `handleError(request, response, errorCode, isAdminLogin)` - Nastaví chybu a presmeruje podľa typu

### OAuth2DynamicErrorHandler

Handler pre chyby pri OAuth2 autentifikácii:

- `onAuthenticationFailure()` - Spracuje chybu, zistí typ prihlásenia a presmeruje na správnu logon stránku
- `getErrorCodeFromException()` - Mapuje výnimky na chybové kódy pre prekladovú tabuľku

### OAuth2DynamicSuccessHandler

Dynamický router pre OAuth2 autentifikáciu:

- `onAuthenticationSuccess()` - Rozhoduje medzi admin a user spracovateľom pomocou `OAuth2LoginHelper.isAdminLoginAndClear()`

### AbstractOAuth2SuccessHandler

Abstraktná base trieda so spoločnou funkcionalitou:

- `onAuthenticationSuccess()` - Abstraktná metóda implementovaná v potomkoch
- `getUsernameAttribute()` - Vráti názov atribútu pre username z konfigurácie (`oauth2_usernameAttribute`), alebo predvolenú hodnotu `preferred_username`
- `createNewUserFromOAuth2()` - Vytvorenie nového používateľa z OAuth2 údajov
- `updateExistingUserFromOAuth2()` - Aktualizácia existujúceho používateľa
- `getProviderId()` - Zistenie ID OAuth2 providera z autentifikácie
- `shouldSyncPermissions()` - Kontrola, či má provider nakonfigurovanú synchronizáciu práv
- `extractGroupsFromOAuth2()` - Extrakcia skupín z OAuth2 atribútov (všetky formáty)
- `extractFromAttribute()` - Extrakcia z jednoduchých atribútov
- `extractFromResourceAccess()` - Extrakcia z Keycloak `resource_access`
- `extractFromRealmAccess()` - Extrakcia z Keycloak `realm_access`
- `extractRolesFromClientResource()` - Extrakcia rolí z konkrétneho klienta
- `extractRolesFromRolesObject()` - Pomocná metóda pre extrakciu z roles objektu
- `handleError()` - Pomocná metóda pre spracovanie OAuth2 chýb cez session

### OAuth2AdminSuccessHandler (Admin zóna)

Handler pre admin zónu:

- `onAuthenticationSuccess()` - Hlavný entry point po úspešnej autentifikácii
- `applyOAuth2Permissions()` - Aplikovanie práv z OAuth2 (user groups + permission groups + admin flag)
- `removeAllGroupAssignments()` - Odstránenie zo všetkých skupín (user + permission)
- `synchronizeUserGroups()` - Synchronizácia user groups a permission groups

### OAuth2UserSuccessHandler (User zóna)

Handler pre zákaznícku zónu:

- `onAuthenticationSuccess()` - Hlavný entry point po úspešnej autentifikácii
- `applyOAuth2UserGroups()` - Aplikovanie iba user groups (nie permission groups, nie admin flag)
- `removeAllGroupAssignments()` - Odstránenie zo všetkých user groups
- `synchronizeUserGroups()` - Synchronizácia iba user groups

### SpringSecurityConf

Metódy pre OAuth2 konfiguráciu:

- `filterChain()` - Registruje `OAuth2DynamicSuccessHandler` ako success handler
- `clientRegistrationRepository()` - Bean pre registráciu OAuth2 klientov (vracia prázdnu implementáciu ak nie sú klienti)
- `buildClientRegistration()` - Vytvorenie konfigurácie pre konkrétneho providera (podporuje Google, Facebook, GitHub, Okta + custom)
- `authorizedClientService()` - Bean pre správu autorizovaných klientov

### AdminLogonController

Metódy pre OAuth2 admin prihlásenie:

- `showLogonForm()` - Nastavuje session atribút `oauth2_is_admin_section` a generuje OAuth2 URL
- Spracováva OAuth2 chyby zo session a zobrazuje príslušné chybové hlášky
