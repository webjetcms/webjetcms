package sk.iway.iwcm.io.s3;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;

/** Verifies the bounds and invalidation of metadata caches without a network dependency. */
class S3StorageTest {
    /** Repeated sibling lookups share a listing and explicit invalidation forces a new request. */
    @Test
    void sharesListingsUntilInvalidated() {
        MinioClient client = mock(MinioClient.class);
        when(client.listObjects(any(ListObjectsArgs.class))).thenReturn(List.of());
        S3Storage storage = new S3Storage(client, "autotest", 5000, 2);
        assertNull(storage.metadata("domain/files/one"));
        assertNull(storage.metadata("domain/files/two"));
        verify(client, times(1)).listObjects(any(ListObjectsArgs.class));
        storage.clearCache();
        storage.metadata("domain/files/one");
        verify(client, times(2)).listObjects(any(ListObjectsArgs.class));
    }

    /** A slow gallery listing does not hold up metadata checks for a cached sibling directory. */
    @Test
    void cachedDownloadDoesNotWaitForAnotherDirectory() throws Exception {
        MinioClient client = mock(MinioClient.class);
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var logo = object("brand/logo.png");
        var photo = spy(object("gallery/photo.jpg"));
        doAnswer(call -> {
            started.countDown();
            release.await();
            return call.callRealMethod();
        }).when(photo).get();
        when(client.listObjects(any(ListObjectsArgs.class))).thenAnswer(call ->
                "brand/".equals(call.getArgument(0, ListObjectsArgs.class).prefix()) ? List.of(logo) : List.of(photo));
        S3Storage storage = new S3Storage(client, "autotest", 60000, 2);
        var cached = storage.metadata("brand/logo.png");
        assertNotNull(cached);
        var workers = Executors.newFixedThreadPool(3);
        try {
            var gallery = workers.submit(() -> storage.list("gallery"));
            assertTrue(started.await(5, TimeUnit.SECONDS));
            var sameGallery = workers.submit(() -> storage.list("gallery"));
            var download = workers.submit(() -> storage.metadata("brand/logo.png"));
            assertSame(cached, download.get(5, TimeUnit.SECONDS));
            release.countDown();
            assertSame(gallery.get(5, TimeUnit.SECONDS), sameGallery.get(5, TimeUnit.SECONDS));
            verify(client, times(2)).listObjects(any(ListObjectsArgs.class));
        } finally {
            release.countDown();
            workers.shutdownNow();
        }
    }

    /** Finishing an invalidated listing cannot overwrite the next lookup's fresh result. */
    @Test
    void invalidationDuringLoadKeepsTheNewListing() throws Exception {
        MinioClient client = mock(MinioClient.class);
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var oldFile = object("files/old.pdf");
        var newFile = object("files/new.pdf");
        when(client.listObjects(any(ListObjectsArgs.class))).thenAnswer(call -> {
            started.countDown();
            release.await();
            return List.of(oldFile);
        }).thenReturn(List.of(newFile));
        S3Storage storage = new S3Storage(client, "autotest", 60000, 2);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var original = workers.submit(() -> storage.list("files"));
            assertTrue(started.await(5, TimeUnit.SECONDS));
            var refreshed = workers.submit(() -> {
                storage.clearCache();
                return storage.list("files");
            }).get(5, TimeUnit.SECONDS);
            assertTrue(refreshed.containsKey("files/new.pdf"));
            release.countDown();
            assertTrue(original.get(5, TimeUnit.SECONDS).containsKey("files/old.pdf"));
            assertSame(refreshed, storage.list("files"));
            verify(client, times(2)).listObjects(any(ListObjectsArgs.class));
        } finally {
            release.countDown();
            workers.shutdownNow();
        }
    }

    private static Result<Item> object(String key) {
        Item item = mock(Item.class);
        when(item.objectName()).thenReturn(key);
        return new Result<>(item);
    }

    /** The least recently used directory is evicted when the configured bound is reached. */
    @Test
    void evictsOldestDirectory() {
        MinioClient client = mock(MinioClient.class);
        when(client.listObjects(any(ListObjectsArgs.class))).thenReturn(List.of());
        S3Storage storage = new S3Storage(client, "autotest", 5000, 1);
        storage.list("first");
        storage.list("second");
        storage.list("first");
        verify(client, times(3)).listObjects(any(ListObjectsArgs.class));
    }

    /** A failed lookup can be retried and does not displace a successfully cached directory. */
    @Test
    void failedLoadDoesNotEvictCachedDirectory() {
        MinioClient client = mock(MinioClient.class);
        when(client.listObjects(any(ListObjectsArgs.class))).thenReturn(List.of())
                .thenThrow(new IllegalStateException("offline")).thenReturn(List.of());
        S3Storage storage = new S3Storage(client, "autotest", 60000, 1);
        storage.list("cached");
        assertThrows(java.io.UncheckedIOException.class, () -> storage.list("new"));
        storage.list("cached");
        storage.list("new");
        storage.list("new");
        verify(client, times(3)).listObjects(any(ListObjectsArgs.class));
    }

    /** A zero TTL immediately exposes external changes and failed listings are never cached. */
    @Test
    void disablingCacheAndRetryingFailures() {
        MinioClient client = mock(MinioClient.class);
        when(client.listObjects(any(ListObjectsArgs.class))).thenThrow(new IllegalStateException("offline"))
                .thenReturn(List.of());
        S3Storage storage = new S3Storage(client, "autotest", 0, 2);
        assertThrows(java.io.UncheckedIOException.class, () -> storage.list("files"));
        assertTrue(storage.list("files").isEmpty());
        assertTrue(storage.list("files").isEmpty());
        verify(client, times(3)).listObjects(any(ListObjectsArgs.class));
    }
}
