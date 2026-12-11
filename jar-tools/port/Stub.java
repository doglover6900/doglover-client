// Turns methods that cannot work on the newer Minecraft into harmless no-ops (return 0 / false /
// null / nothing), so the rest of the client still loads. Also applies small bytecode edits.
// Usage: java Stub <in.jar> <out.jar> <stubs.txt>
// Lines:  STUB owner name desc          (desc may be * for every overload)
//         STUBCLASS owner               (every non-constructor, non-static-init method)
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class Stub {
    public static void main(String[] a) throws Exception {
        Map<String, Set<String>> stubs = new HashMap<>();
        Set<String> whole = new HashSet<>();
        if (Files.exists(Paths.get(a[2])))
            for (String line : Files.readAllLines(Paths.get(a[2]))) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] w = line.split("\\s+");
                if (w[0].equals("STUB")) stubs.computeIfAbsent(w[1], k -> new HashSet<>()).add(w[2] + w[3]);
                else if (w[0].equals("STUBCLASS")) whole.add(w[1]);
                else throw new IllegalArgumentException(line);
            }
        int n = 0;
        Set<String> seen = new HashSet<>();
        try (ZipFile in = new ZipFile(a[0]); ZipOutputStream out = new ZipOutputStream(new FileOutputStream(a[1]))) {
            for (ZipEntry e : Collections.list(in.entries())) {
                byte[] b = in.getInputStream(e).readAllBytes();
                String name = e.getName();
                String cn = name.endsWith(".class") ? name.substring(0, name.length() - 6) : null;
                if (cn != null && (stubs.containsKey(cn) || whole.contains(cn))) {
                    ClassNode node = new ClassNode();
                    new ClassReader(b).accept(node, 0);
                    Set<String> want = stubs.getOrDefault(cn, Set.of());
                    for (MethodNode m : node.methods) {
                        if ((m.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
                        boolean hit = want.contains(m.name + m.desc) || want.contains(m.name + "*")
                                || (whole.contains(cn) && !m.name.startsWith("<"));
                        if (!hit) continue;
                        empty(m);
                        seen.add(cn + "." + m.name + m.desc);
                        n++;
                    }
                    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    node.accept(cw);
                    b = cw.toByteArray();
                }
                ZipEntry ne = new ZipEntry(name);
                ne.setTime(e.getTime());
                out.putNextEntry(ne);
                out.write(b);
                out.closeEntry();
            }
        }
        for (var s : stubs.entrySet()) for (String m : s.getValue())
            if (!m.endsWith("*") && !seen.contains(s.getKey() + "." + m)) System.out.println("WARNING: stub target not found " + s.getKey() + "." + m);
        System.out.println("stubbed " + n + " methods -> " + a[1]);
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
}
