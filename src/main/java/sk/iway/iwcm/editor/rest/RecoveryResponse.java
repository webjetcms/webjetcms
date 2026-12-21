package sk.iway.iwcm.editor.rest;

import java.util.List;

import lombok.Getter;
import sk.iway.iwcm.system.datatable.DatatableResponse;

/** Recovery notices can be deduplicated and are not a reliable record of the selected IDs. */
@Getter
final class RecoveryResponse<T> extends DatatableResponse<T> {
    private final List<Long> recoveredIds;
    private final List<Long> failedIds;

    RecoveryResponse(List<Long> recoveredIds, List<Long> failedIds) {
        this.recoveredIds = recoveredIds;
        this.failedIds = failedIds;
    }
}
