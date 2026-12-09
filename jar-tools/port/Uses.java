// Lists every distinct reference (owner.name desc) from the client's own classes to owners
// matching a regex, with how many call sites and in which classes. Usage: java Uses <jar> <regex>
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

public class Uses {
    public static void main(String[] a) throws Exception {
        Pattern p = Pattern.compile(a[1]);
        TreeMap<String, TreeSet<String>> hits = new TreeMap<>();
        try (ZipFile z = new ZipFile(a[0])) {
            for (var e : Collections.list(z.entries())) {
                String n = e.getName();
                if (!n.endsWith(".class") || !(n.startsWith("net/spectre/") || n.startsWith("com/example/"))) continue;
                ClassNode c = new ClassNode();
                new ClassReader(z.getInputStream(e).readAllBytes()).accept(c, 0);
                if (c.superName != null && p.matcher(c.superName).find()) hits.computeIfAbsent("EXTENDS " + c.superName, k -> new TreeSet<>()).add(c.name);
                for (String i : c.interfaces) if (p.matcher(i).find()) hits.computeIfAbsent("IMPLEMENTS " + i, k -> new TreeSet<>()).add(c.name);
                for (FieldNode f : c.fields) if (p.matcher(f.desc).find()) hits.computeIfAbsent("FIELDTYPE " + f.desc, k -> new TreeSet<>()).add(c.name + "." + f.name);
                for (MethodNode m : c.methods) {
                    if (p.matcher(m.desc).find()) hits.computeIfAbsent("SIGNATURE " + m.name + m.desc, k -> new TreeSet<>()).add(c.name);
                    for (AbstractInsnNode in : m.instructions) {
                        String key = null;
                        if (in instanceof MethodInsnNode mi && p.matcher(mi.owner).find()) key = "CALL " + mi.owner + "." + mi.name + mi.desc;
                        else if (in instanceof FieldInsnNode fi && p.matcher(fi.owner).find()) key = "FIELD " + fi.owner + "." + fi.name + ":" + fi.desc;
                        else if (in instanceof TypeInsnNode ti && p.matcher(ti.desc).find()) key = "TYPE " + ti.desc;
                        else if (in instanceof InvokeDynamicInsnNode di) {
                            for (Object o : di.bsmArgs) if (o instanceof Handle h && p.matcher(h.getOwner()).find()) key = "HANDLE " + h.getOwner() + "." + h.getName() + h.getDesc();
                            if (key == null && p.matcher(di.desc).find()) key = "INDY " + di.name + di.desc;
                        }
                        if (key != null) hits.computeIfAbsent(key, k -> new TreeSet<>()).add(c.name.replaceFirst("^net/spectre/client/", "").replaceFirst("^com/example/client/", "") + "." + m.name);
                    }
                }
            }
        }
        for (var h : hits.entrySet()) System.out.println(h.getKey() + "   [" + h.getValue().size() + "] " + String.join(", ", h.getValue().stream().limit(6).toList()) + (h.getValue().size() > 6 ? ", ..." : ""));
    }
}
