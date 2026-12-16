package sk.iway.iwcm.doc.clone_structure;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.apache.commons.collections4.ListUtils;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PkeyGenerator;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.structuremirroring.GroupMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.MirroringService;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.spring.events.WebjetEvent;
import sk.iway.iwcm.system.spring.events.WebjetEventType;
import sk.iway.iwcm.users.UsersDB;

public class CloneStructureService {

    private static final String CONFIG_KEY = "structureMirroringConfig";
    private record SourceSyncId(int groupId, int syncId) {}

    private CloneStructureService() {
        //Utility class
    }

    /**
     * Build a configuration containing the source and destination mapping without changing shared settings.
     *
     * @param srcGroupId
     * @param destGroupId
     * @param domainName - name of current domain
     * @param keepMirroring whether to include existing mappings
     * @return the mapping for this clone
     */
	private static String getMirroringConfig(int srcGroupId, int destGroupId, String domainName, boolean keepMirroring) {
		String mirroringConfig = keepMirroring ? MirroringService.getConfiguredMapping() : "";

		if(mirroringConfig.isEmpty()==false) {
			String[] lines = Tools.getTokens(mirroringConfig, "\n");
			for(String line : lines) {
				String stringIds = "";
				int i = line.indexOf(":");

         		if (i > 0) stringIds = line.substring(0, i);

				String[] ids = stringIds.split(",");

				if(Tools.containsOneItem(ids, ""+srcGroupId)) {
                    //mapping is allready set
                    if (Tools.containsOneItem(ids, ""+destGroupId)) return mirroringConfig;

                    //add mapping to this line
					String newLine = line.substring(0, i) + "," + destGroupId + line.substring(i);
                    return mirroringConfig.replace(line, newLine);
				}
			}
		}

		//NO, this mirroring combination is not set YET -> DO IT
        if (mirroringConfig.isEmpty()==false) mirroringConfig += "\n";
		mirroringConfig += srcGroupId + "," + destGroupId + ":" + domainName;

        return mirroringConfig;
	}

    private static synchronized void saveMirroringConfig(int srcGroupId, int destGroupId, String domainName) {
        // Merge with the latest shared configuration so concurrent clones retain each other's mappings.
        ConfDB.setName(CONFIG_KEY, getMirroringConfig(srcGroupId, destGroupId, domainName, true));
    }

    private static <T> List<List<T>> idBatches(List<T> ids) {
        // Bound each SQL statement even when the configured IN-list limit is higher.
        return ListUtils.partition(ids, Math.min(1000, DB.getInClauseMaxItems()));
    }

    private static List<List<Integer>> groupIdBatches(int rootId) {
        List<GroupDetails> groups = GroupsDB.getInstance().getGroupsTree(rootId, true, true);
        return idBatches(groups.stream().map(GroupDetails::getGroupId).toList());
    }

    // Walk cached parents without the 30-level limit of getParentGroups.
    private static boolean isInSubtree(GroupsDB groupsDB, GroupDetails group, int rootId) {
        var visited = new HashSet<Integer>();
        while (group != null && visited.add(group.getGroupId())) {
            if (group.getGroupId() == rootId) return true;
            group = groupsDB.getGroup(group.getParentGroupId());
        }
        return false;
    }

    /** Check stored IDs even when the mirroring module or its configuration is inactive. */
    private static boolean hasSyncIds(int rootId) {
        SimpleQuery query = new SimpleQuery();
        for (List<Integer> ids : groupIdBatches(rootId)) {
            String condition = "sync_id > 0 AND " + DB.getInCondition("group_id", ids);
            if (query.forInt("SELECT COUNT(*) FROM groups WHERE " + condition) > 0
                || query.forInt("SELECT COUNT(*) FROM documents WHERE " + condition) > 0) return true;
        }
        return false;
    }

    private static int clearCloneBatch(String condition) {
        int failures = 0;
        for (String table : List.of("groups", "documents")) {
            try {
                new SimpleQuery().execute("UPDATE " + table + " SET sync_id=0 WHERE " + condition);
            } catch (IllegalStateException ex) {
                Logger.error(CloneStructureService.class, "Could not clear clone sync IDs in " + table, ex);
                failures++;
            }
        }
        return failures;
    }

    /**
     * Check if GroupDetails entity contain's sync_id.
     * If yes -> do nothing.
     * If no -> generate new sync_id and set it into DB via SimpleQuery.
     *
     * @param group
     * @param domainName - name of current domain
     * @param temporarySyncIds collects IDs for one-time clone cleanup, or null for persistent mirroring
     */
	private static void setSyncId(GroupDetails group, String domainName, List<SourceSyncId> temporarySyncIds) {
        int syncId = group.getSyncId();
        if(syncId < 1) {
            syncId = PkeyGenerator.getNextValue("structuremirroring");
            if (Constants.getBoolean("multiDomainEnabled")) {
                (new SimpleQuery()).execute("UPDATE groups SET sync_id=? WHERE group_id=? AND domain_name=?", syncId, group.getGroupId(), domainName);
            } else {
                (new SimpleQuery()).execute("UPDATE groups SET sync_id=? WHERE group_id=?", syncId, group.getGroupId());
            }
            if (temporarySyncIds != null) temporarySyncIds.add(new SourceSyncId(group.getGroupId(), syncId));
            group.setSyncId(syncId);
            GroupDetails cached = GroupsDB.getInstance().getGroup(group.getGroupId());
            if (cached != null) cached.setSyncId(syncId);
        }
    }

    /**
     * Check if DocDetails entity contain's sync_id.
     * If yes -> do nothing.
     * If no -> generate new sync_id and set it into DB via SimpleQuery.
     *
     * @param doc
     * @param temporarySyncIds collects IDs for one-time clone cleanup, or null for persistent mirroring
     */
    private static void setSyncId(DocDetails doc, List<SourceSyncId> temporarySyncIds) {
        int syncId = doc.getSyncId();
        if(syncId < 1) {
            syncId = PkeyGenerator.getNextValue("structuremirroring");
            (new SimpleQuery()).execute("UPDATE documents SET sync_id=? WHERE doc_id=?", syncId, doc.getDocId());
            if (temporarySyncIds != null) temporarySyncIds.add(new SourceSyncId(doc.getGroupId(), syncId));
            doc.setSyncId(syncId);
        }
    }

    private static void println(PrintWriter out, String text)
	{
		if (out != null)
		{
			out.println(text + "<br>");
            out.flush();
		}
		else
		{
			Logger.println(CloneStructureService.class, text);
		}
	}

    /**
     * Clone structure of group and all subgroups and docs.
     * @param srcGroupId - ID of source group
     * @param destGroupId - ID of destination group
     * @param keepMirroring - keep mirroring config after cloning
     * @param keepVirtualPath - keep virtual path during cloning
     * @param request
     * @param response
     * @return - String of HTML response
     * @throws IOException
     * @throws ServletException
     */
	public static String cloneStructure(int srcGroupId, int destGroupId, boolean keepMirroring, boolean keepVirtualPath, HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
		String domainName = CloudToolsForCore.getDomainName();
        Prop prop = Prop.getInstance(request);
        HttpSession session = request.getSession();

        GroupsDB groupsDB = GroupsDB.getInstance();

        //Check that id's and domain are present
        if(srcGroupId < 1 || destGroupId < 1 || domainName.isEmpty()) {
            handleError(response, session, prop, "datatable.error.unknown", "srcGroupId OR destGroupId invalid value");
            return null;
        }

        //Obtain and check source group to clone
        GroupDetails srcGroup = groupsDB.getGroup(srcGroupId);
        GroupDetails destGroup = groupsDB.getGroup(destGroupId);
        if(srcGroup == null || destGroup == null) {
            handleError(response, session, prop, "datatable.error.unknown", "srcGroup OR destGroup not found");
            return null;
        }

        if(Constants.getBoolean("multiDomainEnabled") == true) {
            //Need to check if ids are domain safe
            if(domainName.equals(srcGroup.getDomainName()) == false || domainName.equals(destGroup.getDomainName()) == false) {
                handleError(response, session, prop, "admin.editor_dir.dontHavePermsForThisDir", "srcGroup OR destGroup belongs to another domain");
                return null;
            }
        }

        //Perms check for groups
        Identity user = UsersDB.getCurrentUser(request);
        if(GroupsDB.isGroupEditable(user,srcGroupId) == false || GroupsDB.isGroupEditable(user,destGroupId) == false) {
            handleError(response, session, prop, "admin.editor_dir.dontHavePermsForThisDir", "user have not right for group's");
            return null;
        }
        if (keepMirroring && !MirroringService.canKeepMirroring(user)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        if (isInSubtree(groupsDB, destGroup, srcGroupId) || isInSubtree(groupsDB, srcGroup, destGroupId)) {
            handleError(response, session, prop, "components.clone-structure.overlapping-folders", "Source and destination folders overlap");
            return null;
        }

        // Check for existing links before assigning any temporary IDs.
        if (!keepMirroring) {
            if (hasSyncIds(destGroupId)) {
                handleError(response, session, prop, "components.clone-structure.destination-mirrored", "Destination subtree contains sync IDs");
                return null;
            }
            if (GroupMirroringServiceV9.getSyncId(srcGroupId) < 1 && hasSyncIds(srcGroupId)) {
                handleError(response, session, prop, "components.clone-structure.source-mirrored", "Source subtree contains sync IDs");
                return null;
            }
        }

        //save parameters to requestBean to use in services
        RequestBean.addParameter("keepVirtualPath", ""+keepVirtualPath);
        // Replace raw parameter values with validated IDs; the String overload would append them.
        RequestBean.addParameter("srcGroupId", new String[]{String.valueOf(srcGroupId)});
        RequestBean.addParameter("destGroupId", new String[]{String.valueOf(destGroupId)});

        DocDB docDB = DocDB.getInstance();

        sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
        request.setAttribute("iconLink", "");
        request.setAttribute("dialogTitle", prop.getText("admin.clone.dialogTitle"));
        request.setAttribute("dialogDesc", prop.getText("admin.clone.dialogDesc")+ ".");
        request.getRequestDispatcher("/admin/layout_top_dialog.jsp").include(request, response);

        PrintWriter out = response.getWriter();
        out.println("<div class=\"padding10\">");
        out.println("<h2>"+prop.getText("components.clone.cloning_please_wait")+"</h2>");
        out.flush();
        println(out, prop.getText("components.clone.copy_dir") + ": " + srcGroupId + " -> " + destGroupId);

        // Scope the temporary mapping and clone behavior to this request while mirroring events run.
        List<SourceSyncId> temporarySyncIds = keepMirroring ? null : new ArrayList<>();
        Object originalConfig = RequestBean.getAttribute(CONFIG_KEY);
        RequestBean.setAttribute(CONFIG_KEY, getMirroringConfig(srcGroupId, destGroupId, domainName, keepMirroring));
        try {
            //Get all group's that belongs under source group (even with source group)
            List<GroupDetails> groups = groupsDB.getGroupsTree(srcGroupId, true, true);
            for(GroupDetails nextGroup : groups) {

                println(out, "<br/>"+prop.getText("components.clone.creating_dir") + ": " + nextGroup.getGroupIdName());

                //If group is present, set sync_id (if it's needed)
                setSyncId(nextGroup, domainName, temporarySyncIds);

                //Publish event -> fake GROUP editing, so creating clone action of group will be performed by MIRRORING logic
                (new WebjetEvent<GroupDetails>(nextGroup, WebjetEventType.AFTER_SAVE)).publishEvent();

                //Get all doc's (web pages) that belongs under current looped group
                List<DocDetails> groupDocs = docDB.getDocByGroup( nextGroup.getGroupId(), DocDB.ORDER_ID, true, -1, -1, false, false);
                for(DocDetails groupDoc : groupDocs) {

                    println(out, "&nbsp;&nbsp;&nbsp;" + prop.getText("components.clone.creating_page") + ": " + groupDoc.getDocId() + " " + groupDoc.getTitle());

                    //If doc is present, set sync_id (if it's needed)
                    setSyncId(groupDoc, temporarySyncIds);

                    //Publish event -> fake DOC editing, so creating clone action of doc will be performed by MIRRORING logic
                    (new WebjetEvent<DocDetails>(groupDoc, WebjetEventType.AFTER_SAVE)).publishEvent();
                }
            }
        } catch (Exception e) {
            Logger.error(e);
            println(out, "ERROR: "+e.getLocalizedMessage());
        } finally {
            // Restore the request context even if a mirroring event fails.
            RequestBean.setAttribute(CONFIG_KEY, originalConfig);
        }

        if (keepMirroring) {
            saveMirroringConfig(srcGroupId, destGroupId, domainName);
        } else {
            int failures = 0;
            for (List<SourceSyncId> batch : idBatches(temporarySyncIds)) {
                String condition = DB.getInCondition("group_id", batch.stream().map(SourceSyncId::groupId).distinct().toList())
                    + " AND " + DB.getInCondition("sync_id", batch.stream().map(SourceSyncId::syncId).toList());
                failures += clearCloneBatch(condition);
            }
            for (List<Integer> ids : groupIdBatches(destGroupId)) {
                failures += clearCloneBatch(DB.getInCondition("group_id", ids));
            }
            if (failures > 0) println(out, prop.getText("components.clone-structure.cleanup-incomplete"));
        }

        DocDB.getInstance(true);
        GroupsDB.getInstance(true);

        out.println("<br/><br/><hr/><strong>"+prop.getText("components.clone.done")+"</strong>");
        out.println("<script type='text/javascript'>window.opener.location.reload(); function Ok() {window.close();} </script>");
        out.print("</div>");
        request.getRequestDispatcher("/admin/layout_bottom_dialog.jsp").include(request, response);

		return null;
	}

    private static void handleError(HttpServletResponse response, HttpSession session, Prop prop, String errMsgKey, String debugMsg) throws IOException{
        session.setAttribute("err_msg", prop.getText(errMsgKey));
        response.sendRedirect("/components/clone_structure/clone_structure.jsp");
        Logger.debug(CloneStructureService.class, "cloneStructure() - " + debugMsg);
    }
}
