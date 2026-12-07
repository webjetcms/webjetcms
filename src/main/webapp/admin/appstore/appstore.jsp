<%@page import="sk.iway.iwcm.tags.support.ResponseUtils"%>
<%@page import="sk.iway.iwcm.doc.DocDB"%>
<%@page import="sk.iway.iwcm.common.DocTools"%>
<%@page import="sk.iway.iwcm.editor.appstore.AppBean"%>
<%@page import="sk.iway.iwcm.editor.appstore.AppManager"%>
<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8"  import="sk.iway.iwcm.system.*,sk.iway.iwcm.users.*,sk.iway.iwcm.*,java.util.*,java.io.*,sk.iway.iwcm.i18n.Prop"
%><%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm"
%><iwcm:checkLogon admin="true" perms='<%=Constants.getString("webpagesFunctionsPerms")%>'/><% request.setAttribute("closeTable", true);
%><%!

private String formatDesc(String desc) {
	if (desc == null) return "";
	desc = Tools.replace(desc, "\n", "<br/>");
	return desc;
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
	String action = app.getComponentClickAction();
	return ResponseUtils.filter(action.startsWith("/") ? action : "/components/" + action + "/editor_component.jsp" + query);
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
	String domain = DocDB.getDomain(request);
	if (domain != null) domain = domain.toLowerCase();
	List<AppBean> appsList = new ArrayList<>();
	List<AppBean> featuredApps = new ArrayList<>();
	for (AppBean app : AppManager.getAppsList(request, true)) {
		if (Tools.isNotEmpty(app.getDomainName()) && !app.getDomainName().contains(domain)) continue;
		if ("components.user.title".equals(app.getNameKey()) || "components.form.title".equals(app.getNameKey())) continue;
		appsList.add(app);
		if (promoKeys.contains(app.getComponentClickAction()) || promoKeys.contains(app.getItemKey())) featuredApps.add(app);
	}

%><!DOCTYPE html>
<html>

<head>
<title><iwcm:text key="components.appstore.heading"/></title>
<iwcm:combine type="js" set="adminJqueryJs" />


<script type="text/javascript" src="/components/_common/javascript/jquery.cookie.js"></script>
<script type="text/javascript" src="jquery.mousewheel.js"></script>
<script type="text/javascript" src="jquery.cycle.js"></script>

<iwcm:combine type="css" set="adminStandardCssWj9" />

<script type="text/javascript">

let activeDetail = null;

function Ok() {
	if (activeDetail) activeDetail.querySelector(".buy").click();
	return false;
}

$(function () {
	$("div.gallery ul").each(function(i){

		// zobrazujem pretoze cycle nieco pokazi na skrytom dive
		$(this).parents(".app").show();

		// vytvaram pagere pre vsetky galerie
		$(this).parent(".gallery").append('<div class="cycle-pager cycle-pager'+ i +'"></div>');

		// cycle na vsetky ul v galeriach
		$(this).cycle({
			pager:  '.cycle-pager' + i,
			/*
		   next:   '.cycle-next',
		   prev:   '.cycle-prev',
		 	timeout: 0,
		 	*/
		   cleartypeNoBg: true
		});

		$(this).parents(".app").hide();
	});


	const search = document.getElementById("search");
	const cards = Array.from(document.querySelectorAll(".menu-app"));
	const catalog = $(".block-header, .catalog");
	let opener = null;
	let catalogScroll = 0;

	function normalize(value) {
		return value.trim().normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
	}

	function filterApps() {
		const query = normalize(search.value);
		let count = 0;
		for (const card of cards) {
			card.hidden = !normalize(card.querySelector(".title").textContent).includes(query);
			if (!card.hidden) count++;
		}
		$(".promoBox, .catalog-heading").prop("hidden", !!query);
		$(".results-heading").prop("hidden", !query);
		$(".result-count").text(count);
		$(".empty-results").prop("hidden", count > 0);
		$(".clear-search").prop("hidden", !search.value);
	}

	$(search).on("input", function () {
		filterApps();
		window.scrollTo(0, 0);
	});
	$(".clear-search").on("click", function () {
		search.value = "";
		$(search).trigger("input");
		search.focus();
	});

	$(".app-choice").on("click", function () {
		opener = this;
		catalogScroll = window.scrollY;
		activeDetail = document.getElementById(this.getAttribute("aria-controls"));
		catalog.hide();
		$(activeDetail).show();
		window.scrollTo(0, 0);
		activeDetail.querySelector(".button-back").focus();
	});

	$(".button-back").on("click", function () {
		$(activeDetail).hide();
		activeDetail = null;
		catalog.show();
		window.scrollTo(0, catalogScroll);
		opener.focus({ preventScroll: true });
	});
});
</script>
<link rel="stylesheet" href="appstore-new.css?t=<%=Tools.getNow() %>" />
</head>
<body>

<div class="appStore clearfix">
	<div class="block-header">
		<div class="container">
			<div class="app-search">
				<i class="ti ti-search" aria-hidden="true"></i>
				<input type="search" id="search" class="search form-control" aria-label="<iwcm:text key="components.search.search"/>" placeholder="<iwcm:text key="components.search.search"/>">
				<button type="button" class="clear-search" aria-label="<iwcm:text key="components.general.filter.title"/>" hidden><i class="ti ti-x" aria-hidden="true"></i></button>
			</div>
		</div>
	</div>
	<div class="catalog container">
		<% if (!featuredApps.isEmpty()) { %>
		<section class="promoBox" aria-labelledby="featured-heading">
			<h2 id="featured-heading"><i class="ti ti-star" aria-hidden="true"></i><iwcm:text key="components.cloud.apps.featured"/></h2>
			<div class="card-grid">
				<% for (AppBean app : featuredApps) { %>
				<div class="promoApp" id="promo-<%=appKey(app)%>">
					<button type="button" class="app-choice" aria-controls="app-detail-<%=appsList.indexOf(app)%>">
						<span class="icon-tile"><%=appIcon(app)%></span>
						<span class="info">
							<span class="title"><iwcm:text key="<%=app.getNameKey()%>"/></span>
							<span class="price"><%=app.isFree() ? prop.getText("components.cloud.appstore.free") : app.getPriceEur() + " €"%></span>
						</span>
					</button>
					<a href="<%=editorUrl(app, editorQuery)%>" class="buy"><i class="ti ti-plus" aria-hidden="true"></i><iwcm:text key="components.cloud.apps.insertToYourSite"/><span class="visually-hidden"> – <iwcm:text key="<%=app.getNameKey()%>"/></span></a>
				</div>
				<% } %>
			</div>
		</section>
		<% } %>
		<section class="menuBox" aria-labelledby="catalog-heading">
			<h2 id="catalog-heading" aria-live="polite" aria-atomic="true">
				<i class="ti ti-apps" aria-hidden="true"></i>
				<span class="catalog-heading"><iwcm:text key="components.appstore.heading"/></span>
				<span class="results-heading" hidden><iwcm:text key="components.search.search_results"/></span>
				<span class="result-count"><%=appsList.size()%></span>
			</h2>
			<div class="card-grid">
				<% for (int i = 0; i < appsList.size(); i++) {
					AppBean app = appsList.get(i); %>
				<button type="button" class="app-choice menu-app" id="<%=appKey(app)%>" aria-controls="app-detail-<%=i%>" data-app-action="<%=ResponseUtils.filter(app.getComponentClickAction())%>">
					<span class="icon-tile"><%=appIcon(app)%></span>
					<span class="info">
						<span class="title"><iwcm:text key="<%=app.getNameKey()%>"/></span>
						<span class="price"><%=app.isFree() ? prop.getText("components.cloud.appstore.free") : app.getPriceEur() + " €"%></span>
					</span>
					<i class="ti ti-chevron-right" aria-hidden="true"></i>
				</button>
				<% } %>
			</div>
			<div class="empty-results"<%=appsList.isEmpty() ? "" : " hidden"%>>
				<i class="ti ti-search" aria-hidden="true"></i>
				<p><iwcm:text key="components.monitoring.no_results"/></p>
			</div>
		</section>
	</div>
	<div class="store">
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
							<% if (app.getGalleryImages()!=null && !app.getGalleryImages().isEmpty()) { %>
								<div class="col-sm-8 gallery">
									<ul>
									<% for (String path : app.getGalleryImages()) { %>
										<li><p class="text-center"><img class="img-responsive img-fluid" src="<%=ResponseUtils.filter(path)%>" alt="" loading="lazy" /></p></li>
									<% } %>
									</ul>
								</div>
							<% } %>
							<div class="col-sm-4">
								<div class="description">
									<%
									if(Tools.isNotEmpty(app.getDescriptionKey()) && app.getDescriptionKey().indexOf(" ") > -1) out.print(app.getDescriptionKey());
									else out.print(formatDesc(prop.getText(app.getDescriptionKey())));
									%>
								</div>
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
