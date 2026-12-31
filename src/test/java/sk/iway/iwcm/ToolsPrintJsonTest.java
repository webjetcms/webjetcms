package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockPageContext;

/** Verifies that Tools preserves the JSON and legacy JSONP output of JsonTools. */
class ToolsPrintJsonTest {
    private final JSONArray data = new JSONArray().put("News").put(42);

    @SuppressWarnings("deprecation")
    private String render(String callback) throws IOException {
        var page = new MockPageContext();
        JsonTools.printJSON(page.getOut(), data, callback);
        var delegated = new MockPageContext();
        Tools.printJSON(delegated.getOut(), data, callback);
        assertEquals(page.getContentAsString(), delegated.getContentAsString());
        return page.getContentAsString().stripTrailing();
    }

    @Test
    void printsPlainJsonByDefault() throws IOException {
        var page = new MockPageContext();
        JsonTools.printJSON(page.getOut(), data);
        var delegated = new MockPageContext();
        Tools.printJSON(delegated.getOut(), data);
        assertEquals(page.getContentAsString(), delegated.getContentAsString());
        assertEquals(data.toString(4), page.getContentAsString().stripTrailing());
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "showNews", "ShowNews2", "jQuery3710123456789_123456789"})
    void preservesSimpleCallbackNames(String callback) throws IOException {
        assertEquals(callback + "(" + data.toString(4) + ");", render(callback));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", " news", "news ", "news\n", "news\r\n", "1news", "_news", "správy",
            "news.show", "show-news", "show()", "news[0]", "$news", "news;", "while", "import", "eval"})
    void fallsBackToPlainJsonForInvalidCallbacks(String callback) throws IOException {
        assertEquals(data.toString(4), render(callback));
    }

    @Test
    void rejectsLongCallbackNamesWithoutTruncatingThem() throws IOException {
        String name = "a".repeat(128);
        assertEquals(name + "(" + data.toString(4) + ");", render(name));
        assertEquals(data.toString(4), render(name + "a"));
    }
}
