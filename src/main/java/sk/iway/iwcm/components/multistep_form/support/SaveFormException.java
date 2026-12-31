package sk.iway.iwcm.components.multistep_form.support;

import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.i18n.Prop;

/**
 * Exception indicating a failure while saving a multistep form.
 *
 * <p>Provides context whether the error was caused by an end-user action
 * and an optional error redirect target to navigate
 * the user to a dedicated error page or step.</p>
 */
public class SaveFormException extends Exception {

    private boolean endUserTry = false;
    private String errorRedirect = null;
    private String publicMessageKey = "datatable.error.unknown";

    // Only the built-in failures below may select a public translation. Processor diagnostics stay in the log.
    private SaveFormException(Prop prop, String messageKey, String failStatus, boolean endUserTry, String errorRedirect) {
        this(prop.getText(messageKey), failStatus, endUserTry, errorRedirect);
        this.publicMessageKey = messageKey;
    }

    public static SaveFormException submissionRateExceeded(Prop prop, String errorRedirect) {
        return new SaveFormException(prop, "checkform.fail_probablySpamBot", "probablySpamBot", false, errorRedirect);
    }

    public static SaveFormException verificationAttemptsExceeded(Prop prop) {
        return new SaveFormException(prop, "form_email_verification_processor.verify_code_max_attempts", null, true, null);
    }

    public static SaveFormException emailDeliveryFailed(Prop prop) {
        return new SaveFormException(prop, "checkform.emailNotSend", "emailNotSend", true, null);
    }

    public final String getPublicMessageKey() {
        return publicMessageKey;
    }

    public SaveFormException(String message, boolean endUserTry, String errorRedirect) {
        super(message);
        this.endUserTry = endUserTry;
        this.errorRedirect = errorRedirect;
    }

    public SaveFormException(String message, String failStatus, boolean endUserTry, String errorRedirect) {
        super(message);
        this.endUserTry = endUserTry;
        this.errorRedirect = errorRedirect;
        if (Tools.isNotEmpty(failStatus)) {
            RequestBean.addAuditValue("formfail", failStatus);
        }
    }

    public SaveFormException(String message, Throwable cause, boolean endUserTry, String errorRedirect) {
        super(message, cause);
        this.endUserTry = endUserTry;
        this.errorRedirect = errorRedirect;
    }

    public SaveFormException(Throwable cause, boolean endUserTry, String errorRedirect) {
        super(cause);
        this.endUserTry = endUserTry;
        this.errorRedirect = errorRedirect;
    }

    public boolean isEndUserTry() {
        return this.endUserTry;
    }

    public String getErrorRedirect() {
        if(this.errorRedirect == null) return null;
        return new String(this.errorRedirect);
    }
}
