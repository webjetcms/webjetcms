package sk.iway.iwcm.components.forms;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;

/**
 * Filters each answer independently so HTML in one field cannot double-escape another field's value.
 * EclipseLink reads the type arguments from the directly declared AttributeConverter interface.
 */
@Converter
public class FormDataAttributeConverter extends XssAttributeConverter implements AttributeConverter<String, String> {
    @Override
    public String convertToEntityAttribute(String data) {
        // Avoid splitting plain submissions while keeping the standard JPA filtering policy.
        if (data == null || (!data.contains("<") && !data.contains(">"))) return super.convertToEntityAttribute(data);

        // SaveFormService encodes pipes inside values as &#124;. Only raw pipes separate answers.
        String[] answers = data.split("\\|", -1);
        for (int i = 0; i < answers.length; i++) {
            answers[i] = super.convertToEntityAttribute(answers[i]);
        }
        return String.join("|", answers);
    }
}
