package sk.iway.iwcm.components.ai.tools;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriUtils;

import com.fasterxml.jackson.annotation.JsonInclude;
import sk.iway.iwcm.components.ai.tools.registry.AiToolRegistry;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;

/** Destination built from a registered handler's route and the identifiers it actually returned. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AiCreatedEntity(Object id, String href, String permission, String labelKey) {

    static List<AiCreatedEntity> resolve(AiToolRegistry.Entry entry, Map<String, Object> arguments, Supplier<Object> result) {
        if (entry == null || !entry.definition().writes()) return List.of();
        AiToolResultLink route = entry.handler().getMethodAnnotation(AiToolResultLink.class);
        Set<String> suppliedIds = Set.of();
        if (route == null) {
            if (!isDatatableCreate(entry, arguments)) return List.of();
            route = entry.controllerType().getDeclaredAnnotation(AiToolResultLink.class);
            if (route != null && route.excludeSubmittedIds() && arguments != null && arguments.get("body") instanceof Map<?, ?> input)
                suppliedIds = submittedIds(route.idField(), input);
        }
        if (route == null || !validRoute(route.value())) return List.of();
        Object body = result.get();
        if (body == null || body instanceof Map<?, ?> map && hasErrors(map)) return List.of();
        List<?> rows;
        if (body instanceof List<?> list) rows = list;
        else if (body instanceof Map<?, ?> map && !map.containsKey(route.idField()) && map.get("data") instanceof List<?> list) rows = list;
        else rows = List.of(body);
        AiToolResultLink declaredRoute = route;
        var existingIds = suppliedIds;
        String contextPath = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getContextPath() : "";
        return rows.stream().filter(Map.class::isInstance)
                .map(row -> fromRow(declaredRoute, (Map<?, ?>) row, contextPath)).filter(Objects::nonNull)
                .filter(entity -> !existingIds.contains(entity.id().toString())).distinct().toList();
    }

    // Some DataTables treat an add with an existing identifier as an update.
    private static Set<String> submittedIds(String key, Map<?, ?> body) {
        if ("create".equals(body.get("action")) && body.get("data") instanceof Map<?, ?> rows)
            return rows.values().stream().filter(Map.class::isInstance).map(row -> ((Map<?, ?>) row).get(key))
                    .filter(Objects::nonNull).map(Object::toString).collect(Collectors.toSet());
        return body.get(key) == null ? Set.of() : Set.of(body.get(key).toString());
    }

    private static boolean validRoute(String route) {
        String path = route.split("[?#]", 2)[0];
        return path.startsWith("/") && !path.startsWith("//") && route.contains("{id}")
                && Arrays.stream(path.split("/")).noneMatch(p -> ".".equals(p) || "..".equals(p))
                && !route.contains("\\") && !path.contains("%") && route.chars().noneMatch(Character::isISOControl);
    }

    private static boolean hasErrors(Map<?, ?> body) {
        return (body.get("error") instanceof String error && !error.isEmpty()) || Boolean.FALSE.equals(body.get("result"))
                || (body.get("fieldErrors") instanceof List<?> errors && !errors.isEmpty())
                || (body.get("notify") instanceof List<?> notices && notices.stream()
                    .anyMatch(notice -> notice instanceof Map<?, ?> item && "error".equals(item.get("type"))));
    }

    private static boolean isDatatableCreate(AiToolRegistry.Entry entry, Map<String, Object> arguments) {
        if (entry.method() != RequestMethod.POST || !DatatableRestControllerV2.class.isAssignableFrom(entry.controllerType())) return false;
        var handler = entry.handler();
        var description = handler.getMethodAnnotation(AiToolDescription.class);
        String method = handler.getMethod().getName();
        return "add".equals(method) || (description != null && "add".equals(description.replaces()))
                || ("handleEditor".equals(method) && arguments != null && arguments.get("body") instanceof Map<?, ?> body
                    && "create".equals(body.get("action")) && body.get("importMode") == null
                    && !(body.get("dztotalchunkcount") instanceof Number count && count.longValue() > 0));
    }

    private static AiCreatedEntity fromRow(AiToolResultLink route, Map<?, ?> row, String contextPath) {
        Object id = identifier(row.get(route.idField()));
        if (id == null) return null;
        String href = contextPath + route.value().replace("{id}", UriUtils.encode(id.toString(), StandardCharsets.UTF_8));
        if (!route.optionalQueryId().isEmpty()) {
            String[] pair = route.optionalQueryId().split("=", 2);
            if (pair.length != 2) return null;
            Object extra = row.get(pair[1]);
            // The page editor returns -1 when revision history is disabled.
            if (extra != null && !(extra instanceof Number n && n.doubleValue() == -1)) {
                if (!(identifier(extra) instanceof Long number) || number > Integer.MAX_VALUE) return null;
                String[] parts = href.split("#", 2);
                href = parts[0] + (parts[0].contains("?") ? "&" : "?") + pair[0] + "=" + number
                        + (parts.length == 2 ? "#" + parts[1] : "");
            }
        }
        String label = route.labelKey();
        if (label.contains("{status}")) {
            Object status = row.get(route.statusField());
            label = status != null && status.toString().matches("[A-Za-z_]{1,48}")
                    ? label.replace("{status}", status.toString().toUpperCase(Locale.ROOT)) : "";
        }
        return new AiCreatedEntity(id, href, route.permission().isEmpty() ? null : route.permission(), label.isEmpty() ? null : label);
    }

    private static Object identifier(Object value) {
        if (value instanceof Number n && n.longValue() > 0 && n.longValue() <= 9_007_199_254_740_991L
                && n.doubleValue() == n.longValue()) return n.longValue();
        if (value instanceof String text && !text.isBlank() && text.length() <= 255 && !text.equals(".") && !text.equals("..")
                && text.chars().noneMatch(c -> Character.isISOControl(c) || c == '/' || c == '\\' || c == '%')) return text;
        return null;
    }
}
