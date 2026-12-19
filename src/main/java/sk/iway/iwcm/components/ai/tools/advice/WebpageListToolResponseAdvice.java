package sk.iway.iwcm.components.ai.tools.advice;

import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.editor.rest.WebpagesRestController;

/** Keeps the authorized result order and pagination while omitting editor records and selection options. */
@ControllerAdvice(assignableTypes = WebpagesRestController.class)
public class WebpageListToolResponseAdvice implements ResponseBodyAdvice<Object> {

    public record PageSummary(int id, int groupId, String title, String virtualPath, boolean available) {
        private PageSummary(DocDetails page) {
            this(page.getDocId(), page.getGroupId(), page.getTitle(), page.getVirtualPath(), page.isAvailable());
        }
    }

    /** The tool catalog and MVC must use the same projection for both list handlers. */
    public static boolean isWebpageList(MethodParameter returnType) {
        var method = returnType.getMethod();
        return method != null && WebpagesRestController.class.isAssignableFrom(returnType.getContainingClass())
                && ("getAll".equals(method.getName()) || "findByColumns".equals(method.getName()));
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return isWebpageList(returnType);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
            Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof Page<?> pages && request instanceof ServletServerHttpRequest servlet
                && AiToolService.isToolRequest(servlet.getServletRequest(), WebpagesRestController.class)) {
            return pages.map(row -> new PageSummary((DocDetails) row));
        }
        return body;
    }
}
