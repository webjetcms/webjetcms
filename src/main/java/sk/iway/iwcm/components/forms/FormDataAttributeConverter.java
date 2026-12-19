package sk.iway.iwcm.components.forms;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;

/**
 * Preserves checkbox delimiters when HTML in another answer makes JPA escape the entire row.
 * EclipseLink reads the type arguments from the directly declared AttributeConverter interface.
 */
@Converter
public class FormDataAttributeConverter extends XssAttributeConverter implements AttributeConverter<String, String> {
    @Override
    public String convertToEntityAttribute(String data) {
        String filtered = super.convertToEntityAttribute(data);
        if (filtered == null || filtered.equals(data) || !data.contains(FormsService.ESCAPED_CHOICE_COMMA)) return filtered;
        return filtered.replace("&amp;#44;", FormsService.ESCAPED_CHOICE_COMMA)
            .replace("&amp;#124;", "&#124;").replace("&amp;#126;", "&#126;");
    }
}
