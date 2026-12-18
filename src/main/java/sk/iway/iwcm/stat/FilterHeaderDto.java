package sk.iway.iwcm.stat;

import java.util.Date;

import org.springframework.security.access.AccessDeniedException;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;

@Getter
@Setter
public class FilterHeaderDto {
    private Date dateFrom;
    private Date dateTo;
    private Integer rootGroupId;
    private Boolean filterBotsOut;
    private ChartType chartType;
    private String rootGroupIdQuery;
    private String url;
    private String searchEngineName;
    private Integer webPageId;
    private String statType;

    public FilterHeaderDto() {
        this.dateFrom = null;
        this.dateTo = null;
        this.rootGroupId = -1;
        this.filterBotsOut = false;
        this.chartType = ChartType.NOT_CHART;
        this.rootGroupIdQuery = "";
        this.searchEngineName = "";
        this.webPageId = -1;
        this.statType = "days";
    }

    public void setRootGroupId(Integer rootGroupId) {
        this.rootGroupId = rootGroupId;
        if(rootGroupId != null && rootGroupId != -1)
            this.rootGroupIdQuery = groupIdToQuery(rootGroupId);
    }

    //Process rootGroupId into query + subTrees
    public static String groupIdToQuery(Integer groupId) {

        groupId = resolveQueryRootGroupId(groupId);
        if (groupId == null || groupId == -1) return "";

        GroupsDB groupsDB = GroupsDB.getInstance();
        if (groupsDB.getGroup(groupId) == null) return " AND 1=0 ";
        int[] children = groupsDB.expandGroupIdsToChilds(new int[] {groupId});
        StringBuilder query = new StringBuilder(" AND group_id IN(").append(groupId);
        for (int child : children) {
            query.append(", ").append(child);
        }
        return query.append(") ").toString();
    }

    /** Only an implicit MultiWeb root can default to the domain when building a data query. */
    static Integer resolveQueryRootGroupId(Integer groupId) {
        if (!InitServlet.isTypeCloud()) return groupId;
        int root = groupId == null || groupId < 1 ? CloudToolsForCore.getDomainId() : groupId;
        GroupDetails group = root > 0 ? GroupsDB.getInstance().getGroup(root) : null;
        if (group == null || !CloudToolsForCore.getDomainName().equals(group.getDomainName())) {
            throw new AccessDeniedException("No statistics folder in the current domain");
        }
        return root;
    }

    public String toString() {
        return "from="+Tools.formatDate(dateFrom)+" to="+Tools.formatDate(dateTo)+" rootGroup="+rootGroupId+" filterBots="+filterBotsOut;
    }

    public Integer getRootGroupId() {
        return resolveQueryRootGroupId(rootGroupId);
    }

    public String getRootGroupIdQuery() {
        if (InitServlet.isTypeCloud()) {
            return groupIdToQuery(rootGroupId);
        }
        return rootGroupIdQuery;
    }
}
