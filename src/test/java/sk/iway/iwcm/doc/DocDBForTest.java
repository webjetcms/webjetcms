package sk.iway.iwcm.doc;

import org.mockito.MockedStatic;

import gnu.trove.TObjectIntHashMap;

/**
 * This class is used for testing purposes only,
 * allowing to access protected methods in DocDB.
 */
public class DocDBForTest {

    private DocDB docDB;
    private int startDocId = 500;

    public DocDBForTest() {
        //private constructor
        this.docDB = DocDB.getInstance();
    }

    /** Use the same cache for normal lookups and link resolution during history mapping. */
    public static void stubInstances(MockedStatic<DocDB> access, DocDB cache) {
        access.when(DocDB::getInstance).thenReturn(cache);
        access.when(DocDB::getInstanceWithoutPublishCheck).thenReturn(cache);
    }

    public void addUrlToInternalCache(DocDetails doc, GroupDetails group) {
        if (doc.getDocId() < 1) {
            doc.setDocId(startDocId++);
        }
        TObjectIntHashMap<String> mUrls = docDB.getUrlsByUrlDomains(group.getDomainName(), false);
        mUrls.put(doc.getVirtualPath(), doc.getDocId());
    }

}
