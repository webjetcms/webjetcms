package sk.iway.iwcm.branch;

import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.doc.WorkingPageView;

/** Request-scoped context access using WebJET's existing request lifecycle. */
public final class BranchContexts {
    public static final String ATTRIBUTE = BranchContext.class.getName();

    private BranchContexts() { }

    /** Background operations have LIVE context unless explicitly passed another context. */
    public static BranchContext current() {
        Object value = RequestBean.getAttribute(ATTRIBUTE);
        return value instanceof BranchContext context ? context : BranchContext.live("", 0);
    }

    public static BranchContext current(HttpServletRequest request) {
        Object value = request == null ? null : request.getAttribute(ATTRIBUTE);
        return value instanceof BranchContext context ? context : current();
    }

    /** Installs a verified context and restores the previous context even after an exception. */
    public static Scope open(HttpServletRequest request, BranchContext context) {
        return new Scope(request, Objects.requireNonNull(context, "context"));
    }

    /** Forces technical reads to LIVE without changing the administrator's session selection. */
    public static Scope live(HttpServletRequest request, String domainName, int userId) {
        return open(request, BranchContext.live(domainName, userId));
    }

    /** Rejects stale screens, including two LIVE screens belonging to different domains. */
    public static void requireSameSelection(BranchContext selected, long branchId, String domainId) {
        if (selected.branchId() != branchId || domainId == null || !Integer.toString(selected.domainId()).equals(domainId))
            throw new IllegalStateException("Branch context changed; reload the screen");
    }

    public static final class Scope implements AutoCloseable {
        private final HttpServletRequest request;
        private final Object requestValue;
        private final Object beanValue;
        private final Object viewValue;
        private final Object pageProvider;
        private boolean closed;

        private Scope(HttpServletRequest request, BranchContext context) {
            this.request = request;
            requestValue = request == null ? null : request.getAttribute(ATTRIBUTE);
            beanValue = RequestBean.getAttribute(ATTRIBUTE);
            pageProvider = RequestBean.getAttribute(WorkingPageView.Provider.class.getName());
            WorkingPageView.Provider provider = switch (context.mode()) {
                case ADMIN, PREVIEW -> BranchView.PROVIDER;
                case LIVE, FILE_PREVIEW -> null;
            };
            RequestBean.setAttribute(WorkingPageView.Provider.class.getName(), provider);
            viewValue = RequestBean.getAttribute(BranchView.class.getName());
            // A nested technical LIVE/preview scope must not reuse its caller's effective rows or Q16 decisions.
            if (!context.equals(beanValue)) RequestBean.setAttribute(BranchView.class.getName(), null);
            if (request != null) request.setAttribute(ATTRIBUTE, context);
            RequestBean.setAttribute(ATTRIBUTE, context);
        }

        @Override
        public void close() {
            if (closed) return;
            closed = true;
            if (request != null) {
                if (requestValue == null) request.removeAttribute(ATTRIBUTE);
                else request.setAttribute(ATTRIBUTE, requestValue);
            }
            RequestBean.setAttribute(ATTRIBUTE, beanValue);
            RequestBean.setAttribute(WorkingPageView.Provider.class.getName(), pageProvider);
            RequestBean.setAttribute(BranchView.class.getName(), viewValue);
        }
    }
}
