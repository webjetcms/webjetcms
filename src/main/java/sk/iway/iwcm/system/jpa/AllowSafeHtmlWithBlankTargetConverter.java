package sk.iway.iwcm.system.jpa;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Applies the shared safe HTML policy on read, also allowing links to open in a new tab. */
@Converter(autoApply = false)
public class AllowSafeHtmlWithBlankTargetConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String value) {
        return value;
    }

    @Override
    public String convertToEntityAttribute(String value) {
        return AllowSafeHtmlAttributeConverter.sanitizeOnRead(value, true);
    }
}
