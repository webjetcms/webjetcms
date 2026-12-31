package sk.iway.iwcm.system.stripes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletRequest;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.StrictBinding;
import net.sourceforge.stripes.controller.StripesConstants;
import net.sourceforge.stripes.controller.StripesFilter;
import net.sourceforge.stripes.controller.StripesRequestWrapper;
import net.sourceforge.stripes.util.CryptoUtil;
import net.sourceforge.stripes.util.HtmlUtil;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.stripes.RegUserAction;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UserDetails;

public class XssSafeActionBeanPropertyBinderTest extends BaseWebjetTest {

    public static class ContactForm extends WebJETActionBean {
        private final UserDetails contact = new UserDetails();

        public UserDetails getContact() {
            return contact;
        }

        public UserDetails getSessionContact() {
            return getCurrentUser();
        }
    }

    @StrictBinding(defaultPolicy = StrictBinding.Policy.DENY, allow = {
        "contact.firstName", "contact.lastName", "contact.sexMale", "sessionContact.firstName", "sessionContact.lastName",
        "identity", "identity.firstName"
    })
    public static class StrictContactForm extends ContactForm {
        private Identity identity;
        private FileBean attachment;

        public Identity getIdentity() {
            return identity;
        }

        public void setIdentity(Identity identity) {
            this.identity = identity;
        }

        public FileBean getAttachment() {
            return attachment;
        }

        public void setAttachment(FileBean attachment) {
            this.attachment = attachment;
        }
    }

    private final MockHttpServletRequest request = new MockHttpServletRequest(Constants.getServletContext());

    static Stream<ContactForm> contactForms() {
        return Stream.of(new ContactForm(), new StrictContactForm());
    }

    @ParameterizedTest
    @MethodSource("contactForms")
    void bindsOrdinaryContactButPreservesSessionIdentity(ContactForm form) throws Exception {
        Identity user = new Identity();
        user.setFirstName("Original");
        user.setLastName("Novak");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        request.addParameter("sessionContact.firstName", "Submitted");
        request.addParameter("contact.firstName", "Updated");
        form.getContact().setLastName("Previous");

        bind(form, "sessionContact.lastName", "contact.lastName");

        assertSame(user, form.getSessionContact());
        assertEquals("Original", user.getFirstName());
        assertEquals("Updated", form.getContact().getFirstName());
        assertEquals("Novak", user.getLastName());
        assertNull(form.getContact().getLastName());

        var binder = StripesFilter.getConfiguration().getActionBeanPropertyBinder();
        binder.bind(form, "sessionContact.firstName", "Submitted");
        binder.bind(form, "contact.firstName", "Second update");
        assertEquals("Original", user.getFirstName());
        assertEquals("Second update", form.getContact().getFirstName());
    }

    @Test
    void explicitlyAllowedIdentityCannotBeReplacedOrModified() throws Exception {
        StrictContactForm form = new StrictContactForm();
        Identity original = new Identity();
        original.setFirstName("Original");
        form.setIdentity(original);
        form.getContact().setCompany("Original company");
        request.addParameter("identity.firstName", "Submitted");
        request.addParameter("contact.company", "Submitted company");

        bind(form, "identity");
        assertSame(original, form.getIdentity());
        assertEquals("Original", original.getFirstName());
        assertEquals("Original company", form.getContact().getCompany());

        StripesFilter.getConfiguration().getActionBeanPropertyBinder().bind(form, "identity", new Identity());
        assertSame(original, form.getIdentity());
    }

    @Test
    void strictBindingOnlyClearsAllowedOmittedCheckboxes() throws Exception {
        StrictContactForm form = new StrictContactForm();
        form.getContact().setAuthorized(true);
        form.getContact().setSexMale(true);

        bind(form, "contact.authorized", "contact.sexMale");

        assertTrue(form.getContact().isAuthorized());
        assertFalse(form.getContact().isSexMale());
    }

    @Test
    void strictBindingAllowsRegistrationImageButRejectsUnlistedFile() throws Exception {
        var binder = StripesFilter.getConfiguration().getActionBeanPropertyBinder();
        FileBean upload = mock(FileBean.class);
        RegUserAction registration = new RegUserAction();
        StrictContactForm form = new StrictContactForm();

        binder.bind(registration, "userImage", upload);
        binder.bind(form, "attachment", upload);

        assertSame(upload, registration.getUserImage());
        assertNull(form.getAttachment());
    }

    private void bind(WebJETActionBean form, String... renderedFields) throws Exception {
        request.setAttribute("path_filter_orig_path", "/test/");
        request.addParameter(StripesConstants.URL_KEY_FIELDS_PRESENT, CryptoUtil.encrypt(HtmlUtil.combineValues(List.of(renderedFields))));
        ActionBeanContext context = new ActionBeanContext();
        context.setServletContext(request.getServletContext());
        context.setRequest(new StripesRequestWrapper(request) {
            @Override
            public Locale getLocale() {
                return request.getLocale();
            }
        });
        context.setEventName("save");
        form.setContext(context);

        var binder = StripesFilter.getConfiguration().getActionBeanPropertyBinder();
        var errors = binder.bind(form, context, true);

        assertTrue(errors.isEmpty(), errors::toString);
    }
}
