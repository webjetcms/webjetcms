import $ from 'jquery';
import {initBranchSwitcher} from './branch-switcher';
import {initBranchTable} from './branch-table';

// The server embeds the context of this screen; never refresh it silently from another tab.
const screen = window.branchScreen;
window.branchAssetUrl = value => {
    if (!screen?.enabled || !screen.branchId || typeof value !== 'string') return value;
    return /^\/(?:images|files|thumb\/(?:images|files))\//.test(value) ? `/admin/webpages/branch-preview/${screen.branchId}${value}` : value;
};
window.branchLogicalAssetUrl = value => {
    const prefix = `/admin/webpages/branch-preview/${screen?.branchId}`;
    return screen?.branchId && typeof value === 'string' && value.startsWith(prefix+'/') ? value.substring(prefix.length) : value;
};
window.branchFileDialogUrl = path => screen?.enabled ? WJ.urlAddParam(WJ.urlAddParam(path, 'branchId', screen.branchId), 'branchDomain', screen.domainId) : path;
window.initBranchFileUpload = finder => {
    if (!screen?.enabled || !screen.branchId) return;
    const picker = new URLSearchParams(window.location.search).get('volumes');
    const uploader = window.AdminUpload({element: '#dt-upload', uploadType: picker === 'images' ? 'image' : 'file', writeDirectlyToDestination: true});
    window.branchAdminUpload = uploader;
    const updateDestination = (folder = finder.cwd()) => {
        uploader.setDestinationFolder(folder.virtualPath || '');
        const types = finder.option('uploadMime')?.allow;
        uploader.options.acceptedFiles = Array.isArray(types) && !types.includes('all') ? types.map(type => type.endsWith('/') ? type+'*' : type).join(',') : null;
        const disabled = !folder.write || !/^\/(images|files)(\/|$)/.test(folder.virtualPath || '');
        uploader.setFileSelectionDisabled(disabled);
    };
    const discard = $('<button type="button" class="btn btn-sm btn-outline-secondary" hidden>')
        .text(WJ.translate('branches.files.discard.js'))
        .on('click', () => {
            const [file] = finder.selectedFiles();
            if (file?.branchWorkingFile && window.confirm(WJ.translate('branches.files.confirmDiscard.js', file.name))) {
                finder.request({data: {cmd: 'discard', target: file.hash}}).done(() => finder.exec('reload'));
            }
        });
    finder.bind('lazydone', () => finder.getUI('toolbar').find('.elfinder-button-icon-upload').parent().after(discard));
    finder.bind('select open', () => {
        const files = finder.selectedFiles();
        discard.prop('hidden', files.length !== 1 || !files[0].write || !files[0].branchWorkingFile);
    });
    finder.bind('open', event => updateDestination(event.data.cwd));
    finder.bind('lazydone', () => updateDestination());
    // The elFinder chooser and the drop overlay share chunking and conflict resolution.
    finder.uploadSelectedFiles = (selected, target) => {
        const replacing = target.mime !== 'directory';
        for (const source of selected) {
            const file = replacing ? new File([source], target.name, {type: source.type}) : source;
            file.wjAdminUploadRequestParams = replacing
                ? {destinationFolder: finder.file(target.phash).virtualPath, overwriteMode: 'overwrite'}
                : {destinationFolder: target.virtualPath};
            uploader.addFile(file);
        }
    };
    uploader.on('addedfile', file => {
        file.wjAdminUploadRequestParams ??= {destinationFolder: finder.cwd().virtualPath};
    });
    window.addEventListener('WJ.AdminUpload.success', () => finder.exec('reload'));
};
window.bindBranchContext = (target, context) => {
    if (!context?.enabled) return;
    target.branchScreen = Object.freeze({ ...context });
    const nativeFetch = target.fetch.bind(target);
    target.fetch = (input, init) => {
        const request = new Request(typeof input === 'string' ? new URL(input, target.location.href) : input, init);
        const url = new URL(request.url);
        if (url.origin === target.location.origin && url.pathname.includes('/admin/')) {
            const headers = new Headers(request.headers);
            if (!headers.has('X-WebJET-Branch')) headers.set('X-WebJET-Branch', String(context.branchId));
            if (!headers.has('X-WebJET-Branch-Domain')) headers.set('X-WebJET-Branch-Domain', String(context.domainId));
            if (!headers.has('X-CSRF-Token')) headers.set('X-CSRF-Token', target.csrfToken || window.csrfToken);
            return nativeFetch(new Request(request, { headers }));
        }
        return nativeFetch(request);
    };
    const jquery = target === window ? $ : (target.jQuery || target.$);
    jquery.ajaxPrefilter((options, original, xhr) => {
        const url = new URL(options.url, target.location.href);
        if (url.origin === target.location.origin && url.pathname.includes('/admin/')) {
            xhr.setRequestHeader('X-WebJET-Branch', String(context.branchId));
            xhr.setRequestHeader('X-WebJET-Branch-Domain', String(context.domainId));
        }
    });
};
window.bindBranchContext(window, screen);

async function api(path, body) {
    const response = await fetch(`/admin/rest/branches${path}`, {
        method: body ? 'POST' : 'GET',
        headers: { 'Content-Type': 'application/json', 'X-CSRF-Token': window.csrfToken },
        body: body ? JSON.stringify(body) : undefined,
    });
    if (!response.ok) {
        let message = await response.text();
        try { const error = JSON.parse(message); message = error.detail || error.message || message; } catch (ignored) { /* Keep a plain server response. */ }
        throw new Error(`${response.status}: ${message}`);
    }
    return response.json();
}

window.initBranchTable = columns => initBranchTable(columns, screen, api);

$(() => {
    if (!screen?.allowed) return;
    const compareId = new URLSearchParams(location.hash.slice(1)).get('branchCompare') || new URLSearchParams(location.search).get('branchCompare');
    if (/^[1-9]\d*$/.test(compareId)) {
        location.replace(`/admin/v9/webpages/branches/?id=${compareId}&tab=changes`);
        return;
    }
    initBranchSwitcher(screen, api);
});

/** Limits the existing editor to the supported P04 fields. The server enforces the same boundary. */
window.applyBranchEditor = (table, group = false) => {
    if (!screen?.enabled) return;
    table.EDITOR.on('submitError.branch', (event, xhr) => {
        if (xhr.status === 409) table.EDITOR.error(WJ.translate('branches.stale.js'));
    });
    if (!screen.branchId) return;
    for (const name of ['duplicate', 'import', 'export', 'celledit', 'editPages', 'addPerexGroup', 'removePerexGroup', 'addUserGroup', 'removeUserGroup']) table.hideButton(name);
    table.EDITOR.on('preSubmit.branch', (event, data, action) => {
        if (action === 'remove') return;
        const reason = table.EDITOR.currentJson.editorFields?.branchReadOnlyReason;
        if (reason) { table.EDITOR.error(reason); return false; }
        // Disabled widgets omit values. Submit the version displayed in this form, never a fresh LIVE read.
        const original = table.EDITOR.currentJson;
        const readonly = group ? ['domainName', 'syncId', 'syncStatus', 'installName']
            : ['publishStartDate', 'publishEndDate', 'syncId', 'syncStatus', 'publishAfterStart', 'disableAfterEnd'];
        Object.values(data.data).forEach(record => {
            readonly.forEach(name => { if (Object.hasOwn(original, name)) record[name] = original[name]; });
            record.editorFields ||= {};
            record.editorFields.branchHash = original.editorFields.branchHash;
            if (!group) {
                delete record.editorFields.groupCopyDetails;
                record.editorFields.publishAfterStart = original.editorFields.publishAfterStart;
                record.editorFields.disableAfterEnd = original.editorFields.disableAfterEnd;
            }
        });
    });
    let readonlyFields = [];
    table.EDITOR.on('close.branch', () => {
        readonlyFields.forEach(name => table.EDITOR.field(name).enable());
        readonlyFields = [];
    });
    table.EDITOR.on('open', () => {
        const editor = table.EDITOR;
        const reason = editor.currentJson?.editorFields?.branchReadOnlyReason;
        const modal = $('#'+table.DATA.id+'_modal');
        modal.find('.branch-readonly-reason').remove();
        if (reason) {
            modal.find('.DTE_Footer button.btn-primary').prop('disabled', true);
            readonlyFields = editor.fields().filter(name => editor.field(name).enabled());
            readonlyFields.forEach(name => editor.field(name).disable());
            $('<p class="branch-readonly-reason alert alert-warning m-3">').text(reason).prependTo(modal.find('.DTE_Body'));
        }
        const names = group ? ['internal','domainName','syncId','syncStatus','editorFields.publishPlan','editorFields.publishDate','editorFields.forceDomainNameChange','editorFields.forcePriorityRecalculation','editorFields.forceTemplateToSubgroupsAndPages','editorFields.forceNewPageDocIdTemplateSubFolders','editorFields.passwordProtectedSubFolders','editorFields.forceMenuTypeSubfolders','editorFields.forceLoggedMenuTypeSubfolders','editorFields.forceNavbarSubfolders','editorFields.forceSitemapSubfolders','editorFields.forceLoggedNavbarSubfolders','editorFields.forceLoggedSitemapSubfolders','editorFields.forceLngToSubFolders']
            : ['publishStartDate','publishEndDate','syncId','syncStatus','editorFields.publishAfterStart','editorFields.disableAfterEnd','editorFields.requestPublish','editorFields.groupCopyDetails','editorFields.redactorNote','editorFields.attrs'];
        names.forEach(name => { if (editor.fields().includes(name)) editor.field(name).disable(); });
        if (!group) ['editorFields.groupCopyDetails', 'editorFields.redactorNote', 'editorFields.attrs'].forEach(name => { if (editor.fields().includes(name)) editor.field(name).hide(); });
        ['history','publishing', ...(group ? [] : ['attributes'])].forEach(tab => {
            $('#'+table.DATA.id+'_modal').find(`[id$="-${tab}-tab"]`).closest('li').hide();
        });
    });
};
