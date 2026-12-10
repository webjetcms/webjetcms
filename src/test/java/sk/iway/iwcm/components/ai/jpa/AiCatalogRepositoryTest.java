package sk.iway.iwcm.components.ai.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

import java.util.Date;
import java.util.List;
import java.util.Set;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.components.ai.skills.AiSkillEntity;
import sk.iway.iwcm.components.ai.skills.AiSkillRepository;
import sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Verifies name matching on case-sensitive database columns without changing application tables. */
class AiCatalogRepositoryTest extends BaseWebjetTest {
    private static TemporaryJpaTables tables;
    private EntityManager manager;
    private AiSkillRepository skills;
    private AssistantDefinitionRepository assistants;
    private MockedStatic<Adminlog> audit;

    @BeforeAll
    static void openTables() throws Exception {
        tables = TemporaryJpaTables.open(List.of("ai_skills", "ai_assistants"), AiSkillEntity.class,
                AssistantDefinitionEntity.class, AllowHtmlAttributeConverter.class, XssAttributeConverter.class);
        // Only connection-local empty copies are altered; explicit case sensitivity exposes accidental plain equality.
        for (String table : List.of("ai_skills", "ai_assistants")) {
            tables.jdbc().execute("ALTER TABLE " + table + " MODIFY id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                    + "MODIFY name VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL");
        }
        if (tables.jdbc().queryForList("SHOW COLUMNS FROM ai_skills LIKE 'description'").isEmpty()) {
            tables.jdbc().execute("ALTER TABLE ai_skills ADD COLUMN description VARCHAR(512)");
        }
        tables.jdbc().execute("ALTER TABLE ai_assistants MODIFY provider VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin");
    }

    @AfterAll
    static void closeTables() throws Exception {
        if (tables != null) tables.close();
    }

    @BeforeEach
    void openTransaction() {
        audit = mockStatic(Adminlog.class);
        manager = tables.createEntityManager();
        var repositories = new JpaRepositoryFactory(manager);
        skills = repositories.getRepository(AiSkillRepository.class);
        assistants = repositories.getRepository(AssistantDefinitionRepository.class);
        manager.getTransaction().begin();
    }

    @AfterEach
    void rollback() {
        try {
            if (manager != null) {
                if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
                manager.close();
            }
        } finally {
            if (audit != null) audit.close();
        }
    }

    /** Previews use only the description, even when a legacy skill has no description. */
    @Test
    void previewsReturnDescriptionsInTheCurrentDomain() {
        var skill = saveSkill("Quiz", 1);
        skill.setDescription("Create quizzes");
        saveSkill("Legacy", 1);
        saveSkill("Foreign", 2);
        manager.clear();

        assertEquals(List.of(new AiSkillRepository.SkillPreview("Legacy", ""),
                new AiSkillRepository.SkillPreview("Quiz", "Create quizzes")), skills.findPreviews(1));
    }

    /** Catalog and runtime lookups find the same stored skill without crossing domains or changing its name. */
    @Test
    void skillLookupsIgnoreCaseAndPreserveDomainAndStoredSpelling() {
        var own = saveSkill("PageBuilder_1.0", 1);
        var foreign = saveSkill("PageBuilder_1.0", 2);
        manager.clear();

        assertEquals(List.of(own.getId()), skills.findCatalogMatches(1, "PAGEBUILDER_1.0", PageRequest.of(0, 2))
                .stream().map(AiSkillEntity::getId).toList());
        assertEquals(List.of("PageBuilder_1.0"), skills.findLinkedNamesIgnoreCase(1, Set.of("pagebuilder_1.0")));
        assertEquals(List.of(own.getId()), skills.findByDomainIdAndNameInIgnoreCase(1, Set.of("pagebuilder_1.0"))
                .stream().map(AiSkillEntity::getId).toList());
        assertEquals(List.of(foreign.getId()), skills.findCatalogMatches(2, "pagebuilder_1.0", PageRequest.of(0, 2))
                .stream().map(AiSkillEntity::getId).toList());
        assertTrue(skills.findCatalogMatches(3, "PageBuilder_1.0", PageRequest.of(0, 2)).isEmpty());
        assertTrue(skills.existsByDomainIdAndNameIgnoreCaseAndIdNot(1, "PAGEBUILDER_1.0", -1L));
        assertEquals("PageBuilder_1.0", skills.findById(own.getId()).orElseThrow().getName());
    }

    /** Legacy case variants remain visible as an ambiguity instead of selecting the first matching skill. */
    @Test
    void duplicateSkillNamesAreAvailableForAmbiguityDetection() {
        saveSkill("Quiz", 1);
        saveSkill("QUIZ", 1);
        saveSkill("quiz", 1);
        manager.clear();

        assertEquals(2, skills.findCatalogMatches(1, "qUiZ", PageRequest.of(0, 2)).size());
        var names = skills.findLinkedNamesIgnoreCase(1, Set.of("quiz"));
        assertEquals(3, names.size());
        assertTrue(AiSkillRepository.unambiguousNameKeys(names).isEmpty());
    }

    /** Assistant identity includes provider and domain while lookup and uniqueness checks ignore capitalization. */
    @Test
    void assistantMatchingIsBoundedAndUsesNameProviderAndDomain() {
        var first = saveAssistant("Website Builder", "gemini", 1);
        saveAssistant("Website Builder", "openai", 1);
        saveAssistant("Website Builder", "gemini", 2);
        manager.clear();

        assertEquals(List.of(first.getId()), assistants.findCatalogMatches(1, "WEBSITE BUILDER", "GEMINI", PageRequest.of(0, 2))
                .stream().map(AssistantDefinitionEntity::getId).toList());
        assertEquals(List.of(first.getId()), assistants.getEntitiesCount("website builder", "GEMINI", 1)
                .stream().map(AssistantDefinitionEntity::getId).toList());
        assertTrue(assistants.findCatalogMatches(3, "Website Builder", "gemini", PageRequest.of(0, 2)).isEmpty());
        assertTrue(assistants.findCatalogMatches(1, "Website Builder", "browser", PageRequest.of(0, 2)).isEmpty());
        saveAssistant("WEBSITE BUILDER", "gemini", 1);
        saveAssistant("website builder", "gemini", 1);
        manager.clear();
        assertEquals(2, assistants.findCatalogMatches(1, "Website Builder", "gemini", PageRequest.of(0, 2)).size());
        assertEquals(3, assistants.getEntitiesCount("Website Builder", "gemini", 1).size());
        assertEquals("Website Builder", assistants.findById(first.getId()).orElseThrow().getName());
    }

    private AiSkillEntity saveSkill(String name, int domainId) {
        var skill = new AiSkillEntity();
        skill.setName(name);
        skill.setDomainId(domainId);
        skill.setInstructions("Catalog regression test");
        return skills.saveAndFlush(skill);
    }

    private AssistantDefinitionEntity saveAssistant(String name, String provider, int domainId) {
        var assistant = new AssistantDefinitionEntity();
        assistant.setName(name);
        assistant.setProvider(provider);
        assistant.setDomainId(domainId);
        assistant.setAction("live_chat");
        assistant.setClassName("CHAT_SEARCH");
        assistant.setFieldTo("*");
        assistant.setInstructions("Catalog regression test");
        assistant.setActive(false);
        assistant.setKeepHtml(false);
        assistant.setUseStreaming(false);
        assistant.setUseTemporal(false);
        assistant.setUserPromptEnabled(false);
        assistant.setLastUpdate(new Date());
        return assistants.saveAndFlush(assistant);
    }
}
