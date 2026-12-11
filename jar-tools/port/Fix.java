// Applies bytecode fixes to a (remapped) client jar so it runs on a newer Minecraft, and adds the
// compatibility classes and resources. Usage:
//   java Fix <in.jar> <out.jar> <rules.txt> <compat classes dir> <compat resources dir> <env jar or dir>...
// Rules (one per line, # comments):
//   STUB owner name desc          method becomes a no-op returning 0/false/null (desc may be *)
//   STUBCLASS owner               every method becomes a no-op (constructors only call super())
//   THROW owner name desc => message   method throws UnsupportedOperationException(message)
//   INSTANCEOF owner              "x instanceof owner" becomes false
//   RETARGET mixin handler targetName newTargetDesc [=> Ltype;: insns | F: insns]
//                                 @Inject handler re-shaped for a target whose parameters changed:
//                                 kept params are matched by type in order, removed ones read as the given insns (or 0/null)
//   STUBCLINIT owner              the static initialiser becomes empty
//   DROPMETHOD owner name desc    remove the method (e.g. a mixin injector whose target is gone)
//   BODY owner name desc => staticOwner staticName   body becomes "return staticOwner.staticName(args...)"
//   CALL owner name desc => insns                      replace every call to owner.name desc
//   GET|PUT|GETSTATIC|PUTSTATIC owner name desc => insns   replace field accesses
//   NEW owner ctorDesc => insns   replace "new owner(args)" (the NEW/DUP pair is removed; insns get the args)
//   ANNOT owner "old" "new"       replace text inside the annotation strings of one class
// insns: POP POP2 SWAP DUP DUP_X1 DUP_X2 ICONST_0..5 ACONST_NULL LCONST_0 FCONST_0 DCONST_0
//        INVOKESTATIC|INVOKEVIRTUAL|INVOKEINTERFACE|INVOKESPECIAL owner name desc
//        GETSTATIC|PUTSTATIC|GETFIELD|PUTFIELD owner name desc   CHECKCAST type
// Calls to classes that turned into interfaces (or back) get the right opcode automatically.
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

public class Fix {
    record Rule(String kind, String owner, String name, String desc, String[] insns, String a, String b) {}

    static final Map<String, String[]> hier = new HashMap<>(); // name -> [super, iface?]
    static final Set<String> interfaces = new HashSet<>();
    static final List<Rule> rules = new ArrayList<>();
    static final Map<String, Integer> used = new HashMap<>();

    static void index(InputStream in) throws IOException {
        ZipInputStream z = new ZipInputStream(in);
        for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
            byte[] b = z.readAllBytes();
            if (e.getName().endsWith(".class")) {
                try {
                    ClassReader r = new ClassReader(b);
                    hier.putIfAbsent(r.getClassName(), new String[]{r.getSuperName()});
                    if ((r.getAccess() & Opcodes.ACC_INTERFACE) != 0) interfaces.add(r.getClassName());
                } catch (Exception ignored) {}
            } else if (e.getName().startsWith("META-INF/jars/") && e.getName().endsWith(".jar")) index(new ByteArrayInputStream(b));
        }
    }

    static String superOf(String n) {
        String[] h = hier.get(n);
        if (h != null) return h[0];
        try (InputStream in = ClassLoader.getSystemResourceAsStream(n + ".class")) {
            if (in == null) return null;
            ClassReader r = new ClassReader(in);
            hier.put(n, new String[]{r.getSuperName()});
            if ((r.getAccess() & Opcodes.ACC_INTERFACE) != 0) interfaces.add(n);
            return r.getSuperName();
        } catch (IOException e) { return null; }
    }

    static boolean isInterface(String n) { superOf(n); return interfaces.contains(n); }

    static class Writer extends ClassWriter {
        Writer() { super(ClassWriter.COMPUTE_FRAMES); }
        @Override protected String getCommonSuperClass(String a, String b) {
            if (a.equals(b)) return a;
            if (isInterface(a) || isInterface(b)) return "java/lang/Object";
            List<String> chain = new ArrayList<>();
            for (String s = a; s != null; s = superOf(s)) chain.add(s);
            for (String s = b; s != null; s = superOf(s)) if (chain.contains(s)) return s;
            return "java/lang/Object";
        }
    }

    static InsnList parse(String[] t) {
        InsnList l = new InsnList();
        for (int i = 0; i < t.length; i++) {
            String op = t[i];
            switch (op) {
                case "INVOKESTATIC", "INVOKEVIRTUAL", "INVOKEINTERFACE", "INVOKESPECIAL" -> {
                    int opc = switch (op) { case "INVOKESTATIC" -> Opcodes.INVOKESTATIC; case "INVOKEVIRTUAL" -> Opcodes.INVOKEVIRTUAL; case "INVOKEINTERFACE" -> Opcodes.INVOKEINTERFACE; default -> Opcodes.INVOKESPECIAL; };
                    l.add(new MethodInsnNode(opc, t[i + 1], t[i + 2], t[i + 3], opc == Opcodes.INVOKEINTERFACE || (opc == Opcodes.INVOKESTATIC && isInterface(t[i + 1]))));
                    i += 3;
                }
                case "GETSTATIC", "PUTSTATIC", "GETFIELD", "PUTFIELD" -> {
                    int opc = switch (op) { case "GETSTATIC" -> Opcodes.GETSTATIC; case "PUTSTATIC" -> Opcodes.PUTSTATIC; case "GETFIELD" -> Opcodes.GETFIELD; default -> Opcodes.PUTFIELD; };
                    l.add(new FieldInsnNode(opc, t[i + 1], t[i + 2], t[i + 3]));
                    i += 3;
                }
                case "CHECKCAST" -> { l.add(new TypeInsnNode(Opcodes.CHECKCAST, t[i + 1])); i++; }
                default -> {
                    int opc;
                    try { opc = Opcodes.class.getField(op).getInt(null); } catch (Exception ex) { throw new IllegalArgumentException("unknown insn " + op); }
                    l.add(new InsnNode(opc));
                }
            }
        }
        return l;
    }

    static void empty(MethodNode m) {
        m.instructions.clear();
        m.tryCatchBlocks.clear();
        m.localVariables = null;
        m.visibleLocalVariableAnnotations = null; m.invisibleLocalVariableAnnotations = null;
        Type r = Type.getReturnType(m.desc);
        InsnList i = m.instructions;
        switch (r.getSort()) {
            case Type.VOID -> i.add(new InsnNode(Opcodes.RETURN));
            case Type.BOOLEAN, Type.CHAR, Type.BYTE, Type.SHORT, Type.INT -> { i.add(new InsnNode(Opcodes.ICONST_0)); i.add(new InsnNode(Opcodes.IRETURN)); }
            case Type.LONG -> { i.add(new InsnNode(Opcodes.LCONST_0)); i.add(new InsnNode(Opcodes.LRETURN)); }
            case Type.FLOAT -> { i.add(new InsnNode(Opcodes.FCONST_0)); i.add(new InsnNode(Opcodes.FRETURN)); }
            case Type.DOUBLE -> { i.add(new InsnNode(Opcodes.DCONST_0)); i.add(new InsnNode(Opcodes.DRETURN)); }
            default -> { i.add(new InsnNode(Opcodes.ACONST_NULL)); i.add(new InsnNode(Opcodes.ARETURN)); }
        }
    }

    static void thrower(MethodNode m, String msg) {
        m.instructions.clear(); m.tryCatchBlocks.clear(); m.localVariables = null;
        m.visibleLocalVariableAnnotations = null; m.invisibleLocalVariableAnnotations = null;
        m.instructions.add(new TypeInsnNode(Opcodes.NEW, "java/lang/UnsupportedOperationException"));
        m.instructions.add(new InsnNode(Opcodes.DUP));
        m.instructions.add(new LdcInsnNode(msg));
        m.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/UnsupportedOperationException", "<init>", "(Ljava/lang/String;)V", false));
        m.instructions.add(new InsnNode(Opcodes.ATHROW));
    }

    static void body(ClassNode c, MethodNode m, String sOwner, String sName) {
        m.instructions.clear(); m.tryCatchBlocks.clear(); m.localVariables = null;
        m.visibleLocalVariableAnnotations = null; m.invisibleLocalVariableAnnotations = null;
        boolean st = (m.access & Opcodes.ACC_STATIC) != 0;
        List<Type> args = new ArrayList<>();
        if (!st) args.add(Type.getObjectType(c.name));
        args.addAll(Arrays.asList(Type.getArgumentTypes(m.desc)));
        int slot = 0;
        for (Type t : args) { m.instructions.add(new VarInsnNode(t.getOpcode(Opcodes.ILOAD), slot)); slot += t.getSize(); }
        Type ret = Type.getReturnType(m.desc);
        m.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, sOwner, sName, Type.getMethodDescriptor(ret, args.toArray(new Type[0])), false));
        m.instructions.add(new InsnNode(ret.getOpcode(Opcodes.IRETURN)));
    }

    static boolean matches(Rule r, String owner, String name, String desc) {
        return r.owner.equals(owner) && r.name.equals(name) && (r.desc.equals("*") || r.desc.equals(desc));
    }

    static Object fixAnnValue(Object v, String from, String to) {
        if (v instanceof String s) return s.replace(from, to);
        if (v instanceof AnnotationNode a) { fixAnn(a, from, to); return a; }
        if (v instanceof List<?> l) { List<Object> r = new ArrayList<>(); for (Object o : l) r.add(fixAnnValue(o, from, to)); return r; }
        return v;
    }
    static void fixAnn(AnnotationNode a, String from, String to) {
        if (a.values != null) for (int i = 1; i < a.values.size(); i += 2) a.values.set(i, fixAnnValue(a.values.get(i), from, to));
    }
    static void fixAnns(List<AnnotationNode> l, String from, String to) { if (l != null) for (AnnotationNode a : l) fixAnn(a, from, to); }

    /** Rewrites a mixin @Inject handler for a target method whose parameters changed. */
    static void retarget(ClassNode c, MethodNode m, Rule r) {
        Type[] params = Type.getArgumentTypes(m.desc);
        int k = 0;
        while (k < params.length && !params[k].getDescriptor().startsWith("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo")) k++;
        if (k == params.length) throw new IllegalStateException("no CallbackInfo in " + c.name + "." + m.name + m.desc);
        Type[] newArgs = Type.getArgumentTypes(r.desc);
        boolean st = (m.access & Opcodes.ACC_STATIC) != 0;
        int base = st ? 0 : 1;
        // old param i -> new param j (same type, in order)
        int[] map = new int[k];
        int next = 0;
        for (int i = 0; i < k; i++) {
            map[i] = -1;
            for (int j = next; j < newArgs.length; j++) if (newArgs[j].equals(params[i])) { map[i] = j; next = j + 1; break; }
        }
        int[] oldSlot = new int[k];
        int s = base;
        for (int i = 0; i < k; i++) { oldSlot[i] = s; s += params[i].getSize(); }
        int oldEnd = s;
        int[] newSlot = new int[newArgs.length];
        s = base;
        for (int j = 0; j < newArgs.length; j++) { newSlot[j] = s; s += newArgs[j].getSize(); }
        int delta = s - oldEnd;
        Map<String, String[]> repl = new HashMap<>();
        if (r.insns.length > 0) for (String part : String.join(" ", r.insns).split("\\|")) {
            String[] kv = part.trim().split(":\\s*", 2);
            repl.put(kv[0].trim(), kv[1].trim().split("\\s+"));
        }
        for (AbstractInsnNode in : m.instructions.toArray()) {
            int var; boolean store = false;
            if (in instanceof VarInsnNode v) { var = v.var; store = v.getOpcode() >= Opcodes.ISTORE && v.getOpcode() <= Opcodes.ASTORE; }
            else if (in instanceof IincInsnNode ii) var = ii.var;
            else continue;
            if (var < base) continue;
            int nv;
            if (var >= oldEnd) nv = var + delta;
            else {
                int i = 0;
                while (i < k && oldSlot[i] != var) i++;
                if (i == k) throw new IllegalStateException("odd slot " + var + " in " + m.name);
                if (map[i] >= 0) nv = newSlot[map[i]];
                else {
                    if (store || in instanceof IincInsnNode) throw new IllegalStateException("handler writes removed param " + i + " in " + m.name);
                    String[] ins = repl.get(params[i].getDescriptor());
                    InsnList l = ins != null ? parse(ins) : defaultValue(params[i]);
                    m.instructions.insert(in, l);
                    m.instructions.remove(in);
                    continue;
                }
            }
            if (in instanceof VarInsnNode v) v.var = nv; else ((IincInsnNode) in).var = nv;
        }
        Type[] all = new Type[newArgs.length + params.length - k];
        System.arraycopy(newArgs, 0, all, 0, newArgs.length);
        System.arraycopy(params, k, all, newArgs.length, params.length - k);
        m.desc = Type.getMethodDescriptor(Type.getReturnType(m.desc), all);
        m.signature = null; m.localVariables = null; m.parameters = null;
        m.visibleParameterAnnotations = null; m.invisibleParameterAnnotations = null;
        m.maxLocals = Math.max(m.maxLocals + Math.max(delta, 0), s + 4);
        // point the injector at the exact new method
        List<AnnotationNode> anns = new ArrayList<>();
        if (m.visibleAnnotations != null) anns.addAll(m.visibleAnnotations);
        if (m.invisibleAnnotations != null) anns.addAll(m.invisibleAnnotations);
        for (AnnotationNode a : anns) if (a.values != null) for (int i = 0; i < a.values.size(); i += 2)
            if (a.values.get(i).equals("method")) a.values.set(i + 1, new ArrayList<>(List.of(r.name + r.desc)));
    }

    static InsnList defaultValue(Type t) {
        InsnList l = new InsnList();
        switch (t.getSort()) {
            case Type.BOOLEAN, Type.CHAR, Type.BYTE, Type.SHORT, Type.INT -> l.add(new InsnNode(Opcodes.ICONST_0));
            case Type.LONG -> l.add(new InsnNode(Opcodes.LCONST_0));
            case Type.FLOAT -> l.add(new InsnNode(Opcodes.FCONST_0));
            case Type.DOUBLE -> l.add(new InsnNode(Opcodes.DCONST_0));
            default -> l.add(new InsnNode(Opcodes.ACONST_NULL));
        }
        return l;
    }

    static boolean process(ClassNode c) {
        boolean changed = false;
        for (Rule r : rules) if (r.kind.equals("RETARGET") && r.owner.equals(c.name)) {
            for (MethodNode m : c.methods) if (m.name.equals(r.a)) { retarget(c, m, r); used.merge(r.toString(), 1, Integer::sum); changed = true; }
        }
        // annotation text edits
        for (Rule r : rules) if (r.kind.equals("ANNOT") && r.owner.equals(c.name)) {
            fixAnns(c.visibleAnnotations, r.a, r.b); fixAnns(c.invisibleAnnotations, r.a, r.b);
            for (MethodNode m : c.methods) { fixAnns(m.visibleAnnotations, r.a, r.b); fixAnns(m.invisibleAnnotations, r.a, r.b); }
            used.merge(r.toString(), 1, Integer::sum); changed = true;
        }
        Iterator<MethodNode> it = c.methods.iterator();
        while (it.hasNext()) {
            MethodNode m = it.next();
            boolean done = false;
            for (Rule r : rules) {
                if (r.kind.equals("DROPMETHOD") && matches(r, c.name, m.name, m.desc)) { it.remove(); used.merge(r.toString(), 1, Integer::sum); changed = done = true; break; }
                if ((m.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
                if (r.kind.equals("THROW") && matches(r, c.name, m.name, m.desc)) {
                    thrower(m, String.join(" ", r.insns)); used.merge(r.toString(), 1, Integer::sum); changed = done = true; break;
                }
                if (r.kind.equals("STUBCLASS") && r.owner.equals(c.name) && m.name.equals("<init>")) {
                    m.instructions.clear(); m.tryCatchBlocks.clear(); m.localVariables = null;
                    m.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    m.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, c.superName, "<init>", "()V", false));
                    m.instructions.add(new InsnNode(Opcodes.RETURN));
                    used.merge(r.toString(), 1, Integer::sum); changed = done = true; break;
                }
                if ((r.kind.equals("STUB") && matches(r, c.name, m.name, m.desc))
                        || (r.kind.equals("STUBCLASS") && r.owner.equals(c.name) && !m.name.startsWith("<"))
                        || (r.kind.equals("STUBCLINIT") && r.owner.equals(c.name) && m.name.equals("<clinit>"))) {
                    empty(m); used.merge(r.toString(), 1, Integer::sum); changed = done = true; break;
                }
                if (r.kind.equals("BODY") && matches(r, c.name, m.name, m.desc)) {
                    body(c, m, r.a, r.b); used.merge(r.toString(), 1, Integer::sum); changed = done = true; break;
                }
            }
            if (done) continue;
            // call-site rewrites
            for (AbstractInsnNode in : m.instructions.toArray()) {
                if (in instanceof MethodInsnNode mi) {
                    Rule hit = null;
                    for (Rule r : rules) if (r.kind.equals("CALL") && matches(r, mi.owner, mi.name, mi.desc)) { hit = r; break; }
                    if (hit == null && mi.name.equals("<init>"))
                        for (Rule r : rules) if (r.kind.equals("NEW") && r.owner.equals(mi.owner) && r.desc.equals(mi.desc)) { hit = r; break; }
                    if (hit != null) {
                        if (hit.kind.equals("NEW")) removeNewDup(m, mi);
                        m.instructions.insert(mi, parse(hit.insns));
                        m.instructions.remove(mi);
                        used.merge(hit.toString(), 1, Integer::sum); changed = true;
                        continue;
                    }
                    if (mi.getOpcode() != Opcodes.INVOKESPECIAL && mi.getOpcode() != Opcodes.INVOKESTATIC && !mi.owner.startsWith("[")) {
                        boolean itf = isInterface(mi.owner);
                        if (itf && mi.getOpcode() == Opcodes.INVOKEVIRTUAL) { mi.setOpcode(Opcodes.INVOKEINTERFACE); mi.itf = true; changed = true; used.merge("auto-interface " + mi.owner, 1, Integer::sum); }
                        else if (!itf && mi.getOpcode() == Opcodes.INVOKEINTERFACE && hier.containsKey(mi.owner)) { mi.setOpcode(Opcodes.INVOKEVIRTUAL); mi.itf = false; changed = true; used.merge("auto-class " + mi.owner, 1, Integer::sum); }
                    } else if (mi.getOpcode() == Opcodes.INVOKESTATIC && mi.itf != isInterface(mi.owner) && hier.containsKey(mi.owner)) {
                        mi.itf = isInterface(mi.owner); changed = true;
                    }
                } else if (in instanceof TypeInsnNode ti && ti.getOpcode() == Opcodes.INSTANCEOF) {
                    for (Rule r : rules) if (r.kind.equals("INSTANCEOF") && r.owner.equals(ti.desc)) {
                        m.instructions.insert(ti, parse(new String[]{"POP", "ICONST_0"}));
                        m.instructions.remove(ti);
                        used.merge(r.toString(), 1, Integer::sum); changed = true;
                        break;
                    }
                } else if (in instanceof FieldInsnNode fi) {
                    String kind = switch (fi.getOpcode()) { case Opcodes.GETFIELD -> "GET"; case Opcodes.PUTFIELD -> "PUT"; case Opcodes.GETSTATIC -> "GETSTATIC"; default -> "PUTSTATIC"; };
                    for (Rule r : rules) if (r.kind.equals(kind) && matches(r, fi.owner, fi.name, fi.desc)) {
                        m.instructions.insert(fi, parse(r.insns));
                        m.instructions.remove(fi);
                        used.merge(r.toString(), 1, Integer::sum); changed = true;
                        break;
                    }
                }
            }
        }
        return changed;
    }

    /** Removes the NEW/DUP that belongs to this constructor call (javac emits NEW, DUP, args..., INVOKESPECIAL). */
    static void removeNewDup(MethodNode m, MethodInsnNode init) {
        int depth = 0;
        for (AbstractInsnNode p = init.getPrevious(); p != null; p = p.getPrevious()) {
            if (p instanceof MethodInsnNode q && q.name.equals("<init>") && q.owner.equals(init.owner)) depth++;
            if (p instanceof TypeInsnNode t && t.getOpcode() == Opcodes.NEW && t.desc.equals(init.owner)) {
                if (depth == 0) {
                    AbstractInsnNode dup = t.getNext();
                    if (dup != null && dup.getOpcode() == Opcodes.DUP) m.instructions.remove(dup);
                    m.instructions.remove(t);
                    return;
                }
                depth--;
            }
        }
        throw new IllegalStateException("no NEW for " + init.owner + init.desc + " in " + m.name);
    }

    public static void main(String[] a) throws Exception {
        for (int i = 5; i < a.length; i++) {
            Path p = Paths.get(a[i]);
            if (Files.isDirectory(p)) { try (var s = Files.walk(p)) { for (Path j : s.filter(x -> x.toString().endsWith(".jar")).toList()) try (InputStream in = Files.newInputStream(j)) { index(in); } } }
            else try (InputStream in = Files.newInputStream(p)) { index(in); }
        }
        try (InputStream in = Files.newInputStream(Paths.get(a[0]))) { index(in); }
        Path compatClasses = Paths.get(a[3]);
        try (var s = Files.walk(compatClasses)) {
            for (Path f : s.filter(x -> x.toString().endsWith(".class")).toList()) {
                ClassReader r = new ClassReader(Files.readAllBytes(f));
                hier.put(r.getClassName(), new String[]{r.getSuperName()});
                if ((r.getAccess() & Opcodes.ACC_INTERFACE) != 0) interfaces.add(r.getClassName());
            }
        }
        for (String line : Files.readAllLines(Paths.get(a[2]))) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] halves = line.split("\\s*=>\\s*", 2);
            String[] w = halves[0].split("\\s+");
            String[] insns = halves.length > 1 ? halves[1].trim().split("\\s+") : new String[0];
            switch (w[0]) {
                // RETARGET mixinClass handlerName targetName newTargetDesc [=> Ltype;: insns | F: insns]
                case "RETARGET" -> rules.add(new Rule(w[0], w[1], w[3], w[4], insns, w[2], null));
                case "THROW" -> rules.add(new Rule(w[0], w[1], w[2], w[3], insns, null, null));
                case "STUBCLASS", "STUBCLINIT", "INSTANCEOF" -> rules.add(new Rule(w[0], w[1], "", "", insns, null, null));
                case "STUB", "DROPMETHOD", "CALL", "GET", "PUT", "GETSTATIC", "PUTSTATIC" -> rules.add(new Rule(w[0], w[1], w[2], w[3], insns, null, null));
                case "BODY" -> rules.add(new Rule(w[0], w[1], w[2], w[3], insns, insns[0], insns[1]));
                case "NEW" -> rules.add(new Rule(w[0], w[1], "<init>", w[2], insns, null, null));
                case "ANNOT" -> { Matcher m = Pattern.compile("\"(.*?)\"\\s+\"(.*?)\"").matcher(line); if (!m.find()) throw new IllegalArgumentException(line); rules.add(new Rule("ANNOT", w[1], "", "", insns, m.group(1), m.group(2))); }
                default -> throw new IllegalArgumentException(line);
            }
        }
        int changedClasses = 0;
        Set<String> written = new HashSet<>();
        // Files in the compat resources dir replace jar entries of the same name (e.g. the NOTICE).
        Set<String> replaced = new HashSet<>();
        if (Files.isDirectory(Paths.get(a[4])))
            try (var s = Files.walk(Paths.get(a[4]))) {
                s.filter(Files::isRegularFile).forEach(f -> replaced.add(Paths.get(a[4]).relativize(f).toString().replace('\\', '/')));
            }
        // Compat classes with the same name as a client class replace it (rewritten for 26.3, e.g. seedscan/SeedWorldgen).
        if (Files.isDirectory(compatClasses))
            try (var s = Files.walk(compatClasses)) {
                s.filter(Files::isRegularFile).forEach(f -> replaced.add(compatClasses.relativize(f).toString().replace('\\', '/')));
            }
        try (ZipFile in = new ZipFile(a[0]); ZipOutputStream out = new ZipOutputStream(new FileOutputStream(a[1]))) {
            for (ZipEntry e : Collections.list(in.entries())) {
                String name = e.getName();
                if (replaced.contains(name)) { System.out.println("replaced " + name); continue; }
                byte[] b = in.getInputStream(e).readAllBytes();
                if (name.endsWith(".class") && (name.startsWith("net/spectre/") || name.startsWith("com/example/"))) {
                    ClassNode c = new ClassNode();
                    new ClassReader(b).accept(c, 0);
                    if (process(c)) {
                        Writer w = new Writer();
                        c.accept(w);
                        b = w.toByteArray();
                        changedClasses++;
                    }
                }
                ZipEntry ne = new ZipEntry(name);
                ne.setTime(e.getTime());
                out.putNextEntry(ne); out.write(b); out.closeEntry();
                written.add(name);
            }
            for (Path root : new Path[]{compatClasses, Paths.get(a[4])}) {
                if (!Files.isDirectory(root)) continue;
                try (var s = Files.walk(root)) {
                    for (Path f : s.filter(Files::isRegularFile).toList()) {
                        String name = root.relativize(f).toString().replace('\\', '/');
                        if (!written.add(name)) throw new IllegalStateException("duplicate " + name);
                        out.putNextEntry(new ZipEntry(name)); out.write(Files.readAllBytes(f)); out.closeEntry();
                    }
                }
            }
        }
        for (Rule r : rules) if (!used.containsKey(r.toString())) System.out.println("WARNING unused rule: " + r.kind + " " + r.owner + " " + r.name + " " + r.desc);
        used.keySet().stream().filter(k -> k.startsWith("auto-")).sorted().forEach(k -> System.out.println("  " + k + " x" + used.get(k)));
        System.out.println("fixed " + changedClasses + " classes -> " + a[1]);
    }
}
