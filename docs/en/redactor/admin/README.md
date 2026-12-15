# Main controls

The administration layout is standard. The header is at the top, the menu is on the left. The third level of the menu is displayed as navigation tabs in the header.

![](welcome.png)

## Header

At the top is the header:

![](header.png)

contains the following options:

- **Environment label** – a colored label before the page name, such as **DEV**, **TEST**, or **PROD**, that helps you distinguish which environment you are working in. You can set its text, color, and icon according to the [Configure the splash screen and environment label](../../admin/setup/configuration/dashboard.md) instructions.
- **Current page name** – for example **Visit statistics**, displayed after the environment label.
- **Search…** button to open [quick search](search/README.md). You can also open the dialog with the shortcut **Ctrl+K** on Windows or **⌘K** on Mac.
- **Help** menu with help for the current page, documentation, news and contacts.
- The name of the currently logged in user, which will open the [user menu](#user-menu) with profile, account security, and logout.
- ![](icon-logoff.png ":no-zoom") Icon for logging out of the administration.

Tabs to navigate to the third menu level can be displayed in the header.

### Search

The **Search…** button in the header opens a quick search above the current page. Depending on your permissions, you can search for web pages, files, users, text keys, and administration menu items; searching the documentation is also available. For a detailed description of the options and controls, see the [Search] section (search/README.md).

![](search/quick-search.png)

### Helper

The **Help** menu is available in the header on all administration pages. It offers:

- **Help for this page** – context-sensitive help for an editor or administrator. Opens the manual chapter associated with the current screen. For example, when managing the **Help** application, opens [instructions for creating and inserting an explanation of a term](../apps/tooltip/README.md). Below the link is the name of the current page. The item appears only on screens with an associated manual.
- **WebJET CMS Documentation** – the home page of the documentation in the language of the logged-in user.
- **Keyboard shortcuts** – [overview of shortcuts](keyboard-shortcuts.md) and where they work.
- **What's new in version…** – specific version in the documentation. Both the number and the label **New** refer to the news of the installed version, excluding social posts. The label goes out after expanding the news on the home screen and returns when its text is changed. Opening the menu itself does not mark the content as read.
- **List of all changes** – complete changelog.
- **Send Feedback** – a dialog for an idea, problem or compliment. It also works outside the home screen. The back arrow will take you back to the menu; closing with the cross will keep the written message while this page is open.
- **Contact Support** – support page set for the user's language.

Documentation and support links open in a new tab. The **Help for this page** and **WebJET CMS Documentation** links point to the latest published manual (`/latest/`). You can find the installed version number at the bottom of the menu along with the WebJET CMS edition and server. If you are working with an older release, select the manual for the relevant year from the **Version** menu in the documentation, if available. Use the copy icon in the **Help** menu to copy the information for support.

The menu can be controlled with the keyboard: **Enter** or the spacebar opens it, the arrows scroll through the items, and **Esc** closes it and returns focus to the **Help** button.

### User menu

Click on your name in the top right of the header to open the user menu. At the top are your initials, full name, username, and email address, if you have one filled out in your profile.

![User menu with profile, active logins and account security options](user-menu.png)

The menu offers:

- **Profile** – edit your personal and contact information and password. After saving, the system recommends logging out and logging in again for all changes to take effect.
- **Active Logins** – goes to the home page and opens the **Active Logins** window on the **My Logins** tab. You can check your own sessions, log out other logins, manage devices, and view login history; depending on your permissions, the logged-in administrators tab is also available. For a detailed description, see [Logins on the Home Page](welcome.md#logins). The number next to the item indicates the number of sessions your account has from all cluster servers, just like the **My Logins** tab. The text **This device and 3 others · 1 new** means four sessions and one new device to check. The yellow block **New login to your account** shows the browser and system on the first line for each new device, the available location, and the last login time on the second. The date and time remain together when wrapping. The **Check** button opens a dialog on the **My Devices** tab, where you can verify the logins.
- **Two-step verification** – set up verification with a code from the application, for example `Google Authenticator` or `Microsoft Authenticator`. The **On** or **Off** label shows the status for your account. The status is loaded each time the menu is opened. The procedure for enabling it is described in [Two-step verification](logon.md#two-step-verification). The item is displayed if the configuration variable `2factorAuthEnabled` is set to `true`.
- **Access Key** – Manage access keys for biometric or device PIN login. Allows you to add a new key and remove a registered key. For instructions, see [Adding a new access key](logon.md#adding-a-new-access-key). This item is displayed if the `password_passKeyEnabled` configuration variable is set to `true`.
- **Manage encryption keys** – create a new key pair for [form encryption](../apps/form/encryption.md) or enter an existing private key to decrypt them. The item is visible to users with the **Forms** right.
- **Logout** – log out of the administration. The separate logout icon next to your name in the header has the same function.

The menu is available on all administration pages. Press **Enter** or the spacebar to open it, use the up and down arrows to scroll through the items, and press **Esc** to close it and return the focus to your name.

The menu opens immediately. The counts and verification status are loaded afterwards; until then, there is a blank space in their place. If the loading fails, a message about data unavailability is displayed and the links in the menu remain functional.

## Menu

On the left side under the WebJET logo are icons representing the main menu sections. We decided to represent the first level menu like this so that we don't have to have deeply nested menu items:

![](menu-main-sections.png)

Clicking on the main section icon will display the menu items of the selected section:

![](menu-items.png)

The selection of the domain you are working with (for a multi-domain installation) is located at the bottom of the left menu.

![](domain-selector.png)

## Viewing on mobile devices

The administration is adapted to mobile devices. If the window width is less than 1200 points, the page header and left menu will be hidden:

![](welcome-tablet.png)

To display the header and menu, click the hamburger menu icon ![](icon-hamburger.png ":no-zoom") in the top left. The menu and header will then appear above the page. The navigation tabs will appear as a drop-down menu in the header.

![](welcome-tablet-showmenu.png)

To close the menu, click the close menu icon ![](icon-hamburger-show.png ":no-zoom").

The editor in the data table will be displayed at the full window size when the window width is less than 992 points (tablet view):

![](editor-tablet.png)

For a window narrower than 576 points, the field names will also be moved from the left side above the field for better viewing, e.g. on a mobile phone:

![](editor-phone.png)
