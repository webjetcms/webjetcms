package sk.iway.iwcm.components.ai.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import sk.iway.iwcm.components.ai.skills.AiSkillEntity;
import sk.iway.iwcm.components.ai.skills.AiSkillRepository;
import sk.iway.iwcm.components.ai.skills.AiSkillRepository.SkillPreview;
import sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Verifies catalog lookups against case-sensitive columns in connection-local copies of the tables. */
class AiCatalogRepositoryTest extends BaseWebjetTest {
    private static final PageRequest FIRST_TWO = PageRequest.of(0, 2);
    @AutoClose private static TemporaryJpaTables tables;
    @AutoClose private final EntityManager manager = tables.createEntityManager();
    private final JpaRepositoryFactory repositories = new JpaRepositoryFactory(manager);
    private final AiSkillRepository skills = repositories.getRepository(AiSkillRepository.class);
    private final AssistantDefinitionRepository assistants = repositories.getRepository(AssistantDefinitionRepository.class);

    @BeforeAll
    static void seedCatalogs() throws Exception {
        tables = TemporaryJpaTables.open(List.of("ai_skills", "ai_assistants"), AiSkillEntity.class,
                AssistantDefinitionEntity.class, AllowHtmlAttributeConverter.class, XssAttributeConverter.class);
        var jdbc = tables.jdbc();
        for (String table : List.of("ai_skills", "ai_assistants")) {
            jdbc.execute("ALTER TABLE " + table + " MODIFY name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL");
        }
        if (jdbc.queryForList("SHOW COLUMNS FROM ai_skills LIKE 'description'").isEmpty()) {
            jdbc.execute("ALTER TABLE ai_skills ADD COLUMN description VARCHAR(512)");
        }
        jdbc.execute("ALTER TABLE ai_assistants MODIFY provider VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin");
        jdbc.update("""
            INSERT INTO ai_skills (id, domain_id, name, instructions, description) VALUES
            (1, 1, 'PageBuilder_1.0', 'Full instructions', 'Build pages'), (2, 1, 'Legacy', 'Old instructions', NULL),
            (3, 2, 'PageBuilder_1.0', 'Other domain', NULL), (4, 2, 'PAGEBUILDER_1.0', 'Second variant', NULL), (5, 2, 'pagebuilder_1.0', 'Third variant', NULL)
            """);
        jdbc.update("""
            INSERT INTO ai_assistants (id, domain_id, name, provider, action, class_name, field_to, instructions) VALUES
            (1, 1, 'Website Builder', 'gemini', 'live_chat', 'CHAT_SEARCH', '*', 'Create pages'),
            (2, 1, 'Website Builder', 'openai', 'live_chat', 'CHAT_SEARCH', '*', 'Create pages'),
            (3, 2, 'Website Builder', 'gemini', 'live_chat', 'CHAT_SEARCH', '*', 'Create pages'),
            (4, 2, 'WEBSITE BUILDER', 'gemini', 'live_chat', 'CHAT_SEARCH', '*', 'Create pages'),
            (5, 2, 'website builder', 'gemini', 'live_chat', 'CHAT_SEARCH', '*', 'Create pages')
            """);
    }

    @Test
    void previewsReturnDescriptionsInTheCurrentDomain() {
        assertEquals(List.of(new SkillPreview("Legacy", ""), new SkillPreview("PageBuilder_1.0", "Build pages")), skills.findPreviews(1));
    }

    @Test
    void skillLookupsIgnoreCaseAndPreserveDomainAndStoredSpelling() {
        var own = skills.findById(1L).orElseThrow();
        assertEquals("PageBuilder_1.0", own.getName());
        assertEquals(List.of(own), skills.findCatalogMatches(1, "PAGEBUILDER_1.0", FIRST_TWO));
        assertEquals(List.of("PageBuilder_1.0"), skills.findLinkedNamesIgnoreCase(1, Set.of("pagebuilder_1.0")));
        assertEquals(List.of(own), skills.findByDomainIdAndNameInIgnoreCase(1, Set.of("pagebuilder_1.0")));
        assertTrue(skills.findCatalogMatches(3, "PageBuilder_1.0", FIRST_TWO).isEmpty());
        assertTrue(skills.existsByDomainIdAndNameIgnoreCaseAndIdNot(1, "PAGEBUILDER_1.0", -1L));
    }

    @Test
    void duplicateSkillNamesAreAvailableForAmbiguityDetection() {
        assertEquals(List.of(3L, 4L), skills.findCatalogMatches(2, "pAgEbUiLdEr_1.0", FIRST_TWO).stream().map(AiSkillEntity::getId).toList());
        var names = skills.findLinkedNamesIgnoreCase(2, Set.of("pagebuilder_1.0"));
        assertEquals(3, names.size());
        assertTrue(AiSkillRepository.unambiguousNameKeys(names).isEmpty());
    }

    @Test
    void assistantMatchingIsBoundedAndUsesNameProviderAndDomain() {
        var own = assistants.findById(1L).orElseThrow();
        assertEquals("Website Builder", own.getName());
        assertEquals(List.of(own), assistants.findCatalogMatches(1, "WEBSITE BUILDER", "GEMINI", FIRST_TWO));
        assertEquals(List.of(own), assistants.getEntitiesCount("website builder", "GEMINI", 1));
        assertTrue(assistants.findCatalogMatches(3, "Website Builder", "gemini", FIRST_TWO).isEmpty());
        assertTrue(assistants.findCatalogMatches(1, "Website Builder", "browser", FIRST_TWO).isEmpty());
        assertEquals(2, assistants.findCatalogMatches(2, "Website Builder", "gemini", FIRST_TWO).size());
        assertEquals(3, assistants.getEntitiesCount("Website Builder", "gemini", 2).size());
    }
}
