package cn.bluejoe.elfinder.controller.executor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import cn.bluejoe.elfinder.controller.executors.OpenCommandExecutor;
import sk.iway.iwcm.system.elfinder.IwcmDocGroupFsVolume;
import sk.iway.iwcm.system.elfinder.IwcmFsVolume;

class AbstractCommandExecutorTest {

    @Test
    void disablesOnlyUploadForPageGroupsAndRestoresItForFileFolders() {
        AbstractCommandExecutor executor = new OpenCommandExecutor();
        MockHttpServletRequest request = new MockHttpServletRequest();
        FsItemEx cwd = mock(FsItemEx.class);

        when(cwd.getVolume()).thenReturn(new IwcmDocGroupFsVolume("Pages"));
        assertArrayEquals(new String[]{"upload"}, (String[]) executor.getOptions(request, cwd).get("disabled"));

        when(cwd.getVolume()).thenReturn(mock(IwcmFsVolume.class));
        assertArrayEquals(new String[0], (String[]) executor.getOptions(request, cwd).get("disabled"));
    }
}
