package sk.iway.iwcm.components.seo.rest;

import java.util.Date;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.seo.jpa.GooglePositionEntity;
import sk.iway.iwcm.components.seo.jpa.GooglePositionRepository;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.stat.rest.StatService;
import sk.iway.iwcm.system.datatable.Datatable;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;

@RestController
@RequestMapping("/admin/rest/seo/google-position")
@PreAuthorize("@WebjetSecurityService.hasPermission('cmp_seo')")
@Datatable
public class GooglePositionRestController extends DatatableRestControllerV2<GooglePositionEntity, Long> {

    private final GooglePositionRepository googlePositionRepository;
    private final ManagementKeywordsRepository keywords;

    public GooglePositionRestController(GooglePositionRepository googlePositionRepository, ManagementKeywordsRepository keywords) {
        super(googlePositionRepository);
        this.googlePositionRepository = googlePositionRepository;
        this.keywords = keywords;
    }

    private ManagementKeywordsEntity keyword(Integer id) {
        if (id == null || id < 1) return null;
        // Only the parent keyword has a domain ID.
        return keywords.findFirstByIdAndDomainId(id.longValue(), getDomainId()).orElse(null);
    }

    @Override
    public boolean beforeDelete(GooglePositionEntity entity) {
        return false;
    }

    @Override
    public boolean checkItemPerms(GooglePositionEntity entity, Long id) {
        return entity != null && keyword(entity.getKeywordId()) != null;
    }

    @Override
    public void beforeSave(GooglePositionEntity entity) {
        throwError("datatables.error.recordIsNotEditable");
    }

    @Override
    public Page<GooglePositionEntity> getAllItems(Pageable pageable) {
        int keywordId = Tools.getIntValue(getRequest().getParameter("keywordId"), -1);
        if (keyword(keywordId) == null) return new DatatablePageImpl<>(List.of());

        Date[] dateRangeArr = StatService.processDateRangeString(getRequest().getParameter("searchDayDate"));
        Page<GooglePositionEntity> items = googlePositionRepository.findAllByKeywordIdAndDayDateBetween(keywordId, dateRangeArr[0], dateRangeArr[1], pageable);
        return new DatatablePageImpl<>( items );
    }

    @Override
    public Page<GooglePositionEntity> searchItem(Map<String, String> params, Pageable pageable, GooglePositionEntity search) {
        return getAllItems(pageable);
    }

    @RequestMapping(
        value="/lineChartData", params={"keywordId", "dayDate"})
    @ResponseBody
    public Map<String, List<GooglePositionEntity>> getLineChartData(
                            @RequestParam("keywordId") Integer keywordId,
                            @RequestParam("dayDate") String stringRange) {
        ManagementKeywordsEntity seoKeyword = keyword(keywordId);
        if (seoKeyword == null) return Map.of();

        Date[] dateRangeArr = StatService.processDateRangeString(stringRange);
        String seriesName = seoKeyword.getName() + " ( " + seoKeyword.getDomain() + " )";
        return Map.of(seriesName, googlePositionRepository.findAllByKeywordIdAndDayDateBetween(
            keywordId, dateRangeArr[0], dateRangeArr[1], Pageable.unpaged(Sort.by("dayDate", "id"))).getContent());
    }

    @RequestMapping(value="/keywordTitle", params={"keywordId"}, produces = "text/plain;charset=UTF-8")
    public String getKeywordTitle(@RequestParam("keywordId") Integer keywordId) {
        ManagementKeywordsEntity keyword = keyword(keywordId);
        return keyword == null ? "" : keyword.getName();
    }
}
