Feature('webpages.branch-p05');

if (process.env.WEBJET_P05_BROWSER === 'true') {
    const branchPicker = require('../../helpers/branch-picker');
    const fs = require('fs');
    const crypto = require('crypto');
    const path = require('path');
    const read = file => Object.fromEntries(fs.readFileSync(file, 'utf8').trim().split('\n').filter(line => line && !line.startsWith('#')).map(line => { const i = line.indexOf('='); return [line.slice(0, i), line.slice(i + 1)]; }));
    const fixture = read('/tmp/webjet-p05-manual.properties');
    const credentials = read('/tmp/webjet-p05-login.properties');
    const evidence = path.resolve(process.env.WEBJET_P05_EVIDENCE || '../../../build/test-results/p05');
    const uploadSource = name => path.relative(process.cwd(), '/tmp/webjet-p05-ui/'+name);
    const file = name => `.elfinder-cwd-filename[title="${name}"]`;
    const hash = bytes => crypto.createHash('sha256').update(Buffer.from(bytes)).digest('hex');
    const mediaTable = 'datatableFieldDTE_Field_editorFields-media';
    const mediaModal = '#'+mediaTable+'_modal';

    Before(({ I }) => {
        I.switchTo();
        I.amOnPage('/logoff.do?forward=/admin/logon/');
        I.wjSetDefaultWindowSize();
        I.fillField('username', credentials.login);
        I.fillField('password', secret(credentials.password));
        I.click('Prihlásiť sa');
        I.waitForEnabled('#branch-switcher', 30);
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?groupid=${fixture.groupId}`);
        branchPicker.select(I, fixture.branchA);
        I.waitForText('autotest P05 media/files A', 20, '#branch-active-label');
    });

    After(async ({ I }) => {
        fs.mkdirSync(evidence,{recursive:true});
        fs.writeFileSync(path.join(evidence,'browser-console.json'),JSON.stringify(await I.grabBrowserLogs(),null,2));
    });

    Scenario('P05 header switcher keeps the chosen version, color and actions reachable', async ({ I, DT, DTE }) => {
        const url = `/admin/v9/webpages/web-pages-list/?groupid=${fixture.groupId}`;
        branchPicker.select(I, 0);
        I.waitForElement('#branch-switcher[aria-label*="Hlavná verzia"]', 20);
        I.resizeWindow(1265, 947);
        I.amOnPage(url);
        DT.waitForLoader();
        const mainPageLength = await I.executeScript(() => webpagesDatatable.DATA.autoPageLength);
        I.waitForEnabled('#branch-switcher', 20);
        I.focus('#branch-switcher');
        I.pressKey('Enter');
        I.waitForVisible('#branch-picker [data-branch-id="0"][aria-current="true"]', 10);
        I.pressKey('Escape');
        I.waitForInvisible('#branch-picker', 10);
        I.seeElement('#branch-switcher:focus');
        branchPicker.action(I, 'manage');
        DT.waitForLoader();
        I.clickCss('#branchesDataTable_wrapper .buttons-create');
        DTE.waitForEditor('branchesDataTable');
        const name = `autotest P05 ${I.getRandomText()} – jesenná kampaň pre slovenskú a českú verziu webu`;
        I.fillField('#DTE_Field_name', name);
        I.fillField('#DTE_Field_description', 'P05 header regression');
        I.checkOption('#branchesDataTable_modal input[name="color"][value="lavender"]');
        I.seeCheckboxIsChecked('#branchesDataTable_modal input[name="color"][value="lavender"]');
        DTE.save('branchesDataTable', true);
        DT.filterContains('name', name);
        I.clickCss('#branchesDataTable tbody tr td.dt-select-td');
        I.clickCss('.buttons-branch-open');
        I.waitForText(name, 20, '#branch-active-label');
        I.amOnPage(url);
        I.waitForText(name, 20, '#branch-active-label');
        DT.waitForLoader();
        const workingPageLength = await I.executeScript(() => webpagesDatatable.DATA.autoPageLength);
        I.assertTrue(workingPageLength < mainPageLength,
            'The working-version band reserves at least one row of the automatic page size at this viewport.');
        I.waitForVisible('#branch-preview-link', 20);
        // The original regression clipped preview under search and pushed the table footer outside the viewport.
        I.waitForFunction(() => {
            const preview = document.querySelector('#branch-preview-link');
            const bounds = preview.getBoundingClientRect();
            const hit = document.elementFromPoint(bounds.left + bounds.width / 2, bounds.top + bounds.height / 2);
            const footer = document.querySelector('#datatableInit_wrapper .dt-footer-row').getBoundingClientRect();
            return preview.contains(hit) && footer.height > 0 && footer.bottom <= innerHeight + 1;
        }, [], 10);
        I.seeAttributesOnElements('#branch-band', {'data-branch-color': 'lavender'});
        I.saveScreenshot('branch-header-1265.png');
        DT.setPageLength(50);
        I.resizeWindow(1265, 760);
        // The visible row capacity must change without replacing the editor's explicit page size.
        I.waitForFunction(previous => webpagesDatatable.DATA.autoPageLength < previous, [workingPageLength], 10);
        I.assertEqual(await I.executeScript(() => webpagesDatatable.page.len()), 50);
        DT.setPageLength('Automaticky');
        I.resizeWindow(390, 844);
        branchPicker.open(I);
        I.see(name, '#branch-picker [aria-current="true"]');
        I.pressKey('Escape');
        I.waitForInvisible('#branch-picker', 10);
        I.click('#branch-changes');
        I.waitForText(name, 20, '#branch-merge-title');
        I.clickCss('#branchesDataTable_modal .DTE_Footer .btn-close-editor');
        I.waitForInvisible('#branchesDataTable_modal', 10);
        I.seeElement('#branch-preview-link');
        branchPicker.select(I, 0);
        I.waitForElement('#branch-switcher[aria-label*="Hlavná verzia"]', 20);
        I.dontSeeElement('#branch-active-label');
    });

    async function openFiles(I, DTE, requireProof = true) {
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?docid=${fixture.pageId}`);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-perex-tab');
        I.click(locate('.DTE_Field_Name_perexImage').find('button.btn-outline-secondary').first());
        I.waitForElement('#modalIframeIframeElement', 15);
        I.switchTo('#modalIframeIframeElement');
        I.waitForVisible('#finder .elfinder-navbar', 30);
        I.retry({retries:30,minTimeout:100,maxTimeout:200}).seeTextEquals('Všetky súbory\n/\nimages\n/\nbranch-p05-autotest', '.elfinder-path');
        if (requireProof) I.waitForElement(file('proof.png'), 20);
    }

    async function assets(I) {
        return I.executeScript(async f => {
            const output = {};
            for (const [version,prefix] of [['A',`/admin/webpages/branch-preview/${f.branchA}`],['B',`/admin/webpages/branch-preview/${f.branchB}`],['LIVE','']]) {
                for (const [kind,url] of [['image',f.image],['thumb','/thumb'+f.image+'?w=16&h=16']]) {
                    const response = await fetch(prefix+url,{cache:'no-store'});
                    output[version+'-'+kind] = {status:response.status, cache:response.headers.get('cache-control'), bytes:Array.from(new Uint8Array(await response.arrayBuffer()))};
                }
            }
            return output;
        }, fixture);
    }

    Scenario('P05 modern upload replaces private bytes and keeps B and public thumbnails unchanged', async ({ I, DTE }) => {
        const before = await assets(I);
        for (const item of Object.values(before)) I.assertEqual(item.status, 200);
        await openFiles(I, DTE);
        I.waitForElement('input.dz-hidden-input', 20);
        // The file input is the existing Dropzone control, populated through the browser file chooser API.
        I.attachFile('input.dz-hidden-input', uploadSource('proof.png'));
        I.waitForVisible('.toast .btn-toast-overwrite', 20);
        I.clickCss('.toast .btn-toast-overwrite');
        I.waitForElement('.toast[data-upload-status="success"]', 30);
        I.switchTo();
        const after = await assets(I);
        I.assertEqual(hash(after['A-image'].bytes), hash(fs.readFileSync('/tmp/webjet-p05-ui/proof.png')));
        I.assertNotEqual(hash(before['A-thumb'].bytes), hash(after['A-thumb'].bytes));
        for (const name of ['B-image','B-thumb','LIVE-image','LIVE-thumb']) I.assertEqual(hash(before[name].bytes), hash(after[name].bytes));
        I.assertContain(after['A-image'].cache, 'no-store');
        fs.mkdirSync(evidence,{recursive:true});
        fs.writeFileSync(path.join(evidence,'ui-assets.json'),JSON.stringify({before,after},null,2));
        I.saveScreenshot('branch-p05-modern-overwrite.png');
    });

    Scenario('P05 elFinder retains an empty directory, uploads, renames, moves and deletes one file', async ({ I, DTE }) => {
        const folderName = 'autotest-empty-'+Date.now();
        await openFiles(I, DTE);
        I.clickCss('.elfinder-button-icon-mkdir');
        I.waitForElement('.elfinder-cwd-filename textarea, .elfinder-cwd-filename input[type=text]', 10);
        I.fillField('.elfinder-cwd-filename textarea, .elfinder-cwd-filename input[type=text]', folderName);
        I.pressKey('Enter');
        I.waitForElement(file(folderName), 20);
        I.switchTo();
        await openFiles(I, DTE);
        // Reopening the real file manager issues a new request and reloads the persisted marker.
        I.waitForElement(file(folderName), 20);
        I.doubleClick(file(folderName));
        I.waitForText(folderName, 20, '.elfinder-path');
        I.clickCss('.elfinder-button-icon-upload');
        I.waitForElement('.elfinder-dialog input[type=file]:not([directory])', 10);
        I.attachFile('.elfinder-dialog input[type=file]:not([directory])', uploadSource('ckeditor-autotest.png'));
        I.waitForElement(file('ckeditor-autotest.png'), 30);
        I.waitForInvisible('.elfinder-notify-upload', 30);
        I.click(file('ckeditor-autotest.png'));
        I.click('Nástroje', '.md-tabs');
        I.click(file('ckeditor-autotest.png'));
        I.pressKey('F2');
        I.waitForElement('.elfinder-cwd-filename textarea, .elfinder-cwd-filename input[type=text]', 10);
        I.fillField('.elfinder-cwd-filename textarea, .elfinder-cwd-filename input[type=text]', 'autotest-renamed.png');
        I.pressKey('Enter');
        I.waitForElement(file('autotest-renamed.png'), 20);
        I.click('Obrázky', '.md-tabs');
        I.click(file('autotest-renamed.png'));
        I.clickCss('.elfinder-button-icon-cut');
        I.clickCss('.elfinder-button-icon-up');
        I.waitForElement(file('proof.png'), 20);
        I.click('#finder .elfinder-cwd-wrapper', null, {position:{x:400,y:200}});
        I.clickCss('.elfinder-button-icon-paste');
        I.waitForVisible('.elfinder-confirm-accept', 10);
        I.clickCss('.elfinder-confirm-accept');
        I.waitForElement(file('autotest-renamed.png'), 20);
        I.click('Obrázky', '.md-tabs');
        I.click(file('autotest-renamed.png'));
        I.pressKey('Delete');
        I.waitForVisible('.elfinder-confirm-accept', 10);
        I.clickCss('.elfinder-confirm-accept');
        I.waitForInvisible(file('autotest-renamed.png'), 20);
        I.seeElement(file(folderName));
        I.saveScreenshot('branch-p05-elfinder-marker.png');
    });

    Scenario('P05 CKEditor real drop uploads WORK bytes and serializes final logical URLs', async ({ I, DTE }) => {
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?docid=${fixture.newPageId}`);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-content-tab');
        DTE.waitForCkeditor();
        const bytes = Array.from(fs.readFileSync('/tmp/webjet-p05-ui/ckeditor-autotest.png'));
        I.executeScript(data => {
            const editor = Object.values(CKEDITOR.instances).find(instance => instance.status === 'ready' && instance.document);
            editor.focus();
            window.p05UploadSources = Array.from(editor.document.$.images).map(image => image.src);
            const transfer = new DataTransfer();
            transfer.items.add(new File([new Uint8Array(data)], 'ckeditor-autotest.png', {type:'image/png'}));
            editor.editable().$.dispatchEvent(new DragEvent('drop',{bubbles:true,cancelable:true,dataTransfer:transfer}));
        }, bytes);
        // CKEditor's upload widget finishes asynchronously inside its editable iframe.
        I.waitForFunction(() => Object.values(CKEDITOR.instances).some(editor => editor.document && Array.from(editor.document.$.images).some(image => image.src.includes('ckeditor-autotest') && !window.p05UploadSources.includes(image.src) && image.complete && image.naturalWidth>0)), 30);
        const uploaded = await I.executeScript(() => {
            const editor = Object.values(CKEDITOR.instances).find(instance => instance.document && Array.from(instance.document.$.images).some(image => image.src.includes('ckeditor-autotest')));
            return {html:editor.getData(),src:Array.from(editor.document.$.images).find(image => image.src.includes('ckeditor-autotest') && !window.p05UploadSources.includes(image.src)).getAttribute('src')};
        });
        I.assertContain(uploaded.src, `/admin/webpages/branch-preview/${fixture.branchA}/images/`);
        I.assertNotContain(uploaded.html, '/admin/webpages/branch-preview/');
        I.assertContain(uploaded.html, 'ckeditor-autotest.png');
        fs.writeFileSync(path.join(evidence,'ckeditor.json'),JSON.stringify(uploaded,null,2));
        I.saveScreenshot('branch-p05-ckeditor-upload.png');
        DTE.save();
        DTE.waitForModalClose();
    });

    Scenario('P05 old page media-only edit and WORK-only page media CRUD use final IDs', async ({ I, DT, DTE }) => {
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?docid=${fixture.pageId}`);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-media-tab');
        I.waitForElement('#'+mediaTable+' tbody tr[id="'+fixture.mediaId+'"] a', 20);
        const currentTitle = await I.executeScript(id => datatableInnerTable_editorFields_media.rows().data().toArray().find(media => media.mediaId === Number(id)).mediaTitleSk, fixture.mediaId);
        I.click(currentTitle, '#'+mediaTable);
        DTE.waitForEditor(mediaTable);
        I.fillField('#DTE_Field_mediaTitleSk', 'autotest P05 WORK media-only');
        I.fillField('#DTE_Field_mediaSortOrder', '37');
        DTE.save(mediaTable);
        I.waitForText('autotest P05 WORK media-only', 20, '#'+mediaTable);
        DTE.cancel();
        I.amOnPage(`/admin/webpages/branch-preview/${fixture.branchA}/p05-autotest/`);
        I.waitForText('autotest P05 WORK media-only', 20, '.p05-news');
        I.seeElement(`.p05-news-media[data-media="${fixture.mediaId}"]`);
        I.amOnPage('/p05-autotest/');
        I.waitForText('autotest P05 LIVE attachment', 20, '.p05-news');
        I.dontSee('autotest P05 WORK media-only');
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?docid=${fixture.newPageId}`);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-media-tab');
        I.clickCss('#'+mediaTable+'_wrapper button.buttons-create');
        DTE.waitForEditor(mediaTable);
        I.fillField('#DTE_Field_mediaTitleSk', 'autotest P05 new attachment');
        const pdfName = 'autotest-new-'+Date.now()+'.pdf';
        fs.copyFileSync('/tmp/webjet-p05-ui/autotest-new.pdf', '/tmp/webjet-p05-ui/'+pdfName);
        I.fillField('#DTE_Field_mediaLink', '/files/branch-p05-autotest/'+pdfName);
        I.click(locate('.DTE_Field_Name_mediaLink').find('button.btn-outline-secondary').first());
        I.waitForElement('#modalIframeIframeElement', 15);
        I.switchTo('#modalIframeIframeElement');
        I.retry({retries:30,minTimeout:100,maxTimeout:200}).seeTextEquals('Všetky súbory\n/\nfiles\n/\nbranch-p05-autotest', '.elfinder-path');
        I.waitForElement('input.dz-hidden-input', 20);
        I.attachFile('input.dz-hidden-input', uploadSource(pdfName));
        I.waitForElement('.toast[data-upload-status="success"]', 30);
        I.waitForElement(file(pdfName), 20);
        I.click(file(pdfName));
        I.switchTo();
        I.click(locate('#modalIframe button.btn-primary').withText('Potvrdiť'));
        I.waitForInvisible('#modalIframe', 15);
        I.fillField('#DTE_Field_mediaSortOrder', '7');
        I.checkOption(`${mediaModal} input[type="checkbox"][value="${fixture.categoryId}"]`);
        DTE.save(mediaTable);
        I.waitForText('autotest P05 new attachment', 20, '#'+mediaTable);
        I.click('autotest P05 new attachment', '#'+mediaTable);
        DTE.waitForEditor(mediaTable);
        I.fillField('#DTE_Field_mediaTitleSk', 'autotest P05 new attachment edited');
        DTE.save(mediaTable);
        I.waitForText('autotest P05 new attachment edited', 20, '#'+mediaTable);
        const createdId = await I.executeScript(() => datatableInnerTable_editorFields_media.rows().data().toArray().find(media => media.mediaTitleSk === 'autotest P05 new attachment edited').mediaId);
        I.assertTrue(createdId > 0);
        fs.writeFileSync(path.join(evidence,'new-media.json'),JSON.stringify({id:createdId,owner:Number(fixture.newPageId)},null,2));
        I.saveScreenshot('branch-p05-media.png');
        DTE.cancel();
        I.amOnPage(`/admin/webpages/branch-preview/${fixture.branchA}/p05-autotest/`);
        I.waitForText('autotest P05 new attachment edited', 20, `.p05-news li[data-id="${fixture.newPageId}"]`);
        I.seeElement(`.p05-news-media[data-media="${createdId}"]`);
        I.amOnPage(`/admin/v9/webpages/web-pages-list/?docid=${fixture.newPageId}`);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-media-tab');
        I.waitForText('autotest P05 new attachment edited', 20, '#'+mediaTable);
        I.clickCss('#'+mediaTable+' tbody td.dt-select-td');
        I.clickCss('#'+mediaTable+'_wrapper button.buttons-remove');
        DTE.waitForEditor(mediaTable);
        DTE.save(mediaTable);
        I.waitForInvisible(locate('#'+mediaTable+' a').withText('autotest P05 new attachment edited'), 20);
        DTE.cancel();
    });

    Scenario('P05 discarding a replacement restores the MAIN file and thumbnail', async ({ I, DTE }) => {
        await openFiles(I, DTE);
        I.click(file('proof.png'));
        I.amAcceptingPopups();
        I.click('Vyradiť z balíka', '#finder');
        I.waitForInvisible(locate('button').withText('Vyradiť z balíka'), 20);
        I.seeElement(file('proof.png'));
        I.switchTo();
        const result = await assets(I);
        for (const kind of ['image', 'thumb']) {
            I.assertEqual(result['A-'+kind].status, 200);
            I.assertEqual(hash(result['A-'+kind].bytes), hash(result['LIVE-'+kind].bytes));
            I.assertEqual(hash(result['B-'+kind].bytes), hash(result['LIVE-'+kind].bytes));
        }
    });
    Scenario('P05 server rejects gallery variants, unsupported commands and stale uploads', async ({ I }) => {
        const result = await I.executeScript(async ({f,bytes}) => {
            const call = async (path, body) => { const response=await fetch(path,{method:'POST',body}); const text=await response.text(); return {status:response.status,body:text.startsWith('{')?JSON.parse(text):text}; };
            const form = (folder,name) => { const data=new FormData();data.append('name',name);data.append('destinationFolder',folder);data.append('uploadType','image');data.append('writeDirectlyToDestination','true');data.append('dztotalfilesize',String(bytes.length));data.append('file',new File([new Uint8Array(bytes)],name,{type:'image/png'}));return data; };
            const output={};
            output.gallery=await call('/admin/upload/chunk',form('/images/gallery/autotest-p05/','autotest-denied.png'));
            output.variant=await call('/admin/upload/chunk',form('/images/gallery/autotest-p05/','s_autotest-denied.png'));
            output.planned=await call('/admin/upload/chunk',form('/files/protected/planned-changes/1/images/','autotest-denied.png'));
            const lookup = async url => (await call('/admin/elFinder/gethash.jsp',new URLSearchParams({url}))).body.hash;
            const root=await lookup('/images/branch-p05-autotest');
            const gallery=await lookup('/images/gallery');
            const legacy=new FormData();legacy.append('cmd','upload');legacy.append('target',gallery);legacy.append('volumes','images');legacy.append('upload[]',new File([new Uint8Array(bytes)],'o_autotest-denied.png',{type:'image/png'}));
            output.legacyGallery=await call('/admin/elfinder-connector/',legacy);
            for(const cmd of ['extract','archive','duplicate','put']) output[cmd]=await call('/admin/elfinder-connector/',new URLSearchParams({cmd,target:root,volumes:'images'}));
            output.directoryDelete=await call('/admin/elfinder-connector/',new URLSearchParams({cmd:'rm','targets[]':root,volumes:'images'}));
            output.directoryRename=await call('/admin/elfinder-connector/',new URLSearchParams({cmd:'rename',target:root,name:'autotest-denied',volumes:'images'}));
            output.copy=await call('/admin/elfinder-connector/',new URLSearchParams({cmd:'paste',cut:'0',dst:root,'targets[]':root,volumes:'images'}));
            const select = branchId => fetch('/admin/rest/branches/context',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({branchId:Number(branchId),expectedDomainId:window.branchScreen.domainId})});
            await select(f.branchB);
            output.stale=await call('/admin/upload/chunk',form('/images/branch-p05-autotest/','autotest-stale.png'));
            output.staleMedia=await call('/admin/rest/media/editor',new URLSearchParams({action:'remove'}));
            output.staleFinder=await call('/admin/elfinder-connector/',new URLSearchParams({cmd:'mkdir',target:root,name:'autotest-stale',volumes:'images'}));
            await select(f.branchA);
            return output;
        }, {f:fixture,bytes:Array.from(fs.readFileSync('/tmp/webjet-p05-ui/proof.png'))});
        I.assertFalse(result.gallery.body.success);I.assertFalse(result.variant.body.success);I.assertFalse(result.planned.body.success);
        for(const name of ['legacyGallery','extract','archive','duplicate','put','directoryDelete','directoryRename','copy']) I.assertTrue(Boolean(result[name].body.error),name);
        for(const name of ['stale','staleMedia','staleFinder']) I.assertEqual(result[name].status,409,name);
        fs.writeFileSync(path.join(evidence,'server-boundaries.json'),JSON.stringify(result,null,2));
        I.amOnPage('/logoff.do?forward=/admin/logon/');
        const anonymous=await I.executeScript(async id => (await fetch(`/admin/webpages/branch-preview/${id}/images/branch-p05-autotest/proof.png`)).status,fixture.branchA);
        I.assertEqual(anonymous,403);
    });

    Scenario('P05 restore the retained review image through the modern UI', async ({ I, DTE }) => {
        await openFiles(I, DTE);
        I.waitForElement('input.dz-hidden-input', 20);
        I.attachFile('input.dz-hidden-input', uploadSource('proof.png'));
        I.waitForVisible('.toast .btn-toast-overwrite', 20);
        I.clickCss('.toast .btn-toast-overwrite');
        I.waitForElement('.toast[data-upload-status="success"]', 30);
        I.waitForElement(file('proof.png'), 20);
        I.switchTo();
        const result=await assets(I);
        I.assertEqual(result['A-image'].status,200);
        I.assertEqual(hash(result['A-image'].bytes),hash(fs.readFileSync('/tmp/webjet-p05-ui/proof.png')));
        I.assertEqual(result['B-image'].status,200);
        I.assertEqual(result['LIVE-image'].status,200);
        fs.writeFileSync(path.join(evidence,'review-assets.json'),JSON.stringify(result,null,2));
    });
    Scenario('P05 administrative preview prefix renders pages, links, images and private thumbnails', async ({ I }) => {
        const prefix = `/admin/webpages/branch-preview/${fixture.branchA}`;
        const link = await I.executeScript(async f => {
            const response = await fetch(`/admin/rest/branches/${f.branchA}/preview-link?docId=${f.pageId}`);
            if (!response.ok) throw new Error('Preview link: '+response.status);
            return response.json();
        }, fixture);
        I.assertContain(link.url, prefix+'/');
        I.amOnPage(prefix+'/p05-autotest/');
        I.waitForVisible('#branch-preview-status', 30);
        I.seeElement(`a[href^="${prefix}/"]`);
        const versions = await assets(I);
        for (const item of Object.values(versions)) I.assertEqual(item.status, 200);
        I.assertNotEqual(hash(versions['A-image'].bytes), hash(versions['LIVE-image'].bytes));
        I.assertEqual(hash(versions['B-image'].bytes), hash(versions['LIVE-image'].bytes));
        I.assertEqual(hash(versions['B-thumb'].bytes), hash(versions['LIVE-thumb'].bytes));
        I.assertContain(versions['A-image'].cache, 'no-store');
        const boundary = await I.executeScript(async f => {
            const base = `/admin/webpages/branch-preview/${f.branchA}`;
            const head = await fetch(base+f.image, {method:'HEAD',cache:'no-store'});
            const old = await fetch(`/__branch-preview/${f.branchA}`+f.image, {cache:'no-store'});
            return {head:head.status, old:old.status};
        }, fixture);
        I.assertEqual(boundary.head, 200);
        I.assertEqual(boundary.old, 404);
        fs.mkdirSync(evidence,{recursive:true});
        fs.writeFileSync(path.join(evidence,'admin-preview-urls.json'),JSON.stringify({link,versions,boundary},null,2));
        I.saveScreenshot('branch-p05-admin-preview.png');
        I.amOnPage(`/admin/webpages/branch-preview/${fixture.branchB}/p05-autotest/`);
        I.waitForVisible('#branch-preview-status', 30);
        I.seeInCurrentUrl(`/admin/webpages/branch-preview/${fixture.branchB}/`);
        I.logout();
        const guest = await I.executeScript(async f => {
            const response = await fetch(`/admin/webpages/branch-preview/${f.branchA}`+f.image);
            return {status:response.status, cache:response.headers.get('cache-control')};
        }, fixture);
        I.assertEqual(guest.status,403);
        I.assertContain(guest.cache,'no-store');
    });


}

if (process.env.WEBJET_R6_FIXTURE) {
    const fs = require('fs');
    const path = require('path');
    const assert = require('node:assert/strict');
    const crypto = require('crypto');
    const picker = require('../../helpers/branch-picker');
    const fixture = JSON.parse(fs.readFileSync(process.env.WEBJET_R6_FIXTURE));
    const input = name => path.join(fixture.uploadDir, name);
    const file = name => `.elfinder-cwd-filename[title="${name}"]`;
    const pages = '/admin/v9/webpages/web-pages-list/';
    const digest = bytes => crypto.createHash('sha256').update(bytes).digest('hex');

    Before(({ I }) => {
        const credentials = Object.fromEntries(fs.readFileSync(fixture.loginFile, 'utf8').trim().split('\n')
            .map(line => [line.slice(0, line.indexOf('=')), line.slice(line.indexOf('=') + 1)]));
        I.amOnPage('/logoff.do?forward=/admin/logon/');
        I.wjSetDefaultWindowSize();
        I.fillField('username', credentials.login);
        I.fillField('password', secret(credentials.password));
        I.click('Prihlásiť sa');
        I.waitForEnabled('#branch-switcher', 30);
    });

    async function select(I, Document, branch) {
        I.amOnPage(pages);
        if (await I.grabValueFrom('select.domain-toggler-select') !== fixture.domain) Document.switchDomain(fixture.domain);
        picker.select(I, branch);
        I.waitForVisible('#branch-active-label', 20);
    }

    function edit(I, DTE) {
        I.amOnPage(pages + '?docid=' + fixture.editor);
        DTE.waitForEditor();
        I.clickCss('#pills-dt-datatableInit-content-tab');
        DTE.waitForCkeditor();
    }

    function upload(I, name, overwrite) {
        I.attachFile('input.dz-hidden-input', path.relative(process.cwd(), input(name)));
        if (overwrite) {
            I.waitForVisible('.toast .btn-toast-overwrite', 20);
            I.clickCss('.toast .btn-toast-overwrite');
        }
        I.waitForElement(file(name), 20);
        I.waitForElement('.toast[data-upload-status="success"]', 20);
    }

    function publicFiles(I, published) {
        return I.usePlaywrightTo('read the PDFs as a visitor', async ({ page, browser }) => {
            const guest = await browser.newContext();
            try {
                for (const name of ['cennik.pdf', 'letak.pdf']) {
                    const response = await guest.request.get(new URL('/files/' + name, page.url()).href);
                    if (!published && name === 'letak.pdf') assert.equal(response.status(), 404);
                    else {
                        assert.equal(response.status(), 200);
                        const expected = published ? input(name) : fixture.original;
                        assert.equal(digest(await response.body()), digest(fs.readFileSync(expected)));
                    }
                }
            } finally { await guest.close(); }
        });
    }

    function openLinkFiles(I, DTE) {
        edit(I, DTE);
        I.clickCss('.cke_button__link');
        I.waitForVisible('#wjLinkIframe', 15);
        I.switchTo('#wjLinkIframe');
        I.waitForVisible('.elfinder-navbar', 20);
        I.waitForElement(file('cennik.pdf'), 20);
    }

    Scenario('R6 publishes two PDFs from the link picker at their original logical URLs', async ({ I, DTE, Document }) => {
        await select(I, Document, fixture.pdfBranch);
        openLinkFiles(I, DTE);
        upload(I, 'letak.pdf', false);
        I.click(file('letak.pdf'));
        I.amAcceptingPopups();
        I.click('Vyradiť z balíka', '#finder');
        I.waitForInvisible(file('letak.pdf'), 20);
        upload(I, 'letak.pdf', false);
        upload(I, 'cennik.pdf', true);
        I.click(file('cennik.pdf'));
        const denied = await I.executeScript(async () => {
            const finder = $('#finder').elfinder('instance');
            const source = finder.selectedFiles()[0].hash;
            const form = async (endpoint, data) => (await fetch(endpoint, {method: 'POST', body: new URLSearchParams(data)})).json();
            const images = await form('/admin/elFinder/gethash.jsp', {url: '/images'});
            const operations = [
                {cmd: 'rm', 'targets[]': source},
                {cmd: 'rename', target: source, name: 'ina-cena.pdf'},
                {cmd: 'paste', dst: images.hash, cut: '1', 'targets[]': source}
            ];
            return Promise.all(operations.map(cmd => form('/admin/elfinder-connector/', {...cmd, volumes: 'link'})));
        });
        for (const response of denied) assert.match(response.error, /hlavnej verzie/);
        I.amAcceptingPopups();
        I.click('Vyradiť z balíka', '#finder');
        I.waitForInvisible(locate('button').withText('Vyradiť z balíka'), 20);
        I.switchTo();
        const prefix = '/admin/webpages/branch-preview/' + fixture.pdfBranch;
        await I.usePlaywrightTo('check the discarded price list', async ({ page }) => {
            const response = await page.request.get(new URL(prefix + '/files/cennik.pdf', page.url()).href);
            assert.equal(digest(await response.body()), digest(fs.readFileSync(fixture.original)));
        });
        I.switchTo('#wjLinkIframe');
        I.rightClick(file('cennik.pdf'));
        I.waitForVisible('.elfinder-contextmenu', 10);
        I.clickCss('.elfinder-contextmenu-item .elfinder-button-icon-wjfileupdate');
        I.waitForElement('.elfinder-upload-dialog-wrapper input[type=file]', 10);
        I.attachFile('.elfinder-upload-dialog-wrapper input[type=file]', path.relative(process.cwd(), input('kolizia.pdf')));
        await I.usePlaywrightTo('wait for the replacement to appear in the link picker', async ({page}) => {
            const frame = page.frames().find(frame => frame.url().includes('/files/wj_link/'));
            await frame.waitForFunction(() => Object.values($('#finder').elfinder('instance').files())
                .some(f => f.virtualPath === '/files/cennik.pdf' && f.branchWorkingFile));
        });
        I.switchTo();
        I.amOnPage(prefix + fixture.unchangedPage);
        I.waitForVisible('#branch-preview-status', 20);
        await I.usePlaywrightTo('open both PDF links on the unchanged page', async ({ page }) => {
            for (const [label, name] of [['Cenník', 'cennik.pdf'], ['Leták', 'letak.pdf']]) {
                const link = page.getByRole('link', {name: label, exact: true});
                assert.equal(await link.getAttribute('href'), prefix + '/files/' + name);
                const [response] = await Promise.all([
                    page.waitForResponse(r => new URL(r.url()).pathname === prefix + '/files/' + name),
                    link.click()
                ]);
                assert.equal(response.status(), 200);
                // Chromium can hand PDF navigation to its viewer. Read the same URL with the preview session.
                const pdf = await page.request.get(response.url());
                assert.equal(digest(await pdf.body()), digest(fs.readFileSync(input(name))));
                await page.goto(new URL(prefix + fixture.unchangedPage, response.url()).href);
            }
        });
        await publicFiles(I, false);
        I.amOnPage(pages + '#branchCompare=' + fixture.pdfBranch);
        I.waitForEnabled('#branch-merge-publish', 30);
        I.click('#branch-merge-publish');
        I.waitForVisible('#branch-merge-confirm', 10);
        I.click('#branch-merge-confirm');
        I.waitForText('Publikovaná', 90, '#branch-merge-title');
        await publicFiles(I, true);
    });

    Scenario('R6 image picker and editor drop retain the page directory and collision name after save', async ({ I, DTE, Document }) => {
        await select(I, Document, fixture.imageBranch);
        edit(I, DTE);
        I.clickCss('.cke_button__image');
        I.waitForVisible('#wjImageIframeElement', 15);
        I.switchTo('#wjImageIframeElement');
        I.waitForElement(file('foto.png'), 30);
        upload(I, 'foto.png', true);
        I.click(file('foto.png'));
        I.switchTo();
        I.clickCss('.cke_dialog_ui_button_ok');
        I.waitForInvisible('.cke_dialog', 15);
        await I.usePlaywrightTo('drop the image on the CKEditor editing surface', async ({ page }) => {
            const frame = page.frameLocator('iframe.cke_wysiwyg_frame:visible').first();
            const body = frame.locator('body');
            const transfer = await body.evaluateHandle((node, bytes) => {
                const data = new DataTransfer();
                data.items.add(new File([new Uint8Array(bytes)], 'foto.png', {type: 'image/png'}));
                return data;
            }, Array.from(fs.readFileSync(input('foto.png'))));
            await body.dispatchEvent('dragenter', {dataTransfer: transfer});
            await body.dispatchEvent('dragover', {dataTransfer: transfer});
            await body.dispatchEvent('drop', {dataTransfer: transfer});
            await transfer.dispose();
        });
        I.waitForFunction(() => Array.from(window.ckEditorInstance.document.$.images)
            .some(img => /\/[0-9]+_foto\.png$/.test(img.src) && img.complete && img.naturalWidth > 0), [], 30);
        DTE.save();
        DTE.waitForModalClose();
        edit(I, DTE);
        const saved = await I.executeScript(() => webpagesDatatable.EDITOR.currentJson.data);
        assert.ok(saved.includes(fixture.imageFolder + '/foto.png'));
        assert.ok(new RegExp(fixture.imageFolder + '/[0-9]+_foto[.]png').test(saved), saved);
        assert.ok(!saved.includes('/branch-preview/'), saved);

        const logical = fixture.imageFolder + '/foto.png';
        I.amOnPage(pages + '#branchCompare=' + fixture.imageBranch);
        const compare = `[data-branch-compare="${logical}"]`;
        I.waitForEnabled(compare, 30);
        I.click(compare);
        await I.usePlaywrightTo('open both full-size images from the comparison', async ({page}) => {
            const live = await page.request.get(new URL(logical, page.url()).href);
            assert.equal(live.status(), 200);
            const expected = {LIVE: digest(await live.body()), WORK: digest(fs.readFileSync(input('foto.png')))};
            assert.notEqual(expected.LIVE, expected.WORK);
            for (const version of ['LIVE', 'WORK']) {
                const panel = page.locator(`#branch-merge-fields [data-branch-version="${version}"]`);
                const image = panel.getByRole('img');
                await image.evaluate(img => img.decode());
                const href = await image.evaluate(img => img.closest('a').href);
                assert.equal(new URL(href).searchParams.get('version'), version);
                for (const target of [image, panel.getByText('Otvoriť súbor', {exact: true})]) {
                    const [popup] = await Promise.all([page.waitForEvent('popup'), target.click()]);
                    try {
                        await popup.locator('img').evaluate(img => img.decode());
                        assert.equal(popup.url(), href);
                        // Chromium renders a synthetic image document on navigation. Hash the binary at its URL.
                        const binary = await popup.evaluate(async () => {
                            const response = await fetch(location.href);
                            return {status: response.status, type: response.headers.get('content-type'),
                                cache: response.headers.get('cache-control'), bytes: Array.from(new Uint8Array(await response.arrayBuffer()))};
                        });
                        assert.equal(binary.status, 200);
                        assert.equal(binary.type.split(';')[0], 'image/png');
                        assert.match(binary.cache, /no-store/);
                        assert.equal(digest(Buffer.from(binary.bytes)), expected[version]);
                    } finally { await popup.close(); }
                }
            }
        });
        I.saveScreenshot('branch-r6-image-comparison.png');
    });

    Scenario('R6 rejects publication when another page has individually scheduled the same PDF', async ({ I, DTE, Document }) => {
        await select(I, Document, fixture.collisionBranch);
        openLinkFiles(I, DTE);
        I.clickCss('.elfinder-button-icon-mkdir');
        const name = 'autotest-r6-empty';
        const rename = '.elfinder-cwd-filename textarea, .elfinder-cwd-filename input[type=text]';
        I.waitForElement(rename, 10);
        I.fillField(rename, name);
        I.pressKey('Enter');
        I.waitForElement(file(name), 20);
        I.switchTo();
        openLinkFiles(I, DTE);
        I.waitForElement(file(name), 20);
        I.clickCss('.elfinder-button-icon-upload');
        I.waitForElement('.elfinder-dialog input[type=file]:not([directory])', 10);
        I.attachFile('.elfinder-dialog input[type=file]:not([directory])', path.relative(process.cwd(), input('kolizia.pdf')));
        I.waitForElement(file('kolizia.pdf'), 20);
        I.switchTo();
        I.amOnPage(pages + '#branchCompare=' + fixture.collisionBranch);
        I.waitForText('individuálny plán stránky #' + fixture.planPage, 30);
        I.seeElement('#branch-merge-publish:disabled');
    });

    Scenario('R6 standalone Files honours module access and supports campaign uploads', async ({ I, Document }) => {
        await select(I, Document, fixture.filesBranch);
        const permitted = await I.executeScript(() => WJ.hasPermission('menuFbrowser'));
        I.amOnPage('/admin/v9/files/index/');
        if (!permitted) {
            I.waitForText('Na túto aplikáciu/funkciu nemáte prístupové práva', 15);
            return;
        }
        I.waitForVisible('#branch-active-label', 20);
        I.waitForVisible('#finder .elfinder-navbar', 20);
        I.click(locate('.elfinder-navbar-dir').withText('files').first());
        I.waitForElement(file('cennik.pdf'), 20);
        upload(I, 'kolizia.pdf', false);
        upload(I, 'cennik.pdf', true);
        I.click(file('cennik.pdf'));
        I.amAcceptingPopups();
        I.click('Vyradiť z balíka', '#finder');
        I.waitForInvisible(locate('button').withText('Vyradiť z balíka'), 20);
        I.seeElement(file('cennik.pdf'));
    });

}
