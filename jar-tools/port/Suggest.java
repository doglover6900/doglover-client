// For each missing member in a RefCheck report, prints what the same class has in the new
// Minecraft with a similar name, so renames and signature changes can be mapped by hand.
// Usage: java Suggest <check.txt> <new mc jar>
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class Suggest {
    public static void main(String[] a) throws Exception {
        Map<String, ClassNode> mc = new HashMap<>();
        try (ZipFile z = new ZipFile(a[1])) {
            for (var e : Collections.list(z.entries())) if (e.getName().endsWith(".class")) {
                ClassNode cn = new ClassNode();
                new ClassReader(z.getInputStream(e).readAllBytes()).accept(cn, ClassReader.SKIP_CODE);
                mc.put(cn.name, cn);
            }
        }
        Set<String> done = new HashSet<>();
        for (String line : Files.readAllLines(Paths.get(a[0]))) {
            String[] w = line.split("\\s+");
            if (!(w[0].equals("METHOD") || w[0].equals("FIELD") || w[0].startsWith("INJECT") || w[0].startsWith("SHADOW") || w[0].equals("ACCESSOR"))) continue;
            String ref = w[1];
            if (!done.add(ref)) continue;
            int dot = ref.lastIndexOf('.', ref.indexOf('(') < 0 ? (ref.indexOf(':') < 0 ? ref.length() : ref.indexOf(':')) : ref.indexOf('('));
            String owner = ref.substring(0, dot), rest = ref.substring(dot + 1);
            String name = rest.split("[(:]")[0];
            String stem = name.replaceFirst("^(get|is|set)", "").toLowerCase();
            if (stem.isEmpty() || stem.equals("<init>")) stem = name.toLowerCase();
            System.out.println("== " + ref);
            for (String o = owner; o != null; ) {
                ClassNode c = mc.get(o);
                if (c == null) { System.out.println("   (class not in jar: " + o + ")"); break; }
                for (MethodNode m : c.methods) if (m.name.toLowerCase().contains(stem) || (name.equals("<init>") && m.name.equals("<init>")))
                    System.out.println("   M " + (o.equals(owner) ? "" : o + ".") + m.name + m.desc);
                for (FieldNode f : c.fields) if (f.name.toLowerCase().contains(stem))
                    System.out.println("   F " + (o.equals(owner) ? "" : o + ".") + f.name + ":" + f.desc);
                o = c.superName != null && c.superName.startsWith("net/minecraft") || c.superName != null && c.superName.startsWith("com/mojang") ? c.superName : null;
            }
        }
    }
}
