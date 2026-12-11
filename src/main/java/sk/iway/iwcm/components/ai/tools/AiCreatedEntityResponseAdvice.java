package sk.iway.iwcm.components.ai.tools;

import java.util.StringJoiner;

import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import sk.iway.iwcm.Logger;
import sk.iway.iwcm.components.ai.tools.registry.AiToolRegistry;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.databind.json.JsonMapper;

/** Publishes navigation separately from the REST response passed back to the assistant. */
@ControllerAdvice(annotations = AiTool.class)
@Order(1)
public class AiCreatedEntityResponseAdvice implements ResponseBodyAdvice<Object> {
    static final String HEADER = "X-WebJET-AI-Created-Entities";
    private static final JsonMapper JSON = JsonMapper.builder().enable(JsonWriteFeature.ESCAPE_NON_ASCII).build();

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return returnType.hasMethodAnnotation(AiToolResultLink.class) || returnType.getContainingClass().isAnnotationPresent(AiToolResultLink.class);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType type, Class<? extends HttpMessageConverter<?>> converter,
            ServerHttpRequest request, ServerHttpResponse response) {
        if (!(request instanceof ServletServerHttpRequest servlet) || !(response instanceof ServletServerHttpResponse target)) return body;
        var call = servlet.getServletRequest();
        int status = target.getServletResponse().getStatus();
        if (status < 200 || status >= 300 || !(call.getAttribute(AiToolService.WRITE) instanceof AiToolProtocol.Call write)
                || !(call.getAttribute(AiToolService.TARGET) instanceof AiToolRegistry.Entry entry)) return body;
        try {
            var header = new StringJoiner(",", "[", "]");
            for (var link : AiCreatedEntity.resolve(entry, write.arguments(), () -> JSON.convertValue(body, Object.class))) {
                String json = JSON.writeValueAsString(link);
                // Leave room for normal response headers on containers with the default 8 KiB limit.
                if (header.length() + json.length() + 1 > 6144) break;
                header.add(json);
            }
            if (header.length() > 2) response.getHeaders().set(HEADER, header.toString());
        } catch (RuntimeException invalidLink) {
            // Navigation is optional; the endpoint may already have committed its writes.
            Logger.warn(AiCreatedEntityResponseAdvice.class, "Cannot build result link for {}", write.name(), invalidLink);
        }
        return body;
    }
}
