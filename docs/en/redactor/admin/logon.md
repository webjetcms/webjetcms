# Logging in and out

## Login

You can log in to the WebJET CMS administration at `https://vasa-domena.sk/admin/`. The login screen will appear:

![](logon.png)

in which you enter your login name and password. A password quality check is integrated into the login dialog, if your password is not at least quality 4, you need to change the password after login to a more secure password (it must contain more upper and lower case letters, numbers and special characters such as `.-_?/`).

Click on the link **Forgotten password** the password change form will appear. Enter your email address, if it is registered in the system you will receive an email with a link to change your password. Click on the link in the email you received to view the password change form.

Depending on the system settings, your password may have expired or may no longer meet security requirements. In this case, you will be prompted to enter a new password after entering the correct password:

![](logon-weak-password.png)

Enter a new password that meets the required criteria.

## Logout

The logout link is located in the administration header in the upper right part as an icon ![](icon-logoff.png ":no-zoom"):

![](header-logoff.png)

Click on the logout icon to log out of WebJET CMS. For security reasons, we recommend that you **always check out after work** and not just close the browser window.

!>**Warning:** when the window size is smaller, the header is not displayed, click on the hamburger menu icon ![](icon-hamburger.png ":no-zoom") to view the header.

## Two-step verification

**Two-step verification** also known as **Two-Factor Authorization (2FA)** using the app `Google Authenticator` (or `Microsoft Authenticator`) increases the security of your account, because in addition to your password, you also need to enter a code from your mobile device to log in.

!>**Warning:** We recommend that you set it to all accounts through which user accounts and rights can be managed.

By default, `2factorAuthEnabled=true` lets administrators manage two-step verification in their profiles. If an external identity provider handles verification through SSO, you can set `2factorAuthEnabled=false`. WebJET hides the **Two-Step Verification** menu item and blocks access to the REST API for managing devices.

!> **This setting leaves WebJET sign-in requirements unchanged.** If you have already set up a device, WebJET still asks for a code when you sign in. With `isGoogleAuthRequiredForAdmin=true`, all administrators must use two-step verification. WebJET shows a QR code at sign-in to administrators who have yet to set up a device.

### Setting up two-factor authentication

Settings `2FA` can be found by clicking on the user's name at the top right

![](2fa_part_1.png)

then a menu will appear, in which you select the option **Two-step verification**

![](2fa_part_2.png)

You will see a window with the two-step authentication settings.

![](2fa_part_3.png)

For the next step, you will need the app installed. The links for the application are already prepared in the window `Google Authenticator`

- <a href="https://itunes.apple.com/us/app/google-authenticator/id388497605" target="_blank">Google Authenticator for iOS</a>
- <a href="https://play.google.com/store/apps/details?id=com.google.android.apps.authenticator2" target="_blank">Google Authenticator for Android</a>

but you can also use `Microsoft Authenticator` or another application supporting `TOTP` Codes.

- <a href="https://apps.apple.com/us/app/microsoft-authenticator/id983156458" target="_blank">Microsoft Authenticator for iOS</a>
- <a href="https://play.google.com/store/search?q=microsoft%20auth&c=apps" target="_blank">Microsoft Authenticator for Android</a>

Select **Enable two-step verification**. In your authenticator app, scan the QR code in your profile or enter the key shown below it. The QR code and key in the screenshot are examples only.

![Two-step verification setup with fields for the current password and the code from the new device](2fa_part_4.png)

Enter your **current WebJET password** and the **six-digit code from the new app**. If your administrator has set `2factorAuthAllowEnrollmentWithoutPassword=true`, the password field is hidden. You still need to enter the code.

Click **OK** to save. You have 10 minutes from the time the QR code appears. If it expires, reload the page and scan the new QR code.

### Replacing a device or turning off two-step verification

Keep your old device until you finish setting up the new one. Click **Replace device** and scan the QR code with your new device. Enter the codes from both devices and click **OK**. The old device remains active until you confirm the change.

To turn off two-step verification, clear **Enable two-step verification**, enter the code from your current device and click **OK**. If two-step verification is mandatory, you can only replace the device.

### Login with code

The next time you log in, you will enter your standard login credentials

![](2fa_part_5.png)

and if **two-step verification** successfully set up, you will still be prompted to enter the code from the authentication application after entering your name and password.

![](2fa_part_6.png)

There may be a situation where the code you entered expires before you can log in. In this case, you must enter a new code generated by the application.

![](2fa_part_7.png)

If you enter a valid code, you will be successfully logged in.

### Loss of mobile device

If you lose your device, you may lose access to your account, so we recommend setting up a data backup in the app for easy recovery on a new device. If you use multiple devices, the QR code can be added to multiple devices or different apps at the same time when you set up two-factor authentication.
