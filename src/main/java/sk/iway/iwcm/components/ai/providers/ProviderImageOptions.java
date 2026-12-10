package sk.iway.iwcm.components.ai.providers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.webjetcms.ai.image.ImageOptionDefinition;
import com.webjetcms.ai.image.ImageOptions;

import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.dto.InputDataDTO;
import sk.iway.iwcm.i18n.Prop;

/** Maps the same provider options to editor controls and back to image request parameters. */
final class ProviderImageOptions {
    private final Map<String, ImageOptionDefinition> definitions;
    private final String sizeKey;
    private final String ratioKey;

    ProviderImageOptions(Map<String, ImageOptionDefinition> definitions) {
        this.definitions = definitions;
        sizeKey = definitions.containsKey(ImageOptions.SIZE) ? ImageOptions.SIZE : "resolution";
        ratioKey = definitions.containsKey("aspectRatio") ? "aspectRatio" : "aspect_ratio";
    }

    ImageOptions fromInput(InputDataDTO input) {
        ImageOptions.Builder options = ImageOptions.builder();
        if (definitions.containsKey(ImageOptions.COUNT) && input.getImageCount() != null) {
            options.count(input.getImageCount());
        }
        if (definitions.containsKey(ImageOptions.QUALITY) && Tools.isNotEmpty(input.getImageQuality())) {
            options.quality(input.getImageQuality());
        }
        if (definitions.containsKey(sizeKey) && Tools.isNotEmpty(input.getImageSize())) {
            if (ImageOptions.SIZE.equals(sizeKey)) options.size(input.getImageSize());
            else options.providerOption(sizeKey, input.getImageSize());
        }
        if (definitions.containsKey(ratioKey) && Tools.isNotEmpty(input.getImageRatio())) {
            options.providerOption(ratioKey, input.getImageRatio());
        }
        return options.build();
    }

    String controls(Prop prop) {
        List<String> controls = new ArrayList<>();
        ImageOptionDefinition count = definitions.get(ImageOptions.COUNT);
        if (count != null) controls.add(imageCountControl(count, prop));
        addChoiceControl(controls, "imageSize", definitions.get(sizeKey), prop);
        addChoiceControl(controls, "imageQuality", definitions.get(ImageOptions.QUALITY), prop);
        addChoiceControl(controls, "imageRatio", definitions.get(ratioKey), prop);
        if (controls.isEmpty()) return "";

        String columnClass = "col-sm-" + (12 / controls.size());
        StringBuilder html = new StringBuilder("<div class='bonus-content row mt-3'>");
        for (String control : controls) {
            html.append("<div class='").append(columnClass).append("'>").append(control).append("</div>");
        }
        return html.append("</div>").toString();
    }

    private static String imageCountControl(ImageOptionDefinition definition, Prop prop) {
        long minimum = definition.minimum() == null ? 1 : definition.minimum();
        String maximum = definition.maximum() == null ? "" : " max='" + definition.maximum() + "'";
        return """
            <label for='bonusContent-imageCount'>%s</label>
            <input id='bonusContent-imageCount' type='number' class='form-control' min='%d'%s value='%d'>
            """.formatted(
                Tools.escapeHtml(prop.getText("components.ai_assistants.imageCount")),
                minimum,
                maximum,
                minimum
            );
    }

    private static void addChoiceControl(
        List<String> controls,
        String fieldName,
        ImageOptionDefinition definition,
        Prop prop
    ) {
        if (definition == null || definition.allowedValues().isEmpty()) return;
        StringBuilder options = new StringBuilder();
        for (String value : definition.allowedValues()) {
            String escapedValue = Tools.escapeHtml(value);
            options.append("<option value='").append(escapedValue).append("'>")
                .append(escapedValue).append("</option>");
        }
        controls.add("""
            <label for='bonusContent-%s'>%s</label>
            <select id='bonusContent-%s' class='form-control'>%s</select>
            """.formatted(
                fieldName,
                Tools.escapeHtml(prop.getText("components.ai_assistants." + fieldName)),
                fieldName,
                options
            ));
    }
}
