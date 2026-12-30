package audiofix;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import static org.junit.Assert.*;

public final class LifecycleTest {
    static class Harness extends SoundManagerTransformerTest.Fake {
        final AtomicInteger operations = new AtomicInteger();
        final AtomicInteger maximumOperations = new AtomicInteger();
        final AtomicInteger unloads = new AtomicInteger();
        final AtomicInteger loads = new AtomicInteger();
        volatile boolean lockDuringUnload, lockDuringLoad, failUnload, failLoad, pauseUnload;
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch proceed = new CountDownLatch(1);
        @Override public void $laf$unload() {
            lockDuringUnload |= Thread.holdsLock(this);
            int n = operations.incrementAndGet();
            maximumOperations.set(Math.max(maximumOperations.get(), n));
            unloads.incrementAndGet();
            if (pauseUnload) {
                entered.countDown();
                try {
                    if (!proceed.await(5, TimeUnit.SECONDS)) throw new AssertionError("unload timeout");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt(); throw new AssertionError(e);
                }
            }
            if (failUnload) {
                operations.decrementAndGet();
                throw new IllegalStateException("injected unload failure");
            }
            super.$laf$unload();
        }
        @Override public void $laf$load() {
            lockDuringLoad |= Thread.holdsLock(this);
            loads.incrementAndGet();
            try {
                if (failLoad) throw new IllegalStateException("injected load failure");
                super.$laf$load();
            } finally { operations.decrementAndGet(); }
        }
    }
    static Harness ready() {
        Harness h = new Harness(); h.loaded = true; h.context = true; return h;
    }
    static class Worker {
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<Throwable> error = new AtomicReference<Throwable>();
        Worker(final Harness h) {
            Thread t = new Thread(new Runnable() {
                public void run() {
                    try { Lifecycle.reload(h); }
                    catch (Throwable e) { error.set(e); }
                    finally { done.countDown(); }
                }
            }, "LAF-test-reload");
            t.setDaemon(true); t.start();
        }
        void awaitDone() throws Exception {
            assertTrue("worker timed out", done.await(5, TimeUnit.SECONDS));
            if (error.get() != null) throw new AssertionError(error.get());
        }
    }
    static void finishInitializations(Harness h) {
        if (h.initializing) h.complete(true);
        h.drain();
        if (h.initializing) h.complete(true);
        h.drain();
    }
    @Test public void unloadOutsideManagerMonitor() {
        Harness h = ready(); Lifecycle.reload(h);
        assertFalse(h.lockDuringUnload); assertEquals(1, h.unloads.get());
    }
    @Test public void loadOutsideManagerMonitor() {
        Harness h = ready(); Lifecycle.reload(h);
        assertFalse(h.lockDuringLoad); assertEquals(1, h.loads.get());
    }
    @Test public void concurrentReloadsShareOwnership() throws Exception {
        Harness h = ready(); h.pauseUnload = true; Worker w = new Worker(h);
        try {
            assertTrue(h.entered.await(5, TimeUnit.SECONDS));
            Lifecycle.reload(h);
            assertEquals(1, h.unloads.get()); assertEquals(0, h.loads.get());
        } finally { h.proceed.countDown(); }
        w.awaitDone(); finishInitializations(h);
        assertEquals(1, h.maximumOperations.get()); assertFalse(h.lockDuringUnload);
        assertFalse(h.lockDuringLoad); assertFalse(h.pending);
    }
    @Test public void newerGenerationSurvivesUnload() throws Exception {
        Harness h = ready(); h.pauseUnload = true; Worker w = new Worker(h);
        long newest;
        try {
            assertTrue(h.entered.await(5, TimeUnit.SECONDS));
            Lifecycle.reload(h); newest = h.generation;
            assertTrue(h.pending);
        } finally { h.proceed.countDown(); }
        w.awaitDone(); assertEquals(newest, h.generation);
        finishInitializations(h);
        assertEquals(newest, h.generation); assertEquals(2, h.unloads.get());
        assertEquals(2, h.loads.get()); assertFalse(h.pending);
    }
    @Test public void unloadFailureDoesNotLoad() {
        Harness h = ready(); h.failUnload = true;
        try { Lifecycle.reload(h); fail("expected failure"); }
        catch (IllegalStateException expected) { assertEquals("injected unload failure", expected.getMessage()); }
        assertEquals(0, h.loads.get()); assertFalse(h.loaded); assertTrue(h.pending);
        Lifecycle.reload(h); assertEquals(1, h.unloads.get());
    }
    @Test public void loadFailureDoesNotPublishReady() {
        Harness h = ready(); h.failLoad = true;
        try { Lifecycle.reload(h); fail("expected failure"); }
        catch (IllegalStateException expected) { assertEquals("injected load failure", expected.getMessage()); }
        assertFalse(h.loaded); assertTrue(h.pending); assertEquals(1, h.loads.get());
        Lifecycle.reload(h); assertEquals(1, h.loads.get());
    }
    @Test public void latestRequestSurvivesMultipleRequestsDuringUnload() throws Exception {
        Harness h = ready(); h.pauseUnload = true; Worker w = new Worker(h);
        try {
            assertTrue(h.entered.await(5, TimeUnit.SECONDS));
            Lifecycle.reload(h); Lifecycle.reload(h); Lifecycle.reload(h);
            assertTrue(h.pending); assertEquals(1, h.unloads.get());
        } finally { h.proceed.countDown(); }
        w.awaitDone(); finishInitializations(h);
        assertEquals(2, h.unloads.get()); assertEquals(2, h.loads.get());
        assertEquals(1, h.maximumOperations.get()); assertFalse(h.pending);
    }
    @Test public void acceptsNextRequestAfterRelease() {
        Harness h = ready(); Lifecycle.reload(h); h.complete(true);
        Lifecycle.reload(h); h.complete(true);
        assertEquals(2, h.unloads.get()); assertEquals(2, h.loads.get());
        assertTrue(h.loaded); assertFalse(h.pending); assertEquals(1, h.maximumOperations.get());
    }

    @Test public void completionBeforeOwnershipReleasePreservesRequest() throws Exception {
        final CountDownLatch completed = new CountDownLatch(1);
        final CountDownLatch returnLoad = new CountDownLatch(1);
        final Harness h = new Harness() {
            @Override public void $laf$load() {
                super.$laf$load();
                if (loads.get() == 1) {
                    complete(true);
                    completed.countDown();
                    try {
                        if (!returnLoad.await(5, TimeUnit.SECONDS)) throw new AssertionError("load timeout");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt(); throw new AssertionError(e);
                    }
                }
            }
        };
        h.loaded = true; h.context = true;
        Worker w = new Worker(h);
        try {
            assertTrue(completed.await(5, TimeUnit.SECONDS));
            Lifecycle.reload(h);
            assertEquals(1, h.unloads.get()); assertTrue(h.pending);
        } finally { returnLoad.countDown(); }
        w.awaitDone();
        finishInitializations(h);
        assertEquals(2, h.unloads.get()); assertEquals(2, h.loads.get());
        assertFalse(h.pending); assertFalse(h.lockDuringLoad); assertFalse(h.lockDuringUnload);
    }
    @Test public void deferredTaskUsesSameOwnershipGuard() {
        Harness h = ready();
        h.loaded = false; h.context = false;
        assertTrue(Lifecycle.begin(h));
        h.reload(); h.loaded = true; h.context = true; Lifecycle.finish(h, true);
        h.drain();
        assertFalse(h.lockDuringUnload); assertFalse(h.lockDuringLoad);
        assertEquals(1, h.maximumOperations.get());
    }
}
