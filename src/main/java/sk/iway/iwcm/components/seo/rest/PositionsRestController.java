package sk.iway.iwcm.components.seo.rest;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;

@RestController
@RequestMapping("/admin/rest/seo/positions")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_seo')")
@Datatable
public class PositionsRestController extends DatatableRestControllerV2<ManagementKeywordsEntity, Long> {
    public PositionsRestController(ManagementKeywordsRepository keywords) {
        super(keywords);
    }

    @Override
    public void beforeSave(ManagementKeywordsEntity entity) {
        throwError("datatables.error.recordIsNotEditable");
    }

    @Override
    public boolean beforeDelete(ManagementKeywordsEntity entity) {
        return false;
    }
}
