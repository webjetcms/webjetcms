# API authorization

An external system can call the same REST services under `/admin/rest/` that are used by the WebJET CMS administration via the API key. For example, it can work with web pages and folders, [build pages from Page Builder blocks](../../frontend/page-builder/blocks.md#build-pages-from-blocks-via-rest-api) or read submitted forms without modifying the CMS source code. Each call is made with the permissions of the account to which the key belongs. When logging in with an API key, a CSRF token is not required.

API key login is enabled by default. It is controlled by the value `api-token` in [configuration variable `springSecurityAllowedAuths`](../../sysadmin/pentests/README.md#configuration).

An API key can only be used for an account that does not require [two-step verification](../../redactor/admin/logon.md#two-step-verification) when logging in. Once verification is enabled, an already issued key will also stop working.

## Key setting

The API key is assigned to a real user account. In the user editing section, in the Personal data tab, enter the key in the API key field. We recommend entering the character ```*``` to generate a random API key. After generation, the key and the value that is entered in the HTTP header will be displayed in the notification.

![](api-key-notification.png)

## Sending the key

The specified API key is sent in the HTTP header ```x-auth-token``` (the header name can be changed in the conf. variable ```logonTokenHeaderName```) in the format ```base64(login:token)```. The exact value will be displayed in the notification when the random token is generated.

In the examples, the environment variable `WEBJET_AUTH_TOKEN` contains the header value from the notification.

```shell
# Zoznam webových stránok v priečinku 25
curl 'https://cms.example.com/admin/rest/web-pages/all?groupId=25' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"

# Detail stránky s ID 4
curl 'https://cms.example.com/admin/rest/web-pages/4' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"
```

## Reading submitted forms

To read saved responses, an account with administrative access needs permission to the **Forms** application (`cmp_form`) and access to the specific form. The same restrictions on editable pages and folders apply as in [form list](../../redactor/apps/form/README.md).

The following request loads the first page of form responses named `kontakt`. The `content` field contains up to 20 records. To get the next page, increment the `page` parameter by one.

```shell
curl 'https://cms.example.com/admin/rest/forms-list/all?detail=true&formName=kontakt&page=0&size=20' \
  --header "x-auth-token: ${WEBJET_AUTH_TOKEN}"
```

For example, if CRM should receive a response immediately upon completion of a multistep form, the developer can add a [custom handler](../apps/multistep-forms/README.md#custom-form-handling) for that form.

## List of all REST services

You can get a list of all REST services by running WebJET locally at URL address ```/admin/swagger-ui/index.html``` (requires setting config variable ```swaggerEnabled``` to ```true```).

![](swagger.png)

## Technical information

Authorization is provided using the ```SpringSecurity``` filter implemented in the ```sk.iway.iwcm.system.spring.ApiTokenAuthFilter``` class. The filter is initialized in ```sk.iway.webjet.v9.V9SpringConfig.configureSecurity```. Technically, the standard login of the specified user takes place, then after the HTTP request is made, ```session``` is invalidated.
