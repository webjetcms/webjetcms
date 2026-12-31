package sk.iway.iwcm;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.http.conn.util.PublicSuffixMatcherLoader;

import sk.iway.iwcm.components.crypto.Rijndael;
import sk.iway.iwcm.dmail.Sender;
import sk.iway.iwcm.doc.DebugTimer;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.helpers.DataSanitizer;
import sk.iway.iwcm.i18n.IwayProperties;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.FileCache;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.io.s3.S3Path;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.ConstantsV9;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.UpdateDatabase;
import sk.iway.iwcm.system.cluster.ClusterDB;
import sk.iway.iwcm.system.cluster.ClusterRefresher;
import sk.iway.iwcm.system.cron.CronDB;
import sk.iway.iwcm.system.cron.CronFacade;
import sk.iway.iwcm.system.cron.CronTask;
import sk.iway.iwcm.system.cron.WebjetDatabaseTaskSource;
import sk.iway.iwcm.system.fulltext.lucene.LuceneIndexStorage;
import sk.iway.iwcm.system.proxy.WebJETProxySelector;
import sk.iway.iwcm.system.spring.SpringAppInitializer;
import sk.iway.iwcm.users.UserGroupsDB;
/**
 *  Inicializacia systemu, nastavenie databazy, overenie licencie
 *
 *@Title        WebJET
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2002
 *@author       $Author: jeeff $
 *@version      $Revision: 1.28 $
 *@created      Nedela, 2002, jun 9
 *@modified     $Date: 2004/03/22 08:09:03 $
 */
//@WebServlet(name = "iwcminit", urlPatterns = {"/init"}, loadOnStartup = 1)
public class InitServlet extends HttpServlet
{
	/**
	 * Comment for <code>serialVersionUID</code>
	 */
	private static final long serialVersionUID = 3175770407979840865L;

	private static String actualVersion = "{major.number}.{minor.number} {build.date}";

	private static final int DOMAIN_LEN = 10;
	private static final int ADDITIONAL_DOMAIN_LEN = 16;

	private static String[] domain = null;

	private static boolean valid = false;

	private static int licenseId = -1;

	private static volatile boolean webjetInitialized = false;
	private static boolean webjetConfigured = false;
	private static boolean springInitialized = false;

	private static final Date SERVER_START_DATETIME = new Date();

	private static transient ClusterRefresher clusterRefresher = null;

	private static String contextDbName = null;

	/**
	 *  Description of the Method
	 *
	 *@exception  ServletException  Description of the Exception
	 */
	@Override
	public void init() throws ServletException
	{
		//not used anymore, initialized from spring on start
		if (isSpringInitialized()) {

			UpdateDatabase.updateWithSpringInitialized();
			try {
				S3Path.initializeDirectories();
			} catch (RuntimeException ex) {
				Logger.error(InitServlet.class, "Cannot initialize configured S3 directories", ex);
			}
			clusterRefresher = new ClusterRefresher();
			setWebjetInitialized();

			// Startup jobs can render pages and need a fully initialized WebJET.
			try
			{
				SpringAppInitializer.dtDiff("Starting cron");

				CronFacade cf = CronFacade.getInstance();
				cf.setTaskSource(new WebjetDatabaseTaskSource());
				cf.start();

				//spustim tie ktore sa maju spustit hned po starte
				List<CronTask> startupTasks = CronDB.getCronTasksRunAtStartup();
				String clusterNodeName = Constants.getString("clusterMyNodeName");
				if(startupTasks != null)
				{
					//cron cluster node type as all-public / all-admin
					String cronNodeType = CronDB.getCronNodeType();

					for(CronTask t : startupTasks)
					{
						if(ClusterDB.isServerRunningInClusterMode()==false || "all".equals(t.getClusterNode()) || clusterNodeName.equals(t.getClusterNode()) || cronNodeType.equals(t.getClusterNode()))
						{
							try
							{
								Logger.println(InitServlet.class, "Running cron job {"+t.getId()+"} "+t.getTask()+", clusterNode="+t.getClusterNode()+", params="+t.getParams());
								cf.runSimpleTaskOnce(t);
							}
							catch (Exception e)
							{
								sk.iway.iwcm.Logger.error(e);
							}
						}
					}
				}
			}
			catch (Exception e)
			{
				sk.iway.iwcm.Logger.error(e);
			}

			SpringAppInitializer.dtDiff("WebJET INIT DONE");

			Logger.println(InitServlet.class,"---------------- INIT DONE, version: "+InitServlet.getActualVersionLong()+" --------------");
		}
	}

	public static boolean initializeWebJET(DebugTimer dt, ServletContext servletContext) {

		//toto musime setnut - inak nebude fungovat Tools.getRealPath pri inite Spring komponent
		Constants.setServletContext(servletContext);

		Logger.debug(InitServlet.class,"init start");
		setContextDbName(servletContext.getInitParameter("webjetDbname"));
		Logger.debug(InitServlet.class,"contextDbName="+contextDbName);
		Constants.clearValues();
		//inicializuj casti pre nove verzie WebJETu
		ConstantsV9.clearValuesWebJet9();

		String dbName = getInitParameter("dbName", null, servletContext);
		//Constants.addDomains(dbName, domains);

		if (dbName == null || dbName.length() < 1)
		{
			dbName = "iwcm";
		}
		Logger.println(InitServlet.class, "dbName="+dbName);

		Logger.println(InitServlet.class, "-----------------------------------------------");
		Logger.println(InitServlet.class, "WebJET initializing, root: " + servletContext.getRealPath("/"));
		Logger.println(InitServlet.class, "");

		int days_remaining = 0;
		setLicenseId(-1);
		long licenseExpiryDate = 0;
		String modulesEnableList = null;

		//automaticke nastavenie JarPackaging ak existuje JAR subor (aby sa dala DB pouzivat aj pri standardnom vyvoji vo WJ)
		JarPackaging.initialize();

		Connection db_conn = null;
		try
		{
			//toto potrebujeme nastavit pred DB inicializaciou
			String mariaDbDefaultEngine = getInitParameter("mariaDbDefaultEngine", null, servletContext);
			if (Tools.isNotEmpty(mariaDbDefaultEngine)) Constants.setString("mariaDbDefaultEngine", mariaDbDefaultEngine);

			Logger.println(InitServlet.class,"Checking database connection: ");
			db_conn = DBPool.getConnection(dbName);
			if (db_conn == null)
			{
				Logger.println(InitServlet.class,"   Database connection: [FAILED]");
				Logger.println(InitServlet.class,"ERROR: Server halted (Database connection failed).");
				Logger.println(InitServlet.class,"For a new installation, restart with WEBJET_SETUP_ENABLED=true and a configured WEBJET_SETUP_TOKEN.");
				return false;
			}

			Logger.println(InitServlet.class,"   Database connection: [OK]");

			//String serverType = getInitParameter("serverType", db_conn);

			Map<String, String> databaseValues = getDatabaseValues(db_conn);

			db_conn.close();
			db_conn = null;

			try
			{
				//nastavenie proxy
				String proxyHost = getInitParameter("proxyHost", databaseValues, servletContext);

				if (proxyHost != null && proxyHost.length() > 1)
				{
					int proxyPort = Tools.getIntValue(getInitParameter("proxyPort", databaseValues, servletContext), 0);
					String proxyUser = getInitParameter("proxyUser", databaseValues, servletContext);
					String proxyPassword = getInitParameter("proxyPassword", databaseValues, servletContext);
					String proxyHostsException = getInitParameter("proxyHostsException", databaseValues, servletContext);
					String proxyHostHttps = getInitParameter("proxyHostHttps", databaseValues, servletContext);
					int proxyPortHttps = Tools.getIntValue(getInitParameter("proxyPortHttps", databaseValues, servletContext), 0);

					//ak mame prazdne pouzi rovnake ako pre http, ak chceme vypnut httpS proxy treba v konfigu nastavit host na X a port na 1, vtedy sa nepouzije
					if (Tools.isEmpty(proxyHostHttps)) proxyHostHttps = proxyHost;
					if (proxyPortHttps == 0) proxyPortHttps = proxyPort;

					WebJETProxySelector.initProxy(proxyHost, proxyPort, proxyUser, proxyPassword, proxyHostsException, proxyHostHttps, proxyPortHttps);
				}
			}
			catch (Exception ex)
			{
				sk.iway.iwcm.Logger.error(ex);
			}

			//testni kluc
			try
			{
				if (databaseValues.size() < 1) {
					Logger.println(InitServlet.class,"ERROR: not configured");
					webjetConfigured = false; //NOSONAR
					throw new Exception("Not configured");
				}
				webjetConfigured = true; //NOSONAR

				String license = getInitParameter("license", databaseValues, servletContext);

				if (license == null || license.length() < 10)
				{
					Logger.println(InitServlet.class,"ERROR: missing license");
					throw new Exception("Missing license");
				}

				//skontroluj licenciu
				if (license.length()>32)
				{
					//uprav podla udajov
					int pos = Tools.getIntValue(Character.toString(license.charAt(0)), -1);
					int len = Tools.getIntValue(Character.toString(license.charAt(1)), -1);
					if (len==-1)
					{
						if ('a'==license.charAt(1)) len=10;
						else if ('b'==license.charAt(1)) len=11;
						else if ('c'==license.charAt(1)) len=12;
						else if ('d'==license.charAt(1)) len=13;
						else if ('e'==license.charAt(1)) len=14;
						else if ('f'==license.charAt(1)) len=15;
						else if ('g'==license.charAt(1)) len=16;
						else if ('h'==license.charAt(1)) len=17;
						else if ('i'==license.charAt(1)) len=18;
						else if ('j'==license.charAt(1)) len=19;
						else if ('k'==license.charAt(1)) len=20;
						else if ('l'==license.charAt(1)) len=21;
						else if ('m'==license.charAt(1)) len=22;
						else if ('n'==license.charAt(1)) len=23;
					}
					if (pos < 1 || len < 1)
					{
						Logger.println(InitServlet.class,"ERROR: wrong license");
						throw new Exception();
					}
					//ziskaj podstring
					StringBuilder licData = new StringBuilder(license.substring(pos+2, pos+len+2));
					//Logger.println(InitServlet.class,"licData="+licData);

					//uprav license
					license = license.substring(2, pos+2) + license.substring(pos+len+2);
					//Logger.println(InitServlet.class,"license="+license);

					licData.append("                               ");
					if (licData.charAt(0)=='0') Constants.setString("wjVersion", "B");
					else if (licData.charAt(0)=='1') Constants.setString("wjVersion", "P");
					else if (licData.charAt(0)=='2') Constants.setString("wjVersion", "E");
					else if (licData.charAt(0)=='3') Constants.setString("wjVersion", "C");
					else if (licData.charAt(0)=='4') Constants.setString("wjVersion", "I");
					else if (licData.charAt(0)=='5') Constants.setString("wjVersion", "D");
					else if (licData.charAt(0)=='6') Constants.setString("wjVersion", "M");
					else if (licData.charAt(0)=='7') Constants.setString("wjVersion", "O");

					modulesEnableList = licData.substring(1).trim();
				}

				//dekoduj licenciu
				//Logger.println(InitServlet.class,"---->"+license);
				String decoded = decrypt(license);
				//Logger.println(InitServlet.class,"====>"+decoded);
				String[] domainDecoded = new String[1];
				domainDecoded[0] = decoded.substring(0, DOMAIN_LEN);

				if (domainDecoded[0].lastIndexOf('#') != -1)
				{
					domainDecoded[0] = domainDecoded[0].substring(domainDecoded[0].lastIndexOf('#') + 1);
				}
				setDomain(domainDecoded);

				decoded = align(decoded, 16, false);

				//dekoduj datum
				String s_date = decoded.substring(DOMAIN_LEN, DOMAIN_LEN + 3);

				String s_month = s_date.substring(0, 1);
				String s_year = "20" + s_date.substring(1);

				//Logger.println(InitServlet.class,"m="+s_month+" y="+s_year+" decoded="+decoded);

				int month;
				if (s_month.compareTo("A") == 0)
				{
					month = 10;
				}
				else if (s_month.compareTo("B") == 0)
				{
					month = 11;
				}
				else if (s_month.compareTo("C") == 0)
				{
					month = 12;
				}
				else
				{
					month = Integer.parseInt(s_month);
				}
				int year = Integer.parseInt(s_year);

				Calendar cal = Calendar.getInstance();

				long l_now = cal.getTime().getTime();

				cal.set(Calendar.YEAR, year);
				cal.set(Calendar.MONTH, month-1);
				cal.set(Calendar.DAY_OF_MONTH, 1);
				cal.set(Calendar.HOUR_OF_DAY, 23);
				cal.set(Calendar.MINUTE, 59);
				cal.set(Calendar.SECOND, 59);
				//cal.add(Calendar.DAY_OF_YEAR, -1);

				//InitServlet.calendarValidUntil = cal;

				SimpleDateFormat formatter = new SimpleDateFormat(Constants.getString("dateTimeFormat"));
				Logger.println(InitServlet.class,"License is valid until: " + formatter.format(cal.getTime()));

				licenseExpiryDate = cal.getTimeInMillis();

				long l_license = cal.getTime().getTime();

				long diff = l_license - l_now;

				if (diff < 0)
				{
					Logger.println(InitServlet.class,"ERROR: License is out of date, please contact\n  InterWay (www.interway.sk)\n  for new license.");
					return false;
				}

				days_remaining = (int) (diff / 86400000L);
				Logger.println(InitServlet.class,"Remaining: " + days_remaining + " days");

				if (days_remaining < 29)
				{
					Logger.println(InitServlet.class,"License will expire soon, please contact\n  InterWay (www.interway.sk)\n  for new license.");
				}

				String sLicId = decoded.substring(DOMAIN_LEN + 3);
				//dekoduj
				byte[] b = sLicId.getBytes();
				int i = b[2] - 32;
				int num = i * 4096;

				i = b[1] - 32;
				num = num + (i * 64);

				i = b[0] - 32;
				num = num + i;

				setLicenseId(num);

				//konektni sa na license server a over licenciu
				boolean serverValid = false;
				String serverDomain = "";
				int serverChalenge = -1;
				boolean connectSuccess = false;
				try
				{
					Logger.println(InitServlet.class,"Verifying license, please wait...");
					String pDocRoot = URLEncoder.encode(servletContext.getRealPath("/")+";"+dbName+";"+getInitParameter("installName", databaseValues, servletContext), "windows-1250");
					String urlStr = "https://license.interway.sk/verify.do?id=" + num + "&sdt=" + l_now + "&docRoot=" + pDocRoot;
					//System.out.println(urlStr);
					URL url = new URL(urlStr);

					URLConnection conn = url.openConnection();

					conn.setDoOutput(true);
					conn.setDefaultUseCaches(false);
					conn.setUseCaches(false);

					conn.setRequestProperty("Content-Type", "text/plain; charset=windows-1250");
					conn.setRequestProperty("Cache-Control", "no-cache");

					BufferedReader br = null;
					try
					{
						br = new BufferedReader(new InputStreamReader(conn.getInputStream(), Constants.FILE_ENCODING));
						String msg;
						while ((msg = br.readLine()) != null)
						{
							//System.out.println("SERVER RESPONSE: "+msg);

							if (msg.compareTo("valid=true") == 0)
							{
								serverValid = true;
								connectSuccess = true;
							}
							if (msg.startsWith("domain="))
							{
								serverDomain = msg.substring(7);
								connectSuccess = true;
							}
							if (msg.startsWith("chalenge="))
							{
								serverChalenge = Integer.parseInt(msg.substring(9));
								connectSuccess = true;
							}
						}
					}
					finally { if (br != null) br.close(); }
				}
				catch (Exception ex)
				{
					connectSuccess = false;
				}

				if (connectSuccess)
				{
					//over integritu kluca
					b = license.getBytes();
					int sum = 0;
					int len;
					len = b.length;

					for (i = 0; i < len; i++)
					{
						sum = sum + b[i];
					}

					//System.out.println("SERVER LEN="+len+" sum="+sum);

					if (sum != serverChalenge)
					{
						Logger.println(InitServlet.class,"ERROR: server challenge different!");
						throw new Exception();
					}

					if (!serverDomain.endsWith(InitServlet.domain[0]))
					{
						Logger.println(InitServlet.class,"ERROR: invalid domain!");
						throw new Exception();
					}

					if (serverValid == false)
					{
						Logger.println(InitServlet.class,"ERROR: license is invalid");
						throw new Exception();
					}
				}

				dt.diff("License is verifyied.");
				InitServlet.setValid(true);

				//nacitaj dalsie licencie, ak existuju
				String licenseDomains = getInitParameter("licenseDomains", databaseValues, servletContext);
				if (Tools.isNotEmpty(licenseDomains))
				{
					List<String> domainList = new ArrayList<>();
					domainList.add(domainDecoded[0]);
					String[] licenseDomainsArr = Tools.getTokens(licenseDomains, ",\n", true);
					for (String row : licenseDomainsArr)
					{
						try
						{
							String domainKey = row;
							if (domainKey.indexOf(":")>0) domainKey = domainKey.substring(domainKey.indexOf(":")+1); //NOSONAR
							if (Tools.isNotEmpty(domainKey))
							{
								decoded = decrypt(domainKey);
								if (Tools.isNotEmpty(decoded)) domainList.add(decoded);
							}
						} catch (Exception ex) {
							sk.iway.iwcm.Logger.error(InitServlet.class, "ERROR decoding license "+row+": "+ex.getMessage());
						}
					}
					domainDecoded = domainList.toArray(new String[0]);
					setDomain(domainDecoded);
				}

				for (i = 0; i<InitServlet.domain.length; i++)
				{
					Logger.println(InitServlet.class, "License domain: " + InitServlet.domain[i]);
				}
			}
			catch (Exception ex)
			{
				if ("Missing license".equals(ex.getMessage())) {
					//start as open source license
					Constants.setString("wjVersion", "O");
					InitServlet.setValid(true);

					Logger.println(InitServlet.class,"License: OpenSource/Community");

					String[] domainDecoded = new String[1];
					domainDecoded[0] = "";
					setDomain(domainDecoded);
				} else if ("Not configured".equals(ex.getMessage())) {
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"ERROR: Server not configured.");
					Logger.println(InitServlet.class,"For a new installation, restart with WEBJET_SETUP_ENABLED=true and a configured WEBJET_SETUP_TOKEN.");
					return false;
				} else {
					sk.iway.iwcm.Logger.error(ex);
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"ERROR: Server halted (license is not valid).");
					Logger.println(InitServlet.class,"Update license on http://localhost/wjerrorpages/setup/license");
					return false;
				}
			}

			String installName = getInitParameter("installName", databaseValues, servletContext);
			if (installName == null || installName.trim().length() < 1)
			{
				try
				{
					String path = servletContext.getRealPath("/");
					if (path != null)
					{
						File f = new File(path);
						installName = f.getName();
						installName = Tools.replace(installName, ".sk", "");
						installName = Tools.replace(installName, ".cz", "");
						installName = Tools.replace(installName, ".com", "");
						installName = Tools.replace(installName, "www.", "");
					}
				}
				catch (Exception ex)
				{
					sk.iway.iwcm.Logger.error(ex);
				}
				Logger.println(InitServlet.class,"guesing install name: "+installName);
			}

			dt.diff("Before loadConstants");
			loadConstants(databaseValues, servletContext);
			dt.diff("After loadConstants");

			if ("O".equals(Constants.getString("wjVersion"))==false) {
				Constants.setString("amchartLicense", ConfDB.tryDecrypt("encr"+"ypted:f4a06"+"45be29a4d976"+"9f5f8683d106619"));
			}

			String clusterMyNodeName = getInitParameter("clusterMyNodeName", null, servletContext);
			int webjetNodeId = Tools.getIntValue(System.getProperty("webjetNodeId"), -1);
			if (webjetNodeId==-1) webjetNodeId = Tools.getIntValue(System.getenv("webjetNodeId"), -1);
			if (webjetNodeId==-1) webjetNodeId = Tools.getIntValue(getInitParameter("webjetNodeId", null, servletContext),-1);
			if (Tools.isEmpty(clusterMyNodeName) && webjetNodeId>=0)
			{
				clusterMyNodeName = "node"+webjetNodeId;
				Logger.println(InitServlet.class,"INIT: pkeyGenOffset="+webjetNodeId);
				Constants.setInt("pkeyGenOffset", webjetNodeId);
			}
			//v dockeri v rezime auto pouzijeme hostname ako nodeId
			if ("auto".equals(Constants.getString("clusterNames")))
			{
				clusterMyNodeName = trimHostname(System.getenv("HOSTNAME"));
				if (Tools.isEmpty(clusterMyNodeName))
				{
					try
					{
						InetAddress ip = InetAddress.getLocalHost();
						String hostname = ip.getHostName();
						if (Tools.isNotEmpty(hostname))
						{
							//MacBook-Pro-uzivatela-Lubos -> MacBook-Pro-Lubos
							hostname = Tools.replace(hostname, "-uzivatela-", "-");
							//odstran aj pomlcky
							hostname = Tools.replace(hostname, "-", "");
							clusterMyNodeName = trimHostname(hostname);
						}
						else clusterMyNodeName = trimHostname(ip.getHostAddress());
					} catch (Exception ex) {
						sk.iway.iwcm.Logger.error(ex);
					}
				}
				if (Tools.isEmpty(clusterMyNodeName)) clusterMyNodeName = trimHostname("auto-"+Tools.getNow());
			}
			if (Tools.isNotEmpty(clusterMyNodeName))
			{
				Logger.println(InitServlet.class,"INIT: clusterMyNodeName="+clusterMyNodeName);
				Constants.setString("clusterMyNodeName", clusterMyNodeName);
				ClusterDB.cleanup();
			}
			else Constants.setString("clusterMyNodeName", "");

			String clusterMyNodeType = getInitParameter("clusterMyNodeType", null, servletContext);
			if (Tools.isEmpty(clusterMyNodeType) && "public".equals(System.getProperty("webjetNodeType")))
			{
				clusterMyNodeType = "public";
			}

			if (FileTools.isDirectory("/admin")==false) clusterMyNodeType = "public";

			if (Tools.isNotEmpty(clusterMyNodeType))
			{
				Logger.println(InitServlet.class,"INIT: clusterMyNodeType="+clusterMyNodeType);
				Constants.setString("clusterMyNodeType", clusterMyNodeType);
			}
			else Constants.setString("clusterMyNodeType", "full");

			//aby sme v clustri mohli mat admin cast za NTLM autorizaciou
			String NTLMDomainController = getInitParameter("NTLMDomainController", null, servletContext);
			if (Tools.isNotEmpty(NTLMDomainController))
			{
				Logger.println(InitServlet.class,"INIT: NTLMDomainController="+NTLMDomainController);
				Constants.setString("NTLMDomainController", NTLMDomainController);
			}

			//v clustri mozeme mat tuto hodnotu pre niektore nody rozdielnu
			String baseHrefLoopback = getInitParameter("baseHrefLoopback", null, servletContext);
			if (Tools.isNotEmpty(baseHrefLoopback))
			{
				Logger.println(InitServlet.class,"INIT: baseHrefLoopback="+baseHrefLoopback);
				Constants.setString("baseHrefLoopback", baseHrefLoopback);
			}

			// Override the index location for one JVM, e.g. -DwebjetLuceneIndexDir=file:/var/lib/webjet/lucene/
			String luceneIndexDir = System.getProperty("webjetLuceneIndexDir");
			if (Tools.isNotEmpty(luceneIndexDir))
			{
				Logger.println(InitServlet.class,"INIT: luceneIndexDir="+luceneIndexDir);
				Constants.setString("luceneIndexDir", luceneIndexDir);
			}

			Logger.println(InitServlet.class,"Constants loaded");
			dt.diff("Constants loaded");

			Logger.setWJLogLevel(Constants.getString("logLevel"));

			Tools.reinitialize();

			//toto musime vykonat, kedze JPA sa inicializuje uz skor z defaultneho nastavenia (a potom ignoruje loadnute hodnoty)
			DB.resetHtmlAllowedFields();

			//reinit iwfsdb
			IwcmFsDB.init();

			//musime aj reloadnut text.properties
			if (Tools.isNotEmpty(Constants.getString("propInstallNames")))
			{
				Prop.getInstance(true);
			}

			/**
			 *	Inicializacia Stripes od WebJET 7 na tomto mieste kvoli moznosti mat
				*	pre rozne instalacie WJ rozne properties na tom istom tomcatovi, predtym sa to ukladalo do System.setProperty
				*/

			StringBuilder packages = new StringBuilder("sk.iway.iwcm.system,")
													.append("sk.iway.iwcm.stripes,")
													.append("sk.iway.iwcm.components,")
													.append("sk.iway.iwcm.components.welcome,")
													.append("sk.iway.iwcm.components.uschovna,")
													.append("sk.iway.iwcm.components.sharepoint,")
													.append("sk.iway.iwcm.i18n,")
													.append("sk.iway.iwcm.form,")
													.append("sk.iway.magzilla,")
													.append("sk.iway.iwcm.users,")
													.append("sk.iway.iwcm.gallery,")
													.append("sk.iway.iwcm.inquiry,")
													.append("sk.iway.iwcm.mobile,")
													.append("sk.iway.iwcm.dmail,")
													.append("sk.iway.").append(Constants.getInstallName());

			String addPackages = Constants.getString("stripesAddPackages");

			if (Tools.isNotEmpty(addPackages))
			{
				addPackages = Tools.replace(addPackages, ".*", "");
				packages.append(',').append(addPackages);
			}


			Logger.println(InitServlet.class, "Stripes init, packages = " + packages);

			//System.setProperty("ActionResolver.Packages", packages); //
			Constants.setString("stripes.ActionResolver.Packages", packages.toString());

			/*
				ukoncena inicializacia Stripes balickov
				*/

			if ("false".equals(getInitParameter("useSMTPServer", null, servletContext)))
			{
				Constants.setString("useSMTPServer","false");
			}
			else if ("true".equals(getInitParameter("useSMTPServer", null, servletContext)))
			{
				//we must explicitly check true because of empty/other value
				Constants.setString("useSMTPServer","true");
			}

			String smtpServer = System.getProperty("webjetSmtpServer");
			if (Tools.isNotEmpty(smtpServer))
			{
				Logger.println(InitServlet.class,"INIT: smtpServer="+smtpServer);
				Constants.setString("smtpServer", smtpServer);
			}

			Constants.setServletContext(servletContext);

			loadVersion();

			//override web.xml value with Constants property because now Spring is loaded before SetCharacterEncodingFilter and we need the value in WebjetComponentSpringConfig to initialize resolvers
			SetCharacterEncodingFilter.encoding = Constants.getString("defaultEncoding");
			Logger.println(InitServlet.class, "Setting defaultEncoding to "+Constants.getString("defaultEncoding"));
			Logger.println(InitServlet.class,"update database call");

			dt.diff("before update database");
			UpdateDatabase.update();
			dt.diff("after update database, cp="+PathFilter.getCustomPath());

			String logLevels = Constants.getString("logLevels", "");
			if (Tools.isNotEmpty(logLevels)) {
				Logger.setWJLogLevels(Logger.getLogLevelsMap(logLevels));
			}

			try
			{
				if (Tools.isEmpty(PathFilter.getCustomPath()))
				{
					//posli email
					StringBuilder emailBody = new StringBuilder();

					Logger.println(InitServlet.class, "get hostname");
					String serverName = InetAddress.getLocalHost().getHostName();
					Logger.println(InitServlet.class, "get hostname done, serverName="+serverName);
					emailBody.append("ServerName: ").append(serverName).append('\n');
					//emailBody += "ServerIP: " + InetAddress.getLocalHost().getHostAddress() + "\n";

					InetAddress[] ipecky = InetAddress.getAllByName(serverName);
					int i;
					for (i = 0; i < ipecky.length; i++)
					{
						emailBody.append("ServerIP[").append(i + 1).append("]: ").append(ipecky[i].getHostAddress()).append(' ').append(ipecky[i].getHostName()).append('\n');
					}

					dt.diff("mam ipecky");

					emailBody.append("InstallName: ").append(Constants.getString("installName")).append("\n");
					if (Tools.isNotEmpty(Constants.getLogInstallName())) emailBody.append("LogInstallName: ").append(Constants.getLogInstallName()).append("\n");
					emailBody.append("wjVersion: ").append(Constants.getString("wjVersion")).append('\n');
					emailBody.append("version: ").append(getActualVersionLong()).append('\n');
					emailBody.append("Remaining: ").append(days_remaining).append('\n');
					emailBody.append("LicenseID: ").append(licenseId).append('\n');
					emailBody.append("Domain: ").append(InitServlet.domain[0]).append('\n');
					emailBody.append("Web root: ").append(servletContext.getRealPath("/")).append('\n');
					emailBody.append("user: ").append(System.getProperty("user.name")).append('\n');
					String logInstallNameSuffix = "";
					if (Tools.isNotEmpty(Constants.getLogInstallName())) logInstallNameSuffix = "/"+Constants.getLogInstallName();
					SendMail.send("WebJET", "restart@webjetcms.sk", "lubos.balat@interway.sk", "WebJET restart [" + Constants.getString("installName") + logInstallNameSuffix + "] "+actualVersion+" rem: " + days_remaining + " server: " + InetAddress.getLocalHost().getHostName(), emailBody.toString());

					dt.diff("after email send");
				}
			} catch (Exception ex) {
				//silent
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			Logger.println(InitServlet.class,"   Database connection: [FAILED]");
		}
		finally
		{
			try
			{
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}

		Logger.println(InitServlet.class, "Initializing pkey generator");

		Constants.setServletContext(servletContext);

		//inicializuj PkeyGenerator
		PkeyGenerator.getInstance();
		dt.diff("after pkey generator");

		Logger.println(InitServlet.class, "Initializing sender");

		Sender sender = Sender.getInstance();
		if (sender!=null && sender.getToSendCount() > 0)
		{
			Logger.println(InitServlet.class,"Emails in queue: " + sender.getToSendCount());
		}

		dt.diff("after sender");

		Logger.println(InitServlet.class, "Initializing docDB");

		DocDB.getInstance();
		UserGroupsDB.getInstance();

		dt.diff("after docDB");

		//toto tu uz netreba, kedze to zbehne pri instancii GroupsDB az na konci
		//GroupsDB.getInstance(true);
		Modules.getInstance(modulesEnableList, true);

		//nacitaj chranene adresare
		PathFilter.reloadProtectedDirs();

		//SendMailMultipart.sendLater("Janko Hraďż˝ko", "jeeff@jeeff.sk", "lubos@balat.sk", null, "Predmet ďż˝ďż˝čťžďż˝ďż˝ďż˝ďż˝", "Toto je body... ďż˝ďż˝čťžďż˝ďż˝ďż˝ďż˝ <img src=\"/images/wjlogo.gif\"><br> ahoj <b>TUCNE</b><a href='/showdoc.do?docid=4'>ODKAZ</a>", "http://iwcm.interway.sk", "18.11.2004", "14:32");

		// JRASKA: inicializacia Eclipselink JPA
		try
		{
			Logger.debugMemInfo();

			DBPool.jpaInitialize();

			Logger.debugMemInfo();
		}
		catch (RuntimeException ex2)
		{
			Logger.println(InitServlet.class," [FAIL]");
			sk.iway.iwcm.Logger.error(ex2);
		}

		dt.diff("after JPA");

		UpdateDatabase.updateAfterInit();

		dt.diff("after update afret init");

		String clusterNodeName = Constants.getString("clusterMyNodeName");

		StringBuilder logMessage = new StringBuilder();
		logMessage.append("InitServlet: ").append(servletContext.getRealPath("/")).append("\n");
		logMessage.append("user: ").append(System.getProperty("user.name")).append("\n");
		if (Tools.isNotEmpty(clusterNodeName)) logMessage.append("node:").append(clusterNodeName).append("\n");
		logMessage.append("version: ").append(getActualVersionLong());
		Adminlog.add(Adminlog.TYPE_INIT, logMessage.toString(), -1, -1);

		//Logger.println(InitServlet.class,"---------------- INIT DONE --------------");

		dt.diff("Init done");

		WebJETProxySelector.setAuthenticator();

		PathFilter.prepareTemplates();

		FileCache.init();

		/*Logger.println(InitServlet.class, "ZISKAVAM 3 DB SPOJENIA A NEZATVARAM");
		DBPool.getConnection();
		DBPool.getConnection();
		DBPool.getConnection();
		DBPool.getConnection();
		DBPool.getConnection();
		DBPool.getConnection();
		DBPool.getConnection();
		DBPool.getConnection();
		DBPool.getConnection();*/

		//zavolanie localconf pri lokalnom developmente
		if (FileTools.isFile("/localconf.jsp"))
		{
			Logger.println(InitServlet.class,"VOLAM localconf.jsp");
			//String localconf = Tools.downloadUrl("http://iwcm.interway.sk:8080/localconf.jsp");
			Tools.setTimeout(() -> Tools.downloadUrl("http://iwcm.interway.sk:8080/localconf.jsp"), 50000);
			Tools.setTimeout(() -> Tools.downloadUrl("http://iwcm.interway.sk/localconf.jsp"), 55000);
			//Logger.println(InitServlet.class,"VOLAM localconf.jsp, vystup:\n"+localconf);
		}

		//aby sa inicializoval SK properties subor za kazdych okolnosti (je default)
		Tools.setTimeout(() -> Prop.getInstance("sk"), 5000);

		//delete old struts-config.xml if we user jar packaging
		deleteOldStrutsConfig();

		Constants.setLong("licenseExpiryDate", licenseExpiryDate);

		dt.diff("InitServlet DONE");

		return true;
	}

	/**
	 *  Description of the Method
	 */
	@Override
	public void destroy()
	{
		try {
			stopServices();
		} finally {
			LuceneIndexStorage.shutdown();
		}
	}

	private void stopServices()
	{
		if (isWebjetInitialized()) {
			setWebjetInitialized(false);

			Logger.println(InitServlet.class,"Destroying Cron4j");
			CronFacade.getInstance().stop();
			Logger.println(InitServlet.class,"Cron 4j destroyed");

			Sender sender = Sender.getInstance();
			if (sender != null)
			{
				sender.cancelTask();
			}

			SpamProtection.destroy();

			if (clusterRefresher != null)
			{
				clusterRefresher.cancelTask();
				clusterRefresher = null; //NOSONAR
			}
		}

		//JRASKA destroy JPA
		DBPool.jpaDestroy();
		DBPool.getInstance().destroy(false);
	}

	/**
	 * Nahra z properties suboru aktualnu verziu podla build time
	 */
	private static void loadVersion()
	{
		String buildDate = "";
		String majorVersion = "???";
		String minorVersion = "";
		try
		{
			IwcmFile propFile = new IwcmFile(Tools.getRealPath("/WEB-INF/build.properties"));
			IwayProperties prop = new IwayProperties();
			prop.load(propFile);

			buildDate = prop.getProperty("build.date");
			majorVersion = prop.getProperty("major.number");
			minorVersion = prop.getProperty("minor.number");
		}
		catch (Exception e)
		{
			sk.iway.iwcm.Logger.error(e);
		}

		setActualVersion(Tools.replace(InitServlet.actualVersion, "{build.date}", buildDate));
		setActualVersion(Tools.replace(InitServlet.actualVersion, "{major.number}", majorVersion));
		setActualVersion(Tools.replace(InitServlet.actualVersion, "{minor.number}", minorVersion));
	}

	public static Map<String, String> getDatabaseValues(Connection db_conn)
	{
		Map<String, String> databaseValues = new Hashtable<>();
		try
		{
			PreparedStatement ps = db_conn.prepareStatement("SELECT * FROM "+ConfDB.CONF_TABLE_NAME+" ORDER BY name");
			ResultSet rs = ps.executeQuery();
			String name;
			String value;
			while (rs.next())
			{
				name = DB.getDbString(rs, "name");
				value = DB.getDbString(rs, "value");

				databaseValues.put(name, value);
			}
			rs.close();
			ps.close();
			rs = null;
			ps = null;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(InitServlet.class, ex.getMessage());
		}

		return databaseValues;
	}

	public static void loadConstants(Map<String, String> databaseValues, ServletContext servletContext)
	{
		try
		{
			Map<String, String> skipValues = new Hashtable<>();

			int i = getInt("rootGroupId", databaseValues, servletContext);
			skipValues.put("rootGroupId", "true");
			if (i > 0)
			{
				Constants.setInt("rootGroupId", i);
			}
			i = getInt("tempGroupId", databaseValues, servletContext);
			skipValues.put("tempGroupId", "true");
			if (i > 0)
			{
				Constants.setInt("tempGroupId", i);
			}
			i = getInt("menuGroupId", databaseValues, servletContext);
			skipValues.put("menuGroupId", "true");
			if (i > 0)
			{
				Constants.setInt("menuGroupId", i);
			}
			i = getInt("headerFooterGroupId", databaseValues, servletContext);
			skipValues.put("headerFooterGroupId", "true");
			if (i > 0)
			{
				Constants.setInt("headerFooterGroupId", i);
			}
			i = getInt("newDocumentId", databaseValues, servletContext);
			skipValues.put("newDocumentId", "true");
			Constants.setInt("newDocumentId", i);

			//pkeyGenerator
			i = getInt("pkeyGenIncrement", databaseValues, servletContext);
			skipValues.put("pkeyGenIncrement", "true");
			if (i > 0)
			{
				Constants.setInt("pkeyGenIncrement", i);
			}
			//nacitame z web.xml kedze v clustri je spolocna DB
			i = Tools.getIntValue(getInitParameter("pkeyGenOffset", null, servletContext), 0);
			skipValues.put("pkeyGenOffset", "true");
			if (i > 0)
			{
				Constants.setInt("pkeyGenOffset", i);
			}

			String linkType = getInitParameter("linkType", databaseValues, servletContext);
			skipValues.put("linkType", "true");
			if (linkType != null && linkType.equalsIgnoreCase("html"))
			{
				Constants.setInt("linkType", Constants.LINK_TYPE_HTML);
			}
			else if (linkType != null && linkType.equalsIgnoreCase("docid"))
			{
				Constants.setInt("linkType", Constants.LINK_TYPE_DOCID);
			}

			String param = getInitParameter("imagesRootDir", databaseValues, servletContext);
			skipValues.put("imagesRootDir", "true");
			if (param != null && param.length() > 0)
			{
				if ("/".equals(param))
				{
					param = "";
				}
				Constants.setString("imagesRootDir", param);
			}

			param = getInitParameter("galleryDirName", databaseValues, servletContext);
			skipValues.put("galleryDirName", "true");
			if (param != null && param.length() > 0)
			{
				if ("/".equals(param))
				{
					param = "";
				}
				Constants.setString("galleryDirName", param);
			}

			param = getInitParameter("filesRootDir", databaseValues, servletContext);
			skipValues.put("filesRootDir", "true");
			if (param != null && param.length() > 0)
			{
				if ("/".equals(param))
				{
					param = "";
				}
				Constants.setString("filesRootDir", param);
			}

			param = getInitParameter("adminCheckUserGroups", databaseValues, servletContext);
			skipValues.put("adminCheckUserGroups", "true");
			if (param != null && param.length() > 0)
			{
				Constants.setBoolean("adminCheckUserGroups", param);
			}

			param = getInitParameter("adminRequireSSL", databaseValues, servletContext);
			skipValues.put("adminRequireSSL", "true");
			if (param != null && param.length() > 0)
			{
				Constants.setBoolean("adminRequireSSL", param);
			}

			param = getInitParameter("exportDocsHtml", databaseValues, servletContext);
			skipValues.put("exportDocsHtml", "true");
			if (param != null && param.length() > 0)
			{
				Constants.setBoolean("exportDocsHtml", param);
			}

			//Ak je true, vsetky nazvy konstant sa budu menit na domena-nazovKonstanty (pouzitelne napr. pri multiwebe)
			if("true".equals(getInitParameter("constantsAliasSearch", databaseValues, servletContext)))
				Constants.setConstantsAliasSearch(true);
			else
				Constants.setConstantsAliasSearch(false);


			String name;
			String value;

			List<LabelValueDetails> names = new ArrayList<>();
			if (databaseValues != null) {
				for (Map.Entry<String, String> entry : databaseValues.entrySet())
				{
					name = entry.getKey();
					value = entry.getValue();

					if (skipValues.get(name)==null)
					{
						names.add(new LabelValueDetails(name, value));
					}
					else
					{
						Logger.println(InitServlet.class,"skipping: " + name);
					}
				}
			}

			//Inicializacia WJ podla runtime parametrov (#20549)
			Properties systemProperties = System.getProperties();
			String prefix = "webjet.";
			if(systemProperties!=null)
			{
				for(Map.Entry<Object, Object> prop : systemProperties.entrySet())
				{
					if(prop.getKey()==null)
						continue;
					name = prop.getKey().toString();
					// Installation credentials must never be copied into runtime configuration.
					if ("webjet.setup.token".equals(name)) {
						continue;
					}

					if(prop.getValue()==null)
						value=null;
					else
						value=prop.getValue().toString();

					//pridame iba tie s prefixom webjet. a odstranime prefix
					if(name.startsWith(prefix) && name.length()>prefix.length())
						names.add(new LabelValueDetails(name.substring(prefix.length()), value));
				}
			}

			//Inicializacia WJ podla enviroment parametrov (#20549)
			Map<String, String> envProperties = System.getenv();
			prefix = "webjet_";
			if(envProperties!=null)
			{
				for(Map.Entry<String, String> prop : envProperties.entrySet())
				{
					if(prop.getKey()==null)
						continue;
					name = prop.getKey();

					if(prop.getValue()==null)
						value=null;
					else
						value=prop.getValue();

					//pridame iba tie s prefixom webjet. a odstranime prefix
					if(name.startsWith(prefix) && name.length()>prefix.length())
						names.add(new LabelValueDetails(name.substring(prefix.length()), value));
				}
			}

			//iteruj cez names a nahraj hodnoty z web.xml / databazy
			for (LabelValueDetails lvd : names)
			{
				value = getInitParameter(lvd.getLabel(), databaseValues, servletContext);
				if (value != null)
				{
					//?? je to INT?
					//Logger.println(InitServlet.class,"INIT SYSPROP/ENV: " + lvd.getLabel()+"="+value);
					if ("true".equals(value) || "false".equals(value))
					{
						boolean boolValue = false;
						if ("true".equals(value)) boolValue = true;
						Constants.setBoolean(lvd.getLabel(), boolValue);
					}
					else
					{
						Constants.setString(lvd.getLabel(), value);
					}
				}
			}

		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}

		String installName = Constants.getString("installName");
		if (Tools.isNotEmpty(installName)) {
			Constants.setInstallName(installName);
			Logger.setInstallName(installName);
		}
	}

	public enum LicenseDomainMatch { UNAVAILABLE, MATCH, NO_MATCH }

	/**
	 * Checks the actual host against complete license domains without the exceptions in verify().
	 * UNAVAILABLE means that the license provides no usable domain restriction.
	 */
	public static LicenseDomainMatch checkLicenseDomain(String host) {
		return checkLicenseDomain(host, valid ? domain : null);
	}

	static LicenseDomainMatch checkLicenseDomain(String host, String[] domains) {
		if (domains == null) return LicenseDomainMatch.UNAVAILABLE;
		if (Tools.isEmpty(host)) return LicenseDomainMatch.NO_MATCH;

		String name = host.toLowerCase(Locale.ROOT);
		LicenseDomainMatch result = LicenseDomainMatch.UNAVAILABLE;
		for (int i = 0; i < domains.length; i++) {
			String entry = domains[i];
			// The license server may truncate either field to the end of a longer domain.
			int fieldLength = i == 0 ? DOMAIN_LEN : ADDITIONAL_DOMAIN_LEN;
			if (Tools.isEmpty(entry) || entry.length() == fieldLength) continue;
			String licensed = entry.trim().toLowerCase(Locale.ROOT);
			if (licensed.indexOf('.') < 1 || licensed.endsWith(".") || PublicSuffixMatcherLoader.getDefault().matches(licensed)) continue;

			if (name.equals(licensed) || name.endsWith("." + licensed)) return LicenseDomainMatch.MATCH;
			result = LicenseDomainMatch.NO_MATCH;
		}
		return result;
	}

	/**
	 *  Description of the Method
	 *
	 *@param  request  Description of the Parameter
	 *@return          Description of the Return Value
	 */
	public static boolean verify(HttpServletRequest request)
	{
		if (!valid)
		{
			return (false);
		}
		//false to not use alias because using alias you can use license from another domain
		String serverName = Tools.getServerName(request, false);

		//default allowed domains
		if (serverName.equals("iwcm.interway.sk") || serverName.equals("iwcm8443.interway.sk") || serverName.equals("iwcm9443.interway.sk") ||
			serverName.equals("iwcm8080.interway.sk") || serverName.equals("iwcm9080.interway.sk") ||
			serverName.equals("neweb.interway.sk") || serverName.equals("localhost") ||
			serverName.endsWith(".iway.sk") || serverName.endsWith(".iway.local") || serverName.endsWith(".iwcp.dev") || serverName.endsWith("npp.int-dev.iway"))
		{
			return (true);
		}
		if (domain != null)
		{
			if (domain.length==1)
			{
				if (serverName.endsWith(domain[0])) {
					return (true);
				}
			}
			else
			{
				//Logger.println(InitServlet.class,"verify: domain="+domain+" request="+request.getServerName());
				for (int i = 0; i < domain.length; i++) {
					if (serverName.endsWith(domain[i])) {
						return (true);
					}
				}
			}
		}
		Logger.println(InitServlet.class,"Refusing: " + serverName + " original=" + request.getServerName());
		Logger.println(InitServlet.class,"The license doesn't allow this domain.");
		return (false);
	}

	/**
	 *  Gets the int attribute of the InitServlet object
	 *
	 *@param  name  Description of the Parameter
	 *@return       The int value
	 */
	private static int getInt(String name, Map<String, String> databaseValues, ServletContext servletContext)
	{
		String value = getInitParameter(name, databaseValues, servletContext);
		if (value != null)
		{
			try
			{
				int i = Integer.parseInt(value);
				return (i);
			}
			catch (Exception ex)
			{
				Logger.error(InitServlet.class,"ERROR: Init param " + name + " must contain NUMBER");
				return (-1);
			}
		}
		return (-1);
	}

	private static String getInitParameter(String name, Map<String, String> databaseValues, ServletContext servletContext)
	{
		String value = null;
		String source = null;

		if (databaseValues != null)
		{
			value = databaseValues.get(name);
			if (value != null) source = "db";
		}

		//moznost nastavenia cez system premenne, typicky JAVA_OPTS -Dwebjet.nazov=Hodnota...
		String valueSystem = System.getProperty("webjet."+name);
		if (Tools.isNotEmpty(valueSystem))
		{
			value = valueSystem;
			source = "SystemProperty webjet.";
		}
		else
		{
			valueSystem = System.getProperty("webjet_" + name);
			if (Tools.isNotEmpty(valueSystem))
			{
				value = valueSystem;
				source = "SystemProperty webjet_";
			}
		}

		//moznost nastavenia cez enviroment premennu (ala nova premenna prostredia, cize napr. set webjet_useSMTPServer=false v sh scripte)
		String valueEnv = System.getenv("webjet_"+name);
		if (Tools.isNotEmpty(valueEnv))
		{
			value = valueEnv;
			source = "ENV webjet_";
		}

		//moznost nastavenia custom hodnoty v <Content elemente server.xml <Parameter name="webjet_XXX" value="vvv" override="true"/>
		if (servletContext != null) {
			String valueContext = servletContext.getInitParameter("webjet_"+name);
			if (Tools.isNotEmpty(valueContext))
			{
				value = valueContext;
				source = "InitParameter-context webjet_";
			}
		}

		if (value!=null)
		{
			source = " ("+source+")";
			Logger.println(InitServlet.class,"INIT"+source+": " + name + "=" + DataSanitizer.sanitizeIfNameIsSensitive(name, value));
		}

		//value - is considered as empty
		if ("db".equals(source)==false && "-".equals(value)) value = "";

		value = ConfDB.tryDecrypt(value);

		return(value);
	}

	/**
	 *  Description of the Method
	 *
	 *@param  text    Description of the Parameter
	 *@param  length  Description of the Parameter
	 *@param  right   Description of the Parameter
	 *@return         Description of the Return Value
	 */
	private static String align(String text, int length, boolean right)
	{
		if (right)
		{
			if (text.length() < length)
			{
				text = "#####################################" + text;
			}
			if (text.length() > length)
			{
				text = text.substring(text.length() - length);
			}
			return (text);
		}
		else
		{
			if (text.length() < length)
			{
				text = text + "                                              ";
			}
			if (text.length() > length)
			{
				text = text.substring(0, length);
			}
			return (text);
		}
	}

	/**
	 *  Desifrovanie hesla
	 *
	 *@param  password       zasifrovane heslo
	 *@return                heslo
	 *@exception  Exception  Description of the Exception
	 */
	private static String decrypt(String password) throws Exception
	{
		StringBuilder sb = new StringBuilder();
		sb.append("5f456cad56789c6d51b8987b");
		sb.insert(0, "ab256c5a325d6c6a");
		sb.append("654d654c89a987b951cbacdb");


		return Rijndael.decrypt(password, sb.toString());
	}

	public static boolean restart()
	{
		boolean ret = false;

		File dir = new File(Tools.getRealPath("/WEB-INF/lib"));
		File[] files = dir.listFiles();
		if (files != null)
		{
			for (File f : files)
			{
				if (f.getName().contains("webjet") && f.getName().endsWith(".jar"))
				{
					Logger.println(InitServlet.class,"RESTART request InitServlet " + f.getAbsolutePath());
					f.setLastModified(Tools.getNow()); //NOSONAR
					ret = true;
				}
			}
		}

		File f = new File(Tools.getRealPath("/WEB-INF/classes/sk/iway/iwcm/InitServlet.class"));
		if (f.exists())
		{
			ret = true;
		}

		f = new File(Tools.getRealPath("/WEB-INF/web.xml"));
		if (f.exists())
		{
			ret = true;
		}

		f = new File(Tools.getRealPath("/WEB-INF/classes/sk/updater/ResponseServlet.class"));
		if (f.exists())
		{
			ret = true;
		}

		f = new File(Tools.getRealPath("/WEB-INF/classes/sk/updater/InitServlet.class"));
		if (f.exists())
		{
			ret = true;
		}

		f = new File(Tools.getRealPath("/WEB-INF/classes/sk/iway/iwcm/setup/SetupSaveAction.class"));
		if (f.exists())
		{
			ret = true;
		}

		f = new File(Tools.getRealPath("/WEB-INF/classes/sk/iway/iwcm/setup/SetupAction.class"));
		if (f.exists())
		{
			ret = true;
		}

		Logger.println(InitServlet.class,"RESTART request ret="+ret);
		Logger.error(InitServlet.class,"RESTART request ret="+ret);

		return(ret);
	}

	public static int getLicenseId()
	{
		return(licenseId);
	}

	public static String getActualVersionLong()
	{
		StringBuilder ver = new StringBuilder(actualVersion);
		ver.append(' ').append(getProductEdition());

		String nodeName = Constants.getString("clusterMyNodeName");
		if (Tools.isNotEmpty(nodeName)) ver.append(" (").append(nodeName).append(" / ").append(Constants.getString("clusterMyNodeType")).append(')');

		String tomcat = System.getProperty("iway.tomcat");
		if (Tools.isNotEmpty(tomcat)) ver.append(" server: ").append(tomcat);

		return(ver.toString());
	}

	/**
	 * Returns the product edition label used by the administration logo and help menu.
	 *
	 * @return display label for the configured edition and installation
	 */
	public static String getProductEdition()
	{
		String wjVersion = Constants.getString("wjVersion");
		if ("E".equals(wjVersion) && "zaskis".equals(Constants.getInstallName())) return "Unlimited";
		if ("E".equals(wjVersion) && "zsr".equals(Constants.getInstallName())) return "Unlimited";
		if ("E".equals(wjVersion)) return "Enterprise";
		if ("P".equals(wjVersion)) return "Professional";
		if ("D".equals(wjVersion)) return "MSG";
		if ("I".equals(wjVersion)) return "NET";
		if ("C".equals(wjVersion)) return "Cestovka";
		if ("M".equals(wjVersion) && "cloud".equals(Constants.getInstallName())) return "Cloud";
		if ("M".equals(wjVersion)) return "MultiWeb";
		if ("O".equals(wjVersion)) return "Community (Open Source)";
		return "Basic";
	}

    /**
     * Vrati suffix WebJET brandu pre logo, pre Intranet vrati net, pre dmail vrati msg inak cms
     * @return
     */
	public static String getBrandSuffix()
    {
        String wjVersion = Constants.getString("wjVersion");

        if ("I".equals(wjVersion)) return "net";
        else if ("D".equals(wjVersion)) return "msg";

        return "cms";
    }

	public static boolean isWebjetInitialized()
	{
		return webjetInitialized;
	}

	/**
	 * Returns true if WebJET is configured (has records in conf table)
	 * @return
	 */
	public static boolean isWebjetConfigured()
	{
		return webjetConfigured;
	}

	public static void setContextDbName(String name)
	{
		contextDbName = name;
	}

	public static String getContextDbName()
	{
		return contextDbName;
	}

	public static boolean isTypeCloud()
	{
		return "M".equals(Constants.getString("wjVersion"));
	}

	private static void setActualVersion(String version) {
		InitServlet.actualVersion = version;
	}

	private static void setLicenseId(int id) {
		InitServlet.licenseId = id;
	}

	private static void setDomain(String[] domain) {
		InitServlet.domain = domain;
	}

	public static boolean isValid() {
		return valid;
	}

	private static void setValid(boolean valid) {
		InitServlet.valid = valid;
	}

	private static void setWebjetInitialized(boolean initialized) {
		InitServlet.webjetInitialized = initialized;
	}

	public static void setWebjetInitialized() {
		InitServlet.webjetInitialized = true;
	}

	public static Date getServerStartDatetime() {
		return SERVER_START_DATETIME;
	}

	private static void deleteOldStrutsConfig() {
		try {
			String virtualPath = "/WEB-INF/struts-config.xml"; //NOSONAR
			if (Constants.getBoolean("enableJspJarPackaging") && JarPackaging.isJarPackaging(virtualPath)==false) {
				//struts-config.xml is on file system, delete it and use one from jar file
				File f = new File(Tools.getRealPath(virtualPath));
				if (f.exists()) f.delete(); //NOSONAR
			}
		} catch (Exception ex) {
			Logger.error(InitServlet.class, ex);
		}
	}

	/**
	 * Trim hostname to 16 chars from start, or if clusterHostnameTrimFromEnd=true from end
	 * On k8s hostnames have random values on end of the name (not from start like standard domains)
	 * @param hostname
	 * @return
	 */
	private static String trimHostname(String hostname) {
		if (Tools.isEmpty(hostname)) return hostname;

		if (Constants.getBoolean("clusterHostnameTrimFromEnd") && hostname.length()>16) {
			hostname = hostname.substring(hostname.length()-16);
		} else {
			hostname = DB.prepareString(hostname, 16);
		}

		return hostname;
	}

	public static String getActualVersion() {
		return actualVersion;
	}

	public static boolean isSpringInitialized() {
		return springInitialized;
	}

	public static void setSpringInitialized() {
		InitServlet.springInitialized = true;
	}
}
