package sk.iway.iwcm.components.file_archiv;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.BeanUtils;

/** Repository/save doubles exercise the real controller, service and disk write path. */
class FileArchiveMoveBehindTest extends FileArchiveMoveBehindContract {
    private final Map<Long, FileArchivatorBean> rows = new LinkedHashMap<>();

    @Override
    protected void openRepository() {
        try { for (FileArchivatorBean row : fixtures()) rows.put(row.getId(), row); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
        repository = mock(FileArchiveRepository.class);
        when(repository.findFirstByIdAndDomainId(anyLong(), anyInt())).thenAnswer(call -> {
            FileArchivatorBean row = rows.get(call.getArgument(0));
            return row == null || row.getDomainId() != (int) call.getArgument(1) ? Optional.empty() : Optional.of(editable(row));
        });
        when(repository.findAllByReferenceIdAndUploadedAndDomainId(anyLong(), anyInt(), anyInt())).thenAnswer(call -> {
            List<FileArchivatorBean> result = new ArrayList<>();
            for (FileArchivatorBean row : rows.values())
                if (row.getReferenceId().equals(call.getArgument(0)) && row.getUploaded().equals(call.getArgument(1))
                    && row.getDomainId().equals(call.getArgument(2))) result.add(editable(row));
            return result;
        });
    }

    private FileArchivatorBean editable(FileArchivatorBean row) {
        FileArchivatorBean copy = new FileArchivatorBean();
        BeanUtils.copyProperties(row, copy);
        FileArchivatorBean result = spy(copy);
        doAnswer(call -> {
            if (result.getId() < 1) result.setId(1000L);
            FileArchivatorBean saved = new FileArchivatorBean();
            BeanUtils.copyProperties(result, saved);
            rows.put(saved.getId(), saved);
            return true;
        }).when(result).saveWithDebugLog(any(), anyString());
        return result;
    }

    @Override
    protected List<FileArchivatorBean> committedRows() {
        return new ArrayList<>(rows.values());
    }

    @Override
    protected void closeRepository() { }
}
