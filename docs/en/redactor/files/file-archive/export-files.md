# Export documents

The modified export is used to export documents from [Document Manager](./README.md) to a `ZIP` file. By default, **only** main documents, including templates, are exported. To work with the export, you need the Document Manager-Export documents (`menuFileArchivExportFiles`) right.

![](export_base.png)

## Exporting master documents/templates

To export the main files (including templates), simply press the button labeled `OK`. This will start the preset export, which may take several minutes for large amounts of data. The window will list the individual exported **main** documents, including **Template** main documents.

!>**Warning:** Historical and pending versions of documents are **not exported**

![](export_main_only.png)

## Exporting master and pending documents/templates

To export main documents/templates **including pending ones**, you must select the **Include pending documents in the export** option and then press the button named `OK`. This will start the export, which may take several minutes with a large amount of data. A list of individual exported documents/templates will be displayed in the window. Pending documents/templates are highlighted in red for better overview.

![](export_with_awaiting.png)

## Exporting master and historical documents/templates

To export master documents/templates **including historical** versions, you must select the **Include historical versions of documents in the export** option and then press the button named `OK`. This will start the export, which may take several minutes with a large amount of data. The window will list the individual exported documents/templates so that the historical versions of the master document are visually associated with it.

![](export_with_history.png)

## Exporting all documents/templates

To export all documents, you must select both **Include pending documents in export** and **Include historical versions of documents in export**. Then press the button labeled `OK`. This will start the export, which may take several minutes for large amounts of data.

![](export_all.png)

## Download file

You can download the finished ZIP by clicking on the link in the export result. You can use the link repeatedly. With each download, WebJET will verify whether you have the right to export documents and whether you are in the domain where the export was created. The ZIP is saved in the private directory set in `syncExportStorageDir`.

## Deleting a file

You can delete the ZIP immediately by clicking the **Delete ZIP archive** button. The daily task `AiTempFileRemover` will automatically delete completed ZIP files that are older than 24 hours.

![](export_removed.png)
