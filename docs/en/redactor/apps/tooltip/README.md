# Hints

The **Help** application serves as a dictionary of technical terms on the public web. In the editor, you link a term in the text to its explanation in the dictionary. When a visitor hovers over the highlighted term, the explanation is displayed in a bubble (tooltip). You edit the text once in the dictionary and the change is reflected everywhere you have used this hint.

If you, as an editor, are looking for instructions on how to open the administration screen, use [Help → Help for this page](../../admin/README.md#help).

![](webpage-tooltip.png)

## Contextual help when filling out a form

Contextual help gives the user instructions for a field or step where they need it. In [multi-step form steps](../multistep-form/README.md#form-steps), for example, you can write in the **Introductory text** what documents the visitor should prepare. In the **Contract number** field, you can explain to them in the **Help** setting where they can find this information.

If a process needs more detailed instructions, create it as a separate web page and include a link in the help for the field. When you change the process, update both the instructions and the guide along with the deployment of the new version of the application.

## Creating a help

![](tooltip-dataTable.png)

By clicking the "Add" icon, you will see a dialog box for creating a tooltip.

In this window you define the following parameters:

- Name – a unique identifier for the given hint / technical term
- Language version – SK / CZ / EN ...
- Domain – choose which domain the hint should be used on
- Text – textual content of the tooltip

![](tooltip-editor.png)

The dialog box for editing an existing help also looks the same.

The "Duplicate" button is available in the table if you want to copy and save the existing help under a different name, for a different language version, or for a different domain.

## Import help

The Import tab contains a form for uploading an Excel file with instructions. The Excel format should be identical to the format you get when exporting the current list to Excel. The export icon is located in the upper left.

![](tooltip-import-editor.png)

## Inserting help into a page

You can create a bubble above a technical term directly in the editor by selecting the technical term and then clicking on the icon:

- <button type="button" class="editor-button" disabled aria-label="Insert tooltip"><i class="ti ti-help-circle" aria-hidden="true"></i></button> Insert tooltip

A dialog box will open, enter the beginning of a technical term in the Tooltip field. A list of terms containing the entered text will be retrieved from the server, click with the mouse to select the exact term:

![](editor-tooltip-dialog.png)

Subsequently, the HTML code of the page will contain code like this:

```html
<p>Toto je <span class="wjtooltip" title="!REQUEST(wjtooltip:TestFinal)!">odborný výraz</span>.</p>
```

which is processed on the server and the current text is inserted. For a nice display of the "bubble", it is necessary to add the following JavaScript code to the template (or via the scripts application, or in the worst case via the HTML code field in the header in the page editor in the Template tab):

```javascript
<script type="text/javascript">
    $(document).ready(function() {
        $(".wjtooltip").tooltip();
    });
</script>
```

![](webpage-tooltip.png)

The [Bootstrap Tooltip](https://getbootstrap.com/docs/4.0/components/tooltips/) extension is used.