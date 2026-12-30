package audiofix;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Queue;
import org.junit.Test;
import static org.junit.Assert.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.commons.RemappingClassAdapter;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.Opcodes;

public final class SoundManagerTransformerTest {
    static class Fake implements Lifecycle.Access {
        boolean loaded, initializing, pending, context, cleanupUnconfirmed;
        int active, maximum, starts, cleanups;
        long generation;
        public long $laf$generation() { return generation; }
        public void $laf$generation(long n) { generation = n; }
        final Queue<Runnable> tasks = new ArrayDeque<Runnable>();
        public boolean $laf$loaded() { return loaded; }
        public void $laf$loaded(boolean b) { loaded = b; }
        public boolean $laf$initializing() { return initializing; }
        public void $laf$initializing(boolean b) { initializing = b; }
        public boolean $laf$pending() { return pending; }
        public void $laf$pending(boolean b) { pending = b; }
        public boolean $laf$contextCreated() { return context; }
        public void $laf$schedule(Runnable r) { tasks.add(r); }
        public void $laf$unload() { cleanups++; loaded = false; if (!cleanupUnconfirmed) context = false; }
        public void $laf$load() {
            if (Lifecycle.begin(this)) {
                starts++; active++; maximum = Math.max(maximum, active);
            }
        }
        void complete(boolean success) {
            active--;
            if (success) { context = true; loaded = true; }
            Lifecycle.finish(this, success);
        }
        void reload() { Lifecycle.reload(this); }
        void drain() { while (!tasks.isEmpty()) tasks.remove().run(); }
    }

    @Test public void normalInitialization() {
        Fake f = new Fake(); f.$laf$load();
        assertTrue(f.initializing); assertFalse(f.loaded);
        f.complete(true);
        assertTrue(f.loaded); assertFalse(f.initializing); assertEquals(1, f.maximum);
    }
    @Test public void duplicateLoad() {
        Fake f = new Fake(); f.$laf$load(); f.$laf$load();
        assertEquals(1, f.starts); f.complete(true); assertEquals(1, f.maximum);
    }
    @Test public void reloadDuringInitialization() {
        Fake f = new Fake(); f.$laf$load(); f.reload();
        assertTrue(f.pending); assertEquals(0, f.cleanups);
        f.complete(true); assertEquals(1, f.tasks.size());
        f.drain(); assertEquals(2, f.starts); assertEquals(1, f.cleanups);
        f.complete(true); assertEquals(1, f.maximum);
    }
    @Test public void threeReloadsCoalesce() {
        Fake f = new Fake(); f.$laf$load();
        f.reload(); f.reload(); f.reload();
        assertTrue(f.pending); f.complete(true);
        assertEquals(1, f.tasks.size()); f.drain(); f.complete(true);
        assertEquals(2, f.starts); assertEquals(1, f.cleanups); assertEquals(1, f.maximum);
        assertFalse(f.pending);
    }
    @Test public void reloadAfterCompletion() {
        Fake f = new Fake(); f.$laf$load(); f.complete(true); f.reload();
        assertEquals(2, f.starts); f.complete(true); assertEquals(1, f.maximum);
    }
    @Test public void failureDoesNotPublishOrRetry() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(false);
        assertFalse(f.loaded); assertFalse(f.initializing); assertTrue(f.pending);
        f.reload(); f.$laf$load(); f.drain();
        assertEquals(1, f.starts); assertEquals(0, f.cleanups);
    }
    @Test public void unknownCleanupBlocksRecreation() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(true);
        f.cleanupUnconfirmed = true; f.drain();
        assertTrue(f.pending); assertEquals(1, f.starts); assertTrue(f.context);
        f.reload(); assertEquals(1, f.starts);
    }
    @Test public void existingContextBlocksFirstAttempt() {
        Fake f = new Fake(); f.context = true; f.$laf$load();
        assertTrue(f.pending); assertEquals(0, f.starts);
    }

    static byte[] fixture(String relative) throws Exception {
        return Files.readAllBytes(Paths.get(System.getProperty("laf.root"), relative));
    }
    static byte[] remapRunnable(byte[] raw) {
        ClassWriter w = new ClassWriter(0);
        new ClassReader(raw).accept(new RemappingClassAdapter(w, new Remapper() {
            @Override public String map(String n) {
                if (n.equals("btj")) return SoundManagerTransformer.M;
                if (n.equals("btk")) return SoundManagerTransformer.R;
                if (n.equals("btn")) return SoundManagerTransformer.M + "$SoundSystemStarterThread";
                return n;
            }
        }), 0);
        return w.toByteArray();
    }
    static ClassNode read(byte[] bytes) {
        ClassNode c = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(c, ClassReader.EXPAND_FRAMES); return c;
    }
    static void verify(byte[] bytes) throws Exception {
        new ClassReader(bytes).accept(new org.objectweb.asm.util.CheckClassAdapter(new ClassWriter(0), true), ClassReader.EXPAND_FRAMES);
        ClassNode c = read(bytes);
        for (MethodNode m : c.methods) {
            if ((m.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) == 0)
                new Analyzer(new BasicVerifier()).analyze(c.name, m);
        }
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void transformsActualFrozenShapesAndVerifies() throws Exception {
        SoundManagerTransformer t = new SoundManagerTransformer();
        byte[] m = fixture("AUDIO-02.7R/report/SoundManager-final.class");
        byte[] r = remapRunnable(fixture("AUDIO-02.3R/evidence/forge-patched/btk.class"));
        assertEquals(SoundManagerTransformer.LOAD_SHAPE,
            SoundManagerTransformer.shape(SoundManagerTransformer.find(read(m), "func_148608_i", "loadSoundSystem")));
        assertEquals(SoundManagerTransformer.RUN_SHAPE,
            SoundManagerTransformer.shape(SoundManagerTransformer.find(read(r), "run", "run")));
        byte[] mp = t.transform("btj", "net.minecraft.client.audio.SoundManager", m);
        byte[] rp = t.transform("btk", "net.minecraft.client.audio.SoundManager$1", r);
        assertNotSame(m, mp); assertNotSame(r, rp);
        ClassNode manager = read(mp), runnable = read(rp);
        assertTrue(manager.interfaces.contains(SoundManagerTransformer.A));
        int flags = 0;
        for (org.objectweb.asm.tree.FieldNode f : manager.fields)
            if (f.name.equals("initializing") || f.name.equals("reloadPending")) {
                flags++; assertTrue((f.access & Opcodes.ACC_VOLATILE) != 0);
                assertTrue((f.access & Opcodes.ACC_PRIVATE) != 0);
            }
        assertEquals(2, flags);
        assertNotNull(SoundManagerTransformer.find(runnable, "$laf$patched", "$laf$patched"));
        verify(mp); verify(rp);
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void unknownShapeIsReturnedUnchanged() throws Exception {
        byte[] raw = fixture("AUDIO-02.7R/report/SoundManager-final.class");
        ClassNode c = read(raw);
        MethodNode m = SoundManagerTransformer.find(c, "func_148608_i", "loadSoundSystem");
        m.instructions.insert(new org.objectweb.asm.tree.InsnNode(Opcodes.NOP));
        ClassWriter w = new ClassWriter(0); c.accept(w);
        byte[] changed = w.toByteArray();
        assertSame(changed, new SoundManagerTransformer().transform("btj",
            "net.minecraft.client.audio.SoundManager", changed));
    }

    static void safety(Fake f) {
        assertEquals("MAX_CONCURRENT_INITIALIZATION", 1, f.maximum);
        assertFalse("failed initialization published", f.pending && !f.initializing && !f.loaded && f.context && f.active > 0);
        assertTrue("no overlapping initialization", f.active <= 1);
    }
    @Test public void twoReloadsAfterSuccess() {
        Fake f = new Fake(); f.$laf$load(); f.complete(true);
        f.reload(); f.reload();
        assertTrue(f.pending); f.complete(true); f.drain(); f.complete(true);
        safety(f); assertEquals(3, f.starts); assertEquals(2, f.cleanups);
        assertFalse(f.pending); assertTrue(f.loaded);
    }
    @Test public void reloadAfterDeferredTaskStarts() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(true);
        f.drain(); f.reload(); f.complete(true); f.drain(); f.complete(true);
        safety(f); assertEquals(3, f.starts); assertEquals(2, f.cleanups);
        assertFalse(f.pending); assertTrue(f.loaded);
    }
    @Test public void reloadBeforeQueuedTaskMustNotRecreateTwice() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(true);
        assertEquals(1, f.tasks.size());
        f.reload(); f.drain();
        if (f.initializing) f.complete(true);
        f.drain();
        safety(f);
        assertEquals("a superseded queued reload recreated the context", 2, f.starts);
        assertEquals(1, f.cleanups);
    }
    @Test public void deferredInitializationFailureDoesNotRecreate() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(true); f.drain();
        f.complete(false); f.reload(); f.drain();
        safety(f); assertFalse(f.loaded); assertFalse(f.initializing);
        assertTrue(f.pending); assertEquals(2, f.starts); assertEquals(1, f.cleanups);
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void runnableExceptionHasOneFailureFinish() throws Exception {
        byte[] raw = remapRunnable(fixture("AUDIO-02.3R/evidence/forge-patched/btk.class"));
        byte[] patched = new SoundManagerTransformer().transform("btk",
            "net.minecraft.client.audio.SoundManager$1", raw);
        assertNotSame(raw, patched);
        MethodNode run = SoundManagerTransformer.find(read(patched), "run", "run");
        int failures = 0, successes = 0;
        for (org.objectweb.asm.tree.AbstractInsnNode i = run.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof org.objectweb.asm.tree.MethodInsnNode) {
                org.objectweb.asm.tree.MethodInsnNode m = (org.objectweb.asm.tree.MethodInsnNode)i;
                if (m.owner.equals(SoundManagerTransformer.L) && m.name.equals("finish")) {
                    org.objectweb.asm.tree.AbstractInsnNode prev = i.getPrevious();
                    while (prev != null && prev.getOpcode() < 0) prev = prev.getPrevious();
                    if (prev.getOpcode() == Opcodes.ICONST_0) failures++;
                    if (prev.getOpcode() == Opcodes.ICONST_1) successes++;
                }
            }
        }
        assertEquals(1, failures); assertEquals(1, successes);
        assertEquals(1, run.tryCatchBlocks.size());
        assertEquals("java/lang/Throwable", run.tryCatchBlocks.get(0).type);
    }

    static MethodNode patchedRun() throws Exception {
        byte[] raw = remapRunnable(fixture("AUDIO-02.3R/evidence/forge-patched/btk.class"));
        byte[] patched = new SoundManagerTransformer().transform("btk",
            "net.minecraft.client.audio.SoundManager$1", raw);
        assertNotSame(raw, patched);
        verify(patched);
        return SoundManagerTransformer.find(read(patched), "run", "run");
    }
    static int instructionIndex(MethodNode m, String owner, String name, String desc) {
        int n = 0;
        for (org.objectweb.asm.tree.AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext(), n++) {
            if (i instanceof org.objectweb.asm.tree.MethodInsnNode) {
                org.objectweb.asm.tree.MethodInsnNode v = (org.objectweb.asm.tree.MethodInsnNode)i;
                if (v.owner.equals(owner) && v.name.equals(name) && v.desc.equals(desc)) return n;
            }
        }
        throw new AssertionError("missing call " + name);
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void tailFailureCannotPublishLoaded() throws Exception {
        MethodNode m = patchedRun();
        int volume = instructionIndex(m, SoundManagerTransformer.M + "$SoundSystemStarterThread", "setMasterVolume", "(F)V");
        int publish = instructionIndex(m, SoundManagerTransformer.A, "$laf$loaded", "(Z)V");
        assertTrue(volume < publish);
        org.objectweb.asm.tree.TryCatchBlockNode t = m.tryCatchBlocks.get(0);
        assertTrue(m.instructions.indexOf(t.start) < volume);
        assertTrue(publish < m.instructions.indexOf(t.end));
        Fake f = new Fake(); f.$laf$load(); f.complete(false);
        assertFalse(f.loaded); assertFalse(f.initializing); assertTrue(f.pending);
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void completionFailureCannotFinishTwice() throws Exception {
        MethodNode m = patchedRun();
        int first = instructionIndex(m, SoundManagerTransformer.L, "finish", "(L" + SoundManagerTransformer.A + ";Z)V");
        org.objectweb.asm.tree.TryCatchBlockNode t = m.tryCatchBlocks.get(0);
        int begin = m.instructions.indexOf(t.start), end = m.instructions.indexOf(t.end);
        int calls = 0;
        for (org.objectweb.asm.tree.AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof org.objectweb.asm.tree.MethodInsnNode) {
                org.objectweb.asm.tree.MethodInsnNode v = (org.objectweb.asm.tree.MethodInsnNode)i;
                if (v.owner.equals(SoundManagerTransformer.L) && v.name.equals("finish")) {
                    int at = m.instructions.indexOf(i);
                    assertFalse(at >= begin && at < end);
                    calls++;
                }
            }
        }
        assertTrue(first >= end); assertEquals(2, calls);
    }
    @Test public void supersededTaskDoesNotReload() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(true);
        f.reload(); f.drain(); f.complete(true); f.drain();
        assertEquals(2, f.starts); assertEquals(1, f.cleanups);
        assertFalse(f.pending); assertEquals(1, f.maximum);
    }
    @Test public void newestOfThreeRequestsIsRetained() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.reload(); f.reload();
        long latest = f.generation;
        f.complete(true); assertEquals(1, f.tasks.size());
        f.drain(); f.complete(true); f.drain();
        assertEquals(latest, f.generation); assertEquals(2, f.starts);
        assertEquals(1, f.cleanups); assertFalse(f.pending); assertEquals(1, f.maximum);
    }
    @Test public void reloadDuringDeferredInitializationIsRetained() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(true);
        f.drain(); f.reload(); f.complete(true); f.drain(); f.complete(true);
        assertEquals(3, f.starts); assertEquals(2, f.cleanups);
        assertFalse(f.pending); assertEquals(1, f.maximum);
    }
    @Test public void failureInvalidatesQueuedTask() {
        Fake f = new Fake(); f.$laf$load(); f.reload(); f.complete(true);
        Runnable stale = f.tasks.remove();
        f.reload(); f.complete(false); stale.run(); f.drain();
        assertFalse(f.loaded); assertFalse(f.initializing); assertTrue(f.pending);
        assertEquals(2, f.starts); assertEquals(1, f.cleanups); assertEquals(1, f.maximum);
    }
    @Test public void concurrentInitializationRequests() throws Exception {
        final Fake f = new Fake();
        final java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(12);
        final java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        Thread[] threads = new Thread[12];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread(new Runnable() {
                public void run() {
                    ready.countDown();
                    try { start.await(); } catch (InterruptedException e) { throw new AssertionError(e); }
                    f.$laf$load();
                }
            });
            threads[i].start();
        }
        ready.await(); start.countDown();
        for (Thread t : threads) t.join();
        assertEquals(1, f.starts); assertEquals(1, f.maximum);
        assertFalse(f.loaded); f.complete(true); assertTrue(f.loaded);
    }

    public interface SimMarker {}
    public interface SimLogger { void info(SimMarker marker, String message); }
    public static class SimCategory { public static final SimCategory MASTER = new SimCategory(); }
    public static class SimSettings { public float volume(SimCategory category) { return 1f; } }
    public static class SimStarter {
        final SimManager owner;
        public SimStarter(SimManager owner, Object unused) { this.owner = owner; owner.context = true; }
        public void setMasterVolume(float volume) {
            if (owner.failTail) {
                owner.loadedAtTail = owner.loaded;
                throw new IllegalStateException("injected tail failure");
            }
        }
    }
    public static class SimManager extends Fake {
        SimStarter starter;
        boolean failTail, loadedAtTail, throwOnFinish;
        int falsePublications;
        public static SimStarter install(SimManager a, SimStarter v) { a.starter = v; return v; }
        public static SimStarter current(SimManager a) { return a.starter; }
        public static SimSettings settings(SimManager a) { return new SimSettings(); }
        public static SimMarker marker() { return null; }
        public static SimLogger logger() { return new SimLogger() {
            public void info(SimMarker marker, String message) {}
        }; }
        public static boolean originalPublish(SimManager a, boolean b) { a.loaded = b; return b; }
        @Override public void $laf$loaded(boolean b) { if (!b) falsePublications++; super.$laf$loaded(b); }
        @Override public void $laf$initializing(boolean b) {
            super.$laf$initializing(b);
            if (!b && throwOnFinish) throw new IllegalStateException("injected completion failure");
        }
    }
    static void executeTransformedRun(SimManager manager) throws Exception {
        MethodNode unused = patchedRun();
        byte[] raw = remapRunnable(fixture("AUDIO-02.3R/evidence/forge-patched/btk.class"));
        byte[] patched = new SoundManagerTransformer().transform("btk", "net.minecraft.client.audio.SoundManager$1", raw);
        final String test = "audiofix/SoundManagerTransformerTest";
        final String generated = "audiofix/GeneratedRunnableAudit";
        final String m = SoundManagerTransformer.M;
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(patched).accept(new RemappingClassAdapter(writer, new Remapper() {
            @Override public String map(String n) {
                if (n.equals(m)) return test + "$SimManager";
                if (n.equals(m + "$1")) return generated;
                if (n.equals(m + "$SoundSystemStarterThread")) return test + "$SimStarter";
                if (n.equals("bbj")) return test + "$SimSettings";
                if (n.equals("w")) return test + "$SimCategory";
                if (n.equals("org/apache/logging/log4j/Logger")) return test + "$SimLogger";
                if (n.equals("org/apache/logging/log4j/Marker")) return test + "$SimMarker";
                return n;
            }
            @Override public String mapMethodName(String owner, String name, String desc) {
                if (owner.equals(m)) {
                    if (name.equals("a")) return "install";
                    if (name.equals("b")) return "current";
                    if (name.equals("access$102")) return "originalPublish";
                    if (name.equals("access$200")) return "settings";
                    if (name.equals("access$300")) return "marker";
                    if (name.equals("access$400")) return "logger";
                }
                if (owner.equals("bbj") && name.equals("a")) return "volume";
                return name;
            }
            @Override public String mapFieldName(String owner, String name, String desc) {
                if (owner.equals("w") && name.equals("a")) return "MASTER";
                return name;
            }
        }), ClassReader.EXPAND_FRAMES);
        final byte[] bytes = writer.toByteArray();
        ClassLoader loader = new ClassLoader(SoundManagerTransformerTest.class.getClassLoader()) {
            Class<?> define() { return defineClass(generated.replace('/', '.'), bytes, 0, bytes.length); }
        };
        java.lang.reflect.Method define = loader.getClass().getDeclaredMethod("define");
        define.setAccessible(true);
        Class<?> type = (Class<?>) define.invoke(loader);
        java.lang.reflect.Constructor<?> ctor = type.getDeclaredConstructor(SimManager.class);
        ctor.setAccessible(true);
        ((Runnable) ctor.newInstance(manager)).run();
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void transformedRunnableTailExceptionDoesNotPublish() throws Exception {
        SimManager a = new SimManager(); a.initializing = true; a.failTail = true;
        try { executeTransformedRun(a); fail("expected tail failure"); }
        catch (IllegalStateException expected) { assertEquals("injected tail failure", expected.getMessage()); }
        assertFalse(a.loadedAtTail); assertFalse(a.loaded); assertFalse(a.initializing);
        assertTrue(a.pending); assertEquals(1, a.falsePublications);
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void transformedRunnableCompletionExceptionDoesNotFinishAgain() throws Exception {
        SimManager a = new SimManager(); a.initializing = true; a.throwOnFinish = true;
        try { executeTransformedRun(a); fail("expected completion failure"); }
        catch (IllegalStateException expected) { assertEquals("injected completion failure", expected.getMessage()); }
        assertTrue(a.loaded); assertFalse(a.initializing); assertEquals(0, a.falsePublications);
    }
    @org.junit.experimental.categories.Category(BytecodeRegression.class)
    @Test public void transformedRunnablePublishesAfterTail() throws Exception {
        SimManager a = new SimManager(); a.initializing = true;
        executeTransformedRun(a);
        assertTrue(a.loaded); assertFalse(a.initializing); assertEquals(0, a.falsePublications);
    }
}
