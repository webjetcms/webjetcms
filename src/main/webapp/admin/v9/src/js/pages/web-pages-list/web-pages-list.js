import { JstreeSettings } from '../../libs/js-tree-extends/jstreesettings'
import { WebPagesDatatable } from './web-pages-datatable'
import { bindDeleteMirrors } from './delete-mirrors'
import { bindMirrorLinks } from './mirror-links'

function initWebPagesList() {
    window.jstreeSettings = new JstreeSettings({
        storageKey: "jstreeSettings_web-pages-list"
    });

    // Send the current toggle immediately, without waiting for the settings save request.
    window.getJstreeUrl = function() {
        const showMirroring = window.jstreeSettings.isShowMirrorings();
        let url = WJ.urlUpdateParam($("#SomStromcek").data("rest-url"), "showMirrorings", showMirroring);
        return WJ.urlUpdateParam(url, "showMirrorLinks", showMirroring);
    };

    window.WebPagesDatatable = WebPagesDatatable;
    window.bindDeleteMirrors = bindDeleteMirrors;

    // Bind tree controls after the tables are ready.
    window.domReady.add(function () {
        //nastavenie jstree
        window.jstreeSettings.bindEvents();
        bindMirrorLinks();
    }, 10);
}

window.WJ.adminPageInitializers ??= {};
window.WJ.adminPageInitializers["web-pages-list"] = initWebPagesList;
if (!window.WJ.isAdminPageNavigation) initWebPagesList();
