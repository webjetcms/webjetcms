# Unapproved events

In **Event Calendar → Unapproved Events** you can approve or reject [events](../README.md) that are waiting for your decision. The list only includes events of the [types](../calendar-types/README.md#approval) that you approve in the current domain.

The public form will only save an event if the selected type exists in the current domain. Each event saved this way will wait for approval.

WebJET will send an email to the approver with the event details and a link to this list. If WebJET cannot determine a trusted administration address, it will only include the section name in the email. If the event type does not have an approver, the email will not be sent. After assigning an approver, pending events of this type will also be displayed in the list.

![](page.png)

!> After approval or rejection, the event will disappear from the list and you can no longer change your decision here. You can still find the event in the [Event List](../README.md) section.

## Event approval

Event approval is triggered by the ![](approve_button.png ":no-zoom") button. Upon successful approval, an informative message will be displayed.

![](approved_toast.png)

## Disapproval (rejection) of an event

Rejecting an event is triggered by the ![](reject_button.png ":no-zoom" button). After successful rejection, an informative message is displayed.

![](rejected_toast.png)
