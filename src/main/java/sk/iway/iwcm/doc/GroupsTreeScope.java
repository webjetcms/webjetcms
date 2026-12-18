package sk.iway.iwcm.doc;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.common.CloudToolsForCore;

/** Read scope selected by a server handler, never by request headers or bound parameters. */
public final class GroupsTreeScope {
    private enum Selector { NONE, REPORTING, USER_RIGHTS }

    private static final GroupsTreeScope ORDINARY = new GroupsTreeScope(false, Selector.NONE);

    private final boolean seeAllGroups;
    private final Selector selector;
    private final String reportingDomain;

    private GroupsTreeScope(boolean seeAllGroups, Selector selector) {
        this.seeAllGroups = seeAllGroups;
        this.selector = selector;
        this.reportingDomain = isReporting() && InitServlet.isTypeCloud() ? CloudToolsForCore.getDomainName() : null;
    }

    public static GroupsTreeScope ordinary() {
        return ORDINARY;
    }

    /** Reporting selectors and stat/SEO handlers share the existing extra permission. */
    public static GroupsTreeScope reporting(Identity user) {
        return new GroupsTreeScope(user != null && user.isAdmin() && user.isEnabledItem("cmp_stat_seeallgroups"), Selector.REPORTING);
    }

    /** Permission-group and public-user rights alone do not grant global folder selection. */
    public static GroupsTreeScope userRights(Identity user) {
        return new GroupsTreeScope(user != null && user.isAdmin() && user.isEnabledItem("users.edit_admins"), Selector.USER_RIGHTS);
    }

    public boolean canSeeAllGroups() {
        return seeAllGroups;
    }

    boolean isVisible(GroupDetails group, Identity user) {
        if (!isSelector() || group == null) return true;
        return includesDomain(group) && (!group.isHiddenInAdmin() || user.isEnabledItem("editor_show_hidden_folders"));
    }

    boolean isDomainRestricted() {
        return reportingDomain != null;
    }

    boolean includesDomain(GroupDetails group) {
        return reportingDomain == null || reportingDomain.equals(group.getDomainName());
    }

    boolean isSelector() {
        return selector != Selector.NONE;
    }

    boolean isReporting() {
        return selector == Selector.REPORTING;
    }
}
