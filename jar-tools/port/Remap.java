// Rewrites a client jar for a newer Minecraft: renames classes/methods/fields per a mapping file
// (also inside mixin annotation strings), and drops mixins listed as "DROPMIXIN <class>" from the
// mixin configs. Usage: java Remap <in.jar> <out.jar> <mapping.txt>
// Mapping lines:  CLASS old/Name new/Name
//                 METHOD owner name desc newName
//                 FIELD owner name newName
//                 DROPMIXIN com/example/client/mixin/Foo
//                 STR "old text" "new text"     (replaced in fabric.mod.json and mixin json files)
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

public class Remap {
    static final Map<String, String> map = new HashMap<>();
    static final Map<String, String> classes = new HashMap<>();
    static final Set<String> drop = new HashSet<>();
    static final List<String[]> strs = new ArrayList<>();

    static String mapDescStrings(String s) {
        // class names inside descriptors ("Lfoo/Bar;"), plain internal names and dotted names
        Matcher m = Pattern.compile("L([A-Za-z0-9_/$]+);").matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement("L" + classes.getOrDefault(m.group(1), m.group(1)) + ";"));
        m.appendTail(sb);
        String r = sb.toString();
        if (classes.containsKey(r)) r = classes.get(r);
        String dotted = r.replace('.', '/');
        if (r.contains(".") && classes.containsKey(dotted)) r = classes.get(dotted).replace('/', '.');
        // member renames inside @At targets: Lowner;name(desc) / Lowner;name:desc
        Matcher t = Pattern.compile("^L([A-Za-z0-9_/$]+);([A-Za-z0-9_$<>]+)(\\(.*|:.*)$").matcher(r);
        if (t.matches()) {
            String owner = t.group(1), name = t.group(2), rest = t.group(3);
            String nn = rest.startsWith("(") ? map.get(owner + "." + name + rest) : map.get(owner + "." + name);
            if (nn != null) r = "L" + owner + ";" + nn + rest;
        }
        return r;
    }

    static Object fixValue(Object v) {
        if (v instanceof String s) return mapDescStrings(s);
        if (v instanceof AnnotationNode a) { fixAnn(a); return a; }
        if (v instanceof List<?> l) { List<Object> r = new ArrayList<>(); for (Object o : l) r.add(fixValue(o)); return r; }
        return v;
    }

    static void fixAnn(AnnotationNode a) {
        if (a.values == null) return;
        for (int i = 1; i < a.values.size(); i += 2) a.values.set(i, fixValue(a.values.get(i)));
    }

    static void fixAnns(List<AnnotationNode> l) { if (l != null) for (AnnotationNode a : l) fixAnn(a); }

    public static void main(String[] a) throws Exception {
        for (String line : Files.readAllLines(Paths.get(a[2]))) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] w = line.split("\\s+");
            switch (w[0]) {
                case "CLASS" -> { map.put(w[1], w[2]); classes.put(w[1], w[2]); }
                case "METHOD" -> map.put(w[1] + "." + w[2] + w[3], w[4]);
                case "FIELD" -> map.put(w[1] + "." + w[2], w[3]);
                case "DROPMIXIN" -> drop.add(w[1]);
                case "STR" -> { Matcher m = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"\\s+\"((?:\\\\.|[^\"\\\\])*)\"").matcher(line); if (m.find()) strs.add(new String[]{m.group(1).replace("\\\"", "\""), m.group(2).replace("\\\"", "\"")}); else throw new IllegalArgumentException(line); }
                default -> throw new IllegalArgumentException(line);
            }
        }
        SimpleRemapper rm = new SimpleRemapper(Opcodes.ASM9, map);
        int n = 0;
        try (ZipFile in = new ZipFile(a[0]); ZipOutputStream out = new ZipOutputStream(new FileOutputStream(a[1]))) {
            for (ZipEntry e : Collections.list(in.entries())) {
                byte[] b = in.getInputStream(e).readAllBytes();
                String name = e.getName();
                if (name.endsWith(".class") && !name.startsWith("META-INF/")) {
                    String cn = name.substring(0, name.length() - 6);
                    if (drop.contains(cn)) continue;
                    ClassReader cr = new ClassReader(b);
                    ClassNode node = new ClassNode();
                    cr.accept(new ClassRemapper(node, rm), 0);
                    fixAnns(node.visibleAnnotations); fixAnns(node.invisibleAnnotations);
                    for (MethodNode m : node.methods) { fixAnns(m.visibleAnnotations); fixAnns(m.invisibleAnnotations); }
                    for (FieldNode f : node.fields) { fixAnns(f.visibleAnnotations); fixAnns(f.invisibleAnnotations); }
                    ClassWriter cw = new ClassWriter(0);
                    node.accept(cw);
                    b = cw.toByteArray();
                    name = node.name + ".class";
                    n++;
                } else if (name.endsWith(".json") && !name.contains("/")) {
                    String s = new String(b, StandardCharsets.UTF_8);
                    for (String d : drop) {
                        String simple = d.substring(d.lastIndexOf('/') + 1);
                        s = s.replaceAll("\\s*\"" + Pattern.quote(simple) + "\",?", "");
                    }
                    s = s.replaceAll(",(\\s*\\])", "$1");
                    for (String[] r : strs) s = s.replace(r[0], r[1]);
                    b = s.getBytes(StandardCharsets.UTF_8);
                } else if (name.endsWith(".accesswidener")) {
                    String s = new String(b, StandardCharsets.UTF_8);
                    for (var c : classes.entrySet()) s = s.replace(c.getKey() + " ", c.getValue() + " ").replace("L" + c.getKey() + ";", "L" + c.getValue() + ";");
                    b = s.getBytes(StandardCharsets.UTF_8);
                }
                ZipEntry ne = new ZipEntry(name);
                ne.setTime(e.getTime());
                out.putNextEntry(ne);
                out.write(b);
                out.closeEntry();
            }
        }
        System.out.println("remapped " + n + " classes, dropped " + drop.size() + " mixins -> " + a[1]);
    }
}
