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
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.editor.rest.GroupsRestController;
import sk.iway.iwcm.editor.rest.WebpagesRestController;

/** Keeps the authorized result order and pagination while omitting editor records and selection options. */
@ControllerAdvice(assignableTypes = {WebpagesRestController.class, GroupsRestController.class})
public class WebpageListToolResponseAdvice implements ResponseBodyAdvice<Object> {

    public record PageSummary(int id, int groupId, String title, String virtualPath, boolean available) {
        private PageSummary(DocDetails page) {
            this(page.getDocId(), page.getGroupId(), page.getTitle(), page.getVirtualPath(), page.isAvailable());
        }
    }

    public record GroupSummary(int groupId, int parentGroupId, String groupName, String fullPath, int defaultDocId, int tempId) {
        private GroupSummary(GroupDetails folder) {
            this(folder.getGroupId(), folder.getParentGroupId(), folder.getGroupName(), folder.getFullPath(),
                    folder.getDefaultDocId(), folder.getTempId());
        }
    }

    /** The tool catalog and MVC use the same row type for each supported list handler. */
    public static Class<?> summaryType(MethodParameter returnType) {
        var method = returnType.getMethod();
        if (method == null) return null;
        var controller = returnType.getContainingClass();
        boolean getAll = "getAll".equals(method.getName());
        if (getAll && GroupsRestController.class.isAssignableFrom(controller)) return GroupSummary.class;
        if ((getAll || "findByColumns".equals(method.getName())) && WebpagesRestController.class.isAssignableFrom(controller))
            return PageSummary.class;
        return null;
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return summaryType(returnType) != null;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
            Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof Page<?> pages && request instanceof ServletServerHttpRequest servlet
                && AiToolService.isToolRequest(servlet.getServletRequest(), returnType.getContainingClass())) {
            if (summaryType(returnType) == GroupSummary.class) return pages.map(row -> new GroupSummary((GroupDetails) row));
            return pages.map(row -> new PageSummary((DocDetails) row));
        }
        return body;
    }
}
