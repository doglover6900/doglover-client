// Rewrites three methods of the original Spectre classes with ASM so the dog art is drawn.
// Usage: java -cp asm.jar;asm-tree.jar;. Patch <extracted-original-jar-dir> <outdir>
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;

public class Patch {
    static final String DECOR = "net/spectre/client/gui/DogDecor";
    static final String DL = "Limgui/ImDrawList;";

    static ClassNode read(Path p) throws Exception {
        ClassNode cn = new ClassNode();
        new ClassReader(Files.readAllBytes(p)).accept(cn, 0);
        return cn;
    }

    static void write(ClassNode cn, Path out) throws Exception {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        Files.createDirectories(out.getParent());
        Files.write(out, cw.toByteArray());
    }

    static MethodNode method(ClassNode cn, String name, String desc) {
        for (MethodNode m : cn.methods) if (m.name.equals(name) && m.desc.equals(desc)) return m;
        throw new IllegalStateException("missing " + cn.name + "." + name + desc);
    }

    static void replaceBody(MethodNode m, int floats, String target, String targetDesc) {
        InsnList l = new InsnList();
        l.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int i = 1; i <= floats; i++) l.add(new VarInsnNode(Opcodes.FLOAD, i));
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, target, targetDesc, false));
        l.add(new InsnNode(Opcodes.RETURN));
        m.instructions = l;
        m.tryCatchBlocks.clear();
        if (m.localVariables != null) m.localVariables.clear();
        m.visibleLocalVariableAnnotations = null; m.invisibleLocalVariableAnnotations = null;
    }

    public static void main(String[] a) throws Exception {
        Path in = Paths.get(a[0]), out = Paths.get(a[1]);

        String wm = "net/spectre/client/gui/WorkspaceMascot.class";
        ClassNode m = read(in.resolve(wm));
        replaceBody(method(m, "drawRig", "(" + DL + "FFFFLnet/spectre/client/gui/GhostRig;Ljava/lang/String;)V"),
                4, "mascot", "(" + DL + "FFFF)V");
        replaceBody(method(m, "drawSplash", "(" + DL + "FFFFF)V"), 5, "splash", "(" + DL + "FFFFF)V");
        write(m, out.resolve(wm));

        String cg = "net/spectre/client/gui/ClickGuiRenderer.class";
        ClassNode c = read(in.resolve(cg));
        MethodNode frame = method(c, "renderWorkspaceFrame", "(FF)V");
        AbstractInsnNode hit = null;
        for (AbstractInsnNode n : frame.instructions) {
            if (n instanceof MethodInsnNode mi && mi.owner.equals("imgui/ImDrawList") && mi.name.equals("addRectFilled")) { hit = n; break; }
        }
        if (hit == null) throw new IllegalStateException("addRectFilled not found");
        InsnList l = new InsnList();
        l.add(new VarInsnNode(Opcodes.ALOAD, 4));
        for (String f : new String[]{"workspaceX", "workspaceY", "workspaceW", "workspaceH"}) {
            l.add(new VarInsnNode(Opcodes.ALOAD, 0));
            l.add(new FieldInsnNode(Opcodes.GETFIELD, "net/spectre/client/gui/ClickGuiRenderer", f, "F"));
        }
        l.add(new VarInsnNode(Opcodes.FLOAD, 1));
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, "workspace", "(" + DL + "FFFFF)V", false));
        frame.instructions.insert(hit, l);
        write(c, out.resolve(cg));

        // Paw prints on every themed surface: call DogDecor.paws(dl, x, y, w, h, alpha) first in
        // SurfaceBackground.draw(dl, surface, x, y, w, h, rounding, alpha).
        String sb = "net/spectre/client/gui/SurfaceBackground.class";
        ClassNode s = read(in.resolve(sb));
        MethodNode draw = method(s, "draw", "(" + DL + "Lnet/spectre/client/config/Surface;FFFFFF)V");
        InsnList p = new InsnList();
        p.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int i : new int[]{2, 3, 4, 5, 7}) p.add(new VarInsnNode(Opcodes.FLOAD, i));
        p.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, "paws", "(" + DL + "FFFFF)V", false));
        draw.instructions.insert(p);
        write(s, out.resolve(sb));
        // Main menu: keep the backdrop, then draw floating paw prints.
        String ds = "net/spectre/client/gui/mainmenu/DuskScene.class";
        ClassNode dn = read(in.resolve(ds));
        MethodNode scene = method(dn, "draw", "(" + DL + "FFFFFFFFFF)V");
        InsnList q = new InsnList();
        q.add(new VarInsnNode(Opcodes.ALOAD, 0)); q.add(new VarInsnNode(Opcodes.FLOAD, 1)); q.add(new VarInsnNode(Opcodes.FLOAD, 2));
        q.add(new VarInsnNode(Opcodes.FLOAD, 4)); q.add(new InsnNode(Opcodes.FCONST_1));
        q.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/gui/SpectreBrand", "backdrop", "(" + DL + "FFFF)V", false));
        q.add(new VarInsnNode(Opcodes.ALOAD, 0)); q.add(new VarInsnNode(Opcodes.FLOAD, 1)); q.add(new VarInsnNode(Opcodes.FLOAD, 2));
        q.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, "menu", "(" + DL + "FF)V", false));
        q.add(new InsnNode(Opcodes.RETURN));
        scene.instructions = q; scene.tryCatchBlocks.clear();
        if (scene.localVariables != null) scene.localVariables.clear();
        write(dn, out.resolve(ds));

        // HUD cards: after the border in HudChrome.card(dl, surface, x, y, w, h, rounding, alpha, ...), add the dog trim.
        String hc = "net/spectre/client/gui/HudChrome.class";
        ClassNode hn = read(in.resolve(hc));
        MethodNode card = method(hn, "card", "(" + DL + "Lnet/spectre/client/config/Surface;FFFFFFZF)V");
        AbstractInsnNode border = null;
        for (AbstractInsnNode n : card.instructions)
            if (n instanceof MethodInsnNode mi && mi.owner.equals("imgui/ImDrawList") && mi.name.equals("addRect")) border = n;
        if (border == null) throw new IllegalStateException("HudChrome.card addRect not found");
        InsnList r = new InsnList();
        r.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int i : new int[]{2, 3, 4, 5, 6, 7}) r.add(new VarInsnNode(Opcodes.FLOAD, i));
        r.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, "hudCard", "(" + DL + "FFFFFF)V", false));
        card.instructions.insert(border, r);
        write(hn, out.resolve(hc));

        // Module list: grow the array in BuiltinModuleProvider.createModules and add the Doglover modules at the end.
        String bp = "net/spectre/client/module/BuiltinModuleProvider.class";
        ClassNode bn = read(in.resolve(bp));
        MethodNode create = method(bn, "createModules", "()Ljava/util/List;");
        IntInsnNode size = null; AbstractInsnNode listOf = null;
        for (AbstractInsnNode n : create.instructions) {
            if (size == null && n instanceof IntInsnNode ii && n.getNext() instanceof TypeInsnNode t && t.getOpcode() == Opcodes.ANEWARRAY) size = ii;
            if (n instanceof MethodInsnNode mi && mi.owner.equals("java/util/List") && mi.name.equals("of")) listOf = n;
        }
        if (size == null || listOf == null) throw new IllegalStateException("createModules layout changed");
        int count = size.operand;
        String[] added = {"net/spectre/client/module/impl/render/DogPackModule", "net/spectre/client/module/impl/render/PawTrailModule"};
        size.operand = count + added.length;
        InsnList d = new InsnList();
        for (int i = 0; i < added.length; i++) {
            d.add(new InsnNode(Opcodes.DUP)); d.add(new IntInsnNode(Opcodes.SIPUSH, count + i));
            d.add(new TypeInsnNode(Opcodes.NEW, added[i])); d.add(new InsnNode(Opcodes.DUP));
            d.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, added[i], "<init>", "()V", false));
            d.add(new InsnNode(Opcodes.AASTORE));
        }
        create.instructions.insertBefore(listOf, d);
        write(bn, out.resolve(bp));

        // Sus Chunk Finder: Doglover's Dark Bark and Highlight Chunks options (net/spectre/client/module/DogSusChunk).
        // init(this) at the end of the constructor adds the settings; tick(this, visible) and render(this, visible, event)
        // run first in onTick and onRender3D. "visible" is the module's map of flagged chunks.
        String sc = "net/spectre/client/module/impl/render/SusChunkFinderModule";
        String hook = "net/spectre/client/module/DogSusChunk", cm = "Lnet/spectre/client/module/ClientModule;";
        String vis = "Lit/unimi/dsi/fastutil/longs/Long2IntOpenHashMap;";
        ClassNode sn = read(in.resolve(sc + ".class"));
        boolean hasVisible = false;
        for (FieldNode f : sn.fields) if (f.name.equals("visible") && f.desc.equals(vis)) hasVisible = true;
        if (!hasVisible) throw new IllegalStateException("SusChunkFinderModule.visible changed");
        MethodNode ctor = method(sn, "<init>", "()V");
        int returns = 0;
        for (AbstractInsnNode n : ctor.instructions.toArray()) {
            if (n.getOpcode() != Opcodes.RETURN) continue;
            InsnList i = new InsnList();
            i.add(new VarInsnNode(Opcodes.ALOAD, 0));
            i.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook, "init", "(" + cm + ")V", false));
            ctor.instructions.insertBefore(n, i);
            returns++;
        }
        if (returns == 0) throw new IllegalStateException("SusChunkFinderModule.<init> has no return");
        MethodNode tick = method(sn, "onTick", "(Lnet/spectre/client/event/impl/TickEvent;)V");
        InsnList t = new InsnList();
        t.add(new VarInsnNode(Opcodes.ALOAD, 0)); t.add(new VarInsnNode(Opcodes.ALOAD, 0));
        t.add(new FieldInsnNode(Opcodes.GETFIELD, sc, "visible", vis));
        t.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook, "tick", "(" + cm + vis + ")V", false));
        tick.instructions.insert(t);
        MethodNode r3 = method(sn, "onRender3D", "(Lnet/spectre/client/event/impl/Render3DEvent;)V");
        InsnList u = new InsnList();
        u.add(new VarInsnNode(Opcodes.ALOAD, 0)); u.add(new VarInsnNode(Opcodes.ALOAD, 0));
        u.add(new FieldInsnNode(Opcodes.GETFIELD, sc, "visible", vis)); u.add(new VarInsnNode(Opcodes.ALOAD, 1));
        u.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook, "render", "(" + cm + vis + "Lnet/spectre/client/event/impl/Render3DEvent;)V", false));
        r3.instructions.insert(u);
        write(sn, out.resolve(sc + ".class"));
        System.out.println("patched WorkspaceMascot.drawRig/drawSplash, ClickGuiRenderer.renderWorkspaceFrame, SurfaceBackground.draw, DuskScene.draw, HudChrome.card, SusChunkFinderModule (bark + chunk highlight), BuiltinModuleProvider.createModules (" + count + " -> " + (count + added.length) + " modules)");
    }
}
