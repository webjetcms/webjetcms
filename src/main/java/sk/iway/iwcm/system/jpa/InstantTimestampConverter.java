package sk.iway.iwcm.system.jpa;

import java.sql.Timestamp;
import java.time.Instant;

import org.eclipse.persistence.mappings.DatabaseMapping;
import org.eclipse.persistence.mappings.DirectToFieldMapping;
import org.eclipse.persistence.mappings.converters.TypeConversionConverter;
import org.eclipse.persistence.sessions.Session;

/** Converts JDBC timestamps and jTDS DATETIME2 strings to instants without parsing them as ISO-8601 text. */
public class InstantTimestampConverter extends TypeConversionConverter {
    private static final long serialVersionUID = 1L;

    public InstantTimestampConverter() {
        setDataClass(Timestamp.class);
        setObjectClass(Instant.class);
    }

    /** Keeps SQL Server parameters textual so EclipseLink does not convert them back to rounded timestamps. */
    @Override
    public void initialize(DatabaseMapping mapping, Session session) {
        super.initialize(mapping, session);
        if (session.getPlatform().isSQLServer() && mapping instanceof DirectToFieldMapping directMapping) {
            directMapping.setFieldClassification(String.class);
        }
    }

    /** Preserves DATETIME2 precision instead of sending jTDS's rounded legacy DATETIME parameters. */
    @Override
    public Object convertObjectValueToDataValue(Object value, Session session) {
        if (value == null) return null;
        Timestamp timestamp = Timestamp.from((Instant) value);
        if (session.getPlatform().isSQLServer()) return timestamp.toString();
        return timestamp;
    }
}
