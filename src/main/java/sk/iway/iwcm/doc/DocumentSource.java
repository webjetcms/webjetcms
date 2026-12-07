package sk.iway.iwcm.doc;

import java.sql.PreparedStatement;
import java.sql.SQLException;

/** SQL relation with alias d used before applying page criteria, counting and paging. */
public interface DocumentSource {
    DocumentSource MAIN = () -> "documents d";

    static DocumentSource current() {
        WorkingPageView view = WorkingPageView.current();
        return view == null ? MAIN : view.documentSource();
    }

    String sql();

    /** Binds source parameters and returns the first index available to the outer query. */
    default int bind(PreparedStatement statement, int firstIndex) throws SQLException {
        return firstIndex;
    }
}
