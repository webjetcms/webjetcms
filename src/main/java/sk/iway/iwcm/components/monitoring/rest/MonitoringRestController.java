package sk.iway.iwcm.components.monitoring.rest;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

        boolean forChart = "true".equals(params.get("pagination"));
        if (!forChart && !params.containsKey("searchDayDate")) {
            // "All data" drops the column search but the exporter still sends the external period.
            if (isExporting()) params.remove("searchdayDate");
            return super.searchItem(params, pageable, search);
        }

        Map<String, String> columns = new HashMap<>();
        getSearchProperties(params, columns, new BeanWrapperImpl(search), null, false);
        // Monitoring ranges include the exact end time selected above the charts.
        Date[] range = StatService.processDateRangeString(columns.remove("dayDate"));
        Specification<MonitoringEntity> filters = getSearchConditions(columns, params, search)
            .and((root, query, builder) -> builder.between(root.get("dayDate"), range[0], range[1]));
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
