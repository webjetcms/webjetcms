package sk.iway.iwcm.components.monitoring.rest;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Page;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.monitoring.jpa.MonitoringEntity;
import sk.iway.iwcm.utils.IpAddressMatcher;

/**
 * Aggregates server monitoring samples by node and time interval.
 * The static access checks use separate IP address lists for monitoring pages and diagnostic URL parameters.
 */
public class MonitoringManager {

	private static final String DIAGNOSTIC_REFERER_ATTRIBUTE = MonitoringManager.class.getName() + ".trustedDiagnosticReferer";

	//Refences
	private MonitoringAggregator monitoringAggregator;

	/**
	 * Aggregates the supplied page of samples using an interval determined by the length of the date range.
	 * Aggregation can update the node names and timestamps of the supplied entities.
	 *
	 * @param data monitoring samples for the requested period
	 * @param fromDate start of the requested period
	 * @param toDate end of the requested period
	 */
    public MonitoringManager(Page<MonitoringEntity> data, Date fromDate, Date toDate) {
		this.monitoringAggregator = new MonitoringAggregator(data, fromDate, toDate);
	}

	/**
	 * Returns the peak monitoring values for each node and time interval represented in the supplied page.
	 *
	 * @return one monitoring record per node and interval, in unspecified order
	 */
	public List<MonitoringEntity> returnAggregatedData() {
		return monitoringAggregator.returnAggregatedData();
	}

	/**
	 * Checks the source address against the monitoring page configuration.
	 *
	 * @param remoteIp client IP address as seen by WebJET
	 * @return {@code true} if the address matches an entry in {@code serverMonitoringEnableIPs}
	 */
	public static boolean isIpAllowed(String remoteIp)
	{
		return IpAddressMatcher.matches(remoteIp, Constants.getString("serverMonitoringEnableIPs"));
	}

	/**
	 * Checks the source address against the diagnostic URL parameter configuration.
	 * An empty list disables these parameters for all clients.
	 *
	 * @param remoteIp client IP address as seen by WebJET
	 * @return {@code true} if the address matches an entry in {@code serverDebugEnableIPs}
	 */
	public static boolean isDebugIpAllowed(String remoteIp)
	{
		return IpAddressMatcher.matches(remoteIp, Constants.getString("serverDebugEnableIPs"));
	}

	/**
	 * Checks the request for log-level changes, performance details and cache bypass.
	 *
	 * @param request current HTTP request
	 * @return true if the client address is allowed and the Referer passes the XSRF check
	 */
	public static boolean isTrustedDebugRequest(HttpServletRequest request)
	{
		if (isDebugIpAllowed(Tools.getRemoteIP(request)) == false) return false;

		if (request.getAttribute(DIAGNOSTIC_REFERER_ATTRIBUTE) instanceof Boolean trustedReferer) {
			return trustedReferer;
		}

		boolean hasTrustedDiagnosticReferer = PathFilter.hasTrustedDiagnosticReferer(request);
		request.setAttribute(DIAGNOSTIC_REFERER_ATTRIBUTE, hasTrustedDiagnosticReferer);
		return hasTrustedDiagnosticReferer;
	}

	/**
	 * Checks whether the client may display component render times and script sources.
	 *
	 * @param request current HTTP request
	 * @return {@code true} if {@code _writePerfStat=true} was requested from an allowed debug address with a trusted Referer
	 */
	public static boolean isWritePerfStatEnabled(HttpServletRequest request)
	{
		boolean writePerfStatRequested = "true".equals(request.getParameter("_writePerfStat"));
		if (writePerfStatRequested) {
			return isTrustedDebugRequest(request);
		}
		return false;
	}

	/**
	 * Checks whether the client may bypass the component cache for this request.
	 *
	 * @param request current HTTP request
	 * @return {@code true} if {@code _disableCache=true} was requested from an allowed debug address with a trusted Referer
	 */
	public static boolean isCacheBypassEnabled(HttpServletRequest request)
	{
		boolean disableCacheRequested = "true".equals(request.getParameter("_disableCache"));
		if (disableCacheRequested) {
			return isTrustedDebugRequest(request);
		}
		return false;
	}

}
