package sk.iway.iwcm.components.monitoring.rest;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Page;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.monitoring.jpa.MonitoringEntity;
import sk.iway.iwcm.utils.IpAddressMatcher;

public class MonitoringManager {

	//Refences
	private MonitoringAggregator monitoringAggregator;

    public MonitoringManager(Page<MonitoringEntity> data, Date fromDate, Date toDate) {
		this.monitoringAggregator = new MonitoringAggregator(data, fromDate, toDate);
	}

	public List<MonitoringEntity> returnAggregatedData() {
		return monitoringAggregator.returnAggregatedData();
	}

	public static boolean isIpAllowed(String remoteIp)
	{
		return IpAddressMatcher.matches(remoteIp, Constants.getString("serverMonitoringEnableIPs"));
	}

	/** Checks whether the request can display component timings and script sources. */
	public static boolean isWritePerfStatEnabled(HttpServletRequest request)
	{
		return isDiagnosticFlagEnabled(request, "_writePerfStat");
	}

	/** Checks whether the request may bypass the component cache. */
	public static boolean isCacheBypassEnabled(HttpServletRequest request)
	{
		return isDiagnosticFlagEnabled(request, "_disableCache");
	}

	private static boolean isDiagnosticFlagEnabled(HttpServletRequest request, String parameter)
	{
		return "true".equals(request.getParameter(parameter)) && isIpAllowed(Tools.getRemoteIP(request));
	}

}
