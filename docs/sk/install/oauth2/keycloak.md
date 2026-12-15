# Keycloak - Inštalácia a konfigurácia pre WebJET CMS
<!-- spellcheck-off -->

Tento návod popisuje kompletný postup inštalácie lokálneho Keycloak servera cez Docker a jeho konfiguráciu pre prihlasovanie do WebJET CMS vrátane synchronizácie skupín a práv.

Pripojením Keycloaku pridáte firemné SSO. Používatelia s platným lokálnym heslom sa naďalej môžu prihlasovať aj priamo do WebJET CMS. Podmienky pre výhradné SSO opisuje časť [Firemné SSO a prihlásenie lokálnym heslom](oauth2.md#firemné-sso-a-prihlásenie-lokálnym-heslom).

## 1. Inštalácia Keycloak

### Spustenie cez Docker Compose

```bash
cd .devcontainer/db/
docker compose -f docker-compose-keycloak.yml up -d
```

Keycloak bude dostupný na: **http://localhost:18080**

### Prihlásenie do administrácie Keycloak

- **URL**: http://localhost:18080
- **Username**: `admin`
- **Password**: `admin`

### Zastavenie Keycloak

```bash
cd .devcontainer/db/
docker compose -f docker-compose-keycloak.yml down
```

!>**Poznámka**: Dáta Keycloak sú uložené v Docker volume `webjetcms-keycloakdata` a prežijú reštart kontajnera.

### Pripravená verzia

Pre jednoduché použitie je pripravená verzia konfigurovaná cez súbor [realm-export.json.template](../../../../.devcontainer/keycloak/realm-export.json.template), ktorý obsahuje pripravenú konfiguráciu pre priame použitie. Je potrebné do `hosts` súboru pridať záznam:

```shell
127.0.0.1   keycloak.local
```

a do premenných prostredia nastaviť `CODECEPT_DEFAULT_PASSWORD` na heslo, ktoré sa použije pre vytvorenie `admin` používateľa ale aj používateľov pre WebJET CMS `adminuser,testuser,banker`. Sú priradený do skupín `Admini,Bankári,Newsletter`.

```shell
CODECEPT_DEFAULT_PASSWORD=your_password_here
```

Následne stačí spustiť kontajner, ktorý použije JSON šablónu. Vo WebJET CMS stačí nastaviť konfiguračné premenné:

```txt
oauth2_clients=keycloak
oauth2_keycloakClientId=webjetcms-client
oauth2_keycloakClientSecret=your_password_here set in CODECEPT_DEFAULT_PASSWORD ENV variable
```

zvyšné premenné sú nastavené na hodnoty, ktoré zodpovedajú konfigurácii v realm-export.json.template. Po reštarte WebJET CMS budete môcť testovať prihlásenie pomocou Keycloak. Jeho administrácia je dostupná na adrese http://keycloak.local:18080 (nezabudnite pridať záznam do hosts súboru). Po prihlásení sa do admin konzoly Keycloak nezabudnite prepnúť vpravo hore realm na `webjetcms`.

## 2. Konfigurácia Keycloak

### 2.1 Vytvorenie Realmu

1. Prihláste sa do Keycloak admin konzoly (http://localhost:18080)
2. V ľavom hornom rohu kliknite na dropdown "master" - **Create realm**
3. Vyplňte:
   - **Realm name**: `webjetcms` (alebo ľubovoľný názov)
   - **Enabled**: ON
4. Kliknite **Create**

### 2.2 Vytvorenie klienta (Client)

1. V ľavom menu kliknite **Clients** - **Create client**
2. **General Settings**:
   - **Client type**: `OpenID Connect`
   - **Client ID**: `webjetcms-client` (tento ID budete používať v konfigurácii WebJET)
   - Kliknite **Next**
3. **Capability config**:
   - **Client authentication**: `ON` (zmení sa na "confidential" typ)
   - **Standard flow**: `ON`
   - **Direct access grants**: `OFF` (odporúčané pre produkciu)
   - Kliknite **Next**
4. **Login settings**:
   - **Valid redirect URIs**: `http://localhost/login/oauth2/code/keycloak`
     - Pre produkciu použite: `https://your-domain.com/login/oauth2/code/keycloak`
     - Pre vývoj môžete nastaviť: `http://localhost/login/oauth2/code/*`
   - **Valid post logout redirect URIs**: `http://localhost/*`
   - **Web origins**: `http://localhost`
5. Kliknite **Save**

#### Získanie Client Secret

1. Prejdite na záložku **Credentials** v práve vytvorenom klientovi
2. Skopírujte hodnotu **Client secret** - budete ju potrebovať pri konfigurácii WebJET

### 2.3 Vytvorenie skupín (Groups)

Ak má skupina v Keycloaku určovať členstvo v lokálnej skupine, použite na oboch stranách rovnaký názov vrátane veľkosti písmen. Podľa účelu ju vo WebJET CMS vytvorte ako skupinu používateľov alebo skupinu práv.

1. V ľavom menu kliknite **Groups** - **Create group**
2. Vytvorte skupiny podľa potreby, napríklad:
   - `webjet-admin` - admin skupina (bude použitá pre nastavenie admin práv)
   - `editors` - skupina pre editorov obsahu
   - `customerAdmin` - skupina pre zákazníckych administrátorov

### 2.4 Vytvorenie rolí (Roles)

Keycloak pozná dva typy rolí:

- **Client roles** - role viazané na konkrétneho klienta (napr. `webjetcms-client`). Objavujú sa v tokene v sekcii `resource_access.<clientId>.roles`. Vhodné ak máte viacero klientov a potrebujete odlíšiť práva pre každý z nich.
- **Realm roles** - globálne role pre celý realm, zdieľané naprieč všetkými klientmi. Objavujú sa v tokene v sekcii `realm_access.roles`. Vhodné pre univerzálne role platné naprieč aplikáciami.

Pri zapnutej synchronizácii WebJET CMS mapuje oba typy rolí rovnako ako skupiny. V administrácii podľa ich názvov priraďuje členstvo v skupinách používateľov aj v skupinách práv. V zákazníckej zóne priraďuje iba skupiny používateľov.

#### Vytvorenie Client roles

1. Prejdite na **Clients** - vyberte váš klient (`webjetcms-client`)
2. Záložka **Roles** - **Create role**
3. Vytvorte role podľa potreby, napríklad:
   - **Role name**: `customerAdmin`
   - **Role name**: `editors`
4. Priraďte role používateľom:
   - Prejdite na **Users** - vyberte používateľa
   - Záložka **Role mapping** - **Assign role**
   - Filter: **Filter by clients** - vyberte role z vášho klienta

#### Vytvorenie Realm roles

1. V ľavom menu kliknite **Realm roles** - **Create role**
2. Vytvorte role podľa potreby, napríklad:
   - **Role name**: `spravca-obsahu`
   - **Role name**: `schvalovatel`
3. Priraďte role používateľom:
   - Prejdite na **Users** - vyberte používateľa
   - Záložka **Role mapping** - **Assign role**
   - Filter: **Filter by realm roles** - vyberte požadované role

> **Dôležité**: Oba typy rolí vyžadujú vytvorenie príslušného mappera v client scope (sekcia 2.5), aby sa objavili v ID tokene a UserInfo odpovedi. Bez mappera role síce existujú v Keycloak, ale WebJET CMS ich neuvidí.

### 2.5 Mapovanie skupín, rolí a vlastných atribútov do tokenu

Keycloak štandardne neposiela skupiny, klientské role a vlastné atribúty v ID tokene ani v UserInfo odpovedi. Musíte vytvoriť mappers v rámci client scope vášho klienta, aby boli tieto údaje dostupné pre WebJET CMS.

> **Poznámka**: Keycloak síce obsahuje predvolené mappery pre role (v scope `roles`), ale tie pridávajú role iba do **access tokenu**. WebJET CMS číta údaje z **ID tokenu** a **UserInfo endpointu**, preto je potrebné vytvoriť vlastné mappery s nastavením "Add to ID token" a "Add to userinfo".

#### Mapovanie skupín (groups)

1. Prejdite na **Clients** - vyberte váš klient - záložka **Client scopes**
2. Kliknite na `webjetcms-client-dedicated` scope (dedicated scope pre vášho klienta)
3. Kliknite **Configure a new mapper** (alebo **Add mapper** - **By configuration**)
4. Vyberte **Group Membership**
5. Vyplňte:
   - **Name**: `groups`
   - **Token Claim Name**: `groups`
   - **Full group path**: `OFF` (ak chcete iba názov skupiny bez cesty)
   - **Add to ID token**: `ON`
   - **Add to access token**: `ON`
   - **Add to userinfo**: `ON`
6. Kliknite **Save**

#### Mapovanie klientských rolí (client roles)

Pre prenos klientských rolí (vytvorených v sekcii 2.4) do tokenu:

1. V rovnakom dedicated scope kliknite **Add mapper** - **By configuration**
2. Vyberte **User Client Role**
3. Vyplňte:
   - **Name**: `client roles`
   - **Client ID**: vyberte vášho klienta (napr. `webjetcms-client`)
   - **Multivalued**: `ON`
   - **Token Claim Name**: `resource_access.webjetcms-client.roles` (nahraďte `webjetcms-client` názvom vášho klienta)
   - **Claim JSON Type**: `String`
   - **Add to ID token**: `ON`
   - **Add to access token**: `ON`
   - **Add to userinfo**: `ON`
4. Kliknite **Save**

WebJET CMS automaticky extrahuje role z formátu `resource_access.{client}.roles` a porovná ich s existujúcimi skupinami/skupinami práv.

#### Mapovanie realm rolí (realm roles)

Ak používate realm role (vytvorené v sekcii 2.4), musíte vytvoriť mapper aby sa objavili v tokene:

1. V rovnakom dedicated scope kliknite **Add mapper** - **By configuration**
2. Vyberte **User Realm Role**
3. Vyplňte:
   - **Name**: `realm roles`
   - **Multivalued**: `ON`
   - **Token Claim Name**: `realm_access.roles`
   - **Claim JSON Type**: `String`
   - **Add to ID token**: `ON`
   - **Add to access token**: `ON`
   - **Add to userinfo**: `ON`
4. Kliknite **Save**

> **Upozornenie**: Hodnota **Token Claim Name** musí byť presne `realm_access.roles`. Akákoľvek iná hodnota spôsobí, že WebJET CMS role nenájde.

#### Mapovanie vlastných atribútov (napr. customerNumber)

Pre mapovanie vlastných používateľských atribútov (ako `customerNumber`, `custId`, atď.):

1. V rovnakom dedicated scope kliknite **Add mapper** - **By configuration**
2. Vyberte **User Attribute**
3. Vyplňte:
   - **Name**: `customerNumber`
   - **User Attribute**: `customerNumber` (názov atribútu v Keycloak profile)
   - **Token Claim Name**: `customerNumber` (názov v tokene)
   - **Claim JSON Type**: `String`
   - **Add to ID token**: `ON`
   - **Add to access token**: `ON`
   - **Add to userinfo**: `ON`
4. Kliknite **Save**

Opakujte pre každý vlastný atribút, ktorý chcete mať v tokene.

### 2.6 Definícia vlastných atribútov v User Profile

Aby sa vlastné atribúty (napr. `customerNumber`) zobrazovali pri používateľoch a boli dostupné v tokenoch, musíte ich najprv definovať v User Profile:

1. V ľavom menu kliknite **Realm settings** - záložka **User profile**
2. Kliknite **Create attribute**
3. Vyplňte:
   - **Attribute name**: `customerNumber`
   - **Display name**: `Customer Number` (voliteľné - zobrazí sa pri používateľovi)
   - **Multivalued**: `OFF`
4. V sekcii **Permission** nastavte:
   - **Can user view?**: `ON`
   - **Can user edit?**: `ON` (alebo `OFF` ak nechcete aby si to mohol meniť)
   - **Can admin view?**: `ON`
   - **Can admin edit?**: `ON`
5. Kliknite **Create**

Opakujte pre každý vlastný atribút. Po vytvorení sa atribút objaví v detaile používateľa na záložke **Details**.

### 2.7 Vytvorenie testovacieho používateľa

1. V ľavom menu kliknite **Users** - **Add user**
2. Vyplňte:
   - **Username**: `testuser`
   - **Email**: `testuser@example.com`
   - **Email verified**: `ON`
   - **First name**: `Test`
   - **Last name**: `User`
3. Kliknite **Create**
4. Záložka **Credentials** - **Set password**:
   - **Password**: `test`
   - **Temporary**: `OFF`
5. Záložka **Groups** - **Join group** - pridajte používateľa do vytvorených skupín (napr. `webjet-admin`)
6. Záložka **Role mapping** - **Assign role** - Filter by clients - priraďte client role (napr. `customerAdmin`)
7. Pre vlastné atribúty: záložka **Details** - zrolujte nadol, vyplňte hodnotu atribútu (napr. **Customer Number**: `1000000001`) - kliknite **Save**

## 3. Konfigurácia WebJET CMS

### 3.1 Konfiguračné premenné pre admin zónu

Nastavte nasledovné konfiguračné premenné v WebJET CMS (Nastavenia - Konfigurácia):

```properties
# Zoznam OAuth2 providerov (oddelený čiarkami)
oauth2_clients=keycloak

# Client ID a Secret z Keycloak (záložka Credentials)
oauth2_keycloakClientId=webjetcms-client
oauth2_keycloakClientSecret=VLOŽTE-CLIENT-SECRET-Z-KEYCLOAK

# Keycloak endpointy (nahraďte realm názvom vášho realmu)
oauth2_keycloakAuthorizationUri=http://localhost:18080/realms/webjet/protocol/openid-connect/auth
oauth2_keycloakTokenUri=http://localhost:18080/realms/webjet/protocol/openid-connect/token
oauth2_keycloakUserInfoUri=http://localhost:18080/realms/webjet/protocol/openid-connect/userinfo
oauth2_keycloakJwkSetUri=http://localhost:18080/realms/webjet/protocol/openid-connect/certs
oauth2_keycloakIssuerUri=http://localhost:18080/realms/webjet

# Atribút pre identifikáciu používateľa v OIDC tokene
oauth2_keycloakUserNameAttributeName=email

# Požadované scopes
oauth2_keycloakScopes=openid,profile,email

# Názov tlačidla na logon stránke
oauth2_keycloakClientName=Keycloak Login

# Provideri pre synchronizáciu skupín a práv
oauth2_clientsWithPermissions=keycloak

# Názov skupiny alebo roly z Keycloaku, ktorá povoľuje vstup do administrácie
NTLMAdminGroupName=webjet-admin
```

**Dôležité**: Premenné `oauth2_keycloakTokenUri`, `oauth2_keycloakUserInfoUri` a `oauth2_keycloakJwkSetUri` musia byť prístupné zo servera, kde beží WebJET CMS (server-to-server komunikácia). Premenná `oauth2_keycloakAuthorizationUri` musí byť prístupná z prehliadača používateľa.

### 3.2 Konfigurácia pre zákaznícku/user zónu

Pre prihlasovanie v zákazníckej zóne platia rovnaké konfiguračné premenné. Rozdiel je v správaní handlerov:

- **Admin zóna** (`OAuth2AdminSuccessHandler`): Synchronizuje user groups + permission groups + nastavuje admin flag + vyžaduje admin práva
- **User zóna** (`OAuth2UserSuccessHandler`): Synchronizuje iba user groups, nenastavuje admin flag, nevyžaduje admin práva

O rozlíšenie sa stará `OAuth2DynamicSuccessHandler` na základe session atribútu `oauth2_is_admin_section`, ktorý nastavuje admin logon stránka.

### 3.3 Konfigurácia vlastného username atribútu

Štandardne sa pre login používateľa používa atribút `preferred_username` z OIDC tokenu. Ak váš Keycloak (alebo iný OAuth2 provider) posiela login v inom atribúte, môžete ho nakonfigurovať:

```properties
oauth2_usernameAttribute=customerNumber
```

**Príklad**: Ak token obsahuje `"customerNumber": "1000000001"`, login používateľa bude nastavený na `1000000001`.

Ak konfiguračná premenná nie je nastavená, použije sa predvolená hodnota `preferred_username`. Ak ani daný atribút v tokene neexistuje, použije sa ako fallback časť emailu pred zavináčom.

### 3.4 Vytvorenie skupín vo WebJET CMS

Ak majú redaktori upravovať stránky v priečinku **Aktuality**, môžete členstvo v redakcii spravovať centrálne a rozsah práce nastaviť vo WebJET CMS.

1. Vo WebJET CMS v **Používatelia → Skupiny práv** vytvorte skupinu `editors`. Povoľte jej prácu s webovými stránkami a v karte **Adresáre a stránky** vyberte priečinok **Aktuality**.
2. V Keycloaku priraďte redaktorovi rolu `editors` a skupinu `webjet-admin`. Nastavte mapovanie tak, aby WebJET CMS pri prihlásení dostal oba názvy.
3. Pri nastavení `oauth2_clientsWithPermissions=keycloak` a `NTLMAdminGroupName=webjet-admin` umožní skupina `webjet-admin` redaktorovi vstup do administrácie. Rola `editors` ho pri tom istom prihlásení zaradí do skupiny práv `editors`.

Ak má redaktor dostať inú rolu, zmeňte jej priradenie v Keycloaku. Ak majú všetci členovia `editors` upravovať ďalší priečinok, pridajte ho do skupiny práv vo WebJET CMS. Rovnaké mapovanie názvov môžete použiť aj pre [skupiny používateľov](../../admin/users/user-groups.md), napríklad na prístup do neverejnej časti webu. [Pravidlá synchronizácie členstva](oauth2.md#mapovanie-skupín)

### 3.5 Bezpečnostné odporúčania

WebJET CMS páruje prihláseného používateľa s existujúcim účtom podľa emailovej adresy z tokenu. Bezpečnosť prihlásenia preto závisí aj od nastavenia Keycloak realmu:

- V realme zapnite overovanie emailu (**Realm settings** - **Login** - **Verify email**) a funkciu `update-email`, aby sa zmenená adresa uplatnila až po potvrdení. Nastavenie **Duplicate emails** nechajte vypnuté.
- Rovnaké pravidlá musí dodržiavať aj každý iný systém, ktorý mení email používateľa cez Keycloak Admin API (napr. samoobslužný zákaznícky portál).
- Pre zákazníkov a pre administrátorov používajte samostatné realmy a samostatné `client_id`.
- Roly zo zákazníckeho realmu nesmú zodpovedať hodnote `NTLMAdminGroupName` ani názvom skupín práv vo WebJET CMS. Inak by zákazník mohol získať administrátorské práva.
- Pre administrátorov vyžadujte viacfaktorové overenie priamo v Keycloak (OTP alebo WebAuthn) a obmedzte prístup k administrácii (`multiDomainAdminHost`, `adminEnableIPs`, pravidlá na sieťovej úrovni).
- Do tokenu mapujte len atribúty, ktoré WebJET CMS potrebuje. Reálne tokeny nezdieľajte v dokumentácii, tiketoch ani logoch, vždy ich anonymizujte.

## 4. Príklad tokenu so zákazníckymi atribútmi

Nasledujúci príklad ukazuje štruktúru OAuth2 tokenu zo zákazníckeho Keycloak realmu. Všetky hodnoty sú vymyslené. WebJET CMS automaticky extrahuje a spracuje relevantné atribúty:

```json
{
    "exp": 1767225900,
    "iat": 1767225600,
    "auth_time": 1767225600,
    "jti": "00000000-0000-0000-0000-000000000001",
    "iss": "https://login.example.com/realms/customers",
    "sub": "00000000-0000-0000-0000-000000000002",
    "typ": "Bearer",
    "azp": "webjetcms-customers",
    "sid": "00000000-0000-0000-0000-000000000003",
    "resource_access": {
        "webjetcms-customers": {
            "roles": [
                "customers"
            ]
        }
    },
    "scope": "openid email profile",
    "email_verified": true,
    "preferred_username": "00000000-0000-0000-0000-000000000004",
    "customerNumber": "1000000001",
    "given_name": "Ján",
    "family_name": "Vzorový",
    "email": "jan.vzorovy@example.com"
}
```

### Ako WebJET CMS spracuje tento token

| Atribút v tokene | Použitie vo WebJET | Poznámka |
| --- | --- | --- |
| `email` | Email používateľa, identifikácia | Povinný, musí byť jedinečný a overený (`email_verified`) |
| `preferred_username` | Login (predvolene) | V tomto prípade UUID - nevhodné ako login |
| `customerNumber` | Login (ak nastavené `oauth2_usernameAttribute=customerNumber`) | Odporúčané pre tento typ tokenu |
| `resource_access.webjetcms-customers.roles` | Skupiny - extrahuje sa `customers` | Automaticky |
| `given_name` / `family_name` | Meno a priezvisko | Ak sú prítomné v tokene |

### Konfigurácia WebJET pre tento token

```properties
oauth2_clients=keycloak

oauth2_keycloakClientId=webjetcms-customers
oauth2_keycloakClientSecret=YOUR-SECRET

oauth2_keycloakAuthorizationUri=https://login.example.com/realms/customers/protocol/openid-connect/auth
oauth2_keycloakTokenUri=https://login.example.com/realms/customers/protocol/openid-connect/token
oauth2_keycloakUserInfoUri=https://login.example.com/realms/customers/protocol/openid-connect/userinfo
oauth2_keycloakJwkSetUri=https://login.example.com/realms/customers/protocol/openid-connect/certs
oauth2_keycloakIssuerUri=https://login.example.com/realms/customers

oauth2_keycloakUserNameAttributeName=email
oauth2_keycloakScopes=openid,email,profile
oauth2_keycloakClientName=Zákaznícke prihlásenie

oauth2_clientsWithPermissions=keycloak

# Použiť customerNumber ako login namiesto preferred_username
oauth2_usernameAttribute=customerNumber
```

V tomto prípade:

- Login používateľa bude `1000000001` (z `customerNumber`)
- Používateľ bude priradený do skupiny používateľov `customers` (z `resource_access.webjetcms-customers.roles`)
- Rola `customers` slúži len pre zákaznícku zónu. Nenastavujte ju ako `NTLMAdminGroupName` a nevytvárajte skupinu práv s rovnakým názvom (pozri [Bezpečnostné odporúčania](#35-bezpečnostné-odporúčania))

## 5. Testovanie

### Overenie Keycloak endpointov

Pred konfiguráciou WebJET overte, že Keycloak endpointy sú dostupné:

```bash
# OpenID Configuration (vypíše všetky endpointy)
curl http://localhost:18080/realms/webjet/.well-known/openid-configuration

# JWK Set URI
curl http://localhost:18080/realms/webjet/protocol/openid-connect/certs
```

### Overenie tokenu

Pre overenie štruktúry tokenu môžete použiť direct access grant (ak je povolený):

```bash
curl -X POST http://localhost:18080/realms/webjet/protocol/openid-connect/token \
  -d "grant_type=password" \
  -d "client_id=webjetcms-client" \
  -d "client_secret=YOUR-CLIENT-SECRET" \
  -d "username=testuser" \
  -d "password=test" \
  -d "scope=openid profile email"
```

Výsledný access token dekódujte na [jwt.io](https://jwt.io) a overte prítomnosť atribútov (`groups`, `resource_access`, `customerNumber`, atď.).

### Testovanie prihlásenia do WebJET

1. Spustite WebJET CMS
2. Prejdite na admin logon stránku: `http://localhost/admin/logon/`
3. Kliknite na tlačidlo **Keycloak Login**
4. Prihláste sa testovacím používateľom v Keycloak
5. Po úspešnom prihlásení by ste mali byť presmerovaní do admin rozhrania
6. Overte v admin rozhraní:
   - Správne meno a priezvisko
   - Správny login (podľa `oauth2_usernameAttribute`)
   - Priradenie do skupín
   - Admin práva (ak má používateľ skupinu z `NTLMAdminGroupName`)

## 6. Časté problémy

### Chyba: "oauth2_email_not_found"

- Keycloak nevracia email v tokene
- **Riešenie**: Skontrolujte, že používateľ má nastavený email a scopes obsahujú `email`

### Chyba: "accessDenied"

- Používateľ nemá admin práva po synchronizácii skupín
- **Riešenie**: Overte, že:
  - `NTLMAdminGroupName` obsahuje správny názov admin skupiny
  - Používateľ má túto skupinu/rolu v Keycloak
  - Skupiny sú správne namapované do tokenu (mapper v client scope)

### Skupiny sa nesynchronizujú

- Provider nie je v zozname `oauth2_clientsWithPermissions`
- **Riešenie**: Pridajte ID providera do `oauth2_clientsWithPermissions=keycloak`
- Overte, že skupiny v Keycloak majú rovnaké názvy ako vo WebJET
- Skontrolujte logy na úrovni DEBUG pre detaily extrakcie skupín

### Redirect URI mismatch

- Keycloak hlási chybu s redirect URI
- **Riešenie**: V konfigurácii klienta v Keycloak (Settings - Valid redirect URIs) pridajte:
  - `http://localhost/login/oauth2/code/keycloak` (pre lokálny vývoj)
  - `https://your-domain.com/login/oauth2/code/keycloak` (pre produkciu)

### Login je UUID namiesto čitateľného mena

- `preferred_username` v tokene obsahuje UUID (napr. Keycloak interný identifikátor)
- **Riešenie**: Nastavte `oauth2_usernameAttribute` na vhodný atribút (napr. `customerNumber`)

### Keycloak endpointy nie sú prístupné z WebJET servera

- Token URI, UserInfo URI a JWK Set URI musia byť prístupné server-to-server
- **Riešenie**: Ak WebJET beží v Docker kontajneri, použite `host.docker.internal` namiesto `localhost` v konfigurácii URI endpointov
