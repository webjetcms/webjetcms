package sk.iway.iwcm.branch;

import java.io.IOException;
import jakarta.persistence.EntityManagerFactory;
import sk.iway.iwcm.*;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.system.cluster.ClusterDB;

/** Cache invalidation for direct JDBC and filesystem publication writes. */
final class BranchPublishEffects {
    private BranchPublishEffects() { }

    static void refreshReaders() {
        evictJpa();
        GroupsDB.getInstance(true);
        DocDB.getInstance(true);
        TemplatesDB.getInstance(true);
        Cache.getInstance().clearAll();
        // The folder, page and template caches notify the cluster on a forced refresh.
        ClusterDB.addRefresh(Cache.class);
    }

    private static void evictJpa() {
        EntityManagerFactory spring=Tools.getSpringBean("webjet2022EntityManager",EntityManagerFactory.class);
        if(spring!=null)spring.getCache().evictAll();
        // The legacy iwcm unit coexists with Spring's unit in this installation.
        try {
            EntityManagerFactory legacy=DBPool.getEntityManagerFactory("iwcm");
            if(legacy!=null&&legacy!=spring)legacy.getCache().evictAll();
        } catch(NullPointerException absent) {
            if(Tools.getSpringContext()!=null)throw absent;
        }
    }

    static void invalidateFile(String target) throws IOException {
        sk.iway.iwcm.io.FilePublication.invalidateCache(target);
    }
}
