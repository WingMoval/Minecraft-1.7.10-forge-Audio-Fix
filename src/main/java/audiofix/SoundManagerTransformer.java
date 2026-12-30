package audiofix;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import net.minecraft.launchwrapper.IClassTransformer;

/** Patches only the two verified 1.7.10 lifecycle classes. */
public final class SoundManagerTransformer implements IClassTransformer, Opcodes {
    static final String M = "net/minecraft/client/audio/SoundManager";
    static final String R = M + "$1";
    static final String A = "audiofix/Lifecycle$Access";
    static final String L = "audiofix/Lifecycle";
    static final String LOAD_SHAPE = "bc92c8582546114851ae74cd130e37c378a932ae0d0a651cbd241662ad18601e";
    static final String RELOAD_SHAPE = "c87f2d841efe5fa0d5f9c9ecbdbf4dc44595a622bc1b0c1f557b31a69e50aa3a";
    static final String RUN_SHAPE = "dd69dd900edfc2136de2c80b06316104e7d383364f218de49b45555c811deef1";

    static boolean target(String name) {
        return (M.equals(name) || R.equals(name));
    }
    static String shape(MethodNode m) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext())
                if (i.getOpcode() >= 0) d.update((byte) i.getOpcode());
            StringBuilder s = new StringBuilder();
            for (byte b : d.digest()) {
                s.append(Character.forDigit((b >>> 4) & 15, 16));
                s.append(Character.forDigit(b & 15, 16));
            }
            return s.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    static MethodNode find(ClassNode c, String srg, String mcp) {
        MethodNode found = null;
        for (MethodNode m : c.methods) if (m.desc.equals("()V") && (m.name.equals(srg) || m.name.equals(mcp))) {
            if (found != null) throw new IllegalStateException("ambiguous " + srg);
            found = m;
        }
        if (found == null) throw new IllegalStateException("missing " + srg);
        return found;
    }
    static FieldNode field(ClassNode c, String srg, String mcp, String desc) {
        FieldNode found = null;
        for (FieldNode f : c.fields) if (f.desc.equals(desc) && (f.name.equals(srg) || f.name.equals(mcp))) {
            if (found != null) throw new IllegalStateException("ambiguous field " + srg);
            found = f;
        }
        if (found == null) throw new IllegalStateException("missing field " + srg);
        return found;
    }
    static void call(InsnList l, int op, String owner, String name, String desc) {
        l.add(new MethodInsnNode(op, owner, name, desc, op == INVOKEINTERFACE));
    }
    static void self(InsnList l) { l.add(new VarInsnNode(ALOAD, 0)); }
    static MethodNode method(ClassNode c, String name, String desc) {
        for (MethodNode m : c.methods) if (m.name.equals(name) && m.desc.equals(desc))
            throw new IllegalStateException("method already present " + name);
        MethodNode m = new MethodNode(ASM5, ACC_PUBLIC | ACC_SYNTHETIC, name, desc, null, null);
        c.methods.add(m); return m;
    }
    static void boolField(ClassNode c, String name) {
        for (FieldNode f : c.fields) if (f.name.equals(name)) throw new IllegalStateException("field collision");
        c.fields.add(new FieldNode(ACC_PRIVATE | ACC_VOLATILE | ACC_SYNTHETIC, name, "Z", null, null));
    }
    static void accessor(ClassNode c, String name, String field) {
        MethodNode get = method(c, name, "()Z");
        self(get.instructions); get.instructions.add(new FieldInsnNode(GETFIELD, M, field, "Z"));
        get.instructions.add(new InsnNode(IRETURN));
        MethodNode set = method(c, name, "(Z)V");
        self(set.instructions); set.instructions.add(new VarInsnNode(ILOAD, 1));
        set.instructions.add(new FieldInsnNode(PUTFIELD, M, field, "Z")); set.instructions.add(new InsnNode(RETURN));
    }
    static void wrapper(ClassNode c, String name, MethodNode original) {
        MethodNode m = method(c, name, "()V");
        self(m.instructions);
        call(m.instructions, (original.access & ACC_PRIVATE) != 0 ? INVOKESPECIAL : INVOKEVIRTUAL, M, original.name, "()V");
        m.instructions.add(new InsnNode(RETURN));
    }
    static void patchManager(ClassNode c) {
        MethodNode load = find(c, "func_148608_i", "loadSoundSystem");
        MethodNode reload = find(c, "func_148596_a", "reloadSoundSystem");
        MethodNode unload = find(c, "func_148613_b", "unloadSoundSystem");
        FieldNode loaded = field(c, "field_148617_f", "loaded", "Z");
        if (!shape(load).equals(LOAD_SHAPE) || (load.access & (ACC_PRIVATE | ACC_SYNCHRONIZED)) != (ACC_PRIVATE | ACC_SYNCHRONIZED))
            throw new IllegalStateException("unknown load shape or access");
        AbstractInsnNode afterLoad = null;
        boolean seenUnload = false, seenEvent = false;
        for (AbstractInsnNode i = reload.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof MethodInsnNode) {
                MethodInsnNode v = (MethodInsnNode)i;
                if (v.owner.equals(M) && v.name.equals(unload.name) && v.desc.equals("()V")) seenUnload = true;
                if (v.owner.equals(M) && v.name.equals(load.name) && v.desc.equals("()V") && seenUnload) afterLoad = i;
                if (v.owner.equals("cpw/mods/fml/common/eventhandler/EventBus") && v.name.equals("post")) seenEvent = true;
            }
        }
        if (!shape(reload).equals(RELOAD_SHAPE) || afterLoad == null || !seenEvent) throw new IllegalStateException("unknown reload shape");
        for (String s : c.interfaces) if (s.equals(A)) throw new IllegalStateException("already patched");
        c.interfaces.add(A);
        boolField(c, "initializing"); boolField(c, "reloadPending");
        loaded.access |= ACC_VOLATILE;
        for (FieldNode f : c.fields) if (f.name.equals("lafGeneration"))
            throw new IllegalStateException("generation field collision");
        c.fields.add(new FieldNode(ACC_PRIVATE | ACC_VOLATILE | ACC_SYNTHETIC, "lafGeneration", "J", null, null));
        MethodNode genGet = method(c, "$laf$generation", "()J");
        self(genGet.instructions); genGet.instructions.add(new FieldInsnNode(GETFIELD, M, "lafGeneration", "J"));
        genGet.instructions.add(new InsnNode(LRETURN));
        MethodNode genSet = method(c, "$laf$generation", "(J)V");
        self(genSet.instructions); genSet.instructions.add(new VarInsnNode(LLOAD, 1));
        genSet.instructions.add(new FieldInsnNode(PUTFIELD, M, "lafGeneration", "J"));
        genSet.instructions.add(new InsnNode(RETURN));
        accessor(c, "$laf$loaded", loaded.name);
        accessor(c, "$laf$initializing", "initializing");
        accessor(c, "$laf$pending", "reloadPending");
        wrapper(c, "$laf$load", load); wrapper(c, "$laf$unload", unload);
        MethodNode context = method(c, "$laf$contextCreated", "()Z");
        call(context.instructions, INVOKESTATIC, "org/lwjgl/openal/AL", "isCreated", "()Z");
        context.instructions.add(new InsnNode(IRETURN));
        MethodNode schedule = method(c, "$laf$schedule", "(Ljava/lang/Runnable;)V");
        schedule.instructions.add(new VarInsnNode(ALOAD, 1));
        call(schedule.instructions, INVOKESTATIC, L, "schedule", "(Ljava/lang/Runnable;)V");
        schedule.instructions.add(new InsnNode(RETURN));

        InsnList guard = new InsnList();
        guard.add(new LdcInsnNode(Type.getObjectType(R)));
        call(guard, INVOKESTATIC, L, "requirePatched", "(Ljava/lang/Class;)V");
        self(guard); call(guard, INVOKESTATIC, L, "begin", "(L" + A + ";)Z");
        LabelNode proceed = new LabelNode(), start = new LabelNode(), end = new LabelNode(), handler = new LabelNode();
        guard.add(new JumpInsnNode(IFNE, proceed)); guard.add(new InsnNode(RETURN)); guard.add(proceed); guard.add(start);
        load.instructions.insert(guard);
        // The original method catches RuntimeException from Thread.start.
        for (TryCatchBlockNode t : load.tryCatchBlocks) {
            AbstractInsnNode i = t.handler.getNext();
            while (i != null && i.getOpcode() < 0) i = i.getNext();
            if (i == null || i.getOpcode() != ASTORE) throw new IllegalStateException("unknown load handler");
            InsnList fail = new InsnList(); self(fail); fail.add(new InsnNode(ICONST_0));
            call(fail, INVOKESTATIC, L, "finish", "(L" + A + ";Z)V");
            load.instructions.insert(i, fail);
        }
        load.instructions.add(end); load.instructions.add(handler);
        int error = load.maxLocals++;
        load.instructions.add(new VarInsnNode(ASTORE, error)); self(load.instructions);
        load.instructions.add(new InsnNode(ICONST_0)); call(load.instructions, INVOKESTATIC, L, "finish", "(L" + A + ";Z)V");
        load.instructions.add(new VarInsnNode(ALOAD, error)); load.instructions.add(new InsnNode(ATHROW));
        load.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));

        // Coordinate unload/load under the manager lock, then publish the original
        // Forge event outside that lock. Preserve labels for debug metadata.
        if ((reload.access & ACC_SYNCHRONIZED) != 0)
            throw new IllegalStateException("unexpected synchronized reload");
        for (AbstractInsnNode i = reload.instructions.getFirst(); ; ) {
            AbstractInsnNode next = i.getNext();
            boolean last = i == afterLoad;
            if (i.getOpcode() >= 0) reload.instructions.remove(i);
            if (last) break;
            if (next == null) throw new IllegalStateException("missing reload boundary");
            i = next;
        }
        InsnList coordinated = new InsnList(); self(coordinated);
        call(coordinated, INVOKESTATIC, L, "reload", "(L" + A + ";)V");
        reload.instructions.insert(coordinated);
        LabelNode reloadStart = new LabelNode(), reloadEnd = new LabelNode(), reloadError = new LabelNode();
        reload.instructions.insert(reloadStart);
        reload.instructions.add(reloadEnd); reload.instructions.add(reloadError);
        int err = reload.maxLocals++;
        reload.instructions.add(new VarInsnNode(ASTORE, err));
        self(reload.instructions); reload.instructions.add(new VarInsnNode(ALOAD, err));
        call(reload.instructions, INVOKESTATIC, L, "quarantine", "(L" + A + ";Ljava/lang/Throwable;)V");
        reload.instructions.add(new VarInsnNode(ALOAD, err)); reload.instructions.add(new InsnNode(ATHROW));
        reload.tryCatchBlocks.add(new TryCatchBlockNode(reloadStart, reloadEnd, reloadError, "java/lang/Throwable"));
    }
    static void runnableOwner(InsnList list, String field) {
        self(list); list.add(new FieldInsnNode(GETFIELD, R, field, "L" + M + ";"));
    }
    static AbstractInsnNode previousCode(AbstractInsnNode i) {
        do { i = i.getPrevious(); } while (i != null && i.getOpcode() < 0);
        if (i == null) throw new IllegalStateException("missing instruction");
        return i;
    }
    static AbstractInsnNode nextCode(AbstractInsnNode i) {
        do { i = i.getNext(); } while (i != null && i.getOpcode() < 0);
        if (i == null) throw new IllegalStateException("missing instruction");
        return i;
    }
    static void patchRunnable(ClassNode c) {
        MethodNode run = find(c, "run", "run");
        if (!shape(run).equals(RUN_SHAPE) || (run.access & ACC_PUBLIC) == 0)
            throw new IllegalStateException("unknown Runnable shape");
        FieldNode owner = null;
        for (FieldNode f : c.fields) if (f.desc.equals("L" + M + ";") && (f.access & ACC_STATIC) == 0) {
            if (owner != null) throw new IllegalStateException("ambiguous Runnable owner"); owner = f;
        }
        if (owner == null) throw new IllegalStateException("missing Runnable owner");
        AbstractInsnNode constructor = null;
        for (AbstractInsnNode i = run.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof MethodInsnNode) {
                MethodInsnNode v = (MethodInsnNode)i;
                if (v.getOpcode() == INVOKESPECIAL && v.owner.equals(M + "$SoundSystemStarterThread") && v.name.equals("<init>")) {
                    if (constructor != null) throw new IllegalStateException("ambiguous constructor");
                    constructor = i;
                }
            }
        }
        if (constructor == null) throw new IllegalStateException("missing SoundSystem constructor");
        // Move the original loaded=true setter to the successful epilogue.
        // Validate its complete operand sequence before removing it.
        MethodInsnNode publish = null;
        for (AbstractInsnNode i = run.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof MethodInsnNode) {
                MethodInsnNode v = (MethodInsnNode)i;
                if (v.getOpcode() == INVOKESTATIC && v.owner.equals(M)
                    && v.name.equals("access$102") && v.desc.equals("(L" + M + ";Z)Z")) {
                    if (publish != null) throw new IllegalStateException("multiple loaded writes");
                    publish = v;
                }
            }
        }
        if (publish == null) throw new IllegalStateException("missing loaded setter");
        AbstractInsnNode one = previousCode(publish), ownerRead = previousCode(one);
        AbstractInsnNode selfRead = previousCode(ownerRead), pop = nextCode(publish);
        if (one.getOpcode() != ICONST_1 || ownerRead.getOpcode() != GETFIELD
            || !((FieldInsnNode)ownerRead).owner.equals(R) || !((FieldInsnNode)ownerRead).name.equals(owner.name)
            || selfRead.getOpcode() != ALOAD || ((VarInsnNode)selfRead).var != 0 || pop.getOpcode() != POP)
            throw new IllegalStateException("unknown loaded setter shape");
        for (AbstractInsnNode i : new AbstractInsnNode[] {selfRead, ownerRead, one, publish, pop})
            run.instructions.remove(i);

        InsnList check = new InsnList();
        LabelNode skipCheck = new LabelNode();
        runnableOwner(check, owner.name); check.add(new TypeInsnNode(INSTANCEOF, A));
        check.add(new JumpInsnNode(IFEQ, skipCheck));
        runnableOwner(check, owner.name); check.add(new TypeInsnNode(CHECKCAST, A));
        check.add(new MethodInsnNode(INVOKEINTERFACE, A, "$laf$contextCreated", "()Z", true));
        call(check, INVOKESTATIC, L, "requireContext", "(Z)V");
        check.add(skipCheck); run.instructions.insert(constructor, check);
        LabelNode start = new LabelNode(), end = new LabelNode(), handler = new LabelNode(), success = new LabelNode();
        LabelNode complete = new LabelNode(), plain = new LabelNode(), published = new LabelNode();
        int returns = 0;
        for (AbstractInsnNode i = run.instructions.getFirst(); i != null; ) {
            AbstractInsnNode next = i.getNext();
            if (i.getOpcode() == RETURN) {
                returns++;
                run.instructions.set(i, new JumpInsnNode(GOTO, success));
            }
            i = next;
        }
        if (returns != 1) throw new IllegalStateException("unknown Runnable return paths");
        run.instructions.insert(start);
        run.instructions.add(success);
        runnableOwner(run.instructions, owner.name); run.instructions.add(new TypeInsnNode(INSTANCEOF, A));
        run.instructions.add(new JumpInsnNode(IFEQ, plain));
        runnableOwner(run.instructions, owner.name); run.instructions.add(new TypeInsnNode(CHECKCAST, A));
        run.instructions.add(new InsnNode(ICONST_1));
        run.instructions.add(new MethodInsnNode(INVOKEINTERFACE, A, "$laf$loaded", "(Z)V", true));
        run.instructions.add(new JumpInsnNode(GOTO, published));
        run.instructions.add(plain);
        runnableOwner(run.instructions, owner.name); run.instructions.add(new InsnNode(ICONST_1));
        call(run.instructions, INVOKESTATIC, M, "access$102", "(L" + M + ";Z)Z");
        run.instructions.add(new InsnNode(POP));
        run.instructions.add(published); run.instructions.add(end);
        run.instructions.add(new JumpInsnNode(GOTO, complete));
        run.instructions.add(handler);
        int error = run.maxLocals++; run.instructions.add(new VarInsnNode(ASTORE, error));
        LabelNode skipFailure = new LabelNode();
        runnableOwner(run.instructions, owner.name); run.instructions.add(new TypeInsnNode(INSTANCEOF, A));
        run.instructions.add(new JumpInsnNode(IFEQ, skipFailure));
        runnableOwner(run.instructions, owner.name); run.instructions.add(new TypeInsnNode(CHECKCAST, A));
        run.instructions.add(new InsnNode(ICONST_0)); call(run.instructions, INVOKESTATIC, L, "finish", "(L" + A + ";Z)V");
        run.instructions.add(skipFailure);
        run.instructions.add(new VarInsnNode(ALOAD, error)); run.instructions.add(new InsnNode(ATHROW));
        run.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));
        // Completion notification is outside the protected initialization region.
        run.instructions.add(complete);
        LabelNode done = new LabelNode();
        runnableOwner(run.instructions, owner.name); run.instructions.add(new TypeInsnNode(INSTANCEOF, A));
        run.instructions.add(new JumpInsnNode(IFEQ, done));
        runnableOwner(run.instructions, owner.name); run.instructions.add(new TypeInsnNode(CHECKCAST, A));
        run.instructions.add(new InsnNode(ICONST_1)); call(run.instructions, INVOKESTATIC, L, "finish", "(L" + A + ";Z)V");
        run.instructions.add(done); run.instructions.add(new InsnNode(RETURN));
        MethodNode marker = method(c, "$laf$patched", "()V");
        marker.access |= ACC_STATIC; marker.instructions.add(new InsnNode(RETURN));
    }
    @Override public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !(transformedName != null && (target(transformedName.replace('.', '/'))))) return bytes;
        String expected = transformedName.replace('.', '/');
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode c = new ClassNode(ASM5); reader.accept(c, ClassReader.EXPAND_FRAMES);
            if (!c.name.equals(expected)) throw new IllegalStateException("unmapped class " + c.name);
            if (expected.equals(M)) patchManager(c); else patchRunnable(c);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
                @Override protected String getCommonSuperClass(String a, String b) {
                    if (a.equals(b)) return a;
                    if (a.startsWith(M) || b.startsWith(M)) return "java/lang/Object";
                    try {
                        ClassLoader l = SoundManagerTransformer.class.getClassLoader();
                        Class<?> x = Class.forName(a.replace('/', '.'), false, l), y = Class.forName(b.replace('/', '.'), false, l);
                        if (x.isAssignableFrom(y)) return a;
                        if (y.isAssignableFrom(x)) return b;
                        if (x.isInterface() || y.isInterface()) return "java/lang/Object";
                        do { x = x.getSuperclass(); } while (x != null && !x.isAssignableFrom(y));
                        return x == null ? "java/lang/Object" : x.getName().replace('.', '/');
                    } catch (Throwable e) { return "java/lang/Object"; }
                }
            };
            c.accept(writer); byte[] out = writer.toByteArray();
            System.out.println("[AudioFix] patched " + expected);
            return out;
        } catch (Throwable e) {
            Lifecycle.failure("refused unknown or invalid bytecode " + expected, e);
            return bytes;
        }
    }
}
