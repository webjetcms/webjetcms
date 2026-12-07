package sk.iway.iwcm.system.cluster;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.database.SimpleQuery;

/**
 *  ClusterDB.java - objekt pre podporu clustra
 *  riesi primarne refreshovanie instancii objektov na jednotlivych nodoch
 *
 *@Title        webjet4
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2008
 *@author       $Author: jeeff $
 *@version      $Revision: 1.5 $
 *@created      Date: 17.11.2008 16:24:56
 *@modified     $Date: 2010/01/28 15:40:03 $
 */
public class ClusterDB
{
	private static final String INSERT_REFRESH = "INSERT INTO cluster_refresher (node_name, class_name, refresh_time, node_source) VALUES (?, ?, ?, ?)";
	private static final String INSTANCE_ID = UUID.randomUUID().toString();

	protected ClusterDB() {
		//utility class
	}

	/** Labels the sending instance with up to 16 characters of its node name and its full UUID. */
	static String getNodeSource(String nodeName) {
		if (Tools.isEmpty(nodeName)) return null;
		int end = Math.min(nodeName.length(), 16);
		if (Character.isHighSurrogate(nodeName.charAt(end - 1))) end--;
		return nodeName.substring(0, end) + ":" + INSTANCE_ID;
	}

	/**
	 * Poznaci do databazy informaciu o refreshi objektu (=ziskanie getInstance())
	 * @param clas
	 */
	public static void addRefresh(Class<?> clas)
	{
		addRefresh(clas, (Long)null);
	}

	public static void addRefresh(Class<?> clas, Long id)
	{
		String className = clas.getName();
		addRefresh(className, id);
	}

	/**
	 * Poznaci do databazy informaciu o refreshi objektu (=ziskanie getInstance())
	 * @param className
	 */
	public static void addRefresh(String className)
	{
		addRefresh(className, (Long)null);
	}

	/**
	 * Poznaci do databazy informaciu o refreshi objektu/zaznamu v DB
	 * @param className - trieda
	 * @param id - id zaznamu alebo NULL pre refresh celej triedy
	 */
	public static void addRefresh(String className, Long id)
	{
		//kontrola thread name na refresher thread
		Logger.debug(ClusterDB.class, "thread: " + Thread.currentThread().getName());
		if (ClusterRefresher.THREAD_NAME.equals(Thread.currentThread().getName())) return;

		String key = id == null ? className : className + "-" + id;
		if (PageImportCache.deferRefresh(key)) return;
		String clusterMyNodeName = Constants.getString("clusterMyNodeName");
		String clusterNames = Constants.getString("clusterNames");
		if (Tools.isEmpty(clusterNames) || Tools.isEmpty(clusterMyNodeName)) return;

		try
		{
			Timestamp t = new Timestamp(Tools.getNow());

			SimpleQuery query = new SimpleQuery();

			for (String nodeName : getClusterNodeNames())
			{
				if (nodeName.equalsIgnoreCase(clusterMyNodeName)) continue;

				query.execute(INSERT_REFRESH, nodeName, key, t, getNodeSource(clusterMyNodeName));
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
	}

	/**
	 * Adds a request to run a cron task on its configured cluster node or node group.
	 * @param configuredNode configured node name, all, all-admin or all-public
	 * @param taskId cron task ID
	 * @return true when all cluster requests were stored successfully
	 */
	public static boolean addCronTask(String configuredNode, Long taskId)
	{
		String clusterNames = Constants.getString("clusterNames");
		String clusterMyNodeName = Constants.getString("clusterMyNodeName");
		if (Tools.isEmpty(clusterNames) || Tools.isEmpty(clusterMyNodeName) || taskId == null || taskId.longValue() < 1) return false;

		try
		{
			CronTaskClusterCommand command = CronTaskClusterCommand.create(configuredNode, taskId.longValue());
			List<String> targetNodes = command.resolveTargetNodes(clusterNames);
			if (targetNodes.isEmpty()) return false;

			Timestamp timestamp = new Timestamp(Tools.getNow());
			List<String> sqlCommands = new ArrayList<>();
			List<Object[]> sqlParameters = new ArrayList<>();

			for (String nodeName : targetNodes)
			{
				sqlCommands.add(INSERT_REFRESH);
				sqlParameters.add(new Object[] {nodeName, command.encode(), timestamp, getNodeSource(clusterMyNodeName)});
			}

			return new SimpleQuery().executeInTransaction(sqlCommands, sqlParameters);
		}
		catch (Exception ex)
		{
			Logger.error(ClusterDB.class, ex);
			return false;
		}
	}

	/**
	 * Delete data from cluster_refresher table where class_name starts with given string
	 * It is usseful when we want to remove old refresh requests for the same object
	 * @param className
	 */
	public static void deleteStartsWith(String className) {
		try
		{
			SimpleQuery query = new SimpleQuery();
			query.execute("DELETE FROM cluster_refresher WHERE class_name LIKE ?", className + "%");
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
	}

	public static void addRefreshClusterMonitoring(String nodeName, Class<?> clas) {
		//Before refresh delete all data's

		//delete cluster monitoring data
		new SimpleQuery().execute("DELETE FROM cluster_monitoring WHERE node = ?", nodeName);

		//ask for refresh
		String className = clas.getName();
		SimpleQuery query = new SimpleQuery();
		String clusterMyNodeName = Constants.getString("clusterMyNodeName");
		query.execute(INSERT_REFRESH, nodeName, className, new Timestamp(Tools.getNow()), getNodeSource(clusterMyNodeName));
	}

	/**
	 * Vymaze info o refreshoch pre aktualny objekt po inicializacii systemu
	 */
	public static void cleanup()
	{
		try
		{
			String clusterMyNodeName = Constants.getString("clusterMyNodeName");
			if (Tools.isEmpty(clusterMyNodeName)) return;

			if (Constants.getBoolean("luceneIncrementalDocumentIndexing"))
			{
				// Retain document IDs needed to update the persistent local index after restart.
				new SimpleQuery().execute("DELETE FROM cluster_refresher WHERE node_name=? AND (class_name IS NULL OR class_name NOT LIKE ?)",
						clusterMyNodeName, "sk.iway.iwcm.doc.DocDB-%");
			}
			else
			{
				new SimpleQuery().execute("DELETE FROM cluster_refresher WHERE node_name=?", clusterMyNodeName);
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
	}

	public static boolean isServerRunningInClusterMode()
	{
		if(Tools.isEmpty(Constants.getString("clusterMyNodeName")))
			return false;
		String clusterNames = Constants.getString("clusterNames");
		if (Tools.isEmpty(clusterNames))
			return false;

		if ("auto".equalsIgnoreCase(clusterNames)) return true;

		return getClusterNodeNames().size() > 1;
	}

	public static List<String> getClusterNodeNames()
	{
		String clusterNames = Constants.getString("clusterNames");

		String[] nodesAsArray = Tools.getTokens(clusterNames, ",");
		return new ArrayList<>(Arrays.asList(nodesAsArray));
	}

	/**
	 * Vrati zoznam nodov expandnutych pre rezim auto (napr. pre vyber nodu v monitoringu)
	 * expand sa robi distinct selectom z databazy za posledny mesiac
	 * @return
	 */
	public static List<String> getClusterNodeNamesExpandedAuto()
	{
		return getClusterNodeNamesExpandedAuto(0);
	}

	public static List<String> getClusterNodeNamesExpandedAuto(long dateFrom)
	{
		String clusterNames = Constants.getString("clusterNames");

		if ("auto".equalsIgnoreCase(clusterNames))
		{
			if (dateFrom < 1)
			{
				Calendar cal = Calendar.getInstance();
				cal.add(Calendar.MONTH, -1);
				cal.set(Calendar.HOUR_OF_DAY, 0);
				cal.set(Calendar.MINUTE, 0);
				cal.set(Calendar.SECOND, 0);
				cal.set(Calendar.MILLISECOND, 0);
				dateFrom = cal.getTimeInMillis();
			}

			//Logger.debug(ClusterDB.class, "Getting cluster node names from date "+Tools.formatDateTimeSeconds(dateFrom));

			Cache c = Cache.getInstance();
			String CACHE_KEY = "ClusterDB.autoNames-"+dateFrom;
			@SuppressWarnings("unchecked")
			List<String> names = (List<String>)c.getObject(CACHE_KEY);
			if (names != null) return names;

			names = new SimpleQuery().forListString("SELECT DISTINCT node_name FROM monitoring WHERE date_insert>?", new Timestamp(dateFrom));

			List<String> currentValues = new SimpleQuery().forListString("SELECT DISTINCT cluster_node FROM crontab");
			for (String node : currentValues) {
				if ("all".equals(node) || Tools.isEmpty(node)) continue;
				if (names.contains(node)==false) names.add(node);
			}

			Collections.sort(names);

			c.setObjectSeconds(CACHE_KEY, names, 5*60, true);
			return names;
		}

		String[] nodesAsArray = Tools.getTokens(clusterNames, ",");
		return new ArrayList<>(Arrays.asList(nodesAsArray));
	}

	public static boolean isPublicNode() {
        String nodeType = Constants.getString("clusterMyNodeType");
        if (Tools.isEmpty(nodeType)) {
            return false;
        }
        return "public".equalsIgnoreCase(nodeType);
    }
}
