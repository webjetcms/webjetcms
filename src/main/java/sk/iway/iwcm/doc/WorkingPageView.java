package sk.iway.iwcm.doc;

import java.util.List;

import sk.iway.iwcm.RequestBean;

/** The pages and folder tree selected for one authorized request. */
public interface WorkingPageView {
    /** Installed by the request scope so checking its presence never loads the tree. */
    @FunctionalInterface
    interface Provider {
        WorkingPageView get();

        default GroupsDB groupsDb() {
            return get().groupsDb();
        }
    }

    static boolean isActive() {
        return provider() != null;
    }

    static WorkingPageView current() {
        Provider pages = provider();
        return pages == null ? null : pages.get();
    }

    static Provider provider() {
        return (Provider) RequestBean.getAttribute(Provider.class.getName());
    }

    GroupsDB groupsDb();
    DocDetails document(int id, boolean noData);
    List<DocDetails> documents(boolean noData);
    PageLinks links();
    long previewAt();
    String domainName();
    DocumentSource documentSource();
}
