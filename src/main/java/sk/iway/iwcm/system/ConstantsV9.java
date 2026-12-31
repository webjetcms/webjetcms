package sk.iway.iwcm.system;

import java.util.ArrayList;
import java.util.List;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;

/**
 * Defines default configuration values introduced for WebJET 9 and later versions.
 * Defaults already declared in {@link Constants} must be updated there instead of
 * being overridden in this class.
 */
public class ConstantsV9 {

	private ConstantsV9() {
	}

	/**
	 * Initializes configuration values introduced for WebJET 9.
	 *
	 * This method is reimplemented in the WebJET 9 distribution and must remain compatible with it.
	 */
	public static void clearValuesWebJet9() {
		Constants.setString("syncExportStorageDir", "auto", Constants.mods(Constants.MOD_SYNC, Constants.MOD_SECURITY),
				"Spoločný neverejný adresár pre importy, exporty a históriu obnovy všetkých domén. Hodnota auto použije WEB-INF/tmp/sync-export/ v globálnom cloudStaticFilesDir alebo pri jeho prázdnej hodnote v koreňovom adresári aplikácie. Vlastnú cestu zadajte ako absolútnu alebo s makrom {ROOT_PATH}. V klastri použite zdieľané úložisko.");
		Constants.setString("chunksQuantity", "25", Constants.MOD_PERFORMANCE, "Pocet zaznamov spracovanych v jednej davke pri importe cez DataTable.");
		Constants.setString("componentsNotCacheable", "/reservation/reservation_list.jsp,/reservation/room_list.jsp,/forum/forum_mb.jsp,"
				+ "/user/logon.jsp,/user/forget_password.jsp,/user/change_password.jsp,"
				+ "sk.iway.iwcm.components.reservation.MyReservationsApp,sk.iway.iwcm.components.reservation.DayBookApp,"
				+ "sk.iway.iwcm.components.reservation.TimeBookApp",
				Constants.mods(Constants.MOD_PERFORMANCE, Constants.MOD_SECURITY), "Komponenty, ktorých výstup sa pri vložení do stránky vždy vygeneruje znova aj pri nastavenom cacheMinutes. Zadajte konce ciest k JSP začínajúce lomkou alebo presné názvy Spring beanov z INCLUDE, oddelené čiarkou.");
		Constants.setString("propertiesAdminKeys",
			  "button.*\ncomponent.calendar.month.*\ndayfull.*\ncomponents.forms.alert.gdpr\ngroupslist.docid_url\nwebstranky.folder_id\ndefault.project.name\neditor.paragraph\neditor.h1\neditor.h2\neditor.h3\neditor.h4\neditor.h5\neditor.h6,admin.conf_editor.do_you_really_want_to_restart,admin.conf_editor.restarted\neditor.preview\neditor.tab.*,components.import_web_pages.menu,editor.newDocumentName,history.editPage,history.showPage,groupslist.compare,groupslist.edit_dir,editor.save_as_abtest.confirm.title,editor.save_as_abtest.confirm.text,editor.save_as_abtest,stat_doc.pageStat,web_pages_list.link_check_button,menu.logout,pagebuilder.modal.tab.size,pagebuilder.modal.visibility.*,datatable.tab.*,text.warning,text.info,editor.directory_name,editor.confirmExitMessage,menu.forms,datatables.quill.toolbar.*,editor.form.sl.name,editor.form.sl.value,components.file_archiv.name,admin.dragDropFiles.*,components.search.rag_answer,temp_edit.HTMLCode",
			  Constants.MOD_PROPERTIES, "Zoznam prekladovych klucov dostupnych cez administracne REST API, oddelenych novym riadkom alebo ciarkou; znak * na konci znamena prefix.");
		Constants.setInt("webpagesTreeAutoOpenLimit", 2, Constants.mods(Constants.MOD_EDITOR, Constants.MOD_WEBPAGES), "Maximalny pocet korenovych priecinkov, pri ktorom sa strom webovych stranok automaticky otvori.");
		Constants.setString("webpagesTreeDefaultSettings", "{\n"
				+ "\t\"showId\": false,\n"
				+ "\t\"showPriority\": false,\n"
				+ "\t\"showPages\": false,\n"
				+ "\t\"showFoldersDt\": false,\n"
				+ "\t\"treeWidth\": 4,\n"
				+ "\t\"treeSortType\": \"priority\",\n"
				+ "\t\"treeSortOrderAsc\": true,\n"
				+ "\t\"showRealName\": false\n"
				+ "}", Constants.MOD_WEBPAGES,
				"Predvolené nastavenie zobrazenia stromu webových stránok vo formáte JSON. Použije sa iba ak používateľ nemá uložené vlastné nastavenie jstreeSettings_web-pages-list.");
		Constants.setString("deepl_auth_key", "", Constants.MOD_TRANSLATIONS, "Preklady - authentifikacny kluc k sluzbe deepl.com pre preklad textov");
		Constants.setString("deepl_api_url", "https://api-free.deepl.com/v2/translate", Constants.MOD_TRANSLATIONS, "URL adresa pre API volanie DeepL prekladu, ak mate PRO ucet pouzite https://api.deepl.com/v2/translate");
		Constants.setString("deepl_api_usage_url", "/v2/usage", Constants.MOD_TRANSLATIONS, "URL adresa pre API volanie DeepL statistiky pouzitia");

		Constants.setInt("formsDatatableServerSizeLimit", 5000, Constants.mods(Constants.MOD_PERFORMANCE, Constants.MOD_FORMMAIL),
				"Minimalny pocet zaznamov formularu pre ktore sa uz pouzije serverove strankovanie.");

		Constants.setInt("adminlogDescriptionMaxLength", 60000, Constants.MOD_AUDIT,
				"Maximálny počet znakov opisu udalosti v databázovom audite. Pre údaje požiadavky sa k limitu pripočíta 5000 znakov. 0 = bez obmedzenia. Pri zvýšení overte kapacitu stĺpca description.");
		Constants.setBoolean("loggingInMemoryEnabled", false, Constants.MOD_AUDIT,
				"Aktivovanie ukladania posledných log záznamov do pamäte pre jednoduchšiu kontrolu logov.");
		Constants.setInt("loggingInMemoryQueueSize", 200, Constants.MOD_AUDIT,
				"Maximalny počet log záznamov držaných v pamäti.");
		Constants.setString("passwordHashAlgorithm", "bcrypt", Constants.MOD_PASSWORD, "Meno algoritmu pre hashovanie, možné hodnoty bcrypt alebo sha-512");
		Constants.setInt("bcryptSaltRounds", 12, Constants.MOD_PASSWORD, "log2 počtu opakovaní saltovania pri bcrypt algoritme hashovania hesiel");

		// Domain and folder containing dashboard news
		Constants.setString("overviewJsonUrl", "https://docs.webjetcms.sk/json/", Constants.MOD_SYSTEM_ADMIN, "Zakladna URL adresa pre nacitanie zoznamu noviniek na administracnom dashboarde.");
		Constants.setInt("dashboardSocialRefreshHours", 8, Constants.MOD_SYSTEM_ADMIN, "Počet hodín medzi kontrolami externých noviniek na dashboarde. Rozbalenie noviniek vždy overí aktuálny JSON. Hodnota 0 alebo záporná vypne načítavanie aj zobrazenie externých noviniek a obrázkov; odkazy na sociálne siete zostanú.");
		Constants.setString("adminDocumentationSearchUrl", "https://docs.webjetcms.sk/rest/v1/rag/markdown/search", Constants.MOD_SYSTEM_ADMIN, "Valid full HTTP(S) URL of the documentation search endpoint, including its path, used by administration quick search. An empty value disables documentation search and hides its scope. Query, language and directory parameters are added automatically. Its protocol, host and port are also used for documentation and help links.");
		Constants.setBoolean("adminDocumentationAlwaysSearch", false, Constants.MOD_SYSTEM_ADMIN, "Automatically send administration search queries to the configured documentation service after a two-second pause for at least eight characters. Enable only when the documentation service is approved to receive internal queries. Otherwise documentation is searched only on explicit request.");
		Constants.setString("languages", "sk,cz,en,de,pl,hu,cho,ru,esp", Constants.MOD_LOCALIZATION, "Zoznam jazykov pre webjet cms");

		Constants.setString("jpaToLowerFields", "description,questionText,notifyIntrotext,question,data,dataAsc,htmlHead,htmlData,attachments,message,files,html,note,descriptionLong*,answer,afterBodyData,value,mediaInfo*,userNote,messageText,htmlCode,purpose,content,propValue,defaultValue,dataResult,descriptionText,scriptBody,relatedPages,name", Constants.MOD_DATABASE, "Zoznam nazvov CLOB stlpcov pre ktore sa v pripade Oracle pouzije LOWER funkcia pri vyhladavani");

		Constants.setInt("datatablesExportMaxRows", 50000, Constants.MOD_PERFORMANCE, "Datatables - maximalny pocet riadkov, ktore je mozne naraz exportovat.");
		Constants.setInt("javaMinimalVersion", 17, Constants.MOD_CONFIG, "Minimalna podporovana verzia jazyka Java");
		Constants.setInt("dbInClauseMaxItems", 1000, Constants.mods(Constants.MOD_CONFIG, Constants.MOD_PERFORMANCE),
				"Maximum number of values per IN/NOT IN list generated by DB and JpaTools helpers. Oracle is capped at 1000; non-positive values use 1000. Splitting does not reduce the total number of bind parameters.");
		Constants.setInt("fulltextMaxHtmlLength", 2000000, Constants.mods(Constants.MOD_SEARCH, Constants.MOD_PERFORMANCE),
				"Maximum number of input HTML characters processed by removeHtmlTagsKeepLength before stripping commands and tags. Excess input is truncated and logged; non-positive values use 2000000.");

		Constants.setBoolean("2factorAuthEnabled", true, Constants.mods(Constants.MOD_SECURITY, Constants.MOD_SYSTEM_ADMIN), "Umoznuje vypnut moznost pridania 2factor autorizacie pre administratorov. Pouziva sa v pripade SSO integracie, kedy sa prihlasovania vykonava na externom serveri.");
		Constants.setBoolean("2factorAuthAllowEnrollmentWithoutPassword", false, Constants.MOD_SECURITY,
				"Allow all administrators, including local accounts, to enable two-factor authentication without re-entering their password. A code from the new device is still required.");

        Constants.setString("seo.defaultSearchBot", "google.sk", Constants.MOD_SEO, "Predvolený vyhľadávač pre nové kľúčové slová");
        Constants.setBoolean("seo.trackNewPageKeywords", false, Constants.MOD_SEO, "Sledovať pozíciu nových fráz z editora stránky");
		Constants.setString("seo.serpApiKey", "", Constants.MOD_SEO, "API kluc k SerpAPI pre vyhladavanie pozicii klucovych slov");
		Constants.setInt("seo.serpApiGoogleMaxResult", 10, Constants.MOD_SEO, "Maximalny pocet zaznamov ktore ma Google vratit pri prehladavani pozicie SEO keywords");

		Constants.setString("structureMirroringAutoTranslatorLogin", "autotranslator", Constants.mods(Constants.MOD_STRUCTURE_MIRRORING, Constants.MOD_TRANSLATIONS), "Login usera, ktorý sa využíva na auto prekladanie. Slúži pri prekladaní (názvu, tela) web stránok a pri indikácií že do web stránky ešte nezasiahol normálny používateľ.");

		Constants.setBoolean("multigroupRedirectSlavesToMaster", false, Constants.mods(Constants.MOD_EDITOR, Constants.MOD_REDIRECTS), "Pri ulozeni stranky vo viacerych priecinkoch nastavuje sposob zobrazenia slave stranok. Pri hodnote true su presmerovane na master, pri hodnote slave su zobrazene ako samostatne stranky.");

		Constants.setBoolean("clusterHostnameTrimFromEnd", false, Constants.MOD_SYSTEM_CLUSTER, "Rezim ziskania hostname pre cluster. Ak je hodnota true, tak sa hostname ziskava ako 16 znakov od konca, inak 16 znakov od zaciatku.");
		Constants.setInt("clusterAutoRandomDelay", 10000, Constants.mods(Constants.MOD_SYSTEM_CLUSTER, Constants.MOD_PERFORMANCE), "Maximalny nahodny delay v milisekundach pridany v auto cluster rezime pri starte CRON uloh a ClusterRefresher. Hodnota 0 vypne nahodny delay.");

		Constants.setBoolean("attrAlwaysCleanOnSave", false, Constants.MOD_EDITOR, "Po nastaveni na true sa vzdy pri ulozeni stranky premaze zoznam atributov");

		Constants.setString("DocTools.removeCharsDir", "[^a-zA-Z/_0-9\\-\\.=]", Constants.mods(Constants.MOD_SECURITY, Constants.MOD_FILES, Constants.MOD_WEBPAGES), "Regex pre znaky, ktore sa maju odstranit z nazvu suboru/adresara. Pouziva sa v metode DocTools.removeCharsDir(). Hodnota premennej sa reloadne za behu.");

		Constants.setString("FileBrowserTools.forbiddenSymbols", "@,#,+,{,},=", Constants.mods(Constants.MOD_SECURITY, Constants.MOD_FILES), "Zoznam zakazanych znakov v nazve suboru/adresara. Okrem defaultne zakazanych znakov sa pomocou konfiguracnej premennej definuju dalsie zakazane znaky. Oddelujeme ich ciarkou. Pouziva sa v metode FileBrowserTools.hasForbiddenSymbol(). Hodnota premennej sa reloadne iba pri starte.");

		Constants.setBoolean("structureMirroringDisabledOnCreate", true, Constants.MOD_STRUCTURE_MIRRORING, "Pri hodnote true budu novo vytvorene zrkadlene stranky mat vypnute zobrazenie aby sa nezacali ihned zobrazovat");

		Constants.setInt("restaurantMenu.alergensCount", 14, Constants.MOD_RESTAURANT_MENU, "Maximalny pocet alergenov, tie sa ziskavaju z prekladovych klucov s prefixom components.restaurant_menu.alergen");

		Constants.setString("ntlmLogonAction.charsetEncoding", "windows-1250", Constants.MOD_NTLM, "Nazov kodovania, ktore sa pouzije pre prekodovanie znakov ziskanych z LDAP servera. Ak je hodnota prazdna, tak sa nevykona ziadne prekodovanie.");

		Constants.setString("webpagesFunctionsPerms", "menuWebpages|cmp_blog|cmp_blog_admin|cmp_news|cmp_abtesting|cmp_basket", Constants.mods(Constants.MOD_SECURITY, Constants.MOD_EDITOR), "Zoznam prav pre funkcie web stranok, ktore sa pouzivaju aj v inych moduloch ako blog, novinky atd.");
		Constants.setString("bloggerAppPermissions", "menuGallery,menuInquiry,cmp_quiz,cmp_form", Constants.MOD_BLOG, "Prava k apllikáciam, ktoré sa majú pridať vytvorenému používateľovi typu BLOGGER");

		Constants.setString("dmailListUnsubscribeBaseHref", "", Constants.MOD_DMAIL, "Zakladna URL adresa pre odhlasovanie sa z mailing listu. Ak je prazdna, tak sa pouzije URL adresa podla domeny odosielaneho emailu.");

		Constants.setString("uaParserYamlPath", "", Constants.MOD_STAT, "Cesta k YAML suboru s konfiguraciou pre UA parser. Ak je prazdna, tak sa pouzije defaultna konfiguracia.");
		Constants.setBoolean("usersSplitByDomain", false, Constants.mods(Constants.MOD_USER, Constants.MOD_SYSTEM_MULTIDOMAIN), "Pri nastaveni na true su oddeleny pouzivatelia podla domen podobne ako v MultiWeb instalacii");

		Constants.setString("amchartLicense", "", Constants.MOD_STAT, "Licencny kluc pre amchart kniznicu");

		Constants.setString("basketInvoiceBonusStatuses", "", Constants.MOD_BASKET, "Bonusove statusy pre objednávku v sekcií Elektonický obchod. Formát: ID_STATUSU|PREKALDOVÝ_KĽÚČ\nID_STATUSU|PREKALDOVÝ_KĽÚČ. ID_STATUSU musí byť číslo väčšie rovné 10.");

		Constants.setBoolean("ABTestingAllowVariantUrl", false, Constants.MOD_ABTEST, "Nastavenim na true povoli priame zobrazenie variantnej URL adresy aj ne-administratorom, napr. volanie /investicie/abtestvariantb.html");

		Constants.setBoolean("showDocMoveStyleToHead", false, Constants.mods(Constants.MOD_PERFORMANCE, Constants.MOD_EDITOR, Constants.MOD_WEBPAGES), "Pri nastaveni na true sa <style> tagy z komponent presunu do <head> sekcie pre validny HTML kod. Riesenie problemu s HTML validaciou kde style tagy nemozu byt v body.");

		Constants.setBoolean("forumAlwaysNotifyPageAuthor", false, Constants.MOD_FORUM, "Pri nastaveni na true sa budú odosielať notifikácie autorovi stránky s Diskusiou, vždy keď bude pridaná nová téma alebo odpoveď.");

		Constants.setLong("licenseExpiryDate", 0L, Constants.mods(Constants.MOD_SYSTEM_ADMIN, Constants.MOD_SYSTEM_MONITORING), "Datum exspiracie licencie v milisekundach");

		Constants.setString("propertiesRestControllerAllowedKeysPrefixes", "", Constants.mods(Constants.MOD_PROPERTIES, Constants.MOD_SECURITY), "Povolene prefixi prekladových kľúčov");

		Constants.setBoolean("monitoringEnableCountUsersOnAllNodes", true, Constants.mods(Constants.MOD_SYSTEM_MONITORING, Constants.MOD_PERFORMANCE), "Ak verejne nody nedokazu zapisovat do tabuly _conf_ nastavte na false pre vypnutie zapisu celkove poctu sessions");

		Constants.setBoolean("webpagesNotifyAutorOnPublish", true, Constants.MOD_WEBPAGES, "Nastavenie odosielania notifikacie autorovi pri publikovani stranky.");

		Constants.setInt("perexGroupsRenderAsSelect", 30, Constants.MOD_EDITOR, "Počet perex skupín pri ktorom sa perex začne zobrazovať ako multiselect");

		Constants.setString("changePasswordPageUrlAdmin", "/admin/logon/changePassword", Constants.MOD_PASSWORD, "cesta k suboru (alebo stranke) na zmenu hesla z admin sekcie");

		Constants.setInt("dashboardRecentSize", 8, Constants.MOD_SYSTEM_ADMIN, "Pocet zaznamov v zozname poslednych stranok/auditu na uvodnej obrazovke");
		Constants.setString("dashboardHeroBackgroundImage", "linear-gradient(111.7deg, #031D46 0%, #073780 76.92%)", Constants.MOD_SYSTEM_ADMIN, "Administration dashboard header background. Use a CSS gradient, a root-relative image path or an HTTP(S) image URL. Empty or invalid values use the default blue gradient.");
		Constants.setString("dashboardEnvironmentName", "{ENVIRONMENT_NAME}", Constants.MOD_SYSTEM_ADMIN, "Environment badge in the v9 header and login page. Supports macros; empty hides it (also on PROD). Displays at most 8 uppercase characters, with the full name in the tooltip.");
		Constants.setString("dashboardEnvironmentIcon", "auto", Constants.MOD_SYSTEM_ADMIN, "Tabler icon name or ti-* class, auto for the environment default, none or empty to hide the icon. Defaults: PROD=alert-triangle, TEST=test-pipe, DEMO=eye, DEV=code, UAT=none, INT=plug-connected, CIT=user-check, LOCAL=device-laptop.");
		Constants.setString("dashboardEnvironmentColor", "auto", Constants.MOD_SYSTEM_ADMIN, "Environment badge background: use auto or enter one HEX color, for example #C8F0F4. Supported formats: #RGB or #RRGGBB. Default colors with dashboardEnvironmentStyle=auto: PROD=#C4001F, TEST=#FFE0CC, DEMO=#FFF0B3, DEV=#CFF5E4, UAT=#C8F0F4, INT=#DCE4FF, CIT=#EADFFF, LOCAL=#E6E8EE. Custom colors automatically use black or white text for contrast. Invalid values use the automatic palette.");
		Constants.setString("dashboardEnvironmentStyle", "auto", Constants.MOD_SYSTEM_ADMIN, "Environment badge style: subtle, strong, or auto (strong for PROD, subtle elsewhere). Custom background colors are used as supplied.");
		Constants.setString("dashboardEnvironmentDescription", "", Constants.MOD_SYSTEM_ADMIN, "Optional environment description appended to the full configured name in the hover and keyboard-focus tooltip. Supports configuration macros.");

		Constants.setInt("contentBlockTypeCount", 5, Constants.MOD_EDITOR, "Pocet dostupnych typov blokov pre obsah");

		Constants.setBoolean("elfinderMoveConfirm", true, Constants.MOD_ELFINDER, "Zobrazi potvrdzovaci dialog pri presune priecinkov a suborov");

		Constants.setString("editorFontAwesomeCssPath", "", Constants.MOD_EDITOR, "Cesta k CSS suborom s fontawesome ikonami, ak je CSS suborov viac oddelenych znakom ciarka alebo novy riadok");
		Constants.setString("editorFontAwesomeCustomIcons", "", Constants.MOD_EDITOR, "Doplnkove FontAwesome ikony, kazda na novom riadku vo formate cssStyl:nazov");

		Constants.setString("stripes.FormatterFactory.Class", "sk.iway.iwcm.system.stripes.StripesFormatterFactory", Constants.MOD_LOCALIZATION, "Stripes custom FormatterFactory to use WebJET Tools.formatDate/Time formatters");

		Constants.setString("springSecurityAllowedAuths", "basic,api-token", Constants.MOD_SECURITY, "Allowed auth methods for REST services, after change restart server.");
		Constants.setString("allowedExternalHosts", "", Constants.MOD_SECURITY, "External hostnames allowed for HTTP(S) redirects from Q&A, polls, classic forms and tracked campaign links. Separate names with commas or newlines. Each entry includes its subdomains. An empty list permits only local paths.");
		Constants.setBoolean("logoffRequireCsrfToken", false, Constants.MOD_CSRF, "If true, /logoff.do requires CSRF token");
		Constants.setString("adminLoginLocationApiKey", "", Constants.MOD_SECURITY, "Optional browser IP geolocation: empty uses IPWHOIS Free, DISABLED turns it off. A paid API key is visible to visitors of the login page. The provider receives the public IP and CMS Origin, without Referer or cookies.");
		Constants.setBoolean("adminNewDeviceDetectionEnabled", true, Constants.MOD_SECURITY, "Notify administrators about successful logins from unrecognized browsers.");
		Constants.setInt("adminNewDeviceMaxAgeDays", 90, Constants.MOD_SECURITY, "Browser recognition and cookie lifetime in days since the account's last successful login. Positive values only; invalid values use 90 days.");
		Constants.setString("csrfRequiredUrls", "", Constants.MOD_CSRF, "Comma separated list of URLs that require CSRF token");

		// OAuth2 configuration settings
		Constants.setString("oauth2_clients", "", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam OAuth2 poskytovateľov (napr. google,facebook,keycloak)");
		Constants.setString("oauth2_clientsWithPermissions", "keycloak", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam OAuth2 poskytovateľov, ktorí poskytujú práva na synchronizáciu skupín a admin práv (napr. keycloak,okta)");
		Constants.setString("oauth2_adminLogonAutoRedirect", "", Constants.MOD_OAUTH2, "Ak je nastavené na názov poskytovateľa, automaticky presmeruje na OAuth2 prihlásenie namiesto zobrazenia prihlasovacieho formulára");
		Constants.setString("oauth2_clientsIncludeAdmin", "*", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam OAuth2 poskytovateľov, ktorí sa majú zahrnúť do prihlasovacej stránky administrácie a cez ktorých je povolené prihlásenie do administrácie (napr. keycloak,okta). Alebo znak * pre všetkých nakonfigurovaných poskytovateľov.");
		Constants.setString("oauth2_clientsAllowMissingEmailVerified", "", Constants.MOD_OAUTH2, "ID registrácií OAuth2 oddelené čiarkou, pre ktoré môže chýbať atribút email_verified. Uveďte len registrácie, pri ktorých poskytovateľ overuje vlastníctvo e-mailovej adresy iným spôsobom. Hodnota email_verified=false sa odmietne vždy.");
		Constants.setString("oauth2_clientsIncludeUser", "*", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam OAuth2 poskytovateľov, ktorí sa majú zahrnúť do prihlasovacej stránky pre používateľov (napr. google,facebook). Alebo znak * pre zahrnutie všetkých nakonfigurovaných poskytovateľov.");

		// Google OAuth2
		Constants.setString("oauth2_googleClientId", "", Constants.MOD_OAUTH2, "Google OAuth2 Client ID");
		Constants.setString("oauth2_googleClientSecret", "", Constants.MOD_OAUTH2, "Google OAuth2 Client Secret");
		Constants.setString("oauth2_googleDefaultGroups", "", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam ID skupin, ktoré sa pridelia novovytvorenému používateľovi.");

		// Facebook OAuth2
		Constants.setString("oauth2_facebookClientId", "", Constants.MOD_OAUTH2, "Facebook OAuth2 Client ID");
		Constants.setString("oauth2_facebookClientSecret", "", Constants.MOD_OAUTH2, "Facebook OAuth2 Client Secret");
		Constants.setString("oauth2_facebookDefaultGroups", "", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam ID skupin, ktoré sa pridelia novovytvorenému používateľovi.");

		// GitHub OAuth2
		Constants.setString("oauth2_githubClientId", "", Constants.MOD_OAUTH2, "GitHub OAuth2 Client ID");
		Constants.setString("oauth2_githubClientSecret", "", Constants.MOD_OAUTH2, "GitHub OAuth2 Client Secret");
		Constants.setString("oauth2_githubDefaultGroups", "", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam ID skupin, ktoré sa pridelia novovytvorenému používateľovi.");

		// Okta OAuth2
		Constants.setString("oauth2_oktaClientId", "", Constants.MOD_OAUTH2, "Okta OAuth2 Client ID");
		Constants.setString("oauth2_oktaClientSecret", "", Constants.MOD_OAUTH2, "Okta OAuth2 Client Secret");
		Constants.setString("oauth2_oktaDefaultGroups", "", Constants.MOD_OAUTH2, "Čiarkou oddelený zoznam ID skupin, ktoré sa pridelia novovytvorenému používateľovi.");

		// Keycloak OAuth2 (custom provider)
		Constants.setString("oauth2_keycloakClientId", "", Constants.MOD_OAUTH2, "Keycloak OAuth2 Client ID");
		Constants.setString("oauth2_keycloakClientSecret", "", Constants.MOD_OAUTH2, "Keycloak OAuth2 Client Secret");
		Constants.setString("oauth2_keycloakAuthorizationUri", "http://keycloak.local:18080/realms/webjetcms/protocol/openid-connect/auth", Constants.MOD_OAUTH2, "Keycloak Authorization URI");
		Constants.setString("oauth2_keycloakTokenUri", "http://keycloak.local:18080/realms/webjetcms/protocol/openid-connect/token", Constants.MOD_OAUTH2, "Keycloak Token URI");
		Constants.setString("oauth2_keycloakUserInfoUri", "http://keycloak.local:18080/realms/webjetcms/protocol/openid-connect/userinfo", Constants.MOD_OAUTH2, "Keycloak User Info URI");
		Constants.setString("oauth2_keycloakJwkSetUri", "http://keycloak.local:18080/realms/webjetcms/protocol/openid-connect/certs", Constants.MOD_OAUTH2, "Keycloak JWK Set URI");
		Constants.setString("oauth2_keycloakIssuerUri", "http://keycloak.local:18080/realms/webjetcms", Constants.MOD_OAUTH2, "Keycloak Issuer URI");
		Constants.setString("oauth2_keycloakUserNameAttributeName", "email", Constants.MOD_OAUTH2, "Keycloak User Name Attribute Name");
		Constants.setString("oauth2_keycloakScopes", "openid,profile,email", Constants.MOD_OAUTH2, "Keycloak OAuth2 Scopes");
		Constants.setString("oauth2_keycloakClientName", "Keycloak", Constants.MOD_OAUTH2, "Keycloak Client Display Name");

		Constants.setString("reservationAllDayStartTime", "14:00", Constants.MOD_RESERVATION, "Hodina, od ktorej sa začína celodenná rezervácia");
		Constants.setString("reservationAllDayEndTime", "10:30", Constants.MOD_RESERVATION, "Hodina, do ktorej sa končí celodenná rezervácia");

		Constants.setBoolean("virtualPathLastSlash", true, Constants.mods(Constants.MOD_WEBPAGES, Constants.MOD_REDIRECTS), "If true, virtual path will have last slash for main pages in folder");

		Constants.setString("defaultSenderName", "", Constants.mods(Constants.MOD_SYSTEM_EMAIL, Constants.MOD_DMAIL, Constants.MOD_RESERVATION, Constants.MOD_FORMMAIL), "If set, it will be used as sender name. For modules dmail,reservation,formmail you can specify custom value by prefix. e.g. dmailDefaultSenderName.");
		Constants.setString("defaultSenderEmail", "", Constants.mods(Constants.MOD_SYSTEM_EMAIL, Constants.MOD_DMAIL, Constants.MOD_RESERVATION, Constants.MOD_FORMMAIL), "If set, it will be used as sender email. For modules dmail,reservation,formmail you can specify custom value by prefix. e.g. dmailDefaultSenderEmail.");

		Constants.setInt("sortPriorityIncrementGroup", 10, Constants.MOD_EDITOR, "Increment for sort priority for groups");
		Constants.setInt("sortPriorityIncrementDoc", 10, Constants.MOD_EDITOR, "Increment for sort priority for pages");

		Constants.setBoolean("loggerUseAnsiColors", false, Constants.MOD_AUDIT, "If true, logger will use ANSI colors for console output");
		Constants.setBoolean("fileArchivAllowPatternVersion", true, Constants.MOD_FILE_ARCHIV, "Ak je povolene (true), manažér dokumentov povolí vytváranie verzií pre súbory typu VZOR.");
		Constants.setString("basketInvoiceSupportedCountries", ".sk,.cz,.pl", Constants.MOD_BASKET, "Which countries are supported for delivery. Format is TLD: .sk,.cz,.pl");
		Constants.setString("basketStatsLegacyDeliveryGroupPath", "/System/ModeOfTransport", Constants.MOD_BASKET, "Path to the legacy delivery method documents used in basket statistics.");
		Constants.setString("basketStatsLegacyPaymentGroupPath", "/System/ModeOfExpedition", Constants.MOD_BASKET, "Path to the legacy payment method fee documents used in basket statistics.");

		Constants.setString("basketNewCategoryHtmlCode", "!INCLUDE(/components/basket/bootstrap_products.jsp, style=01 ,groupIds=, orderType=priority, asc=yes, publishType=all, paging=yes, pageSize=15,pagingPosition=both, thumbWidth=190, thumbHeight=190, showCategory=yes, showSort=yes, testRun=no, katalogProduktov=no, overeneZakaznikmi=)!", Constants.MOD_BASKET, "HTML kód pre novú kategóriu v košíku.");

		Constants.setString("translationEngineClasses", "sk.iway.iwcm.system.translation.DeepL", Constants.MOD_TRANSLATIONS, "Čiarkou oddelený zoznam tried, ktoré implemetujú prekaldový modul (napr. DeepL alebo Google)");
		Constants.setString("deepl_model_type", "prefer_quality_optimized", Constants.MOD_TRANSLATIONS, "Špecifikuje, ktorý DeepL model by sa mal použiť na preklad.");

		Constants.setBoolean("ABTestingForLoggedUser", false, Constants.MOD_ABTEST, "Ak je nastavené na true, tak sa pre neprihláseného používateľa vždy použije variant A, pre prihláseného vždy variant B.");

		Constants.setString("ai_openAiAuthKey", "", Constants.MOD_AI_ASSISTANTS, "Authentication key to platform.openai.com");
		Constants.setBoolean("ai_browserAiEnabled", true, Constants.MOD_AI_ASSISTANTS, "Enable AI assistants in browser - Chrome Built-in AI");
		Constants.setString("ai_geminiAuthKey", "", Constants.MOD_AI_ASSISTANTS, "Authentifikacny kluc k aistudio.google.com");
		Constants.setString("ai_openRouterAuthKey", "", Constants.MOD_AI_ASSISTANTS, "Authentifikacny kluc k openrouter.ai");
		Constants.setString("ai_localEmbeddingModelBundlePath", "", Constants.MOD_RAG, "Absolute path to the approved local embedding model bundle ZIP. The value is global and a restart is required after changing it.");
		Constants.setString("ai_localTranslateModelBundlePath", "", Constants.MOD_AI_ASSISTANTS, "Absolute path to the approved local M2M100 translation model bundle ZIP. The value is global and a restart is required after changing it.");
		Constants.setString("ai_localTextModelBundlePath", "", Constants.MOD_AI_ASSISTANTS, "Absolute path to the approved local EuroLLM-1.7B-Instruct model bundle ZIP. The value is global and a restart is required after changing it.");
		Constants.setString("ai_generateFileNamePrompt", "Generate VERY short, filesystem-safe name for file (lowercase, hyphens). Try generate name as short as possible but meningfull to USER. Do not add explanations, return ONLY generated name.", Constants.MOD_AI_ASSISTANTS, "Prompt to generate image file name");
		Constants.setString("ai_openAi_generateFileNameModel", "gpt-5-mini", Constants.MOD_AI_ASSISTANTS, "Model that will be used to generate AI image file name");
		Constants.setString("ai_gemini_generateFileNameModel", "gemini-pro-latest", Constants.MOD_AI_ASSISTANTS, "Model that will be used to generate AI image file name");
		Constants.setString("ai_openRouter_generateFileNameModel", "openai/gpt-5-mini", Constants.MOD_AI_ASSISTANTS, "Model that will be used to generate AI image file name");
		Constants.setInt("ai_auditMaxLength", 1000, Constants.mods(Constants.MOD_AI_ASSISTANTS, Constants.MOD_AUDIT), "Maximum length of AI audit content. Zero or negative values omit content from successful calls. Use 2147483647 for full content. Provider error diagnostics use a minimum limit of 1000 characters per value.");
		Constants.setBoolean("ai_auditFinalPrompt", false, Constants.mods(Constants.MOD_AI_ASSISTANTS, Constants.MOD_AUDIT), "Include the final prompt in the audit entry for the assistant call.");
		Constants.setBoolean("ai_blockPromptInjection", false, Constants.MOD_AI_ASSISTANTS, "Block requests to OpenAI, Gemini and OpenRouter when prompt injection is detected.");
		Constants.setInt("ai_providerConnectTimeoutSeconds", 0, Constants.MOD_AI_ASSISTANTS, "AI provider connection timeout in seconds, 0 disables the timeout");
		Constants.setInt("ai_providerResponseTimeoutSeconds", 0, Constants.MOD_AI_ASSISTANTS, "AI provider response timeout in seconds, 0 disables the timeout");

		Constants.setString("basketAdminGroupIds", "", Constants.MOD_BASKET, "Zoznam ID adresárov, ktore obsahju produkty pre elektronicky obchod. Možné zadať v tvare 17,23*,72, kde * znamená vrátane podpriečinkov. Ak je prázdne, tak sa automaticky vyhľadá podľa vloženej aplikácie zoznam produktov.");
		Constants.setString("xhrFileUploadAllowedExtensions", "doc docx xls xlsx ppt pptx pdf xml txt json jpeg jpg bmp tiff psd png zip rar mp4 webp avif", Constants.mods(Constants.MOD_FORMMAIL, Constants.MOD_SECURITY, Constants.MOD_UPLOAD), "Povolené prípony súborov pre XHR upload (viac prípon oddelených medzerou).");

		Constants.setString("clientAbortMessages", "response already,connection reset by peer,broken pipe,socket write error", Constants.MOD_AUDIT, "Zoznam textu výnimiek spôsobujúcich prerušenie HTTP spojenia klientom (oddelené čiarkou, malými písmenami). Takéto chyby sa nezaznamenávajú do logov.");

		Constants.setBoolean("sessionSingleLogon", false, Constants.MOD_SECURITY, "Ak je nastavené na true, používateľ bude odhlásený z ostatných sessions pri novom prihlásení.");
		Constants.setString("ckeditor_pictureDialogBreakpoints", "", Constants.MOD_EDITOR, "Zoznam breakpointov pre dialóg vloženia obrázku v CKEditor. Formát JSON poľa objektov [{name:'Mobile',width:320},{name:'Desktop',width:640,fallback:true}]");

		Constants.setString("pageBuilderGridSectionSelector", "section:not(.pb-not-section), div.pb-section", Constants.MOD_EDITOR, "CSS selector for Page Builder sections, also used by the CKEditor style picker.");
		Constants.setString("pageBuilderGridContainerSelector", "div[class^=\"container\"]:not(.pb-not-container), div[class*=\"pb-custom-container\"]", Constants.MOD_EDITOR, "CSS selector for Page Builder containers, also used by the CKEditor style picker.");
		Constants.setString("pageBuilderGridRowSelector", "div.row", Constants.MOD_EDITOR, "CSS selector for Page Builder rows, also used by the CKEditor style picker.");
		Constants.setString("pageBuilderGridColumnSelector", "div[class*=\"col-\"]:not(.pb-not-column), div[class*=\"pb-col\"]:not(.pb-not-column):not(.pb-column__content)", Constants.MOD_EDITOR, "CSS selector for Page Builder columns, also used by the CKEditor style picker.");

		Constants.setString("smtpAuthMechanism", "", Constants.mods(Constants.MOD_SYSTEM_EMAIL, Constants.MOD_SECURITY), "SMTP autentifikacny mechanizmus. Ak je prazdne, pouzije sa defaultny mechanizmus kniznice JavaMail.");

		Constants.setString("ckeditor_svgIcon_path", "", Constants.MOD_EDITOR, "Cesta k SVG sprite suboru s ikonami pre CKEditor");
		Constants.setString("ckeditor_svgIcon_icons", "{}", Constants.MOD_EDITOR, "JSON objekt definujúci ikony pre CKEditor vo formáte {nazov: [skupiny], nazov2: [skupiny]}, napr. {\"4g\": [\"other\"], \"5g\": [\"other\"], \"accessibility-mobility\": [\"people\"]}. Ak je prázdne získa sa zo SVG súboru podľa hodnoty ID elementov, skupiny v takom prípade nie sú dostupné.");
		Constants.setInt("ckeditor_svgIcon_width", 56, Constants.MOD_EDITOR, "Šírka SVG ikony v pixeloch");
		Constants.setInt("ckeditor_svgIcon_height", 56, Constants.MOD_EDITOR, "Výška SVG ikony v pixeloch");
		Constants.setString("ckeditor_svgIcon_sizes", "", Constants.MOD_EDITOR, "Dostupné veľkosti ikon oddelené čiarkou, napr. small,medium,large,xlarge,xxlarge,huge");
		Constants.setString("ckeditor_svgIcon_colors", "", Constants.MOD_EDITOR, "Dostupné farby ikon oddelené čiarkou, napr. info,success,warning,danger,orange");

		Constants.setString("ckeditor_table_class", "table table-sm tabulkaStandard", Constants.MOD_EDITOR, "Predvolená CSS trieda pre tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_cols", "5", Constants.MOD_EDITOR, "Predvolený počet stĺpcov tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_rows", "2", Constants.MOD_EDITOR, "Predvolený počet riadkov tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_width", "100%", Constants.MOD_EDITOR, "Predvolená šírka tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_height", "", Constants.MOD_EDITOR, "Predvolená výška tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_border", "1", Constants.MOD_EDITOR, "Predvolená hodnota okraja tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_cellpadding", "1", Constants.MOD_EDITOR, "Predvolená hodnota cellpadding tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_cellspacing", "1", Constants.MOD_EDITOR, "Predvolená hodnota cellspacing tabuľky v CKEditore.");
		Constants.setString("ckeditor_table_wrapper_class", "table-responsive", Constants.MOD_EDITOR, "Predvolený wrapper pre tabuľku v CKEditore.");
		Constants.setString("ckeditor_pasteFromWord_disallowedContent", "table[width,height,border];td(*);td[align,valign,nowrap];th(*);th[align,valign];p[align];span;col[width]", Constants.MOD_EDITOR, "Zoznam pravidiel CKEditor Advanced Content Filter, ktoré sa odstránia pri vložení obsahu z Wordu. Pravidlá sú oddelené bodkočiarkou, položky v rámci pravidla čiarkou.");

		Constants.setString("ckeditor_extraPlugins", "", Constants.MOD_EDITOR, "Zoznam doplnkov pre CKEditor oddelených čiarkou.");

		Constants.setString("ckeditor_button_baseClass", "btn", Constants.MOD_EDITOR, "Základná CSS trieda pre tlačidlá.");
		Constants.setString("ckeditor_button_sizes", "btn-lg,btn-sm", Constants.MOD_EDITOR, "CSS trieda pre veľkosť tlačidla.");
		Constants.setString("ckeditor_button_types", "btn-primary,btn-secondary,btn-success,btn-danger,btn-warning,btn-info,btn-light,btn-dark,btn-link,btn-outline-primary,btn-outline-secondary,btn-outline-success,btn-outline-danger,btn-outline-warning,btn-outline-info,btn-outline-light,btn-outline-dark", Constants.MOD_EDITOR, "CSS trieda pre farbu/typ tlačidla.");
		Constants.setString("ckeditor_button_textHiddenClass", "visually-hidden", Constants.MOD_EDITOR, "CSS trieda pre schovanie textu tlačidla - zobrazí sa iba ikona.");

		Constants.setString("ckeditor_button_allowedClasses", "", Constants.MOD_EDITOR, "Zoznam povolených CSS tried oddelených čiarkou pre otvorenie dialógu nastavenia tlačidla. Prázdna hodnota povolí všetky CSS triedy.");
		Constants.setString("ckeditor_button_deniedClasses", "", Constants.MOD_EDITOR, "Zoznam zakázaných CSS tried oddelených čiarkou pre otvorenie dialógu nastavenia tlačidla. Prázdna hodnota nezakáže žiadne CSS triedy.");
		Constants.setString("ckeditor_button_attrs", "data-bs-toggle,data-bs-target,aria-controls,aria-expanded,aria-label", Constants.MOD_EDITOR, "Zoznam nastaviteľných atribútov tlačidla oddelených čiarkou.");

		Constants.setString("thumbServletAllowedSizes", "96x96", Constants.MOD_THUMB, "Zoznam povolenych suffixov suborov pre generovanie thumb obrazka");
		Constants.setString("thumbServletAllowedSizeMode", "learn", Constants.MOD_THUMB, "Nastavuje rezim povolenych rozmerov pre generovanie thumb obrazka. Mozne hodnoty: learn - prida hodnotu ak nie je v zozname, deny - zakaze akekolvek generovanie, allow - povoli vsetky hodnoty, strict - povoli len zadane hodnoty, check - povoli len zadane hodnoty ale ak je prihlaseny administrator automaticky prida novy rozmer do zoznamu.");

		Constants.setString("xForwardedForHeader", "x-forwarded-for", Constants.mods(Constants.MOD_SECURITY, Constants.MOD_NETWORK), "Názov HTTP hlavičky, ktorá obsahuje pôvodnú IP adresu klienta pri použití reverzného proxy servera. Použije sa prvá IP adresa v zozname, ak končí na ::last použije sa posledná.");
		Constants.setString("moduleDisableList", "", Constants.MOD_CONFIG, "Čiarkov oddelený zoznam modulov, ktoré sa majú zakázať. Napríklad cmp_blog,cmp_forum,make_zip_archive,modRestart,editor_unlimited_upload");

		Constants.setString("editorTargetBlankFunction", "return openTargetBlank(this, event)", Constants.MOD_EDITOR, "Meno JavaScript funkcie, ktorá sa použije namiesto target=\"_blank\" a target='_blank' ako onclick, napríklad return openTargetBlank(this, event)");

		Constants.setString("multistepform_nameFields", "firstname,lastname,meno,priezvisko,jmeno,prijmeni", Constants.MOD_FORMMAIL, "");
		Constants.setString("multistepform_emailFields", "email,e-mail", Constants.MOD_FORMMAIL, "");
		Constants.setString("multistepform_attachmentDefaultName", "prilohy.html", Constants.MOD_FORMMAIL, "");
		Constants.setString("multistepform_subjectDefaultValue", "components.form.default_subject", Constants.MOD_FORMMAIL, "");
		Constants.setBoolean("multistepform_validateOnBlur", true, Constants.MOD_FORMMAIL, "Validate multistep form text inputs and plain textareas on the server when they lose focus.");

		Constants.setBoolean("password_passKeyEnabled", true, Constants.MOD_PASSWORD, "Povoli prihlasovanie pomocou PassKey/WebAuthN technológie. Tá zabezpečuje prihlasovanie pomocou biometrických údajov alebo bezpečnostných kľúčov. Vyžaduje HTTPS komunikáciu.");
		Constants.setString("password_passKeyRpId", "", Constants.MOD_PASSWORD, "Relying Party ID pre PassKey/WebAuthN. Obvykle sa jedná o doménu bez subdomén (napr. example.com). Ak nie je nastavená, použije sa základná doména z URL adresy.");
		Constants.setString("password_passKeyRpName", "WebJET CMS", Constants.MOD_PASSWORD, "Relying Party Name pre PassKey/WebAuthN. Jedná sa o názov vašej aplikácie, ktorý sa zobrazí používateľom pri registrácii a prihlasovaní pomocou PassKey.");
		Constants.setString("password_passKeyAllowedOrigins", "", Constants.MOD_PASSWORD, "Comma-separated list of allowed origins for PassKey/WebAuthN requests. If empty, all origins are allowed. This is used to restrict which domains can make authentication requests to your server when using PassKey/WebAuthN.");

		//image magick custom params - value can have 2 lines: line 1 = params BEFORE operation (after input file), line 2 = params AFTER operation (before output file)
		Constants.setString("imageMagickCustomParams", "-filter Lanczos\n-interlace Plane -sampling-factor 4:2:0 -unsharp 2x0.5+0.5+0", Constants.MOD_THUMB, "Custom parameters for ImageMagick operations. Value can have 2 lines: line 1 = params before operation (e.g. -filter), line 2 = params after operation (e.g. -define). Single line = all params before operation.");
		Constants.setString("imageMagickCustomParams_resize", "", Constants.MOD_THUMB, "Custom parameters for ImageMagick resize operation. Value can have 2 lines: line 1 = params before operation, line 2 = params after operation.");
		Constants.setString("imageMagickCustomParams_crop", "", Constants.MOD_THUMB, "Custom parameters for ImageMagick crop operation. Value can have 2 lines: line 1 = params before operation, line 2 = params after operation.");
		Constants.setString("imageMagickCustomParams_rotate", "", Constants.MOD_THUMB, "Custom parameters for ImageMagick rotate operation. Value can have 2 lines: line 1 = params before operation, line 2 = params after operation.");
		Constants.setString("imageMagickCustomParams_jpg", "---\n-define jpeg:optimize-coding=true", Constants.MOD_THUMB, "Custom parameters for ImageMagick JPG format. Value can have 2 lines: line 1 = params before operation, line 2 = params after operation.");
		Constants.setString("imageMagickCustomParams_png", "---\n-define png:compression-level=9 -define png:compression-strategy=1", Constants.MOD_THUMB, "Custom parameters for ImageMagick PNG format. Value can have 2 lines: line 1 = params before operation, line 2 = params after operation.");
		Constants.setString("imageMagickCustomParams_webp", "---\n-quality 80 -define webp:method=6 -define webp:auto-filter=true -define webp:sns-strength=50", Constants.MOD_THUMB, "Custom parameters for ImageMagick WebP format. Value can have 2 lines: line 1 = params before operation, line 2 = params after operation.");
		Constants.setString("imageMagickCustomParams_avif", "---\n-quality 80 -define heic:speed=6", Constants.MOD_THUMB, "Custom parameters for ImageMagick AVIF output, including compression quality and encoding speed.");

		Constants.setString("appWrapperClasses", "apps.wrapper.container:container,apps.wrapper.container-fluid:container-fluid,apps.wrapper.mt-1:mt-1,apps.wrapper.mt-2:mt-2,apps.wrapper.mt-3:mt-3,apps.wrapper.mt-4:mt-4,apps.wrapper.mb-1:mb-1,apps.wrapper.mb-2:mb-2,apps.wrapper.mb-3:mb-3,apps.wrapper.mb-4:mb-4,apps.wrapper.w-100:w-100,apps.wrapper.w-75:w-75,apps.wrapper.w-50:w-50,apps.wrapper.mx-auto:mx-auto", Constants.MOD_EDITOR, "Čiarkou oddelený zoznam CSS tried pre obalenie výstupu aplikácie do wrapper kontajnera. Formát: prekladový_kľúč:css_trieda alebo len css_trieda. Ak je uvedený prekladový kľúč, zobrazí sa preložený názov.");

		Constants.setString("videoClasses", "components.video_player.ratio-16x9:embed-responsive-16by9 ratio ratio-16x9,components.video_player.ratio-4x3:embed-responsive-4by3 ratio ratio-4x3,components.video_player.ratio-1x1:embed-responsive-1by1 ratio ratio-1x1,components.video_player.ratio-21x9:embed-responsive-21by9 ratio ratio-21x9,components.video_player.ratio-9x16:ratio ratio-9x16", Constants.mods(Constants.MOD_EDITOR, Constants.MOD_VIDEO), "Čiarkou oddelený zoznam CSS tried pre obalenie videa (pomer strán). Formát: prekladový_kľúč:css_trieda alebo len css_trieda. Prvá položka je predvolená hodnota.");
		Constants.setString("videoWrapperClass", "embed-responsive", Constants.mods(Constants.MOD_EDITOR, Constants.MOD_VIDEO), "CSS trieda pre obaľovací element videa (embed-responsive pre Bootstrap).");
		Constants.setString("videoItemClass", "embed-responsive-item", Constants.mods(Constants.MOD_EDITOR, Constants.MOD_VIDEO), "CSS trieda pre vnútorný iframe element videa (embed-responsive-item pre Bootstrap).");

		/* ***** ***** ***** RAG SECTION ***** ***** ***** */

		Constants.setBoolean("ragSemanticSearchEnabled", false, Constants.MOD_RAG, "Povolí sémantické vyhľadávanie. Podporované sú PostgreSQL 16+ s kompatibilnou verziou pgvector od 0.5.0 (HNSW), MariaDB 11.8+ a Microsoft SQL Server 2025+.");
		Constants.setString("ragMarkdownFolders", "", Constants.MOD_RAG, "Global comma-separated Markdown roots shared by all domains: application-relative paths (/admin/docs/webjetcms) or absolute filesystem paths (file:/srv/manuals). The file:/docs alias requires a global symlinkTranslate mapping, for example /docs/|/srv/documentation/webjetcms/. Indexing includes subfolders. The nearest language folder in the root and source path determines the language; files without one are skipped. Languages come from the global languages setting, with sk, en and cs always supported. Search access is controlled by ragMarkdownSearchRequireLogin.");
		Constants.setString("restAllowedIpAddresses-MarkdownSearchRestController", "", Constants.MOD_RAG, "Comma-separated IP addresses or prefixes allowed to call /rest/v1/rag/markdown/search. Empty uses restAllowedIpAddresses, which allows no addresses by default. Set to * to allow all IP addresses. The ragMarkdownSearchRequireLogin setting still applies.");
		Constants.setBoolean("ragMarkdownSearchRequireLogin", true, Constants.MOD_RAG, "Require a logged-in user for /rest/v1/rag/markdown/search. Any authenticated user is accepted without administrator access. Set to false to allow anonymous searches of configured Markdown roots, including file: and /admin/ roots. Explicit file permissions and blocked paths still apply. This setting does not change access to the documentation viewer or index administration.");

		/* RAG - VECTOR STORE */
		Constants.setInt("ragSearchEfSearch", 40, Constants.MOD_RAG, "Veľkosť zoznamu kandidátov pri vyhľadávaní cez index HNSW. Vyššia hodnota môže nájsť viac relevantných výsledkov, ale predĺžiť vyhľadávanie. MariaDB použije hodnotu od 1 do 10 000 pre mhnsw_ef_search, pri hodnote mimo rozsahu použije nastavenie databázy. Pri vyhľadávaní v PostgreSQL sa hodnota z konfigurácie WebJETu nepoužije. Parameter hnsw.ef_search (1 až 1 000, predvolene 40) nastavte priamo pre databázu s vektorovým indexom pomocou ALTER DATABASE. SQL Server používa presné vyhľadávanie bez HNSW.");
		Constants.setString("ragSearchDistanceMetric", "cosine", Constants.MOD_RAG, "Všetky tri databázy podporujú cosine (kosínusová vzdialenosť) a l2 (euklidovská vzdialenosť). PostgreSQL s pgvector a SQL Server podporujú aj inner_product (vnútorný súčin). Pri zmene metriky PostgreSQL a MariaDB vytvoria nový vektorový index. SQL Server použije metriku pri ďalšom vyhľadávaní.");

		/* RAG - EMBEDDING */
		Constants.setString("ragEmbeddingProvider", "openai", Constants.MOD_RAG, "Predvolený poskytovateľ použitý pri vytvorení chýbajúceho RAG embedding asistenta. Vstavané hodnoty sú openai, gemini a openrouter; použiť možno aj identifikátor zaregistrovaného vlastného poskytovateľa.");
		Constants.setString("ragEmbeddingModel", "text-embedding-3-small", Constants.MOD_RAG, "Predvolený model použitý pri vytvorení chýbajúceho RAG embedding asistenta.");
		Constants.setInt("ragEmbeddingDimensions", 1536, Constants.MOD_RAG, "Počet dimenzií vektora musí byť rovnaký pre všetky domény a musí zodpovedať výstupu embedding modelu. PostgreSQL s indexom HNSW nad typom vector podporuje 1 až 2 000 dimenzií, MariaDB Vector 1 až 16 383 a SQL Server s vektormi float32 1 až 1 998. Zmena hodnoty vymaže uložené embeddingy pre všetky domény. Potom spustite úplné indexovanie.");
		Constants.setInt("ragEmbeddingChunkSize", 1000, Constants.MOD_RAG, "Približná cieľová veľkosť textového chunku v znakoch pri RAG indexovaní. Maximum je o 50 % vyššie (predvolene 1500 znakov). Hranice viet a odsekov sa podľa možnosti zachovajú; príliš dlhé časti sa rozdelia medzi slovami alebo uprostred príliš dlhého slova. Hodnota menšia alebo rovná nule vypne rozdeľovanie.");
		Constants.setInt("ragEmbeddingChunkOverlap", 200, Constants.MOD_RAG, "Približné prekrytie v znakoch medzi susednými chunkmi pri RAG indexovaní. Prispôsobuje sa celým vetám alebo odsekom tak, aby každý ďalší chunk pridal nový obsah.");

		/* RAG - SEMANTIC SEARCH */
		Constants.setString("ragSemanticSearchMinSimilarity", "0.2", Constants.MOD_RAG, "Minimálna hodnota similarity pre výsledky sémantického vyhľadávania. Ak je hodnota mimo intervalu 0-1, použije sa najbližšia hranica.");
		Constants.setInt("ragSemanticSearchMinResults", 3, Constants.MOD_RAG, "Minimálny počet výsledkov sémantického vyhľadávania. Ak ich je po filtrovaní menej, doplnia sa podľa najvyššej similarity.");
		Constants.setString("ragRerankLexicalWeight", "0.15", Constants.MOD_RAG, "Váha textovej zhody pri lokálnom preusporiadaní výsledkov. Váha pôvodného skóre vyhľadávania je 1 mínus táto hodnota: 0.15 nastaví pomer 85/15. Hodnoty sa obmedzia na interval 0-1; pri neplatných hodnotách, NaN alebo nekonečne sa použije 0.15. Nula zachová iba pôvodné skóre vyhľadávania. Nastavenie ovplyvňuje výsledky vyhľadávania aj RAG kontext bez potreby opätovného indexovania.");

		/* RAG - HYBRID */
		Constants.setBoolean("ragHybridSearchEnabled", true, Constants.MOD_RAG, "Skombinuje vektorové výsledky s fulltextovým vyhľadávaním v texte chunkov. PostgreSQL používa index GIN, MariaDB index FULLTEXT a SQL Server voliteľný komponent Full-Text Search.");
		Constants.setString("ragHybridSearchMode", "short_query_only", Constants.MOD_RAG, "Režim hybridného vyhľadávania: off, always, short_query_only, fallback_on_low_vector.");
		Constants.setInt("ragHybridShortQueryMaxChars", 12, Constants.MOD_RAG, "Maximálna dĺžka dotazu v znakoch pre režim short_query_only.");
		Constants.setInt("ragHybridShortQueryMaxTerms", 2, Constants.MOD_RAG, "Maximálny počet slov dotazu pre režim short_query_only.");
		Constants.setString("ragHybridFallbackTopSimilarity", "0.35", Constants.MOD_RAG, "Prahová hodnota top similarity pre režim fallback_on_low_vector.");
		Constants.setString("ragHybridVectorWeight", "0.7", Constants.MOD_RAG, "Váha vektorového poradia pri RRF merge hybridného vyhľadávania.");
		Constants.setString("ragHybridFtsWeight", "0.3", Constants.MOD_RAG, "Váha fulltext poradia pri RRF merge hybridného vyhľadávania.");
		Constants.setInt("ragHybridRrfK", 60, Constants.MOD_RAG, "Hodnota k parametra pre RRF merge hybridného vyhľadávania.");
		Constants.setInt("ragHybridChunkFetchMultiplier", 3, Constants.MOD_RAG, "Násobič počtu chunkov načítaných pre hybridné vyhľadávanie voči požadovanému počtu výsledkov.");
		Constants.setBoolean("ragHybridFtsUseIlikeFallback", true, Constants.MOD_RAG, "Ak fulltext nič nenájde, vyhľadá zadaný text v chunk_text bez rozlišovania veľkosti písmen. PostgreSQL používa ILIKE a MariaDB LIKE, takže % a _ fungujú ako zástupné znaky. SQL Server hľadá doslovný podreťazec cez CHARINDEX, aj keď Full-Text Search nie je nainštalovaný.");

		/* RAG - ANSWER */
		Constants.setBoolean("ragAnswerAllowed", false, Constants.MOD_RAG, "Povolí RAG odpoved.");
		Constants.setString("ragAnswerModel", "gpt-5.4-mini", Constants.MOD_RAG, "Predvolený OpenAI model použitý na generovanie RAG odpovede.");
		Constants.setString("ragAnswerMinSimilarity", "0.3", Constants.MOD_RAG, "Minimalna hodnota similarity chunku pouzita pri post-processingu kontextu pre RAG odpoved. Chunky pod touto hranicou sa pri tvorbe odpovede odfiltruju.");
		Constants.setInt("ragAnswerTopK", 12, Constants.MOD_RAG, "Maximalny pocet najrelevantnejsich chunkov vstupujucich do post-processingu pred vytvorenim RAG odpovede.");
		Constants.setInt("ragAnswerMaxChunkGap", 1, Constants.MOD_RAG, "Maximalna povolena medzera medzi susednymi chunkmi pri ich zlucovani do jedneho kontextoveho bloku pre RAG odpoved.");
		Constants.setInt("ragAnswerMaxBlocks", 4, Constants.MOD_RAG, "Maximalny pocet zlucenych kontextovych blokov, ktore sa odoslu modelu pri generovani RAG odpovede.");
		Constants.setInt("ragAnswerMaxCharacters", 6000, Constants.MOD_RAG, "Maximalny celkovy pocet znakov post-processovaneho kontextu, ktory sa pouzije pri generovani RAG odpovede.");
		Constants.setInt("ragAnswerMaxMergedBlockCharacters", 2200, Constants.MOD_RAG, "Maximalny pocet znakov jedneho zluceneho kontextoveho bloku po spojeni susednych chunkov pre RAG odpoved.");

		Constants.setString("searchType", "db", Constants.MOD_SEARCH, "Typ vyhladavania: db (databazove), lucene (Lucene fulltext), semantic (sémanticke vektorove vyhladavanie), hybrid (kombinace vektoroveho a fulltext vyhledavania)");

		Constants.setInt("gdprDeleteDocAndGroupsAfterDays", 186, Constants.MOD_GDPR, "Koľko dní staré priečinky a stránky, ktoré sú v koši, sa majú vymazať (POZOR, nie ako dlho sú v koši).");

		Constants.setBoolean("fileArchivCheckHistoryValid", true, Constants.MOD_FILE_ARCHIV, "Ak je true, historické verzie dokumentov možno stiahnuť iba v rozsahu Platnosť od a Platnosť do. Pri false sa oba dátumy historických verzií ignorujú; viditeľnosť a prístupové oprávnenia sa naďalej kontrolujú.");

		Constants.setInt("statHeatMapCellSize", 5, Constants.MOD_STAT,
				"Veľkosť štvorcovej bunky mapy kliknutí v CSS pixeloch pre zlučovanie aj vykresľovanie. Hodnota 5 znamená 5 × 5 px, hodnota 10 znamená 10 × 10 px. Rozsah 1 až 1024; neplatná hodnota použije 4. Zmenšenie bunky neobnoví súradnice už zlúčených kliknutí.");
		Constants.setString("ai_githubCatalogUrl", "https://api.github.com/repos/webjetcms/webjetcms/contents/.wj-assistants?ref=main", Constants.MOD_AI_ASSISTANTS, "GitHub Contents API URL of the public catalog used to import AI assistants and skills.");
	}

	/**
	 * Returns a comma-separated configuration value as an array.
	 *
	 * @param name  configuration key
	 * @return configured values
	 * @deprecated use {@link Constants#getArray(String)}
	 */
	@Deprecated(forRemoval = true)
	public static String[] getArray(String name) {
		return Constants.getArray(name);
	}

	/**
	 * Returns a comma-separated configuration value as a cached array.
	 *
	 * @param name  configuration key
	 * @param cacheMinutes  cache lifetime in minutes
	 * @return configured values
	 */
	public static String[] getArrayCached(String name, int cacheMinutes) {
		String CACHE_KEY = name+".arrayCache-"+cacheMinutes;
		Cache c = Cache.getInstance();
		String[] arr = (String[])c.getObject(CACHE_KEY);
		if (arr == null) {
			arr = Constants.getArray(name);
			c.setObject(CACHE_KEY, arr, cacheMinutes);
		}
		return arr;
	}

	/**
	 * Returns configuration entries whose names start with the supplied prefix.
	 *
	 * @param prefix  configuration key prefix
	 * @return matching configuration entries
	 */
	public static List<ConfDetails> getValuesStartsWith(String prefix) {
		List<ConfDetails> filtered = new ArrayList<>();
		for (String key : Constants.getAllKeys()) {
			if (key!=null && key.startsWith(prefix)) {
				ConfDetails conf = new ConfDetails();
				conf.setName(key);
				conf.setValue(Constants.getString(key));
				filtered.add(conf);
			}
		}
		return filtered;
	}

}
