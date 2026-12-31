package sk.iway.iwcm;

import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.ConfigurationModulePath;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;

import java.util.ArrayList;
import java.util.Date;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Konstanty aplikacie
 *
 * @Title Interway Content Management
 * @Company Interway s.r.o. (www.interway.sk)
 * @Copyright Interway s.r.o. (c) 2001-2002
 * @author $Author: jeeff $
 * @version $Revision: 1.15 $
 * @created $Date: 2004/03/12 10:16:44 $
 * @modified $Date: 2004/03/12 10:16:44 $
 */

public class Constants {
	private static String INSTALL_NAME = "webjet"; //NOSONAR
	private static boolean CONSTANTS_ALIAS_SEARCH = false; //NOSONAR

	public static final String NON_BREAKING_SPACE = "\u00A0";
	private static final Pattern PRODUCTION_SERVER = Pattern.compile("(?:^|[._-])(?<!pre[._-])(?:prod|prd|production|live)[0-9]*(?:[._-]|$)", Pattern.CASE_INSENSITIVE);
	private static final Pattern ACCEPTANCE_SERVER = Pattern.compile("(?:^|[._-])(?:uat|aut|acc|acceptance|stage|staging|pre[._-]?prod(?:uction)?)[0-9]*(?:[._-]|$)", Pattern.CASE_INSENSITIVE);
	private static final Pattern INTEGRATION_SERVER = Pattern.compile("(?:^|[._-])(?:int|integration|sit)[0-9]*(?:[._-]|$)", Pattern.CASE_INSENSITIVE);
	private static final Pattern CUSTOMER_TEST_SERVER = Pattern.compile("(?:^|[._-])cit[0-9]*(?:[._-]|$)", Pattern.CASE_INSENSITIVE);
	private static final Pattern TEST_SERVER = Pattern.compile("(?:^|[._-])(?:test|testing|qa)[0-9]*(?:[._-]|$)", Pattern.CASE_INSENSITIVE);
	private static final Pattern DEMO_SERVER = Pattern.compile("(?:^|[._-])demo[0-9]*(?:[._-]|$)", Pattern.CASE_INSENSITIVE);
	private static final Pattern LOCAL_SERVER = Pattern.compile("(?:^|[._-])(?:local|localhost)[0-9]*(?:[._-]|$)|^127(?:\\.[0-9]{1,3}){3}$|^\\[?(?:0:0:0:0:0:0:0:1|::1)\\]?$", Pattern.CASE_INSENSITIVE);

	private static Map<String, Object> constantsMap = new Hashtable<>();

	private static ArrayList<ConfDetails> allValues = new ArrayList<>();

	public static final String MOD_BASKET = "apps.basket";
	public static final String MOD_CONFIG = "system.config";
	public static final String MOD_DBSTORAGE = "files.dbstorage";
	public static final String MOD_EDITOR = "content.editor";
	public static final String MOD_GALLERY = "apps.gallery";
	public static final String MOD_MICROSITE = "apps.microsite";
	public static final String MOD_NTLM = "security.ldap";
	public static final String MOD_PERFORMANCE = "system.performance";
	public static final String MOD_SEARCH = "apps.search";
	public static final String MOD_SECURITY = "security";
	public static final String MOD_STAT = "apps.stat";
	public static final String MOD_USER = "users";
	public static final String SERVER_NAME_MACRO = "SERVER_NAME";
	public static final String MOD_CAPTCHA = "security.captcha";
	public static final String MOD_PASSWORD = "security.password";
	public static final String MOD_THUMB = "files.thumb";
	public static final String MOD_GDPR = "apps.gdpr";
	public static final String MOD_AUDIT = "system.audit";
	public static final String MOD_FILE_ARCHIV = "files.file_archiv";
	public static final String MOD_DMAIL = "apps.dmail";
	public static final String MOD_RESERVATION = "apps.reservation";
	public static final String MOD_FORMMAIL = "apps.form";
	public static final String MOD_AI_ASSISTANTS = "ai.assistants";
	public static final String MOD_RAG = "ai.rag";
	public static final String MOD_CONTEXT = "system.context";
	public static final String MOD_DATABASE = "system.database";
	public static final String MOD_FILE_INDEXING = "files.indexing";
	public static final String MOD_IMAGE_EDITOR = "files.imageeditor";
	public static final String MOD_LOCALIZATION = "system.localization";
	public static final String MOD_METADATA = "files.metadata";
	public static final String MOD_NETWORK = "system.network";
	public static final String MOD_PDF = "files.pdf";
	public static final String MOD_PROPERTIES = "content.properties";
	public static final String MOD_REDIRECTS = "content.redirects";
	public static final String MOD_CORS = "security.cors";
	public static final String MOD_CSRF = "security.csrf";
	public static final String MOD_SECURITY_HEADERS = "security.headers";
	public static final String MOD_SPAM = "security.spam";
	public static final String MOD_SYNC = "system.sync";
	public static final String MOD_XSS = "security.xss";
	public static final String MOD_ABTEST = "apps.abtest";
	public static final String MOD_APP_WEATHER = "apps.app-weather";
	public static final String MOD_BANNER = "apps.banner";
	public static final String MOD_BAZAR = "apps.bazar";
	public static final String MOD_BLOG = "apps.blog";
	public static final String MOD_CALENDAR = "apps.calendar";
	public static final String MOD_FORUM = "apps.forum";
	public static final String MOD_INQUIRY = "apps.inquiry";
	public static final String MOD_INSERT_SCRIPT = "apps.insert_script";
	public static final String MOD_MAP = "apps.map";
	public static final String MOD_NEWS = "apps.news";
	public static final String MOD_QA = "apps.qa";
	public static final String MOD_RELATED_PAGES = "apps.related-pages";
	public static final String MOD_RESTAURANT_MENU = "apps.restaurant_menu";
	public static final String MOD_SEND_LINK = "apps.send_link";
	public static final String MOD_STRUCTURE_MIRRORING = "apps.structuremirroring";
	public static final String MOD_MEDIA = "content.media";
	public static final String MOD_SEO = "content.seo";
	public static final String MOD_TEMPLATES = "content.templates";
	public static final String MOD_TOOLTIP = "content.tooltip";
	public static final String MOD_TRANSLATIONS = "content.translations";
	public static final String MOD_WEBPAGES = "content.webpages";
	public static final String MOD_FILES = "files";
	public static final String MOD_ELFINDER = "files.elfinder";
	public static final String MOD_FILE_HISTORY = "files.history";
	public static final String MOD_UPLOAD = "files.upload";
	public static final String MOD_VIDEO = "files.video";
	public static final String MOD_OAUTH2 = "security.oauth2";
	public static final String MOD_SYSTEM_ADMIN = "system.admin";
	public static final String MOD_SYSTEM_CLUSTER = "system.cluster";
	public static final String MOD_SYSTEM_COMBINE = "system.combine";
	public static final String MOD_SYSTEM_EMAIL = "system.email";
	public static final String MOD_SYSTEM_MONITORING = "system.monitoring";
	public static final String MOD_SYSTEM_MULTIDOMAIN = "system.multidomain";
	public static final String MOD_SYSTEM_PKEY_GENERATOR = "system.pkeygenerator";

	public static final String MOD_OBSOLETE = "system.obsolete";

	static final List<String> XSRF_PIXLR_REFERERS = List.of("pixlr.com", "%.pixlr.com");
	static final List<String> XSRF_GOOGLE_REFERERS = List.of("%.google.com", "%.google.sk", "%.google.cz",
			"%.google.at", "%.google.hu", "%.google.pl", "%.google.de", "%.google.com.ua");

	static {
		clearValues();
	}

	protected Constants() {
		//utility class
	}

	/**
	 * Nastavi string a ulozi do zoznamu dostupnych konfiguracnych premennych pre
	 * pouzitie v GUI
	 *
	 * @param name
	 * @param value
	 * @param modules
	 * @param description
	 */
	public static void setString(String name, String value, String modules, String description) {
		ConfDetails conf = new ConfDetails();
		conf.setName(name);
		conf.setValue(value);
		conf.setModules(modules);
		conf.setDescription(description);

		setAllValues(conf);

		setString(name, value);
	}

	public static void setLong(String name, long value, String modules, String description) {
		ConfDetails conf = new ConfDetails();
		conf.setName(name);
		conf.setValue(Long.toString(value));
		conf.setModules(modules);
		conf.setDescription(description);

		setAllValues(conf);

		setLong(name, value);
	}

	public static void setInt(String name, int value, String modules, String description) {
		ConfDetails conf = new ConfDetails();
		conf.setName(name);
		conf.setValue(Integer.toString(value));
		conf.setModules(modules);
		conf.setDescription(description);

		setAllValues(conf);

		setInt(name, value);
	}

	public static void setBoolean(String name, boolean value, String modules, String description) {
		ConfDetails conf = new ConfDetails();
		conf.setName(name);
		conf.setValue(Boolean.toString(value));
		conf.setModules(modules);
		conf.setDescription(description);

		setAllValues(conf);

		setBoolean(name, value);
	}

	public static String mods(String... mod) {
		return ConfigurationModulePath.normalize(Tools.join(mod, ";"));
	}

	/**
	 * Replaces the runtime configuration entries with their built-in defaults and module descriptions.
	 * Persisted or installation-specific overrides must be loaded again after this reset.
	 */
	public static void clearValues() {
		Logger.info(Constants.class, "Constants - clearValues");

		allValues = new ArrayList<>();

		// default response encoding
		setString("defaultEncoding", "utf-8", MOD_LOCALIZATION,
				"Predvolené znakové kódovanie používané pri HTTP odpovediach, šablónach a čítaní súborov");

		// format je: nazov, hodnota, relevantne moduly oddelene znakom;, popis
		setInt("rootGroupId", 1, MOD_WEBPAGES, "ID predvoleneho korenoveho adresara");

		setInt("tempGroupId", 2, MOD_TEMPLATES, "ID adresara System->Sablony");

		setInt("menuGroupId", 3, MOD_TEMPLATES, "ID adresara System->Menu");

		setInt("headerFooterGroupId", 4, MOD_TEMPLATES, "ID adresara System->Hlavicky paticky");

		setString("statNoLogIP", "", MOD_STAT,
				"zoznam IP adries (alebo ich začiatkov) z ktorých sa nebude evidovať štatistika, napr. 192.168.1.,62.65.161.,147.175.111.112");

		setInt("linkType", LINK_TYPE_HTML, MOD_WEBPAGES,
				"Typ liniek systemu - hodnota html pre html linky a docid pre showdoc.do linky");

		// deprecated hodnoty
		setString("htmlImportStart", "", mods(MOD_EDITOR), "");
		setString("htmlImportEnd", "", mods(MOD_EDITOR), "");

		setString("dateFormat", "dd.MM.yyyy", MOD_LOCALIZATION, "Format datumu pre standardny vypis");

		// deprecated
		setString("dateFormatEn", "MM.dd.yyyy");

		setString("dateTimeFormat", "dd.MM.yyyy H:mm:ss", MOD_LOCALIZATION, "Format datumu a casu pre standardny vypis");
		setString("timeFormat", "HH:mm", MOD_LOCALIZATION, "Format casu pre standardny vypis");

		setString("smtpServer", "localhost", MOD_SYSTEM_EMAIL, "Adresa SMTP servera pre odosielanie emailov");

		// deprecated
		setString("editorWidth", "100%");

		setInt("newDocumentId", -1, MOD_EDITOR, "defaultne document id pre novy dokument (moze smerovat na sablonu)");

		setString("defaultLanguage", "", MOD_LOCALIZATION, "prednastavený jazyk admin časti, napr. cz");

		setString("imagesRootDir", "/images", MOD_MEDIA, "Hlavny adresar pre obrazky");
		setString("galleryDirName", "gallery", MOD_MEDIA, "adresar v adresari images, v ktorom je foto galeria");
		setString("filesRootDir", "/files", MOD_MEDIA, "Hlavny adresar pre subory");
		setString("editorPageCss", "/css/page.css", MOD_MEDIA,
				"Hlavny CSS styl pre editor (stranku), sablona ho ale moze predefinovat");
		setString("editorEditorCss", "/css/editor.css", MOD_MEDIA, "Doplnkovy CSS styl pre editor (stranku)");

		setInt("imageThumbsWidth", 96, MOD_THUMB, "Predvolená šírka náhľadu obrázka v pixeloch");
		setInt("imageThumbsHeight", 96, MOD_THUMB, "Predvolená výška náhľadu obrázka v pixeloch");

		setString("proxyHost", "", MOD_NETWORK, "Proxy pre pripojenie servera do internetu (ak je vyzadovane)");
		setString("proxyPort", "", MOD_NETWORK, "Port pre proxy pre pripojenie servera do internetu (ak je vyzadovane)");
		setString("proxyUser", "", MOD_NETWORK,
				"Prihlasovacie meno pre proxy pre pripojenie servera do internetu (ak je vyzadovane)");
		setString("proxyPassword", "", MOD_NETWORK,
				"Heslo pre proxy pre pripojenie servera do internetu (ak je vyzadovane)");

		setString("adminEnableIPs", "", mods(MOD_SECURITY, MOD_SYSTEM_ADMIN),
				"zoznam IP adries (alebo ich začiatkov) z ktorých je možné sa prihlásiť do admin časti, napr. 192.168.1,62.65.161");
		setBoolean("adminCheckUserGroups", false, mods(MOD_EDITOR, MOD_WEBPAGES, MOD_SECURITY),
				"true || false - ak je nastavené na true bude sa vykonávať kontrola práv na zaheslované stránky aj administrátorom (štandardne sa nekontroluje, administrátor má prístup ku všetkým stránkam)");
		setBoolean("adminRequireSSL", false, mods(MOD_SECURITY, MOD_SYSTEM_ADMIN),
				"ak je nastavené na true a na serveri je nastavené SSL pre prístup do admin časti bude vyžadovaný httpS protokol");
		setString("pathFilterBlockedPaths", ".DS_Store,debug.,config.properties,Thumbs.db,.git,.svn,/WEB-INF/,./", MOD_SECURITY,
				"zoznam reťazcov oddelených čiarkami, ktoré ak sa nachádzajú v URL ceste budú blokované (vrátené 404). Používa sa na zabránenie odhalenia metadát súborov a adresárov ako .DS_Store, .git, .svn, Thumbs.db, /WEB-INF./web.xml a podobne");

		// server pre aktualizaciu WebJETu
		setString("updateRemoteServer", "http://license.interway.sk");

		setString("statDisableUserAgent",
				"bot,holmes,search,dig,godzilla,ocelli,crawl,slurp,spider,wauuu,http://,teoma,ia_archiver,libwww-perl,atlas factory,xenu,indy library,link verifier,froogle,inktomi,looksmart,firefly,nationaldirectory,ask jeeves,seek,galaxy.com,scooter,appie,webbug,spade,zyborg,rabaz,googleother",
				MOD_STAT, "zoznam User Agent názvov oddelených čiarkami, ktoré sa nebudú evidovať v štatistike.");

		setInt("pkeyGenIncrement", 1, MOD_SYSTEM_PKEY_GENERATOR,
				"Nastavenie PkeyGeneratora - hodnota o ktoru sa zvysuje");
		setInt("pkeyGenOffset", 0, MOD_SYSTEM_PKEY_GENERATOR,
				"Nastavenie PkeyGeneratora - hodnota offsetu pre cluster");
		setInt("pkeyGenBlockSize", 10, MOD_SYSTEM_PKEY_GENERATOR,
				"veľkosť výberu bloku pre generátor primárnych kľúčov. Štandardne nastavené na hodnotu 10, pre servre s vysokou záťažou odporúčame nastaviť na vyššiu hodnotu (100 - 1000)");

		// deprecated - ak je true, pri ukladani stranky sa generuje HTML do
		// /WEB-INF/docs_html
		setBoolean("exportDocsHtml", false);

		setString("navbarSeparator", "&gt;", MOD_WEBPAGES,
				"oddelovací znak pre generovanie navigačnej lišty. Štandardne nastavené na znak >");

		// verzia webJetu
		setString("wjVersion", "P");

		setString("statNoReferer", "", MOD_STAT,
				"zoznam domén serverov oddelených čiarkou, ktoré sa nebudú evidovať v štatistike referer. Napríklad www.zoznam.sk,www.sme.sk");

		setString("currencyFormat", "0.00", mods(MOD_BASKET, MOD_LOCALIZATION), "pattern na formatovanie meny");

		// FCK: ak je true zapne sa XHTML mod formatovania HTML
		setString("editorFontColors", "", MOD_EDITOR,
				"umožňuje definovať kódy farieb, ktoré sa zobrazia v popup menu pre výber farby v editore. Kódy sú oddelené čiarkou, napríklad 000000,00ff00,ff0000,0000ff");

		// deprecated - ak je true, tak sa zobrazuju v statistike linky na staru
		// statistiku
		setBoolean("statDisableNew", false);

		setString("NTLMDomainController", "", MOD_NTLM, "Adresa domenoveho radica pre NTLM autorizaciu");
		setString("NTLMAdminGroupName", "WebJETAdminGroup", MOD_NTLM, "Nazov AD skupiny pre admina");
		setBoolean("NTLMldapIsSlovak", false, MOD_NTLM,
				"Ak je nastavene TRUE NTLM LDAP vracia vysledky v SK locales vo formate Meno Priezvisko");
		setString("passwordProtectedAutoId", "", MOD_PASSWORD,
				"IDecka skupin, ktore budu pouzite pri pristupe ku vsetkym strankam bez potreby heslovania v admin casti");
		setBoolean("passwordProtectedAutoIdDontCreateUser", false, MOD_PASSWORD,
				"Umozni zrusit vytvorenie pouzivatela v databaze, ktory ma len skupinu podla passwordProtectedAutoId");
		setString("NTLMForbiddenURL", "", MOD_NTLM, "URL adresa stranky zamietnuty pristup");

		// toolbarset pre editor, zadavaju sa tam taby, ktore sa nemaju zobrazit vo
		// forme tabLink4,tabLink5
		setString("FCKConfig.ToolbarSets[Default]", "", MOD_EDITOR,
				"zoznam tlačítok nástrojovej lišty v editore. Štandardne nastavené na hodnotu:\n[\n\n    ['Cut','Copy','Paste','PasteText','PasteWord','-','RemoveFormat'],\n    ['WJUndo','WJRedo','-','Find','Replace'],\n    ['Style','FontSize','-','Bold','Italic','Underline','StrikeThrough','-','Subscript','Superscript'],\n    ['JustifyLeft','JustifyCenter','JustifyRight','JustifyFull'],\n    ['OrderedList','UnorderedList','-','Outdent','Indent'],\n    ['Link','Unlink','Anchor'],\n    ['Image','WJTable','Rule','SpecialChar'],\n    ['TextColor','BGColor'],\n    ['WJForm','WJComponents','WJToogleBorders'] \n\n] ;\nPOZOR: jedná sa o definíciu JavaScript pola, takže je potrebné dodržať syntax a čiarky. ");
		setString("FCKConfig.ToolbarSets[Basic]", "", MOD_EDITOR,
				"zoznam tlačítok nástrojovej lišty v editore pri zapnutom skrátenom menu. Štandardne nastavené na hodnotu:\n[\n\n    ['Cut','Copy','Paste','PasteText','PasteWord', '-', 'RemoveFormat'],\n    ['WJUndo','WJRedo','-','Find','Replace'],\n    ['Style','Bold','Italic','Underline','-','Subscript','Superscript'],\n    ['JustifyLeft','JustifyCenter','JustifyRight','JustifyFull'],\n    ['OrderedList','UnorderedList','-','Outdent','Indent'],\n    ['Link','Unlink'],\n    ['Image','WJTable','SpecialChar'] \n\n] ;\nPOZOR: jedná sa o definíciu JavaScript pola, takže je potrebné dodržať syntax a čiarky. ");
		setString("FCKConfig.ToolbarSets[Standalone]", "", MOD_EDITOR,
				"Zoznam tlacitok pre zobrazenie v nastrojovej liste editora v rezime standalone (pre aplikacie)");
		setString("FCKConfig.ToolbarSets[Wiki]", "", MOD_EDITOR,
				"Zoznam tlacitok pre zobrazenie v nastrojovej liste editora v rezime Wiki");
		setString("FCKConfig.ToolbarSets[Blog]", "", MOD_EDITOR,
				"Zoznam tlacitok pre zobrazenie v nastrojovej liste editora v rezime Blog");
		setString("FCKConfig.ToolbarSets[Inline]", "", MOD_EDITOR,
				"Zoznam tlacitok pre zobrazenie v nastrojovej liste editora v rezime Inline editacie");

		// deprecated - ak je true maily sa neposielaju
		setBoolean("disableTheMailServer", false);

		// zoznam vulgarizmov
		setString("vulgarizmy",
				"kokot, pica, piča, piče, pice, chuj, jebat, jebať, kurv, jebko, vyjeban, vijeban, prijeban, " +
						"ujeban, pojeban, picu, piču, pici, piči, skurven, drbn, drbo, <iframe, <script",
				MOD_FORUM, "Zoznam vulgarizmov, ktore forum nedovoli pridat");

		setBoolean("defaultDisableUpload", false, mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"ak je nastavené na true a redaktor nemá nastavené žiadne cesty pre nahrávanie súborov nemôže nahrávať súbory na server. Štandardne nastavené na false.");

		setString("formmailAllowedRecipients", "", mods(MOD_FORMMAIL, MOD_SECURITY),
				"Zoznam koncových častí email adries na ktoré je možné odoslať formuláre, napríklad: @interway.sk,podpora@demo.webjet.sk. Štandardne prázdne, čo znamená, že formulár je možné odoslať na ľubovoľnú adresu");

		setBoolean("disableWebJETToolbar", false, mods(MOD_EDITOR, MOD_WEBPAGES),
				"ak je redaktor prihlásený v admin časti a zobrazí si stránku tak v pravej hornej časti sa zobrazí informácia o stránke a možnosť editácie stránky. Ak túto hodnotu nastavíte na true, tak sa to zobrazovať nebude.");

		setString("imageMagickDir", "/usr/bin", MOD_THUMB,
				"Ak je nastavene pouzije sa na resize obrazkov prikaz convert z balika ImageMagick");

		setBoolean("disableDMailSender", false, MOD_DMAIL,
				"Ak je nastavene na true nebude sa na posielanie emailov pouzivat systemovy sender");

		setString("loggerDateTimeFormat", "dd.MM H:mm:ss", MOD_AUDIT,
				"Format datumu a casu v logu");

		// deprecated - ak je nastavene na true bude sa virtualna cesta forwardovat
		// namiesto redirectovat (ked nie je pouzity LinkType=HTML)
		setBoolean("forwardVirtualPath", false);

		setBoolean("basketRoundPrices", false, MOD_BASKET,
			"Round VAT-inclusive selling units to currencyFormat precision before multiplying quantities; line totals settle to cents. Stored invoice totals remain unchanged when configuration changes.");
		setString("basketPriceField", "fieldK", MOD_BASKET,
				"Názov poľa v ktorom je v stránke uvedená cena produktu. Štandardne nastavené na hodnotu fieldK");
		setString("basketProductTypeField", "fieldI", MOD_BASKET,
				"Názov poľa v ktorom je v stránke uvedený typ produktu. Štandardne nastavené na hodnotu fieldI");
		setString("basketVatField", "fieldL", MOD_BASKET,
				"Názov poľa v ktorom je v stránke uvedená výška DPH produktu. Štandardne nastavené na hodnotu fieldL");
		setBoolean("basketCumulateItems", true, MOD_BASKET,
				"Ak je nastavené na true (štandardná hodnota) tak ak už v košíku zákazník má produkt a znova ho pridá, tak sa len zvýši počet kusov daného produktu v košíku");
		setBoolean("currencyTagRound", false, MOD_BASKET,
				"ak je nastavené na true tak sa pri výpise cien bude zaokrúhlovať na 50 halierov. Štandardne nastavené na false");

		setBoolean("plannedPublishingEnabled", false, mods(MOD_EDITOR, MOD_WEBPAGES),
                "Enable one private planned page revision with staged assets and media.");
        setBoolean("editorAutoFillPublishStart", false, MOD_EDITOR,
				"ak je nastavene na true tak sa pri vytvoreni stranky automaticky predvyplni datum zaciatku publikovania na aktualny");

		// default log level
		setString("logLevel", "normal", MOD_AUDIT, "Uroven logovania, moze mat hodnotu debug alebo normal");
		setBoolean("logShowClassName", false, MOD_AUDIT,
				"Ak je nastavene na true, v logu sa zobrazi nazov triedy");
		setBoolean("logShowInstallName", true, MOD_AUDIT,
				"Ak je nastavene na true, v logu sa zobrazi nazov instalacie");

		// dmail - casovy interval odosielania emailov
		setInt("dmailWaitTimeout", 1000, mods(MOD_DMAIL, MOD_PERFORMANCE),
				"rýchlosť odosielania emailov z hromadného emailu v milisekundách. Štandardne nastavené na 5000, čo znamená že sa email odošle raz za 5 sekúnd. Ak hodnotu znížite tak pri odosielaní emailov bude viac zaťažený web server a SMTP server. Hodnota sa prejavi az po restarte servera");

		// deprecated - ak je nastavene na true bude v editore aj pri skratenom menu
		// mozne nastavit sablonu a rozsirene vlastnosti
		setBoolean("editorMiniEditEnableAdvancedProp", false);

		// porty pre HTTP a HTTPS
		setInt("httpServerPort", 80, MOD_NETWORK,
				"port na ktorom beží web server. V niektorých prípadoch môže interne bežať web server na inom porte ako je vonkajší port a potom nedokáže odoslať email. V takom prípade je potrebné nastaviť vnútorný port web servera. Štandardne nastavené na hodnotu 80.");
		setInt("httpsServerPort", 443, MOD_NETWORK, "Vonkajsi port httpS servera");

		// deprecated - pre staru verziu jTDS drivera treba nastavit na true
		setBoolean("jtdsCommit", false);

		setString("usrLogonMethod", "", MOD_USER,
				"logon metoda (ak sa pouziva ina ako standardna WJ databaza) - napr. sk.iway.klient.specialLogon, pricom metoda ma signaturu: public static ActionErrors specialLogon(String username, String password, HttpServletRequest request)");

		setString("emailEncoding", "", MOD_SYSTEM_EMAIL,
				"znaková sada pre odosielanie emailov. Štandardne nastavené na prázdnu hodnotu, čo znamená, že sa použije rovnaké kódovanie znakov ako je nastavené pre web stránky.");
		setString("formMailEncoding", "", mods(MOD_FORMMAIL, MOD_SYSTEM_EMAIL),
				"znaková sada pre odosielanie emailov z formulárov. Štandardne nastavené na prázdnu hodnotu, čo znamená, že sa použije rovnaké kódovanie znakov ako je nastavené pre web stránky.");

		// vypne WJResponseWrapper pre WriteTag (ak by robilo problem)
		setBoolean("disableWJResponseWrapper", false);

		setInt("bannerCacheTime", 0, mods(MOD_BANNER, MOD_PERFORMANCE),
				"ak je nastavené na hodnotu > 0 (v minútach) tak sa výber bannerov z DB cachuje, čo znamená, že sa nekontroluje zoznam bannerov pri každom zobrazení stránky (môže ale dôjsť k prekročeniu limitov videní)");
		// deprecated
		setBoolean("bannerDisableViewIP", false);

		setString("statMode", "new", mods(MOD_STAT, MOD_PERFORMANCE),
				"ak je nastavené na hodnotu none tak sa vypne zapisovanie štatistiky do databázy, čo môže v prípade krízového stavu výrazne pomôcť výkonu servera. Inak môže nadobúdať hodnoty old (dostupná iba stará štatistika - zaberá menej miesta v databáze, ale neposkytuje všetky údaje), new (dostupná iba nová štatistika poskytujúca najpodrobnejšie údaje), old-new (v menu je najskôr zobrazená stará štatistika a je možné si zobraziť dáta aj novej, stará štatstika menej zaťažuje databázu pri zobrazení údajov), new-old (pri zobrazení štatistiky je najskôr zobrazená nová štatistika, je ale možné si zobraziť aj starú verziu štatistiky). Štandardne nastavené na new.");

		setInt("sessionRemoveTimeout", 40, mods(MOD_STAT, MOD_PERFORMANCE),
				"počet minút, po ktorých bude session vyradena pamäti servera.");

		setString("dmailStatParam", "webjetDmsp", MOD_DMAIL,
				"nazov prarametra pre statistiku kliknuti z DMailu, nema zmysel menit");

		setInt("RelatedPagesDBCacheMinutes", 30, mods(MOD_RELATED_PAGES, MOD_PERFORMANCE),
				"počet minút cachovanie informácie o súvisiacich stránkach. Štandardne nastavené na 30 minút.");

		setString("dmailUnsubscribeMode", "disable", mods(MOD_DMAIL, MOD_USER),
				"režim odhlásenia sa z mailing listu ak už nezostane povolená žiadna skupina. Možné hodnoty sú: disable - používateľa zneaktívni, ale zostanú mu posledné skupiny, delete - používateľa vymaže, removeGroups - používateľa zneaktívni a aj mu odstráni skupiny. Štandardne nastavená je hodnota disable.");

		setString("pathFilterBypassPath", "", mods(MOD_PERFORMANCE, MOD_SECURITY),
				"cesty, ktoré preskočia processing cez PathFilter, vhodné nastaviť na /images,/css,/jscripts. POZOR k takýmto súborom sa nebudú kontrolovať práva.");

		setString("forumDefaultApproveEmail", "", MOD_FORUM,
				"predvolené email adresy pre schválenie po zadaní príspevku do fóra, ak nie sú zadané pre fórum samostatne. Štandardne nie je zadaná žiadna hodnota");
		setString("forumDefaultNotifyEmail", "", MOD_FORUM,
				"predvolené email adresy pre notifikáciu po zadaní príspevku do fóra, ak nie sú zadané pre fórum samostatne. Štandardne nie je zadaná žiadna hodnota");

		setBoolean("spamProtection", true, mods(MOD_SPAM, MOD_FORMMAIL),
				"ak je nastavené na true, bude zapnutá ochrana proti spamu vo formulároch. Štandardne nastavené na true.");

		setBoolean("stripesEnableDirectActionCall", false, MOD_SECURITY,
				"ak je nastavené na true bude možné priame volanie Stripes action tried. Štandardne nastavené na false.");

		setString("calendarIcalDir", "/files/ical/", MOD_CALENDAR,
				"cesta, kam sa budu ukladat iCal (ics) subory pre kalendar");

		// nastavenia pre formatovanie meny
		setString("currencyFormatDecimalSeparator", ",", MOD_BASKET,
				"oddelovač desatinných miest pre formátovač meny. Štandardne nastavené na znak \",\".");
		setString("currencyFormatGroupingSeparator", " ", MOD_BASKET,
				"oddelovač tisícok pre formátovač meny. Štandardne nastavené na znak \" \" (medzera).");
		setString("currencyFormatLocale", "GERMANY", MOD_BASKET, "systemovy formater cisel");

		setString("ffmpegPath", "", MOD_VIDEO, "ffmpeg sluzi na konverziu videa, tu je nastavena cesta k suboru ffmpeg");
		setString("yamdiPath", "", MOD_VIDEO, "cesta k programu yamdi pre vlozenie meta info do FLV suborov");

		// default skin pre WebJET
		setString("defaultSkin", "webjet9", MOD_CONFIG, "Predvoleny skin administracie WebJET CMS.");

		setString("spamProtectionJavascript", "all formtagCsrf formmailCsrf formmail mailto", mods(MOD_SPAM, MOD_FORMMAIL),
				"ak je nastavené na all (budú chránené všetky formuláre) alebo formmail (chránené budú len formuláre odosielané na email), budú formuláre chránené javascriptom, pre deaktivovanie funkcie je potrebné zadať none. Štandardne nastavené na all.");
		setInt("spamProtectionSendInterval", 30, mods(MOD_SPAM, MOD_FORMMAIL),
				"čas v sekundách počas ktorého nie je možné znova odoslať formulár na email. Štandardne nastavené na 30.");

		setBoolean("statEnableTablePartitioning", false, mods(MOD_PERFORMANCE, MOD_STAT),
				"ak je nastavené na true, tak sa štatistiky ukladajú do menších tabuliek podľa mesiacov. Po nastavení je potrebné skonvertovať už existujúcu databázu volaním stránky konverzia štatistiky - /components/stat/admin_db_convert.jsp. Štandardne nastavené na false.");

		setInt("cacheDocDetailsNewerThanDays", 0, MOD_PERFORMANCE,
				"ak je nastavene na inú hodnotu ako 0, tak v pamäti cachuje stránky nie staršie ako zadaný počet dní.");

		setBoolean("sessionStealingCheck", true, MOD_SECURITY,
				"ochrana pred ukradnitím session z inej IP adresy (pri každej požiadavke sa kontroluje IP adresa session). Štandardne nastavené na true.");

		// WebJET6 - ak je nastavene na true tak nebude prebiehat kontrola na
		// nezatvorene DB spojenia
		// potrebne pri dlhej konverzii databazy
		setBoolean("disableRemoveAbandoned", false);

		setBoolean("disableReverseDns", false, mods(MOD_PERFORMANCE, MOD_STAT),
				"ak je nastavené na true nebude prekladaná IP adresa na doménový záznam pre štatistiku krajín");

		setInt("logonBlockedDelay", 10, MOD_SECURITY,
				"cas v sekundach, pocas ktorych nebude mozne znova sa prihlasit po zadani zleho hesla");

		setString("chartDateFormat", "d.M.yy", mods(MOD_STAT, MOD_OBSOLETE), "format datumov pre grafy statistiky (Open Flash Chart)");

		setInt("cacheRemoveCheckSeconds", 300, MOD_PERFORMANCE, "pocet sekund kontroly exspirovanych dat v cache");
		setInt("cacheSmartRefreshSeconds", 30, MOD_PERFORMANCE, "pocet sekund kontroly smart cache");

		setBoolean("serverBeyoundProxy", false, mods(MOD_SECURITY, MOD_NETWORK),
				"ak je nastavene na true, tak sa IP adresa bere z hlavicky x-forwarded-for");

		setInt("cacheStaticContentSeconds", 300, MOD_PERFORMANCE,
				"nastavenie casu v sekundach (standardne nastavene na 0), na kory server nastavi exspiraciu statickych suborov nastavenych konfiguracnou premennou cacheStaticContentSuffixes (standardne .gif,.jpg,.png,.swf,.css,.js). Ak je prihlaseny administrator, alebo sa jedna o pristup z IP adries pre ktore sa neeviduje statistika (premenna statNoLogIP) tak sa cache hlavicka nenastavi.");
		setString("cacheStaticContentSuffixes", ".gif,.jpg,.png,.swf,.css,.js,.woff,.svg,.woff2,.webp,.avif", MOD_PERFORMANCE,
				"pripony suborov, na ktore bude aplikovana cache hlavicka");

		setString("basketCurrencyField", "fieldJ", MOD_BASKET,
				"Názov poľa v ktorom je v stránke uvedená mena produktu. Štandardne nastavené na hodnotu fieldJ");
		setString("basketProductCurrency", "eur", MOD_BASKET,
				"štandartne eur, určuje, v akej mene je cena tovaru, ak nie je žiadna mena zadaná.");
		setString("basketDisplayCurrency", "eur", MOD_BASKET,
				"štandartne eur, určuje, v akej mene sa tovar zobrazí v košíku, a pri objednávke. Toto zobrazovanie sa môže zmeniť lokálne podľa používateľa, ak to bude potrebné");

		setString("supportedCurrencies", "eur,czk,usd,gbp", MOD_BASKET, "ake meny rozpoznava a dokaze prepocitat");
		setString("kurz_gbp_czk", "28.002", MOD_BASKET,"kurz_AAA_BBB - určuje, akým kurzom sa prepočítava mena AAA na menu BBB. Ak táto konštanta nie je uvedená, tak systém nevie prepočítať tovary v mene AAA na menu BBB, a ako kurz berie hodnotu 1");
		setString("kurz_gbp_eur", "1.153", MOD_BASKET,"kurz_AAA_BBB - určuje, akým kurzom sa prepočítava mena AAA na menu BBB. Ak táto konštanta nie je uvedená, tak systém nevie prepočítať tovary v mene AAA na menu BBB, a ako kurz berie hodnotu 1");
		setString("kurz_gbp_usd", "1.344", MOD_BASKET,"kurz_AAA_BBB - určuje, akým kurzom sa prepočítava mena AAA na menu BBB. Ak táto konštanta nie je uvedená, tak systém nevie prepočítať tovary v mene AAA na menu BBB, a ako kurz berie hodnotu 1");
		setString("kurz_eur_usd", "1.166", MOD_BASKET,"kurz_AAA_BBB - určuje, akým kurzom sa prepočítava mena AAA na menu BBB. Ak táto konštanta nie je uvedená, tak systém nevie prepočítať tovary v mene AAA na menu BBB, a ako kurz berie hodnotu 1");
		setString("kurz_eur_czk", "24.230", MOD_BASKET,"kurz_AAA_BBB - určuje, akým kurzom sa prepočítava mena AAA na menu BBB. Ak táto konštanta nie je uvedená, tak systém nevie prepočítať tovary v mene AAA na menu BBB, a ako kurz berie hodnotu 1");
		setString("kurz_usd_czk", "20.842", MOD_BASKET,"kurz_AAA_BBB - určuje, akým kurzom sa prepočítava mena AAA na menu BBB. Ak táto konštanta nie je uvedená, tak systém nevie prepočítať tovary v mene AAA na menu BBB, a ako kurz berie hodnotu 1");

		setInt("inquiryIpTimeout", 0, MOD_INQUIRY,
				"nastavenie dlzky uchovania objektu v cache pre kontrolu IP adries pre ankety, ak hodnota je < 1 tak sa kontrola vypusti");

		setInt("NTLMDefaultAdminUserId", 0, MOD_NTLM,
				"ak sa pouziva NTLM autorizacia tu je mozne zadat ID pouzivatela, ktory sa pouzije pre nastavenie neexistujucich adminov");

		setString("stripesAddPackages", "", MOD_CONFIG, "dodatocne packages pre Stripes filter");

		setBoolean("xssProtection", true, MOD_XSS,
				"ak je nastavene na true je vykonavana automaticka ochrana pred XSS");

		setString("statLanguageDomain", "cs=cz,gb=uk,en=us,da=dk,ja=jp,ko=kr,fa=ir,el=gr", MOD_STAT,
				"mapovanie jazyka na domenu pri ziskani krajiny podla Accept Language hlavicky");

		setBoolean("iwfs_useDB", false, MOD_DBSTORAGE, "aktivovanie db storage");
		setBoolean("iwfs_useVersioning", false, MOD_DBSTORAGE, "verzovanie suborov");
		setInt("iwfs_blockSize", 1048576, MOD_DBSTORAGE, "velkost bloku pre storage");
		setBoolean("iwfs_writeToDisk", false, MOD_DBSTORAGE, "povolenie zapisu na disk pre nasledne rychlejsie citanie");
		setBoolean("iwfs_writeToDB", false, MOD_DBSTORAGE, "povolenie zapisu novsieho suboru z disku do databazy, vyzaduje aj zapnute iwfs_writeToDisk na true");
		setInt("iwfs_timeInCache", 15, MOD_DBSTORAGE, "kolko minut zostane v cache hash tabulky so zoznamov suborov");
		setString("iwfs_dirsInDB", "/css/;/files/;/images/;/jscripts/;", MOD_DBSTORAGE,
				"zoznam adresarov ktore su v db storage");
		setString("iwfs_tempDir", "", MOD_DBSTORAGE, "temporary adresar pre zapis docasnych suborov");
		setInt("iwfs_maxFileSize", 100 * 1024, MOD_DBSTORAGE,
				"nastavenia pre cache suborov zo storage, maximalna velkost suboru ktory sa este uklada do cache");
		setInt("iwfs_maxCacheSize", 100 * 1024 * 1024, MOD_DBSTORAGE, "maximalna celkova velkost cache");
		setBoolean("iwfs_useFileCache", false, MOD_DBSTORAGE, "zapnutie cache suborov zo storage");
		setInt("iwfs_timeInCacheInMinutes", 15, MOD_DBSTORAGE, "cas ktory sa drzia v cache subory v minutach");

		setBoolean("multiDomainEnabled", false, MOD_SYSTEM_MULTIDOMAIN,
				"ak je nastavene na true, bezi WebJET v rezime MultiDomain");
		setString("multiDomainAdminHost", "", MOD_SYSTEM_MULTIDOMAIN,
				"Adresa admin casti pre multidomain system (mala by byt ina ako jeden z webov, napr. admin.domena.sk)");

		setBoolean("uploadDisableNotAllowedDirs", false, mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"ak je nastavene na true, tak pouzivatel nevidi adresare, na ktore nema prava v dialogu pre vlozenie linky a obrazku");

		setString("pdfFontDirectory", "file://{ROOT_PATH}WEB-INF/fonts", MOD_PDF, "adresar s fontami pre generovanie PDF");

		setString("propInstallNames", "", mods(MOD_LOCALIZATION, MOD_PROPERTIES),
				"ak je nastavene na neprazdnu hodnotu bude sa pri starte nacitavat takyto zoznam custom properties suborov, ak je prazdne pouzije sa podla INSTALL_NAME");

		setString("ldapLoginChars", "@_.-", MOD_NTLM,
				"nealfanumericke znaky, ktore sa mozu nachadzat v LDAP filtri bez nutnosti ich escapovat");

		setString("clusterNames", "", MOD_SYSTEM_CLUSTER, "zoznam nodov clustra oddeleny ciarkami");
		setInt("clusterRefreshTimeout", 5000, MOD_SYSTEM_CLUSTER, "cas ako casto sa bude kontrolovat aktualnost objektov clustra");

		//deprecated
		setString("galleryDefaultStyle", "photoSwipe", mods(MOD_GALLERY),
				"ak je potrebne zmenit vsetky galerie na webe na novy styl, staci nastavit do tejto premennej");

		setBoolean("editorAutomaticWordClean", false, MOD_EDITOR,
				"ak je nastavené na true je pri vkladaní textu automaticky vykonané čistenie HTML kódu. Používateľ má možnosť text vložiť ako čistý text.");

		setString("NTLMiisTrustedDomains", "", MOD_NTLM,
				"obsahuje zoznam domen ktorym sa doveruje pri IIS NTLM autorizacii");
		setString("NTLMldapQueryMethod", "", MOD_NTLM,
				"metoda pre vykonanie LDAP dotazu pre NTLM autorizaciu, ak je prazdne pouzije sa default");
		setString("NTLMisMemberOfMethod", "", MOD_NTLM,
				"metoda pre vykonanie LDAP dotazu zaclenienia do skupiny pre NTLM autorizaciu, ak je prazdne pouzije sa default");

		setBoolean("urlRemoveSpojky", true, mods(MOD_EDITOR, MOD_WEBPAGES),
				"ak je nastavene na true budu pri vytvarani URL odstranovane spojky -a- -i-...");

		setBoolean("docTitleIncludePath", false, mods(MOD_WEBPAGES, MOD_EDITOR),
				"ak je nastavene na true bude do doc_title pre stranku generovat aj spatnu cestu");

		setInt("fileIndexerSortPriority", 999, MOD_FILE_INDEXING,
				"priorita root adresara file indexera, dalsie adresare sa nasobia hodnotou 10");

		setInt("auditExceptionTimeout", 24 * 60, MOD_AUDIT,
				"urcuje timeout pre logovanie rovnakej spravy pre audit (standardne 24 hodin)");

		setBoolean("sortPriorityIncremental", true, mods(MOD_EDITOR, MOD_WEBPAGES),
				"ak je nastavene na true je priorita vytvarana zvysovanim podla hlbky zanorenia");

		setString("FCKConfig.Tabs[Default]", "", MOD_EDITOR,
				"zakazane zalozky pre editor podla standardneho menu, prazdna hodnota znamena vsetko, inak zoznam povolenych vo formate tabLink1,tabLink2...");
		setString("FCKConfig.Tabs[Basic]", "tabLink2,tabLink3,tabLink4,tabLink5,tabLink6,tabLink7,tabLink8", MOD_EDITOR,
				"zakazane zalozky pre editor podla skrateneho menu, prazdna hodnota znamena vsetko, inak zoznam povolenych vo formate tabLink1,tabLink2...");
		setString("FCKConfig.Tabs[Inline]", "", MOD_EDITOR,
				"zakazane zalozky pre editor pre inline editaciu, prazdna hodnota znamena vsetko, inak zoznam povolenych vo formate tabLink1,tabLink2...");

		setString("clusterMyNodeType", "full", MOD_SYSTEM_CLUSTER,
				"typ nodu clustra - full = admin+prezentacna, admin=iba admin, public=iba prezentacna cast");

		setBoolean("filesHasFieldPermsAttributes", false, mods(MOD_UPLOAD, MOD_EDITOR),
				"ak je nastavene na true bude pri uploade suborov mozne nastavit hodnoty prav a field_a az field_l ako pre web stranku (pouziva sa na to FileIndexer)");

		setInt("adminWelcomeDocId", -1, MOD_SYSTEM_ADMIN, "docId stranky ktora sa moze zobrazit na welcome obrazovke");

		setBoolean("NTLMdontCreateAutoIdUser", true, MOD_NTLM,
				"ak je nastavene na true nevytvara sa pouizvatel v DB patriaci LEN do skupiny passwordProtectedAutoId");

		setBoolean("pixlrEnable", false, mods(MOD_IMAGE_EDITOR, MOD_SECURITY),
				"ak je true, bude sa pri editor obrazkov zobrazovat odkaz na pixlr - rozsireny online editor obrazkov");

		setString("adminLogoffLink", "/logoff.do?forward=/admin/logon/", MOD_SYSTEM_ADMIN,
				"linka na odhlasenie z admin casti (pri NTLM treba smerovat inak)");

		setString("FCKConfig.Heading[Default]", "h1,h2,h3,h4,h5,h6", MOD_EDITOR,
				"povolene nadpisy v editore pre standardne skratene menu");
		setString("FCKConfig.Heading[Basic]", "h1,h2,h3", MOD_EDITOR, "povolene nadpisy v editore pre skratene menu");

		setBoolean("FCKConfig.DenyImageSize[Default]", false, MOD_EDITOR,
				"ci je mozne menit rozmery obrazkov zadanim cisla v dialogu obrazkov pre standardne menu");
		setBoolean("FCKConfig.DenyImageSize[Basic]", true, MOD_EDITOR,
				"ci je mozne menit rozmery obrazkov zadanim cisla v dialogu obrazkov pre skratene menu");

		setInt("editorImageMaxWidth", 9999, MOD_EDITOR,
				"maximalna sirka obrazku co sa da vlozit do stranky (editor vacsiu nepovoli)");

		setInt("FCKConfig.UploadMaxSize[Default][image]", 0, mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity pre upload suborov cez editor v kB pre obrazky a standardne menu");
		setInt("FCKConfig.UploadMaxSize[Basic][image]", 1024 * 2, mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity pre upload suborov cez editor v kB pre obrazky a skratene menu");
		setInt("FCKConfig.UploadMaxSize[Default][file]", 0, mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity pre upload suborov cez editor v kB pre subory a standardne menu");
		setInt("FCKConfig.UploadMaxSize[Basic][file]", 1024 * 20, mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity pre upload suborov cez editor v kB pre subory a skratene menu");
		setString("FCKConfig.UploadFileTypes[Default][image]", "", mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity typov suborov pre upload cez editor pre obrazky a standardne menu"); // jpg,jpeg,png,gif,swf,mpg,mov,wmv,flv,avi,mp3,vma,wav
		setString("FCKConfig.UploadFileTypes[Basic][image]", "jpg,jpeg,png,gif,svg,webp,avif,mp3,mp4", mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity typov suborov pre upload cez editor pre obrazky a skratene menu, prednastavene na jpg,jpeg,png,gif,svg,webp,avif,mp3,mp4");
		setString("FCKConfig.UploadFileTypes[Default][file]", "", mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity typov suborov pre upload cez editor pre subory a standardne menu");
		setString("FCKConfig.UploadFileTypes[Basic][file]", "doc,docx,xls,xlsx,pdf,zip,rtf",
				mods(MOD_EDITOR, MOD_SECURITY, MOD_UPLOAD),
				"limity typov suborov pre upload cez editor pre subory a skratene menu, prednastavene na doc,xls,pdf,zip,rtf");

		setString("urlRemoveSpojkyList",
				"a,e,i,o,u,s,v,ze,ale,na,pre,len,no,sa,to,uz,and,or,the,in,of,for,with,to,by,at,a.s", mods(MOD_EDITOR, MOD_WEBPAGES),
				"zoznam spojok ktore sa vymazavaju z URl");

		setBoolean("passwordProtectedRenderMulti", true, MOD_PASSWORD,
				"sposob renderovania skupin prav - ak je false ako checkboxy, ak je true ako multiselect s prepinanim nalavo a napravo (ako perex skupiny)");

		setBoolean("fileIndexerIndexAllFiles", false, MOD_FILE_INDEXING,
				"ak je nastavene na true bude fileIndexer indexovat vsetky subory aj ked nevie ziskat ich text (vtedy ulozi len ich nazov). Pouziva sa v pripade, ked zaindexovana stranka sluzi aj na ine ucely (prava, metadata)");

		setInt("loggedUserBrowserId", 500000, MOD_STAT,
				"konstanta browserId, od ktorej zaciname identifikovat prihlasenych pouzivatelov, neodporucame menit");
		setInt("unloggedUserBrowserId", 1500000, MOD_STAT,
				"konstanta browserId, od ktorej zaciname identifikovat neprihlasenych pouzivatelov");

		setBoolean("smtpUseSSL", false, MOD_SYSTEM_EMAIL, "SMTP autentifikacia - aktivacia");
		setString("smtpUser", "", MOD_SYSTEM_EMAIL, "SMTP autentifikacia - login");
		setString("smtpPassword", "", MOD_SYSTEM_EMAIL, "SMTP autentifikacia - heslo");
		setString("smtpPort", "", MOD_SYSTEM_EMAIL, "SMTP autentifikacia - port");

		setBoolean("fullNameIncludeTitle", false, MOD_USER,
				"ak je nastavene na true, bude volanie getFullName() na UserDetails vkladat pred meno aj titul");

		setBoolean("fulltextIncludeKeywords", false, MOD_SEARCH,
				"ak je nastavene na true, fulltext bude obsahovat aj keywords");

		setString("forumWysiwygIcons",
				"bold,italic,createlink,unlink,insertimage,inserthorizontalrule,insertunorderedlist,insertorderedlist",
				mods(MOD_FORUM, MOD_GALLERY), "povolene ikony pre editor fora / pohladnice");

		// zoznam XSS hodnot pre test filtra
		// hodnoty <xml|<?xml som zmazal kvoli detekcii pri vkladani
		setString("xssTestValues",
				"<script|javascript:|javascript&colon;|onmouse|onload|onerror|onfocus|onblur|onclick|onchange|onselect|ondoubleclick|ondblclick|onkeydown|onkeypress|onkeyup|set-cookie|expression(|&#|<meta|<iframe|<layer|<link|<style|<frame|<base|<object|<embed|<jscript|activexobject|ecmascript|vbscript:|.fromcharcode|x-javascript|@import|alert(|/web-inf/|onwebkit",
				MOD_XSS, "zoznam testovanych XSS vyrazov");

		setString("webEnableIPs", "", mods(MOD_SECURITY, MOD_WEBPAGES),
				"zoznam IP adries (alebo ich začiatkov), z ktorých je možné si prezerať verejnú časť sídla. Vhodné nastaviť pri testovaní alebo tvorbe obsahu webu pred oficiálnym spustením. Príklad použitia: 192.168.1,62.65.161");
		setString("webAllowedDomains", "", mods(MOD_SECURITY, MOD_WEBPAGES),
				"zoznam domen, na ktorých je možné si prezerať verejnú časť sídla. Príklad použitia: interway.sk,test.iway.sk");

		setString("searchActionOmitCharacters", "_?%';", mods(MOD_SECURITY, MOD_SEARCH),
				"znaky, ktore budu vyhodene z vyhladavania kvoli tomu, ze ide o wildcardy");

		setString("emailProtectionSenderEmail", "", mods(MOD_SYSTEM_EMAIL, MOD_SECURITY),
				"nasilne vlozenie tejto hodnoty ako odosielatela e-mailu ku kazdemu odoslanemu e-mailu");

		setBoolean("disableWysiwyg", false, mods(MOD_SECURITY, MOD_FORUM, MOD_GALLERY, MOD_SEND_LINK, MOD_QA),
				"Vypnutie moznosti pouzivat wysiwyg editor pre frontend (forum, send_link)");

		setInt("spamProtectionHourlyLimit", 20, MOD_SPAM,
				"maximalny mozny pocet pouzivatelskych akcii za hodinu (ratane pre kazdy modul zvlast), pre vypnutie ochrany nastavte na hodnotu -2");
		setInt("spamProtectionTimeout", 30, MOD_SPAM,
				"minimalne rozpatie v sekundach medzi dvoma pouzivatelskymi akciami, pre vypnutie ochrany nastavte na hodnotu -2");
		setInt("spamProtectionIgnoreFirstRequests", 0, MOD_SPAM,
				"pocet ignorovanych prvych requestov z IP adresy bez vyvolania spam ochrany. Pre konkretny modul sa nastavuje cez premennu s -MENO_MODULU na konci, napr. spamProtectionIgnoreFirstRequests-search");
		setString("spamProtectionDisabledIPs", "", MOD_SPAM, "Ciarkou oddelene zaciatky IP adries, pre ktore je spam ochrana vypnuta");

		setString("baseHrefLoopback", "", MOD_NETWORK,
				"loopback HTTP adresa pre stahovanie suborov/stranok, ak je prazdne pouzije sa rovnaka ako vonkajsia");

		setBoolean("formMailSendPlainText", false, mods(MOD_FORMMAIL),
				"ak je nastavene na true je email z formularu odoslany ako plain text (nie HTML format)");

		setBoolean("formMailRenderRadioCheckboxText", true, MOD_FORMMAIL,
				"ak je nastavene na true bude rendrovat radia a checkboxy ako text [X] alebo [ ]");

		setBoolean("formMailCropForm", false, MOD_FORMMAIL,
				"ak je nastavene na true bude sa formmailom odosielat len cast obalena do tagov form");

		setBoolean("editorAdvancedImageAlignment", false, MOD_EDITOR,
				"ak je nastavené na false (prednastavená hodnota), zobrazujú sa možností zarovnania obrázku pri vkladacom dialógovom okne iba vpravo a vľavo. Ak túto hodnotu zmeníte na true, zobrazí sa ďalších 5 možností zarovnania - na spodok textu, hore, na horný okraj textu, vertikálne na stred a dole");

		setString("httpServerName", "", MOD_NETWORK,
				"ak je nastavene na nejaky hodnotu pouzije sa ako vonkajsi nazov servera (napr. www.interway.sk)");

		setString("natUrlTranslate", "", MOD_NETWORK,
				"ak je nastavene na nejaku hodnoty vykonava sa nahrada zadanych URL pri stahovani cez Tools.downloadURL. Hodnoty sa ukladaju na novy riadok vo formate stara_url|nova_url");

		// NEFUNGUJE kvoli loadovaniu stripes (globalnemu) - v nastavenych url
		// oddelenych ';' sa nebude v Stripes action beanoch filtrovat HTML kod
		setString("stripesXssNoFilteringPaths", "", MOD_XSS,
				"Zoznam URL ciest oddelených bodkočiarkou, pre ktoré sa vo Stripes nebude filtrovať HTML kód");

		setBoolean("statEnableDocCount", false, mods(MOD_STAT, MOD_PERFORMANCE),
				"ak je nastavene na true bude sa aktualizovat celkovy pocet videni stranky (stlpec view_total tabulky documents), znizuje to ale vykon servera");

		setBoolean("serverMonitoringEnable", false, mods(MOD_SYSTEM_MONITORING, MOD_PERFORMANCE),
				"ak je nastavene na true, spusta monitorovanie servera kazdych 30 sekund a zapisuje tieto hodnoty do tabulky monitoring");

		setString("backupDirectory", "/files/backup", mods(MOD_FILES, MOD_SECURITY),
				"cesta, kam sa budu ukladat subory po tom, co pouzivatel stlaci backup tlacitko");

		setBoolean("flvEnableStreaming", false, mods(MOD_VIDEO, MOD_PERFORMANCE),
				"ak je nastavene na true je povoleny HTTP streaming FLV videa");

		setBoolean("cacheStaticContentForAdmin", false, MOD_PERFORMANCE,
				"ak je nastavene na false (standardne) a je prihlaseny administrator neposielaju sa cache hlavicky pre staticke subory");

		setBoolean("appendQueryStringWhenMonitoringDocuments", false, MOD_SYSTEM_MONITORING,
				"zachytavat pri monitorovani aj parametre ?");

		setString("imageEditorSizeTemplates", "80x80;640x480;800x600;", MOD_IMAGE_EDITOR,
				"';' oddelene sablony velkost v tvare WidthxHeight; pre editor obrazkov");
		setString("imageEditorDefaultTool", "scale", MOD_IMAGE_EDITOR,
				"nastroj ktory bude predvoleny pri otvoreni editora obrazkov, moznosti : crop,scale,rotate");
		setString("imageEditorSizeTemplate", "80x80", MOD_IMAGE_EDITOR, "predvolena sablona");

		setBoolean("replaceExternalLinks", false, MOD_DMAIL,
				"ak je nastavene na true budu sa nahradzat aj externe linky preklikom cez dmail system (pre sledovanie statistiky)");
		setInt("emailActionMaxItemsInList", 50, MOD_DMAIL,
				"maximalny pocet zaznamov pre select box vyberu stranky pre mailing (ak sa vyberie user grupa ktora je vo vsetkych strankach mohol by byt zbytocne dlhy)");

		setInt("EventTypeDBCacheInMinutes", 15, mods(MOD_CALENDAR, MOD_PERFORMANCE),
				"default nastavenie poctu minut, pre triedu EventTypeDB");

		setInt("searchTextAllLimit", 2000, mods(MOD_PERFORMANCE, MOD_WEBPAGES),
				"limit pre vyhladavanie cez searchTextAll - je to ochrana pred out of memmory na velkych DB");
		setBoolean("searchDetaultInTitle", false, mods(MOD_SEARCH, MOD_PERFORMANCE),
				"vyhladavanie - ak je true defaultne sa hlada aj v title stlpci (je potrebne pre starsie instalacie)");
		setInt("searchQuickSnippetSize", 40000, mods(MOD_SEARCH, MOD_PERFORMANCE),
				"vyhladavanie - velkost stranky pre pouzitie rychlejsieho generovania snippetu");

		setInt("fileAccessDeniedDocId", -1, mods(MOD_SECURITY, MOD_FILES),
				"docId stranky ktora sa zobrazi ak prihlaseny pouzivatel nema pristup k zaheslovanemu suboru (alebo -1 = zobrazi sa standardna forbidden stranka)");

		setBoolean("forumReallyDeleteMessages", false, MOD_FORUM,
				"ak je hodnota nastavena na true prispevky sa z DB skutocne vymazu (inak sa len oznacia za vymazane)");

		// aktivovanie modulu DB Browser, je mozne ho pouzit len na MySQL a je urceny
		// pre specialne pripady, preto je standardne vypnuty
		setBoolean("dbBrowserEnabled", false);

		setString("senderRunOnNode", "", MOD_SYSTEM_CLUSTER,
				"ak je nastavene na inu ako prazdnu hodnotu obsahuje zoznam nodov clustra na ktorych ma sender bezat (napr. node1 alebo node1,node2)");

		// POZOR: tieto hodnoty sa nacitavaju z web.xml, su tu len uvedene pre poriadok
		// a jednotny zoznam
		setString("clusterMyNodeName", "");

		setBoolean("docAuthorLazyLoad", false, mods(MOD_WEBPAGES, MOD_PERFORMANCE),
				"lazy load informacii o autorovi - bezne sa robi JOIN medzi tabulkami users a documents");
		setBoolean("searchActionOptimize", false, mods(MOD_PERFORMANCE, MOD_SEARCH),
				"vykonava iba 1 SQL dotaz miesto 2 pri vyhladavani - za cenu toho, ze nevieme celkovy pocet zaznamov");

		setBoolean("editorQuickUrlFix", true, mods(MOD_EDITOR, MOD_REDIRECTS, MOD_PERFORMANCE),
				"ak je nastavene na true nedochadza pri zmene URL stranky k aktualizacii existujucich liniek na danu stranku v ostatnych strankach ale sa len nastavi presmerovanie (je podstatne rychlejsie pri velkych databazach)");

		setString("defaultUserGroupsSelected", "none", MOD_EDITOR,
				"defaultne spravanie vyberoveho pola pre skupiny pouzivatelov v admin casti, none=nevybrane nic ale vyhladava sa vsade");

		setInt("spamProtectionTimeout-ThumbServlet", -2, mods(MOD_SPAM, MOD_THUMB),
				"ochrana pre zahltenie thumb servletu - interval medzi dotazmi nepouzijeme");
		setInt("spamProtectionHourlyLimit-ThumbServlet", 300, mods(MOD_SPAM, MOD_THUMB),
				"ochrana pre zahltenie thumb servletu - maximalny pocet obrazkov generovanych za hodinu");

		setInt("inquiryGroupCacheInMinutes", 10, mods(MOD_INQUIRY, MOD_PERFORMANCE), "cas ktory sa drzia v cache inquiry podla group");

		setBoolean("multiDomainEnableNested", false, MOD_SYSTEM_MULTIDOMAIN,
				"ak je nastavene na true je povolene nastavovanie subdomen vramci stromovej struktury (cize domena nemusi byt len root folder)");
		setString("multiDomainFolders", "images,files,css,jscripts", MOD_SYSTEM_MULTIDOMAIN,
				"zoznam adresarov, ktore sa pouziju pre MultiDomain aliasy");

		setInt("imageMaxThumbsWidth", 2000, mods(MOD_THUMB, MOD_PERFORMANCE),
				"maximalna velkost thumb obrazku (aby nebol problem s vykonom / pamatou servera)");
		setInt("imageMaxThumbsHeight", 2000, mods(MOD_THUMB, MOD_PERFORMANCE),
				"maximalna velkost thumb obrazku (aby nebol problem s vykonom / pamatou servera)");
		setInt("relatedPagesMaxSize", 10, mods(MOD_PERFORMANCE, MOD_RELATED_PAGES),
				"maximalny pocet zaznamov, ktory sa z DB vyberie pre related pages (pre jednu skupinu)");

		setInt("basketDepositPercentage", 100, MOD_BASKET,
				"kolko percent musi zakaznik zaplatit za produkt (meni sa napriklad pri zalohovych platbach)");

		setBoolean("fulltextIncludePerex", true, MOD_SEARCH,
				"ak je nastavene na true bude sa do fulltextu vkladat aj perex clanku");

		setString("captchaComponents", "send_link,dmail", MOD_CAPTCHA,
				"zoznam komponent oddelenych ciarkou pre ktore je vyzadovana captcha");

		setString("mediaCheckAvailabilityMode", "full", mods(MOD_SECURITY, MOD_WEBPAGES, MOD_MEDIA),
				"rezim kontroly existencie a dostupnosti liniek v mediach, moze mat hodnoty none pre vypnutie kontroly, fast pre kontrolu existencie linky bez kontroly prav a full pre plnu kontrolu existencie linky aj prav");

		setString("usersPositionList", "", MOD_USER,
				"Pre verziu Intranet definuje zoznam moznych pozicii zamestnanca, jednotlive pozicie sa oddeluju znakom |.");

		setInt("passwordMinLength", 5, MOD_PASSWORD,
				"Určuje minimálne akej dĺžky ma byť heslo pre bežného užívateľa");
		setInt("passwordAdminMinLength", 5, MOD_PASSWORD,
				"Určuje minimálne akej dĺžky ma byť heslo pre administrátora");
		setInt("passwordMinCountOfSpecialSigns", 0, MOD_PASSWORD,
				"Určuje minimálny počet výskytu špecálnych znakov v hesle pre bežného užívateľa");
		setInt("passwordAdminMinCountOfSpecialSigns", 0, MOD_PASSWORD,
				"Určuje minimálny počet výskytu špecálnych znakov v hesle pre administrátora");
		setInt("passwordMinUpperCaseLetters", 0, MOD_PASSWORD,
				"Určuje minimálny počet výskytu veľkých písmen v hesle pre bežného užívateľa");
		setInt("passwordAdminMinUpperCaseLetters", 1, MOD_PASSWORD,
				"Určuje minimálny počet výskytu veľkých písmen v hesle pre administrátora");
		setInt("passwordMinLowerCaseLetters", 0, MOD_PASSWORD,
				"Určuje minimálny počet výskytu malých písmen v hesle pre bežného užívateľa");
		setInt("passwordAdminMinLowerCaseLetters", 0, MOD_PASSWORD,
				"Určuje minimálny počet výskytu malých písmen v hesle pre administrátora");
		setInt("passwordMinCountOfDigits", 0, MOD_PASSWORD,
				"Určuje minimálny počet výskytu čísel v hesle pre bežného užívateľa");
		setInt("passwordAdminMinCountOfDigits", 1, MOD_PASSWORD,
				"Určuje minimálny počet výskytu čísel v hesle pre administrátora");
		setInt("passwordExpiryDays", 0, MOD_PASSWORD,
				"Určuje počet dní platnosti hesla pre bežného užívateľa. Po uplynutí času, bude užívateľ vyzvaný si zmeniť heslo.");
		setInt("passwordAdminExpiryDays", 365, MOD_PASSWORD,
				"Určuje počet dní platnosti hesla pre administrátora. Po uplynutí času, bude užívateľ vyzvaný si zmeniť heslo.");

		setString("stripes.MultipartWrapper.Class", "sk.iway.iwcm.system.stripes.MultipartWrapper", MOD_UPLOAD,
				"Vlastná implementácia Multipart, keďže pôvodný pri Stripes nie je možné použiť, potom by nefungovali veci v admin časti WebJETu (používajúce Struts).");
		setString("stripes.MultipartWrapperFactory.Class", "sk.iway.iwcm.system.stripes.MultipartWrapperFactory", MOD_UPLOAD,
				"Vlastná implementácia Multipart, keďže pôvodný pri Stripes nie je možné použiť, potom by nefungovali veci v admin časti WebJETu (používajúce Struts).");
		setString("stripes.LocalizationBundleFactory.Class", "sk.iway.iwcm.system.stripes.LocalizationBundleFactory",
				MOD_LOCALIZATION, "Factory trieda pre prácu s IwayResourceBundle.");
		setString("stripes.ActionBeanPropertyBinder.Class", "sk.iway.iwcm.system.stripes.XssSafeActionBeanPropertyBinder",
				MOD_XSS, "Pri nastavení parametrov z requestu filtruje html kód.");
		setString("stripes.FileUpload.MaximumPostSize", "5000m", MOD_UPLOAD,
				"Maximálny upload suboru pomocou Stripes, defaultne 5GB.");

		setBoolean("httpsAvailable", true, mods(MOD_SECURITY, MOD_WEBPAGES, MOD_NETWORK),
				"nastavenim na true sa indikuje, ze na serveri je instalovany SSL certifikat a je mozne zobrazovat httpS stranky");

		setString("forumNotifySenderEmail", "", MOD_FORUM,
				"E-mail odosielateľa pre fórum. Pokiaľ je premenná prázdna, tak sa ako odosielateľ použije e-mail autora príspevku.");
		setString("forumNotifySenderName", "", MOD_FORUM,
				"Meno odosielateľa pre fórum. Pokiaľ je premenná prázdna, tak sa ako meno použije meno autora príspevku.");

		setBoolean("dmailDisableInlineImages", false, MOD_DMAIL,
				"Pokiaľ je nastavené na true, tak sa obrázky nepošlú ako inline prílohy, ale použije sa pôvodná URL obrázku.");
		setBoolean("statEnableClickTracking", true, mods(MOD_STAT, MOD_PERFORMANCE),
				"Umožňuje ukladanie informacii o používateľských klikoch pre potreby vytvárania teplotných máp klikov");

		setString("smallImageLinkToOriginalSize", "<a href=\"{2}\" rel=\"wjimageviewer\"><img src=\"{1}\" alt=\"\"></a>",
				MOD_EDITOR,
				"Odkaz generovaný do editora pri vložení malého obrázku do stránky. {1} je cesta k malému obrázku, {2} k veľkému, {3} je výška nového okna a {4} je šírka.");

		setInt("galleryWatermarkSaturation", 70, MOD_GALLERY,
				"Nastavuje transparentnosť vodotlače vo výslednom obrázku. Číslo 0-100, 0 znamená úplnú priesvitnosť, 100 nepriesvitnosť.");
		setString("galleryWatermarkGravity", "Center", MOD_GALLERY,
				"Pozícia vodotlače vo výslednom obrázku. Možnosti podľa svetových strán v angličtine: NorthWest, North, NorthEast, West, Center, East, SouthWest, South, SouthEast");

		setInt("statHeatMapImageTimeout", 300, MOD_STAT,
				"Určuje čas existencie obrázku teplotnej mapy. Ak prekročí tento čas, bude zmazaný. Meria sa v sekundách.");
		setInt("editorFastHTMLSize", 300000, mods(MOD_EDITOR, MOD_PERFORMANCE),
				"Dlzka HTML kodu pre ktoru sa moze pouzit rychle ziskanie bez konverzie do XHTML");
		setInt("statBufferSuspicionThreshold", 1000, mods(MOD_STAT, MOD_SYSTEM_MONITORING),
				"Hranica záznamov v bufferi, po prekročení ktorej sa považuje asynchrónny zápis do databázy za nefunkčný");

		setBoolean("editorEnableMultipleFilesUpload", true, mods(MOD_EDITOR, MOD_UPLOAD),
				"Povolenie / zakázanie hromadného nahrávanie súborov v dialogu v editore.");
		setBoolean("docBlockPublicHistory", true, mods(MOD_EDITOR, MOD_SECURITY),
				"Defaultne je umožnené vidieť históriu stránky všetkým používateľom. Nastavením tejto premennej na true sa toto znemožní.");

		setBoolean("cayenneEnabled", false, mods(MOD_DATABASE, MOD_PERFORMANCE),
				"Prepnutim na true sa aktivuje podpora pre Apache Cayenne - ak projekt vyzaduje)");
		setBoolean("spotlightIndexFiles", false, mods(MOD_SEARCH, MOD_PERFORMANCE),
				"Globálne vyhľadávanie(spotlight) je výrazne spomaľované načívaním mien súborov. Pri ich indexácii sa výrazne proces zrýchli. Na druhú stranu to skonzumuje viac pamäte");
		setBoolean("galleryEnableWatermarking", true, mods(MOD_GALLERY, MOD_PERFORMANCE),
				"Vypne / zapne vodotlač pre obrázky. Vodotlač môže výrazne spomaľovať veľké importy obrázkov kvôli rekurzívnemu hľadaniu nastavenia vodotlače.");
		setString("spotlightIndexedDirectories", "/css, /images, /jscripts, /templates, /files", mods(MOD_SEARCH, MOD_PERFORMANCE),
				"Zoznam adresárov, v ktorých sa vyhľadáva pri rýchlom vyhľadávaní");

		setString("useSMTPServer", "true", MOD_SYSTEM_EMAIL, "Povolenie moznosti odosielania emailov");

		setBoolean("statWebJET7Converted", false, MOD_STAT,
				"Urcuje, ci uz prebehla konverzia databazy do formatu pre WebJET7");

		setString("statHeatMapMainContainerSelector", ".container", MOD_STAT,
				"CSS selektor kontajnerov mapy kliknutí. Kliknutia mimo kontajnerov sa ignorujú; prázdna hodnota zaznamenáva celú stránku.");

		setInt("editorTemplateComboWidth", 165, MOD_EDITOR, "Sirka vyberoveho pola sablony v editore");

		setBoolean("ntlmAllowEmptyGroups", false, MOD_NTLM,
				"Ak je nastavene na true su vramci NTLM povolene pristupy pouzivatelov u ktorych nie je sparovana ziadna user skupina");

		setString("ofcXLabelOrientation", "2", MOD_STAT,
				"Orientacia popisu X-ovej osi, viz http://teethgrinder.co.uk/open-flash-chart/gallery-x-axis-2.php");

		setInt("spamProtectionTimeout-search", 10, mods(MOD_SPAM, MOD_SEARCH),
				"Vyhladavanie - ochrana pred DOS utokmi - timeout v sekundach pocas ktorych nie je mozne zadat dalsie hladanie");
		setInt("spamProtectionHourlyLimit-search", 200, mods(MOD_SPAM, MOD_SEARCH),
				"Vyhladavanie - ochrana pred DOS utokmi - pocet hladani z jednej IP adresy za hodinu");

		setBoolean("useUserIdAsBrowserId", true, MOD_STAT,
				"Ak je nastavene na true a pouzivatel sa prihlasi je jeho userId pouzite ako browserId a je mozne usera trackovat v statistike stranok");

		setBoolean("searchUseOracleText", false, mods(MOD_SEARCH, MOD_PERFORMANCE),
				"Ak je nastavene na true pouziva sa pre vyhladavanie v pripade Oracle databazy Oracle Text. Vyzaduje nastavenie prav a indexu, pre efektivne vyuzitie musi byt nastavena aj konfiguracna premenna searchDetaultInTitle na hodnotu false.");

		setBoolean("passwordUseHash", false, MOD_PASSWORD,
				"Prepína medzi použitím SHA512 hashu a AES. Po prepnuti na true je nutne zavolat /admin/update/update_passwords.jsp. Tato zmena je NEVRATNA!!");
		setInt("passwordResetValidityInMinutes", 30, MOD_PASSWORD,
				"Ak sa na šifrovanie hesla použije SHA512, tento parameter určuje, ako dlho je platný token na zmenu hesla");
		setString("passwordResetAllowedHosts", "", mods(MOD_SECURITY, MOD_USER),
				"Additional hostnames allowed in password reset and registration verification links, separated by commas. Use exact names without scheme, port or path.");

		setString("jpaAddPackages", "", MOD_DATABASE, "Čiarkou oddelené zoznamy balíčkov, kde sa hľadajú JPA Beany");

		setString("formmailHttpsDomains", "", mods(MOD_FORMMAIL, MOD_SECURITY),
				"Zoznam domen oddelenych ciarkou, pre ktore sa budu formulare vzdy odosielat cez zabezpecene httpS spojenie");

		setBoolean("adminLogonShowSimpleErrorMessage", true, mods(MOD_SECURITY, MOD_SYSTEM_ADMIN),
				"Ak je nastavene na true nezobrazuje pri prihlasovani v admin casti podrobnu informaciu o tom, ci je zle zadane meno, alebo heslo a neponuka moznost poslat heslo na email");

		setBoolean("cacheUrlRedirects", false, mods(MOD_REDIRECTS, MOD_PERFORMANCE),
				"Po nastaveni na true sposobi uchovavanie presmerovani v cache pamati, moze zvysit vykon vysoko zatazeneho servera pri DOS utoku");

		setString("galleryAllowUploadGroupIds", "", mods(MOD_GALLERY, MOD_SECURITY, MOD_UPLOAD),
				"Obsahuje zoznam užívateľských skupín oddelených čiarkou, ktoré majú povolené nahrávať obrázky aj mimo admin časti.");

		setInt("editorNotAjaxSaveSize", 200000, mods(MOD_EDITOR, MOD_PERFORMANCE),
				"Dlzka HTML kodu pre ktoru sa uz nepouzije ulozenie cez AJAX ale klasicky submit formu (ajax ulozenie je narocne na serializaciu HTML kodu)");

		setBoolean("xssProtectionStrictGet", true, MOD_XSS,
				"ak je nastavene na true je vykonavana kontrola na specificke znaky (apostrof, uvodzovky atd) vo vsetkych GET parametroch");
		setString("xssProtectionStrictGetUrlExceptionSystem",
				"/images,/components/_common/flash/open-flash-chart,/admin/FCKeditor/,/admin/dialogframe.jsp,%editor_component.jsp,/components/_common/banner,/components/reloadParentClose.jsp,/admin/fbrowser/fileprop/,/components/data_deleting/admin_deleting_,/components/editor_component_universal.jsp,/admin/prop_,/admin/fbrowser.,/admin/skins/webjet6/left_files-tree.jsp,/admin/imageeditor/load_image.jsp,/components/adminlog/adminlog.jsp,%_autocomplete.jsp,/admin/editor.do,%admin_news_list.jsp,/admin/inline/dialogframe_inline.jsp,/admin/searchall.jsp,/admin/offline.do,/admin/swfupload/multiple_files_upload_popup.jsp,/components/basket/admin_products_list.jsp,/admin/archive.jsp,/admin/inline/form_report_problem.jsp,/components/gallery/ajax/getimagedata.jsp,/components/basket/admin_transports_list.jsp,/admin/rest/document,/admin/v9/files/dialog,/admin/v9/apps/image-editor/",
				MOD_XSS,
				"casti URL adries (ich zaciatky) pre ktore sa nepouzije xssProtectionStrictGet, jednotlive URL su oddelene ciarkou");
		setString("xssProtectionStrictGetUrlException", "", MOD_XSS,
				"casti URL adries (ich zaciatky) pre ktore sa nepouzije xssProtectionStrictGet, jednotlive URL su oddelene ciarkou");

		setBoolean("cayenneSynchronized", false, mods(MOD_DATABASE, MOD_PERFORMANCE),
				"Nastavuje synchornized vytvaranie cayenne objektu pre session, nastavenie na true je bezpecnejsie z pohladu transakcnosti, moze ale sposobovat lock threadov");

		setBoolean("navbarRenderAllLinks", true, MOD_WEBPAGES,
				"Upravene zobrazenie navigacnej listy, kedy sa aj pre aktualnu stranku v navigacnej liste zobrazuje linka, povodne spravanie ako vo WebJET6 sa da nastavit vypnutim tejto premennej na hodnotu false");
		setString("luceneIndexDir", "auto", MOD_SEARCH, "Adresár indexu Lucene. Hodnota auto použije pri nastavenom cloudStaticFilesDir samostatný adresár pre každý uzol. Podporuje aj virtuálnu cestu alebo absolútnu cestu s prefixom file: a značku {CLUSTER_NAME}.");
		setBoolean("luceneIncrementalDocumentIndexing", false, MOD_SEARCH,
				"Ak je true, stránky sa indexujú priebežne pri zmene");
		setBoolean("luceneTicketsSearch", false, MOD_SEARCH,
				"Ak je true, tak sa pre vyhladavanie v ticketoch pouzije Lucene");
		setBoolean("luceneIncrementalTicketIndexing", false, MOD_SEARCH, "Ak je true, tickety sa indexuju priebezne");
		setBoolean("luceneForumsSearch", false, mods(MOD_SEARCH, MOD_FORUM), "Ak je true, tak sa pre vyhladavanie vo fóre použije Lucene");
		setBoolean("luceneIncrementalForumIndexing", false, mods(MOD_SEARCH, MOD_FORUM), "Ak je true, fora sa indexuju priebezne");
		setBoolean("luceneIndexingSkAlgorithmicStemming", true, MOD_SEARCH,
				"Ak je true, pouzije sa algoritmicky stemmer pre slovensky jazyk");
		setBoolean("luceneIndexingSkSynonymExpansion", false, MOD_SEARCH,
				"Ak je true, pouzije sa pri indexovani expanzia synonym ( kazde slovo sa nahradi base synonymom ) ");

		setString("htmlToPdfReadonlyDocIds", "", mods(MOD_SECURITY, MOD_PDF),
				"zoznam docId stranok oddeleny medzerou, +, alebo ;, ktorym sa pri konverzii do PDF nastavi readonly, tzn. obsah PDF sa nebude moct kopirovat, editovat.");
		setString("editorSingleCharNbsp", "a,i,o,u,s,so,z,zo,v,vo,na,do,od,pre,k,\\d+(?:[.§§§]\\d+)?\\.?", MOD_EDITOR,
				"Pre kazdu spojku v zozname sa medzera za nou nahradza &nbsp;. Ak potrebujete v regexp znak ciarka pouzite §§§ ten sa naradí po parsingu za ciarku.");

		setInt("passwordUseHashIterations", 100, MOD_PASSWORD,
				"Pocet iteracii pre hashovanie hesla - POZOR po zahashovani sa uz nesmie zmenit");
		setString("dmailBadEmailSmtpReplyStatuses",
				"Invalid Addresses,Recipient address rejected,Bad recipient address,Local address contains control or whitespace,Domain ends with dot in string,Domain contains illegal character in string",
				MOD_DMAIL,
				"Zoznam ciarkou oddelenych vyrazov vratenych zo SMTP servera pre ktore sa email nebude znova pokusat odoslat");
		setInt("linkCheckEmptyPageSize", 100, mods(MOD_WEBPAGES, MOD_EDITOR),
				"Dlzka HTML kodu stranky, ktora sa pri kontrole povazuje za prazdnu");

		setString("imageEditorRatio", "3:2, 4:3, 5:4, 7:5, 16:9", MOD_IMAGE_EDITOR,
				"Pomer strán pre orezanie v image editore.");

		setBoolean("fulltextIncludeAttributes", false, MOD_SEARCH,
				"ak je nastavene na true, fulltext bude obsahovat aj atributy stranky");

		setInt("statHeatMapMaxWidth", 2000, mods(MOD_STAT, MOD_PERFORMANCE),
				"Maximalna sirka generovaneho obrazku heatmapy, cim vacsie cislo tym vacsie zatazenie na pamat servera pri generovani");
		setInt("statHeatMapMaxHeight", 6000, mods(MOD_STAT, MOD_PERFORMANCE),
				"Maximalna vyska generovaneho obrazku heatmapy, cim vacsie cislo tym vacsie zatazenie na pamat servera pri generovani");

		setString("dmailTrackopenGif", "/components/dmail/trackopen.gif", MOD_DMAIL,
				"Virtualna cesta ktora indikuje trackovanie otvorenia emailu");

		// Amazon SES
		setBoolean("useAmazonSES", false, mods(MOD_SYSTEM_EMAIL),
				"Ak je true posielaju sa emaily cez Amazon Simple Email Service");
		setString("amazonAccessKey", "", mods(MOD_SYSTEM_EMAIL), "pristupovy kluc pre Amazon SES");
		setString("amazonSecretKey", "", mods(MOD_SYSTEM_EMAIL), "heslo pre Amazon SES");

		setString("editorBodyClass", "", MOD_EDITOR, "Trieda pre hlavny body element v editore stranok");

		setString("editorLinkRelValues",
				"alternate,appendix,bookmark,contents,copyright,friend,glossary,help,chapter,index,license,next,nofollow,prev,section,start,stylesheet,subsection,tag",
				MOD_EDITOR, "Zoznam hodnot pre atribut REL znacky A");

		setString("forumDefaultAddmessageGroups", "", MOD_FORUM,
				"predvolené skupiny pouivatelov, ktory mozu pridat prispevok do fora (ak nie sú zadané pre fórum samostatne). Štandardne nie je zadaná žiadna hodnota");

		setBoolean("galleryEnableExifDate", true, MOD_GALLERY,
				"Pri uploade fotky sa ziska ako jej datum datum vytvorenia z exif informacie, pre vypnutie je potrebne nastavit tuto premennu na false");
		setLong("maxSizeOfAttachments", 8000000, MOD_SYSTEM_EMAIL,
				"Nastaví maximálnu veľkosť príloh priložených k e-mailu. Velkosť sa udáva v bajtoch");

		// 7.2
		setBoolean("galleryStripExif", true, MOD_GALLERY,
				"Ak je nastavene na true (standardne) tak sa z fotky odstranuju exif informacie");

		setString("NTLMldapEncoding", "", MOD_NTLM, "Kodovanie pouzite pre komunikaciu s LDAP");

		setBoolean("galleryCheckUserPerms", true, mods(MOD_GALLERY, MOD_SECURITY),
				"Možnosť vypnutia kontroly práv pre obrázky galérie (/images/gallery...) v PathFilter");

		// /admin/FCKeditor/editor/skins/webjet/fck_dialog.css,
		// /admin/css/tabpane-luna.css je tam kvoli zalozkam na frontende (docman)
		setString("allowAdminUrls",
				"^/admin/$, /admin/images/, /admin/m/images/, /admin/logon.jsp, ^/admin/m/$, /admin/m/logon.jsp, /admin/m/content/logon_body.jsp, /admin/index.jsp, /admin/logon.do, /admin/approve.jsp, /admin/skins/webjet6/css/, /admin/skins/webjet6/images/, /admin/skins/webjet6/logon, /admin/css/, /admin/m/css/, /admin/scripts/, /admin/m/jscripts/, /admin/license.jsp, /admin/licence.do, /admin/setup, /admin/FCKeditor/editor_set_user.jsp, /components/messages/refresher-ac.jsp, /admin/multiplefileupload.do, ^/admin/mem.jsp$, /admin/FCKeditor/editor/skins/webjet/fck_dialog.css, /admin/css/tabpane-luna.css, /admin/imageeditor/load_image.jsp, /admin/skins/webjet8/assets/, /admin/mobile-api/,/components/_common/fulltext_preview.jsp,^/admin/logon$,^/admin/logon/$,^/admin/logon/changePassword$,^/admin/logon/setadmin/$,/admin/scripts/qrcode.js,/admin/v9/dist/fonts/,/admin/v9/dist/images/logo-,^/admin/logon/device/$,^/admin/logon/location/$",
				mods(MOD_SYSTEM_ADMIN, MOD_SECURITY),
				"URL prefixy stranok a suborov v admin casti, ktore budu pristupne aj pre neprihlaseneho pouzivatela.");

		setInt("editorTitleSize", 33, MOD_EDITOR, "Sirka pola pre nadpis stranky v editore stranok");

		setString("galleryImageQuality", "", MOD_GALLERY,
				"Parameter klality obrazkov pre konverziu cez ImageMagick, zapisuje sa vo formate sirka_px:kvalita;sirka_px:kvalita, teda napr. 0:30;100:50;400:70, pouzije sa najlepsi alebo koncovy interval");

		setString("dmailWhitelistImageDomains", "track.adform.net", MOD_DMAIL,
				"Zoznam domen oddelenych ciarkou, pre ktore sa nebude inlinovat obrazok do emailu (napr. kvoli statistike otvorenia emailu)");
		setString("dmailAllowedImageDownloadDomains", "", MOD_DMAIL,
				"Comma-separated domains allowed for HTTP/HTTPS inline image downloads before natUrlTranslate. Empty disables downloads. dmailWhitelistImageDomains takes precedence.");

		// 7.3
		setBoolean("luceneUpdateSpellCheck", false, mods(MOD_SEARCH, MOD_SECURITY),
				"Ak je true a dany vyraz sa nenajde prida sa do slovnika, vyrazne spomaluje vyhladavanie kvoli reindexacii slovnika po pridani slovicka");
		setString("xsrfReferers",
				SERVER_NAME_MACRO + ",iwcm.interway.sk,cdn.pixlr.com," + String.join(",", XSRF_PIXLR_REFERERS)
						+ "," + String.join(",", XSRF_GOOGLE_REFERERS) + ",%.seznam.cz,docs.webjetcms.sk,docs.webjetcms.com",
				MOD_CSRF,
				"Ochrana pred XSRF. Zoznam trusted serverov oddelenych ciarkou, ak je prazdne, ochrana je vypnuta, SERVER_NAME_MACRO sa pri kontrole nahradi za aktualny server");
		setString("adminLogonMethod", "", mods(MOD_SYSTEM_ADMIN, MOD_SECURITY),
				"logon metoda (ak sa pouziva ina ako standardna WJ databaza) - napr. sk.iway.klient.specialLogon, pricom metoda ma signaturu: public static String logon(String username, String password, Identity user, Map<String, String> errors, HttpServletRequest request, sk.iway.iwcm.i18n.Prop prop), vramci metody je potrebne nastavit aj disabled items, takze po zalogovani odporucame zavolat UsersDB.setDisabledItems(user); a aj nastavit ostatne prava (odporucema nacitat usera z DB WebJETu)");

		setInt("monitorTestDocId", 1, mods(MOD_SYSTEM_MONITORING, MOD_PERFORMANCE),
				"Doc ID stranky, ktorej databazove spojenie (ziskanie nazvu) sa testuje v komponente /components/server_monitoring/monitor.jsp ktoru moze testovat dohladovy SW");

		// 7.4
		setBoolean("xssDeleteSpaces", false, MOD_XSS,
				"Ak sa ma pri testovani XSS vyrazov mazat aj medzera nastavte na true, zvysi to moznu bezpecnost ale moze obmedzit navstevnikov v moznych textoch, nepojde zadat napr. on selected");

		setString("defaultVideoFormat", "mp4", MOD_VIDEO,
				"Formát videa, do ktorého sa budú enkodovat videa. Mozne hodnoty: 'flv' alebo 'mp4'");
		setBoolean("mp4EnableStreaming", false, mods(MOD_VIDEO, MOD_PERFORMANCE),
				"ak je nastavene na true je povoleny HTTP streaming MP4 videa");
		setString("ffmpegParams",
				"ffmpeg  -i from -ar 22050 -b:a 32k -f format -s dimension -b:v bitrate -strict experimental -movflags +faststart -y to",
				MOD_VIDEO,
				"Formát pre parametre ffmpeg, pre starsie verzie ffmpeg napr : ffmpeg -y -i from -ar 22050 -ab 32 -f format -s dimension -b bitrate to ");

		setBoolean("perexGroupUseJoin", false, mods(MOD_SEARCH, MOD_PERFORMANCE),
				"Možnosť aby sa používalo vyhľadávanie perex skupín miesto IN v documents na JOIN s mapovacou tabuľkou perex skupín - perex_group_doc");

		// TB AuditLogFile
		setString("auditFileLocation", "", MOD_AUDIT,
				"Cesta k log suboru FileLoggera pre audit. Medzi Dvoma bodkami je pattern pre rotaciu logsuborov kompatibilny s triedou SimpleDateFormat. Príklad: /www/webjet/log/audit.YYYYMMddHH.log");
		setString("auditLogGateway", "AuditLogGateway", MOD_AUDIT, "Konštanta auditLogGateway pre FileLogger");
		setString("auditLogtype", "audit", MOD_AUDIT, "Konštanta auditLogType pre FileLogger");
		setString("auditLogSeparator", "|", MOD_AUDIT, "Oddelovac zaznamov pre auditLogger");
		setString("auditLogClient", "browser", MOD_AUDIT, "Konštanta auditLogClient pre FileLogger TB");
		setString("auditLogEncoding", "windows-1250", MOD_AUDIT, "Kodovanie znakov suboru logu");

		setString("contextPathAdmin", "", mods(MOD_CONTEXT, MOD_SYSTEM_CLUSTER),
				"Context path pre CMS node v cluster konfiguracii ak je instalovany na iny ako ROOT kontext");
		setBoolean("contextPathDebug", false, MOD_CONTEXT,
				"Ak je nastavene na true zapne sa debug rezim pre ContextPath filter");

		setString("statTableCreateProcedureName", "", MOD_STAT,
				"Meno stored procedury, ktora sa ma pouzit namiesto create_table prikazov pre vytvorenie tabuliek statistiky");
		setInt("writeTagFileExistsCacheMinutes", 0, MOD_PERFORMANCE,
				"Pre zvysenie vykonu je mozne nastavit na pocet minut pre cachovanie vysledku testovania existencie custom komponenty");
		setBoolean("luceneAsDefaultSearch", false, MOD_SEARCH,
				"Ak je na serveri nasadeny Lucene search je mozne nastavenim tejto premennej prepnut vsetky vyhladavacie komponenty na pouzitie Lucene, nie je potrebne upravovat JSP komponenty");

		setString("pdfBaseUrl", "NULL", MOD_PDF,
				"Base URL pre nastavenie generovania PDF, hodnota NULL znamena, ze sa subory (obrazky) pokusi nacitat priamo zo suborov, hodnota LOOPBACK pouzije ziskanu loopback hodnotu a priamo zadane URL pouzije dane URL ako base URL pre stiahnutie obrazkov");
		setString("pdfAuthorName", "WebJET Content Management - www.interway.sk", MOD_PDF,
				"Hodnota pola Author pre generovane PDF");

		setString("stripes.LocalePicker.Locales", "sk_SK:UTF-8", MOD_LOCALIZATION,
				"Locale pouzite pre Stripes, nastavuje konfiguraciu LocalePicker.Locales, ak bude hodnota prazdna, pouzije sa systemovy DefaultLocale");
		setBoolean("perexGroupIncludeId", true, MOD_EDITOR,
				"Ak je nastavene na true bude sa v zozname perex skupin zobrazovat aj ID danej skuipny");
		setBoolean("checkFormValidateOnInit", false, MOD_FORMMAIL,
				"Nastavenie validacie formularu pri jeho inicializacii, pri nastaveni na false sa pri zobrazeni nevaliduje cely formular, pri nastaveni na true sa validuje (tak to bolo aj doteraz)");

		setString("newsComponentsDirs", "", mods(MOD_EDITOR, MOD_NEWS),
				"Zoznam URL adries adresarov, v ktorych su custom news komponenty pre ich zobrazenie v dialogu pre vlozenie news komponenty. Automaticky sa hladaju v /components/INSTALL_NAME/news/ ak su aj v inych adresaroch nastavte do tejto premennej ich zoznam oddeleny ciarkou.");
		setString("proxyHostsException", "", MOD_NETWORK, "Zoznam hostov oddelenych ciarkou alebo |, pre ktore sa HTTP/HTTPS proxy nepouzije. Podporuje * na zaciatku a konci vzoru (napr. *.firma.sk,127.*), nerozlisuje velkost pismen. Vyzaduje restart.");

		setBoolean("editorImageDialogCopyAltToTitle", false, MOD_EDITOR,
				"Ak je nastavene na true bude hodnota ALT atributu kopirovana do TITLE atributu obrazku");
		setBoolean("editorImageDialogAllowAllFiles", false, mods(MOD_EDITOR, MOD_ELFINDER),
				"Umožní v dialógu Vlastnosti obrázka zobraziť a nahrať aj PDF a ďalšie typy súborov. Pri nahrávaní platia bežné oprávnenia a obmedzenia.");
		setBoolean("editorNewDocDefaultAvailableChecked", true, MOD_EDITOR,
				"Ak je nastavene na false bude pri vytvarani novej stranky v editore odskrtnuta moznost zobrazovat");

		setString("xssProtectionStrictPostUrlExceptionSystem",
				"/components/blog/blog,/components/lms/ucitel,/components/gallery/send_card,/components/send_link/send_link,/components/magzilla/,/components/tips/tips_editor,/components/user/change_password,/components/wiki/save,%_autocomplete.jsp",
				MOD_XSS,
				"casti URL adries (ich zaciatky) pre ktore sa nepouzije xssProtectionStrict POST, jednotlive URL su oddelene ciarkou");
		setString("xssProtectionStrictPostUrlException", "", MOD_XSS,
				"casti URL adries (ich zaciatky) pre ktore sa nepouzije xssProtectionStrict POST, jednotlive URL su oddelene ciarkou");

		setBoolean("serverMonitoringEnablePerformance", false, mods(MOD_SYSTEM_MONITORING, MOD_PERFORMANCE),
				"ak je nastavene na true, spusta monitorovanie rychlosti SQL dotazov, web stranok a komponent");
		setBoolean("serverMonitoringEnableJPA", false, mods(MOD_SYSTEM_MONITORING, MOD_PERFORMANCE),
				"ak je nastavene na true, spusta monitorovanie rychlosti vykonavania SQL dotazov pre JPA, ma ale za nasledok zvysenie zataze na pamat servera");

		setString("cacheOnDocCahngeMode", "", MOD_PERFORMANCE,
				"Rezim aktualizacie cache po ulozeni web stranky, moznosti: prazdne/none=ziadna zmena, include=vymazanie vsetkych !INCLUDE cache, groupid=vymazanie cache kde sa zhoduje hodnota groupid s ID adresara stranky, all=vymazanie celej cache");

		setString("requestIsSecureHeaderName", "x-forwarded-proto", mods(MOD_SECURITY, MOD_NETWORK),
				"Meno HTTP hlavicky, ktora ak je nastavena povazuje sa request za zabezpeceny (https)");

		setString("editorTableDefaultWidth", "200", MOD_EDITOR,
				"Prednastavena sirka pre vytvorenie novej tabulky, ak je zadane cislo, je to v pixeloch, ak je zadane 100% je hodnota v percentach");
		setString("editorTableDefaultHeight", "", MOD_EDITOR,
				"Prednastavena vyska pre vytvorenie novej tabulky, prazdna hodnota znamena auto, cislo je zadane v pixeloch");
		setInt("editorTableDefaultColumns", 2, MOD_EDITOR, "Prednastaveny pocet stlpcov pre vytvorenie novej tabulky");
		setInt("editorTableDefaultRows", 3, MOD_EDITOR, "Prednastaveny pocet riadkov pre vytvorenie novej tabulky");

		setString("httpsRedirectToNonSSLNodeNames", "", mods(MOD_SECURITY, MOD_NETWORK, MOD_SYSTEM_CLUSTER),
				"Zoznam nodov clustra na ktorych bude vykonavany redirect zo zabezpecenej na nezabezpecenu verziu zobrazenia web stranky. Prazdna hodnota znamena, ze sa redirect nevykona nikdy, znak * znamena, ze sa vykona na vsetkych nodoch (alebo ak nie je cluster). Pre fungovanie musi byt zapnuty SSL rezim nastavenim httpsAvailable na true");

		setString("galleryVideoMode", "big", mods(MOD_GALLERY, MOD_VIDEO),
				"Nastavenie rezimu konverzie videa pre foto galeriu, mozne hodnoty: all=vygeneruje sa male aj velke video, big=vygeneruje sa len velke video, small=vygeneruje sa len male video");

		setString("thumbServletCacheDir", "/WEB-INF/imgcache/", MOD_THUMB,
				"Cesta k adresaru pre cache /thumb obrazkov, pre server s vysokym mnozstvom obrazkov odporucame presunut na ine miesto ako /WEB-INF/ kvoli rychlosti startu Tomcatu");

		setString("xRobotsTagValue", "noindex, nofollow", mods(MOD_WEBPAGES, MOD_SEO),
				"Hodnota hlavicky X-Robots-Tag pre adresare nasatavene v premennej xRobotsTagUrls");
		setString("xRobotsTagUrls", "/components/,NOT_SEARCHABLE_PAGE", mods(MOD_WEBPAGES, MOD_SEO),
				"Zoznam prefixov adresarov oddelenych ciarkou pre nastavenie hlavicky X-Robots-Tag, ak zoznam obsahuje hodnotu NOT_SEARCHABLE_PAGE nastavi sa hlavicka aj pre stranky, ktore maju vypnute vyhladavanie");

		setString("navbarDefaultType", "normal", mods(MOD_WEBPAGES, MOD_SEO),
				"Typ generovanej navigacnej listy, moze mat hodnoty normal pre standardny rezim, alebo RDF pre generovanie vo forme RDF, alebo schema.org pre generovanie vo forme schema.org");

		setInt("defaultVideoWidth", 854, MOD_VIDEO, "Prednastavena sirka videa");
		setInt("defaultVideoHeight", 480, MOD_VIDEO, "Prednastavena vyska videa");
		setInt("defaultVideoBitrate", 2048, MOD_VIDEO, "Prednastaveny bitrate videa");

		setBoolean("enableSessionSerializableCheck", true, MOD_SYSTEM_MONITORING,
				"Prepinac na zapnutie/vypnutie kontroly serializovatelnosti objektov v session, tato je obmedzena este aj na domenu iwcm.interway.sk");

		setBoolean("multiGroupKeepSortPriority", true, MOD_EDITOR,
				"Možnosť zachovať poradie zobrazovania stránok v multi-kategóriách (pre kliknuti na kontextove menu posunut vyssie / nizsie).");

		setBoolean("adminLogonMethodAllowNormalTry", true, mods(MOD_SYSTEM_ADMIN, MOD_SECURITY),
				"Ak je nastavene na true je mozne parametricky zapnut standardnu metodu pre prihlasenie namiesto customizovanej");

		setString("ntlmDefaultUserPhoto", "", MOD_NTLM, "URL adresa defaultneho obrazka");

		setBoolean("mp4StreamingDebugSlowdown", false, MOD_VIDEO,
				"Ak je nastavene na true je spomaleny streaming mp4 suborov pre testovanie");
		setInt("mp4StreamingBufferSize", 64000, MOD_VIDEO,
				"Velkost interneho buffera pre streaming mp4 suborov");

		setString("disableCookiesCookieName", "cc_cookie_decline", MOD_GDPR,
				"Hodnotou konstanty je nazov cookie premennej ktora ked ma hodnotu ako ma nastavena konfiguracna premenna disableCookiesCookieValue, tak nedovoli generovat nove cookies premenne ( Ak su generovane cez -> Tools.addCookie() )");
		setString("disableCookiesCookieValue", "cc_cookie_decline", MOD_GDPR,
				"Hodnota ktoru musi obsahovat cookie pre konfiguracnu premennu disableCookiesCookieName");

		setString("contextFilterAddPathReplaces", "", MOD_CONTEXT,
				"Zoznam nahrad URL adries pre ContextFilter.addContextPath vo formate stara_url|nova_url, kazdy zaznam na novom riadku, vyraz {CP} sa nahradza za ContextPath");
		setString("contextFilterRemovePathReplaces", "", MOD_CONTEXT,
				"Zoznam nahrad URL adries pre ContextFilter.removeContextPath vo formate stara_url|nova_url, kazdy zaznam na novom riadku, vyraz {CP} sa nahradza za ContextPath");

		setString("componentsDirectCallExceptionsSystem",
				"/components/_common/clk.jsp!,/components/_common/combine.jsp!,/components/_common/html_tags_support.jsp!"
						+ ",/components/_common/wysiwyg/empty.jsp!,/components/_common/wysiwyg/wysiwyg.jsp!"
						+ ",/components/_common/javascript/page_functions.js.jsp!"
						+ ",/components/_common/javascript/ajax_form_send.js.jsp!"
						+ ",/components/_common/javascript/password_strenght.js.jsp!"
						+ ",/components/banner/banner.jsp!,/components/basket/invoice_email.jsp!"
						+ ",/components/_common/upload/upload.jsp!"
						+ ",/components/forum/iframe.jsp!,/components/forum/new.jsp!,/components/forum/saveok.jsp!,/components/forum/new_file.jsp!"
						+ ",/components/basket/basket_ajax.jsp!"
						+ ",/components/form/catpcha_ajax.jsp!,/components/form/re_captcha_ajax.jsp!,/components/form/set_re_catpcha_ajax.jsp!"
						+ ",/components/gallery/ajax/getimagedata.jsp!"
						+ ",/components/gdpr/cookie_bar_ajax.jsp!,/components/gdpr/cookie_save_ajax.jsp!"
						+ ",/components/grideditor/phantom/phantom_sablona_ajax.jsp!"
						+ ",/components/inquiry/ajax_vote.jsp!"
						+ ",/components/news-calendar/news_calendar-ajax_utf-8.jsp!"
						+ ",/components/rating/ajax-star-rating.jsp!"
						+ ",/components/reservation/get_reservation_objects_ajax.jsp!,/components/reservation/reservation-ajax_utf-8.jsp!"
						+ ",/components/stat/stat_async_ajax.jsp!"
						+ ",/components/inquiry/voteResultsDiv.jsp!,/components/form/check_form_impl.jsp!"
						+ ",/components/forum/forum-open.jsp!,/components/forum/forum_mb_open.jsp!,/components/forum/forum_mb.jsp!"
						+ ",/components/send_link/send_link_form.jsp!"
						+ ",/components/reservation/addReservation.jsp!,/components/reservation/reservation_getimage.jsp!"
						+ ",/components/reservation/reservation_list.jsp!"
						+ ",/components/user/change_password.jsp!,/components/user/authorize.jsp!,/components/server_monitoring/monitor.jsp!"
						+ ",/components/basket/jscript.jsp!,/components/basket/addbasket_popup.jsp!"
						+ ",/components/messages/refresher-ac.jsp!,/components/iframe_blank.jsp!,/components/iframe_blank_transparent.jsp!"
						+ ",/components/user/fileforward.jsp!,/components/form/spamprotectiondisable.jsp!,/components/news/news-json.jsp!"
						+ ",/components/calendar/popcalendar.jsp!"
						+ ",/components/news-calendar/jscripts/date_locale.jsp!,/components/banner/click.jsp!"
						+ ",/components/gallery/photoswipe/photoswipe.jsp!",
				MOD_SECURITY, "Zoznam zaciatkov URL adries pre ktore je povolena vynimka priameho volania JSP komponenty");
		setString("componentsDirectCallExceptions", "", MOD_SECURITY,
				"Zoznam zaciatkov URL adries pre ktore je povolena vynimka priameho volania JSP komponenty");

		setString("serverMonitoringEnableIPs", "127.0.0.1,192.168.,10.,62.65.161.,85.248.107.,195.168.35.4,195.168.35.5,62.168.118.66,62.168.118.90,62.168.118.67,172.17.0.1",
				mods(MOD_SECURITY, MOD_SYSTEM_MONITORING),
				"IP adresy alebo prefixy oddelené čiarkou pre monitor.jsp a /admin/mem.jsp. Úplná IP adresa povoľuje iba presnú zhodu.");
		setString("serverDebugEnableIPs", "", mods(MOD_SECURITY, MOD_SYSTEM_MONITORING),
				"IP adresy alebo prefixy oddelené čiarkou pre URL parametre _writePerfStat, _disableCache, _logLevel, printTrace, gc a finalize. Prázdny zoznam vypne ladenie cez tieto parametre.");

		// cloud WebJET
		setString("cloudStaticFilesDir", "", MOD_SYSTEM_MULTIDOMAIN,
				"Hlavny adresar v ktorom su ukladane staticke subory jenodlitvych webov v cloude (musi koncit znakom /), mozne zadat hodnotu {FILE_ROOT}static-files/ pre umiestnenie do korenoveho-priecinka/static-files/");
		setBoolean("templatesUseDomainLocalSystemFolder", false, mods(MOD_EDITOR, MOD_TEMPLATES, MOD_SYSTEM_MULTIDOMAIN),
				"Ak je nastavene na true su hladane objekty pre sablonu v korenovom priecinku aktualnej domeny v pod adresari System");

		setBoolean("editorEscapeInvalidCharacters", false, MOD_EDITOR,
				"Pri ukladani stranky odstranuje nepovolene znaky napr. z kopirovania z PDF, pre titulok, obsah a perex.");

		setString("xUaCompatibleAdminValue", "IE=edge", MOD_SYSTEM_ADMIN,
				"Nastavenie HTTP hlavicky X-UA-Compatible pre MS IE pre admin cast");

		setBoolean("inlineEditingEnabled", false, MOD_EDITOR,
				"Ak je nastavene na true je povolena inline editacia stranok a komponent");
		setString("inlineEditingComponentsSystem",
				"/components/gallery/gallery.jsp,/components/news/news.jsp,/components/news/news-,/components/inquiry/inquiry,/components/site_browser/site_browser,/components/map/,/components/basket/",
				MOD_EDITOR, "Zoznam komponent pre ktore je povolena inline editacia vlastnosti");
		setString("inlineEditingComponents", "", MOD_EDITOR,
				"Zoznam custom komponent pre ktore je povolena inline editacia vlastnosti");
		setString("inlineEditingDisabledUrls", "", MOD_EDITOR,
				"Zoznam URL adries pre ktore sa nezobrazi cela inline editacia vratane tlacitok komponent, pouzije sa URL zacinajuce na dany vyraz, ak je potrebna presna zhoda pouzite na konci hodnoty znak ! (napr. pre uvodnu stranku zadajne /!)");
		setString("inlineEditingToolbarDisabledUrls", "", MOD_EDITOR,
				"Zoznam URL adries pre ktore sa nezobrazi page toolbar (budu sa ale zobrazovat toolbary komponent), pouzije sa URL zacinajuce na dany vyraz, ak je potrebna presna zhoda pouzite na konci hodnoty znak ! (napr. pre uvodnu stranku zadajne /!)");
		setBoolean("inlineEditingToolbarMoveTop", true, MOD_EDITOR,
				"Ak je nastavene na true presunie sa toolbar editacie web stranky do hornej casti okna");
		setString("inlineEditingToolbarSelectorPrepend", "body", MOD_EDITOR,
				"Element pred ktory je spravene prepend pre MoveTop");
		setBoolean("editorReplaceComponentsPlaceholdersWithPreview", false, MOD_EDITOR,
				"Ak je nastavene na true bude sa v editore nahradzat placeholder pre komponenty za realny nahlad");
		setBoolean("inlineEditingAllowDelete", true, MOD_EDITOR,
				"Nastavenie moznosti zobrazovania vymazania komponenty pri inline editacii, nastavenim na false sa vypne zobrazenie zmazania komponenty");

		// default parametre metadataCleaner
		setString("metadataCleanFiles", "pdf-gen", MOD_METADATA,
				"Zoznam typov suborov oddeleny ciarkou pre ktore sa budu cistit metadata, mozne hodnoty: pdf-gen=cistenie metadat generovanych PDF suborov");
		setString("metadataRemoverCommand", "", MOD_METADATA,
				"Ak je nastavene aktivuje sa odstranovanie metadat z uploadovanych suborov, alebo sa pouzije imageMagick na zmensenie velkosti - nastavte na /usr/bin/convert");
		setString("metadataRemoverParams", "{filePath}", MOD_METADATA,
				"Parametre metadata removera, pre zmensenie obrazka cez imageMagick nastavte na {filePath} -resize 1920x1080 {filePath}, alebo {filePath} -strip -quality 92 -interlace Plane -sampling-factor 4:2:0 {filePath} pre odstranenie metadat a znizenie velkosti suboru");
		setString("metadataRemoverExtensions", "jpg,jpeg,png,gif", MOD_METADATA,
				"Povolene pripony, z ktorych sa budu odstranovat metadata.");
		setLong("metadataRemoveMinFileSize", 0, MOD_METADATA,
				"Minimalna velkost suboru pre odstranovanie metadat, v bytech. Nastavte na pozadovanu hodnotu ak nechcete upravovat male subory/obrazky.");

		setBoolean("groupCreateBlankWebpageAfterCreate", true, MOD_EDITOR,
				"Ak je nastavene na true bude po vytvoreni noveho adresara automaticky vytvorena aj prazdna web stranka s rovnakym nazvom");

		setBoolean("fileDialogDoNotReadProps", false, mods(MOD_EDITOR, MOD_PERFORMANCE),
				"Urychlenie nacitania zoznamu obrazkov do dialogu pre editor - necitaju sa z disku udaje datum zmeny, velkost, rozmer obrazku. Funkcia sa zapne nastavenim na true.");

		// convert CMYK do RGB
		setBoolean("galleryConvertCmykToRgb", false, MOD_GALLERY,
				"Ak je nastavene na true tak sa zistuje, ci je fotka v CMYK a ak ano, konvertuje sa do RGB.");
		setString("galleryConvertCmykToRgbInputProfilePath", "", MOD_GALLERY,
				"Cesta (RealPath) k vstupnemu ICC profilu na disku.");
		setString("galleryConvertCmykToRgbOutputProfilePath", "", MOD_GALLERY,
				"Cesta (RealPath) k vystupnemu ICC profilu na disku.");

		setString("projectSpecificComponentExporterResolverClass", "", MOD_SYNC,
				"Project specific trieda pre exportovanie custom komponentov do xml v ramci sycnhronizacie WJ, musi implementovat Interface sk.iway.iwcm.sync.export.ComponentExporterResolver");

		setString("fileHistoryPath", FilePathTools.DEFAULT_FILE_HISTORY_DIR + "/", MOD_FILE_HISTORY,
				"Virtuálna cesta k histórii súborov. Pri nastavenom cloudStaticFilesDir a predvolenej ceste ukladá WebJET verzie súborov do externého adresára domény.");

		setString("bazarApproveNotificationEmail", "", MOD_BAZAR, "Email adresa notifikacie pre schvalenie inzeratu");

		setString("beforeFileIndexerEditorSaveMathod", "", MOD_FILE_INDEXING,
				"Metoda, ktora sa zavola po zaindexovani suboru");

		setBoolean("galleryUseFastLoading", false, mods(MOD_GALLERY, MOD_PERFORMANCE),
				"Ak je nastavene na true pouzije sa pre vypis galerie zjednoduseny test suborov, zryhchluje zobrazenie na sietovych file systemoch");

		setBoolean("captchaDictionaryEnabled", false, MOD_CAPTCHA, "Aktivacia slovnika pre captchu");
		setInt("captchaMinLength", 5, MOD_CAPTCHA, "Minimálna dĺžka Captcha reťazca");
		setInt("captchaMaxLength", 8, MOD_CAPTCHA, "Maximálna dĺžka Captcha reťazca");

		setString("changePasswordPageUrl", "/components/user/change_password.jsp", MOD_PASSWORD,
				"cesta k suboru (alebo stranke) na zmenu hesla");

		setString("customContextListeners", "com.github.pukkaone.jsp.EscapeXmlELResolverListener", mods(MOD_CONFIG),
				"Zoznam fully qualified names tried ktore sa maju dynamicky pridat do web.xml ako listenery.");

		setString("captchaFontColorRGB", "", MOD_CAPTCHA,
				"RGB hodnota farby pisma pre captchu, ak nieje nastavena, pouziva sa default random color, ocakava 3 ciarkou oddelene cisla 0-255");
		setString("captchaBackgroundColorRGB", "", MOD_CAPTCHA,
				"RGB hodnota pozadia pre captchu, ak nieje nastavena, pouziva sa default FunkyBackgroundGenerator, ocakava 3 ciarkou oddelene cisla 0-255");

		setString("editorInvalidCharactersInDecFormat", "", MOD_EDITOR,
				"Doplnok ku editorEscapeInvalidCharacters, kde je mozne zadat konkretne znaky v decimal formate oddelene ciarkou, ktore sa budu odstranovat.");

		setInt("editorImageWidthSizeCheck", 800, MOD_EDITOR,
				"Sirka obrazka pre ktoru sa zobrazi hlasenie o moznosti jeho zmensenia pri vkladani do stranky");
		setInt("editorImageHeightSizeCheck", 500, MOD_EDITOR,
				"Vyska obrazka pre ktoru sa zobrazi hlasenie o moznosti jeho zmensenia pri vkladani do stranky");

		setBoolean("editorDisableHistory", false, MOD_EDITOR,
				"Po nastaveni na true vypne zapisovanie stranok do documents_history tabulky pri pre-ulozeni");

		setBoolean("nginxProxyMode", false, mods(MOD_NETWORK, MOD_PERFORMANCE),
				"Po nastaveni na true zapne rezim WebJETu s vyuzitim nginx proxy modu, generuje cookie nc (no cache) s hodnotou 1 akonahle je prihlaseny pouzivatel alebo je nestandardny forceBrowserDetector");

		setBoolean("fbrowserShowOnlyWritableFolders", false, mods(MOD_SECURITY, MOD_ELFINDER),
				"Po nastaveni na true sa budu v zalozke subory zobrazovat len adresare na ktore ma pouzivatel nastavene prava");

		setString("captchaMode", "nonlinear", MOD_CAPTCHA,
				"Rezim generovania captcha obrazku, mozne hodnoty random, line, double, doubleRandom, decorated, baffle, nonlinear");
		setString("captchaBackgroundMode", "funky", MOD_CAPTCHA,
				"Rezim pozadia captcha obrazku, mozne hodnoty funky, multishape, elipse");
		setInt("captchaWaveSize", 40, MOD_CAPTCHA, "Dlzka vlny pre generovanie captcha");

		setBoolean("formLoginProtect", true, MOD_SECURITY,
				"Po nastaveni na true zrusi moznost zapamatania mena a hesla na prihlasovacich formularoch, zapne zobrazenie jednoduchyc chybovych hlaseni pri zlom mene / hesle, vypne zobrazenie emailu na ktory sa posle zabudnute heslo");

		setString("xFrameOptions", "SAMEORIGIN", MOD_SECURITY_HEADERS,
				"Hodnota hlavicky X-Frame-Options pre ochranu pred CSRF utokom");

		setBoolean("auditDontLogUsrlogon", false, MOD_AUDIT,
				"Po nastaveni na true sa nebude auditovat bezne prihlasenie pouzivatela, vhodne na vysoko zatazeny intranet kde to zbytocne zahlcuje audit");

		setInt("welcomeDataCacheMinutes", 60, mods(MOD_SYSTEM_ADMIN, MOD_PERFORMANCE), "pocet minut ulozenia dat do cache");
		setInt("welcomeDataBackTime", 7 * 24 * 60, mods(MOD_SYSTEM_ADMIN, MOD_PERFORMANCE), "pocet minut za ktore sa budu data z DB vyberat");
		setInt("welcomeWallDocId", 9800900, mods(MOD_SYSTEM_ADMIN, MOD_PERFORMANCE), "fiktivne docid pre nastenku WJ8");
		setInt("welcomeDataSize", 10, mods(MOD_SYSTEM_ADMIN, MOD_PERFORMANCE), "pocet poloziek na uvitacej stranke");
		setInt("welcomeDataSizeAudit", 20, mods(MOD_SYSTEM_ADMIN, MOD_PERFORMANCE), "pocet poloziek na uvitacej stranke v audite");
		setInt("welcomeDataProjectId", 0, mods(MOD_SYSTEM_ADMIN, MOD_PERFORMANCE), "project id na welcome stranke");
		setString("welcomeDataUrlTicket", "https://helpdesk.interway.sk/components/magzilla/tickets_ajax.jsp");

		setInt("galleryCacheResultMinutes", 0, mods(MOD_PERFORMANCE, MOD_GALLERY),
				"Pocet minut pocas ktorych sa cachuje zoznam obrazkov v galerii, zmena sa detekuje podla zmeny datumu adresara (dostupne len na OS Linux)");

		setBoolean("uploadSimulateSlowSpeed", false, mods(MOD_UPLOAD, MOD_PERFORMANCE),
				"Ak sa nastavi na true spomali sa upload pre jeho simulaciu");
		setString("showDocActionAllowedDocids", "*", mods(MOD_SECURITY, MOD_WEBPAGES),
				" Nastavene na \"*\" nerobi ziadnu akciu, nastavene na \" \" (medzeru) blokuje vsetky volania showdoc.do a nastavne na cisla (docId) oddelene ciarkami, povoluje iba konkretne docId ");
		setString("doShowdocActionAllowedPaths", "/usrlogon.do", MOD_SECURITY,
				"Comma-separated local .do action paths allowed through the doShowdocAction parameter.");
		setString("formMailAllowedForwardPaths", "", mods(MOD_FORMMAIL, MOD_SECURITY),
				"Additional local paths for internal form forwards, comma-separated without query strings.");
		setString("proxyAllowedForwardPaths", "/components/search/ajax.jsp", MOD_SECURITY,
				"Comma-separated component JSP paths allowed for wjforward before custom page resolution.");

		setString("amazonEmailServiceHost", "", mods(MOD_SYSTEM_EMAIL),
				"V pripade ze je zapnute posielanie dmailu cez Amazon SES tak sa tymto specifikuje konkretny region pre odosielanie, inak sa region urcuje dynamicky");

		setString("xXssProtection", "1; mode=block", MOD_SECURITY_HEADERS,
				"Hodnota hlavicky X-XSS-Protection pre ochranu pred XSS utokom");
		setString("serverName", "unknown", MOD_SECURITY_HEADERS, "Hodnota hlavicky Server v HTTP odpovediach");
		setString("strictTransportSecurity", "max-age=31536000", MOD_SECURITY_HEADERS,
				"Hodnota hlavicky Strict-Transport-Security v HTTP odpovediach, odporucame nastavit na hodnotu: max-age=31536000; includeSubDomains");
		setString("xContentTypeOptions", "nosniff", MOD_SECURITY_HEADERS,
				"Hodnota hlavicky X-Content-Type-Options pre nastavenie urcovania typov suborov podla obsahu (ignorovanie pripony)");

		setBoolean("formAllowOnlyExistingFormsOnPublicNode", true, mods(MOD_SECURITY, MOD_FORMMAIL, MOD_SYSTEM_CLUSTER),
				"Povolenie odoslania len existujucich formularov na public nodoch clustra");

		setInt("dmailMaxRetryCount", 5, MOD_DMAIL,
				"Maximalny pocet pokusov odoslania emailu pre hromadny email pri chybe odoslania");
		setInt("dmailSleepTimeAfterException", 20000, MOD_DMAIL,
				"Pocet milisekund zastavenia odosielania emailov pri chybe odoslania");
		setInt("smtpConnectionTimeoutMillis", 30 * 1000, MOD_SYSTEM_EMAIL,
				"Pocet milisekund pre timeout cakania na vytvorenie SMTP spojenia");

		setInt("fileIndexerMaxFileSize", 8 * 1024 * 1024, MOD_FILE_INDEXING,
				"Maximalna velkost suboru ktory sa bude indexovat");

		setString("basketInvoiceSenderName", "", MOD_BASKET,
				"Ak je nastavene pouzije sa ako meno odosielatela objednavky, ak je prazdne pouzije sa podla mena servera");

		setBoolean("pixabayEnabled", true, MOD_GALLERY,
				"Povolenie založky fotobanka v dialogu vloženia obrázku do CKEditora. Musí byť nastavená konštanta pixabayApiKey");
		setString("pixabayApiKey", "2181892-fb57b175b61866ccf90884a0c", MOD_GALLERY, "Api kľúč pre fotobanku pixabay.");
		setString("pixabayDefaultWidth", "1280", MOD_GALLERY,
				"Základná šírka obrázku pri vložení obrazku z fotobanky pixabay.");

		// WebJET 8 konfiguracia
		setString("elfinderLibraryFolders", "/images,/images/gallery,/images/video,/files", MOD_ELFINDER,
				"Zoznam adresarov, ktore sa zobrazia v suboroch v Kniznici");
		setBoolean("ckeditor_styleComboEnabled", true, MOD_EDITOR,
				"Enable the searchable style picker. Disable to use the legacy Styles combo.");
		setString("ckeditor_toolbar",
				"{ name: 'clipboard', items: ['Paste', '|', 'Cut', 'Copy', ';' , 'PasteText', 'PasteFromWord']},\n" +
						"\t\t\t\t{ name: 'fontAndStyle', items: ['Styles', 'RemoveFormat', ';', 'Bold', 'Italic', 'Underline', 'Strike', 'Subscript', 'Superscript', 'TextColor', 'BGColor']},\n"
						+
						"\t\t\t\t{ name: 'paragraphAndAlign', items: ['BulletedList', 'NumberedList', 'Outdent', 'Indent', '-', 'ShowBlocks', ';', 'JustifyLeft', 'JustifyCenter', 'JustifyRight', 'JustifyBlock', '-', 'Table']},\n"
						+
						"\t\t\t\t{ name: 'insert', items: ['Image', '|', 'Unlink', 'SpecialChar', ';', 'Link', 'WJForms', '|', 'Components', '|', 'Htmlbox']},\n"
						+
						"\t\t\t\t{ name: 'tools', items: ['Undo', 'Redo', ';', 'Find', 'Replace']}",
				MOD_EDITOR, "Konfiguracia poloziek ckeditor toolbaru");

		// WebJET 8 appka
		setString("mobileAppPerexImage", "/images/mobileAppPerex/");
		setInt("mobileAppDefaultGroup", 1);
		setString("mobileAppGalleryImage", "/images/mobileApp/");

		setInt("systemPagesIdsStart", 99999990);
		setInt("systemPagesIdsEnd", 99999999);

		setInt("systemPagesNotApprovedDocs", getInt("systemPagesIdsStart") + 6);
		setInt("systemPagesRecentPages", getInt("systemPagesIdsStart") + 7);
		setInt("systemPagesMyPages", getInt("systemPagesIdsStart") + 8);
		setInt("systemPagesDocsToApprove", getInt("systemPagesIdsStart") + 9);

		setString("whiteListedUA", "chrome, firefox, msie");

		setInt("editorUploadActualPageMaxDeep", 4, mods(MOD_EDITOR, MOD_UPLOAD),
				"Maximálna hĺbka štruktúry pre upload obrázkov a súborov v editore.");

		// import, export suborov
		setString("doNotExport", "/images?/files?/jscripts?/templates", MOD_SYNC,
				"Zoznam ciest, ktoré sa nemajú zahrnúť do synchronizačného exportu");
		setString("exportStandardDirs",
				"/components/INSTALL_NAME?/WEB-INF/classes/sk/iway/INSTALL_NAME?/WEB-INF/sql/autoupdate-INSTALL_NAME.xml?/WEB-INF/classes/text-INSTALL_NAME.properties",
				MOD_SYNC, "Zoznam štandardných ciest zahrnutých do synchronizačného exportu");

		// ABTesting
		setBoolean("ABTesting", false, MOD_ABTEST, "Po nastaveni na true sa aktivuje AB testovanie web stranok");
		setString("ABTestingRatio", "50:50", MOD_ABTEST, "Pomer pri generovani stranok medzi verziou A a B");
		setString("ABTestingName", "abtestvariant", MOD_ABTEST,
				"Nazov, ktory sa pridava do URL adresy B verzie stranky na jej odlisenie - pouziva sa aj na dohladanie B verzie stranky");
		setString("ABTestingCookieName", "wjabtesting", MOD_ABTEST,
				"Meno cookie pouzitej pre zapamatanie si verzie testu pri split testoch - ak sa rozhodne pre B variantu, zapamata sa v cookie s tymto nazvom a podla toho sa dalej budu poskytovat B verzie stranok");
		setInt("ABTestingCookieDays", 30, MOD_ABTEST,
				"Pocet dni zapamatania si zvolenej verzie pri AB testovani - cas exspiracie cookie");

		//setInt("logonBlockedDelaySecondsMax", 5 * 60, MOD_SECURITY,
		//		"maximalne mozne zablokovanie prihlasenia pri opakovanych neuspesnych pokusoch o prihlasenie");
		//nahradene logonBlockedAfterUnsuccessCount setInt("errLogonMaxCount", 5, MOD_SECURITY,
		//		"maximalny pocet nespravnych prihlaseni, po dosiahnuti tohto poctu sa zacne predlzovat cas do dalsieho mozneho prihlasenia, ak je nastavene na 0 tak sa cas vobec nepredlzuje");

		setBoolean("reCaptchaEnabled", false, MOD_CAPTCHA,
				"nastavenim na true, prepne defaultnu WJ captchu na reCaptchu");
		setString("captchaType", "internal", MOD_CAPTCHA, "Typ captchy: internal / reCaptcha / reCaptchaV3 / invisible alebo none pre vypnutie captchy");
		setBoolean("captchaLoadAfterFocus", true, MOD_CAPTCHA,
				"Nacitavanie JS pre captchu az po kliknuti do pola formularu");

		setBoolean("multiDomainUseAliasAsInstallName", false, MOD_SYSTEM_MULTIDOMAIN,
				"Nastavenim na true sa pre MultiDomain bude pouzivat hodnota z konfiguracnej premennej multiDomainAlias:domena=alias ako hodnota installName pre HTTP requesty");
		setString("fbrowserAlwaysShowFolders", "", MOD_ELFINDER,
				"V premennej je mozne nastavit adresare oddelene znakom noveho riadka ktore sa budu zobrazovat na citanie vzdy aj pri nastavenej premennej fbrowserShowOnlyWritableFolders na true");

		setBoolean("imageAlwaysCreateGalleryBean", false, MOD_GALLERY,
				"Ak je zapnute na true bude sa zaznam v gallery DB tabulke vytvarat aj pre obrazky mimo foto galerie");

		setString("thumbWriteServer", "", MOD_THUMB,
				"Pre cluster na ktorom je mozny zapis len na jednom node urcuje http adresu tohto nodu na ktory sa da pripojit z public nodov a obrazok vygenerovat");
		setString("thumbWriteNodeName", "", MOD_THUMB,
				"Pre cluster na ktorom je mozny zapis len na jednom node urcuje meno tohto nodu na ktory sa da pripojit z public nodov a obrazok vygenerovat");

		setBoolean("editorGroupReplaceNumberWithDashInUrl", false, MOD_EDITOR,
				"Ak je nastavene na true bude sa pre adresare ktorych nazov je cislo nahradzat ich URL za znak - co sposobi, ze sa nebudu do URL stranok generovat");
		setBoolean("qaCheckedPublishOnWeb", false, MOD_QA,
				"Ak je true, tak sa v module Otazky a odpovede pri novom/editovanom zazname defaultne zaskrtne 'Zobrazovať na web stránke'");

		setBoolean("galleryUploadDirVirtualPath", false, MOD_GALLERY,
				"ak je nastavene na true pouzije sa URL adresa web stranky ako adresar pre upload suborov (normalne sa pouziva len struktura adresarov)");

		setBoolean("showOnlyActualPublishedDoc", false, MOD_WEBPAGES,
				"Ak je true, zobrazi beznemu pouzivatelovi stranku platnu na zaklade datumov publikovania od-do");
		setBoolean("editorShowTitleLettersCount", false, MOD_EDITOR,
				"Po nastaveni na true bude v editore za titulkom zobrazovat pocet znakov titulku");
		setString("adminAfterLogonRedirect", "", MOD_SYSTEM_ADMIN,
				"Moznost zadania presmerovacej URL po prihlaseni sa do adminu napr. rovno na WEB Stranky");

		setString("symlinkTranslate", "", MOD_FILES,
				"Preklad symlinkovanych adresarov nazad na standardne cesty akoby boli priamo realne v adresari, format rovnaky ako natUrlTranslate");
		setBoolean("perexGroupsFastLoad", false, mods(MOD_EDITOR, MOD_PERFORMANCE),
				"Ak je nastavene na true nebudu sa pri zmene clanku v editore reloadovat perex skupiny, ma zmysel nastavit na true na weboch kde je radovo 1000 perex skupin a vsetky su dostupne vsade");

		setString("elfinderRedirectFolders", "/images,/files", MOD_ELFINDER,
				"Pri premenovani/vystrihnuti sa pri zadanych adresaroch a ich podadresaroch budu vytvarat presmerovania na subory");
		setBoolean("elfinderUseFastLoading", false, mods(MOD_ELFINDER, MOD_PERFORMANCE),
				"Ak je true nebude elfinder ziskavat last modified, size a nebude sa kontrolovat, ci priecinky maju podpriecinky(bude sa predpokladat, ze ano)");

		setString("contentSecurityPolicy", "", MOD_SECURITY_HEADERS,
				"Obmedzenie ako stránka ma stranka nacitavat rôzne zdroje, ak mate httpS certifikat odporucame nastavit na hodnotu: default-src 'self'; script-src 'self' {nonce} https: 'strict-dynamic'; style-src 'self' https: 'unsafe-inline'; img-src 'self' https: data:; font-src 'self' https: data:; connect-src 'self' https:; frame-src 'self' www.youtube.com docs.google.com; media-src https:; object-src 'none'; frame-ancestors 'self'; base-uri 'self'; form-action 'self';");
		setString("contentSecurityPolicySvg", "default-src 'self' 'unsafe-inline'", MOD_SECURITY_HEADERS,
				"Obmedzenie pre SVG obrazky, ktore mozu obsahovat vlozeny javascript kod, odporucame nastavit na hodnotu: default-src 'self' 'unsafe-inline'");
		setString("refererPolicy", "strict-origin-when-cross-origin", MOD_SECURITY_HEADERS,
				"Nastavenie HTTP hlavicky Referrer-Policy, odporucame nastavit na hodnotu same-origin");

		setBoolean("constantsAliasSearch", false, MOD_SYSTEM_MULTIDOMAIN,
				"Ak je true, vsetky nazvy konstant sa budu menit na domena-nazovKonstanty (pouzitelne napr. pri multiwebe). Prejavy sa az po restarte wj.");

		setString("editorMagiclineElements",
				"table: 1, hr: 1, div: 1, ul: 1, ol: 1, dl: 1, form: 1, blockquote: 1, iframe: 1, p: 1, img: 1, h1: 1, h2: 1, h3: 1, h4: 1, h5: 1, h6: 1, header: 1, section: 1, pre: 1, hr: 1, address: 1, article: 1, aside: 1, footer: 1, nav: 1",
				MOD_EDITOR, "Zoznam elementov pre ktore sa zobrazuje magicline v editore");

		setBoolean("usersBigList", false, mods(MOD_USER, MOD_PERFORMANCE),
				"Pre instalacie kde je vysoky pocet pouzivatelov nastavenim na true budu pouzivatelia zobrazeny starsim sposobom so serverovym strankovanim");

		setBoolean("userPermsActualPageAutomatic", true, mods(MOD_USER, MOD_SECURITY),
				"Po prihlaseni sa automaticky pridaju do prav na subory prava podla povolenych adresarov vo web strankach");

		setString("wundergroundWeatherApiKey", "", MOD_APP_WEATHER, "Api kluc k Wunderground napr. 9f95eb106c4734fe");

		setBoolean("templatesShowUsage", true, mods(MOD_TEMPLATES, MOD_PERFORMANCE),
				"Ak je nastavene na true zobrazuje v zozname sablon pocet pouziti danej sablony");

		setInt("logonLoginBlockedDelay", 60, MOD_SECURITY,
				"Cas v sekundach, pocas ktorych nebude mozne znova sa prihlasit po zadani zleho hesla a 'logonBlockedAfterUnsuccessCount' poctu neuspesnych prihlaseni z daneho loginu");
		setInt("logonBlockedAfterUnsuccessCount", 5, MOD_SECURITY,
				"Pocet neuspesnych prihlaseni po ktorych sa aplikuje delay 'logonBlockedDelayAfterUnsuccessCount' ");

		setString("adminLoaderBannedUrls",
				"/admin/FCKeditor/editor_set_user.jsp|/admin/refresher.jsp|/components/media/get_media.jsp", MOD_SYSTEM_ADMIN,
				"Zoznam URL pre ktore sa nebude zobrazovat loader pri ajax dotazoch");

		setString("googleMapsApiKey", "", MOD_MAP, "Možnosť globálneho nastavenia API kľúču pre Google mapy");
		setString("canBeShownForUserAgent", "", MOD_WEBPAGES,
				"Výnimka pre konštantu showOnlyActualPublishedDoc na hlavičku User-Agent obsahujúcu reťazce v tejto premennej oddelenej , alebo |, napr. facebookexternalhit,Facebot");

		setBoolean("basketDiscountEnabled", false, MOD_BASKET,
				"Ak je nastavené na true (defaultne je false) tak z field_e user profilu zoberie zlavu v percentach na vsetky polozky");
		setInt("basketVatPercentage", 0, MOD_BASKET,
				"Nastavuje sa v percentach. Zvolene percento sa priratava ku sume.(Sluzi na nastavenie DPH)");

		setString("pageFunctionsInclude", "", MOD_WEBPAGES,
				"Zoznam js suborov vlozenych do page_functions.js.jsp, oddelene znakom |");

		setString("downloadUrlUserAgent",
				"Mozilla/5.0 (Macintosh; Intel Mac OS X 10.13; rv:65.0) Gecko/20100101 Firefox/65.0 (+http://webjetcms.sk)",
				MOD_NETWORK,
				"Nastaví hodnotu User-Agent pri sťahovaní cez Tools.downloadUrl, ak je hodnota prázdna, nenastaví atribút vôbec.");

		setBoolean("bootstrapEnabled", true, MOD_EDITOR,
				"Nastavenie dostupnosti bootstrap v sablonach, pouzivaju sa potom ine CSS triedy pre zarovnanie textov atd");
		setString("problemReportEmail", "info@webjet.eu", MOD_EDITOR,
				"Email adresa pre nahlasenie problemu z inline editacie");
		setBoolean("alwaysStoreUploadedFileToRequest", false, MOD_UPLOAD,
				"Ak je true, po uloade vzdy ulozi uploadovane subory do requestu, do atributu 'MultipartWrapper.files' => sk.iway.iwcm.system.stripes.MultipartWrapper.build(HttpServletRequest, File, long)");

		setInt("uploadProtectionInterval", 900, MOD_UPLOAD,
				"Cas ktory sa caka po kazdom uploade aby nenastalo Too Many Connections");

		setString("restAllowedIpAddresses", "", MOD_SECURITY,
				"Spoločný zoznam IP adries alebo prefixov oddelených čiarkou pre verejné REST služby. Prázdny zoznam nepovoľuje žiadnu adresu. Konkrétnu službu povoľte vo vlastnej premennej, napríklad restAllowedIpAddresses-DocRestController.");

		setBoolean("SpringRequiresSecure", false, MOD_SECURITY,
				"Ak je nastavene na true, vyzaduje httpS pripojenie pre Spring volania");

		setString("appstorePromo", "cmp_news,menuGallery,menuBanner,cmp_video", MOD_EDITOR, "zoznam klucov promo aplikacii v appstore");

		setBoolean("elfinderMetadataEnabled", false, mods(MOD_SECURITY, MOD_ELFINDER),
				"Ak je nastavene na true, tak sa povoli metadata plugin pre elfinder (nastavenie opravneni na subory)");
		setBoolean("elfinderMetadataAutopopup", false, mods(MOD_SECURITY, MOD_ELFINDER),
				"Ak je nastavene na true, tak sa automaticky po uploade suboru zobrazi dialog metadát");

		setString("uploadFileActionReflectionLoader", "", MOD_UPLOAD,
				"Po uploade sa zavolaju nastavene triedy oddelene zankom | (sk.iway.vubintra.upload.UploadFile.checkFileClass|sk.iway.vubintra.upload.UploadFile2.checkFileClass). Metode sa poslu parametre - HttpServletRequest requsest, Identity user, String fileUrl");

		setString("logInstallName", "", MOD_AUDIT,
				"Meno instalacie ktore sa zobrazi v logu, pouziva sa ked na jednom tomcate mame viac hostov s rovnakym install name");

		setString("wjImageViewer", "photoswipe", MOD_GALLERY,
				"Konfiguracia typu zobrazenia nahladu obrazku vlozeneho do stranky, moze byt wjimageviewer alebo photoswipe");

		setInt("redirectRegExpCacheMinutes", 60 * 24, mods(MOD_REDIRECTS, MOD_PERFORMANCE),
				"Pocet minut pre drzanie cache pri presmerovani regularnych vyrazov");

		setBoolean("fileArchivCanEdit", true, MOD_FILE_ARCHIV,
				"Ak je false nie je mozne vkladat subory (napr. ked je update)");
		setString("fileArchivAllowExt", ".pdf,.xlsx,.xls,.doc,.docx,.asc,.xml,.csv", MOD_FILE_ARCHIV,
				"Pripony súborov, ktoré file archiv nahrať");
		setInt("fileArchivCacheTime", 120, mods(MOD_FILE_ARCHIV, MOD_PERFORMANCE), "Cache v minutach pre vypis suborov na frontende");
		setBoolean("fileArchiv-delete-cache-public-node", true, MOD_FILE_ARCHIV, "Ak je true maze aj public nody");
		setString("fileArchivFromMail", "", MOD_FILE_ARCHIV,
				"Emailova adresa z ktorej chodia notifikacie, napr o nahrati suboru v urcity cas");
		setString("fileArchivDefaultDirPath", "files/archiv/", MOD_FILE_ARCHIV,
				"Priecinok do ktoreho sa defualtne nahravaju subory z archivu. Default : files/archiv/");
		setString("fileArchivInsertLaterDirPath", "files/archiv_insert_later/", MOD_FILE_ARCHIV,
				"Priecinok do ktoreho sa defualtne nahravaju subory pre nahratie neskor. Default : files/archiv_insert_later/");

		setString("inlineEditableObjects", "", MOD_EDITOR,
				"Zoznam objektov ktore je mozne inline editovat (okrem doc_data), napr. doc_header,doc_footer,doc_right_menu");

		setString("ckeditor_toolbar-standalone",
				"{ name: 'clipboard', items: ['Paste', '|', 'Cut', 'Copy', ';' , 'PasteText', 'PasteFromWord']},\n" +
						"\t\t\t\t{ name: 'fontAndStyle', items: ['Styles', 'RemoveFormat', ';', 'Bold', 'Italic', 'Underline', 'Strike', 'Subscript', 'Superscript', 'TextColor', 'BGColor']},\n"
						+
						"\t\t\t\t{ name: 'paragraphAndAlign', items: ['BulletedList', 'NumberedList', 'Outdent', 'Indent', '-', 'ShowBlocks', ';', 'JustifyLeft', 'JustifyCenter', 'JustifyRight', 'JustifyBlock', '-', 'Table']},\n"
						+
						"\t\t\t\t{ name: 'insert', items: ['Image', '|', 'Unlink', 'SpecialChar', ';', 'Link', 'WJForms']},\n"
						+
						"\t\t\t\t{ name: 'tools', items: ['Undo', 'Redo', ';', 'Find', 'Replace']}",
				MOD_EDITOR, "Konfiguracia poloziek ckeditor toolbaru pre standalone verziu");

		setInt("metadataWaitTime", 0, mods(MOD_METADATA),
				"Pocet milisekund cakania pred vykonanim cistenia metadat, potrebne na GFS kvoli moznemu konfliktu v subore, kedze sa modifikuje existujuci subor po uploade");

		setBoolean("enableStaticFilesExternalDir", false, MOD_SYSTEM_MULTIDOMAIN,
				"Zapnutie pouzivania externeho adresara pre /images, /files a /WEB-INF/imgcache/ adresare, cesta k externemu adresaru sa nastavuje v premennej cloudStaticFilesDir, standardne sa pre domenu vytvori v tomto adresari podadresar podla mena domeny");
		setString("fulltextDataAscMethod", "", mods(MOD_EDITOR, MOD_SEARCH),
				"Pridanie custom dat do fulltext indexu vid: EditorDB.getDataAsc()");
		setInt("webpagesTreePagesMaxSize", 10, MOD_EDITOR,
				"Maximalny pocet stranok v menu, ostatne sa zbalia pod tlacidlo");

		setBoolean("enableAdminInWebLogon", false, MOD_SECURITY,
				"Povolenie nastavenie admin atributu pri prihlaseni na webe (user sa potom prihlasi ako keby do admin casti), pouzivane v intranete pre pristup k blogom a inline editacii");

		setBoolean("multigroupRedirectDefault", false, mods(MOD_EDITOR, MOD_REDIRECTS),
				"Ak je true, tak sa pri pridani dalsieho adresara v editore stranky, vzdy zaskrtne 'Presmerovať ďalšie adresáre'");

		setBoolean("templatesUseRecursiveSystemFolder", false, mods(MOD_EDITOR, MOD_TEMPLATES),
				"Ak je nastavene na true su hladane objekty pre sablonu vo vsetkych podadresaroch od root adresara ku aktualnemu adresaru.");
		setInt("allSystemFoldersCacheMinutes", 5, mods(MOD_TEMPLATES, MOD_PERFORMANCE),
				"Pocet minut pre drzanie cache vsetkych systemovych adresarov vid. templatesUseRecursiveSystemFolder");

		setString("basicNtlmLogonAttrs",
				"mail,title,givenName,sn,streetAddress,l,postalCode,co,company,telephoneNumber,mobile,description,memberOf,distinguishedName,thumbnailPhoto",
				MOD_NTLM,
				"Zoznam atributov ktore sa maju citat z LDAP servera pri prihlasovani, ak je prazdne overi sa len prihlasenie a pouzivatel sa neaktualizuje");
		setString("ldapProviderUrl", "", MOD_NTLM,
				"URL adresa LDAP providera pre prihlasovanie cez LDAP - sk.iway.iwcm.system.ntlm.BasicLdapLogon.logon, hodnota v tvare ldap://ldap.local:389/DC=firma,DC=com??base");
		setString("ldapFilter", "(&(objectClass=Person) (&(sAMAccountName=!USERNAME!)))", MOD_NTLM,
				"prihlasovaci filter pre LDAP prihlasovanie s ktorym sa vykona vyhladanie konta");
		setString("ldapUsername", "", MOD_NTLM, "Prihlasovacie meno technickeho pouzivatela pre LDAP overovanie");
		setString("ldapPassword", "", MOD_NTLM, "Prihlasovacie heslo technickeho pouzivatela pre LDAP overovanie");
		setString("ldapDomainAppend", "", MOD_NTLM,
				"Ak je potrebne prihlasovanie s celou domenou tu je mozne zadat jej doplnenie k zadanemu loginu");

		setString("domainIdFixedUrls",
				"/admin/saveuser,/admin/edituser,/admin/authorize,/reguser,/changeuser,/admin/authorize,/admin/listusers,/admin/logon,/components/user/change_password.jsp,/admin/saveevent,/sk/iway/iwcm/components/welcome/WallAjax.action,/thumb/images/gallery/user/,/images/gallery/user/,/admin/ajax_users.jsp",
				MOD_SYSTEM_MULTIDOMAIN,
				"Zoznam URL adries, pre ktore sa ulozi domain_id=1, aby zaznamy boli dostupne zo vsetkych domen portalu napr. pouzivatelia, nastenka.");

		setBoolean("galleryWatermarkApplyOnUpload", false, MOD_GALLERY,
				"Sluzi na automaticke aplikovanie vodotlace pri upload obrazkov do galerie.");
		setString("galleryWatermarkApplyOnUploadDir", "/templates/{INSTALL_NAME}/assets/watermark/", MOD_GALLERY,
				"Adresar kde su umiestnene obrazky pre automaticku vodotlac pri uploade. Nazov default obrazku musi byt default.png, pri multidomain je moznost mat pre kazdu domenu iny, v tvare domena.png (napr. www.interway.sk.png)");

		setString("searchClasses",
				"sk.iway.iwcm.search.DocDetailsSearch, sk.iway.iwcm.search.AplicationSearch, sk.iway.iwcm.search.PropertiesSearch, sk.iway.iwcm.search.FileSearch",
				MOD_SEARCH, "Kategorie pre vyhladavenie vo Webjete, zobrazia sa v admin/skins/webjet6/searchall.jsp");

		setString("adminUsersAllowNormalLogon", "", mods(MOD_NTLM, MOD_SYSTEM_ADMIN),
				"Zoznam loginov s ktorymi sa viem prihlasit aj priamo do WebJETu - obchadzam LDAP autorizaciu");

		setInt("monitoringPreheatTime", 0, mods(MOD_SYSTEM_MONITORING, MOD_PERFORMANCE),
				"Pocet sekund potrebnych pre zahriatie web sidla (nacitanie cache) po restarte pocas ktoreho bude monitor.jsp komponenta vracat nedostupnost nodu clustra");

		setString("currencyDecoratorFormat", "0.00", MOD_LOCALIZATION,
				"Nastavenie formatu vypisu menovej hodnotu (CurrencyDecorator) displaytagu");

		setBoolean("authenticationTrustIIS", false, MOD_NTLM,
				"Default hodnota doverovania IIS / Tomcatu pre autentifikaciu pouzivatela - doverovanie voci getUserPrincipal");

		setBoolean("webpagesTreeShowPages", true, MOD_EDITOR,
				"Sposob zobrazenia stromovej struktury. Ak je nastavene na true, zobrazia sa v stromovej strukture web stranok aj web stranky, ak false len adresare.");
		setString("galleryWatermarkApplyOnUploadExceptions", "logo,nowatermark,system,funkcionari", MOD_GALLERY,
				"Zoznam nazvov ciest pre ktore sa nebude aplikovat vodoznak pri nahrati suboru do WebJETu");
		setInt("galleryWatermarkSvgSizePercent", 5, MOD_GALLERY,
				"Vyska v percentach ktoru bude zaberat SVG vodoznak z vysky obrazku");
		setInt("galleryWatermarkSvgMinHeight", 30, MOD_GALLERY, "Minimalna vyska SVG vodoznaku");

		setBoolean("editorImageAutoTitle", true, MOD_EDITOR,
				"Automatické generovanie pomocneho titulku (title) pre obrazky vložené do stránky v editore.");

		setBoolean("enableUnsafeHttpMethods", false, mods(MOD_SECURITY, MOD_NETWORK),
				"Ak je nastavene na true, povolia sa aj HTTP metody OPTIONS,HEAD,TRACE ktore standardne nie su potrebne");
		setString("adminlogCustomLogger", "", MOD_AUDIT,
				"Custom Adminlog trieda - umoznuje pracovat s auditnym zaznamom, napr ulozit do suboru. Ocakava FQN triedy ktora implementuje interface sk.iway.iwcm.AdminlogCustomLogger");

		setString("newsAdminGroupIds", "", MOD_NEWS, "Zoznam ID adresárov s novinkami. ID sú oddelené čiarkami.");

		setBoolean("fulltextExecuteApps", false, MOD_SEARCH,
				"Ak je nastavene na true pokusi sa pri ulozeni stranky vykonat vlozene aplikacie a do fulltext indexu pridat aj text vlozenych aplikacii");

		setBoolean("webpagesAvailableInInternalFolders", false, mods(MOD_SECURITY, MOD_WEBPAGES),
				"Ak je stranka v adresari oznacenom ako interny nebude dostupna bez prihlasenia do administracie. Nastavenim na true sa kontrola vypne a stranka bude verejne dostupna");
		setString("tooltipReplacerAttributes",
				"data-tooltip-class=\"tooltip\" data-toggle=\"tooltip\" data-placement=\"top\" data-html=\"true\"",
				MOD_TOOLTIP, "Kód ktorý sa vloží do html pri nahradzovani tooltip requestu");

		setString("robotsNoindexDomains", ".iway.sk,www2.,new.,test", MOD_SEO,
				"Zoznam domen, alebo ich cast, pre ktore bude zakazane robotmi ich indexovanie cez robots.txt");

		setString("jpaFilterByDomainIdBeanList",
				"sk.iway.iwcm.components.file_archiv.FileArchivatorBean,sk.iway.iwcm.components.insertScript.InsertScriptBean,sk.iway.iwcm.components.gdpr.CookieManagerBean,sk.iway.iwcm.components.gdpr.model.GdprRegExpBean,",
				mods(MOD_DATABASE, MOD_SYSTEM_MULTIDOMAIN),
				"Ak je zapnuta premenna enableStaticFilesExternalDir tak v JPA v metode getAll bude vracat zaznamy vyfiltrovane podla domain_id. Predpokladame ze Bean v tomto zozname ma property domainId");
		setInt("passwordHistoryLength", 6, MOD_PASSWORD,
				"Pocet pouzitych hesiel usera v db ktore sa ma ukladat aby user nepouzil pri zmene stare heslo");

		setString("proxyHostHttps", "", MOD_NETWORK,
				"Proxy pre pripojenie servera do internetu (ak je vyzadovane) pre httpS spojenie");
		setString("proxyPortHttps", "", MOD_NETWORK,
				"Port pre proxy pre pripojenie servera do internetu (ak je vyzadovane) pre httpS spojenie");

		setString("basketInvoiceServerName", "", MOD_BASKET,
				"Nazov domeny ktory sa ma pouzit v tele objednavky, napr. ak stahujeme obsah objednavky na inom node.");

		setInt("insertScriptCacheMinutes", 60, mods(MOD_INSERT_SCRIPT, MOD_PERFORMANCE),
				"Pocet minut cachovania zoznamu scriptov aplikacie Skripty, predpoklad je, ze sa pouzivaju na kazdej stranke, preto sa musia cachovat");
		setString("insertScriptPositions", "", MOD_INSERT_SCRIPT,
				"Zoznam pozicii v JSP sablonach pre zobrazenie select boxu pri vlozeni noveho scriptu, ak je prazdne pouzije sa autocomplete na uz existujuco definovanych scriptoch");

		setBoolean("passwordHistoryEnabled", true, MOD_PASSWORD,
				"Ak je nastavene na true je kontrolovana v databaze aj historia hesiel a nie je povolene pri zmene hesla pouzit take, ktore bolo v minulosti.");

		setString("propertiesEnabledKeys", "{INSTALL_NAME}.,components.{INSTALL_NAME},default.,checkform.", mods(MOD_PROPERTIES, MOD_SECURITY),
				"Zoznam klucov, ktore je mozne prezerat a editovat v editacii textov");

		setString("editorPageExtension", ".html", MOD_EDITOR,
				"Typ pripony pre stranky v adresari, ktore nie su hlavne, standardne .html, moze byt zmenene na / pre vytvaranie adresarovych URL");
		setBoolean("CacheTagDisable", false, MOD_PERFORMANCE, "Moznost vypnut tag iwcm:cache");
		setString("showOnHomepagePerexGroup", "", MOD_NEWS,
				"Názov perex skupiny ktorou určíme, či sa novinka zobrazí na úvodnej stránke.");

		setString("configEnabledKeys", "{INSTALL_NAME},smtp,captchaType,google,propertiesEnabledKeys,reCaptcha",
				mods(MOD_CONFIG, MOD_SECURITY),
				"Zoznam zaciatkov nazvovo konfiguracnych premennych, ktore je mozne upravovat v konfiguracii so zakladnymi pravami");

		setBoolean("ldapUseSslProtocol", false, MOD_NTLM,
				"Pouzije SSL pri komunikacii s LDAP serverom. Je potrebne mat povolene SSL na porte 636 LDAP servera. Ak sa pouziva ldapS://, nechat hodnotu na false.");

		setString("searchallPropLanguages", "sk,cz,en", mods(MOD_SEARCH, MOD_PROPERTIES),
				"Zoznam jazykov pre vyhladavanie v prekladovych klucoch v admin casti");
		setString("searchIndexReplaceStrings", "", MOD_SEARCH,
				"Zoznam vyrazov, ktore sa nahradia v indexe full text hladania. Kazdy vyraz na novom riadku vo formate stary|novy");

		setString("countryForLng", "sk|SK\ncs|CZ\nen|GB", MOD_LOCALIZATION,
				"Nastavenie krajiny, ktora sa generuje z jazyka sablony do HTTP hlavicky Content-Language, kazdy riadok reprezentuje par jazyk|krajina");

		setBoolean("inlineEditingEnabledDefaultValue", false, MOD_EDITOR,
				"Nastavenie defultnej hodnoty zapnutia/vypnutia editovacieho toolbaru");
		setInt("searchActionMinimumWordLength", 3, MOD_SEARCH, "Minimalna dlzka slova na vyhladavanie");
		setInt("gdprDeleteUserAfterDays", 730, MOD_GDPR,
				"Kontrola Gdpr spustena userom alebo cronom zmaze user profily starsie ako X dni");
		setInt("gdprDeleteFormDataAfterDays", 730, MOD_GDPR,
				"Kontrola Gdpr spustena userom alebo cronom zmaze data formularov starsie ako X dni");
		setInt("gdprDeleteUserBasketOrdersAfterYears", 10, MOD_GDPR,
				"Kontrola Gdpr spustena userom alebo cronom zmaze z eshopu objednavky starsie ako X rokov");
		setInt("gdprDeleteEmailsAfterDays", 186, MOD_GDPR,
				"Kontrola Gdpr spustena userom alebo cronom zmaze odoslane emaily starsie ako X dni");

		setString("formMailFixedSenderEmail", "", MOD_FORMMAIL,
				"Ak je nastavene na email adresu, pouzije sa ako fixna hodnota emailu odosielatela z formmailu. Na rozdiel od emailProtectionSenderEmail nenastavi povodny email do pola reply-to, takze odosielatel nie je ziadno norifikovany pri chybnom doruceni (co kvoli bezpecnosti moze byt niekedy potrebne)");

		setBoolean("formmailShowClassicErrorMessage", false, MOD_FORMMAIL,
				"Ak je nastavene na true bude zobrazovat klasicku validacnu hlasku formularu hore nad formularom namiesto hlasky pri jednotlivych poliach");

		setString("combineEnabledJspsSystem",
				"/components/_common/javascript/page_functions.js.jsp!,/components/basket/jscript.jsp!",
				mods(MOD_SYSTEM_COMBINE, MOD_SECURITY),
				"Zoznam JSP suborov, ktore je mozne vkladat cez combine.jsp, definovane pre system, odporucame nemenit");
		setString("combineEnabledJsps", "", mods(MOD_SYSTEM_COMBINE, MOD_SECURITY),
				"Zoznam JSP suborov, ktore je mozne vkladat cez combine.jsp");
		setString("combineEnabledPathsSystem",
				"/css/,/jscripts/,/templates/,/components/_common/,/components/form/,/components/gallery/,%/js/,%/scripts/,%/javascript/,%jquery,%jscript.jsp",
				mods(MOD_SYSTEM_COMBINE, MOD_SECURITY),
				"Zoznam JSP suborov, ktore je mozne vkladat cez combine.jsp, definovane pre system, odporucame nemenit");
		setString("combineEnabledPaths", "", mods(MOD_SYSTEM_COMBINE, MOD_SECURITY),
				"Zoznam JSP suborov, ktore je mozne vkladat cez combine.jsp");

		setInt("csrfMaxTokensInSession", 60, MOD_CSRF, "Maximalny pocet CSRF tokenov drzanych v session");
		setInt("adminLogonBgTime", 9000, mods(MOD_SYSTEM_ADMIN, MOD_PERFORMANCE),
				"cas striedania obrazkov v pozadi na prihlasovacej obrazovke v admin casti, ak sa pripajate cez RDP a spomaluje vam to vykreslenie zvyste hodnotu");
		setString("userEditableTreeMenuType", "rows", MOD_EDITOR,
				"Zobrazenie stomu vo web strankach pokial ma pouzivatel nastavene prava na adresar. Momentalne mozne hodnoty su tree alebo rows");

		setString("prepositions", "bez,cez,do,k,medzi,na,o,od,okrem,po,pod,pre,pred,pri,proti,s,so,u,z,zo,v,a,i",
				MOD_EDITOR, "zoznam predloziek");

		setBoolean("elfinderFileArchiveEnabled", false, mods(MOD_FILE_ARCHIV),
				"Po nastaveni na true sa integruje archivu suborov do okna pri vytvarani odkazu vo web stranke alebo nastavovani externej linky");

		setString("gdprCookieClassifications", "nutne,preferencne,marketingove,statisticke,neklasifikovane", MOD_GDPR,
				"Typy cookie ktore user moze / musi odsuhlasit");
		setString("gdprCookieName", "enableCookieCategory", MOD_GDPR,
				"Nazov cookie, v ktorej su ulozene POVOLENE kategorie (klasifikacie) z premennej gdprCookieClassifications");
		setBoolean("gdprInsertAllScriptsBeforeAccept", false, MOD_GDPR,
				"Vkladanie vsetkych skriptov pred odsuhlasenim cookies");

		setBoolean("formmailScrollTopAfterSend", true, MOD_FORMMAIL,
				"Ak je nastavene na true odscroluje sa stranka po odoslani na vrch formularu (aby bolo vidno hlasku o odoslani)");
		setBoolean("formmailResetFormAfterSend", true, MOD_FORMMAIL,
				"Ak je nastavene na true po uspesnom odoslani sa vycisti formular");

		setBoolean("fileArchivUseSubStringSearchDomain", false, MOD_FILE_ARCHIV,
				"Ak je nastavene na true, vyhladava aj substring nad stlpcom domain");
		setBoolean("fileArchivUseSubStringSearchProduct", false, MOD_FILE_ARCHIV,
				"Ak je nastavene na true, vyhladava aj substring nad stlpcom product");
		setBoolean("fileArchivUseSubStringSearchCategory", false, MOD_FILE_ARCHIV,
				"Ak je nastavene na true, vyhladava aj substring nad stlpcom category");
		setBoolean("fileArchivUseSubStringSearchProductCode", false, MOD_FILE_ARCHIV,
				"Ak je nastavene na true, vyhladava aj substring nad stlpcom product_code");

		setString("springAddPackages", "", MOD_CONFIG,
				"Zoznam packages oddelenych ciarkou pre scanovanie Spring beanov pri inicializacii WebJETu");

		setBoolean("fileArchivUseCategoryAsLink", false, MOD_FILE_ARCHIV,
				"Ak je nastavene na true,použije kategoriu ako cestu k suboru. Napr: 'defaultna cesta k archivu'/kategoria/subor.pdf");
		setInt("nginxProxyModePageCacheTime", 0, mods(MOD_NETWORK, MOD_WEBPAGES, MOD_PERFORMANCE),
				"Cas v sekundach cachovania vygenerovanej web stranky v rezime nginxProxy (nastavena premenna nginxProxyMode na true)");

		setBoolean("smtpUseTLS", false, mods(MOD_SYSTEM_EMAIL, MOD_SECURITY),
				"TLS autentifikacia - ak je port 587, smtpUseTLS musi byt true");

		setString("smtpTLSVersion", "TLSv1.2", mods(MOD_SYSTEM_EMAIL, MOD_SECURITY),
				"TLS autentifikacia - verzia TLS pre smtp spojenie, vyzaduje nastavit aj smtpUseTLS na true");

		setBoolean("gridEditorEnabled", false, MOD_EDITOR, "Povolenie grid editora - editora layoutu(gridu) v editore.");
		setString("bootstrapVersion", "4", MOD_EDITOR, "Verzia bootstrap v danom projekte.");

		setBoolean("monitorMaintenanceMode", false, MOD_SYSTEM_MONITORING,
				"Ak je nastavena na true tak bude komponenta /components/server_monitoring/monitor.jsp vracat chybu 'UNAVAILABLE' ");

		setString("xsrfUrlExceptionSystem",
				"%.gif!,%.jpg!,%.png!,%.css!,%.woff2!,%.js!,%.map!,/admin/mem.jsp!,/admin/!,/admin/index.jsp!,/admin/logon.jsp!,/admin/logon.do!,/sync/getobject,%approve,%Approve,/localconf.jsp,/admin/elFinder/elfinder-dialog.jsp!,/admin/tail.jsp,/admin/skins/webjet8/ckeditor/plugins/webjetcomponents/component_preview.jsp,/admin/skins/webjet8/ckeditor/dist/plugins/webjetcomponents/component_preview.jsp,/components/user/change_password.jsp",
				MOD_CSRF,
				"Zoznam systemovych povolenych URL pre ktore sa nekontroluje referer (ODPORUCAME NEMENIT, pre nastavenie klientskej hodnoty pre danu instalaciu pouzite xsrfUrlException)");

		setString("xsrfUrlException", "", MOD_CSRF, "Zoznam povolenych URL pre ktore sa nekontroluje referer");
		setString("xsrfParamNameExceptionSystem",
				"docid,historyid,_logLevel,combineEnabled,combineEnabledRequest,groupid,forward,forceBrowserDetector,_writePerfStat,_disableCache,printTrace,isPopup,isDmail,NO_WJTOOLBAR,userlngr,page,words,datumOd,datumDo,btnSubmit,search,language,__lng,lng,userid,userId,webjetDmsp,formId,hash,invoiceId,auth,loginName,t,f,v,forum,NO_WJTOOLBAR,isPdfVersion,fbclid,utm_source,utm_medium,utm_campaign,utm_term,utm_content,formName,showTextKeys,extURL,id,removePerm,showBanner,tempId,redirectId,dir,bid,actualDir,pId,origUrl,week,w,h,ip,c,noip,rnd,login,auth,reservationDate,iID,name,act,datum,basketAct,invoicePaymentId,email,save,scheduleId,rootDir,securityEvent,deviceConfirmation",
				MOD_CSRF,
				"Zoznam systemovych povolenych parametrov, ktore sa preskakuju pri GET poziadavke na kontrolu existencie parametra (bez ohladu na velkost pismen)");
		setString("xsrfParamNameException", "", MOD_CSRF,
				"Zoznam povolenych parametrov, ktore sa preskakuju pri GET poziadavke na kontrolu existencie parametra (bez ohladu na velkost pismen)");

		setString("fbrowserDefaultWritableFolders", "", mods(MOD_SECURITY, MOD_ELFINDER),
				"Zoznam adresarov (kazdy na novom riadku) na ktore ziska pouzivatel prava ak nema ziadne definovane a konf. premenna fbrowserShowOnlyWritableFolders je nastavena na true. Vhodne na multiweb, kde viete takto nastavit defaultne prava (vie vykonat aj makro {DOMAIN_ALIAS}.");

		setString("forceDownloadSuffixes", "", MOD_FILES,
				"Zoznam pripon oddelenych ciarkamy (napr. .doc,.xls,.pdf) pre ktore sa bude generovat HTTP hlavicka Content-Disposition: attachment pre vyvolanie stiahnutia suboru (namiesto jeho zobrazenia v prehliadaci)");

		setBoolean("elfinderCreateFolderForPages", true, mods(MOD_EDITOR, MOD_ELFINDER),
				"Vytvara podadresare suborov pre Media tejto stranky pre podstranky v adresari (cize ak ma adresar podstranky tak kazda podstranka ma vlastny adresar pre Media tejto stranky)");

		setString("ckeditor_removeButtons", "", MOD_EDITOR,
				"Zoznam tlacitok, ktore chcete v editore schovat (nezobrazit), nie je potrebne rekonfigurovat toolbar, staci sem nastavit ciarkou oddeleny zoznam. Aplikuje sa aj na plavajuci toolbar");
		setString("ckeditor_floatingToolsGroups", "{ name: 'styles',    items: [ 'Font','FontSize' ]},\n" +
				"\t\t\t\t\t{ name: 'format',    items: [ 'Bold','Italic', 'Link', 'RemoveFormat' ]},\n" +
				"\t\t\t\t\t{ name: 'paragraph', items: [ 'JustifyLeft', 'JustifyCenter', 'JustifyRight']},\n" +
				"\t\t\t\t\t{ name: 'image', \t items: [ 'FloatImage', 'FloatImageEdit', 'JustifyLeft', 'JustifyCenter', 'JustifyRight', 'FloatImageDelete' ]},\n"
				+
				"\t\t\t\t\t{ name: 'table', \t items: [ 'FloatTable', 'FloatTableDelete' ]},\n" +
				"\t\t\t\t\t{ name: 'form', \t items: [ 'FloatForm', 'FloatFormDelete' ]},\n" +
				"\t\t\t\t\t{ name: 'div', \t\t items: [ 'FloatDiv', 'FloatDivCopy', 'FloatDivDelete','FloatDivDeleteContent' ]}",
				MOD_EDITOR, "Zoznam poloziek pre floatingtoolbar");

		setBoolean("isGoogleAuthRequiredForAdmin", false, mods(MOD_SECURITY, MOD_SYSTEM_ADMIN),
				"Ak je nastavene na true tak je pri prihlaseni uzivatel nuteny vytvorit si google auth. token a prihlasovat sa vzdy aj s kodom ");

		setInt("regUserDefaultUserId", -1, MOD_USER,
				"Pri registrovani noveho pouzivatela pomocou RegUserAction, pridana moznost nastavit prava na admin moduly podla pouzivatela (user_id) zadaneho v tejto konfiguracnej premennej");

		setBoolean("springEnableShowdoc", true, MOD_PERFORMANCE,
				"Nastavuje, ci sa ma pouzivat Spring pre komponenty, pre vysoko zatazene servre pri nepouzivani Spring komponent je mozne vypnut nastavenim na false");
		setString("mapProvider", "OpenStreetMap", MOD_MAP,
				"Nastavenie typu mapy pre komponentu map.jsp, moznosti su GoogleMap alebo OpenStreetMap");

		setString("fileIndexerNoDataFileExtension", "", MOD_FILE_INDEXING,
				"Pripony suborov pre ktore nechceme ziskavat data napr. .zip,.rar, ale chceme ich indexovat kvoli statistike.");

		setString("userAfterSaveMethod", "", MOD_USER,
				"Meno metody, ktora sa zavola po ulozeni pouzivatela. Napr. sk.iway.package.UserFormTools.afterSaveMethod, metoda ma predpis: public static void afterSaveMethod(HttpServletRequest request, UserDetails oldUser, UserDetails user)");

		setString("ampObjects", "doc_data", MOD_WEBPAGES,
				"Zoznam objektov v requeste pre ktore sa aplikuje uprava HTML kodu pre AMP verziu");

		setString("ldapSecurityPrincipalDn", "", MOD_NTLM,
				"Nastavi pre LDAP custom SECURITY_PRINCIPAL napr. cn=!USERNAME!,dc=ad,dc=interway,dc=sk s tym, ze !USERNAME! zameni za login. Pokial je prazdne pouzije sa ldapUsername+ldapDomainAppend");

		setBoolean("gdprAllowAllCookies", false, MOD_GDPR,
				"Nastavenim na true sa povoli odosielanie vsetkych cookies bez ohladu na GDPR cookies policy. Je potrebne nastavit na true, ak sa pouziva externy GDPR modul na spravu cookies (alebo sa jedna napr. o intranet a podobne)");
		setString("allowUploadToDirUserGroupId", "", mods(MOD_UPLOAD, MOD_SECURITY),
				"Povolenie uploadu pouzivatelskej skupine pre adresar, napr. /files/project/:25, kde /files/project/ je adresar a 25 je id pouzivatelskej skupiny. Pre vsetky podadresare staci nastavit url s *, napr. /files/project/*:25, je mozne zadat aj viacero definicii oddelenych ciarkou, napr. /files/project/*:25,/files/project/*:26");

		setString("xssHtmlAllowedFieldsSystem",
				"value,prop_value,message_text,text,description,user_note,title,value_string,question,message,string1,string2,string3,string4,string5,string6,reg_exp,gallery_perex,watermark,regexp_value,body,room_description,question_text,answer_text_ok,answer_text_fail,script_body,junk_reason,media_info_sk,password,salt,crop_start,crop_end,auth_username,auth_password,question,answer,hash,kategoria,definicia,poznamka1,poznamka2,zdroj1,zdroj2,priklad,tip_text,svalue1,svalue2,svalue3,svalue4,signature,authorize_hash,password_salt,navbar,external_link,group_name,url,question_text",
				MOD_XSS,
				"Zoznam stlpcov v databaze, ktore mozu obsahovat HTML kod (nebudu pri citani escapovane specialne znaky). Pre zakaznicke projekty nastavte premennu xssHtmlAllowedFields");
		setString("xssHtmlAllowedFields", "", MOD_XSS,
				"Zoznam stlpcov v databaze, ktore mozu obsahovat HTML kod (nebudu pri citani escapovane specialne znaky)");

		setString("formmailSendUserInfoSenderName", "", mods(MOD_FORMMAIL, MOD_GDPR),
				"Posle sa ako meno odosielatela v e-maile pouzivatelovi pre potvrdenie suhlasu so spracovanim osobnych udajov. Ak je prazdne, posle sa meno autora stranky, ktorej obsah sa posiela do e-mailu.");
		setString("formmailSendUserInfoSenderEmail", "", mods(MOD_FORMMAIL, MOD_GDPR),
				"Posle sa ako e-mail odosielatela v e-maile pouzivatelovi pre potvrdenie suhlasu so spracovanim osobnych udajov. Ak je prazdne, posle sa e-mail autora stranky, ktorej obsah sa posiela do e-mailu.");
		setInt("socialMediaUserGroupId", -1, mods(MOD_SECURITY, MOD_USER),
				"ID skupiny pre prihlasovanie cez socialne siete, pre pouzivatelov v tejto skupine nebude pozadovane zadanie existujuceho hesla pri zmene profilu");

		setBoolean("editorDisableAutomaticRedirect", false, mods(MOD_EDITOR, MOD_REDIRECTS),
				"Ak je nastavena na true, tak sa nebudu automaticky vytvarat presmerovania po zmene URL stranky");

		setString("logonPreservedSessionObjects", "adminAfterLogonRedirect,BasketDB.browserIdSession,afterLogonRedirect,oauth2_user_redirect,last_doc_id,iwcm_useriwcm_changepassword", MOD_SECURITY,
				"Zoznam session objektov, ktore sa zachovaju po prihlaseni pouzivatela");

		setBoolean("enableJspJarPackaging", false, MOD_CONFIG,
				"Povolenie hladania statickych a JSP suborov zabalenych v JAR archivoch");

		setString("logLevels", "sk.iway.iwcm.io=INFO", MOD_AUDIT,
				"Zoznam packages s urovnou logovania (kazdy na novom riadku), napr. sk.iway=DEBUG sk.iway.iwcm=WARN org.springframework=WARN");
		setString("logWebjetPackages", "sk.iway,cz.webactive", MOD_AUDIT,
				"Zoznam packages, ktorych log level sa prepina cez konf. premennu logLevel alebo URL parameter _logLevel");

		setBoolean("authorizeRegeneratePassword", true, MOD_PASSWORD,
				"Predvolene sa pri autorizacii pouzivatela generuje nove heslo, nastavenim na false sa nove heslo nebude generovat ale zarovne v autorizacnom maile nemoze byt posielane heslo, kedze WebJET ho nevie zistit.");

		setInt("xmlImportMaxSizeMB", 64, MOD_SECURITY, "Maximálna veľkosť jedného rozbaleného XML súboru pri načítaní exportu WebJET v MiB.");

		setBoolean("swaggerEnabled", false, MOD_SECURITY, "Povolenie zobrazovania swagger API dokumentacie na URL adrese /admin/swagger-ui/index.html");

		setInt("bootstrapColumns", 12, MOD_EDITOR, "Pocet stlpcov bootstrap gridu (pre PageBuilder).");
		setString("pageBuilderPrefix", "pb", MOD_EDITOR,
				"Prefix pre PageBuilder, musi voci nemu korespondovat aj CSS PageBuildera (napr. pre CSS PREFIX-column-text-wrapper, predvolene pb-column-text-wrapper)");
		setString("pageBuilderGrid", "", MOD_EDITOR,
				"Zoznam grid elementov/selectorov pre pageBuilder, pouziva sa ak je potrebne mat specialne selectory, format je section: 'section', container: 'div.container', row: 'div.row', column: 'div[class*=\"col-\"]', column_content: 'div.column-content'");
		setInt("pagebuilderLibraryImageWidth", 310, MOD_EDITOR,
				"Maximálna šírka náhľadového obrázka v knižnici obrázkov PageBuildera.");
		setInt("pagebuilderStructureWidth", 280, MOD_EDITOR,
				"Width of the Page Builder structure panel in pixels.");

		setString("analyticsTrackerConf", "", MOD_STAT,
				"Slúži na konfiguráciu trackovania analytics eventov z backendu. Uvádajú sa dvojice vzorUrl:trieda oddelené ;. Napr: '/files/filearchiv/:sk.iway.iwcm.FileArchiveAnalytics;/images/trackovane/:sk.iway.iwcm.TrackujObrazok'");
		setString("analyticsTrackingId", "", MOD_STAT, "TrackingId pre GA pripadne inu analytics sluzby");
		setString("analyticsTrackingVersion", "", MOD_STAT, "Verzia, napr 'GA1.2'");

		setString("featurePolicyHeader", "", MOD_SECURITY_HEADERS,
				"Hodnota HTTP hlavicky Feature-Policy (napr.: microphone 'none'; geolocation 'none'), viac na: https://developer.mozilla.org/en-US/docs/Web/HTTP/Feature_Policy");

		setString("cryptoAlg", "CryptoTink", MOD_SECURITY,
				"Nastavenie predvoleneho sifrovacieho algoritmu, mozne hodnoty CryptoTink a CryptoRsa2048. Tink je Google kniznica, ktora pouziva asymetricke sifrovanie, Rsa2048 je mozne pouzit len na data kratsie ako 2048b.");

		setBoolean("basketUseFirstUserGroupPrice", false, MOD_BASKET,
				"Po nastaveni na true sa pri parsovani cien podla user skupin (napr. 779.0;4:708.0;5:590.0) pouzije prva najdena cena a nie najnizsia cena.");

		setBoolean("syncGroupAndWebpageTitle", true, MOD_EDITOR,
				"Aktivuje synchronizaciu mena adresara a hlavnej stranky adresara");

		setString("responseHeaders", "/admin:X-Accel-Buffering:no", MOD_NETWORK, "nastavi HTTP hlavicky pre url");
		setString("auditHideProperties", "password,password2,password_salt,html_data,hash", MOD_AUDIT,
				"Zoznam nazvov vlastnosti objektu, ktorych hodnota sa nebude auditovat, napr. password, do auditu sa pre taketo property vypisu len *****");
		setInt("auditMaxChangeLength", 100, MOD_AUDIT,
				"Maximálny počet znakov jednej hodnoty pri porovnaní zmien v databázových entitách. 0 = porovnať a zapísať celú hodnotu.");
		setString("auditJpaDisabledEntities",
				"",
				mods(MOD_AUDIT, MOD_DATABASE),
				"Zoznam JPA entit (meno triedy vratane package) pre ktore sa vypne auditovanie zmien. Znakom * sa uplne vypne auditing.");

		setString("gdprCookieClassificationsDefault", "nutne,preferencne,marketingove,statisticke,neklasifikovane",
				MOD_GDPR,
				"Zoznam cookies kategorii ktore maju byt defaultne oznacene, cize ked uzivatel akceptuje cookies bez toho ze by si zobrazil detail, setnu sa kategorie z tejto konf premennej. Zoznam cookies sa do premennej oddeluje ciarkou, napr nutne,statisticke,marketingove");

		setBoolean("editor.unpublishBeforeSaveAs", false, MOD_EDITOR,
				"Ak je true, tak pri ulozit ako sa zduplikovana stranka automaticky nastavi ako nepublikovana.");
		setString("sk.iway.iwcm.qa.AddAction.sendAdminMail.url", "/apps/qa/admin/", MOD_QA,
				"URL adresa administrácie aplikácie Otázky a odpovede.");

		setString("ninjaNbspReplaceRegex", "(\\s.{1,2})\\s\n$1&nbsp;", MOD_EDITOR,
				"Regex vyraz a replacement pre nahradenie medzery za nbsp entitu po spojke.");
		setString("httpsDnsNameMatchingExceptions", "", mods(MOD_SECURITY, MOD_NETWORK),
				"Zoznam domen pre ktore je povolena vynimka verifikacie DNS nazvov s SSL certifikatom pri stahovani cez Tools.downloadUrl. Moznost zadat len suffix.");
		setString("logoffRedirectUrl", "/", mods(MOD_SECURITY, MOD_SYSTEM_ADMIN), "Umozni presmerovanie na inu stranku po odhlaseni z WJ");

		setBoolean("sendMailSaveEmail", false, MOD_SYSTEM_EMAIL, "Umozni ulozenie emailov na file system");
		setString("sendMailSaveEmailPath", "/WEB-INF/tmp/emails", MOD_SYSTEM_EMAIL, "Adresar pre ulozenie emailov");

		setInt("domainIdCommon", 0, MOD_SYSTEM_MULTIDOMAIN,
				"Nastavuje ID spolocnej domeny, ktora obsahuje spolocne objekty medzi domenami (napr. bannery, file archiv a podobne). Je potrebne len pre specificke ucely, bezne nie je potrebne hodnotu nastavit. Technicky pridava OR podmienky do SQl prikazov WHERE (domain_id=XXX OR domain_id=${domainIdCommon})");

		setString("ldapNewAdminTemplatePermsUserLogin", "", MOD_NTLM,
				"Moznost povolit automaticke vytvorenie admin pouzivatela pri LDAP prihlasovani. Pre zapnutie je potrebne do hodnoty nastavit login pouzivatela, z ktoreho sa budu synchronizovat prava na moduly pre noveho admin pouzivatela.");

		setString("weatherSourceApi", "https://api.met.no/weatherapi/locationforecast/2.0/classic.xml", MOD_APP_WEATHER,
				"URL API pre stiahnutie pocasia pre intranet");

		setString("structureMirroringConfig", "", MOD_STRUCTURE_MIRRORING,
				"Nastavenie zrkadlenia jazykovych verzii stranok. Na kazdom riadku je zoznam ID adresarov oddelenych ciarkou, ktore sa maju zrkadlit, riadok moze mat za znakom : poznamku. Priklad: 773,774,775:docmirroring.webjet.sk");

		setString("mariaDbDefaultEngine", "InnoDB", MOD_DATABASE,
				"Predvoleny typ engine pre MariaDB SQL server, moze byt nastavene na MyISAM alebo InnoDB. Pre pouzitie utf8mb4 je potrebny engine InnoDB.");

		setBoolean("fileArchivIndexOnlyMainFiles", true, MOD_FILE_ARCHIV,
				"Ak je true, budu sa pre archiv suborov indexovat len hlavne subory, teda bez verzii.");

		setString("basketQuantityField", "fieldM", MOD_BASKET,
				"Názov poľa v ktorom je v stránke uvedený počet kusov produktu. Štandardne nastavené na hodnotu fieldM");

		setString("thumbServletMissingImg", "", MOD_THUMB,
				"Obrazok, ktory sa zobrazi pri volani /thumb ak zadane URL neexistuje. Na kazdom riadku je vo formate /images/nejaka/cesta|/images/cesta/obrazok.jpg. Hlada sa najlepsia zhoda (najdlhsi vyraz).");

		setString("propAllowedTags", "p,div,a,sub,sup,br,strong", mods(MOD_PROPERTIES, MOD_XSS),
				"Zoznam HTML tagov, ktore su povolene pri editacii prekladovych textov bez opravnenia zobrazenie vsetkych textov");
		setString("propAllowedAttrs", "href,src,style,class,rel", mods(MOD_PROPERTIES, MOD_XSS),
				"Zoznam atributov HTML tagov, ktore su povolene pri editacii prekladovych textov bez opravnenia zobrazenie vsetkych textov");

		setString("basketQuantityTypeField", "", MOD_BASKET,
				"Názov poľa v ktorom je v stránke uvedený typ množstva kusov produktu.");
		setInt("basketMaxQty", 1000, MOD_BASKET, "Maximálna hodnota množstva pre jeden kus produktu");

		setString("accessControlAllowOriginValue", "{HTTP_PROTOCOL}://{SERVER_NAME}:{HTTP_PORT}", MOD_CORS,
				"Hodnota hlavicky Access-Control-Allow-Origin pre URL nastavene v premennej accessControlAllowOriginUrls. Mozne pouzit makro {HTTP_PROTOCOL}, {SERVER_NAME}/{DOMAIN_NAME}/{DOMAIN_ALIAS}, {HTTP_PORT}");
		setString("accessControlAllowOriginUrls", "/rest/,/private/rest/,/admin/rest/", MOD_CORS,
				"Zoznam URL oddelenych ciarkou pre nastavenie hlavicky Access-Control-Allow-Origin");
		setString("accessControlAllowHeaders", "Origin, Accept, X-Requested-With, Content-Type, Access-Control-Request-Method, Access-Control-Request-Headers, x-csrf-token", MOD_CORS,
				"Hodnota pre nastavenie hlavicky Access-Control-Allow-Headers, nastavuje sa len pri generovani hlavicky Access-Control-Allow-Origin");
		setString("accessControlAllowMethods", "HEAD,POST,GET,OPTIONS,PUT", MOD_CORS,
				"Hodnota pre nastavenie hlavicky Access-Control-Allow-Methods, nastavuje sa len pri generovani hlavicky Access-Control-Allow-Origin");
		setString("accessControlMaxAge", "1800", MOD_CORS,
				"Hodnota pre nastavenie hlavicky Access-Control-Max-Age, nastavuje sa len pri generovani hlavicky Access-Control-Allow-Origin");
		setString("accessControlAllowedOrigins", "", MOD_CORS,
				"Ak nie je prazdne, vyzaduje pri requeste hlavicku origin, ktorej hodnota sa musi nachadzat v tomto zozname (ciarkou oddeleny zoznam bez medzier). Nastavuje sa len pri generovani hlavicky Access-Control-Allow-Origin");

		setString("bannerCampaignParamName", "utm_campaign", MOD_BANNER,
					"Nazov parametra pri kampanovom banneri na zaklade jeho hodnoty viem zobrazit prislusny banner. Pri zmene vychodzej hodnoty je potrebne pridat vynimku do xsrfParamNameException.");
		setString("bannerDefaultImageUrl", "", MOD_BANNER,
					"URL pre obrazok bannera, ktory sa zobrazi ak nenajde ziaden iny banner na zaklade include parametrov.");

		setString("reCaptchaSiteKey", "", MOD_CAPTCHA, "Site Key pre Google re-captcha");
		setString("reCaptchaSecret", "", MOD_CAPTCHA, "Secret pre Google re-captcha");
		setString("recaptchaMinScore", "0.5", MOD_CAPTCHA, "Minimalne score pre akceptovanie recaptcha v3");

		setString("logonTokenHeaderName", "x-auth-token", MOD_SECURITY, "Meno HTTP hlavicky v ktorej sa nachadza prihlasovaci token pre API pristup");

		setInt("GroupsDB.parentGroupsCacheMinutes", 60, mods(MOD_WEBPAGES, MOD_PERFORMANCE), "Pocet minut cachovania zoznamu parent priecinkov.");

		setBoolean("s3Enabled", false, MOD_DBSTORAGE, "Používať S3 úložisko pre vybrané adresáre. Zmena S3 konfigurácie vyžaduje reštart.");
		setString("s3UseForDirs", "/files,/images,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/", MOD_DBSTORAGE, "Adresáre ukladané do S3, oddelené čiarkou.");
		setString("s3Url", "", MOD_DBSTORAGE, "URL S3 API vrátane protokolu a portu.");
		setString("s3AccessKey", "", MOD_DBSTORAGE, "Prístupový kľúč S3; nepoužíva sa v režime IAM.");
		setString("s3SecretKey", "", MOD_DBSTORAGE, "Tajný prístupový kľúč S3; nepoužíva sa v režime IAM.");
		setString("s3BucketName", "", MOD_DBSTORAGE, "Názov existujúceho S3 bucketu.");
		setBoolean("s3AwsEnable", false, MOD_DBSTORAGE, "Použiť AWS IAM poskytovateľa prihlasovacích údajov namiesto statických kľúčov.");
		setString("s3AwsRegion", "eu-central-1", MOD_DBSTORAGE, "Región S3 úložiska.");
		setInt("s3MetaCacheTtlSec", 5, MOD_DBSTORAGE, "Platnosť cache metadát S3 v sekundách; 0 vypne cache.");
		setInt("s3MetaCacheMaxDirs", 500, MOD_DBSTORAGE, "Maximálny počet adresárov v cache metadát S3.");
	}

	/**
	 * Description of the Field
	 */
	public static final String A_DOC_DB = "iwcm_doc_db";

	/**
	 * 1
	 * Description of the Field
	 */
	public static final String A_USER_GROUPS_DB = "iwcm_user_groups_db";

	/**
	 * Description of the Field
	 */
	public static final String A_TEMP_DB = "iwcm_temp_db";
	/**
	 * Description of the Field
	 */
	public static final String A_GROUPS_DB = "iwcm_groups_db";

	/**
	 * Description of the Field
	 */

	public static final int DB_MSSQL = 1;

	/**
	 * Description of the Field
	 */
	public static final int DB_MYSQL = 3;

	/**
	 * System bezi na ORACLE databaze
	 */
	public static final int DB_ORACLE = 4;

	/**
	 * PostgreSQL DB engine
	 */
	public static final int DB_PGSQL = 5;

	/**
	 * default hodnota
	 */
	public static int DB_TYPE = DB_MYSQL; //NOSONAR

	/**
	 * Description of the Field
	 */
	// public static String MAIL_RECODE = "windows-1250";

	/**
	 * Description of the Field
	 */
	public static final String USER_KEY = "iwcm_useriwcm";

	public static final String USER_KEY_IMPERSONATE = "iwcm_useriwcm_impersonate";

	/**
	 * Description of the Field
	 */
	public static final String SESSION_GROUP_ID = "iwcm_group_id";

	/**
	 * Description of the Field
	 */
	public static final String BENZIN_DB = "benzin_db";
	/**
	 * Description of the Field
	 */
	public static final String OBCE_DB = "obce_db";

	/**
	 * Description of the Field
	 */
	public static final String STAT_START_DATE = "stat_start_date";
	/**
	 * Description of the Field
	 */
	public static final String STAT_END_DATE = "stat_end_date";
	/**
	 * Description of the Field
	 */
	public static final String STAT_MAX_ROWS = "stat_max_rows";

	/**
	 * defaultny encoding suborov
	 */
	public static final String FILE_ENCODING = "windows-1250";

	public static final int LINK_TYPE_DOCID = 1;
	public static final int LINK_TYPE_HTML = 2;

	/**
	 * Gets the int attribute of the Constants class
	 *
	 * @param constName Description of the Parameter
	 * @return The int value
	 */
	public static int getInt(String constName) {
		return getIntNoDomainAlias(getConstantNameDomainAlias(constName));
	}

	/**
	 * Reads an integer under the exact configuration key without resolving a domain alias.
	 * @param constName configuration key
	 * @return the integer value, or -1 if the key is missing or the value cannot be converted
	 */
	public static int getIntNoDomainAlias(String constName) {
		// skus ziskat hodnotu z hashtable
		try {
			if (constName != null && constName.length() > 1) {
				Object obj = constantsMap.get(constName);
				if (obj != null) {
					if (obj instanceof Integer) {
						return (((Integer) obj).intValue());
					} else if (obj instanceof String) {
						return (Integer.parseInt(((String) obj)));
					} else if (obj instanceof Boolean) {
						Boolean val = (Boolean) obj;
						if (val.booleanValue() == true) {
							return (1);
						}
						return (0);
					}
				}
				if (constName.startsWith("domainId-")==false && constName.startsWith("spamProtection")==false) Logger.debug(Constants.class, "Constants.getInt NOT FOUND (" + constName + ") = -1");
			}
		} catch (Exception ex) {
			Logger.println(Constants.class, "Constants.getInt FAILED (" + constName + ") = -1");
			sk.iway.iwcm.Logger.error(ex);
		}
		return (-1);
	}

	/**
	 * Sets the int attribute of the Constants class
	 *
	 * @param constName The new int value
	 * @param VALUE     The new int value
	 */
	public static void setInt(String constName, int VALUE) {
		// Logger.println(this,"Constants: setInt(" + dbName + ", " + constName + ", " +
		// VALUE + ")");
		try {
			if (constName != null && constName.length() > 1) {
				constantsMap.put(constName, Integer.valueOf(VALUE));
			}
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
			Logger.println(Constants.class, "    -> set failed (const=" + constName + ")");
		}
	}

	public static int getInt(String constName, int defaultValue) {
		return getInt(constName) == -1 ? defaultValue : getInt(constName);
	}

	/**
	 * Gets the int attribute of the Constants class
	 *
	 * @param constName Description of the Parameter
	 * @return The int value
	 */
	public static long getLong(String constName) {
		constName = getConstantNameDomainAlias(constName);
		// skus ziskat hodnotu z hashtable
		try {
			if (constName != null && constName.length() > 1) {
				Object obj = constantsMap.get(constName);
				if (obj != null) {
					if (obj instanceof Long) {
						return (((Long) obj).longValue());
					} else if (obj instanceof String) {
						return (Long.parseLong(((String) obj)));
					} else if (obj instanceof Boolean) {
						Boolean val = (Boolean) obj;
						if (val.booleanValue() == true) {
							return (1);
						}
						return (0);
					}
				}
				Logger.debug(Constants.class, "Constants.getLong NOT FOUND (" + constName + ") = -1");
			}
		} catch (Exception ex) {
			Logger.println(Constants.class, "Constants.getLong FAILED (" + constName + ") = -1");
			sk.iway.iwcm.Logger.error(ex);
		}
		return (-1);
	}

	public static long getLong(String constName, long defaultValue) {
		return getLong(constName) == -1 ? defaultValue : getLong(constName);
	}

	/**
	 * Sets the long attribute of the Constants class
	 *
	 * @param constName The new int value
	 * @param VALUE     The new int value
	 */
	public static void setLong(String constName, long VALUE) {
		// Logger.println(this,"Constants: setInt(" + dbName + ", " + constName + ", " +
		// VALUE + ")");
		try {
			if (constName != null && constName.length() > 1) {
				constantsMap.put(constName, Long.valueOf(VALUE));
			}
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
			Logger.println(Constants.class, "    -> set failed (const=" + constName + ")");
		}
	}

	/**
	 * Gets the string attribute of the Constants class
	 *
	 * @param constName Description of the Parameter
	 * @return The string value, in case of any error or when
	 *         value is not defined returns empty string
	 */
	public static String getString(String constName) {
		if ("wjVersion".equals(constName) == false) {
			constName = getConstantNameDomainAlias(constName);
		}
		return getStringNoDomainAlias(constName);
	}

	/**
	 * Reads the value stored under the exact configuration key, without resolving a domain alias.
	 * @param constName configuration key
	 * @return the configured value as a string, or an empty string if undefined
	 */
	public static String getStringNoDomainAlias(String constName) {
		// skus ziskat hodnotu z hashtable
		try {
			if (constName != null && constName.length() > 1) {
				Object obj = constantsMap.get(constName);
				if (obj != null) {
					if (obj instanceof String) {
						// Logger.println(this,"Constants.getString(" + constName + ") = " + ((String)
						// obj));
						return ((String) obj);
					} else if (obj instanceof Integer) {
						return ((Integer) obj).toString();
					} else if (obj instanceof Long) {
						return ((Long) obj).toString();
					} else if (obj instanceof Boolean) {
						return ((Boolean) obj).toString();
					}
				}
				// Logger.println(Constants.class,"Constants.getString NOT FOUND (" + constName
				// + ")");
			}
			// Logger.println(this,"Constants.getString(" + dbName + ", " + constName + ") =
			// DEFAULT_VALUE (" + DEFAULT_VALUE + ")");
			return ("");
		} catch (Exception ex) {
			Logger.println(Constants.class, "Constants.getString FAILED (" + constName + ")");
			sk.iway.iwcm.Logger.error(ex);
		}
		return ("");
	}

	/**
	 * Returns a configuration value with supported macros expanded.
	 *
	 * @param constName configuration key
	 * @return the expanded value, or an empty string for an undefined key
	 */
	public static String getStringExecuteMacro(String constName) {
		String value = getString(constName);
		value = executeMacro(value);
		return value;
	}

	/**
	 * Expands the following macros in a configuration value:
	 * - {INSTALL_NAME}
	 * - {DOMAIN_NAME}
	 * - {DOMAIN_ALIAS}
	 * - {HTTP_PROTOCOL}
	 * - {HTTP_PORT}
	 * - {SERVER_NAME}
	 * - {ROOT_PATH}
	 * - {HEADER_ORIGIN}
	 * - {ENVIRONMENT_NAME}
	 * - {CLUSTER_NAME} (the current node's clusterMyNodeName)
	 *
	 * @param value configuration value, possibly containing macros
	 * @return the expanded value; null and empty values are preserved
	 */
	public static String executeMacro(String value) {
		if (Tools.isEmpty(value)) return value;

		value = Tools.replace(value, "{INSTALL_NAME}", getInstallName());
		value = Tools.replace(value, "{ROOT_PATH}", Tools.getRealPath("/"));
		if (value.contains("{ENVIRONMENT_NAME}")) {
			value = Tools.replace(value, "{ENVIRONMENT_NAME}", getEnvironmentName());
		}
		if (value.contains("{CLUSTER_NAME}")) {
			value = Tools.replace(value, "{CLUSTER_NAME}", getString("clusterMyNodeName"));
		}

		RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
		if (rb != null) {
			String domainName = rb.getDomain();
			value = Tools.replace(value, "{DOMAIN_NAME}", domainName);
			String domainAlias = MultiDomainFilter.getDomainAlias(domainName);
			value = Tools.replace(value, "{DOMAIN_ALIAS}", domainAlias);

			value = Tools.replace(value, "{HTTP_PROTOCOL}", rb.getHttpProtocol());
			value = Tools.replace(value, "{HTTP_PORT}", String.valueOf(rb.getHttpPort()));
			value = Tools.replace(value, "{SERVER_NAME}", String.valueOf(rb.getServerName()));

			//hlavicky
			value = Tools.replace(value, "{HEADER_ORIGIN}", rb.getHeaderOrigin());
		}
		return value;
	}

	/**
	 * Detects the environment from the current request's server name, independently of its domain.
	 * Matches complete hostname tokens separated by dots, hyphens or underscores, optionally
	 * followed by a node number. Precedence is PROD, UAT, CIT, INT, TEST, DEMO, LOCAL, DEV;
	 * pre-production names belong to acceptance. Unknown hosts and missing requests use DEV.
	 *
	 * @return PROD, UAT, CIT, INT, TEST, DEMO, LOCAL or DEV
	 */
	public static String getEnvironmentName() {
		RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
		String serverName = rb == null ? null : rb.getServerName();
		if (serverName != null) {
			if (PRODUCTION_SERVER.matcher(serverName).find()) return "PROD";
			if (ACCEPTANCE_SERVER.matcher(serverName).find()) return "UAT";
			if (CUSTOMER_TEST_SERVER.matcher(serverName).find()) return "CIT";
			if (INTEGRATION_SERVER.matcher(serverName).find()) return "INT";
			if (TEST_SERVER.matcher(serverName).find()) return "TEST";
			if (DEMO_SERVER.matcher(serverName).find()) return "DEMO";
			if (LOCAL_SERVER.matcher(serverName).find()) return "LOCAL";
		}
		return "DEV";
	}

	public static String getString(String constName, String defaultValue) {
		String value = getString(constName);
		if (Tools.isEmpty(value))
			return defaultValue;
		return value;
	}

	/**
	 * Returns coma separated value as Array
	 * @param name - configuration name
	 * @return
	 */
	public static String[] getArray(String name) {
		String[] arr = Tools.getTokens(Constants.getString(name), ",\n");
		return arr;
	}

	/**
	 * Sets the string attribute of the Constants class
	 *
	 * @param constName The new string value
	 * @param VALUE     The new string value
	 */
	public static void setString(String constName, String VALUE) {
		// Logger.println(this,"Constants: setString(" + dbName + ", " + constName + ",
		// " + VALUE + ")");
		try {
			if (constName != null && constName.length() > 1) {
				constantsMap.put(constName, VALUE);
			}
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
			Logger.println(Constants.class, "    -> set failed (const=" + constName + ", value="+VALUE+")");
		}
	}

	/**
	 * Gets the string attribute of the Constants class
	 *
	 * @param constName Description of the Parameter
	 * @return The string value
	 */
	public static boolean getBoolean(String constName) {
		constName = getConstantNameDomainAlias(constName);
		// skus ziskat hodnotu z hashtable
		try {
			if (constName != null && constName.length() > 1) {
				Object obj = constantsMap.get(constName);
				if (obj != null) {
					if (obj instanceof Boolean) {
						// Logger.println(this,"Constants.getBoolean(" + dbName + ", " + constName + ")
						// = " + ((Boolean) obj).booleanValue());
						return (((Boolean) obj).booleanValue());
					} else if (obj instanceof String) {
						return "true".equals(obj) || "yes".equals(obj);
					} else {
						Logger.println(Constants.class, constName + " HODNOTA NIE JE BOOLEAN");
					}
				}
				if ("loggingInMemoryEnabled".equals(constName)==false) Logger.debug(Constants.class, "Constants.getBoolean NOT FOUND (" + constName + ") = DEFAULT_VALUE (false)");
			}
			// Logger.println(this,"Constants.getBoolean(" + dbName + ", " + constName + ")
			// = DEFAULT_VALUE (" + DEFAULT_VALUE + ")");
			return (false);
		} catch (Exception ex) {
			Logger.println(Constants.class, "Constants.getBoolean FAILED (" + constName + ") = DEFAULT_VALUE (false)");
			sk.iway.iwcm.Logger.error(ex);
		}
		return (false);
	}

	/**
	 * Sets the string attribute of the Constants class
	 *
	 * @param constName The new string value
	 * @param VALUE     The new string value
	 */
	public static void setBoolean(String constName, boolean VALUE) {
		// Logger.println(this,"Constants: setBoolean(" + dbName + ", " + constName + ",
		// " + VALUE + ")");
		try {
			if (constName != null && constName.length() > 1) {
				constantsMap.put(constName, Boolean.valueOf(VALUE));
			}
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
			Logger.println(Constants.class, "    -> set failed (const=" + constName + ")");
		}
	}

	public static void setBoolean(String constName, String VALUE) {
		boolean val = false;
		if ("yes".equals(VALUE) || "true".equals(VALUE)) {
			val = true;
		}
		setBoolean(constName, val);
	}

	private static jakarta.servlet.ServletContext servletContext = null;

	public static void setServletContext(jakarta.servlet.ServletContext newServletContext) {
		servletContext = newServletContext;
	}

	public static jakarta.servlet.ServletContext getServletContext() {
		return servletContext;
	}

	public static boolean deleteConstant(String name) {
		boolean result = false;
		if (constantsMap.containsKey(name)) {
			result = true;
			constantsMap.remove(name);
		}
		return (result);
	}

	public static boolean containsKey(String key) {
		return constantsMap.containsKey(key);
	}

	public static List<ConfDetails> getAllValues() {
		return allValues;
	}

	public static List<String> getAllKeys() {
		return new ArrayList<>(constantsMap.keySet());
	}

	/**
	 * Nastavi/prepise novu konfiguracnu hodnotu do listu
	 *
	 * @param conf
	 */
	public static void setAllValues(ConfDetails conf) {
		try {
			// nastav datum zmeny
			conf.setDateChanged(new Date());

			// prehladaj na hodnotu a zmaz ju, potom pridaj
			for (int i = 0; i < allValues.size(); i++) {
				if (allValues.get(i).getName().equals(conf.getName())) {
					allValues.set(i, conf);
					return;
				}
			}
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
		}
		allValues.add(conf);
	}

	public static void setInstallName(String installName) {
		Constants.INSTALL_NAME = installName;
	}

	public static String getInstallName() {
		if (Constants.getBoolean("multiDomainUseAliasAsInstallName")) {
			String domainAlias = MultiDomainFilter.getDomainAlias(CloudToolsForCore.getDomainName());
			if (Tools.isNotEmpty(domainAlias)) {
				return domainAlias;
			}
		} else if (Constants.getBoolean("constantsAliasSearch")) {
			return getString("installName");
		}

		return Constants.INSTALL_NAME;
	}

	public static String getLogInstallName() {
		return getString("logInstallName");
	}

	/**
	 * k zadanemu menu konstanty prida prefix domeny (iba ak je tato nova konstanta
	 * ulozena v hashtabulke, inak vrati orginalne meno).
	 * Da sa vypnut pomocou constantsAliasSearch (prejavy sa az po restarte)
	 *
	 * @param name
	 * @return
	 */
	private static String getConstantNameDomainAlias(String name) {
		if (isConstantsAliasSearch() == false || name == null)
			return name;

		// kvoli performance, toto nemoze byt prefixovane
		if ("multiDomainUseAliasAsInstallName".equals(name) || "constantsAliasSearch".equals(name)
				|| "syncExportStorageDir".equals(name) || "luceneIndexDir".equals(name) || name.startsWith("multiDomainAlias:"))
			return name;

		// multiDomainAlias - pouziva sa v MultiDomainFilter.getDomainAlias
		if (Tools.isNotEmpty(name)) {
			RequestBean requestBean = SetCharacterEncodingFilter.getCurrentRequestBean();
			if (requestBean != null && Tools.isNotEmpty(requestBean.getDomain())) {
				String domainAlias = MultiDomainFilter.getDomainAlias(requestBean.getDomain());
				if (Tools.isEmpty(domainAlias)) {
					domainAlias = requestBean.getDomain();
				}
				if (Tools.isNotEmpty(domainAlias)) {
					String nameWithAlias = domainAlias + "-" + name;
					// ak taky zaznam s aliasom v hashtabulke existuje, tak sa vrati jeho meno, inak
					// vrati defaultne meno
					if (constantsMap.get(nameWithAlias) != null)
						name = nameWithAlias;
				}
			}
		}
		return name;
	}

	public static boolean isConstantsAliasSearch() {
		return CONSTANTS_ALIAS_SEARCH;
	}

	public static void setConstantsAliasSearch(boolean constantsAliasSearch) {
		// nastavenim constantsAliasSearch na true
		CONSTANTS_ALIAS_SEARCH = constantsAliasSearch;
	}

	/**
	 * Gets description of constant
	 *
	 * @param constName Name of the constant
	 * @return The string value
	 */
	public static String getDescription(String constName) {
		String description = "";

		for (ConfDetails conf : allValues) {
			if (conf.getName().equals(constName)) {
				description = conf.getDescription();
				break;
			}
		}

		return description;
	}

	/**
	 * Gets type of constant value
	 *
	 * @param constName Name of the constant
	 * @return The string value (integer, string, boolean)
	 */
	public static String getConstType(String constName) {
		String value = getString(constName);
		if (Tools.isNotEmpty(value)) {
			try {
				Integer.parseInt(value);
				return "integer";
			} catch (Exception e) {
				// nieje integer
				if ("true".equals(value) || "false".equals(value))
					return "boolean";
				return "string";
			}
		}
		return "";
	}

	/**
	 * Vrati hodnotu konstanty skonvertovanu do hashtabulky, format zapisu konf.
	 * premennej je
	 * kluc1|hodnota1
	 * kluc2|hodnota2
	 * kluc3|hodnota3
	 *
	 * @param name
	 * @return
	 */
	public static Map<String, String> getHashtable(String name) {
		Map<String, String> table = new Hashtable<>();

		try {
			String value = Constants.getString(name);

			String[] values = Tools.getTokens(value, "\n");
			if (values != null && values.length > 0) {
				for (String pair : values) {
					if (Tools.isEmpty(pair))
						continue;
					String[] pairArray = pair.split("\\|");
					if (pairArray == null || pairArray.length != 2)
						continue;

					table.put(pairArray[0], pairArray[1]);
				}
			}
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
		}
		return table;
	}
}
