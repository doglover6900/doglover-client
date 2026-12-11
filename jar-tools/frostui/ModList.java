// Lists every module in a built Frost Client jar as JSON lines: {"name","desc","cat","cls"} (used to build the website's
// module list). Reads BuiltinModuleProvider.createModules and each module constructor's super(...) call with ASM.
// Usage: java -cp asm.jar;asm-tree.jar;. ModList <frost-client.jar>
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public class ModList {
    static ZipFile jar;
    static final String MC = "net/spectre/client/module/ModuleCategory";

    static ClassNode cls(String name) throws Exception {
        ZipEntry e = jar.getEntry(name + ".class");
        if (e == null) return null;
        ClassNode cn = new ClassNode();
        new ClassReader(jar.getInputStream(e).readAllBytes()).accept(cn, 0);
        return cn;
    }

    static String json(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            if (ch == '"' || ch == '\\') b.append('\\').append(ch);
            else if (ch < 32) b.append(String.format("\\u%04x", (int) ch));
            else b.append(ch);
        }
        return b.append('"').toString();
    }

    public static void main(String[] a) throws Exception {
        jar = new ZipFile(a[0]);
        // category enum constant -> display name (first string after the constant's own name in <clinit>)
        Map<String, String> catName = new HashMap<>();
        ClassNode mc = cls(MC);
        for (MethodNode m : mc.methods) if (m.name.equals("<clinit>")) {
            String pending = null;
            for (AbstractInsnNode n : m.instructions) {
                if (n instanceof LdcInsnNode l && l.cst instanceof String s) {
                    if (pending == null) pending = s; else if (!catName.containsKey(pending)) { catName.put(pending, s); pending = null; }
                }
                if (n instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTSTATIC && f.owner.equals(MC)) pending = null;
            }
        }
        ClassNode bp = cls("net/spectre/client/module/BuiltinModuleProvider");
        List<String> mods = new ArrayList<>();
        for (MethodNode m : bp.methods) if (m.name.equals("createModules"))
            for (AbstractInsnNode n : m.instructions) if (n instanceof TypeInsnNode t && t.getOpcode() == Opcodes.NEW) mods.add(t.desc);
        for (String c : mods) {
            ClassNode cn = cls(c);
            String[] found = find(cn);
            if (found == null) { System.out.println("{\"cls\":" + json(c) + ",\"missing\":true}"); continue; }
            System.out.println("{\"name\":" + json(found[0]) + ",\"desc\":" + json(found[1]) + ",\"cat\":" + json(catName.getOrDefault(found[2], found[2])) + ",\"cls\":" + json(c) + "}");
        }
    }

    /** Finds name, description and category from the constructor's super(...) call, following pass-through superclasses. */
    static String[] find(ClassNode cn) throws Exception {
        while (cn != null) {
            for (MethodNode m : cn.methods) {
                if (!m.name.equals("<init>")) continue;
                List<String> strs = new ArrayList<>(); String cat = null;
                for (AbstractInsnNode n : m.instructions) {
                    if (n instanceof LdcInsnNode l && l.cst instanceof String s) strs.add(s);
                    if (n instanceof FieldInsnNode f && f.getOpcode() == Opcodes.GETSTATIC && f.owner.equals(MC)) cat = f.name;
                    if (n instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESPECIAL && mi.name.equals("<init>") && mi.owner.equals(cn.superName)) {
                        Type[] args = Type.getArgumentTypes(mi.desc);
                        int ns = 0; for (Type t : args) if (t.getDescriptor().equals("Ljava/lang/String;")) ns++;
                        if (cat != null && strs.size() >= ns && ns >= 2) {
                            List<String> last = strs.subList(strs.size() - ns, strs.size());
                            String name = last.get(1), desc = ns >= 3 ? last.get(2) : "";
                            return new String[]{name, desc, cat};
                        }
                        break;
                    }
                }
            }
            cn = cn.superName == null ? null : cls(cn.superName);
        }
        return null;
    }
}
