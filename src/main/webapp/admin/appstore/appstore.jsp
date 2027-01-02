<%@page import="org.apache.commons.text.StringEscapeUtils"%>
<%@page import="org.jsoup.Jsoup"%>
<%@page import="java.text.BreakIterator"%>
<%@page import="sk.iway.iwcm.tags.support.ResponseUtils"%>
<%@page import="sk.iway.iwcm.admin.DocumentationTools"%>
<%@page import="sk.iway.iwcm.common.CloudToolsForCore"%>
<%@page import="sk.iway.iwcm.common.DocTools"%>
<%@page import="sk.iway.iwcm.editor.appstore.AppBean"%>
<%@page import="sk.iway.iwcm.editor.appstore.AppManager"%>
<%@page import="sk.iway.iwcm.editor.appstore.AppManager.Category"%>
<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8"  import="sk.iway.iwcm.system.*,sk.iway.iwcm.users.*,sk.iway.iwcm.*,java.util.*,java.io.*,sk.iway.iwcm.i18n.Prop"
%><%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm"
%><iwcm:checkLogon admin="true" perms='<%=Constants.getString("webpagesFunctionsPerms")%>'/><% request.setAttribute("closeTable", true);
%><%!

private static final Set<String> PHOTO_APPS = Set.of("menuGallery", "cmp_video", "cmp_news",
	"app-map", "cmp_content-block", "cmp_basket", "carousel_slider");

private static final Map<String, String> CAPTION_KEYS = Map.of(
	"menuGallery", "gallery", "cmp_video", "video", "cmp_news", "news",
	"app-map", "map", "formsimple", "formsimple", "cmp_calendar", "calendar");

private String attributeText(Prop prop, String key) {
	return ResponseUtils.filter(StringEscapeUtils.unescapeHtml4(prop.getText(key)));
}

private String firstPreview(AppBean app) {
	List<String> images = app.getGalleryImages();
	return images.isEmpty() ? "" : images.get(0);
}

private String appDescription(AppBean app, Prop prop) {
	String key = app.getDescriptionKey();
	if (key.contains(" ") && Tools.isNotEmpty(app.getDescKey())) return key;
	String text = prop.getText(key);
	return text == null || text.equals(key) ? "" : Tools.replace(text, "\n", "<br/>");
}

private String descriptionPreview(String description, BreakIterator sentences) {
	String text = description.contains("<") || description.contains("&") ? Jsoup.parseBodyFragment(description).text() : description;
	if (text.isBlank()) return "";
	sentences.setText(text);
	text = text.substring(0, sentences.next()).strip();
	// Bound the accessible name even when the description contains no punctuation.
	return text.length() > 160 ? Tools.truncateText(text, 160) + "…" : text;
}

private String appKey(AppBean app) {
	return DocTools.removeChars(app.getNameKey(), true).replace('.', '-');
}

private String appIcon(AppBean app) {
	String image = app.getImagePath();
	if (Tools.isNotEmpty(image) && image.contains("/")) {
		return "<img src=\"" + ResponseUtils.filter(image) + "\" alt=\"\" />";
	}
	String icon = Tools.isNotEmpty(image) && image.startsWith("ti") && image.contains(" ") ? image : "ti ti-apps";
	return "<i class=\"fa-icon " + ResponseUtils.filter(icon) + "\" aria-hidden=\"true\"></i>";
}

private String editorUrl(AppBean app, String query) {
	return ResponseUtils.filter(app.getEditorUrl(query));
}

%><%
	Prop prop = Prop.getInstance(sk.iway.iwcm.Constants.getServletContext(), request);
	request.setAttribute("dialogTitle", prop.getText("components.cloud.apps.title"));
	request.setAttribute("dialogDesc", prop.getText("components.cloud.apps.description"));
	request.setAttribute("iconLink", "/components/_common/admin/inline/editor-components.gif");

	response.setHeader("X-UA-Compatible", "IE=edge");
	request.setAttribute("X-UA-Compatible", "IE=edge");

	int docId = Tools.getIntValue(Tools.getRequestParameter(request, "docId"), -1);
	int groupId = Tools.getIntValue(Tools.getRequestParameter(request, "groupId"), -1);
	String title = Tools.getRequestParameter(request, "title");

	String editorQuery = "?docId=" + docId + "&groupId=" + groupId + "&title=" + Tools.URLEncode(title);

	List<String> promoKeys = Arrays.asList(Tools.getTokens(Constants.getString("appstorePromo"), ","));
	String domain = CloudToolsForCore.getDomainName();
	List<AppBean> appsList = new ArrayList<>();
	Map<String, AppBean> appsByKey = new HashMap<>();
	List<AppBean> featuredApps = new ArrayList<>();
	for (AppBean app : AppManager.getAppsList(request, true)) {
		if (!app.isAllowedForDomain(domain)) continue;
		if ("components.user.title".equals(app.getNameKey()) || "components.form.title".equals(app.getNameKey())) continue;
		appsList.add(app);
		appsByKey.putIfAbsent(app.getCategoryItemKey(), app);
		if (promoKeys.contains(app.getComponentClickAction()) || promoKeys.contains(app.getItemKey())) featuredApps.add(app);
	}

	BreakIterator sentences = BreakIterator.getSentenceInstance(Locale.ROOT);
	List<String> descriptions = appsList.stream().map(app -> appDescription(app, prop)).toList();
	Prop categoryProp = Prop.getInstance(Constants.getString("defaultLanguage", "sk"));
	List<Category> availableCategories = AppManager.getCategories(appsList);
	Map<String, List<Category>> memberships = new HashMap<>();
	Map<String, Category> featuredViews = new LinkedHashMap<>();
	if (!featuredApps.isEmpty()) featuredViews.put("discover", null);
	for (Category category : availableCategories) {
		if (!category.featuredAppKeys().isEmpty()) featuredViews.put(category.id(), category);
		for (String key : category.appKeys()) memberships.computeIfAbsent(key, k -> new ArrayList<>()).add(category);
	}
%><!DOCTYPE html>
<html lang="<%=ResponseUtils.filter(Prop.getLngForJavascript(request))%>">

<head>
<title><iwcm:text key="components.appstore.heading"/></title>
<iwcm:combine type="js" set="adminJqueryJs" />

<script type="text/javascript" src="jquery.cycle.js"></script>

<iwcm:combine type="css" set="adminStandardCssWj9" />

<script src="appstore.js?v=<%=Tools.getNow()%>" defer></script>
<link rel="stylesheet" href="appstore-new.css?v=<%=Tools.getNow()%>" />
</head>
<body>

<div class="appStore clearfix">
	<div class="catalog" data-discover-apps="<%=attributeText(categoryProp, "components.appstore.category.discover.apps")%>"
		data-results-label="<%=attributeText(prop, "components.search.search_results")%>">
		<nav class="library" aria-label="<%=attributeText(prop, "components.appstore.library")%>">
			<div class="rail">
				<div class="overline"><iwcm:text key="components.appstore.library"/></div>
				<button type="button" class="nav-choice" data-view="discover" aria-current="true"><i class="ti ti-compass" aria-hidden="true"></i><iwcm:text key="components.appstore.discover"/></button>
				<button type="button" class="nav-choice" data-view="all"><i class="ti ti-apps" aria-hidden="true"></i><iwcm:text key="components.appstore.all"/></button>
				<% if (!availableCategories.isEmpty()) { %>
				<div class="overline categories-label"><iwcm:text key="components.appstore.categories"/></div>
				<% for (Category category : availableCategories) { %>
				<button type="button" class="nav-choice" data-view="<%=category.id()%>"><i class="ti ti-<%=category.icon()%>" aria-hidden="true"></i><%=ResponseUtils.filter(category.label(prop))%></button>
				<% } } %>
			</div>
			<select class="mobile-view form-select" aria-label="<%=attributeText(prop, "components.appstore.library")%>">
				<option value="" disabled hidden><iwcm:text key="components.search.search_results"/></option>
				<option value="discover"><iwcm:text key="components.appstore.discover"/></option>
				<option value="all"><iwcm:text key="components.appstore.all"/></option>
				<% for (Category category : availableCategories) { %>
				<option value="<%=category.id()%>"><%=ResponseUtils.filter(category.label(prop))%></option>
				<% } %>
			</select>
		</nav>
		<header class="block-header">
			<span class="store-brand"><i class="ti ti-apps" aria-hidden="true"></i> WebJET CMS</span>
			<div class="app-search">
				<i class="ti ti-search" aria-hidden="true"></i>
				<input type="search" id="search" class="search form-control" aria-label="<%=attributeText(prop, "components.search.search")%>" placeholder="<%=attributeText(prop, "components.search.search")%>">
				<button type="button" class="clear-search" aria-label="<%=attributeText(prop, "components.appstore.clear")%>" hidden><i class="ti ti-x" aria-hidden="true"></i></button>
			</div>
		</header>
		<main class="catalog-content">
			<div class="overline catalog-kicker"><i class="ti ti-sparkles" aria-hidden="true"></i> <iwcm:text key="components.cloud.apps.featured"/></div>
			<h1 aria-live="polite" aria-atomic="true"><span class="view-title"><iwcm:text key="components.appstore.discover"/></span> <span class="result-count" hidden></span></h1>
			<div class="featured-views">
			<% for (Map.Entry<String, Category> view : featuredViews.entrySet()) {
				Category selectedCategory = view.getValue();
				List<AppBean> posters = selectedCategory == null ? featuredApps : selectedCategory.featuredAppKeys().stream().map(appsByKey::get).toList();
			%>
			<template data-view="<%=view.getKey()%>">
			<section class="promoBox" aria-label="<%=attributeText(prop, "components.cloud.apps.featured")%>">
				<% for (AppBean app : posters) {
					String cover = firstPreview(app);
					boolean copper = cover.startsWith("/components/basket/screenshot-1");
					boolean block = cover.startsWith("/components/content-block/screenshot-1");
					Category category = selectedCategory == null ? memberships.get(app.getCategoryItemKey()).get(0) : selectedCategory;
					String captionKey = CAPTION_KEYS.get(app.getCategoryItemKey());
					String posterClass = "";
					if (copper) {
						posterClass = " copper";
						captionKey = "shop";
					} else if (block) {
						captionKey = "block";
					} else if (!cover.isEmpty() && !PHOTO_APPS.contains(app.getCategoryItemKey())) {
						posterClass = " framed-preview";
					}
				%>
				<div class="promoApp<%=posterClass%>" id="promo-<%=appKey(app)%>">
					<button type="button" class="app-choice" aria-controls="app-detail-<%=appsList.indexOf(app)%>">
						<% if (!cover.isEmpty()) { %>
						<span class="cover-art<%=block ? " block-photo" : ""%>"><img src="<%=ResponseUtils.filter(cover)%>" alt=""></span>
						<% } else { %><span class="cover-icon"><%=appIcon(app)%></span><% } %>
						<span class="poster-tag"><i class="ti ti-<%=category.icon()%>" aria-hidden="true"></i><%=ResponseUtils.filter(category.label(prop))%></span>
						<span class="poster-copy"><span class="title"><iwcm:text key="<%=app.getNameKey()%>"/></span>
							<% if (captionKey != null) { %><span class="poster-caption"><iwcm:text key='<%="components.appstore.caption." + captionKey%>'/></span><% } %>
							<% if (!app.isFree()) { %><span class="poster-caption"><%=app.getPriceEur()%> €</span><% } %>
						</span>
					</button>
					<a href="<%=editorUrl(app, editorQuery)%>" class="buy" aria-label="<%=attributeText(prop, "components.appstore.insert")%> – <%=attributeText(prop, app.getNameKey())%>"><i class="ti ti-plus" aria-hidden="true"></i><span><iwcm:text key="components.appstore.insert"/></span></a>
				</div>
				<% } %>
			</section>
			</template>
			<% } %>
			</div>
			<section class="menuBox" aria-label="<%=attributeText(prop, "components.appstore.heading")%>">
				<div class="list-header">
					<h2><iwcm:text key="components.appstore.more"/></h2>
					<button type="button" class="see-all"><iwcm:text key="components.appstore.showAll"/> <i class="ti ti-arrow-right" aria-hidden="true"></i></button>
				</div>
				<div class="card-grid">
					<% for (int i = 0; i < appsList.size(); i++) {
						AppBean app = appsList.get(i);
						String itemKey = app.getCategoryItemKey();
						String thumb = PHOTO_APPS.contains(itemKey) ? firstPreview(app) : "";
						List<Category> categories = memberships.get(itemKey);
						String subtitle = descriptionPreview(descriptions.get(i), sentences);
						if (Tools.isEmpty(subtitle)) subtitle = categories.get(0).label(prop);
					%>
					<button type="button" class="app-choice menu-app" id="<%=appKey(app)%>" aria-controls="app-detail-<%=i%>" data-item-key="<%=ResponseUtils.filter(itemKey)%>" data-app-action="<%=ResponseUtils.filter(app.getComponentClickAction())%>" data-categories="<%=categories.stream().map(Category::id).collect(java.util.stream.Collectors.joining(" "))%>">
						<span class="icon-tile"><% if (!thumb.isEmpty()) { %><img class="thumb-photo" src="<%=ResponseUtils.filter(thumb)%>" loading="lazy" alt=""><% } else { %><%=appIcon(app)%><% } %></span>
						<span class="info">
							<span class="title"><iwcm:text key="<%=app.getNameKey()%>"/></span>
							<span class="subtitle"><%=ResponseUtils.filter(subtitle)%></span>
							<% if (!app.isFree()) { %><span class="price">· <%=app.getPriceEur()%> €</span><% } %>
						</span>
						<i class="ti ti-chevron-right" aria-hidden="true"></i>
					</button>
					<% } %>
				</div>
				<div class="empty-results" hidden>
					<i class="ti ti-search" aria-hidden="true"></i>
					<p><iwcm:text key="components.monitoring.no_results"/></p>
				</div>
			</section>
		</main>
	</div>
	<div class="store" data-help-base="<%=ResponseUtils.filter(DocumentationTools.getBaseUrl())%>/latest/<%=DocumentationTools.normalizeLanguage(PageLng.getUserLng(request))%>/">
		<% for (int i = 0; i < appsList.size(); i++) {
			AppBean app = appsList.get(i); %>
			<div id="app-detail-<%=i%>" class="app app-<%=appKey(app)%>">
				<div class="app-header content">
					<div class="container">
					<button type="button" class="button-back"><i class="ti ti-arrow-left" aria-hidden="true"></i><iwcm:text key="components.appstore.return"/></button>
					</div>
				</div>
				<div class="content app-info">
					<div class="container">
						<div class="row">
							<div class="col-sm-2 img">
								<%=appIcon(app)%>
							</div>
							<div class="col-sm-6 app-name">
								<h2><iwcm:text key="<%=app.getNameKey() %>"/></h2>
								<%	if (app.isFree()) {%><span class="price free"><iwcm:text key="components.cloud.appstore.free"/></span><% } else { %><span class="price"><%=app.getPriceEur() %> €</span><% } %>
							</div>
							<div class="col-sm-4 app-buy">
								<a href="<%=editorUrl(app, editorQuery)%>" class="buy"><iwcm:text key="components.cloud.apps.insertToYourSite"/></a>
							</div>

						</div>
					</div>
				</div>

				<div class="content app-desc">
					<div class="container-lg">
						<div class="row">
							<% List<String> galleryImages = app.getGalleryImages();
							if (!galleryImages.isEmpty()) { %>
								<div class="col-sm-8 gallery">
									<ul>
									<% for (String path : galleryImages) { %>
										<li><p class="text-center"><img class="img-responsive img-fluid" src="<%=ResponseUtils.filter(path)%>" alt="" loading="lazy" /></p></li>
									<% } %>
									</ul>
								</div>
							<% } %>
							<div class="col-sm-4">
								<div class="description"><%=descriptions.get(i)%></div>
								<% if (Tools.isNotEmpty(app.getHelpLink())) { %>
								<button type="button" class="button-help mt-3" data-help-link="<%=ResponseUtils.filter(app.getHelpLink())%>">
									<i class="ti ti-external-link" aria-hidden="true"></i><iwcm:text key="components.appstore.moreInfo"/>
									<span class="visually-hidden">(<iwcm:text key="admin.quickSearch.newTab.js"/>)</span>
								</button>
								<% } %>
							</div>
						</div>
					</div>
				</div>
			</div>
		<% } %>
	</div>
</div>
</body>
</html>
