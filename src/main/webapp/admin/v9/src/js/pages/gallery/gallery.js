import { JstreeSettings } from '../../libs/js-tree-extends/jstreesettings'

function initGallery() {
    window.jstreeSettings = new JstreeSettings({
        storageKey: "jstreeSettings_gallery"
    });

    // Bind tree controls after the tables are ready.
    window.domReady.add(function () {
        //nastavenie jstree
        window.jstreeSettings.bindEvents();
    }, 10);
}

window.WJ.adminPageInitializers ??= {};
window.WJ.adminPageInitializers["gallery"] = initGallery;
if (!window.WJ.isAdminPageNavigation) initGallery();
