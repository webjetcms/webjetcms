# Forgotten password

If you have forgotten your password, you can reset it as follows.

## Admin section

If you have forgotten your password for the admin section, you can request a password reset on the login page.

Clicking on the ![](admin-recover-password-btn.png ":no-zoom") option will display the password recovery form.

![](admin-recovery-page.png)

Enter **email address** or **login name** and press ![](admin-send-btn.png ":no-zoom"). The form will display the same confirmation for both known and unknown accounts. If the entered data belongs to an active administrator and the password recovery link points to a trusted domain, WebJET will send an email to the address specified in their account.

![](admin-recovery-page-notif.png)

## Customer zone

If you have forgotten your password for the customer zone, you can request a password reset on the login page.

Clicking on **Forgot your password?** will display a password recovery box.

Before | After
:------------------------------:|:-------------------------:

![](user-recovery-page-1.png)

 | ![](user-recovery-page-2.png)

Enter your **email address** or **login name**. Press the ![](user-send-btn.png ":no-zoom" button to submit your request. You will see a confirmation of receipt of your request.

![](user-recovery-page-notif.png)

## If the email did not arrive

Check your spam folder. If you don't find the email there, send the webmaster the address of the login page from which you requested a password reset.

WebJET will only send an email if **the password reset link points to a [trusted domain](../../../sysadmin/pentests/README.md#password-rules) **. If no trusted domain is set, the email will not be sent. This applies to both the administration and customer zones.

If the login page domain is missing from the list, the ** webmaster** will add it to the variable `passwordResetAllowedHosts` in the [Settings > Configuration](../../../admin/setup/configuration/README.md) section. The exact domain name is given without protocol, port, and path. Separate multiple domains with a comma, e.g. `cms.domena.sk,portal.domena.sk`.

After saving the settings, request password recovery again.

## Password change email

The sent email contains 2 links:

- password change link, **If you want to change your password, click here within 30 minutes.**
- link to cancel the password change action, **If you did not request a password change, you can cancel this action by clicking here.**

![](email.png)

The name and email address from which the email with the link to change the password is sent can be set via the configuration variables `passwordResetDefaultSenderEmail` and `passwordResetDefaultSenderName`.

### Password change action

Clicking on the first link, **If you want to change your password, click here within 30 minutes.**, will take you to the password change page.

Admin section | User section
:------------------------------:|:-------------------------:

![](admin-recovery-form-1.png)

 | ![](user-recovery-form-1.png)

!> **Note:** the login is a selection field because it is possible to register multiple logins with the same email (e.g. administration login and customer account). The selection field therefore contains all logins that share the entered email address. **The password will only be changed for the user whose login you select.**

You must then enter a new password and re-enter it for verification. You will be notified if the passwords do not match or do not meet the minimum password quality requirements.

Password does not match | Weak password
:-------------------------------:|:--------------------------------:

![](admin-recovery-form-2.png)

 | ![](admin-recovery-form-3.png)

![](user-recovery-form-2.png)

 | ![](user-recovery-form-3.png)

If the password for the selected user is changed successfully, the following message is displayed.

Admin section | User section
:------------------------------:|:-------------------------:

![](admin-recovery-form-4.png)

 | ![](user-recovery-form-4.png)

!> **Warning:** after a successful password change, the link that took you to the password change form **becomes invalid**, meaning it cannot be used to change the password again for the same or a different user. The link also becomes invalid if you do not take action within 30 minutes of receiving the email.

Admin section | User section
:--------------------------------------:|:---------------------------------:

![](admin-recovery-form-notWorking.png)

 | ![](user-recovery-form-notWorking.png)

### Undo change action

By clicking on the second link **If you did not request a password change, you can cancel this action by clicking here.** you will be taken back to a page that will inform you that the password change action has been canceled, making the first password change link **inoperative**.

Admin section | User section
:----------------------------------:|:---------------------------------:

![](admin-recovery-form-cancel.png)

 | ![](user-recovery-form-cancel.png)

## Implementation notes

- password change works through the audit record, where when a password change request is made, a record of type `USER_CHANGE_PASSWORD` is created, which has the text `Vyžiadanie zmeny hesla` in the description
- when changing the password, it is verified whether this audit record exists and whether it is not older than 30 minutes. If it does not exist or is older, the link to change the password will no longer work and the record will remain.
- when using the link to cancel the password change, this audit record will be deleted
- if the email used to change the password is associated with multiple accounts, the audit log always contains the login name of the latest user who can change the password via this email
- after a successful password change action, the audit record is deleted
