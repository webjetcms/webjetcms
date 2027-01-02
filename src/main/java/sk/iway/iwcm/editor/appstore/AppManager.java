package sk.iway.iwcm.editor.appstore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.LabelValueDetails;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.system.ModuleComparator;
import sk.iway.iwcm.system.ModuleInfo;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.annotations.WebjetAppStore;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;
import sk.iway.iwcm.users.UsersDB;

/**
 * AppDB.java
 *
 * @Title webjet7
 * @Company Interway s.r.o. (www.interway.sk)
 * @Copyright Interway s.r.o. (c) 2001-2014
 * @author $Author: jeeff jeeff $
 * @version $Revision: 1.3 $
 * @created Date: 17.3.2014 15:03:01
 * @modified $Date: 2004/08/16 06:26:11 $
 */
public class AppManager
{
	private static final String CATEGORY_PREFIX = "components.appstore.category.";
	private static final Pattern CATEGORY_APPS_KEY = Pattern.compile(Pattern.quote(CATEGORY_PREFIX) + "([a-z0-9][a-z0-9_-]*)\\.apps");

	/** A category contains only the apps available in the current dialog. */
	public record Category(String id, String icon, int order, Set<String> appKeys, List<String> featuredAppKeys) {
		public String label(Prop prop) {
			String key = CATEGORY_PREFIX + id;
			String label = prop.getText(key, false, true);
			return label.isBlank() || label.equals(key) ? id : label;
		}
	}

	/** Reads shared category definitions for all editor languages, including installation overrides. */
	public static List<Category> getCategories(List<AppBean> visibleApps) {
		List<Prop> languages = new ArrayList<>();
		languages.add(Prop.getInstance("sk"));
		String defaultLanguage = Constants.getString("defaultLanguage");
		if (Tools.isNotEmpty(defaultLanguage) && !"sk".equals(defaultLanguage)) {
			languages.add(Prop.getInstance(defaultLanguage));
		}
		Map<String, String> definitions = new HashMap<>();
		for (Prop language : languages) definitions.putAll(language.getTextStartingWith(CATEGORY_PREFIX));
		applyDomainCategoryOverrides(languages, definitions);
		return resolveCategories(definitions, visibleApps);
	}

	private static void applyDomainCategoryOverrides(List<Prop> languages, Map<String, String> definitions) {
		if (!Constants.isConstantsAliasSearch()) return;
		RequestBean request = SetCharacterEncodingFilter.getCurrentRequestBean();
		if (request == null || Tools.isEmpty(request.getDomain())) return;
		String domain = request.getDomain();
		String alias = MultiDomainFilter.getDomainAlias(domain);
		String prefix = (Tools.isEmpty(alias) ? domain : alias) + "-";
		for (Prop language : languages) {
			language.getTextStartingWith(prefix + CATEGORY_PREFIX).forEach((key, value) -> {
				if (!key.equals(value)) definitions.put(key.substring(prefix.length()), value);
			});
		}
	}

	static List<Category> resolveCategories(Map<String, String> definitions, List<AppBean> visibleApps) {
		Set<String> visibleKeys = new HashSet<>();
		Set<String> ambiguousKeys = new HashSet<>();
		for (AppBean app : visibleApps) {
			String key = app.getCategoryItemKey();
			if (!visibleKeys.add(key)) ambiguousKeys.add(key);
		}
		List<Category> categories = new ArrayList<>();
		Set<String> unassigned = new HashSet<>(visibleKeys);
		for (Map.Entry<String, String> entry : definitions.entrySet()) {
			Matcher match = CATEGORY_APPS_KEY.matcher(entry.getKey());
			if (!match.matches() || "-".equals(entry.getValue().trim())) continue;
			String id = match.group(1);
			if ("all".equals(id) || "discover".equals(id) || "other".equals(id)) continue;

			Set<String> members = Arrays.stream(entry.getValue().split(",")).map(String::trim)
				.filter(key -> !key.isEmpty() && visibleKeys.contains(key)).collect(Collectors.toSet());
			if (members.isEmpty()) continue;

			String prefix = CATEGORY_PREFIX + id;
			String icon = definitions.getOrDefault(prefix + ".icon", "apps").trim();
			if (!icon.matches("[a-z0-9-]+")) icon = "apps";
			int order = Tools.getIntValue(definitions.get(prefix + ".order"), Integer.MAX_VALUE);
			categories.add(category(id, icon, order, members, ambiguousKeys, definitions));
			unassigned.removeAll(members);
		}
		categories.sort(Comparator.comparingInt(Category::order).thenComparing(Category::id));
		if (!unassigned.isEmpty()) categories.add(category("other", "apps", Integer.MAX_VALUE, unassigned, ambiguousKeys, definitions));
		return categories;
	}

	private static Category category(String id, String icon, int order, Set<String> members, Set<String> ambiguousKeys, Map<String, String> definitions) {
		List<String> featured = Arrays.stream(definitions.getOrDefault(CATEGORY_PREFIX + id + ".featured", "").split(","))
			.map(String::trim).filter(key -> !key.isEmpty() && members.contains(key) && !ambiguousKeys.contains(key)).distinct().limit(2).toList();
		return new Category(id, icon, order, Set.copyOf(members), featured);
	}

	private AppManager() {
		//private konstruktor, kedze vsetky metody su staticke
	}

	/**
	 * vyfiltruje len aplikacie povolene pre daneho pouzivatela
	 * @param appsList
	 * @param request
	 * @return
	 */
	private static List<AppBean> filterUserAppList(List<AppBean> appsList, HttpServletRequest request)
	{
		List<AppBean> ret = new ArrayList<>();
		if (appsList != null)
		{
			ret.addAll(appsList);
			Identity user = UsersDB.getCurrentUser(request);
			Logger.debug(AppManager.class, "filterUserAppList, getCurrentUser="+user);
			if (user == null)
				return ret;

			for (Iterator<AppBean> iterator = ret.iterator(); iterator.hasNext();)
			{
				AppBean app = iterator.next();
				//odstranim zakazane moduly pre pouzivatela
				if(user.isDisabledItem(app.getItemKey()))
				{
					Logger.debug(AppManager.class, "filterUserAppList, odstranujem: app.getItemKey()="+app.getItemKey());
					iterator.remove();
				}
			}

			// sort alphabetically by app name
			Prop prop = Prop.getInstance(Constants.getServletContext(), request);
			Collections.sort(ret, new ModuleComparator(prop));

			return ret;
		}

		return ret;
	}

	@SuppressWarnings("java:S1075")
	public static List<AppBean> getAppsList(HttpServletRequest request) {
		return getAppsList(request, false);
	}

	/**
	 * Vrati zoznam dostupnych aplikacii pre admin_appstore.jsp
	 *
	 * @param request
	 * @return
	 */
	@SuppressWarnings("java:S1075")
	public static List<AppBean> getAppsList(HttpServletRequest request, boolean filterOutHidden)
	{

		String lng = Prop.getLngForJavascript(request);
		String CACHE_KEY = "cloud.AppManager.appsList." + lng;
		Cache cache = Cache.getInstance();
		@SuppressWarnings("unchecked")
		List<AppBean> appsList = (List<AppBean>) cache.getObject(CACHE_KEY);
		if (appsList != null) {
			appsList = filterUserAppList(appsList, request);
			return filterOutHidden == false ? appsList : appsList.stream().filter(a -> !a.isHideInAppstore()).collect(Collectors.toList());
		}

		appsList = new ArrayList<>();

		String dirPath = sk.iway.iwcm.Tools.getRealPath("/components/");
		List<ModuleInfo> modules = Modules.getInstance().getAvailableModules();
		ModuleInfo mi;
		AppBean app;
		if (dirPath != null)
		{
			int size = modules.size();
			int i;

			// prescanuj adresar /components na podadresare, ktory existuje
			// vypis
			String imgPath;
			String editorPath;

			for (i = 0; i < size; i++)
			{
				mi = modules.get(i);
				if (mi.isApp() == false) continue;
				if ("cmp_htmlbox_cloud".equals(mi.getItemKey()))
				{
					// Logger.debug(AppManager.class, "Som HTMLBOX");
				}

				// jeeff: basket zatial nebudeme ponukat ako samostatny modul
				// if (mi.getPath().indexOf("/basket")!=-1) continue;

				// otestuj ci je tam subor editor.jsp
				editorPath = mi.getPath() + "/editor_component.jsp";
				if (FileTools.isFile(editorPath))
				{
					imgPath = mi.getPath() + "/editoricon.png";
					if (FileTools.isFile(imgPath)==false) imgPath = mi.getPath() + "/editoricon.gif";
					if (FileTools.isFile(imgPath)==false)
					{
						continue;
					}

					app = new AppBean(lng);
					app.setItemKey(mi.getItemKey());
					app.setNameKey(mi.getNameKey());
					app.setHelpLink(mi.getHelpLink());
					app.setComponentClickAction(mi.getPath().substring(mi.getPath().lastIndexOf("/") + 1));
					app.setImagePath(imgPath);

					app.setDomainName(mi.getDomainName());
					appsList.add(app);
				}
				if (mi.getComponents() != null && mi.getComponents().size() > 0)
				{
					for (LabelValueDetails lvd : mi.getComponents())
					{
						app = new AppBean(lng);
						app.setItemKey(mi.isUserItem() ? mi.getItemKey() : "");
						app.setNameKey(lvd.getLabel());
						app.setHelpLink(mi.getHelpLink());
						if("cloud".equals(Constants.getInstallName())) app.setComponentClickAction(lvd.getValue().substring(lvd.getValue().lastIndexOf("cloud")+6,lvd.getValue().lastIndexOf('/')));
						else app.setComponentClickAction(lvd.getValue());
						app.setImagePath(lvd.getValue2());

						appsList.add(app);
					}
				}

			}// for
		}

		String dirPathSpec = sk.iway.iwcm.Tools
				.getRealPath("/components/"+Constants.getInstallName()+"/");
		IwcmFile file = new IwcmFile(dirPathSpec);
		IwcmFile[] names = file.listFiles();
		for (IwcmFile f : names)
		{
			if (f.isDirectory() && f.getName().startsWith("app-"))
			{
				app = new AppBean(lng);
				String nameKey = "components."+Constants.getInstallName()+"." + f.getName() + ".title";

				String imgPath = "/components/"+Constants.getInstallName()+"/" + f.getName() + "/editoricon.png";
				if (FileTools.isFile(imgPath)==false) imgPath = "/components/"+Constants.getInstallName()+"/" + f.getName() + "/editoricon.gif";

				//String componentClick = "/components/"+Constants.INSTALL_NAME+"/" + f.getName() + "/editor_component.jsp";
				app.setNameKey(nameKey);
				app.setComponentClickAction(f.getName());
				app.setImagePath(imgPath);
				app.setCustom(true);

				appsList.add(app);
			}
		}

        scanAnnotations(appsList, lng);

		cache.setObjectSeconds(CACHE_KEY, appsList, 120 * 60, true);

		if (filterOutHidden) {
			appsList = appsList.stream().filter(a -> !a.isHideInAppstore()).collect(Collectors.toList());
		}

		return filterUserAppList(appsList, request);
	}

	/** Resolve the actual JSP editor even when an existing include opens it without the catalog. */
	public static String getJspEditorHelpLink(HttpServletRequest request) {
		String path = PathFilter.getOrigPath(request);
		for (AppBean app : getAppsList(request)) {
			if (Tools.isEmpty(app.getHelpLink())) continue;
			String editorUrl = app.getEditorUrl("");
			if (editorUrl.equals(path) || editorUrl.startsWith(path + "?")) return app.getHelpLink();
		}
		return "";
	}

	private static boolean isVariantSame(String variant1, String variant2) {
		if (variant1 == null) variant1 = "";
		if (variant2 == null) variant2 = "";
		variant1 = variant1.trim();
		variant2 = variant2.trim();
		return variant1.equals(variant2);
	}

	public static List<String> getPackageNames() {
		List<String> packageNames = new ArrayList<>();
		packageNames.add("sk.iway.iwcm");
		packageNames.add("sk.iway."+Constants.getInstallName());
		if (Tools.isNotEmpty(Constants.getLogInstallName())) packageNames.add("sk.iway."+Constants.getLogInstallName());
		if (Tools.isNotEmpty(Constants.getString("springAddPackages"))) packageNames.addAll(Arrays.asList(Tools.getTokens(Constants.getString("springAddPackages"), ",", true)));
		return packageNames;
	}

    private static void scanAnnotations(List<AppBean> apps, String lng) {

        ClassPathScanningCandidateComponentProvider provider = new ClassPathScanningCandidateComponentProvider(false);
        provider.addIncludeFilter(new AnnotationTypeFilter(WebjetAppStore.class));

		Set<String> duplicityCheck = new HashSet<>();

		for (String packageName : getPackageNames()) {
			for (BeanDefinition beanDef : provider.findCandidateComponents(packageName)) {
				try {
					String fqdn = beanDef.getBeanClassName();
					if (fqdn == null || duplicityCheck.contains(fqdn)) continue;
					duplicityCheck.add(fqdn);

					Class<?> cl = Class.forName(fqdn);

					WebjetAppStore appStore = cl.getAnnotation(WebjetAppStore.class);

					String itemKey = appStore.itemKey();
					if (Tools.isNotEmpty(itemKey)) {
						//remove app from apps if there is already one with the same itemKey
						for (AppBean app : apps) {
							if (app.getItemKey().equals(itemKey) && isVariantSame(appStore.variant(), app.getVariant())) {
								Logger.debug("Removing app with itemKey="+itemKey);
								apps.remove(app);
								break;
							}
						}
					}

					AppBean app = new AppBean(lng);
					app.setComponentClickAction(cl.getCanonicalName());
					app.setNameKey(appStore.nameKey());
					app.setDescKey(appStore.descKey());
					app.setHelpLink(appStore.helpLink());
					app.setItemKey(itemKey);
					app.setImagePath(appStore.imagePath());
					app.setDomainName(appStore.domainName());
					app.setGalleryImages(appStore.galleryImages());
					app.setComponentPath(appStore.componentPath());
					app.setVariant(appStore.variant());
					app.setHideInAppstore(appStore.hideInAppstore());

					if (fqdn.startsWith("sk.iway.iwcm")) {
						if (appStore.custom().length>1) app.setCustom(appStore.custom()[0]);
						apps.add(app);
					}
					else {
						apps.add(0, app);
						if (appStore.custom().length>1) app.setCustom(appStore.custom()[0]);
						else app.setCustom(true);
					}

					Logger.debug(AppManager.class, "Adding app from annotation, key="+app.getNameKey()+" fqdn="+fqdn);

				} catch (Exception e) {
					Logger.error(AppManager.class, "Got exception: " + e.getMessage());
				}
			}
		}
    }

	/**
	 * Returns map of class names and jsp paths for replacing in appstore editor componentseg.:
	 * "sk.iway.iwcm.components.gallery.GalleryApp" -> "/components/gallery/gallery.jsp"
	 * @param request
	 * @return
	 */
	public static Map<String, String> getClassToJspReplaces(HttpServletRequest request) {
		Map<String, String> replaces = new Hashtable<>();
		List<AppBean> apps = getAppsList(request);
		for (AppBean app : apps) {
			String path = app.getComponentPath();
			if (Tools.isEmpty(path)) continue;

			//path could be coma separated, we need all of them
			String[] paths = Tools.getTokens(path, ",", true);
			for (String p : paths) {
				replaces.put(p, app.getComponentClickAction());
			}
		}
		return replaces;
	}

}
