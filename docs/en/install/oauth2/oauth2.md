# OAuth2 Authentication in WebJET CMS

WebJET CMS supports OAuth2 authentication for user login through external providers such as Google, Facebook, GitHub, Keycloak and others. The configuration is read when WebJET CMS is initialized, after changing values ​​or initial settings, it is necessary to restart the application server.

When logging in via OAuth2, an external provider verifies the user's identity. WebJET CMS searches for a local user profile based on a unique email address, where it records groups and permissions. When synchronization is enabled, it assigns groups based on name matches. When entering the administration, it determines administrator rights based on membership in the group set in `NTLMAdminGroupName`.

<div class="video-container">
    <iframe width="560" height="315" src="https://www.youtube.com/embed/q8xs3qDq-G4" title="YouTube video player" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowfullscreen></iframe>
</div>

## Corporate SSO and local password login

If employees and customers use different identity management (IAM) systems, register each as a separate provider in `oauth2_clients`. In `oauth2_clientsIncludeAdmin`, specify which providers administrators can log in through. In `oauth2_clientsIncludeUser`, select the providers that the login page will offer to customers. [Keycloak Employee and Customer Separation Example](#internal-and-customer-realm-in-keycloak)

**Enabling OAuth2 will keep local password login active.** This also applies to automatic redirection from the administration login page via `oauth2_adminLogonAutoRedirect`.

A local profile is also required for corporate SSO. If WebJET CMS finds a profile with the same email, it will use it and keep the current password. If it creates a new profile, it will generate a random 32-character password for it. The corporate password is not transferred from Keycloak to WebJET CMS. Standard password recovery in WebJET CMS allows the user to set a local password even after enabling OAuth2.

If the company policy allows **only SSO login**, in the current version, local login must be disabled by project modification. For example, a custom server filter may deny login with a local password in both the administration and customer zones. In such a deployment, only allow password recovery at the identity provider.

There is a common switch for both zones in the [2027 development plan](../../ROADMAP.md#2027). After its implementation, the administrator will be able to enforce exclusive login via corporate OAuth2 directly in the CMS configuration. Even in this mode, WebJET will need a local user profile to record groups and permissions.

For REST services, disable HTTP Basic by removing the value `basic` from the list `springSecurityAllowedAuths`. If the policy also excludes access via API key, remove the value `api-token` as well. To disable login via local access key, set `password_passKeyEnabled=false`. After changing the settings, restart the application server.

If your company uses Active Directory with Kerberos, authentication via Kerberos/SPNEGO can be provided by Keycloak. WebJET CMS communicates with Keycloak via OpenID Connect (OIDC) in this integration. [Setting up Kerberos in Keycloak](https://www.keycloak.org/docs/latest/server_admin/#_kerberos)

## Configuration

### Basic configuration

To activate OAuth2, you need to set a configuration variable:

```properties
oauth2_clients=google,facebook,keycloak
```

If you need to display different providers in the administration or customer zone, you can set `oauth2_clientsIncludeAdmin` and `oauth2_clientsIncludeUser`:

```properties
oauth2_clientsIncludeAdmin=keycloak
oauth2_clientsIncludeUser=google,facebook
```

in this case only `keycloak` will be displayed for the administration and `google` and `facebook` for the customer zone. The specified providers must be configured in `oauth2_clients` to be displayed on the login page. The default value is `*`, which means that every configured provider will be displayed.

The value `oauth2_clientsIncludeAdmin` is also enforced during login, not just when displaying buttons. It is not possible to log in to the administration through a provider that is not listed there, and even a user with admin rights will not be able to log in to the customer zone through it.

!> **Note:** if you are using a provider where anyone can create an account (e.g., a customer Keycloak realm, Google, Facebook), set `oauth2_clientsIncludeAdmin` to only administrators' providers. Both `*` and an empty value allow all configured registrations for administration. [Example of separating internal and customer realms](#internal-and-customer-realm-in-keycloak)

WebJET matches accounts by email and requires `email_verified=true` at login. If the provider does not send the attribute and verifies address ownership in another way, you can specify its registration ID in `oauth2_clientsAllowMissingEmailVerified`. Separate multiple IDs with a comma. The list is empty by default. If the provider sends `false` or an invalid value, WebJET will reject the login even with the specified registration.

### Predefined providers

For predefined providers, just set `clientId` and `clientSecret`. In the `oauth2_{provider}DefaultGroups` variable, you can enter the user group IDs for each provider separated by a comma (e.g. `1,3`). WebJET CMS assigns them only when a user is created. If the provider has membership synchronization enabled, it can replace these assignments with the data from the provider during the same login. [Group synchronization](#group-synchronization)

#### Google

```properties
oauth2_googleClientId=your-google-client-id
oauth2_googleClientSecret=your-google-client-secret
oauth2_googleDefaultGroups=1,2
```

You can get the required values ​​via the [Google API Console](https://console.developers.google.com/) in the Credentials section. When registering an OAuth2 client with Google, it is necessary to set a redirect URI in the format `https://your-domain.com/login/oauth2/code/google`.

#### Facebook

When logging in via Facebook, WebJET requests the fields `id`, `name` and `email` by default. Therefore, `email_verified` is missing from the response and WebJET rejects the login. Only allow the exception if you have verified that your integration confirms ownership of the email address in another way.

If you are already using Facebook login, open **Settings → Configuration** in the administration and set the variable `oauth2_clientsAllowMissingEmailVerified` to the value `facebook`.

**Example for customer zone.** Administrators already log in via `keycloak` and you want to add Facebook login for customers. In the Facebook application, set the return address `https://vasa-domena.sk/login/oauth2/code/facebook` with your own domain. Copy the values ​​`App ID` and `App Secret` from the application settings. [Facebook for Developers](https://developers.facebook.com/docs/facebook-login)

Set these configuration variables in WebJET and restart the application server after adding the registration.

```properties
oauth2_clients=keycloak,facebook
oauth2_clientsIncludeAdmin=keycloak
oauth2_clientsIncludeUser=facebook
oauth2_facebookClientId=<App ID>
oauth2_facebookClientSecret=<App Secret>
oauth2_clientsAllowMissingEmailVerified=facebook
```

With this setup, `email_verified` can only be missing when logging in via Facebook. When logging in via Keycloak, WebJET requires `email_verified=true`. If you want to include new customers from Facebook, for example, in groups with IDs 1 and 3, add `oauth2_facebookDefaultGroups=1,3`.

#### GitHub

```properties
oauth2_githubClientId=your-github-client-id
oauth2_githubClientSecret=your-github-client-secret
oauth2_githubDefaultGroups=1,4
```

#### Octave

```properties
oauth2_oktaClientId=your-okta-client-id
oauth2_oktaClientSecret=your-okta-client-secret
oauth2_oktaDefaultGroups=1,5
```

### Other OAuth2 provider

For custom providers (for example `Keycloak`), all `OAuth2` parameters need to be set. The configuration variable name is dynamically generated from the provider name (for example `keycloak`):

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

If you were to use a provider named `myprovider`, you would need to set variables with the prefix `oauth2_myprovider...`. This way you can have multiple OAuth2 providers set up in the system at the same time (for example `keycloak-admins`, `keycloak-users`), each with its own configuration.

### Supported OAuth2 attributes

WebJET CMS extracts the following attributes from the OAuth2/OIDC provider during OAuth2 authentication:

#### Basic user attributes

- `email` - ​​**Required** - User email (must be unique)
- `given_name` - ​​User's first name
- `family_name` - ​​User's last name
- `preferred_username` - ​​**Default** attribute for login (standard OIDC attribute, configurable via `oauth2_usernameAttribute`)
- `picture` - ​​Profile image URL (if provided)

#### Attributes for groups and rights

To synchronize groups (only for configured providers in `oauth2_clientsWithPermissions`):

- `groups` - ​​Simple group list
- `roles` - ​​Simple role list
- `group_membership` - ​​Alternative name for groups
- `resource_access.<client>.roles` - ​​Keycloak client-specific roles
- `realm_access.roles` - ​​Keycloak realm roles
- Spring Security authorities - Automatically extracted from authentication

**Login name extraction rules:**

1. **Preferred attribute**: Value of configuration variable `oauth2_usernameAttribute` (default `preferred_username`) - if provided by OAuth2 server, will be used for login
2. **Fallback**: Part of the email before the at-sign - if the attribute is not available

**Examples:**

- Keycloak provides `preferred_username: "john.doe"` - ​​login will be `john.doe`
- Google does not provide `preferred_username` - ​​login will be the part before @ of the email (e.g. `john.doe` from `john.doe@gmail.com`)
- If `oauth2_usernameAttribute=sub` is set, the `sub` attribute will be used instead of `preferred_username`

If there is a login conflict when creating a new user (e.g. `john.doe` already exists), the email address will be used as the login to avoid an error and allow logging in. If such an account also exists, a new account `oauth2.google.XXXXXX` will be created where `XXXXXX` is a random alphanumeric string.

### Configuring the login (username) attribute

The name of the OAuth2 attribute used for user login is configurable:

```properties
oauth2_usernameAttribute=preferred_username
```

If the variable is not set, the default value `preferred_username` (standard OIDC attribute) is used. The value of this variable determines which attribute of the OAuth2 token the login is retrieved from. If the given attribute does not exist in the token, the part of the email before the at-sign is used as a fallback.

### Redirect URI

The redirect URI is automatically set for all providers:

```text
{baseUrl}/login/oauth2/code/{registrationId}
```

Example: `https://your-domain.com/login/oauth2/code/google`

## User synchronization

### Create a new user

If a profile does not yet exist for the provider's email and WebJET CMS can create a new user, it will perform these steps.

1. **Data Extraction** - Email, first name, last name, and username are extracted from OAuth2 attributes
2. **Create User** - A new user will be created in the WebJET database
3. **Setting the login name** - The login name is preferably set from the attribute specified by the configuration variable `oauth2_usernameAttribute` (by default `preferred_username`), if it is not available, the part of the email before the at sign will be used.
4. **Authorization** - The user is marked as authorized

When logging into the administration, a new user is created only for the provider specified in `oauth2_clientsWithPermissions`. For other providers, the new user would never obtain admin rights, so it is not created and the login ends with the error `accessDenied`.

User creation is done in `AbstractOAuth2SuccessHandler.createNewUserFromOAuth2()`:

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

**Supported login attributes:**

- Configurable via `oauth2_usernameAttribute` (default `preferred_username` - standard OIDC attribute)
- Fallback: part of the email before the at-sign

### Updating an existing user

For existing users, the following are updated:

- First and last name (if changed in the OAuth2 provider)
- Login (if the OAuth2 provider provides the attribute defined in `oauth2_usernameAttribute` / default `preferred_username` and it has changed)
- Group assignments (only for configured providers in `oauth2_clientsWithPermissions`)

The update is in progress at `AbstractOAuth2SuccessHandler.updateExistingUserFromOAuth2()`.

## Group synchronization

WebJET CMS supports role-based access control (RBAC). In a central IAM, such as Keycloak, the administrator decides who has which role or group membership. When logging in via the provider specified in `oauth2_clientsWithPermissions`, WebJET CMS updates the user's membership in their groups based on the names received.

**The content of a permission group is managed by the administrator in WebJET CMS.** It determines, for example, which applications an editor is allowed to use and which pages or folders they can edit. OAuth2 integration from IAM does not import group definitions or a list of their permissions. When evaluating access, WebJET CMS also takes into account individual permissions set directly for the user. [Permission group settings](../../admin/users/perm-groups.md)

### Differences between Admin and User zones

| Where the user logs in | Membership that WebJET CMS synchronizes | Permission to enter administration |
| --- | --- | --- |
| Administration | Both user groups and rights groups | During synchronization, it compares the received names with the set `NTLMAdminGroupName`. The user needs administrator privileges to enter. |
| Customer zone | Only user groups, for example for access to a non-public part of the website | When logging in, WebJET CMS does not change the administrator flag or membership in rights groups. |

### Configuring rights synchronization

In `oauth2_clientsWithPermissions`, enter the provider registration IDs that should determine user group membership. The default value is `keycloak`. Separate multiple IDs with a comma.

```properties
oauth2_clientsWithPermissions=keycloak,okta
```

When logging in through a provider outside the list, WebJET CMS skips membership synchronization.

### Provider detection

The Provider ID is obtained in `AbstractOAuth2SuccessHandler.getProviderId()`:

```java
protected String getProviderId(Authentication authentication) {
    if (authentication instanceof OAuth2AuthenticationToken) {
        OAuth2AuthenticationToken oauth2Token = (OAuth2AuthenticationToken) authentication;
        return oauth2Token.getAuthorizedClientRegistrationId();
    }
    return null;
}
```

The check to see if rights should be synchronized is done in `AbstractOAuth2SuccessHandler.shouldSyncPermissions()`:

```java
protected boolean shouldSyncPermissions(String providerId) {
    if (providerId == null) return false;
    String configuredProviders = Constants.getString("oauth2_clientsWithPermissions");
    if (Tools.isEmpty(configuredProviders)) return false;
    List<String> providers = List.of(Tools.getTokens(configuredProviders, ","));
    return providers.contains(providerId);
}
```

### Group extraction

Group extraction is done in `AbstractOAuth2SuccessHandler.extractGroupsFromOAuth2()` and supports various formats:

1. **Basic attributes**: `groups`, `roles`, `group_membership`
2. **Keycloak realm_access**: `realm_access.roles`
3. **Keycloak resource_access**: `resource_access.{client}.roles`
4. **Spring Security authorities**: Automatically extracted roles (with the `ROLE_` prefix removed)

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

Auxiliary methods for extraction:

- `extractFromAttribute()` - ​​extracts from simple attributes
- `extractFromResourceAccess()` - ​​extracts from Keycloak `resource_access`
- `extractFromRealmAccess()` - ​​extracts from Keycloak `realm_access`
- `extractRolesFromClientResource()` - ​​extracts roles from a specific client
- `extractRolesFromRolesObject()` - ​​helper method for extraction from the roles object

### Group mapping

WebJET CMS compares each received group or role name with the names of existing groups. The entire name must match, including case. If it finds a user group and a rights group with the same name in the administration, it will assign the user to both. An unknown name will not create a new group.

Changes to IAM membership will take effect the next time you log in to the zone via OAuth2. WebJET CMS will replace existing memberships of synchronized types based on current matches, including memberships previously added manually. If Spring Security does not retrieve any names from the attributes and permissions, it will skip the synchronization. If it retrieves names but none match the local group, it will remove existing memberships of synchronized types.

**Admin zone** (`OAuth2AdminSuccessHandler.synchronizeUserGroups()`):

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

**User zone** (`OAuth2UserSuccessHandler.synchronizeUserGroups()`):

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

## Admin rights

### Automatic setup of admin rights (admin zone only)

For configured OAuth2 providers (defined in `oauth2_clientsWithPermissions`), admin rights are set automatically in the **admin zone** based on the configuration variable:

```properties
NTLMAdminGroupName=admin
```

When WebJET CMS finds the value `NTLMAdminGroupName` among the received names during synchronization, it allows the user to enter the administration. If it has a list of names, but this value is missing from it, it removes the permission to enter. If the `NTLMAdminGroupName` setting is empty or the list of names is empty, it leaves the current administrator flag. There is no need to create a local group with the same name for the comparison with `NTLMAdminGroupName`.

**Important**: Admin rights are checked after group synchronization. If a user does not have admin rights, login to the admin zone is denied with the error `accessDenied`.

**User zone**: `OAuth2UserSuccessHandler` **does not set** admin rights - this is for the admin zone only.

## Security aspects

### Limitations of OAuth2 processes

1. **Configurable synchronization** - Synchronization of groups and admin rights only works for OAuth2 providers configured in `oauth2_clientsWithPermissions`
2. **Email validation** - Each user must have a valid email attribute
3. **Email Uniqueness** - If the database finds multiple accounts for an email, WebJET will reject the login before the user is created or updated. For administrator recommendations, see [Security Tests](../../sysadmin/pentests/README.md#email-uniqueness-when-logining-via-oauth2).
4. **Verified Email** - The provider must confirm ownership of the email address. The `email_verified` attribute may only be missing for registrations listed in `oauth2_clientsAllowMissingEmailVerified`.
5. **Exact Email Match** - Database search is not case sensitive (e.g. PostgreSQL or MariaDB with `utf8mb4_general_ci` collation). Therefore, login will be denied if the found user's email differs from the OAuth2 email in any way other than case.
6. **Administration Providers** - When logging into administration via OAuth2, WebJET CMS only accepts providers allowed in `oauth2_clientsIncludeAdmin`.
7. **Two-step verification for administrators** – After logging in via OAuth2, WebJET will also request a code when entering via the customer zone if the administrator has two-step verification enabled on the account. With `isGoogleAuthRequiredForAdmin=true` WebJET requires a code from each administrator. If the account does not yet have a paired authenticator, WebJET displays a QR code to set it up. This check also applies if the second factor is required by Keycloak itself. [Setting up two-step verification on an account](../../redactor/admin/logon.md#setting-up-two-step-verification)

### Error handling

OAuth2 integration includes two types of error handling:

**1. Authentication errors** (`OAuth2DynamicErrorHandler`):

Handles errors that occur during OAuth2 authentication (e.g. invalid token, server error):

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

**Error mapping to codes:**

| Exception | Error code |
| --------- | ---------- |
| `OAuth2AuthorizationCodeRequestTypeNotSupported` | `oauth2_provider_not_configured` |
| `OAuth2AuthenticationException` with `invalid_token` /`invalid_grant` | `oauth2_invalid_token` |
| `OAuth2AuthenticationException` with `access_denied` | `oauth2_access_denied` |
| `OAuth2AuthenticationException` with `server_error` | `oauth2_server_error` |
| `AuthorizationRequestNotFoundException` | `oauth2_authorization_request_not_found` |
| `ClientAuthorizationException` | `oauth2_client_authorization_failed` |
| Other | `oauth2_authentication_failed` |

**2. Errors in Success Handlers** (`handleError`):

Common method in `AbstractOAuth2SuccessHandler` using `OAuth2LoginHelper`:

```java
// Pomocná metóda pre spracovanie OAuth2 chýb
protected void handleError(HttpServletRequest request, HttpServletResponse response,
                          String errorCode, String redirectUrl) throws IOException {
    HttpSession session = request.getSession();
    session.setAttribute("oauth2_logon_error", errorCode);
    response.sendRedirect(redirectUrl);
}
```

**Admin zone** (`OAuth2AdminSuccessHandler`):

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

**User zone** (`OAuth2UserSuccessHandler`):

```java
// Chyby sa uložia do session a používateľ je presmerovaný na /
handleError(request, response, "oauth2_email_not_found", "/");
handleError(request, response, "oauth2_user_create_failed", "/");
handleError(request, response, "oauth2_exception", "/");
```

### Error handling in AdminLogonController

AdminLogonController reads errors from the session and displays the corresponding error messages:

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

**Error types:**

- `oauth2_email_not_found` - ​​OAuth2 provider did not return email attribute
- `oauth2_user_create_failed` - ​​Failed to create new user in database
- `oauth2_exception` - ​​General error during OAuth2 process
- `accessDenied` - ​​The user does not have admin rights after rights synchronization, or does not exist and the provider does not synchronize rights
- `oauth2_email_not_verified` - ​​Attribute `email_verified` has the value `false` or an invalid value, or is missing and registration is not allowed with an exception.
- `oauth2_login_not_allowed` - ​​The provider is not allowed to log in to the administration, the database found multiple accounts for the same email, or the email of the found user differs from the email from OAuth2 even after taking into account the case.

### Translation keys

To display error messages correctly, the following translation keys must be defined in the `text.properties` files:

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

`OAuth2LoginHelper` is a helper class with shared functionality for OAuth2 processing. It provides:

### Login type detection

```java
// Zistí, či ide o admin prihlásenie (na základe session atribútu)
boolean isAdminLogin = OAuth2LoginHelper.isAdminLogin(request);

// Zistí typ prihlásenia a odstráni session atribút (jednorazové použitie)
boolean isAdminLogin = OAuth2LoginHelper.isAdminLoginAndClear(request);
```

### Error handling

```java
// Nastaví chybu do session a presmeruje podľa typu prihlásenia
OAuth2LoginHelper.handleError(request, response, "oauth2_error_code", isAdminLogin);

// Alebo s explicitnou redirect URL
OAuth2LoginHelper.handleError(request, response, "oauth2_error_code", "/custom/redirect/");
```

### Redirect URL constants

```java
OAuth2LoginHelper.getAdminRedirectUrl();  // "/admin/logon/"
OAuth2LoginHelper.getUserRedirectUrl();   // "/"
OAuth2LoginHelper.getErrorRedirectUrl(isAdminLogin);  // Podľa typu
```

## OAuth2 Dynamic Success Handler

### Operating principle

`OAuth2DynamicSuccessHandler` decides which handler to use based on the session attribute `oauth2_is_admin_section` using `OAuth2LoginHelper`:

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

### Setting the session attribute

**Admin zone**: `AdminLogonController.showLogonForm()` sets:

```java
session.setAttribute("oauth2_is_admin_section", true);
```

**User zone**: The logon controller for the customer zone sets `false` or sets nothing (default is user handler).

## Login page

### Displaying OAuth2 buttons

OAuth2 buttons are displayed automatically if the configuration variable `oauth2_clients` is set:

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

To automatically redirect from the administration login page, set `oauth2_adminLogonAutoRedirect` to the client display name. For example, for `oauth2_keycloakClientName=Keycloak Login`, enter `oauth2_adminLogonAutoRedirect=Keycloak Login`. The scope of this setting is explained in the [Corporate SSO and local password login](#corporate-sso-and-local-password-login) section.

### Generating OAuth2 URLs

`AdminLogonController` automatically generates OAuth2 URLs for all configured providers:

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

## Diagnostics and debugging

### Logging

If you successfully log in to both the administration and customer zones via OAuth2, you will find the local login name in the audit `USER_LOGON`. This record is also created at the normal operational logging level `INFO`.

When troubleshooting account pairing or group synchronization issues, enable the `DEBUG` level for the `sk.iway.iwcm.system.spring.oauth2` package. In the log, you will see the provider, attribute names received, login name after account pairing, and group mapping result. WebJET does not add a separate email field to these messages. If the login name is an email address, it will appear in diagnostics and in the audit. [Setting Logging Levels](../../sysadmin/audit/audit-log-levels.md)

When a login is denied, WebJET writes a reason at the `WARN` or `ERROR` level, for example, that the provider did not verify the email. In the event of an authentication error from the provider, an internal error code, for example, `oauth2_access_denied`, is written to the operational log and `USER_LOGON` audit log. The exception text from the provider is not transferred to these records.

### Common problems

1. **Missing email** - OAuth2 provider does not return email attribute
   - Check scopes: `openid,profile,email`
   - Error: `oauth2_email_not_found`

2. **Invalid Configuration** - Invalid OAuth2 endpoint URL
   - Check all URIs in the configuration
   - All parameters must be set for custom providers

3. **Groups not syncing** - Provider not configured in `oauth2_clientsWithPermissions` or incorrect group names
   - Check `oauth2_clientsWithPermissions` configuration
   - Verify group names in WebJET vs OAuth2 provider
   - See logs at DEBUG level for details of group extraction

4. **Redirect URI** - Incorrectly set redirect URI at the provider
   - Format: `{baseUrl}/login/oauth2/code/{registrationId}`
   - Example: `https://your-domain.com/login/oauth2/code/keycloak`

5. **Admin zone vs User zone** - Login is directed to the wrong handler
   - Check the setting of the `oauth2_is_admin_section` session attribute
   - Admin logon page must set this attribute

6. **Missing admin rights** - User cannot access the admin area
   - Check `NTLMAdminGroupName` configuration
   - Verify the presence of the admin group in OAuth2 groups
   - Error: `accessDenied`

## Configuration examples

### Keycloak with WebJET

**Creating a client in Keycloak:**

- Client ID: `webjetcms-client`
- Client Protocol: `openid-connect`
- Access Type: `confidential`
- Valid Redirect URIs: `https://your-domain.com/login/oauth2/code/keycloak`
- Standard Flow Enabled: `ON`
- Direct Access Grants Enabled: `OFF` (recommended)

**Configuration in WebJET:**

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

**Groups in Keycloak:**

- Create groups with names identical to WebJET groups
- Assign users to appropriate groups
- Admin group: `webjet-admin` (by NTLMAdminGroupName)
- Map groups to tokens (Client Scopes - dedicated scope - Add mapper - Group Membership)

**Testing:**

- Log in via OAuth2 on the admin page: `https://your-domain.com/admin/logon/`
- Verify group synchronization in the WebJET admin interface
- Check logs for detailed synchronization information

### Internal and customer realm in Keycloak

If editors log in to `admin.example.sk` and customers to `www.example.sk`, create a separate client in each realm. In WebJET, use `keycloak` registration for the internal realm and `keycloakpublic` registration for the customer realm.

```properties
oauth2_clients=keycloak,keycloakpublic
oauth2_clientsIncludeAdmin=keycloak
oauth2_clientsIncludeUser=keycloakpublic
oauth2_clientsWithPermissions=keycloak
```

WebJET will offer customers `keycloakpublic` on the login page. When logging in with an account with administrative rights via OAuth2, it will only accept `keycloak` registration, even when entering via the customer zone. Groups and rights are synchronized only from this registration.

In Keycloak, set each client's **Valid Redirect URIs** field to only the exact return address of their host. Replace the domain names with your own.

| Client in Keycloak | Valid Redirect URIs |
| --- | --- |
| Client in internal realm | `https://admin.example.sk/login/oauth2/code/keycloak` |
| Client in the customer realm | `https://www.example.sk/login/oauth2/code/keycloakpublic` |

### Google OAuth2

```properties
oauth2_clients=google
oauth2_googleClientId=your-google-client-id.apps.googleusercontent.com
oauth2_googleClientSecret=your-google-client-secret
```

**Note**: For Google OAuth2, groups are **not** synchronized because Google is not in `oauth2_clientsWithPermissions`. You need to use a provider like Keycloak or Okta to synchronize groups.

### OAuth2 for customer zone (User logon)

The standard login form for OAuth2 remembers the page address in the session attribute `oauth2_user_redirect`. When logging in with a password, redirection based on the user group will still be used (`afterLogonRedirectGroup_4` for group with ID 4), or `successUrl`. If the visitor opened a protected file, its address in `afterLogonRedirect` takes precedence for both login methods.

If you have your own configuration variable value `logonPreservedSessionObjects`, add `oauth2_user_redirect` to the list. This will return the user to the original page even if they choose OAuth2 after a failed password login.

In your own customer zone controller, you can use the same method as the standard form.

```java
@GetMapping("logon/")
public String showLogonForm(ModelMap model, HttpServletRequest request) {
    model.addAttribute("logonUrls", OAuth2LoginHelper.getLogonUrls(false, request));
    return USER_LOGON_FORM;
}
```

**Difference from the admin zone:**

- **Does not** set the `oauth2_is_admin_section` session attribute (or sets it to `false`)
- The login page address in `oauth2_user_redirect` will only be used when logging in via OAuth2 and only once.
- OAuth2UserSuccessHandler:
  - Synchronizes only user groups
  - Does not set permission groups
  - Does not set admin flag
  - Does not require admin rights

## Implementation overview

OAuth2 integration is implemented using the Spring Security OAuth2 module and includes:

- **Spring Security configuration** - Configuring OAuth2 clients and endpoints
- **OAuth2DynamicSuccessHandler** - Dynamic decision-making between admin and user handler after successful authentication
- **OAuth2DynamicErrorHandler** - Handling errors during OAuth2 authentication with redirection to the correct logon page
- **OAuth2LoginHelper** - Helper class with shared functionality for OAuth2 processing (login type detection, error handling)
- **Two types of Success Handlers**:
  - **OAuth2AdminSuccessHandler** - For admin zone (synchronizes user groups + permission groups + admin flag)
  - **OAuth2UserSuccessHandler** - For user zone (only synchronizes user groups)
- **AbstractOAuth2SuccessHandler** - Common base class with functionality for both handlers
- **Automatic group synchronization** - Mapping groups from OAuth2 provider to WebJET groups (only for configured providers)
- **Admin rights from OAuth2** - Automatic setting of admin rights based on groups (admin zone only)

## Architecture

### Main components

1. [SpringSecurityConf](../../../../src/main/java/sk/iway/iwcm/system/spring/SpringSecurityConf.java)

   - Configuring OAuth2 clients
   - Registering OAuth2DynamicSuccessHandler and OAuth2DynamicErrorHandler
   - Configuring authorized client service

2. [OAuth2LoginHelper](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2LoginHelper.java)

   - Helper class with shared functionality for OAuth2 processing
   - Login type detection (admin/user)
   - Error handling and redirection

3. [OAuth2DynamicSuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2DynamicSuccessHandler.java)

   - Dynamic decision-making between admin and user processor
   - Uses OAuth2LoginHelper to distinguish login type

4. [OAuth2DynamicErrorHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2DynamicErrorHandler.java)

   - Handling errors during OAuth2 authentication
   - Mapping exceptions to error codes
   - Redirect to the correct logon page (admin/user)

5. [AbstractOAuth2SuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/AbstractOAuth2SuccessHandler.java)

   - Abstract base class for OAuth2 Success Handlers
   - Common functionality for extracting groups and attributes from OAuth2
   - Error handling via session

6. [OAuth2AdminSuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2AdminSuccessHandler.java)

   - Processing successful OAuth2 authentication for **admin zone**
   - Create or update a user
   - Synchronization of groups and rights (user groups + permission groups)
   - Setting admin rights

7. [OAuth2UserSuccessHandler](../../../../src/main/java/sk/iway/iwcm/system/spring/oauth2/OAuth2UserSuccessHandler.java)

   - Processing successful OAuth2 authentication for **customer zone**
   - Synchronize only user groups (not permission groups)
   - Does not set admin rights

8. [AdminLogonController](../../../../src/main/java/sk/iway/iwcm/logon/AdminLogonController.java)

   - Display OAuth2 login links on the logon page
   - Generating URLs for OAuth2 providers
   - Handling OAuth2 errors from session
   - Setting the `oauth2_is_admin_section` attribute

9. [Logon Template](../../../../src/main/webapp/admin/skins/webjet8/logon-spring.jsp)
   - Display OAuth2 login buttons

## API reference

### OAuth2LoginHelper

Helper class with shared functionality:

- `isAdminLogin(request)` - ​​Determines if this is an admin login based on the session attribute
- `isAdminLoginAndClear(request)` - ​​Detects login type and removes session attribute
- `getErrorRedirectUrl(isAdminLogin)` - ​​Returns redirect URL for error based on login type
- `getAdminRedirectUrl()` - ​​Returns the redirect URL for the admin zone (`/admin/logon/`)
- `getUserRedirectUrl()` - ​​Returns the redirect URL for the user zone (`/`)
- `handleError(request, response, errorCode, redirectUrl)` - ​​Sets an error in the session and redirects
- `handleError(request, response, errorCode, isAdminLogin)` - ​​Sets an error and redirects by type

### OAuth2DynamicErrorHandler

Handler for OAuth2 authentication errors:

- `onAuthenticationFailure()` - ​​Handles the error, detects the login type and redirects to the correct logon page
- `getErrorCodeFromException()` - ​​Maps exceptions to error codes for the translation table

### OAuth2DynamicSuccessHandler

Dynamic router for OAuth2 authentication:

- `onAuthenticationSuccess()` - ​​Decides between admin and user processor using `OAuth2LoginHelper.isAdminLoginAndClear()`

### AbstractOAuth2SuccessHandler

Abstract base class with common functionality:

- `onAuthenticationSuccess()` - ​​Abstract method implemented in descendants
- `getUsernameAttribute()` - ​​Returns the attribute name for username from the configuration (`oauth2_usernameAttribute`), or the default value `preferred_username`
- `createNewUserFromOAuth2()` - ​​Creating a new user from OAuth2 data
- `updateExistingUserFromOAuth2()` - ​​Updating an existing user
- `getProviderId()` - ​​Finding OAuth2 provider ID from authentication
- `shouldSyncPermissions()` - ​​Checking if the provider has rights synchronization configured
- `extractGroupsFromOAuth2()` - ​​Extract groups from OAuth2 attributes (all formats)
- `extractFromAttribute()` - ​​Extraction from simple attributes
- `extractFromResourceAccess()` - ​​Extraction from Keycloak `resource_access`
- `extractFromRealmAccess()` - ​​Extraction from Keycloak `realm_access`
- `extractRolesFromClientResource()` - ​​Extracting roles from a specific client
- `extractRolesFromRolesObject()` - ​​Helper method for extraction from roles object
- `handleError()` - ​​Helper method for handling OAuth2 errors via session

### OAuth2AdminSuccessHandler (Admin zone)

Handler for admin zone:

- `onAuthenticationSuccess()` - ​​Main entry point after successful authentication
- `applyOAuth2Permissions()` - ​​Applying rights from OAuth2 (user groups + permission groups + admin flag)
- `removeAllGroupAssignments()` - ​​Removal from all groups (user + permission)
- `synchronizeUserGroups()` - ​​Synchronization of user groups and permission groups

### OAuth2UserSuccessHandler (User zone)

Handler for customer zone:

- `onAuthenticationSuccess()` - ​​Main entry point after successful authentication
- `applyOAuth2UserGroups()` - ​​Apply only user groups (not permission groups, not admin flag)
- `removeAllGroupAssignments()` - ​​Removal from all user groups
- `synchronizeUserGroups()` - ​​Synchronization of user groups only

### SpringSecurityConf

Methods for OAuth2 configuration:

- `filterChain()` - ​​Registers `OAuth2DynamicSuccessHandler` as a success handler
- `clientRegistrationRepository()` - ​​Bean for registering OAuth2 clients (returns empty implementation if there are no clients)
- `buildClientRegistration()` - ​​Create a configuration for a specific provider (supports Google, Facebook, GitHub, Okta + custom)
- `authorizedClientService()` - ​​Bean for managing authorized clients

### AdminLogonController

Methods for OAuth2 admin login:

- `showLogonForm()` - ​​Sets the session attribute `oauth2_is_admin_section` and generates an OAuth2 URL
- Handles OAuth2 errors from the session and displays appropriate error messages
