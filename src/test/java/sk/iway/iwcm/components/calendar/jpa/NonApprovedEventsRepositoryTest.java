package sk.iway.iwcm.components.calendar.jpa;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter;

import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Checks the assignment and pending state in the repository's conditional update. */
class NonApprovedEventsRepositoryTest extends BaseWebjetTest {
    private static TemporaryJpaTables tables;
    private EntityManager entityManager;
    private NonApprovedEventsRepository repository;

    @BeforeAll
    static void openFactory() throws Exception {
        tables = TemporaryJpaTables.open(List.of("calendar", "calendar_types"), CalendarEventsEntity.class,
            NonApprovedEventEntity.class, CalendarEventsBasic.class, CalendarTypesEntity.class, AllowHtmlAttributeConverter.class);
    }

    @AfterAll
    static void closeFactory() throws Exception {
        if (tables != null) tables.close();
    }

    @BeforeEach
    void insertFixtures() {
        entityManager = tables.createEntityManager();
        repository = new JpaRepositoryFactory(entityManager).getRepository(NonApprovedEventsRepository.class);
        entityManager.getTransaction().begin();
        sql("INSERT INTO calendar_types (type_id, name, schvalovatel_id, domain_id) VALUES"
            + " (11, 'Own', 41, 3), (12, 'Other approver', 42, 3), (13, 'Other domain', 41, 4)");
        sql("INSERT INTO calendar (calendar_id, title, type_id, domain_id, approve) VALUES"
            + " (7, 'Own', 11, 3, -1), (8, 'Other approver', 12, 3, -1),"
            + " (9, 'Other domain', 11, 4, -1), (10, 'Approved', 11, 3, 1),"
            + " (11, 'Rejected', 11, 3, 0), (12, 'Foreign type domain', 13, 3, -1),"
            + " (13, 'Missing type', 99, 3, -1)");
    }

    @AfterEach
    void rollbackFixtures() {
        if (entityManager != null) {
            if (entityManager.getTransaction().isActive()) entityManager.getTransaction().rollback();
            entityManager.close();
        }
    }

    /** Both decisions must match the current stored domain, type assignment and pending state. */
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void onlyAssignedPendingEventCanBeDecided(int decision) {
        assertEquals(1, repository.updateApprove(7L, decision, 3, 41));
        assertEquals(decision, state(7));
        assertEquals(0, repository.updateApprove(8L, decision, 3, 41));
        assertEquals(0, repository.updateApprove(9L, decision, 3, 41));
        assertEquals(0, repository.updateApprove(10L, decision, 3, 41));
        assertEquals(0, repository.updateApprove(11L, decision, 3, 41));
        assertEquals(0, repository.updateApprove(12L, decision, 3, 41));
        assertEquals(0, repository.updateApprove(13L, decision, 3, 41));
        assertEquals(0, repository.updateApprove(999L, decision, 3, 41));
        for (int id : new int[] {8, 9, 12, 13}) assertEquals(-1, state(id));
        assertEquals(1, state(10));
        assertEquals(0, state(11));
        assertEquals(0, repository.updateApprove(7L, decision, 3, 41));
        assertEquals(0, repository.updateApprove(7L, 1 - decision, 3, 41));
        assertEquals(decision, state(7));
    }

    /** Changes after the controller's lookup must still be rejected at the write boundary. */
    @ParameterizedTest
    @ValueSource(strings = {"UPDATE calendar SET type_id = 12 WHERE calendar_id = 7",
        "UPDATE calendar SET domain_id = 4 WHERE calendar_id = 7",
        "UPDATE calendar SET approve = 0 WHERE calendar_id = 7",
        "UPDATE calendar_types SET schvalovatel_id = 42 WHERE type_id = 11",
        "UPDATE calendar_types SET domain_id = 4 WHERE type_id = 11"})
    void rechecksStoredConditionsAfterLookup(String change) {
        var loaded = repository.findFirstByIdAndDomainId(7L, 3).orElseThrow();
        assertEquals(-1, loaded.getApprove());
        sql(change);
        assertEquals(0, repository.updateApprove(loaded.getId(), 1, 3, 41));
        assertEquals(0, repository.updateApprove(loaded.getId(), 0, 3, 41));
        assertEquals(change.contains("approve = 0") ? 0 : -1, state(7));
    }

    private int state(int id) {
        return ((Number)entityManager.createNativeQuery("SELECT approve FROM calendar WHERE calendar_id = " + id)
            .getSingleResult()).intValue();
    }

    private void sql(String query) {
        entityManager.createNativeQuery(query).executeUpdate();
    }
}
