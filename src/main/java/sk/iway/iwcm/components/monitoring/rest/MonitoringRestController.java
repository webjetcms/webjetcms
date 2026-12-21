package sk.iway.iwcm.components.monitoring.rest;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.monitoring.jpa.MonitoringActualBean;
import sk.iway.iwcm.components.monitoring.jpa.MonitoringEntity;
import sk.iway.iwcm.components.monitoring.jpa.MonitoringRepository;
import sk.iway.iwcm.stat.rest.StatService;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;

/**
 * REST sluzba pre vratenie hodnot aktualneho stavu monitoringu
 */
@RestController
@RequestMapping("/admin/rest/monitoring")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_server_monitoring')")
public class MonitoringRestController extends DatatableRestControllerV2<MonitoringEntity, Long>{

    // DataTables sends "from", "-to" or "from-to" after the range prefix.
    private static final Pattern DATE_RANGE = Pattern.compile("daterange:(?:[0-9]{0,15}-)?[0-9]{1,15}");
    private static final Pattern ID_RANGE = Pattern.compile("range:(?:[0-9]{0,19}-)?[0-9]{1,19}");

    private final MonitoringRepository monitoringRepository;

    @Autowired
    public MonitoringRestController(MonitoringRepository monitoringRepository) {
        super(monitoringRepository);
        this.monitoringRepository = monitoringRepository;
    }

    @Override
    public void beforeSave(MonitoringEntity entity) {
        throwError("datatables.error.recordIsNotEditable");
    }

    @Override
    public Page<MonitoringEntity> getAllItems(Pageable pageable) {
        return monitoringRepository.findAll(pageable);
    }

    @Override
    public Page<MonitoringEntity> searchItem(Map<String, String> params, Pageable pageable, MonitoringEntity search) {
        Map<String, String> columns = new HashMap<>();
        getSearchProperties(params, columns, new BeanWrapperImpl(search), null, false);

        // The shared numeric matcher skips invalid IDs, which would broaden the search.
        String id = columns.get("id");
        if (id != null && !ID_RANGE.matcher(id).matches()) {
            long recordId = Tools.getLongValue(id, -1);
            if (recordId <= 0) return Page.empty(pageable);
            columns.put("id", Long.toString(recordId));
        }

        String period = columns.remove("dayDate");
        // Only a filtered export includes searchDayDate. The exporter also sends searchdayDate for "All data".
        if (isExporting()) period = params.get("searchDayDate");
        boolean forChart = "true".equals(params.get("pagination"));
        Specification<MonitoringEntity> filters = getSearchConditions(columns, params, search);
        if (!forChart && Tools.isEmpty(period)) return monitoringRepository.findAll(filters, pageable);

        // A date picker can submit NaN for an incomplete or invalid date.
        if (Tools.isNotEmpty(period) && !DATE_RANGE.matcher(period).matches()) {
            return Page.empty(pageable);
        }
        Date[] range = StatService.processDateRangeString(period);
        // Include both bounds. StatService treats a midnight end as the whole final day.
        filters = filters.and((root, query, builder) -> builder.between(root.get("dayDate"), range[0], range[1]));
        Page<MonitoringEntity> records = monitoringRepository.findAll(filters, pageable);
        if (forChart) {
            MonitoringManager manager = new MonitoringManager(records, range[0], range[1]);
            return new DatatablePageImpl<>(manager.returnAggregatedData());
        }
        return records;
    }

    @RequestMapping("/actual")
    public MonitoringActualBean getActualValues() {
        MonitoringActualBean actual = new MonitoringActualBean();
        return actual;
    }
}
