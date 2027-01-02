package sk.iway.iwcm.components.seo.rest;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.doc.GroupsTreeScope;
import sk.iway.iwcm.components.seo.jpa.NumberKeywordsDTO;
import sk.iway.iwcm.stat.FilterHeaderDto;
import sk.iway.iwcm.stat.rest.StatService;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;

@RestController
@RequestMapping("/admin/rest/seo/number-keywords")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_seo')")
@Datatable
public class NumberKeywordsRestController extends DatatableRestControllerV2<NumberKeywordsDTO, Long> {

    @Autowired
    public NumberKeywordsRestController() {
        super(null);
    }

    @Override
    public Page<NumberKeywordsDTO> getAllItems(Pageable pageable) {
        FilterHeaderDto filter = StatService.processRequestToStatFilter(getRequest(), null, GroupsTreeScope.reporting(getUser()));
        DatatablePageImpl<NumberKeywordsDTO> page = new DatatablePageImpl<>( SeoService.getNumberKeywordsTableData(filter) );
        return page;
    }

    @Override
    public Page<NumberKeywordsDTO> searchItem(Map<String, String> params, Pageable pageable, NumberKeywordsDTO search) {
        FilterHeaderDto filter = StatService.processMapToStatFilter(params, null, getUser(), GroupsTreeScope.reporting(getUser()));
        DatatablePageImpl<NumberKeywordsDTO> page = new DatatablePageImpl<>(SeoService.getNumberKeywordsTableData(filter));
        return page;
    }

    @Override
    public void beforeSave(NumberKeywordsDTO entity) {
        throwError("datatables.error.recordIsNotEditable");
    }
}
