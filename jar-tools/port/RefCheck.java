// Lists every Minecraft / Fabric API class, method and field the client jar uses (plain code,
// mixin targets, @Shadow/@Accessor/@Invoker members, @At targets, access widener) that does
// not exist in a given Minecraft environment. Run once per Minecraft version and diff.
// Usage: java RefCheck <client.jar> <out.txt> <env jar or dir>...
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class RefCheck {
    static final Map<String, ClassNode> env = new HashMap<>();
    static final Map<String, ClassNode> own = new HashMap<>();
    static final TreeSet<String> out = new TreeSet<>();
    static final Set<String> mixinClasses = new HashSet<>();

    static void readJar(InputStream in, Map<String, ClassNode> into, boolean nested) throws IOException {
        ZipInputStream z = new ZipInputStream(in);
        for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
            String n = e.getName();
            byte[] b = z.readAllBytes();
            if (n.endsWith(".class") && !n.startsWith("META-INF/versions/")) {
                try {
                    ClassNode cn = new ClassNode();
                    new ClassReader(b).accept(cn, ClassReader.SKIP_FRAMES);
                    into.putIfAbsent(cn.name, cn);
                } catch (Exception ex) { /* ignore odd classes */ }
            } else if (nested && n.startsWith("META-INF/jars/") && n.endsWith(".jar")) {
                readJar(new ByteArrayInputStream(b), env, true);
            }
        }
    }

    static ClassNode cls(String name) {
        if (name == null) return null;
        ClassNode c = env.get(name);
        if (c == null) c = own.get(name);
        if (c != null) return c;
        try (InputStream in = ClassLoader.getSystemResourceAsStream(name + ".class")) {
            if (in == null) return null;
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, ClassReader.SKIP_CODE);
            env.put(name, cn);
            return cn;
        } catch (IOException e) { return null; }
    }

    static boolean watched(String owner) {
        if (owner.startsWith("[")) owner = owner.replaceAll("^\\[+L?", "").replace(";", "");
        return owner.startsWith("net/minecraft/") || owner.startsWith("com/mojang/") || owner.startsWith("net/fabricmc/fabric/")
            || owner.startsWith("com/llamalad7/") || owner.startsWith("org/spongepowered/");
    }

    static boolean hasMethod(String owner, String name, String desc, Set<String> seen) {
        if (owner.startsWith("[")) return true;
        ClassNode c = cls(owner);
        if (c == null || !seen.add(owner)) return false;
        for (MethodNode m : c.methods)
            if (m.name.equals(name) && (desc == null || m.desc.equals(desc))) return true;
        if (c.superName != null && hasMethod(c.superName, name, desc, seen)) return true;
        for (String i : c.interfaces) if (hasMethod(i, name, desc, seen)) return true;
        return false;
    }

    static boolean hasField(String owner, String name, String desc, Set<String> seen) {
        ClassNode c = cls(owner);
        if (c == null || !seen.add(owner)) return false;
        for (FieldNode f : c.fields)
            if (f.name.equals(name) && (desc == null || f.desc.equals(desc))) return true;
        if (c.superName != null && hasField(c.superName, name, desc, seen)) return true;
        for (String i : c.interfaces) if (hasField(i, name, desc, seen)) return true;
        return false;
    }

    static void type(String where, Type t) {
        while (t.getSort() == Type.ARRAY) t = t.getElementType();
        if (t.getSort() == Type.OBJECT && watched(t.getInternalName()) && cls(t.getInternalName()) == null)
            out.add("CLASS  " + t.getInternalName() + "   <- " + where);
        if (t.getSort() == Type.METHOD) { type(where, t.getReturnType()); for (Type a : t.getArgumentTypes()) type(where, a); }
    }

    static void method(String where, String owner, String name, String desc) {
        if (!watched(owner) || mixinClasses.contains(owner)) return;
        if (cls(owner.startsWith("[") ? "java/lang/Object" : owner) == null) { out.add("CLASS  " + owner + "   <- " + where); return; }
        if (!hasMethod(owner, name, desc, new HashSet<>())) out.add("METHOD " + owner + "." + name + desc + "   <- " + where);
    }

    static void field(String where, String owner, String name, String desc) {
        if (!watched(owner) || mixinClasses.contains(owner)) return;
        if (cls(owner) == null) { out.add("CLASS  " + owner + "   <- " + where); return; }
        if (!hasField(owner, name, desc, new HashSet<>())) out.add("FIELD  " + owner + "." + name + ":" + desc + "   <- " + where);
    }

    static void handle(String where, Handle h) {
        if (h.getTag() <= Opcodes.H_PUTSTATIC) field(where, h.getOwner(), h.getName(), h.getDesc());
        else method(where, h.getOwner(), h.getName(), h.getDesc());
    }

    static void code(ClassNode c) {
        String cw = c.name;
        if (c.superName != null && watched(c.superName) && cls(c.superName) == null) out.add("CLASS  " + c.superName + "   <- super of " + cw);
        for (String i : c.interfaces) if (watched(i) && cls(i) == null) out.add("CLASS  " + i + "   <- interface of " + cw);
        for (FieldNode f : c.fields) type(cw + "." + f.name, Type.getType(f.desc));
        for (MethodNode m : c.methods) {
            String w = cw + "." + m.name;
            type(w, Type.getMethodType(m.desc));
            // overriding a Minecraft method that no longer exists (e.g. Screen.render signature change)
            for (AbstractInsnNode in : m.instructions) {
                if (in instanceof MethodInsnNode mi) { method(w, mi.owner, mi.name, mi.desc); }
                else if (in instanceof FieldInsnNode fi) { field(w, fi.owner, fi.name, fi.desc); }
                else if (in instanceof TypeInsnNode ti) { type(w, ti.desc.startsWith("[") ? Type.getType(ti.desc) : Type.getObjectType(ti.desc)); }
                else if (in instanceof LdcInsnNode li && li.cst instanceof Type t) { type(w, t); }
                else if (in instanceof InvokeDynamicInsnNode di) {
                    for (Object a : di.bsmArgs) if (a instanceof Handle h) handle(w, h);
                }
            }
        }
        overrides(c);
    }

    /** Methods a class overrides from a Minecraft superclass: if the super method vanished, the override silently stops being called. */
    static void overrides(ClassNode c) {
        if (mixinClasses.contains(c.name)) return;
        List<String> supers = new ArrayList<>();
        for (String s = c.superName; s != null; ) { ClassNode sc = cls(s); if (sc == null) break; supers.add(s); s = sc.superName; }
        boolean mcSuper = supers.stream().anyMatch(RefCheck::watched) || c.interfaces.stream().anyMatch(RefCheck::watched);
        if (!mcSuper) return;
        for (MethodNode m : c.methods) {
            if ((m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) != 0 || m.name.startsWith("<") || (m.access & Opcodes.ACC_SYNTHETIC) != 0) continue;
            if (m.visibleAnnotations != null && m.visibleAnnotations.stream().anyMatch(a -> a.desc.equals("Ljava/lang/Override;"))) {}
            // record methods that match in the baseline: done by diffing the two runs (this prints overrides found)
            boolean found = false;
            for (String s : supers) if (watched(s) && hasMethod(s, m.name, m.desc, new HashSet<>())) { found = true; break; }
            if (!found) for (String i : c.interfaces) if (watched(i) && hasMethod(i, m.name, m.desc, new HashSet<>())) { found = true; break; }
            if (found) out.add("OVERRIDE-OK " + c.name + "." + m.name + m.desc);
        }
    }

    static List<Object> vals(AnnotationNode a) { return a.values == null ? List.of() : a.values; }
    static Object val(AnnotationNode a, String key) {
        List<Object> v = vals(a);
        for (int i = 0; i < v.size(); i += 2) if (key.equals(v.get(i))) return v.get(i + 1);
        return null;
    }

    static List<AnnotationNode> anns(List<AnnotationNode> a, List<AnnotationNode> b) {
        List<AnnotationNode> r = new ArrayList<>();
        if (a != null) r.addAll(a);
        if (b != null) r.addAll(b);
        return r;
    }

    static void mixin(ClassNode c) {
        List<String> targets = new ArrayList<>();
        for (AnnotationNode a : anns(c.visibleAnnotations, c.invisibleAnnotations)) {
            if (!a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) continue;
            Object v = val(a, "value");
            if (v instanceof List<?> l) for (Object o : l) targets.add(((Type) o).getInternalName());
            Object t = val(a, "targets");
            if (t instanceof List<?> l) for (Object o : l) targets.add(((String) o).replace('.', '/'));
        }
        for (String t : targets) if (cls(t) == null) out.add("MIXIN-TARGET " + t + "   <- " + c.name);
        for (FieldNode f : c.fields) for (AnnotationNode a : anns(f.visibleAnnotations, f.invisibleAnnotations))
            if (a.desc.equals("Lorg/spongepowered/asm/mixin/Shadow;"))
                for (String t : targets) if (cls(t) != null && !hasField(t, prefix(f.name, a), f.desc, new HashSet<>()))
                    out.add("SHADOW-FIELD " + t + "." + f.name + ":" + f.desc + "   <- " + c.name);
        for (MethodNode m : c.methods) {
            for (AnnotationNode a : anns(m.visibleAnnotations, m.invisibleAnnotations)) {
                String d = a.desc;
                if (d.equals("Lorg/spongepowered/asm/mixin/Shadow;") || d.equals("Lorg/spongepowered/asm/mixin/Overwrite;")) {
                    for (String t : targets) if (cls(t) != null && !hasMethod(t, prefix(m.name, a), m.desc, new HashSet<>()))
                        out.add("SHADOW-METHOD " + t + "." + m.name + m.desc + "   <- " + c.name);
                } else if (d.equals("Lorg/spongepowered/asm/mixin/gen/Accessor;")) {
                    String n = (String) val(a, "value");
                    if (n == null || n.isEmpty()) n = accessorName(m.name);
                    for (String t : targets) if (cls(t) != null && !hasField(t, n, null, new HashSet<>()))
                        out.add("ACCESSOR " + t + "." + n + "   <- " + c.name + "." + m.name);
                } else if (d.equals("Lorg/spongepowered/asm/mixin/gen/Invoker;")) {
                    String n = (String) val(a, "value");
                    if (n == null || n.isEmpty()) n = accessorName(m.name);
                    for (String t : targets) if (cls(t) != null && !hasMethod(t, n, n.equals("<init>") ? null : m.desc.replaceFirst("^\\(L" + t + ";", "("), new HashSet<>())
                            && !hasMethod(t, n, m.desc, new HashSet<>()))
                        out.add("INVOKER " + t + "." + n + m.desc + "   <- " + c.name + "." + m.name);
                } else if (d.startsWith("Lorg/spongepowered/asm/mixin/injection/") || d.startsWith("Lcom/llamalad7/mixinextras/injector/")) {
                    Object meth = val(a, "method");
                    if (meth instanceof List<?> l) for (Object o : l) for (String t : targets) checkSelector(t, (String) o, c.name + "." + m.name);
                    for (Object at : atList(a)) {
                        Object tg = val((AnnotationNode) at, "target");
                        if (tg instanceof String s && !s.isEmpty()) checkTarget(s, c.name + "." + m.name);
                    }
                }
            }
        }
    }

    static List<Object> atList(AnnotationNode a) {
        List<Object> r = new ArrayList<>();
        for (String k : new String[]{"at", "slice"}) {
            Object v = val(a, k);
            if (v instanceof AnnotationNode an) r.add(an);
            if (v instanceof List<?> l) for (Object o : l) if (o instanceof AnnotationNode an) {
                if (an.desc.endsWith("Slice;")) { Object f = val(an, "from"), t = val(an, "to"); if (f instanceof AnnotationNode x) r.add(x); if (t instanceof AnnotationNode x) r.add(x); }
                else r.add(an);
            }
        }
        return r;
    }

    static String prefix(String n, AnnotationNode a) {
        Object p = val(a, "prefix");
        String pre = p instanceof String s ? s : "shadow$";
        return n.startsWith(pre) ? n.substring(pre.length()) : n;
    }

    static String accessorName(String m) {
        for (String p : new String[]{"get", "set", "is", "call", "invoke", "new", "create"})
            if (m.startsWith(p) && m.length() > p.length()) {
                String r = m.substring(p.length());
                if (p.equals("new") || p.equals("create")) return "<init>";
                return Character.toLowerCase(r.charAt(0)) + r.substring(1);
            }
        return m;
    }

    static void checkSelector(String target, String sel, String where) {
        if (cls(target) == null) return;
        String name = sel, desc = null;
        int p = sel.indexOf('(');
        if (p >= 0) { name = sel.substring(0, p); desc = sel.substring(p); }
        if (name.startsWith("L") && name.contains(";")) name = name.substring(name.indexOf(';') + 1);
        if (name.endsWith("*")) name = name.substring(0, name.length() - 1);
        ClassNode c = cls(target);
        for (MethodNode m : c.methods) if (m.name.equals(name) && (desc == null || m.desc.equals(desc))) return;
        out.add("INJECT-METHOD " + target + "." + sel + "   <- " + where);
    }

    static void checkTarget(String t, String where) {
        // Lowner;name(desc)ret  or  Lowner;name:desc
        if (!t.startsWith("L") || !t.contains(";")) return;
        String owner = t.substring(1, t.indexOf(';')), rest = t.substring(t.indexOf(';') + 1);
        if (rest.isEmpty()) { if (watched(owner) && cls(owner) == null) out.add("AT-CLASS " + owner + "   <- " + where); return; }
        int p = rest.indexOf('('), q = rest.indexOf(':');
        if (p >= 0) method("@At " + where, owner, rest.substring(0, p), rest.substring(p));
        else if (q >= 0) field("@At " + where, owner, rest.substring(0, q), rest.substring(q + 1));
    }

    public static void main(String[] a) throws Exception {
        for (int i = 2; i < a.length; i++) {
            Path p = Paths.get(a[i]);
            if (Files.isDirectory(p)) {
                try (var s = Files.walk(p)) { for (Path j : s.filter(x -> x.toString().endsWith(".jar")).toList()) try (InputStream in = Files.newInputStream(j)) { readJar(in, env, true); } }
            } else try (InputStream in = Files.newInputStream(p)) { readJar(in, env, true); }
        }
        // the client jar: own classes + its bundled libraries
        try (ZipFile z = new ZipFile(a[0])) {
            for (var e : Collections.list(z.entries())) {
                if (e.getName().endsWith(".class")) {
                    ClassNode cn = new ClassNode();
                    new ClassReader(z.getInputStream(e).readAllBytes()).accept(cn, ClassReader.SKIP_FRAMES);
                    own.put(cn.name, cn);
                } else if (e.getName().startsWith("META-INF/jars/") && e.getName().endsWith(".jar")) {
                    readJar(z.getInputStream(e), env, true);
                } else if (e.getName().endsWith(".accesswidener")) {
                    for (String line : new String(z.getInputStream(e).readAllBytes()).split("\n")) {
                        String[] w = line.trim().split("\\s+");
                        if (w.length < 3 || line.startsWith("#") || w[0].startsWith("accessWidener")) continue;
                        String kind = w[1];
                        if (kind.equals("class")) { if (cls(w[2]) == null) out.add("AW-CLASS " + w[2]); }
                        else if (kind.equals("method") && w.length >= 5) { if (!hasMethod(w[2], w[3], w[4], new HashSet<>())) out.add("AW-METHOD " + w[2] + "." + w[3] + w[4]); }
                        else if (kind.equals("field") && w.length >= 5) { if (!hasField(w[2], w[3], w[4], new HashSet<>())) out.add("AW-FIELD " + w[2] + "." + w[3] + ":" + w[4]); }
                    }
                }
            }
        }
        for (ClassNode c : own.values())
            for (AnnotationNode an : anns(c.visibleAnnotations, c.invisibleAnnotations))
                if (an.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) mixinClasses.add(c.name);
        for (ClassNode c : own.values()) { code(c); if (mixinClasses.contains(c.name)) mixin(c); }
        Files.write(Paths.get(a[1]), out);
        System.out.println(a[1] + ": " + out.stream().filter(s -> !s.startsWith("OVERRIDE-OK")).count() + " problems, " + own.size() + " classes, " + mixinClasses.size() + " mixins, env " + env.size());
    }
}
