package sk.iway.iwcm.system.datatable;

import org.eclipse.persistence.jpa.JpaEntityManager;
import org.eclipse.persistence.queries.ReadAllQuery;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.mock.web.MockServletContext;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.WebDataBinder;

import ch.qos.logback.classic.Level;
import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.admin.upload.UploadSpringConfig;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.skills.AiSkillEntity;
import sk.iway.iwcm.components.ai.skills.AiSkillRepository;
import sk.iway.iwcm.components.ai.skills.AiSkillRestController;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditor;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumnEditorAttr;
import sk.iway.iwcm.system.datatable.spring.DomainIdRepository;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TestRequest;
import sk.iway.spring.SpringApplication;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.Serializable;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Query;
import jakarta.persistence.RollbackException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

/**
 * Test REST controller methods
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {SpringApplication.class, UploadSpringConfig.class})
@WebAppConfiguration
class DatatableRestControllerV2Test extends BaseWebjetTest {

    RestControllerMock controller = new RestControllerMock();

    @Autowired
	private Validator validator;

    @BeforeEach
    public void setUp() {
        controller.resetCounters();
    }

    @BeforeAll
    public void setup() {
        Logger.setLevel(Level.ERROR);
        Logger.setLevel("sk.iway.basecms", Level.DEBUG);
        Logger.setLevel("sk.iway.iwcm.admin.upload", Level.TRACE);

        Constants.setServletContext(new MockServletContext("Webjet"){
            @Override
            public String getRealPath(@NonNull String path)
            {
                String basePath = System.getProperty("webjetTestBasepath");
                if (Tools.isEmpty(basePath)) {
                    basePath = "./src/main/webapp";
                }
                return new File(new File(basePath), path).getAbsolutePath();
            }
        });

        controller.setValidator(validator);
        TestRequest request = new TestRequest();
        controller.setRequest(request);
    }

    @Test
    void testEdit() {
        Object entity = new Object();
        Long id = 1L;

        // Call the REST method that triggers beforeSave and afterSave
        controller.edit(id, entity);

        // Verify that beforeSave and afterSave were called ONLY once
        assertEquals(1, controller.getBeforeSaveCounter(), "beforeSave should be called once");
        assertEquals(1, controller.getAfterSaveCounter(), "afterSave should be called once");
    }

    @Test
    void testAdd() {
        // Create a mock entity and ID
        Object entity = new Object();

        // Call the REST method that triggers beforeSave and afterSave
        controller.add(entity);

        // Verify that beforeSave and afterSave were called ONLY once
        assertEquals(1, controller.getBeforeSaveCounter(), "beforeSave should be called once");
        assertEquals(1, controller.getAfterSaveCounter(), "afterSave should be called once");
    }

    @Test
    void testAddClearsInheritedGeneratedIdBeforeSave() {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        AtomicReference<Long> idAtSave = new AtomicReference<>();
        when(repository.save(any())).thenAnswer(invocation -> {
            GeneratedIdTestEntity entity = invocation.getArgument(0);
            idAtSave.set(entity.getRecordId());
            return new GeneratedIdTestEntity(123L, entity.getName());
        });

        AtomicReference<Long> idSeenByBeforeSave = new AtomicReference<>();
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                createGeneratedIdController(repository, idSeenByBeforeSave);
        GeneratedIdTestEntity submitted = new GeneratedIdTestEntity(999L, "new record");

        GeneratedIdTestEntity saved = generatedIdController.add(submitted).getBody();

        verify(repository).save(any());
        assertNull(idSeenByBeforeSave.get(), "Controller hooks must not see a client-provided generated ID");
        assertNull(idAtSave.get(), "A generated body ID must not turn create into JPA merge");
        assertEquals(123L, saved.getRecordId());
    }

    @Test
    void testAddAllowsExplicitLegacyGeneratedIdOptOut() {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        AtomicReference<Long> idAtSave = new AtomicReference<>();
        when(repository.save(any())).thenAnswer(invocation -> {
            GeneratedIdTestEntity entity = invocation.getArgument(0);
            idAtSave.set(entity.getRecordId());
            return entity;
        });

        DatatableRestControllerV2<GeneratedIdTestEntity, Long> legacyController =
                new DatatableRestControllerV2<>(repository) {
                    @Override
                    protected boolean allowGeneratedIdOnCreate(GeneratedIdTestEntity entity) {
                        return true;
                    }
                };
        legacyController.setValidator(validator);
        legacyController.setRequest(controller.getRequest());

        legacyController.add(new GeneratedIdTestEntity(999L, "legacy update"));

        assertEquals(999L, idAtSave.get());
    }

    @Test
    void testAddPreservesAssignedId() {
        @SuppressWarnings("unchecked")
        JpaRepository<AssignedIdTestEntity, Long> repository = mock(JpaRepository.class);
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DatatableRestControllerV2<AssignedIdTestEntity, Long> assignedIdController =
                new DatatableRestControllerV2<>(repository) {};
        assignedIdController.setValidator(validator);
        assignedIdController.setRequest(controller.getRequest());

        AssignedIdTestEntity submitted = new AssignedIdTestEntity(999L);
        assignedIdController.add(submitted);

        assertEquals(999L, submitted.getRecordId(), "Application-assigned IDs must stay backwards compatible");
    }

    @Test
    void testEditorCreateClearsGeneratedIdForNewAndDuplicatedRows() {
        assertEditorCreateClearsGeneratedId(-1L);
        assertEditorCreateClearsGeneratedId(999L);
    }

    @Test
    void testEditRejectsDifferentPositiveBodyIdBeforeHooks() {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        AtomicReference<Long> idSeenByBeforeSave = new AtomicReference<>();
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                createGeneratedIdController(repository, idSeenByBeforeSave);

        GeneratedIdTestEntity submitted = new GeneratedIdTestEntity(999L, "attacker value");

        assertThrows(ConstraintViolationException.class, () -> generatedIdController.edit(123L, submitted));
        assertNull(idSeenByBeforeSave.get(), "Mismatched ID must be rejected before controller hooks");
        verify(repository, never()).save(any());
    }

    @Test
    void testEditorEditRejectsDifferentPositiveBodyId() {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                createGeneratedIdController(repository);

        DatatableRequest<Long, GeneratedIdTestEntity> request = new DatatableRequest<>();
        request.setAction("edit");
        request.setData(Map.of(123L, new GeneratedIdTestEntity(999L, "attacker value")));

        assertThrows(ConstraintViolationException.class,
                () -> generatedIdController.handleEditor(generatedIdController.getRequest(), request));
        verify(repository, never()).save(any());
    }

    @Test
    void testDeleteRejectsDifferentPositiveBodyId() {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                createGeneratedIdController(repository);

        assertThrows(ConstraintViolationException.class,
                () -> generatedIdController.delete(123L, new GeneratedIdTestEntity(999L, "attacker value")));

        verify(repository, never()).delete(any());
    }

    @Test
    void testEditUsesPathIdForOlderPayloadWithoutId() {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        GeneratedIdTestEntity original = new GeneratedIdTestEntity(123L, "old value");
        when(repository.existsById(123L)).thenReturn(true);
        when(repository.findById(123L)).thenReturn(Optional.of(original));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AtomicReference<Long> idSeenByBeforeSave = new AtomicReference<>();
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                createGeneratedIdController(repository, idSeenByBeforeSave);
        GeneratedIdTestEntity submitted = new GeneratedIdTestEntity(null, "new value");

        generatedIdController.edit(123L, submitted);

        assertEquals(123L, submitted.getRecordId());
        assertEquals(123L, idSeenByBeforeSave.get(), "Hooks must see the server-authoritative path ID");
        assertEquals(123L, original.getRecordId());
        assertEquals("new value", original.getName());
    }

    @Test
    void testCopyEntityIntoOriginalNeverCopiesJpaIdentifiers() {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                createGeneratedIdController(repository);
        GeneratedIdTestEntity original = new GeneratedIdTestEntity(123L, "old value");

        generatedIdController.copyEntityIntoOriginal(
                new GeneratedIdTestEntity(999L, "new value"), original);

        assertEquals(123L, original.getRecordId());
        assertEquals("new value", original.getName());

        @SuppressWarnings("unchecked")
        JpaRepository<EmbeddedIdTestEntity, Long> embeddedRepository = mock(JpaRepository.class);
        DatatableRestControllerV2<EmbeddedIdTestEntity, Long> embeddedController =
                new DatatableRestControllerV2<>(embeddedRepository) {};
        EmbeddedTestId originalId = new EmbeddedTestId(1L, 2L);
        EmbeddedIdTestEntity embeddedOriginal = new EmbeddedIdTestEntity(originalId, "old value");

        embeddedController.copyEntityIntoOriginal(
                new EmbeddedIdTestEntity(new EmbeddedTestId(9L, 9L), "new value"), embeddedOriginal);

        assertEquals(originalId, embeddedOriginal.getRecordId());
        assertEquals("new value", embeddedOriginal.getName());
    }

    @Test
    void testCopyEntityIntoOriginalCopiesNullForNumbersAndDates() {
        @SuppressWarnings("unchecked")
        JpaRepository<NullMergeTestEntity, Long> repository = mock(JpaRepository.class);
        DatatableRestControllerV2<NullMergeTestEntity, Long> mergeController =
                new DatatableRestControllerV2<>(repository) {};
        NullMergeTestEntity original = createMergeTestEntity();

        mergeController.copyEntityIntoOriginal(new NullMergeTestEntity(), original);

        assertNull(original.getNumberValue());
        assertNull(original.getDateValue());
        assertNull(original.getSqlDateValue());
        assertNull(original.getLocalDateValue());
        assertNull(original.getLocalDateTimeValue());
        assertNull(original.getMappedNumberValue());
        assertNull(original.getMappedDateValue());
        assertNull(original.getForcedNumberValue());
        assertNull(original.getForcedDateValue());
        assertEquals(20, original.getTextNumberValue());
        assertEquals(30, original.getNumberOptOutValue());
        assertEquals(new Date(1000), original.getDateOptOutValue());
        assertEquals(50, original.getHiddenNumberValue());
        assertEquals(new Date(1000), original.getDisabledDateValue());

        NullMergeTestEntity submitted = new NullMergeTestEntity();
        submitted.setNumberValue(40);
        mergeController.copyEntityIntoOriginal(submitted, original);

        assertEquals(40, original.getNumberValue());
    }

    @Test
    void testImportPreservesOmittedNumbersAndDatesUnlessExplicitlyOverridden() {
        NullMergeTestEntity original = createMergeTestEntity();

        try {
            //Mapped fields must use annotation.data rather than their Java field names.
            editImportedFields(original, Set.of("textNumberValue", "mappedNumberValue", "mappedDateValue"));
        } finally {
            controller.getOne(-1L);
        }

        assertEquals(10, original.getNumberValue());
        assertEquals(new Date(1000), original.getDateValue());
        assertEquals(java.sql.Date.valueOf("2026-09-28"), original.getSqlDateValue());
        assertEquals(LocalDate.of(2026, 9, 28), original.getLocalDateValue());
        assertEquals(LocalDateTime.of(2026, 9, 28, 10, 30), original.getLocalDateTimeValue());
        assertEquals(60, original.getMappedNumberValue());
        assertEquals(new Date(1000), original.getMappedDateValue());
        assertEquals(40, original.getTextNumberValue());
        assertNull(original.getForcedNumberValue());
        assertNull(original.getForcedDateValue());
    }

    @Test
    void testImportCopiesNullForIncludedNumbersAndDates() {
        NullMergeTestEntity original = createMergeTestEntity();

        try {
            editImportedFields(original, Set.of("numberValue", "dateValue", "sqlDateValue", "localDateValue",
                    "localDateTimeValue", "mappedNumber", "mappedDate", "numberOptOutValue", "dateOptOutValue",
                    "hiddenNumberValue", "disabledDateValue"));
        } finally {
            controller.getOne(-1L);
        }

        assertNull(original.getNumberValue());
        assertNull(original.getDateValue());
        assertNull(original.getSqlDateValue());
        assertNull(original.getLocalDateValue());
        assertNull(original.getLocalDateTimeValue());
        assertNull(original.getMappedNumberValue());
        assertNull(original.getMappedDateValue());
        assertEquals(30, original.getNumberOptOutValue());
        assertEquals(new Date(1000), original.getDateOptOutValue());
        assertEquals(50, original.getHiddenNumberValue());
        assertEquals(new Date(1000), original.getDisabledDateValue());
    }

    @Test
    void testImportWithoutColumnMetadataPreservesNumbersAndDates() {
        NullMergeTestEntity original = createMergeTestEntity();

        try {
            editImportedFields(original, null);
        } finally {
            controller.getOne(-1L);
        }

        assertEquals(10, original.getNumberValue());
        assertEquals(new Date(1000), original.getDateValue());
        assertEquals(java.sql.Date.valueOf("2026-09-28"), original.getSqlDateValue());
        assertEquals(LocalDate.of(2026, 9, 28), original.getLocalDateValue());
        assertEquals(LocalDateTime.of(2026, 9, 28, 10, 30), original.getLocalDateTimeValue());
    }

    @Test
    void testImportUsesCommonColumnsAcrossRows() {
        @SuppressWarnings("unchecked")
        JpaRepository<NullMergeTestEntity, Long> repository = mock(JpaRepository.class);
        NullMergeTestEntity first = createMergeTestEntity();
        NullMergeTestEntity second = createMergeTestEntity();
        when(repository.existsById(1L)).thenReturn(true);
        when(repository.existsById(2L)).thenReturn(true);
        when(repository.findById(1L)).thenReturn(Optional.of(first));
        when(repository.findById(2L)).thenReturn(Optional.of(second));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DatatableRestControllerV2<NullMergeTestEntity, Long> mergeController =
                new DatatableRestControllerV2<>(repository) {};
        TestRequest request = new TestRequest("", "/admin/rest/null-merge/editor");
        mergeController.setRequest(request);
        mergeController.setValidator(validator);

        Map<Long, NullMergeTestEntity> data = new LinkedHashMap<>();
        data.put(1L, new NullMergeTestEntity());
        data.put(2L, new NullMergeTestEntity());

        DatatableRequest<Long, NullMergeTestEntity> datatableRequest = new DatatableRequest<>();
        datatableRequest.setAction("edit");
        datatableRequest.setData(data);
        datatableRequest.setDztotalchunkcount(1);
        datatableRequest.setImportedColumns(Set.of("numberValue"));
        try {
            mergeController.initBinder(request, new WebDataBinder(datatableRequest));
            mergeController.handleEditor(request, datatableRequest);
        } finally {
            controller.getOne(-1L);
        }

        assertNull(first.getNumberValue());
        assertNull(second.getNumberValue());
        assertEquals(new Date(1000), first.getDateValue());
        assertEquals(new Date(1000), second.getDateValue());
    }

    @Test
    void testImportReportsSkippedRowsAfterFailedAndSuccessfulLookups() {
        @SuppressWarnings("unchecked")
        JpaRepository<AssignedIdTestEntity, Long> repository = mock(JpaRepository.class);
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        DatatableRestControllerV2<AssignedIdTestEntity, Long> importer = new DatatableRestControllerV2<>(repository) {
            @Override
            public List<AssignedIdTestEntity> findItemBy(String propertyName, AssignedIdTestEntity entity) {
                return List.of(entity);
            }

            @Override
            public AssignedIdTestEntity getOneItem(long id) {
                if (id == 12L) throw new IllegalStateException("Lookup failed");
                return new AssignedIdTestEntity(id);
            }

            @Override
            protected void copyEntityIntoOriginal(AssignedIdTestEntity entity, AssignedIdTestEntity original) {
                if (original.getRecordId() == 11L) throw new IllegalArgumentException("Invalid row");
            }
        };
        TestRequest request = new TestRequest("", "/admin/rest/items/editor");
        importer.setRequest(request);
        DatatableRequest<Long, AssignedIdTestEntity> batch = new DatatableRequest<>();
        batch.setAction("edit");
        batch.setImportMode("update");
        batch.setUpdateByColumn("id");
        batch.setSkipWrongData(true);
        batch.setDztotalchunkcount(1);
        batch.setData(new LinkedHashMap<>());
        for (long id = 11L; id <= 13L; id++) batch.getData().put(id, new AssignedIdTestEntity(id));
        try {
            importer.initBinder(request, new WebDataBinder(batch));
            DatatableResponse<AssignedIdTestEntity> response = importer.handleEditor(request, batch).getBody();
            assertEquals(13L, response.getData().get(0).getRecordId());
            var prop = sk.iway.iwcm.i18n.Prop.getInstance();
            assertEquals(prop.getText("datatable.error.importRow", "1", "Invalid row") + "<br> <br>"
                    + prop.getText("datatable.error.importRow", "2", "Lookup failed") + "<br> <br>",
                    response.getNotify().get(0).getText());
            assertEquals(3, DatatableRestControllerV2.getLastImportedRow());
        } finally {
            controller.getOne(-1L);
        }
    }

    @Test
    void testDirectEditDoesNotInheritImportColumnsOnReusedThread() {
        try {
            editImportedFields(createMergeTestEntity(), Set.of("textNumberValue"));
            TestRequest request = new TestRequest("", "/admin/rest/null-merge/edit/1");
            controller.initBinder(request, new WebDataBinder(new NullMergeTestEntity()));
            assertFalse(controller.isImporting());
            assertNull(DatatableRestControllerV2.getImportedColumns());
        } finally {
            controller.getOne(-1L);
        }
    }

    @Test
    void testDelete() {
        Object entity = new Object();
        Long id = 1L;

        // Call the REST method that triggers beforeDelete and afterDelete
        controller.delete(id, entity);

        // Verify that beforeDelete and afterDelete were called ONLY once
        assertEquals(1, controller.getBeforeDeleteCounter(), "beforeDelete should be called once");
        assertEquals(1, controller.getAfterDeleteCounter(), "afterDelete should be called once");
    }

    @ParameterizedTest
    @ValueSource(strings = {"transaction", "integrity", "jpa", "other"})
    void testDeleteItemPropagatesDatabaseErrorsToExceptionHandler(String exceptionType) {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        GeneratedIdTestEntity entity = new GeneratedIdTestEntity(123L, "referenced record");
        when(repository.getReferenceById(123L)).thenReturn(entity);
        when(repository.existsById(123L)).thenReturn(true);
        when(repository.findById(123L)).thenReturn(Optional.of(entity));
        SQLIntegrityConstraintViolationException databaseException = new SQLIntegrityConstraintViolationException(
                "Cannot delete or update a parent row: a foreign key constraint fails", "23000", 1451);
        RuntimeException exception = switch (exceptionType) {
            case "transaction" -> new TransactionSystemException(
                    "Could not commit JPA transaction", new RollbackException(databaseException));
            case "integrity" -> new DataIntegrityViolationException("Could not execute statement", databaseException);
            case "jpa" -> new JpaSystemException(new RollbackException(databaseException));
            default -> new IllegalStateException("Deletion failed");
        };
        doThrow(exception).when(repository).delete(entity);
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> deleteController =
                new DatatableRestControllerV2<>(repository) {};

        if ("other".equals(exceptionType)) {
            assertEquals(false, deleteController.deleteItem(entity, 123L));
        } else {
            assertSame(exception, assertThrows(RuntimeException.class, () -> deleteController.deleteItem(entity, 123L)));
        }
        verify(repository).delete(entity);
    }

    @Test
    void testGetOneItem() {
        Long id = 1L;

        // Call the REST method to get one item
        Object result = controller.getOne(id);

        // Verify that the result is not null
        assertEquals(true, result != null, "getOne should return a non-null result");
    }

    @Test
    void testGetAllItems() {
        // Call the REST method to get all items
        Page<Object> result = controller.getAll(Pageable.unpaged());

        // Verify that the result is not null
        assertEquals(true, result != null, "getAll should return a non-null result");
    }

    @Test
    void testHandleEditor() {
        var request = new TestRequest("", "/admin/rest/test/editor");
        var batch = new DatatableRequest<Long, Object>();
        batch.setData(Map.of(1L, new Object()));
        batch.setAction("edit");
        controller.handleEditor(request, batch);

        batch.setAction("create");
        batch.setData(Map.of(-1L, new Object(), -2L, new Object()));
        batch.setDztotalchunkcount(1);
        batch.setImportedColumns(Set.of("title"));
        controller.initBinder(request, new WebDataBinder(batch));
        try {
            controller.handleEditor(request, batch);
            assertEquals(Set.of("title"), controller.getImportedColumns());
            assertEquals(2, DatatableRestControllerV2.getLastImportedRow());
        } finally {
            controller.initBinder(new TestRequest("", "/admin/rest/test/add"), new WebDataBinder(new Object()));
        }
        assertFalse(controller.isImporting());
        assertNull(DatatableRestControllerV2.getLastImportedRow());

        batch.setAction("remove");
        batch.setData(Map.of(1L, new Object()));
        controller.handleEditor(request, batch);
        assertEquals(1, controller.getEditItemCounter());
        assertEquals(2, controller.getInsertItemCounter());
        assertEquals(1, controller.getDeleteItemCounter());
        assertEquals(3, controller.getBeforeSaveCounter());
        assertEquals(3, controller.getAfterSaveCounter());
        assertEquals(1, controller.getBeforeDeleteCounter());
        assertEquals(1, controller.getAfterDeleteCounter());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void skillImportFollowsInstallationDomainScoping(boolean domainScopingEnabled) throws Exception {
        var imported = new AiSkillEntity();
        imported.setName("Translate");
        var manager = mock(JpaEntityManager.class);
        when(manager.createQuery(any(ReadAllQuery.class))).thenReturn(mock(Query.class));
        try (var constants = mockStatic(Constants.class); var init = mockStatic(InitServlet.class);
                var domain = mockStatic(CloudToolsForCore.class); var jpa = mockStatic(JpaTools.class)) {
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(domainScopingEnabled);
            init.when(InitServlet::isTypeCloud).thenReturn(false);
            domain.when(CloudToolsForCore::getDomainId).thenReturn(domainScopingEnabled ? 25 : 1);
            jpa.when(() -> JpaTools.getSpringEntityManager(AiSkillEntity.class)).thenReturn(manager);
            var skills = new AiSkillRestController(mock(AiSkillRepository.class), null);
            skills.findItemBy("name", imported);
            var query = ArgumentCaptor.forClass(ReadAllQuery.class);
            verify(manager).createQuery(query.capture());
            var builder = query.getValue().getExpressionBuilder();
            var expected = builder.get("name").equal("Translate");
            if (domainScopingEnabled) expected = expected.and(builder.get("domainId").equal(25));
            assertEquals(expected, query.getValue().getSelectionCriteria());
        }
    }

    @Test
    void testHandleEditorUpdateByColumn() {
        // Call the REST method to handle the editor
        DatatableRequest<Long, Object> datatableRequest = new DatatableRequest<>();
        Map<Long, Object> data = new HashMap<>();
        data.put(1L, new Object());
        datatableRequest.setData(data);

        //verify editItemByColumn
        datatableRequest.setAction("edit");
        datatableRequest.setImportMode("update");
        datatableRequest.setUpdateByColumn("id");
        controller.handleEditor(controller.getRequest(), datatableRequest);

        assertEquals(0, controller.getEditItemCounter(), "editItem should be called once");
        assertEquals(1, controller.getInsertItemCounter(), "insertItem should be called once");
        assertEquals(0, controller.getDeleteItemCounter(), "deleteItem should be called once");

        assertEquals(1, controller.getBeforeSaveCounter(), "beforeSave should be called twice");
        assertEquals(1, controller.getAfterSaveCounter(), "afterSave should be called twice");
        assertEquals(0, controller.getBeforeDeleteCounter(), "beforeDelete should be called once");
        assertEquals(0, controller.getAfterDeleteCounter(), "afterDelete should be called once");
    }

    @Test
    void testHandleEditorUpdateByColumnChecksInsertPermissionsWhenNoItemMatches() {
        AtomicReference<Long> checkedId = new AtomicReference<>();
        RestControllerMock restrictedController = new RestControllerMock() {
            @Override
            public boolean checkItemPerms(Object entity, Long id) {
                checkedId.set(id);
                return false;
            }
        };
        restrictedController.setRequest(controller.getRequest());
        restrictedController.setValidator(validator);

        DatatableRequest<Long, Object> datatableRequest = new DatatableRequest<>();
        datatableRequest.setData(Map.of(1L, new Object()));
        datatableRequest.setAction("edit");
        datatableRequest.setImportMode("update");
        datatableRequest.setUpdateByColumn("id");

        assertThrows(ConstraintViolationException.class,
            () -> restrictedController.handleEditor(restrictedController.getRequest(), datatableRequest));

        assertEquals(Long.valueOf(-1L), checkedId.get());
        assertEquals(0, restrictedController.getInsertItemCounter());
        assertEquals(1, restrictedController.getBeforeSaveCounter());
        assertEquals(0, restrictedController.getAfterSaveCounter());
    }

    @Test
    void testRowReorderChecksItemPermissionsBeforeModification() {
        @SuppressWarnings("unchecked")
        JpaRepository<RowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        RowReorderTestEntity entity = new RowReorderTestEntity(1L, 10);
        when(repository.findAllById(List.of(1L))).thenReturn(List.of(entity));

        DatatableRestControllerV2<RowReorderTestEntity, Long> restrictedController =
                new DatatableRestControllerV2<>(repository) {
                    @Override
                    public boolean checkItemPerms(RowReorderTestEntity checkedEntity, Long id) {
                        return false;
                    }
                };
        restrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("position");
        request.setValues(List.of(new RowReorderDto.RowReorderValue(1L, 10, 20)));

        assertThrows(ConstraintViolationException.class,
                () -> restrictedController.rowReorder(controller.getRequest(), request));
        assertEquals(10, entity.getPosition());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void testRowReorderRejectsScopeBeforeBatchModification() {
        @SuppressWarnings("unchecked")
        JpaRepository<RowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        RowReorderTestEntity first = new RowReorderTestEntity(1L, 10);
        RowReorderTestEntity second = new RowReorderTestEntity(2L, 20);
        List<RowReorderTestEntity> entities = List.of(first, second);
        when(repository.findAllById(List.of(1L, 2L))).thenReturn(entities);

        AtomicReference<List<RowReorderTestEntity>> checkedEntities = new AtomicReference<>();
        DatatableRestControllerV2<RowReorderTestEntity, Long> restrictedController =
                new DatatableRestControllerV2<>(repository) {
                    @Override
                    protected boolean checkRowReorderScope(jakarta.servlet.http.HttpServletRequest request,
                            List<RowReorderTestEntity> scopedEntities) {
                        checkedEntities.set(scopedEntities);
                        return false;
                    }
                };
        restrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("position");
        request.setValues(List.of(
            new RowReorderDto.RowReorderValue(1L, 10, 20),
            new RowReorderDto.RowReorderValue(2L, 20, 10)
        ));

        assertEquals(Boolean.FALSE, restrictedController.rowReorder(controller.getRequest(), request).getBody());
        assertEquals(entities, checkedEntities.get());
        assertEquals(10, first.getPosition());
        assertEquals(20, second.getPosition());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void testRowReorderRejectsUnannotatedNumericProperty() {
        @SuppressWarnings("unchecked")
        JpaRepository<RowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        RowReorderTestEntity entity = new RowReorderTestEntity(1L, 10);
        when(repository.findAllById(List.of(1L))).thenReturn(List.of(entity));

        DatatableRestControllerV2<RowReorderTestEntity, Long> unrestrictedController =
                new DatatableRestControllerV2<>(repository) {};
        unrestrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("unrestrictedValue");
        request.setValues(List.of(new RowReorderDto.RowReorderValue(1L, 0, 99)));

        assertEquals(Boolean.FALSE, unrestrictedController.rowReorder(controller.getRequest(), request).getBody());
        assertEquals(0, entity.getUnrestrictedValue());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void testRowReorderUpdatesAnnotatedProperty() {
        @SuppressWarnings("unchecked")
        JpaRepository<RowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        RowReorderTestEntity entity = new RowReorderTestEntity(1L, 10);
        when(repository.findAllById(List.of(1L))).thenReturn(List.of(entity));

        DatatableRestControllerV2<RowReorderTestEntity, Long> unrestrictedController =
                new DatatableRestControllerV2<>(repository) {};
        unrestrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("position");
        request.setValues(List.of(new RowReorderDto.RowReorderValue(1L, 10, 20)));

        assertEquals(Boolean.TRUE, unrestrictedController.rowReorder(controller.getRequest(), request).getBody());
        assertEquals(20, entity.getPosition());
        verify(repository).saveAll(List.of(entity));
    }

    @Test
    void testRowReorderRejectsIdProperty() {
        assertRejectedRowReorderProperty("id");
    }

    @Test
    void testRowReorderRejectsDomainIdPropertyEvenWhenAnnotated() {
        assertRejectedRowReorderProperty("domainId");
    }

    @Test
    void testRowReorderDoesNotModifyOrSaveWhenAnyValueIsInvalid() {
        @SuppressWarnings("unchecked")
        JpaRepository<RowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        RowReorderTestEntity first = new RowReorderTestEntity(1L, 10);
        RowReorderTestEntity second = new RowReorderTestEntity(2L, 20);
        when(repository.findAllById(List.of(1L, 2L))).thenReturn(List.of(first, second));

        DatatableRestControllerV2<RowReorderTestEntity, Long> unrestrictedController =
                new DatatableRestControllerV2<>(repository) {};
        unrestrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("position");
        request.setValues(List.of(
            new RowReorderDto.RowReorderValue(1L, 10, 20),
            new RowReorderDto.RowReorderValue(2L, 20, null)
        ));

        assertEquals(Boolean.FALSE, unrestrictedController.rowReorder(controller.getRequest(), request).getBody());
        assertEquals(10, first.getPosition());
        assertEquals(20, second.getPosition());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void testRowReorderRejectsRequestWhenAnyEntityIsMissing() {
        @SuppressWarnings("unchecked")
        JpaRepository<RowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        RowReorderTestEntity entity = new RowReorderTestEntity(1L, 10);
        when(repository.findAllById(List.of(1L, 2L))).thenReturn(List.of(entity));

        DatatableRestControllerV2<RowReorderTestEntity, Long> unrestrictedController =
                new DatatableRestControllerV2<>(repository) {};
        unrestrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("position");
        request.setValues(List.of(
            new RowReorderDto.RowReorderValue(1L, 10, 20),
            new RowReorderDto.RowReorderValue(2L, 20, 10)
        ));

        assertEquals(Boolean.FALSE, unrestrictedController.rowReorder(controller.getRequest(), request).getBody());
        assertEquals(10, entity.getPosition());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void testRowReorderRejectsRequestContainingEntityFromAnotherDomain() {
        int currentDomainId = 1;
        int foreignDomainId = 2;
        List<Long> requestedIds = List.of(1L, 2L);

        @SuppressWarnings("unchecked")
        DomainIdRepository<RowReorderTestEntity, Long> repository = mock(DomainIdRepository.class);
        RowReorderTestEntity currentDomainEntity = new RowReorderTestEntity(1L, 10);
        currentDomainEntity.setDomainId(currentDomainId);
        RowReorderTestEntity foreignDomainEntity = new RowReorderTestEntity(2L, 20);
        foreignDomainEntity.setDomainId(foreignDomainId);

        when(repository.findAllByIdInAndDomainId(requestedIds, currentDomainId))
            .thenReturn(List.of(currentDomainEntity));
        // This is what the unscoped implementation would load and subsequently modify.
        when(repository.findAllById(requestedIds)).thenReturn(List.of(currentDomainEntity, foreignDomainEntity));

        DatatableRestControllerV2<RowReorderTestEntity, Long> domainController =
                new DatatableRestControllerV2<>(repository) {};
        domainController.checkDomainId = true;
        domainController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("position");
        request.setValues(List.of(
            new RowReorderDto.RowReorderValue(1L, 10, 20),
            new RowReorderDto.RowReorderValue(2L, 20, 10)
        ));

        try (MockedStatic<CloudToolsForCore> cloudTools = mockStatic(CloudToolsForCore.class)) {
            cloudTools.when(CloudToolsForCore::getDomainId).thenReturn(currentDomainId);

            assertEquals(Boolean.FALSE, domainController.rowReorder(controller.getRequest(), request).getBody());
        }

        assertEquals(10, currentDomainEntity.getPosition());
        assertEquals(20, foreignDomainEntity.getPosition());
        verify(repository).findAllByIdInAndDomainId(requestedIds, currentDomainId);
        verify(repository, never()).findAllById(any());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void testRowReorderAllowsAnnotatedPropertyInheritedFromSuperclass() {
        @SuppressWarnings("unchecked")
        JpaRepository<InheritedRowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        InheritedRowReorderTestEntity entity = new InheritedRowReorderTestEntity(1L, 10);
        when(repository.findAllById(List.of(1L))).thenReturn(List.of(entity));

        DatatableRestControllerV2<InheritedRowReorderTestEntity, Long> unrestrictedController =
                new DatatableRestControllerV2<>(repository) {};
        unrestrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc("position");
        request.setValues(List.of(new RowReorderDto.RowReorderValue(1L, 10, 20)));

        assertEquals(Boolean.TRUE, unrestrictedController.rowReorder(controller.getRequest(), request).getBody());
        assertEquals(20, entity.getPosition());
        verify(repository).saveAll(List.of(entity));
    }

    private void assertRejectedRowReorderProperty(String dataSrc) {
        @SuppressWarnings("unchecked")
        JpaRepository<RowReorderTestEntity, Long> repository = mock(JpaRepository.class);
        RowReorderTestEntity entity = new RowReorderTestEntity(1L, 10);
        when(repository.findAllById(List.of(1L))).thenReturn(List.of(entity));

        DatatableRestControllerV2<RowReorderTestEntity, Long> unrestrictedController =
                new DatatableRestControllerV2<>(repository) {};
        unrestrictedController.setRequest(controller.getRequest());

        RowReorderDto request = new RowReorderDto();
        request.setDataSrc(dataSrc);
        request.setValues(List.of(new RowReorderDto.RowReorderValue(1L, 1, 2)));

        assertEquals(Boolean.FALSE, unrestrictedController.rowReorder(controller.getRequest(), request).getBody());
        assertEquals(1L, entity.getId());
        assertEquals(1, entity.getDomainId());
        verify(repository, never()).saveAll(any());
    }

    private void editImportedFields(NullMergeTestEntity original, Set<String> importedColumns) {
        @SuppressWarnings("unchecked")
        JpaRepository<NullMergeTestEntity, Long> repository = mock(JpaRepository.class);
        when(repository.existsById(1L)).thenReturn(true);
        when(repository.findById(1L)).thenReturn(Optional.of(original));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DatatableRestControllerV2<NullMergeTestEntity, Long> mergeController =
                new DatatableRestControllerV2<>(repository) {};
        TestRequest request = new TestRequest("", "/admin/rest/null-merge/editor");

        NullMergeTestEntity submitted = new NullMergeTestEntity();
        submitted.setTextNumberValue(40);
        DatatableRequest<Long, NullMergeTestEntity> datatableRequest = new DatatableRequest<>();
        datatableRequest.setData(Map.of(1L, submitted));
        datatableRequest.setDztotalchunkcount(1);
        datatableRequest.setImportedColumns(importedColumns);

        mergeController.initBinder(request, new WebDataBinder(datatableRequest));
        mergeController.editItem(submitted, 1L);
    }

    private NullMergeTestEntity createMergeTestEntity() {
        NullMergeTestEntity entity = new NullMergeTestEntity();
        entity.setNumberValue(10);
        entity.setTextNumberValue(20);
        entity.setNumberOptOutValue(30);
        entity.setDateValue(new Date(1000));
        entity.setSqlDateValue(java.sql.Date.valueOf("2026-09-28"));
        entity.setLocalDateValue(LocalDate.of(2026, 9, 28));
        entity.setLocalDateTimeValue(LocalDateTime.of(2026, 9, 28, 10, 30));
        entity.setDateOptOutValue(new Date(1000));
        entity.setForcedNumberValue(40);
        entity.setForcedDateValue(new Date(1000));
        entity.setHiddenNumberValue(50);
        entity.setDisabledDateValue(new Date(1000));
        entity.setMappedNumberValue(60);
        entity.setMappedDateValue(new Date(1000));
        return entity;
    }

    private DatatableRestControllerV2<GeneratedIdTestEntity, Long> createGeneratedIdController(
            JpaRepository<GeneratedIdTestEntity, Long> repository) {
        return createGeneratedIdController(repository, null);
    }

    private DatatableRestControllerV2<GeneratedIdTestEntity, Long> createGeneratedIdController(
            JpaRepository<GeneratedIdTestEntity, Long> repository, AtomicReference<Long> idSeenByBeforeSave) {
        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                new DatatableRestControllerV2<>(repository) {
                    @Override
                    public void beforeSave(GeneratedIdTestEntity entity) {
                        if (idSeenByBeforeSave != null) idSeenByBeforeSave.set(entity.getRecordId());
                    }
                };
        generatedIdController.setValidator(validator);
        generatedIdController.setRequest(controller.getRequest());
        return generatedIdController;
    }

    private void assertEditorCreateClearsGeneratedId(long requestId) {
        @SuppressWarnings("unchecked")
        JpaRepository<GeneratedIdTestEntity, Long> repository = mock(JpaRepository.class);
        AtomicReference<Long> idAtSave = new AtomicReference<>();
        when(repository.save(any())).thenAnswer(invocation -> {
            GeneratedIdTestEntity entity = invocation.getArgument(0);
            idAtSave.set(entity.getRecordId());
            return new GeneratedIdTestEntity(123L, entity.getName());
        });

        DatatableRestControllerV2<GeneratedIdTestEntity, Long> generatedIdController =
                createGeneratedIdController(repository);
        DatatableRequest<Long, GeneratedIdTestEntity> request = new DatatableRequest<>();
        request.setAction("create");
        request.setData(Map.of(requestId, new GeneratedIdTestEntity(999L, "new record")));

        generatedIdController.handleEditor(generatedIdController.getRequest(), request);

        verify(repository).save(any());
        assertNull(idAtSave.get(), "Editor create must persist without a client-provided generated ID");
    }

    private static class GeneratedIdTestEntityBase {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long recordId;

        GeneratedIdTestEntityBase(Long recordId) {
            this.recordId = recordId;
        }

        public Long getRecordId() {
            return recordId;
        }

        public void setRecordId(Long recordId) {
            this.recordId = recordId;
        }
    }

    private static class GeneratedIdTestEntity extends GeneratedIdTestEntityBase {

        private String name;

        GeneratedIdTestEntity(Long recordId, String name) {
            super(recordId);
            this.name = name;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    private static class AssignedIdTestEntity {

        @Id
        private Long recordId;

        AssignedIdTestEntity(Long recordId) {
            this.recordId = recordId;
        }

        public Long getRecordId() {
            return recordId;
        }

        public void setRecordId(Long recordId) {
            this.recordId = recordId;
        }
    }

    @Embeddable
    private static class EmbeddedTestId implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long parentId;
        private Long itemId;

        EmbeddedTestId() {
            // JPA constructor
        }

        EmbeddedTestId(Long parentId, Long itemId) {
            this.parentId = parentId;
            this.itemId = itemId;
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) return true;
            if (object instanceof EmbeddedTestId == false) return false;
            EmbeddedTestId other = (EmbeddedTestId)object;
            return java.util.Objects.equals(parentId, other.parentId) && java.util.Objects.equals(itemId, other.itemId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(parentId, itemId);
        }
    }

    private static class EmbeddedIdTestEntity {

        @EmbeddedId
        private EmbeddedTestId recordId;
        private String name;

        EmbeddedIdTestEntity(EmbeddedTestId recordId, String name) {
            this.recordId = recordId;
            this.name = name;
        }

        public EmbeddedTestId getRecordId() {
            return recordId;
        }

        public void setRecordId(EmbeddedTestId recordId) {
            this.recordId = recordId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    @Getter
    @Setter
    private static class NullMergeTestEntity {

        @DataTableColumn(inputType = DataTableColumnType.NUMBER)
        private Integer numberValue;

        @DataTableColumn(inputType = DataTableColumnType.TEXT_NUMBER)
        private Integer textNumberValue;

        @DataTableColumn(inputType = DataTableColumnType.NUMBER, alwaysCopyProperties = { false })
        private Integer numberOptOutValue;

        @DataTableColumn(inputType = DataTableColumnType.DATE)
        private Date dateValue;

        @DataTableColumn(inputType = DataTableColumnType.DATE)
        private java.sql.Date sqlDateValue;

        @DataTableColumn(inputType = DataTableColumnType.DATE)
        private LocalDate localDateValue;

        @DataTableColumn(inputType = DataTableColumnType.DATETIME)
        private LocalDateTime localDateTimeValue;

        @DataTableColumn(inputType = DataTableColumnType.DATE, alwaysCopyProperties = { false })
        private Date dateOptOutValue;

        @DataTableColumn(inputType = DataTableColumnType.NUMBER, alwaysCopyProperties = { true })
        private Integer forcedNumberValue;

        @DataTableColumn(inputType = DataTableColumnType.DATE, alwaysCopyProperties = { true })
        private Date forcedDateValue;

        @DataTableColumn(inputType = DataTableColumnType.NUMBER, hiddenEditor = true, alwaysCopyProperties = { true })
        private Integer hiddenNumberValue;

        @DataTableColumn(inputType = DataTableColumnType.DATE, alwaysCopyProperties = { true }, editor = {
                @DataTableColumnEditor(attr = @DataTableColumnEditorAttr(key = "disabled", value = "disabled")) })
        private Date disabledDateValue;

        @DataTableColumn(inputType = DataTableColumnType.NUMBER, data = "mappedNumber")
        private Integer mappedNumberValue;

        @DataTableColumn(inputType = DataTableColumnType.DATE, data = "mappedDate")
        private Date mappedDateValue;
    }

    private static class RowReorderTestEntity {

        @Id
        @DataTableColumn(inputType = {DataTableColumnType.ID, DataTableColumnType.ROW_REORDER})
        private Long id;
        @DataTableColumn(inputType = DataTableColumnType.ROW_REORDER)
        private Integer position;
        @DataTableColumn(inputType = DataTableColumnType.ROW_REORDER)
        private Integer domainId = 1;
        private Integer unrestrictedValue = 0;

        RowReorderTestEntity(Long id, Integer position) {
            this.id = id;
            this.position = position;
        }

        public Long getId() {
            return id;
        }

        public Integer getPosition() {
            return position;
        }

        public void setPosition(Integer position) {
            this.position = position;
        }

        public Integer getDomainId() {
            return domainId;
        }

        public void setDomainId(Integer domainId) {
            this.domainId = domainId;
        }

        public Integer getUnrestrictedValue() {
            return unrestrictedValue;
        }

        public void setUnrestrictedValue(Integer unrestrictedValue) {
            this.unrestrictedValue = unrestrictedValue;
        }
    }

    private static class RowReorderTestEntityBase {

        @DataTableColumn(inputType = DataTableColumnType.ROW_REORDER)
        private Integer position;

        RowReorderTestEntityBase(Integer position) {
            this.position = position;
        }

        public Integer getPosition() {
            return position;
        }

        public void setPosition(Integer position) {
            this.position = position;
        }
    }

    private static class InheritedRowReorderTestEntity extends RowReorderTestEntityBase {

        @Id
        private Long id;

        InheritedRowReorderTestEntity(Long id, Integer position) {
            super(position);
            this.id = id;
        }

        public Long getId() {
            return id;
        }
    }

}
