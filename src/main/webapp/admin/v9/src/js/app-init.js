import Scrollbar from 'smooth-scrollbar';
import Ninja from '../js/global-functions.js';
import WJ from './webjet.js';
import { initQuickSearch } from './quick-search';
import {EditorAi} from '../../npm_packages/webjetdatatables/editor-ai'

let scrollbarMenu;
WJ.initAdminPage = () => window.domReady.add(initPage, 1, true);
WJ.disposeAdminPage = disposeAdminPage;
WJ.closeAdminPageDialogs = closeAdminPageDialogs;
WJ.hasUnsavedAdminChanges = hasUnsavedAdminChanges;
WJ.initAdminPage();

window.webjetTranslationService.onAfterLoad(() => {
    $(document).ready(() => {
        initShell();
        window.domReady.fire();
        WJ.initAdminNavigation?.();
    });
}, true).load();

// =======================
// In iframe dialog view
// =======================
if (window != window.top) {
    //nastavujeme takto, aby sa to nastavilo ihned pred renderingom
    if (window.location.href.indexOf("showOnlyEditor=true")!=-1) {
        document.getElementsByTagName("html")[0].classList.add("in-iframe");
    } else {
        document.getElementsByTagName("html")[0].classList.add("in-iframe-show-table");
    }
    if (window.location.href.indexOf("showEditorFooterPrimary=true")!=-1) {
        document.getElementsByTagName("html")[0].classList.add("in-iframe-show-footer-primary");
    }
}

window.initSubmenuTabsClick = function() {
    //handle tabs click - we need also to execute link so it cant be BS tabs
    var $tabs = $(".ly-submenu .md-tabs li").not(".binded");
    if ($tabs.length === 0) return;
    $tabs.addClass("binded");
    $tabs.on("click", "a", function(e) {

        if (e.ctrlKey || e.metaKey || e.shiftKey || e.altKey || this.target === "_blank") return;
        let $this = $(this);
        let isActive = $this.hasClass("active");

        if (isActive && $this.closest("ul").css("position") === "relative") {
            $this.closest("ul").addClass("open");
            e.preventDefault();
            return;
        }

        // Document links become active when the destination is ready. In-page tabs switch immediately.
        const href = $this.attr("href") || "";
        const samePageAnchor = this.hash && this.origin === location.origin && this.pathname === location.pathname && this.search === location.search;
        if (!samePageAnchor && !href.startsWith("#") && !href.startsWith("javascript:")) return;
        const $active = $this.parents(".md-tabs").find("li a.active");
        if (samePageAnchor && !location.hash && !e.isDefaultPrevented()) $active.attr("data-wj-default-tab", "");
        $active.removeClass("active");
        $this.addClass("active").closest("ul").removeClass("open");
        if ($(".ly-sidebar").hasClass("active")) $(".js-sidebar-toggler").trigger("click");
    });
}

function initShell() {
    initQuickSearch();
    WJ.initHelpMenu();
    WJ.initUserMenu();

    window.addEventListener("hashchange", event => {
        if (event.oldURL.split("#")[0] !== event.newURL.split("#")[0]) return;
        const link = location.hash
            ? Array.from(document.querySelectorAll(".ly-submenu a.nav-link")).find(anchor => anchor.href === location.href)
            : document.querySelector(".ly-submenu [data-wj-default-tab]");
        if (!link || link.classList.contains("active")) return;
        if (link.dataset.wjToggle === "tab") {
            // Run both native and jQuery tab handlers without adding a history entry.
            const click = new MouseEvent("click", { bubbles: true, cancelable: true });
            click.preventDefault();
            link.dispatchEvent(click);
            return;
        }
        $(link).closest(".md-tabs").find("a.active").removeClass("active");
        link.classList.add("active");
    });

    // =======================
    // In iframe dialog view
    // =======================
    //console.log("window.parent.WJ=", window.parent.WJ);
    if (window != window.top && typeof window.parent.WJ != "undefined" && typeof window.parent.WJ.dispatchEvent != "undefined") {
        window.parent.WJ.dispatchEvent('WJ.iframeLoaded', {
            window: window
        });
    }

    // =======================
    // SCROLLBAR INIT
    // =======================

    scrollbarMenu = Scrollbar.init(document.querySelector('.menu-wrapper'), {
        damping: 0.2
    });

    const scrollbarMain = Scrollbar.init(document.querySelector('.ly-content-wrapper .ly-content'));
    window.scrollbarMain = scrollbarMain;
    Scrollbar.detachStyle();

    // =======================
    // MENU EVENTS INIT
    // =======================

    $(".md-large-menu__item__link").on("click", function (e) {

        e.preventDefault();

        if ($(this).parent(".md-large-menu__item").hasClass("md-large-menu__item--active")==false) {

            $(".md-large-menu__item").not($(this).parent(".md-large-menu__item")).removeClass("md-large-menu__item--active");
            $(this).parent(".md-large-menu__item").addClass("md-large-menu__item--active");

            var menuId = $(this).attr("data-menu-id");

            $(".md-main-menu").removeClass("md-main-menu--open");
            $('.md-main-menu[data-menu-id="' + menuId + '"]').addClass("md-main-menu--open");
            $(".md-main-menu__item").removeClass("md-main-menu__item--open");
        }

        scrollbarMenu.scrollTop = 0;
    });

    //sidebar toogler responsive
    $(".js-sidebar-toggler").on("click", function(e) {
        $("div.ly-sidebar").toggleClass("active");
        $("div.ly-page-wrapper").toggleClass("active");
        $(this).children("i").toggleClass("ti-x");
        //hide sub-menu
        $(".ly-header .ly-submenu .md-tabs ul.nav").removeClass("open");

    });

    // =======================
    // NINJA INIT
    // =======================

    Ninja.init({
        debug: false
    });


    initControls($(".ly-header, .ly-sidebar, #datatableImportModal, #datatableExportModal, #modalIframe"));
    // =======================
    // GLOBAL LNG
    // =======================

    var userLng = window.userLng;

    // =======================
    // MOMENT INIT
    // =======================

    moment.updateLocale(userLng, {invalidDate: ""});
    moment.locale(userLng);

    // =======================
    // NUMERAL INIT
    // =======================

    numeral.locale(userLng);

    // =======================
    // Drzanie session
    // =======================
    WJ.keepSession();

    window.addEventListener("beforeunload", event => {
        if (hasUnsavedAdminChanges()) {
            event.preventDefault();
            event.returnValue = WJ.translate("admin.confirmExitMessage.js");
        }
    });

    //useredit profile dialog clickink on name in header
    window.openProfileDialog = function(userId, onlyself) {
        var width = Math.min(1170, $(window).innerWidth());
        var height = $(window).innerHeight()-32-71-20;

        var url = '/admin/v9/users/user-list/?showOnlyEditor=true&id='+userId;
        if (onlyself) url = '/admin/v9/users/self/?showOnlyEditor=true&id='+userId;

        WJ.openIframeModal({
            url: url,
            width: width,
            height: height,
            buttonTitleKey: "button.save",
            closeButtonPosition: "close-button-over",
            okclick: function() {
                $('#modalIframeIframeElement').contents().find('div.modal.DTED.show div.DTE_Footer button.btn-primary').trigger("click");
                return false;
            },
            onload: function(detail) {
                let iframeWindow = detail.window;
                iframeWindow.addEventListener("WJ.DTE.close", function(event) {
                    WJ.notifyInfo(WJ.translate("user.profile.save.title.js"), WJ.translate("user.profile.save.notifyText.js"), 10000, [
                        {
                            "title": WJ.translate("menu.logout"),
                            "cssClass": "btn btn-primary",
                            "icon": "ti ti-logout",
                            "click": "window.location.href=$('.js-logout-toggler').attr('href')"
                        }
                    ]);
                    setTimeout(function() {
                        WJ.closeIframeModal();
                    }, 300);
                });
                iframeWindow.addEventListener("WJ.DTE.open", function(event) {
                    iframeWindow.$("#modalIframeLoader").css("display", "none");
                });
            }
        });
    }

}

function hasUnsavedAdminChanges() {
    if (document.querySelector("webjet-overview-dashboard")?.dashboardController?.editor?.dirty) return true;
    const finderElement = document.querySelector("#finder");
    const finder = finderElement?.elfinder;
    if (finder && $(finderElement).is(":visible") && !finder.pauseUnloadCheck()) {
        const confirm = finder.options.windowCloseConfirm || [];
        if ((confirm.includes("hasNotifyDialog") && finder.ui?.notify?.children().length > 0) ||
            (confirm.includes("editingFile") && finderElement.querySelector("." + finder.res("class", "editing"))) ||
            (confirm.includes("hasSelectedItem") && Object.keys(finder.selected()).length > 0) ||
            (confirm.includes("hasClipboardData") && Object.keys(finder.clipboard()).length > 0)) return true;
    }
    if (location.pathname.includes("/apps/image-editor") || location.pathname.includes("/admin/v9/webpages/component/")) return false;
    return $("div.modal.DTED.show:visible").length > 0 && !window.currentUser.login.startsWith("tester");
}

/** Initialize controls before moving dialogs and alerts out of their page. */
function initControls($root, pageOwned = false) {
    WJ.initTooltip($root.find('[data-toggle*="tooltip"], [data-bs-toggle*="tooltip"]'));
    $root.find('[data-toggle*="modal"]').on("click", function () {
        $($(this).data("target")).modal({backdrop: 'static', keyboard: false});
    });
    $root.find(".modal-dialog").draggable({ handle: ".modal-title", cursor: "move" });
    WJ.initSelectPicker($root);
    const $moved = $root.find(".modal, .alert-dismissible").add($root.filter(".modal, .alert-dismissible"));
    if (pageOwned) $moved.attr("data-wj-page-owned", "");
    $moved.filter(".modal").attr("data-keyboard", false).attr("data-backgrop", "static");
    $moved.appendTo(document.body);
}

/** Initialize the new content after the shell and before view-specific ready handlers. */
function initPage() {
    updateNavigation();
    const $main = $("#main-content");
    initControls($main, true);
    initTree();
    (WJ.adminPage || window).setTimeout(() => {
        $main.find("input.autocomplete").each((index, input) => new AutoCompleter($(input)).autobind());
    }, 1000);
    initAiOtherButtons();
}

function updateNavigation() {
    const page = WJ.adminPage || window;
    function hideFirstBreadcrumbItem(a, mainTitle) {
        //if there is element in .md-breadcrumb .nav .nav-item .nav-link with same name hide it
        let breadcrumb = $(".ly-content .md-breadcrumb .nav .nav-item");
        let hidenCount = 0;
        breadcrumb.each(function() {
            let $this = $(this);
            //console.log("Comparing: this=", $this.text(), "a=", a.text());
            if ($this.text()==a.text() || $this.text()==mainTitle) {
                $this.hide();
                hidenCount++;
            }
        });
        if (breadcrumb.length===hidenCount) {
            //console.log("Hiding whole breadcrumb, length=", breadcrumb.length, "hidenCount=", hidenCount);
            //if only one element in breadcrumb hide whole breadcrumb
            breadcrumb.first().parents(".md-breadcrumb").hide();
        }
    }

    var current = location.pathname;
    //../logon-user-details/ nemame v menu, chceme zobrazit menu polozku .../logon-user/
    current = current.replace("index-details", "");
    current = current.replace("index-detail", "");
    current = current.replace("-details", "");
    current = current.replace("-detail", "");
    if (current.endsWith("/") === false && current.indexOf(".") === -1) {
        current += "/";
    }
    var search = location.search;
    if (search!=null && search.indexOf("?menu=")==0) current = current + search;
    var currentWithHash = current+window.location.hash;
    currentWithHash = currentWithHash.replace("?#", "#");
    if ("/admin/v9/webpages/linkcheck/"==current) current = "/admin/v9/webpages/web-pages-list/";

    //console.log("Current=", current, "currentWithHash=", currentWithHash);

    $('.md-main-menu__item__link, .md-main-menu__item__sub-menu__item__link').each(function () {
        let $this = $(this);

        //console.log("Comparing: this=", $this.attr('href'), "current=", current, " eq=", ($this.attr('href')==current));
        if ($this.attr('href') === current || $this.attr('href') === currentWithHash) {
            $this.parents(".md-main-menu__item__sub-menu__item").addClass("md-main-menu__item__sub-menu__item--active");

            let mainMenuItem = $this.parents(".md-main-menu__item");
            mainMenuItem.addClass("md-main-menu__item--active");
            //mainMenuItem.addClass("md-main-menu__item--open");

            let mainMenu = $this.parents(".md-main-menu");
            mainMenu.addClass("md-main-menu--open");
            let menuId = mainMenu.data("menu-id");
            $('.md-large-menu__item__link[data-menu-id="' + menuId + '"]').parents(".md-large-menu__item").addClass("md-large-menu__item--open md-large-menu__item--active");

            let mainTitle = mainMenuItem.find(".md-main-menu__item__link").text();

            //move submenu items to tabs
            let tabs = mainMenuItem.find(".md-main-menu__item__sub-menu div");
            //console.log("tabs=", tabs);
            if (tabs.length>0) {
                //iterate over all tabs, find A elements and create UL - LI structure
                let ul = $("<ul class='nav' role='tablist'></ul>");
                tabs.each(function() {
                    let $this = $(this);
                    let aOriginal = $this.find("a");
                    let active = $this.hasClass("md-main-menu__item__sub-menu__item--active") ? " active" : "";
                    let li = $("<li class='nav-item' role='presentation'></li>");
                    let a = $("<a class='nav-link"+active+"' role='tab'>"+aOriginal.text()+"</a>");
                    a.attr("href", aOriginal.attr("href"));
                    li.append(a);
                    ul.append(li);

                    if (" active"===active) {
                        hideFirstBreadcrumbItem(a, mainTitle);
                    }
                });
                //wrap UL with md-tabs div
                ul = $("<div class='md-tabs md-tabs-dropdown'></div>").append(ul);

                //append UL to main menu
                $(".ly-submenu").html(ul);
                $("body").addClass("ly-submenu-active");
            }

            //set main title
            WJ.setTitle(mainTitle);
            let $headerTitle = $(".header-title");
            hideFirstBreadcrumbItem($headerTitle, mainTitle);

            window.initSubmenuTabsClick();
        }
    });

    //scrolll selected left menu item into view
    let $menuItem = $("div.md-main-menu__item--active");
    if ($menuItem.length>0) {
        let top = $menuItem.position().top;
        if (top > 150) {
            page.setTimeout(()=> {
                scrollbarMenu.scrollTop = top-52;
            }, 50);
        }
    }

}

function abortOnPageLeave(request, signal) {
    if (!signal) return;
    const abort = () => request.abort();
    signal.addEventListener("abort", abort, {once: true});
    request.always(() => signal.removeEventListener("abort", abort));
}

function initTree() {
    const page = WJ.adminPage || window;
    // =======================
    // JSTREE INIT
    // =======================

    if (!document.getElementById("SomStromcek")) {
        window.jstree = $();
        return;
    }
    var somStromcek = $('#SomStromcek');
    var jsTreeMoveUrl = somStromcek.data("rest-move-url");
    var jsTreeParamName = somStromcek.data("rest-param-name");
    var jsTreeSearchLabel = somStromcek.data("search-label") || WJ.translate('editor.directory_name');
    var jsTreeSingleSelect = somStromcek.data("single-select") === true;
    var jsTreeStateBeforeSearch = null;
    var treeInitialJsonFired = false;
    const searchTextTemplate = document.createElement("template");

    function getJstreeUrl() {
        if (typeof window.getJstreeUrl=="function") return window.getJstreeUrl();
        return somStromcek.data("rest-url");
    }

    $.jstree.defaults.core.dblclick_toggle = false;
    window.jstree = somStromcek.jstree({
        'core': {
            'multiple': !jsTreeSingleSelect,
            'check_callback': function (operation, node, parent, position, more) {
                if (operation === 'copy_node') {
                    return false;
                }

                if (operation === 'move_node') {
                    if (parent.id === '#') {
                        return false; // prevent moving a child above or below the root
                    }
                    //if (more.ref) console.log(more.ref.id+" "+more.pos+" "+position, "more=", more);
                    if (more && more.ref && more.ref.id)
                    {
                        if (more.ref.id.indexOf("docId-")!=-1)
                        {
                            //web stranka
                            //console.log(node);
                            if (node && node.id && node.id.indexOf("docId-")!=-1 && ( more.pos=='b' || more.pos=='a'))
                            {
                                //console.log("TRUE 1");
                                return true;
                            }
                            //console.log("FALSE");
                            return false;
                        }
                        else
                        {
                            //adresar
                            if (node && node.id && node.id.indexOf("docId-")==-1 && ( more.pos=='b' || more.pos=='a'))
                            {
                                //console.log("TRUE 2");
                                return true;
                            }
                        }
                    }
                }

                return true; // allow everything else
            },
            'data': function (obj, callback) {
                var jsTreeParamValue;
                if (jsTreeParamName === 'url') {
                    jsTreeParamValue = '/images';
                    if (obj.id !== '#' && typeof obj.original !== 'undefined') {
                        jsTreeParamValue = obj.original.virtualPath;
                    }
                } else {
                    jsTreeParamValue = 0;
                    if (obj.id !== '#') {
                        jsTreeParamValue = obj.id;
                    }
                }

                var data = {};
                data[jsTreeParamName] = jsTreeParamValue;

                //console.log("SOM DATA, url=", getJstreeUrl(), "jsTreeParamValue=", jsTreeParamValue);

                if (typeof window.treeInitialJson !== 'undefined' && window.treeInitialJson != null && window.treeInitialJson.length>0) {

                    //uloz original objekt na debug, cez json.parse vznikne kopia
                    if (typeof window.treeInitialJsonOriginal=="undefined") window.treeInitialJsonOriginal = JSON.parse(JSON.stringify(window.treeInitialJson));

                    let items = [];
                    let itemsRemaining = [];
                    window.treeInitialJson.forEach((item) => {
                        //najdi selected objekt
                        if (item.state.selected===true) {
                            //console.log("Selected item=", item);
                            window.selectedNode = item;
                        }
                        //console.log(item.id, "item.state.loaded=", item.state.loaded, "parent=", item.parent);
                        if (((jsTreeParamValue == 0 || jsTreeParamValue == "/images") && (item.parent == null || item.parent=='' || item.parent=="#")) ||
                            (jsTreeParamValue == item.parent)) {
                            items.push(item);
                        } else {
                            itemsRemaining.push(item);
                        }
                    });
                    //na dalsie pouzitie zachovaj remaining
                    window.treeInitialJson = itemsRemaining;

                    if (typeof window.selectedNode != undefined && window.selectedNode != null) {
                        //podla selectedNode nastav tlacidla (prava)
                        if (window.selectedNode.icon.indexOf("ti-folder-x")!=-1) {
                            $('.tree-col .dt-header-row .buttons-create').addClass("disabled");
                            $('.tree-col .dt-header-row .buttons-edit').addClass("disabled");
                            $('.tree-col .dt-header-row .buttons-remove').addClass("disabled");
                            $('#datatableInit_wrapper .dt-header-row .buttons-create').addClass("disabled");
                            page.setTimeout(()=> {
                                $('#datatableInit_wrapper .dt-header-row .buttons-create').addClass("disabled");
                            }, 500);
                        }

                        if (treeInitialJsonFired==false) {
                            treeInitialJsonFired = true;
                            page.setTimeout(()=> {
                                WJ.dispatchEvent("WJ.treeInitialJson.selectedNode", window.selectedNode);
                            }, 100);
                        }
                    }

                    if (itemsRemaining.length==0) {
                        //fire finished event
                        page.setTimeout(()=> {
                            WJ.dispatchEvent("WJ.treeInitialJson.done", window.selectedNode);
                        }, 200);
                    }

                    //console.log("items:", items, "itemsRemaining:", itemsRemaining);

                    //ak sme nieco nasli v JSON datach pouzi, inak sprav ajax request
                    if (items.length>0) {
                        if (typeof window.jstreeCustomizeData == "function") {
                            window.jstreeCustomizeData(items);
                        }

                        callback.call(this, items);
                        return;
                    }
                }

                //console.log("Nenasiel som, robim request, jsTreeParamValue=", jsTreeParamValue, "data=", data);
                //nenaslo sa v initial datach, spravime rest request
                const request = $.ajax({
                    url: WJ.urlAddPath(getJstreeUrl(), "/tree"),
                    method: 'post',
                    contentType: 'application/json',
                    data: JSON.stringify(data),
                    success: function (data) {
                        if (!data.result) {
                            WJ.notifyError(data.error);
                            return;
                        }
                        //WJ.log("calling callback, items=", data.items);

                        if (typeof window.jstreeCustomizeData == "function") {
                            window.jstreeCustomizeData(data.items);
                        }

                        if(getJstreeUrl().indexOf("treeSearchValue") > 0) {
                            data.items.forEach((item) => {
                                //for search we need to clear children, it's send as false bud jstree needs empty array
                                item.children = [];
                                item.state['opened']  = true;
                            });
                        }

                        callback.call(this, data.items);
                    }
                });
                abortOnPageLeave(request, page.signal);
            }
        },
        "search": {
            "show_only_matches": true,
            "search_callback": function(word, node) {
                let text = node.text || "";
                if (text.includes("&") || text.includes("<")) {
                    // Decode rendered labels using one reusable, inert template.
                    searchTextTemplate.innerHTML = text;
                    text = searchTextTemplate.content.textContent || "";
                }
                word = WJ.internationalToEnglish(word).toLowerCase();
                if (WJ.internationalToEnglish(text).toLowerCase().indexOf(word) >= 0) {
                    return true;
                }
                return false;
            }
        },
        "plugins": [
            "dnd",
            "search"
        ],
        "types": {
            "#": {
                "max_children": 1,
                "max_depth": 4,
                "valid_children": ["root"]
            },
            "root": {
                "icon": "/static/3.3.8/assets/images/tree_icon.png",
                "valid_children": ["default"]
            },
            "default": {
                "valid_children": ["default", "file"]
            },
            "file": {
                "icon": "glyphicon glyphicon-file",
                "valid_children": []
            }
        },
        dnd: {
            is_draggable: function (node) {
                var allowDragDrop = $("#treeAllowDragDrop").is(":checked");
                //console.log("is draggable, node", node, "allowDragDrop=", allowDragDrop);
                return allowDragDrop;
            }
        }
    });

    //
    var select = `
        <select id="tree-folder-search-type" class="filter-input-prepend" aria-label="${WJ.translate('datatables.select.type.js')}">
            <option value="contains" selected data-content="<i class=\'ti ti-arrows-horizontal\'></i><small>${WJ.translate('datatables.select.contains.js')}</small>">${WJ.translate('datatables.select.contains.js')}</option>
            <option value="startwith" data-content="<i class=\'ti ti-arrow-left-bar\'></i><small>${WJ.translate('datatables.select.startwith.js')}</small>">${WJ.translate('datatables.select.startwith.js')}</option>
            <option value="endwith" data-content="<i class=\'ti ti-arrow-right-bar\'></i><small>${WJ.translate('datatables.select.endwith.js')}</small>">${WJ.translate('datatables.select.endwith.js')}</option>
            <option value="equals" data-content="<i class=\'ti ti-equal\'></i><small>${WJ.translate('datatables.select.equals.js')}</small>">${WJ.translate('datatables.select.equals.js')}</option>
        </select>
    `;

    // Create the new element
    var searchModul = $(
        '<table class="table datatableInit dataTable no-footer" data-server-side="true" style="margin-left: 0px;" id="jstreeSearchTable">' +
            '<thead>' +
                '<tr>' +
                    `<th id="tree-folder-search-label" class="dt-format-selector dt-select-td cell-not-editable" tabindex="0" aria-controls="jstreeSearchTable" rowspan="1" colspan="1" data-column-index="0" style="padding: 8px 24px 4px 0px !important;">${jsTreeSearchLabel}</th>` +
                '</tr>' +
                '<tr>' +
                    '<th class="dt-format-text" data-column-index="2" rowspan="1" colspan="1" style="padding: 0px 0px 4px 0px !important;">' +
                        '<div class="input-group">' +
                            select +
                            '<input id="tree-folder-search-input" class="form-control form-control-sm filter-input" aria-labelledby="tree-folder-search-label" />' +
                            '<button id="tree-folder-search-button" class="btn btn-sm btn-outline-secondary btn-search" aria-label="'+WJ.translate("datatables.defaults.search.js")+'"><i class="ti ti-search"></i></button>' +
                            '<button id="tree-folder-search-clear-button" class="btn btn-sm btn-outline-secondary btn-clear" style="padding-top: 4px;" aria-label="'+WJ.translate("button.reset")+'"><i class="ti ti-circle-x"></i></button>' +
                        '</div>' +
                    '</th>' +
                '</tr>' +
            '</thead>' +
        '</table>');

    // Insert the new element before the somStromcek element
    searchModul.insertBefore(somStromcek);

    const DT_SELECTPICKER_OPTS_NOSEARCH = {
        container: "body",
        style: "btn btn-sm btn-outline-secondary",
        width: "100%",
        noneSelectedText: '\xa0' //nbsp
    };

    $('select.filter-input-prepend').selectpicker(DT_SELECTPICKER_OPTS_NOSEARCH);

    // Check if jsTree is loaded - hide loader
    window.jstree.on('ready.jstree', function (e, data) {
        WJ.hideLoader();
    });

    $('button#tree-folder-search-button').on('click', function () {
        var searchInput = $('input#tree-folder-search-input');
        if(searchInput !== null && searchInput !== undefined && searchInput.length > 0) {
            var searchString = searchInput.val();

            //Show loader
            WJ.showLoader(null, '.hide-while-loading');

            if(searchString === null || searchString === "" || searchString.length < 1) {
                //EMPTY SEARCH
                cancelSearch();
            } else {
                let tree = somStromcek.jstree(true);
                let currentState = tree.get_state();
                if (WJ.urlGetParam("treeSearchValue", getJstreeUrl()) === null || currentState.core.selected.length > 0) {
                    jsTreeStateBeforeSearch = currentState;
                }

                // Update url with search string - fire refresh
                let url = WJ.urlUpdateParam( getJstreeUrl() , "treeSearchValue", searchString);
                url = WJ.urlUpdateParam( url , "treeSearchType", $('#tree-folder-search-type').val());

                somStromcek.data('rest-url', url);
                tree.refresh();
            }
        }
    });

    // Enter key press on search input
    $('#tree-folder-search-input').on('keypress', function (e) {
        if (e.which === 13) { // Enter key pressed
            e.preventDefault(); // Prevent the default form submission
            $('button#tree-folder-search-button').click(); // Trigger the search button click
        }
    });

    window.jstree.on('refresh.jstree', function (e, data) {
        let searchValue = $("#tree-folder-search-input").val();
        if(searchValue !== undefined && searchValue !== null  && searchValue.length > 0) {
            // Search value after tree id refreshed
            somStromcek.jstree(true).search(searchValue);
        } else {
            //NEEDS to be there - clear search after change of tabs
            somStromcek.jstree(true).search("");
            jsTreeStateBeforeSearch = null;
        }
        // Hide loader
        WJ.hideLoader();
    });

    $('button#tree-folder-search-clear-button').on('click', function () {
        var searchInput = $('input#tree-folder-search-input');
        if(searchInput !== null && searchInput !== undefined && searchInput.length > 0) {
            cancelSearch();
        }
    });

    function cancelSearch() {
        var searchInput = $('input#tree-folder-search-input');
        if(searchInput !== null && searchInput !== undefined && searchInput.length > 0) {
            // Clear input
            searchInput.val("");

            // Cancel search
            somStromcek.jstree(true).search("");

            let tree = somStromcek.jstree(true);
            let stateToRestore = null;
            if (WJ.urlGetParam("treeSearchValue", getJstreeUrl()) !== null) {
                let currentState = tree.get_state();
                stateToRestore = currentState.core.selected.length > 0 ? currentState : jsTreeStateBeforeSearch;
            }
            jsTreeStateBeforeSearch = null;

            // Clean url - fire refresh
            let url = WJ.urlRemoveParam(getJstreeUrl(), "treeSearchValue");
            url = WJ.urlRemoveParam(url, "treeSearchType");
            somStromcek.data('rest-url', url);
            if (somStromcek.data("search-restore-state") === false) tree.refresh(false, true);
            else if (stateToRestore === null) tree.refresh();
            else tree.refresh(false, function () { return stateToRestore; });
        }
    }

    window.jstree.on("move_node.jstree", function (e, data) {
        //console.log("Drop node " + data.node.id + " to " + data.parent);
        //console.log("Data", data);
        delete (data.node.children);
        //console.log("Data", data);
        var json = {
            node: data.node,
            old_parent: data.old_parent,
            old_position: data.old_position,
            parent: data.parent,
            position: data.position
        };

        $("div.dt-processing").show();
        $.ajax({
            url: WJ.urlAddPath(getJstreeUrl(), "/move"),
            method: 'post',
            dataType: 'json',
            contentType: 'application/json',
            data: JSON.stringify(json),
            success: function (response) {
                if (page.signal?.aborted) return;
                $("div.dt-processing").hide();
                if (!response.result) {
                    WJ.notifyError(response.error);
                    page.setTimeout(function() {
                        $('#SomStromcek').jstree(true).refresh();
                    }, 500);
                    return;
                }

                // LPA: bez refreshu parenta jstree hadzalo internu chybu
                window.jstree.jstree(true).refresh(data.parent);
            },
            error: () => {
                if (page.signal?.aborted) return;
                $("div.dt-processing").hide();
            }
        })
    });

    //we want to always open the node on click
    window.jstree.on("click.jstree", ".jstree-anchor", function (e) {
        page.setTimeout(() => {
            //console.log("expanded=", $(e.target).attr("aria-expanded"));
            if ($(e.target).attr("aria-expanded")=="false") window.jstree.jstree("open_node", e.target);
        }, 100);
    });

    window.jstree.on('select_node.jstree', function (e, data) {
        //console.log("Tree item clicked, data=", data, "jstree=", jstree);
        window.jstree.jstree("open_node", $("#" + data.node.id.replace(/\//gi, "\\/")));

        window.jsTreeDocumentOpener.next();
        window.jsTreeFolderOpener.next();
        window.jsTreeFolderOpener.setInputValue(data?.selected[0]);
    });

    window.jstree.on('loaded.jstree', function () {
        window.jsTreeDocumentOpener.next();
        window.jsTreeFolderOpener.next();
    });

    window.addEventListener('WJ.treeInitialJson.done', (e) => {
        //scroll to selected item
        var $selected = somStromcek.find('.jstree-clicked');
        if ($selected.length === 0) return;

        var el = $selected[0];
        var $scrollContainer = somStromcek.closest('.tree-col');
        var scrollbar = null;

        if ($scrollContainer.length > 0) {
            var scrollContentElement = $scrollContainer.find('.scroll-content')[0];

            // Use custom scrollbar only when the library and target element are available.
            if (typeof Scrollbar !== 'undefined' && scrollContentElement) {
                scrollbar = Scrollbar.get(scrollContentElement);
            }
        }

        if (scrollbar) {
            var selectedTop = $selected.offset().top - $scrollContainer.offset().top + scrollbar.scrollTop;
            var containerHeight = $scrollContainer.height();
            if (selectedTop > containerHeight - 50) {
                scrollbar.scrollTop = selectedTop - containerHeight / 2;
            }
        } else {
            //we can use center here, because when the element is on bottom it will scroll whole window
            el.scrollIntoView({block: 'nearest'});
            var scrollParent = el.parentElement;
            while (scrollParent && scrollParent !== document.body) {
                var style = getComputedStyle(scrollParent);
                if (/(auto|scroll)/.test(style.overflow + style.overflowY)) break;
                scrollParent = scrollParent.parentElement;
            }
            if (scrollParent) scrollParent.scrollTop += 100;
        }
    }, {signal: WJ.adminPage?.signal});

    window.jstree.on('after_open.jstree', function () {
        window.jsTreeDocumentOpener.next();
        window.jsTreeFolderOpener.next();
    });

    $('.tree-col .dt-header-row .buttons-refresh').on("click", function () {
        WJ.showLoader(null, ".hide-while-loading");
        window.jstree.jstree("refresh");
    });

    /*
    $(document).on("dnd_start.vakata", function(e, data) {
        console.log("Start dnd");
    })
    .on("dnd_move.vakata", function(e, data) {
        console.log("Move dnd");
    })
    .on("dnd_stop.vakata", function(e, data) {
        console.log("Stop dnd");
    });
     */
}

/** Wait for Bootstrap to finish closing dialogs before disposing the outgoing editor and its fields. */
async function closeAdminPageDialogs() {
    const dialogs = Array.from(document.querySelectorAll(".modal")).reverse();
    for (const element of dialogs) {
        const modal = bootstrap.Modal.getInstance(element);
        if (!modal || (!modal._isShown && !modal._isTransitioning)) continue;
        const closed = await new Promise(resolve => {
            const bindings = new AbortController();
            const finish = result => { bindings.abort(); resolve(result); };
            const on = (event, handler) => element.addEventListener(event, handler, {signal: bindings.signal});
            const hide = () => {
                if (element.id === "modalIframe") WJ.closeIframeModal();
                else modal.hide();
            };
            on("hidden.bs.modal", () => finish(true));
            on("hide.bs.modal", event => queueMicrotask(() => { if (event.defaultPrevented) finish(false); }));
            if (modal._isTransitioning && modal._isShown) on("shown.bs.modal", hide);
            else if (modal._isShown) hide();
        });
        if (!closed) return false;
    }
    return true;
}

function disposeAdminPage() {
    const $page = $("#main-content, .ly-submenu, [data-wj-page-owned]");
    window.ChartTools?.disposePageCharts?.();
    WJ.DataTable.destroyPageTables();
    $(document).off(".wjAdminPage");
    $(window).off(".wjAdminPage");
    $(document.body).off(".wjAdminPage");
    $page.find(".jstree").each((index, element) => $(element).jstree(true)?.destroy?.());
    $page.find("select").each((index, element) => {
        if ($(element).data("selectpicker")) $(element).selectpicker("destroy");
    });
    $page.find("[data-bs-toggle=tooltip], [data-toggle=tooltip], [data-bs-original-title]").each((index, element) => {
        bootstrap.Tooltip.getInstance(element)?.dispose();
    });
    $page.find(".dropzone").each((index, element) => element.dropzone?.destroy());
    $("[data-wj-page-owned]").each((index, element) => {
        bootstrap.Modal.getInstance(element)?.dispose();
        $(element).remove();
    });
    $(".ly-submenu").empty();
    $(".header-title").empty().removeAttr("aria-label");
    $(".md-large-menu__item").removeClass("md-large-menu__item--open md-large-menu__item--active");
    $(".md-main-menu").removeClass("md-main-menu--open");
    $(".md-main-menu__item").removeClass("md-main-menu__item--active md-main-menu__item--open");
    $(".md-main-menu__item__sub-menu__item").removeClass("md-main-menu__item__sub-menu__item--active");
    $(".ly-sidebar, .ly-page-wrapper").removeClass("active");
    $(".js-sidebar-toggler i").removeClass("ti-x");
    $("body").removeClass("ly-submenu-active ly-sub-tabs-active datatable-cell-editing datatable-labels-shown datatableNoHeader showfolders-dt");
    document.body.style.removeProperty("--dt-autoheight-offset");
    for (const name of ["jsTreeDocumentOpener", "jsTreeFolderOpener"]) {
        const opener = window[name];
        if (!opener) continue;
        opener.reset();
        window[name] = new opener.constructor();
    }
    for (const name of ["jstree", "jstreeSettings", "jstreeCustomizeData", "getJstreeUrl", "selectedNode", "treeInitialJsonOriginal", "treeInitialJson", "helpLink"]) {
        if (!Reflect.deleteProperty(window, name)) window[name] = undefined;
    }
}



window.WJ.DataTable.mergeColumns = function (columns, obj) {
    if (typeof obj.name === 'undefined') {
        console.error("Objekt nema nastaveny name");
        return;
    }

    var found = false;
    $.each(columns, function (i, v) {
        if (v.name !== obj.name) {
            return true;
        }

        found = true;
        columns[i] = $.extend(true, {}, v, obj);
    });

    if (!found) {
        console.error("Objekt s name: " + obj.name + ", nenajdeny");
    }
};

/**
 * Move column name after column sortAfter
 * @param {*} columns - list of columns
 * @param {*} name - column name to sort
 * @param {*} sortAfter - column name after which insert the column
 */
window.WJ.DataTable.moveColumn = function (columns, name, sortAfter) {

    var col = null;
    var newColumns = [];
    //find column to insert
    $.each(columns, function (i, v) {
        if (v.name === name) {
            col = v;
            return true;
        }
    });
    //create new columns array with column inserted after sortAfter
    $.each(columns, function (i, v) {
        if (v.name === name) {
            return true;
        }
        newColumns.push(v);
        if (v.name === sortAfter && col !== null) {
            newColumns.push(col);
            col = null;
        }
    });
    return newColumns;
}

function fire(el, type, props = {}) {
  let ev;
  if (type.startsWith('key')) {
    ev = new KeyboardEvent(type, { bubbles: true, cancelable: true, ...props });
  } else if (type === 'input') {
    ev = new InputEvent('input', { bubbles: true, cancelable: true, ...props });
  } else {
    ev = new Event(type, { bubbles: true, cancelable: true, ...props });
  }
  el.dispatchEvent(ev);
}

function initAiOtherButtons() {
    try {
        //fake editor object for EditorAI
        let EDITOR = {
            get: function(fieldName) {
                let inputField = $(".form-control[name='"+fieldName+"']");
                if (inputField.length===0) inputField = $("#"+fieldName);
                let value = inputField.first().val();
                //console.log("Getting field '"+fieldName+"', inputField=", inputField, "value=", value);
                return value;
            },
            set: function(fieldName, value) {
                let inputField = $(".form-control[name='"+fieldName+"']");
                if (inputField.length===0) inputField = $("#"+fieldName);
                //console.log("Setting field '"+fieldName+"' to value:", value, "inputField=", inputField);

                const el = inputField.first()[0];
                el.focus();
                el.value = value;
                fire(el, 'input');
                fire(el, 'change');
                el.blur();

                //console.log("selectLink:", inputField.data("ai-select-link"), "typeof window.selectLink", typeof window.selectLink);

                if (typeof window.elFinderInstance != "undefined") {
                    //console.log("Reloading elFinderInstance after setting field");
                    //reload elfinder items
                    setTimeout(() => {
                        let filename = value.substring(value.lastIndexOf("/")+1);

                        window.elFinderInstance.exec('reload').then(() => {
                            setTimeout(() => {
                                //find new item and click it to select it
                                window.elFinderInstance.getUI().find("div.elfinder-cwd-filename[title='"+filename+"']").first().trigger("click");
                            }, 500);

                            setTimeout(() => {
                                //mousedown will reload preview of image, it must be at least 5000ms otherwise for some reason it does not work
                                $("div.elfinder-cwd-filename[title='"+filename+"']").first().trigger("mousedown");
                            }, 5000);
                        });

                    }, 500); //wait for success file save notification to disappear and file system to be ready
                }
            }
        }
        let editorAI = new EditorAi(EDITOR, false);
        WJ.adminPage?.onDispose(() => editorAI.destroy());
        editorAI.bindOtherButtons();
    } catch (e) {
        console.error("Error initializing AI other buttons:", e);
    }
}
