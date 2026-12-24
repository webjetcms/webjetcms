package sk.iway.iwcm.gallery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.StreamingResolution;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;

class GalleryActionBeanSecurityTest {

    @Test
    void anonymousVisitorCannotStartImageDownload() {
        HttpSession session = mock(HttpSession.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        GalleryActionBean bean = actionBean(session, response);

        try (MockedStatic<FileTools> fileTools = org.mockito.Mockito.mockStatic(FileTools.class)) {
            assertInstanceOf(StreamingResolution.class, bean.saveImage());
            verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
            fileTools.verifyNoInteractions();
        }
    }

    @Test
    void administratorWithoutGalleryOrWebpagesPermissionCannotStartImageDownload() {
        HttpSession session = mock(HttpSession.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Identity user = mock(Identity.class);
        when(session.getAttribute(Constants.USER_KEY)).thenReturn(user);
        when(user.isAdmin()).thenReturn(true);
        GalleryActionBean bean = actionBean(session, response);

        try (MockedStatic<FileTools> fileTools = org.mockito.Mockito.mockStatic(FileTools.class)) {
            assertInstanceOf(StreamingResolution.class, bean.saveImage());
            verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
            fileTools.verifyNoInteractions();
        }
    }

    @Test
    void administratorCannotWriteOutsideAuthorizedFolder() {
        HttpSession session = mock(HttpSession.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Identity user = mock(Identity.class);
        when(session.getAttribute(Constants.USER_KEY)).thenReturn(user);
        when(user.isAdmin()).thenReturn(true);
        when(user.isEnabledItem("menuGallery")).thenReturn(true);
        when(user.isFolderWritable("/images/gallery")).thenReturn(false);
        GalleryActionBean bean = actionBean(session, response);
        bean.setImg("https://example.com/image_123.jpg");
        bean.setFileName("image_123");
        bean.setVirtualPath("/images/gallery");
        bean.setWidth(100);
        bean.setHeight(100);

        try (MockedStatic<FileTools> fileTools = org.mockito.Mockito.mockStatic(FileTools.class)) {
            assertInstanceOf(StreamingResolution.class, bean.saveImage());
            verify(user).isFolderWritable("/images/gallery");
            fileTools.verify(() -> FileTools.downloadFile(anyString(), anyString(), any(), anyInt(), anyInt()), never());
        }
    }

    @Test
    void rejectsEncodedFileNamesAndEscapingPaths() {
        assertEquals("image_123.jpg", GalleryActionBean.getSafeImageFileName("https://example.com/image_123.jpg"));
        assertNull(GalleryActionBean.getSafeImageFileName("https://example.com/image.mp4%2ejsp"));
        assertNull(GalleryActionBean.getSafeImageFileName("https://example.com/image_123.jsp"));
        assertTrue(GalleryActionBean.isSafeUploadPath("/images/gallery"));
        assertFalse(GalleryActionBean.isSafeUploadPath("/images/gallery/../../tmp"));
        assertFalse(GalleryActionBean.isSafeUploadPath("/tmp"));
        assertFalse(GalleryActionBean.isSafeUploadPath("/images%2fgallery"));
    }

    private GalleryActionBean actionBean(HttpSession session, HttpServletResponse response) {
        ActionBeanContext context = mock(ActionBeanContext.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(context.getRequest()).thenReturn(request);
        when(context.getResponse()).thenReturn(response);
        when(request.getSession()).thenReturn(session);
        GalleryActionBean bean = new GalleryActionBean();
        bean.setContext(context);
        return bean;
    }
}
