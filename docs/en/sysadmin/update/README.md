# WebJET update

The WebJET Update section is used to update WebJET versions. The left part of the screen displays a list of available WebJET versions to which your WebJET can be updated. The current version of your WebJET is marked in the list with the ![](badge.png ":no-zoom") icon.

When you click on individual versions, a list of all changes that the selected version brings will appear on the right side of the screen.

The size of each list from the update server is limited by the configuration variable `xmlImportMaxSizeMB` (default 64 MiB). If the version list exceeds the limit, the list in the administration will remain empty. If the module list exceeds it, WebJET will use the local module list when preparing the update.

![](main-page.png)

!>**Warning:** Only update WebJET if you know what you are doing. Before updating, contact your hosting provider for support. It may happen that WebJET does not start properly after the update and a server restart will be required.

If your project contains additional JAR libraries, you need to place them in the `/WEB-INF/lib-custom/` folder as well. During the update, the `/WEB-INF/lib/` folder is completely replaced, so your libraries would be deleted. This may result in the inability to run after a reboot. If this happens, copy the missing libraries to `/WEB-INF/lib/` from the backup.

## Update to a specific version

To update WebJET to a specific version, you need to select the desired version and then use the button to start the update![](submit-button.png ":no-zoom")

## Updating from a file

The option to use update from file is also supported. This option can also be selected in the left menu as ![](upload-selector.png ":no-zoom").

You will then be prompted to select and then upload a file using the ![](file-submit-button.png ":no-zoom") button. If the file is successfully uploaded, you will be prompted to start the update itself using the ![](submit-button.png ":no-zoom") button.

![](upload-page.png)

## Browser identifier optimization :id=stat-browser-migration

If historical statistics list versions of the same browser separately, you can merge them. Open `/admin/v9/settings/stat-browser-migration/` in the administration.

1. Click **Analyze** and review the proposed mappings.
2. Click **Start / continue**. The migration updates historical records in the background. You can click **Pause** and resume it later.
3. Once the migration finishes, click **Finalize** if the button is available. After you confirm, WebJET CMS removes unused identifiers and keeps those that records still reference.
