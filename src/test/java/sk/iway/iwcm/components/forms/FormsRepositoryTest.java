package sk.iway.iwcm.components.forms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave;
import sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter;
import sk.iway.iwcm.system.jpa.PageTitleAttributeConverter;
import sk.iway.iwcm.system.jpa.WebJETPersistenceProvider;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UserDetails;

/** Checks form lookups against stored submissions and page content. */
class FormsRepositoryTest extends BaseWebjetTest {
    private static LocalContainerEntityManagerFactoryBean factory;

    @BeforeAll
    static void initializePersistence() {
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setPersistenceUnitName("form-includes-test");
        factory.setPersistenceProvider(new WebJETPersistenceProvider());
        factory.setDataSource(DBPool.getInstance().getDataSource("iwcm"));
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(FormsEntity.class.getName(), DocDetails.class.getName(),
            AllowHtmlAttributeConverter.class.getName(), AllowSafeHtmlAttributeConverter.class.getName(),
            AllowSafeHtmlAttributeConverterWithSave.class.getName(), CommaSeparatedIntegersConverter.class.getName(),
            PageTitleAttributeConverter.class.getName(), XssAttributeConverter.class.getName(), FormDataAttributeConverter.class.getName()));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "none"));
        factory.afterPropertiesSet();
    }

    @AfterAll
    static void closePersistence() {
        if (factory != null) factory.destroy();
    }

    @Test
    void preservesCheckboxBoundariesForStatisticsAndSearchesBothDisplayValues() {
        String name = "autotest-" + UUID.randomUUID();
        int domainId = CloudToolsForCore.getDomainId();
        try (EntityManager manager = factory.getObject().createEntityManager()) {
            FormsRepository forms = new JpaRepositoryFactory(manager).getRepository(FormsRepository.class);
            manager.getTransaction().begin();
            try {
                String note = "note~<p>Text &#124; &#126; &amp;#44;</p>";
                String choices = "zone~EU&#126;West|route~KE&#124;2|company~R&amp;D";
                List<String> data = List.of("packages~A,B", "packages~A&#44;B", "packages~&amp;#44;",
                    "packages~A&#44;B|" + note, "packages~A,B|" + note, "packages~A&amp;#44;B|" + note,
                    choices + "|packages~X&#44;Y|" + note, note + "|" + choices + "|packages~Z");
                for (String value : data) {
                    FormsEntity form = new FormsEntity();
                    form.setFormName(name);
                    form.setDomainId(domainId);
                    form.setUserId(-1L);
                    form.setCreateDate(new Date());
                    form.setData(value);
                    forms.save(form);
                }
                manager.flush();
                manager.clear();

                var page = PageRequest.of(0, 10);
                var stored = forms.getFormAllData(name, domainId, new Date(0), new Date(System.currentTimeMillis() + 10000), page);
                String filteredNote = new XssAttributeConverter().convertToEntityAttribute(note);
                // Only the HTML note may change, regardless of the other answers or their order.
                var expected = data.stream().map(row -> row.replace(note, filteredNote)).sorted().toList();
                assertEquals(expected, stored.stream().sorted().toList());
                var service = new FormsServiceImpl(forms, null, null, null);
                var matches = service.findInDataByColumns(name, new UserDetails(), Map.of("searchCol_packages", "A,B"), page);
                assertEquals(4, matches.getTotalElements());
                for (FormsEntity form : matches) assertEquals("A,B", form.getColumnNamesAndValues().get("packages"));
            } finally {
                // Some development databases use MyISAM for forms, where rollback alone leaves the rows behind.
                try {
                    forms.deleteAllByFormNameAndDomainIdAndCreateDateNotNull(name, domainId);
                    forms.flush();
                } finally {
                    manager.getTransaction().rollback();
                }
            }
        }
    }

    /** Editor and manual includes match the full name, even when another form shares its prefix. */
    @Test
    void findsQuotedAndUnquotedIncludesByExactName() {
        String name = "contact" + UUID.randomUUID().toString().replace("-", "");
        try (EntityManager manager = factory.getObject().createEntityManager()) {
            manager.getTransaction().begin();
            try {
                FormsRepository forms = new JpaRepositoryFactory(manager).getRepository(FormsRepository.class);
                String nextParameter = ", insertDateTime=1";
                DocDetails encoded = savePage(manager, "&quot;" + name + "&quot;" + nextParameter);
                DocDetails doubleQuoted = savePage(manager, "\"" + name + "\"" + nextParameter);
                DocDetails unquoted = savePage(manager, name + nextParameter);
                DocDetails unquotedLast = savePage(manager, name);
                savePage(manager, "'" + name + "'" + nextParameter);
                for (String quote : new String[] {"&quot;", "\"", ""}) {
                    savePage(manager, quote + name + "2" + quote + nextParameter);
                }
                savePage(manager, name + "2");
                manager.flush();

                String prefix = "%!INCLUDE(sk.iway.iwcm.components.multistep~_form.mvc.MultistepFormApp, formName=";
                Set<Long> expectedIds = Set.of(encoded.getId(), doubleQuoted.getId(), unquoted.getId(), unquotedLast.getId());
                assertEquals(expectedIds, new HashSet<>(forms.findDocIdsByFormInclude(
                    prefix + "&quot;" + name + "&quot;%", prefix + "\"" + name + "\"%",
                    prefix + name + ")!%", prefix + name + ",%")));
            } finally {
                manager.getTransaction().rollback();
            }
        }
    }

    private static DocDetails savePage(EntityManager manager, String parameters) {
        DocDetails page = new DocDetails();
        page.setTitle("Form include test");
        page.setNavbar(page.getTitle());
        page.setDateCreated(System.currentTimeMillis());
        page.setData("!INCLUDE(sk.iway.iwcm.components.multistep_form.mvc.MultistepFormApp, formName=" + parameters + ")!");
        page.setDataAsc(page.getData());
        manager.persist(page);
        return page;
    }
}
