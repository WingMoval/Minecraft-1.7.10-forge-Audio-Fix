package audiofix;

import java.lang.reflect.Method;
import java.util.concurrent.Future;
import java.util.IdentityHashMap;

/** Lifecycle coordination; all state belongs to the transformed SoundManager. */
public final class Lifecycle implements Runnable {
    public interface Access {
        boolean $laf$loaded();
        void $laf$loaded(boolean value);
        boolean $laf$initializing();
        void $laf$initializing(boolean value);
        boolean $laf$pending();
        void $laf$pending(boolean value);
        long $laf$generation();
        void $laf$generation(long value);
        boolean $laf$contextCreated();
        void $laf$unload();
        void $laf$load();
        void $laf$schedule(Runnable task);
    }

    // Entries exist only while the unload/load pair is in progress. Always access
    // this map under the manager monitor, then the map monitor, never in reverse.
    private static final IdentityHashMap<Access, Thread> owners = new IdentityHashMap<Access, Thread>();
    private static Thread owner(Access a) {
        synchronized (owners) { return owners.get(a); }
    }
    private static void claim(Access a) {
        synchronized (owners) { owners.put(a, Thread.currentThread()); }
    }
    private static void release(Access a) {
        synchronized (owners) { owners.remove(a); }
    }

    private final Access manager;
    private final long generation;
    private Lifecycle(Access manager, long generation) { this.manager = manager; this.generation = generation; }

    public static void requirePatched(Class<?> runnable) {
        try {
            runnable.getDeclaredMethod("$laf$patched");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("LAF: initialization Runnable was not patched", e);
        }
    }

    public static void requireContext(boolean created) {
        if (!created) throw new IllegalStateException("LAF: OpenAL creation was not confirmed");
    }

    public static boolean begin(Access a) {
        synchronized (a) {
            Thread executor = owner(a);
            if (executor != null && executor != Thread.currentThread()) return false;
            if (a.$laf$initializing() || a.$laf$loaded()
                    || (a.$laf$pending() && executor != Thread.currentThread())) return false;
            try {
                if (a.$laf$contextCreated()) {
                    a.$laf$pending(true);
                    System.err.println("[AudioFix] initialization blocked: OpenAL still created");
                    return false;
                }
                a.$laf$initializing(true);
                return true;
            } catch (Throwable e) {
                a.$laf$pending(true);
                failure("context state unavailable", e);
                return false;
            }
        }
    }

    public static boolean defer(Access a) {
        synchronized (a) {
            a.$laf$generation(a.$laf$generation() + 1);
            if (owner(a) != null || a.$laf$initializing() || a.$laf$pending()) {
                a.$laf$pending(true);
                return true;
            }
            return false;
        }
    }

    /** Coordinate the original unload/load pair, without holding the manager
     * monitor across either external call. The claim spans both calls. */
    public static void reload(Access a) {
        synchronized (a) {
            if (defer(a)) return;
            claim(a);
        }
        perform(a);
    }

    private static void perform(Access a) {
        boolean success = false;
        try {
            a.$laf$unload();
            if (a.$laf$loaded() || a.$laf$contextCreated())
                throw new IllegalStateException("LAF: cleanup unconfirmed");
            a.$laf$load();
            success = true;
        } finally {
            Lifecycle task = null;
            synchronized (a) {
                release(a);
                if (!success) {
                    a.$laf$loaded(false);
                    a.$laf$pending(true);
                }
                if (success && !a.$laf$initializing() && a.$laf$loaded() && a.$laf$pending()) {
                    a.$laf$pending(false);
                    task = new Lifecycle(a, a.$laf$generation());
                }
            }
            if (task != null) submit(a, task);
        }
    }

    private static void submit(Access a, Lifecycle task) {
        try {
            a.$laf$schedule(task);
        } catch (Throwable e) {
            synchronized (a) {
                if (a.$laf$generation() == task.generation) a.$laf$pending(true);
            }
            failure("client scheduling failed; retry blocked", e);
        }
    }

    public static void finish(Access a, boolean success) {
        Lifecycle task = null;
        synchronized (a) {
            a.$laf$initializing(false);
            if (!success) {
                a.$laf$loaded(false);
                a.$laf$pending(true);
                a.$laf$generation(a.$laf$generation() + 1);
                System.err.println("[AudioFix] initialization failed; automatic retry blocked");
                return;
            }
            if (a.$laf$pending() && owner(a) == null) {
                a.$laf$pending(false);
                task = new Lifecycle(a, a.$laf$generation());
            }
        }
        if (task != null) submit(a, task);
    }

    public static void schedule(Runnable task) throws Exception {
        Class<?> mc = Class.forName("net.minecraft.client.Minecraft", false, Lifecycle.class.getClassLoader());
        Method instance;
        try { instance = mc.getMethod("func_71410_x"); }
        catch (NoSuchMethodException e) { instance = mc.getMethod("getMinecraft"); }
        Method submit = mc.getMethod("func_152344_a", Runnable.class);
        if (!Future.class.isAssignableFrom(submit.getReturnType()))
            throw new IllegalStateException("Unexpected Minecraft scheduler descriptor");
        submit.invoke(instance.invoke(null), task);
    }

    @Override public void run() {
        synchronized (manager) {
            if (manager.$laf$generation() != generation) return;
            if (owner(manager) != null || manager.$laf$initializing()) {
                manager.$laf$pending(true);
                return;
            }
            if (manager.$laf$pending() || !manager.$laf$loaded()) return;
            claim(manager);
        }
        try {
            perform(manager);
        } catch (Throwable e) {
            quarantine(manager, e);
        }
    }

    public static void quarantine(Access a, Throwable error) {
        synchronized (a) {
            a.$laf$pending(true);
            a.$laf$generation(a.$laf$generation() + 1);
        }
        failure("reload failed; automatic retry blocked", error);
    }

    public static void failure(String message, Throwable error) {
        System.err.println("[AudioFix] " + message);
        error.printStackTrace(System.err);
    }
}
