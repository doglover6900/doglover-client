// Checks that every mixin injector's @At(INVOKE/FIELD/NEW/...) target actually occurs inside the
// target method(s) in the given Minecraft jar, and (with the old Minecraft jar) that no injected
// method changed its parameters. Usage: java AtCheck <client.jar> <minecraft.jar> [<old minecraft.jar>]
// Prints one line per injector that would find nothing (these crash at launch when require > 0).
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class AtCheck {
    static Map<String, ClassNode> mc = new HashMap<>();

    static ClassNode load(ZipFile z, String name) throws Exception {
        ZipEntry e = z.getEntry(name + ".class");
        if (e == null) return null;
        ClassNode c = new ClassNode();
        new ClassReader(z.getInputStream(e).readAllBytes()).accept(c, 0);
        return c;
    }

    @SuppressWarnings("unchecked")
    static Object val(AnnotationNode a, String key) {
        if (a == null || a.values == null) return null;
        for (int i = 0; i < a.values.size(); i += 2) if (a.values.get(i).equals(key)) return a.values.get(i + 1);
        return null;
    }

    static List<?> list(Object o) { return o == null ? List.of() : o instanceof List<?> l ? l : List.of(o); }

    static boolean matchesMember(String target, String owner, String name, String desc) {
        // target like Lowner;name(desc)ret or Lowner;name:desc or name(desc) or name
        String t = target;
        String tOwner = null;
        if (t.startsWith("L") && t.contains(";")) { tOwner = t.substring(1, t.indexOf(';')); t = t.substring(t.indexOf(';') + 1); }
        if (tOwner != null && !tOwner.equals(owner)) return false;
        String tName = t, tDesc = null;
        int p = t.indexOf('('), c = t.indexOf(':');
        if (p >= 0) { tName = t.substring(0, p); tDesc = t.substring(p); }
        else if (c >= 0) { tName = t.substring(0, c); tDesc = t.substring(c + 1); }
        if (!tName.equals(name)) return false;
        return tDesc == null || tDesc.equals(desc);
    }

    public static void main(String[] a) throws Exception {
        int bad = 0, checked = 0;
        Map<String, ClassNode> oldClasses = new HashMap<>();
        try (ZipFile client = new ZipFile(a[0]); ZipFile game = new ZipFile(a[1]); ZipFile old = a.length > 2 ? new ZipFile(a[2]) : null) {
            for (ZipEntry e : Collections.list(client.entries())) {
                if (!e.getName().endsWith(".class") || !e.getName().contains("/mixin/")) continue;
                ClassNode m = new ClassNode();
                new ClassReader(client.getInputStream(e).readAllBytes()).accept(m, 0);
                List<String> targets = new ArrayList<>();
                for (AnnotationNode an : Optional.ofNullable(m.invisibleAnnotations).orElse(List.of()))
                    if (an.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) {
                        for (Object o : list(val(an, "value"))) targets.add(((Type) o).getInternalName());
                        for (Object o : list(val(an, "targets"))) targets.add(((String) o).replace('.', '/'));
                    }
                if (targets.isEmpty()) continue;
                for (MethodNode h : m.methods) {
                    List<AnnotationNode> anns = new ArrayList<>();
                    if (h.visibleAnnotations != null) anns.addAll(h.visibleAnnotations);
                    if (h.invisibleAnnotations != null) anns.addAll(h.invisibleAnnotations);
                    for (AnnotationNode inj : anns) {
                        if (!inj.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") && !inj.desc.startsWith("Lcom/llamalad7/mixinextras/injector/")) continue;
                        List<?> methods = list(val(inj, "method"));
                        if (old != null) for (Object mo : methods) {
                            String sel = (String) mo;
                            String selName = sel.contains("(") ? sel.substring(0, sel.indexOf('(')) : sel;
                            String selDesc = sel.contains("(") ? sel.substring(sel.indexOf('(')) : null;
                            for (String tc : targets) {
                                ClassNode o = oldClasses.computeIfAbsent(tc, k -> { try { return load(old, k); } catch (Exception ex) { return null; } });
                                ClassNode n = mc.computeIfAbsent(tc, k -> { try { return load(game, k); } catch (Exception ex) { return null; } });
                                if (o == null || n == null) continue;
                                Set<String> od = new TreeSet<>(), nd = new TreeSet<>();
                                for (MethodNode x : o.methods) if (x.name.equals(selName) && (selDesc == null || selDesc.equals(x.desc))) od.add(x.desc);
                                for (MethodNode x : n.methods) if (x.name.equals(selName)) nd.add(x.desc);
                                if (!od.isEmpty() && !nd.containsAll(od)) {
                                    bad++;
                                    System.out.println("CHANGED " + m.name + "." + h.name + h.desc + "  @" + inj.desc.substring(inj.desc.lastIndexOf('/') + 1, inj.desc.length() - 1)
                                            + " sel=\"" + sel + "\"  " + tc + "." + selName + "  was " + od + "  now " + nd);
                                }
                            }
                        }
                        List<Object> ats = new ArrayList<>(list(val(inj, "at")));
                        if (methods.isEmpty() || ats.isEmpty()) continue;
                        Object req = val(inj, "require");
                        for (Object atO : ats) {
                            AnnotationNode at = (AnnotationNode) atO;
                            String kind = (String) val(at, "value");
                            String target = (String) val(at, "target");
                            if (target == null || kind == null) continue;
                            if (!Set.of("INVOKE", "INVOKE_ASSIGN", "FIELD", "NEW", "INVOKE_STRING").contains(kind)) continue;
                            checked++;
                            boolean found = false;
                            String where = "";
                            for (String tc : targets) {
                                ClassNode c = mc.computeIfAbsent(tc, k -> { try { return load(game, k); } catch (Exception ex) { return null; } });
                                if (c == null) continue;
                                for (Object mo : methods) {
                                    String sel = (String) mo;
                                    for (MethodNode tm : c.methods) {
                                        String selName = sel.contains("(") ? sel.substring(0, sel.indexOf('(')) : sel;
                                        String selDesc = sel.contains("(") ? sel.substring(sel.indexOf('(')) : null;
                                        if (!tm.name.equals(selName) || (selDesc != null && !selDesc.equals(tm.desc))) continue;
                                        where = c.name + "." + tm.name;
                                        for (AbstractInsnNode in : tm.instructions) {
                                            if (in instanceof MethodInsnNode mi && (kind.startsWith("INVOKE")) && matchesMember(target, mi.owner, mi.name, mi.desc)) found = true;
                                            if (in instanceof FieldInsnNode fi && kind.equals("FIELD") && matchesMember(target, fi.owner, fi.name, fi.desc)) found = true;
                                            if (in instanceof TypeInsnNode ti && kind.equals("NEW") && (target.equals(ti.desc) || target.equals("L" + ti.desc + ";") || target.startsWith("(") )) found = true;
                                            if (in instanceof LdcInsnNode && kind.equals("INVOKE_STRING")) found = true;
                                        }
                                    }
                                }
                            }
                            if (!found) {
                                bad++;
                                System.out.println("NOT FOUND " + m.name + "." + h.name + "  @At(" + kind + ") " + target + "  in " + (where.isEmpty() ? targets + " " + methods : where) + (req != null ? "  require=" + req : ""));
                            }
                        }
                    }
                }
            }
        }
        System.out.println(checked + " @At targets checked, " + bad + " not found");
    }
}
