package sk.iway.iwcm.components.banner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

import java.util.Date;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.iwcm.test.BaseWebjetTest;

class BannerStatRestControllerTest extends BaseWebjetTest {
    @ParameterizedTest
    @ValueSource(strings = {"views", "clicks"})
    void detailChartOnlyReadsBannersInTheCurrentDomain(String type) {
        var repository = mock(BannerRepository.class);
        var controller = new BannerStatRestController(repository);
        when(repository.findFirstByIdAndDomainId(12L, 7)).thenReturn(Optional.of(new BannerBean()));
        try (var domain = mockStatic(CloudToolsForCore.class); var stats = mockStatic(BannerDB.class)) {
            domain.when(CloudToolsForCore::getDomainId).thenReturn(7);
            assertTrue(controller.getDetailLineChartData(13, "", type).isEmpty());
            verify(repository).findFirstByIdAndDomainId(13L, 7);
            stats.verifyNoInteractions();

            Map<String, Map<Date, Number>> series = Map.of("banner", Map.of(new Date(), 4));
            stats.when(() -> BannerDB.getBannerStatViewsTimeData(any(), any(), eq(12))).thenReturn(series);
            stats.when(() -> BannerDB.getBannerStatClicksTimeData(any(), any(), eq(12))).thenReturn(series);
            var point = controller.getDetailLineChartData(12, "", type).get("banner").get(0);
            assertEquals(4, "views".equals(type) ? point.getStatViews() : point.getStatClicks());
        }
    }
}
