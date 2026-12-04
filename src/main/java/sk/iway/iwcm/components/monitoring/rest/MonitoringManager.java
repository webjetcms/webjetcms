package sk.iway.iwcm.components.monitoring.rest;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Page;

import sk.iway.iwcm.Constants;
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

}
