package sk.iway.iwcm.components.forms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.eclipse.persistence.descriptors.RelationalDescriptor;
import org.eclipse.persistence.internal.jpa.metamodel.MetamodelImpl;
import org.eclipse.persistence.internal.jpa.querydef.CriteriaBuilderImpl;
import org.eclipse.persistence.internal.jpa.querydef.CriteriaQueryImpl;
import org.eclipse.persistence.internal.sessions.DatabaseSessionImpl;
import org.eclipse.persistence.platform.database.SQLServerPlatform;
import org.eclipse.persistence.sessions.DatabaseLogin;
import org.eclipse.persistence.sessions.DatabaseRecord;
import org.eclipse.persistence.sessions.Project;
import org.junit.jupiter.api.Test;

import sk.iway.iwcm.Constants;

/** Checks the SQL generated for form filters without connecting to SQL Server. */
class FormsSearchSqlTest {

    /** SQL Server requires converting ntext before REPLACE, while plain searches use LIKE directly. */
    @Test
    void castsFormDataOnlyForCommaSearches() {
        int originalDatabaseType = Constants.DB_TYPE;
        try {
            Constants.DB_TYPE = Constants.DB_MSSQL;
            String withComma = searchSql("A,B");
            assertTrue(withComma.contains("replace(CAST(data AS NVARCHAR(MAX)), ?, ?) LIKE ?"), withComma);
            String plain = searchSql("ABC");
            assertTrue(plain.contains("data LIKE ?"), plain);
        } finally {
            Constants.DB_TYPE = originalDatabaseType;
        }
    }

    private static String searchSql(String value) {
        var project = new Project(new DatabaseLogin(new SQLServerPlatform()));
        var descriptor = new RelationalDescriptor();
        descriptor.setJavaClass(FormsEntity.class);
        descriptor.setTableName("forms");
        descriptor.addPrimaryKeyFieldName("id");
        descriptor.addDirectMapping("id", "id");
        descriptor.addDirectMapping("formName", "form_name");
        descriptor.addDirectMapping("domainId", "domain_id");
        descriptor.addDirectMapping("createDate", "create_date");
        descriptor.addDirectMapping("data", "data");
        project.addDescriptor(descriptor);

        var session = (DatabaseSessionImpl) project.createDatabaseSession();
        session.initializeDescriptors();
        var metamodel = new MetamodelImpl(session);
        metamodel.initialize(FormsEntity.class.getClassLoader());
        var builder = new CriteriaBuilderImpl(metamodel);
        var criteria = (CriteriaQueryImpl<FormsEntity>) builder.createQuery(FormsEntity.class);
        var root = criteria.from(FormsEntity.class);
        var service = new FormsServiceImpl(null, null, null, null);
        var filter = service.getSearchConditions("demo", 1, Map.of("searchCol_packages", value));
        criteria.select(root).where(filter.toPredicate(root, criteria, builder));

        var query = criteria.translate();
        query.prepareCall(session, new DatabaseRecord());
        return query.getSQLString();
    }
}
