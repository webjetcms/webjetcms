<%@page import="sk.iway.iwcm.Tools"%><%@page import="sk.iway.iwcm.FileTools,sk.iway.iwcm.Constants,sk.iway.iwcm.JsonTools,java.util.List,java.util.ArrayList"%><%@ page import="sk.iway.iwcm.components.dictionary.DictionaryDB"%><%
	sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/javascript");
	sk.iway.iwcm.PathFilter.setStaticContentHeaders("/_tmp_/ckeditor/custom/config.js", null, request, response);
%><%@ page pageEncoding="utf-8" contentType="text/javascript" %><%@
taglib prefix="iwcm" uri="/WEB-INF/iwcm.tld" %><iwcm:checkLogon admin="true" perms='<%=Constants.getString("webpagesFunctionsPerms")%>'/>
CKEDITOR.editorConfig = function( config )
{
	<% if ("false".equals(request.getSession().getAttribute("combineEnabled"))) { %>
		config.plugins =
			'basicstyles,' +
			'clipboard,' +
			'colorbutton,' +
			'colordialog,' +
			'contextmenu,' +
			'dragresize,' +
			'dialogadvtab,' +
			'elementspath,' +
			'enterkey,' +
			'entities,' +
			'find,' +
			'font,' +
			'format,' +
			'forms,' +
			'horizontalrule,' +
			'htmlwriter,' +
			'image,' +
			'indentlist,' +
			'indentblock,' +
			'justify,' +
			'language,' +
			'link,' +
			'list,' +
			'liststyle,' +
			//'magicline,' +
			'pastefromword,' +
			'pastetext,' +
			'removeformat,' +
			'showblocks,' +
			'showborders,' +
			'smiley,' +
			'sourcearea,' +
			'specialchar,' +
			'stylescombo,' +
			'tab,' +
			'table,' +
			'tabletools,' +
			'toolbar,' +
			'undo,' +
			'uploadimage,' +
			'uploadwidget,' +
			'wysiwygarea,' +
			'webjetcomponents,quicktable,forms';
	<% } %>

	config.title = false;

	config.entities_latin = false;
	config.pasteFromWordPromptCleanup = true;
	config.pasteFromWordRemoveStyles = true;
	config.pasteFromWordRemoveFontStyles = true;
	config.pasteTools_removeFontStyles = true;
	config.pasteFromWordDisallowedContent = <%=JsonTools.objectToJSON(Constants.getString("ckeditor_pasteFromWord_disallowedContent"))%>;
	config.disableNativeSpellChecker = false;
	config.editorAutomaticWordClean = <%=Constants.getBoolean("editorAutomaticWordClean")%>
	config.clipboard_handleImages = false;
	config.thumbServletAllowedSizeMode = <%=JsonTools.objectToJSON(Constants.getString("thumbServletAllowedSizeMode"))%>;
	config.thumbServletAllowedSizes = <%=JsonTools.objectToJSON(Constants.getString("thumbServletAllowedSizes"))%>;
	config.wjstylescombo_structure = {
		section: <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridSectionSelector"))%>,
		container: <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridContainerSelector"))%>,
		row: <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridRowSelector"))%>,
		column: <%=JsonTools.objectToJSON(Constants.getString("pageBuilderGridColumnSelector"))%>
	};

	<% if (Constants.getBoolean("ckeditor_styleComboEnabled")) { %>
	config.format_tags = 'p;h1;h2;h3;h4;h5;h6';
	<% } %>

	config.stylesSet = [
		{ name: 'Paragraph',		element: 'p' },
		{ name: 'Heading 1',		element: 'h1' },
		{ name: 'Heading 2',		element: 'h2' },
		{ name: 'Heading 3',		element: 'h3' },
		{ name: 'Heading 4',		element: 'h4' },
		{ name: 'Heading 5',		element: 'h5' },
		{ name: 'Heading 6',		element: 'h6' }
	];

	config.fillEmptyBlocks = function( element ) {
	    //if ( element.attributes[ 'class' ].indexOf( 'clear-both' ) != -1 )
	    //console.log(element);
	    if (element.name=="div") return false;

	    return true;
	};
	<%
	String toolbar = Constants.getString("ckeditor_toolbar");

	String customToolbar = null;
	if (Tools.isNotEmpty(Tools.getRequestParameter(request, "toolbar"))) customToolbar = Constants.getString("ckeditor_toolbar-"+Tools.getRequestParameter(request, "toolbar"));
	if (Tools.isNotEmpty(customToolbar)) toolbar = customToolbar;

	List<String> extraPlugins = new ArrayList<String>();
	if (Tools.isNotEmpty(Constants.getString("ckeditor_extraPlugins")))
	{
		extraPlugins.addAll(java.util.Arrays.asList(Constants.getArray("ckeditor_extraPlugins")));
	}

	if (Constants.getBoolean("ckeditor_styleComboEnabled")) {
		extraPlugins.add("wjstylescombo");
		toolbar = Tools.replace(toolbar, "'Styles'", "'WJStyles'");
	}

	String editorFontAwesomeCssPath = Constants.getString("editorFontAwesomeCssPath");
	System.out.println("editorFontAwesomeCssPath="+editorFontAwesomeCssPath);
	if (FileTools.isFile("/components/tooltip/tooltip.jsp") && DictionaryDB.getAll().size()>0)
	{
		if (toolbar.contains("'Tooltip'")==false) toolbar = Tools.replace(toolbar, "SpecialChar", "SpecialChar' , 'Tooltip");
	}
	String ckeditorSvgIconPath = Constants.getString("ckeditor_svgIcon_path");
	if (Tools.isNotEmpty(ckeditorSvgIconPath)) {
		extraPlugins.add("webjetsvgicon");
		if (toolbar.contains("'WebjetSvgIcon'")==false) toolbar = Tools.replace(toolbar, "SpecialChar", "WebjetSvgIcon");
		if (toolbar.contains("'WebjetFormButton'")==false) toolbar = Tools.replace(toolbar, "WebjetSvgIcon", "WebjetSvgIcon' , 'WebjetFormButton");
	}
	if (Tools.isNotEmpty(editorFontAwesomeCssPath)) {
		extraPlugins.add("fontawesome");
		if (toolbar.contains("'FontAwesome'")==false) toolbar = Tools.replace(toolbar, "SpecialChar", "FontAwesome");
	}
	%>

	config.webjetsvgicon = {
		spritePath: "<%=Constants.getString("ckeditor_svgIcon_path")%>",
		icons: <%=Constants.getString("ckeditor_svgIcon_icons")%>,
		iconWidth: <%=Constants.getString("ckeditor_svgIcon_width")%>,
		iconHeight: <%=Constants.getString("ckeditor_svgIcon_height")%>,
		sizes: "<%=Constants.getString("ckeditor_svgIcon_sizes")%>",
		colors: "<%=Constants.getString("ckeditor_svgIcon_colors")%>"
	};

	config.webjetformbutton = {
		baseClass: "<%=Constants.getString("ckeditor_button_baseClass")%>",
		sizes: "<%=Constants.getString("ckeditor_button_sizes")%>",
		types: "<%=Constants.getString("ckeditor_button_types")%>",
		textHiddenClass: "<%=Constants.getString("ckeditor_button_textHiddenClass")%>",
		allowedClasses: "<%=Constants.getString("ckeditor_button_allowedClasses")%>",
		deniedClasses: "<%=Constants.getString("ckeditor_button_deniedClasses")%>",
		attrs: "<%=Constants.getString("ckeditor_button_attrs")%>"
	};

	config.qtClass = "<%=Constants.getString("ckeditor_table_class")%>";
	config.tableCols = "<%=Constants.getString("ckeditor_table_cols")%>";
	config.tableRows = "<%=Constants.getString("ckeditor_table_rows")%>";
	config.qtWidth = "<%=Constants.getString("ckeditor_table_width")%>";
	config.qtHeight = "<%=Constants.getString("ckeditor_table_height")%>";
	config.qtBorder = "<%=Constants.getString("ckeditor_table_border")%>";
	config.qtCellPadding = "<%=Constants.getString("ckeditor_table_cellpadding")%>";
	config.qtCellSpacing = "<%=Constants.getString("ckeditor_table_cellspacing")%>";
	config.tableWrapperClass = "<%=Constants.getString("ckeditor_table_wrapper_class")%>";

	<% if ("true".equals(Tools.getRequestParameter(request, "inline"))) { %>
		config.extraPlugins = "<%=Tools.join(extraPlugins, ",")%>";
		config.sharedSpaces = {
		    top: 'wjInlineCkEditorToolbarElement'
		}
		config.removePlugins = 'maximize,resize,webjetfloatingtools';
		config.forceEnterMode = true;
	<% } else if ("standalone".equals(Tools.getRequestParameter(request, "toolbar"))) { %>
		config.extraPlugins = "codemirror<% if (extraPlugins.size() > 0) { out.print(","+Tools.join(extraPlugins, ",")); } %>";
		config.height = 600;
		config.removePlugins = 'floatingspace,sharedspace'
	<% } else { %>
		config.extraPlugins = "codemirror,codesnippet<% if (extraPlugins.size() > 0) { out.print(","+Tools.join(extraPlugins, ",")); } %>";
		config.removePlugins = 'floatingspace,sharedspace';
	<% } %>
	config.magicline_color="#f7ca18";
	config.magicline_initTooltip = function(handle, container) {
		// Page Builder uses the parent administration window's Bootstrap instance.
		const cms = config.magicline_id === "pb-wjmagicline" && window.WJ && window.parent !== window ? window.parent : window;
		if (!cms.WJ?.initTooltip || !cms.bootstrap?.Tooltip) return;
		const control = cms.jQuery(handle);
		control.attr("data-bs-title", handle.getAttribute("aria-label")).removeAttr("title");
		control.attr("data-bs-placement", "bottom").attr("data-bs-animation", "false");
		cms.WJ.initTooltip(control, "wj-magicline-tooltip", container);
		return function() {
			cms.bootstrap.Tooltip.getInstance(handle)?.dispose();
			control.off(".wjTooltipA11y").removeAttr("aria-describedby");
		};
	};
	config.magicline_triggers = { <%=Constants.getString("editorMagiclineElements")%> };
	config.magicline_id="";
	config.magicline_plusIcon='+';
	if (window.location.href.indexOf("inline")!=-1) {
		config.magicline_id="pb-wjmagicline";
		config.magicline_plusIcon='<span class="pb-wjmagicline-plusicon"></span>';
	}
	config.bodyId = "WebJETEditorBody";
	if (window.location.href.indexOf("inline")!=-1)
	{
		config.bodyClass = 'webjetInline';
	}
	config.editorFontAwesomeCssPath = "<%=editorFontAwesomeCssPath.replaceAll("\r", "\\\\r").replaceAll("\n", "\\\\n")%>";
	config.fontAwesomeCustomIcons = "<%=Constants.getString("editorFontAwesomeCustomIcons").replaceAll("\r", "\\\\r").replaceAll("\n", "\\\\n")%>";

	config.toolbar = [
		<%
		// Only the legacy inline toolbar provides GridEditorInit and the layout commands.
		String inlineMode = Tools.getRequestParameter(request, "inlineMode");
		if ("true".equals(Tools.getRequestParameter(request, "inline")) && !"pageBuilder".equals(inlineMode)
				&& (Constants.getBoolean("gridEditorEnabled") || "gridEditor".equals(inlineMode))) {
			toolbar += ",{ name: 'Layout', items: ['GridEditor','layout-desktop',';','layout-tablet','layout-mobile']}";
		}
		toolbar += ",{ name: 'AI', items: ['Aibutton']}";

		if (Tools.isNotEmpty(Constants.getString("ckeditor_pictureDialogBreakpoints")) && toolbar.contains("WebjetPicture")==false)
		{
			toolbar = Tools.replace(toolbar, "'Link'", "'Link' , 'WebjetPicture'");
		}

		out.print(toolbar);
		%>
	];

	<% if (Tools.isNotEmpty(Constants.getString("ckeditor_removeButtons"))) { %>
	    config.removeButtons = "<%=Constants.getString("ckeditor_removeButtons")%>";
	<% } %>

    config.floatingToolsGroups = [
        <%=Constants.getString("ckeditor_floatingToolsGroups")%>
    ];

	<% if (Tools.isNotEmpty(Constants.getString("ckeditor_pictureDialogBreakpoints"))) { %>
		config.pictureDialogBreakpoints = <%=Constants.getString("ckeditor_pictureDialogBreakpoints")%>;
	<% } %>
}
