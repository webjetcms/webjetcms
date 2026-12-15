package sk.iway.webjet.v9;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.mappings.DirectToFieldMapping;
import org.eclipse.persistence.sequencing.Sequence;
import org.eclipse.persistence.sessions.Session;
import org.eclipse.persistence.sessions.SessionCustomizer;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.system.jpa.InstantTimestampConverter;
import sk.iway.iwcm.system.jpa.WJGenSequence;

/**
 * SessionCustomizer modifikuje mena @Table anotacie, kedze v Oracle mame inak pomenovane DB tabulky
 * credits: https://gist.github.com/iromu/6864061
 */
public class JpaSessionCustomizer implements SessionCustomizer {

    @Override
    public void customize(Session session) throws SQLException {
        if (session.getPlatform().isSQLServer()) {
            configureInstantMappings(session);
        }

        if (Constants.DB_TYPE == Constants.DB_ORACLE) {
            Logger.println(JpaSessionCustomizer.class, "JPA customize=" + session);

            for (ClassDescriptor descriptor : session.getDescriptors().values()) {
                String tableName = descriptor.getTableName();
                if ("_conf_".equals(tableName)) {
                    descriptor.setTableName("webjet_conf");
                } else if ("_conf_prepared_".equals(tableName)) {
                    descriptor.setTableName("webjet_conf_prepared");
                } else if ("_modules_".equals(tableName)) {
                    descriptor.setTableName("webjet_modules");
                } else if ("_adminlog_".equals(tableName)) {
                    descriptor.setTableName("webjet_adminlog");
                } else if ("_db_".equals(tableName)) {
                    descriptor.setTableName("webjet_db");
                } else if ("_properties_".equals(tableName)) {
                    descriptor.setTableName("webjet_properties");
                }
                Logger.println(JpaSessionCustomizer.class, "Changing JPA tableName from=" + tableName + " to=" + descriptor.getTables());
            }
        }

        if (session.getLogin().getDatasourcePlatform().getSequences() != null) {
            /**
             * Replace default EclipseLink.TableSequence with our WJGenSequence using PkeyGenerator
             */
            Set<Map.Entry<String, Sequence>> entrySet = session.getLogin().getDatasourcePlatform().getSequences().entrySet();
            for (Map.Entry<String, Sequence> entry : entrySet) {
                Logger.debug(getClass(), "sequence=" + entry.getKey() + " " + entry.getValue().getClass());

                if (entry.getValue() instanceof org.eclipse.persistence.sequencing.TableSequence) {
                    WJGenSequence wjgen = new WJGenSequence(entry.getKey());
                    session.getLogin().addSequence(wjgen);
                }
            }
        }
    }

    /**
     * Registers {@link InstantTimestampConverter} as the default for directly mapped {@link Instant}
     * attributes on SQL Server. Configuring it once per persistence unit lets entities declare plain
     * {@code Instant} fields and consistently store them as UTC in {@code DATETIME2(3)} columns.
     * An explicit converter on an attribute takes precedence.
     *
     * @param session the SQL Server session whose entity mappings are being initialized
     */
    private static void configureInstantMappings(Session session) {
        for (ClassDescriptor descriptor : session.getDescriptors().values()) {
            for (var mapping : descriptor.getMappings()) {
                if (mapping instanceof DirectToFieldMapping direct && !direct.hasConverter()) {
                    // The customizer runs before EclipseLink resolves the mapped field or getter.
                    var accessor = direct.getAttributeAccessor();
                    accessor.initializeAttributes(descriptor.getJavaClass());
                    if (accessor.getAttributeClass() == Instant.class) {
                        direct.setConverter(new InstantTimestampConverter());
                    }
                }
            }
        }
    }
}
