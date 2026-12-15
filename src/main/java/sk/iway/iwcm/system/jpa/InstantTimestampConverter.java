package sk.iway.iwcm.system.jpa;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.eclipse.persistence.mappings.DatabaseMapping;
import org.eclipse.persistence.mappings.DirectToFieldMapping;
import org.eclipse.persistence.mappings.converters.TypeConversionConverter;
import org.eclipse.persistence.sessions.Session;

/**
 * Preserves an {@link Instant} to millisecond precision in SQL Server {@code DATETIME2(3)} columns.
 * jTDS sends JDBC {@link Timestamp} parameters as legacy {@code DATETIME}, which can round the
 * milliseconds before the value reaches the column. Binding the UTC date and time as text preserves
 * all three fractional digits.
 *
 * <p>jTDS returns {@code DATETIME2} as text without an offset, which EclipseLink cannot parse
 * directly as an {@code Instant}. Reading that text as UTC matches the write convention and keeps
 * the two occurrences of a local time during the autumn clock change distinct. This matters for
 * deadlines such as the expiry of a device verification link.
 */
public class InstantTimestampConverter extends TypeConversionConverter {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter SQL_SERVER_UTC = DateTimeFormatter
        .ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS", Locale.ROOT).withZone(ZoneOffset.UTC);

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
        Instant instant = (Instant) value;
        if (session.getPlatform().isSQLServer()) return SQL_SERVER_UTC.format(instant);
        return Timestamp.from(instant);
    }

    /** jTDS returns DATETIME2 as a timestamp string with a space between the date and time. */
    @Override
    public Object convertDataValueToObjectValue(Object value, Session session) {
        if (value == null) return null;
        if (session.getPlatform().isSQLServer()) {
            return LocalDateTime.parse(value.toString().replace(' ', 'T')).toInstant(ZoneOffset.UTC);
        }
        return super.convertDataValueToObjectValue(value, session);
    }
}
