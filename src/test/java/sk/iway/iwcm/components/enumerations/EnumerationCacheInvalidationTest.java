package sk.iway.iwcm.components.enumerations;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import java.util.HashMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.components.enumerations.model.EnumerationDataBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationDataRepository;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeBean;
import sk.iway.iwcm.components.enumerations.model.EnumerationTypeRepository;
import sk.iway.iwcm.components.enumerations.rest.EnumerationDataRestController;
import sk.iway.iwcm.components.enumerations.rest.EnumerationTypeRestController;
import sk.iway.iwcm.system.datatable.settings.customfields.jpa.CustomFieldsRepository;
import sk.iway.iwcm.test.BaseWebjetTest;

/**
 * The administration saves enumerations through repositories, not through
 * {@link EnumerationDataDB#saveEnumerationData(EnumerationDataBean)}. The REST controllers must
 * therefore drop the items cached by {@link EnumerationDataDB}, otherwise
 * {@link EnumerationDataDB#getEnumerationDataById(int)} returns the old value for up to 8 hours.
 */
class EnumerationCacheInvalidationTest extends BaseWebjetTest {

    private static final String CACHE_KEY = "enumerationsBeans";

    private final EnumerationDataRepository dataRepository = mock(EnumerationDataRepository.class);
    private final EnumerationTypeRepository typeRepository = mock(EnumerationTypeRepository.class);

    @AfterEach
    void removeCachedItems() {
        Cache.getInstance().removeObject(CACHE_KEY);
    }

    @Test
    void clearCacheRemovesCachedItems() {
        fillCache();
        EnumerationDataDB.clearCache();
        assertNull(Cache.getInstance().getObject(CACHE_KEY));
    }

    @Test
    void savingOrDeletingAnItemClearsTheCache() {
        EnumerationDataRestController controller = new EnumerationDataRestController(dataRepository, typeRepository);
        EnumerationDataBean item = new EnumerationDataBean();

        fillCache();
        controller.afterSave(item, item);
        assertNull(Cache.getInstance().getObject(CACHE_KEY), "after save");

        fillCache();
        controller.afterDelete(item, 1);
        assertNull(Cache.getInstance().getObject(CACHE_KEY), "after delete");
    }

    @Test
    void savingOrDeletingATypeClearsTheCache() {
        EnumerationTypeRestController controller = new EnumerationTypeRestController(typeRepository, dataRepository, mock(CustomFieldsRepository.class));
        EnumerationTypeBean type = new EnumerationTypeBean();
        type.setId(1L);

        fillCache();
        controller.afterSave(type, type);
        assertNull(Cache.getInstance().getObject(CACHE_KEY), "after save");

        fillCache();
        controller.afterDelete(type, 1);
        assertNull(Cache.getInstance().getObject(CACHE_KEY), "after delete");
    }

    private static void fillCache() {
        Cache.getInstance().setObjectSeconds(CACHE_KEY, new HashMap<Integer, EnumerationDataBean>(), 60, true);
        assertNotNull(Cache.getInstance().getObject(CACHE_KEY));
    }
}
