# Databázový používateľ s právami iba na čítanie

V režime [cluster](README.md#cluster) môžete pre verejne dostupný uzol zvýšiť bezpečnosť nastavením databázového používateľa s právami iba na čítanie vybraných (citlivých) tabuliek. Okrem korektne nastavených práv na databázové tabuľky nastavte pre tento uzol nasledovné konfiguračné premenné:

- `clusterMyNodeType` - nastavte na `public`, aby tento uzol bežal bez administrácie a obmedzil niektoré zápisy do tabuliek.
- `monitoringEnableCountUsersOnAllNodes` - nastavte na `false` aby nedochádzalo k zápisu do tabuľky s konfiguráciou. Viac v [monitoringu servera](../../sysadmin/monitoring/README.md).

## Viackrokové formuláre

Na uzle s nastavením `clusterMyNodeType=public` WebJET nezapisuje pomocné počítadlá zobrazení a pokusov o odoslanie do tabuľky `form_settings` ani počítadlá validačných chýb položiek do tabuľky `form_items`. Tým sa pri databázovom používateľovi s obmedzenými právami zachová zobrazenie, validácia a odoslanie formulára bez potreby povoliť zápis do týchto tabuliek.

Odpovede sa naďalej ukladajú do tabuľky `forms`, preto musí mať databázový používateľ verejného uzla práva `INSERT` a `UPDATE`, ako uvádzajú príklady nižšie. Návštevy verejného uzla sa nezapočítajú do [priebežných počítadiel štatistiky viackrokového formulára](../../redactor/apps/multistep-form/stat.md#súhrnné-štatistiky).

## Práva na tabuľky

Príklad nastavenia práv pre používateľa `WEB_WJ_APP` s právami iba na čítanie pre Oracle databázu. Používateľ `WEB_WJ` je používateľ s plnými právami a vlastník schémy s dátami.

```sql
GRANT EXECUTE ON CREATE_STAT_TABLE TO WEB_WJ_APP;

----
GRANT SELECT, UPDATE, INSERT ON ADMINLOG_NOTIFY TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON ADMIN_MESSAGE TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON ALARM_ACTION TO WEB_WJ_APP;
GRANT SELECT ON BANNER_BANNERS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON BANNER_STAT_CLICKS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON BANNER_STAT_VIEWS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON BANNER_STAT_VIEWS_DAY TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON BASKET_INVOICE TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON BASKET_INVOICE_PAYMENTS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON BASKET_ITEM TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON BAZAR_ADVERTISEMENTS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON BAZAR_GROUPS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CACHE TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CALENDAR TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CALENDAR_INVITATION TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CALENDAR_NAME_IN_YEAR TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CALENDAR_TYPES TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CAPTCHA_DICTIONARY TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CHAT_ROOMS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CLUSTER_MONITORING TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CLUSTER_REFRESHER TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CONTACT TO WEB_WJ_APP;
GRANT SELECT ON CRONTAB TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON CUSTOMER_REVIEWS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON DICTIONARY TO WEB_WJ_APP;
GRANT SELECT ON DIRPROP TO WEB_WJ_APP;
GRANT SELECT ON DOC_ATR TO WEB_WJ_APP;
GRANT SELECT ON DOC_ATR_DEF TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON DOC_SUBSCRIBE TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON DOCUMENT_FORUM TO WEB_WJ_APP;
GRANT SELECT ON DOCUMENT_NOTES TO WEB_WJ_APP;
GRANT SELECT, UPDATE ON DOCUMENTS TO WEB_WJ_APP;
GRANT SELECT ON DOCUMENTS_HISTORY TO WEB_WJ_APP;
GRANT SELECT, UPDATE ON DOMAIN_LIMITS TO WEB_WJ_APP;
GRANT SELECT ON DOMAIN_REDIRECTS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON EMAILS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON EMAILS_CAMPAIN TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON EMAILS_STAT_CLICK TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON EMAILS_UNSUBSCRIBED TO WEB_WJ_APP;
GRANT SELECT ON ENUM_COUNTRY TO WEB_WJ_APP;
GRANT SELECT ON EXPORT_DAT TO WEB_WJ_APP;
GRANT SELECT ON FILE_ARCHIV TO WEB_WJ_APP;
GRANT SELECT ON FILE_ATR TO WEB_WJ_APP;
GRANT SELECT ON FILE_ATR_DEF TO WEB_WJ_APP;
GRANT SELECT ON FILE_HISTORY TO WEB_WJ_APP;
GRANT SELECT ON FORM_ATTRIBUTES TO WEB_WJ_APP;
GRANT SELECT ON FORM_FILE_RESTRICTIONS TO WEB_WJ_APP;
GRANT SELECT ON FORM_REGULAR_EXP TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON FORMS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON FORMS_ARCHIVE TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON FORUM TO WEB_WJ_APP;
GRANT SELECT ON GALLERY TO WEB_WJ_APP;
GRANT SELECT ON GALLERY_DIMENSION TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON GIS TO WEB_WJ_APP;
GRANT SELECT ON GROUPS TO WEB_WJ_APP;
GRANT SELECT ON GROUPS_APPROVE TO WEB_WJ_APP;
GRANT SELECT ON GROUPS_SCHEDULER TO WEB_WJ_APP;
GRANT SELECT ON INQUIRY TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON INQUIRY_ANSWERS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON INQUIRY_USERS TO WEB_WJ_APP;
GRANT SELECT ON INSERT_SCRIPT TO WEB_WJ_APP;
GRANT SELECT ON INSERT_SCRIPT_DOC TO WEB_WJ_APP;
GRANT SELECT ON INSERT_SCRIPT_GR TO WEB_WJ_APP;

GRANT SELECT ON MEDIA TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON MONITORING TO WEB_WJ_APP;
GRANT SELECT ON MULTIGROUP_MAPPING TO WEB_WJ_APP;
GRANT SELECT ON PEREX_GROUP_DOC TO WEB_WJ_APP;
GRANT SELECT ON PEREX_GROUPS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON PKEY_GENERATOR TO WEB_WJ_APP;
GRANT SELECT ON PROXY TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON QUESTIONS_ANSWERS TO WEB_WJ_APP;
GRANT SELECT ON QUIZ TO WEB_WJ_APP;
GRANT SELECT ON QUIZ_ANSWERS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON QUIZ_QUESTIONS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON RATING TO WEB_WJ_APP;

GRANT SELECT, UPDATE, INSERT ON SEO_BOTS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON SEO_GOOGLE_POSITION TO WEB_WJ_APP;
GRANT SELECT ON SEO_KEYWORDS TO WEB_WJ_APP;

GRANT SELECT, UPDATE, INSERT ON SMS_ADDRESSBOOK TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON SMS_LOG TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON SMS_TEMPLATE TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON STAT_ERROR TO WEB_WJ_APP;

GRANT SELECT, UPDATE, INSERT, DELETE ON STAT_FROM TO WEB_WJ_APP;

GRANT SELECT, UPDATE, INSERT ON STAT_KEYS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON STAT_SEARCHENGINE TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON STAT_USERLOGON TO WEB_WJ_APP;

GRANT SELECT, UPDATE, INSERT ON STOPWORD TO WEB_WJ_APP;
GRANT SELECT ON TEMPLATES TO WEB_WJ_APP;

GRANT SELECT, UPDATE, INSERT ON TODO TO WEB_WJ_APP;
GRANT SELECT ON URL_REDIRECT TO WEB_WJ_APP;
GRANT SELECT ON USER_ALARM TO WEB_WJ_APP;
GRANT SELECT ON USER_DISABLED_ITEMS TO WEB_WJ_APP;
GRANT SELECT ON USER_GROUPS TO WEB_WJ_APP;
GRANT SELECT ON USER_GROUP_VERIFY TO WEB_WJ_APP;
GRANT SELECT ON USER_PERM_GROUPS TO WEB_WJ_APP;
GRANT SELECT ON USER_PERM_GROUPS_PERMS TO WEB_WJ_APP;
GRANT SELECT, UPDATE ON USERS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT, DELETE ON USER_SETTINGS TO WEB_WJ_APP;

GRANT SELECT ON USERS_IN_PERM_GROUPS TO WEB_WJ_APP;
GRANT SELECT, UPDATE, INSERT ON WEBJET_ADMINLOG TO WEB_WJ_APP;
GRANT SELECT ON WEBJET_CONF TO WEB_WJ_APP;
GRANT SELECT  ON WEBJET_CONF_PREPARED TO WEB_WJ_APP;
GRANT SELECT ON WEBJET_DB TO WEB_WJ_APP;
GRANT SELECT ON WEBJET_MODULES TO WEB_WJ_APP;
GRANT SELECT ON WEBJET_PROPERTIES TO WEB_WJ_APP;
-----

BEGIN
  FOR x IN
   (SELECT 'GRANT SELECT, UPDATE, INSERT, DELETE ON ' || table_name || ' TO WEB_WJ_APP' AS grant_code
    FROM all_tables
    WHERE owner = 'WEB_TB_WJ'
      AND table_name like 'STAT_VIEWS%')
  LOOP
    EXECUTE IMMEDIATE x.grant_code;
  END LOOP;

  FOR x IN
   (SELECT 'GRANT SELECT, UPDATE, INSERT, DELETE ON ' || table_name || ' TO WEB_WJ_APP' AS grant_code
    FROM all_tables
    WHERE owner = 'WEB_TB_WJ'
      AND table_name like 'STAT_ERROR%')
  LOOP
    EXECUTE IMMEDIATE x.grant_code;
  END LOOP;

  FOR x IN
   (SELECT 'GRANT SELECT, UPDATE, INSERT, DELETE ON ' || table_name || ' TO WEB_WJ_APP' AS grant_code
    FROM all_tables
    WHERE owner = 'WEB_TB_WJ'
      AND table_name like 'STAT_FROM%')
  LOOP
    EXECUTE IMMEDIATE x.grant_code;
  END LOOP;


END;

```

Príklad pre MariaDB, meno schémy je `webjetcms_web`, používateľ s právami na čítanie je `webjetcms_web_ro`:

```sql
GRANT SELECT ON webjetcms_web.* TO 'webjetcms_web_ro'@'%';

GRANT INSERT, UPDATE ON webjetcms_web._adminlog_ TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.banner_stat_clicks TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.banner_stat_views TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.banner_stat_views_day TO 'webjetcms_web_ro'@'%';

GRANT INSERT, UPDATE, DELETE ON webjetcms_web.basket_invoice TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.basket_invoice_payments TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.basket_item TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.bazar_advertisements TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.bazar_groups TO 'webjetcms_web_ro'@'%';

GRANT INSERT, UPDATE, DELETE ON webjetcms_web.cache TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.calendar TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.calendar_invitation TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.captcha_dictionary TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.cluster_monitoring TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.cluster_refresher TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.contact TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.customer_reviews TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.document_forum TO 'webjetcms_web_ro'@'%';
GRANT UPDATE ON webjetcms_web.documents TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.emails TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.emails_stat_click TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.emails_unsubscribed TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.forms TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.forum TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.inquiry_answers TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.inquiry_users TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.monitoring TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.pkey_generator TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.questions_answers TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.rating TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.seo_bots TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.stat_error TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE, DELETE ON webjetcms_web.stat_from TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.stat_keys TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.stat_searchengine TO 'webjetcms_web_ro'@'%';
GRANT INSERT, UPDATE ON webjetcms_web.stat_userlogon TO 'webjetcms_web_ro'@'%';

SET SESSION group_concat_max_len = 1048576;
SET @sql := (SELECT GROUP_CONCAT(CONCAT('GRANT INSERT, UPDATE, DELETE ON `', table_schema, '`.`', table_name, '` TO "webjetcms_web_ro"@"%"') SEPARATOR '|') FROM information_schema.tables WHERE table_schema = 'webjetcms_web' AND (table_name LIKE 'stat_error%' OR table_name LIKE 'stat_from%' OR table_name LIKE 'stat_views%' OR table_name LIKE 'stat_clicks%'));
SET @proc_stmt := CONCAT('CREATE OR REPLACE PROCEDURE webjetcms_web.tmp_stat_grant() BEGIN ', REPLACE(@sql, '|', CHAR(59, 32)), CHAR(59, 32), ' END');
EXECUTE IMMEDIATE @proc_stmt;
CALL webjetcms_web.tmp_stat_grant();
DROP PROCEDURE IF EXISTS webjetcms_web.tmp_stat_grant;
```

## Oracle

Pre Oracle databázu je potrebné vytvoriť `trigger` pre zmenu schémy po prihlásení a nastaviť procedúru pre vytvorenie štatistických tabuliek.

```sql
CREATE OR REPLACE TRIGGER WEB_WJ_APP.tgg_after_logon
AFTER LOGON ON WEB_WJ_APP.SCHEMA
DECLARE
BEGIN
  EXECUTE IMMEDIATE 'ALTER SESSION SET current_schema = WEB_WJ';
END;

CREATE OR REPLACE PROCEDURE create_stat_table (
  iName VARCHAR2,
  iSuffix VARCHAR2
)
IS
  lv_table VARCHAR(4000);
  lv_table_name VARCHAR(50);
  lv_sequence VARCHAR(1000);
  lv_trigger VARCHAR(1000);
  lv_index VARCHAR(1000);
BEGIN
  -- check suffix (start with "_" then numbers and "_" only)
  IF NOT REGEXP_LIKE(iSuffix, '^_+[0-9_]*$') THEN
    RAISE_APPLICATION_ERROR(-20001, 'Invalid suffix');
    RETURN;
  END IF;

  IF (UPPER(iName) = 'STAT_ERROR') THEN
    lv_table_name := 'stat_error' || iSuffix;
    lv_table := 'CREATE TABLE ' || lv_table_name || '( ' ||
                ' year INTEGER NOT NULL,' ||
                ' week INTEGER NOT NULL,' ||
                ' url nvarchar2(255),' ||
                ' query_string nvarchar2(255),' ||
                ' count INTEGER DEFAULT 0,' ||
                ' browser_ua_id INTEGER DEFAULT 0,' ||
                ' domain_id INTEGER DEFAULT 0' ||
                ')';
    lv_index := 'CREATE INDEX IX_ywse' || iSuffix || ' ON ' || lv_table_name || ' (year, week)';
    lv_sequence := NULL;
    lv_trigger := NULL;
  ELSIF (UPPER(iName) = 'STAT_FROM') THEN
    lv_table_name := 'stat_from' || iSuffix;
    lv_table := 'CREATE TABLE ' || lv_table_name || '( ' ||
                ' from_id INTEGER NOT NULL,' ||
                ' browser_id INTEGER,' ||
                ' session_id INTEGER,' ||
                ' referer_server_name nvarchar2(255),' ||
                ' referer_url nvarchar2(255),' ||
                ' from_time DATE,' ||
                ' doc_id INTEGER,' ||
                ' group_id INTEGER NOT NULL,' ||
                ' CONSTRAINT pk_stat_from' || iSuffix || ' PRIMARY KEY (from_id)' ||
                ')';
    lv_index := NULL;
    lv_sequence := 'CREATE SEQUENCE S_stat_from' || iSuffix || ' START WITH 1';
    lv_trigger := 'CREATE TRIGGER T_stat_from' || iSuffix || CHR(13) || CHR(10) ||
                  'BEFORE INSERT ON ' || lv_table_name || CHR(13) || CHR(10) ||
                  'FOR EACH ROW ' || CHR(13) || CHR(10) ||
                  'DECLARE ' || CHR(13) || CHR(10) ||
                  '  val INTEGER; ' || CHR(13) || CHR(10) ||
                  'BEGIN ' || CHR(13) || CHR(10) ||
                  '  IF :new.from_id IS NULL THEN ' || CHR(13) || CHR(10) ||
                  '    SELECT S_stat_from' || iSuffix || '.nextval into val FROM dual; ' || CHR(13) || CHR(10) ||
                  '    :new.from_id:= val; ' || CHR(13) || CHR(10) ||
                  '  END IF; ' || CHR(13) || CHR(10) ||
                  'END;';
  ELSIF (UPPER(iName) = 'STAT_SEARCHENGINE') THEN
    lv_table_name := 'stat_searchengine' || iSuffix;
    lv_table := 'CREATE TABLE ' || lv_table_name || '( ' ||
                ' search_date date NOT NULL, ' ||
                ' server nvarchar2(16) NOT NULL, ' ||
                ' query nvarchar2(64) NOT NULL, ' ||
                ' doc_id integer NOT NULL, ' ||
                ' remote_host nvarchar2(255), ' ||
                ' group_id integer NOT NULL' ||
                ')';
    lv_index := NULL;
    lv_sequence := NULL;
    lv_trigger := NULL;
  ELSIF (UPPER(iName) = 'STAT_VIEWS') THEN
    lv_table_name := 'stat_views' || iSuffix;
    lv_table := 'CREATE TABLE ' || lv_table_name || '( ' ||
                ' view_id INTEGER NOT NULL, ' ||
                ' browser_id INTEGER, ' ||
                ' session_id INTEGER, ' ||
                ' doc_id INTEGER, ' ||
                ' last_doc_id INTEGER, ' ||
                ' view_time DATE NULL, ' ||
                ' group_id INTEGER, ' ||
                ' last_group_id INTEGER, ' ||
                ' browser_ua_id INTEGER, ' ||
                ' platform_id INTEGER, ' ||
                ' subplatform_id INTEGER, ' ||
                ' country VARCHAR(4), ' ||
                ' CONSTRAINT pk_stat_views' || iSuffix || ' PRIMARY KEY (view_id)' ||
                ')';
    lv_index := NULL;
    lv_sequence := 'CREATE SEQUENCE S_stat_views' || iSuffix || ' START WITH 1';
    lv_trigger := 'CREATE TRIGGER T_stat_views' || iSuffix || CHR(13) || CHR(10) ||
                  'BEFORE INSERT ON ' || lv_table_name || CHR(13) || CHR(10) ||
                  'FOR EACH ROW ' || CHR(13) || CHR(10) ||
                  'DECLARE ' || CHR(13) || CHR(10) ||
                  '  val INTEGER; ' || CHR(13) || CHR(10) ||
                  'BEGIN ' || CHR(13) || CHR(10) ||
                  '  IF :new.view_id IS NULL THEN ' || CHR(13) || CHR(10) ||
                  '    SELECT S_stat_views' || iSuffix || '.nextval into val FROM dual; ' || CHR(13) || CHR(10) ||
                  '    :new.view_id:= val; ' || CHR(13) || CHR(10) ||
                  '  END IF; ' || CHR(13) || CHR(10) ||
                  'END;';
  ELSIF (UPPER(iName) = 'STAT_CLICKS') THEN
    lv_table_name := 'stat_clicks' || iSuffix;
    lv_table := 'CREATE TABLE ' || lv_table_name || '( ' ||
                ' stat_click_id INT NOT NULL, ' ||
                ' event_id CHAR(32), domain_name VARCHAR(255), ' ||
                ' viewport_width INT DEFAULT 1920 NOT NULL, ' ||
                ' coordinate_mode INT DEFAULT 0 NOT NULL, ' ||
                ' source_viewport_width INT DEFAULT 0 NOT NULL, ' ||
                ' count INT DEFAULT 1 NOT NULL, ' ||
                ' document_id INTEGER, ' ||
                ' x INTEGER, ' ||
                ' y INTEGER, ' ||
                ' day_of_month INTEGER' ||
                ')';
    lv_index := 'CREATE INDEX to_document_' || iSuffix || ' ON ' || lv_table_name || ' (document_id)';
    lv_sequence := 'CREATE SEQUENCE S_stat_clicks' || iSuffix || ' START WITH 1';
    lv_trigger := 'CREATE TRIGGER T_stat_clicks' || iSuffix || CHR(13) || CHR(10) ||
                  'BEFORE INSERT ON ' || lv_table_name || CHR(13) || CHR(10) ||
                  'FOR EACH ROW ' || CHR(13) || CHR(10) ||
                  'DECLARE ' || CHR(13) || CHR(10) ||
                  '  val INTEGER; ' || CHR(13) || CHR(10) ||
                  'BEGIN ' || CHR(13) || CHR(10) ||
                  '  IF :new.stat_click_id IS NULL THEN ' || CHR(13) || CHR(10) ||
                  '    SELECT S_stat_clicks' || iSuffix || '.nextval into val FROM dual; ' || CHR(13) || CHR(10) ||
                  '    :new.stat_click_id:= val; ' || CHR(13) || CHR(10) ||
                  '  END IF; ' || CHR(13) || CHR(10) ||
                  'END;';
  ELSE
    RAISE_APPLICATION_ERROR(-20001, 'Invalid table name');
    RETURN;
  END IF;

  IF (lv_table IS NOT NULL) THEN
    EXECUTE IMMEDIATE lv_table;
    EXECUTE IMMEDIATE 'GRANT SELECT, UPDATE, INSERT, DELETE ON ' || lv_table_name || ' TO WEB_WJ_APP';
  END IF;

  IF (lv_index IS NOT NULL) THEN
    EXECUTE IMMEDIATE lv_index;
  END IF;

  IF (UPPER(iName) = 'STAT_CLICKS') THEN
    EXECUTE IMMEDIATE 'CREATE INDEX hm_id' || iSuffix || ' ON ' || lv_table_name || ' (stat_click_id)';
    EXECUTE IMMEDIATE 'CREATE UNIQUE INDEX hm_event' || iSuffix || ' ON ' || lv_table_name || ' (event_id)';
    EXECUTE IMMEDIATE 'CREATE INDEX hm_page_v2' || iSuffix || ' ON ' || lv_table_name ||
                      ' (domain_name, document_id, coordinate_mode, viewport_width, day_of_month)';
  END IF;

  IF (lv_sequence IS NOT NULL) THEN
    EXECUTE IMMEDIATE lv_sequence;
  END IF;

  IF (lv_trigger IS NOT NULL) THEN
    EXECUTE IMMEDIATE lv_trigger;
  END IF;

END;
```
