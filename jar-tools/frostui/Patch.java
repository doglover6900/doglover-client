// Rewrites three methods of the original Spectre classes with ASM so the Frost art is drawn.
// Usage: java -cp asm.jar;asm-tree.jar;. Patch <extracted-original-jar-dir> <outdir>
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;

public class Patch {
    static final String DECOR = "net/spectre/client/gui/FrostDecor";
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
        // Frost's own module menu (FrostGui): open up ClickGuiRenderer's members so FrostGui can reuse the setting rows,
        // then send the workspace frame and the Modules page to FrostGui.frame / FrostGui.modules.
        String CGR = "net/spectre/client/gui/ClickGuiRenderer", GUI = "net/spectre/client/gui/FrostGui";
        int PRIV = Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED;
        for (FieldNode f : c.fields) f.access = (f.access & ~PRIV) | Opcodes.ACC_PUBLIC;
        for (MethodNode mm : c.methods) if (!mm.name.startsWith("lambda$") && !mm.name.startsWith("<")) mm.access = (mm.access & ~PRIV) | Opcodes.ACC_PUBLIC;
        MethodNode frame = method(c, "renderWorkspaceFrame", "(FF)V");
        InsnList l = new InsnList();
        l.add(new VarInsnNode(Opcodes.ALOAD, 0)); l.add(new VarInsnNode(Opcodes.FLOAD, 1)); l.add(new VarInsnNode(Opcodes.FLOAD, 2));
        l.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUI, "frame", "(L" + CGR + ";FF)V", false));
        l.add(new InsnNode(Opcodes.RETURN));
        frame.instructions = l; frame.tryCatchBlocks.clear(); if (frame.localVariables != null) frame.localVariables.clear();
        MethodNode work = method(c, "renderProfessionalWorkspace", "(FFF)V");
        InsnList w2 = new InsnList();
        w2.add(new VarInsnNode(Opcodes.ALOAD, 0)); for (int i = 1; i <= 3; i++) w2.add(new VarInsnNode(Opcodes.FLOAD, i));
        w2.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUI, "modules", "(L" + CGR + ";FFF)V", false));
        w2.add(new InsnNode(Opcodes.RETURN));
        work.instructions = w2; work.tryCatchBlocks.clear(); if (work.localVariables != null) work.localVariables.clear();
        for (InnerClassNode ic : c.innerClasses) if (ic.name.startsWith(CGR + "$")) ic.access = (ic.access & ~PRIV) | Opcodes.ACC_PUBLIC;
        write(c, out.resolve(cg));
        String tabCls = CGR + "$Tab.class";
        ClassNode tabN = read(in.resolve(tabCls));
        tabN.access |= Opcodes.ACC_PUBLIC;
        for (InnerClassNode ic : tabN.innerClasses) if (ic.name.startsWith(CGR + "$")) ic.access = (ic.access & ~PRIV) | Opcodes.ACC_PUBLIC;
        write(tabN, out.resolve(tabCls));

        // Snowflakes on every themed surface: call FrostDecor.flakes(dl, x, y, w, h, alpha) first in
        // SurfaceBackground.draw(dl, surface, x, y, w, h, rounding, alpha).
        String sb = "net/spectre/client/gui/SurfaceBackground.class";
        ClassNode s = read(in.resolve(sb));
        MethodNode draw = method(s, "draw", "(" + DL + "Lnet/spectre/client/config/Surface;FFFFFF)V");
        InsnList p = new InsnList();
        p.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int i : new int[]{2, 3, 4, 5, 7}) p.add(new VarInsnNode(Opcodes.FLOAD, i));
        p.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, "flakes", "(" + DL + "FFFFF)V", false));
        draw.instructions.insert(p);
        write(s, out.resolve(sb));
        // Title screen and Accounts panel look (FrostMenu): DuskMenu.render and DuskWidgets' drawing helpers call FrostMenu.
        String FM = "net/spectre/client/gui/mainmenu/FrostMenu";
        String dmCls = "net/spectre/client/gui/mainmenu/DuskMenu.class";
        ClassNode dmN = read(in.resolve(dmCls));
        MethodNode dmR = method(dmN, "render", "(Lnet/spectre/client/gui/mainmenu/MenuContext;)V");
        InsnList dmL = new InsnList();
        dmL.add(new VarInsnNode(Opcodes.ALOAD, 0));
        dmL.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FM, "render", dmR.desc, false));
        dmL.add(new InsnNode(Opcodes.RETURN));
        dmR.instructions = dmL; dmR.tryCatchBlocks.clear(); if (dmR.localVariables != null) dmR.localVariables.clear();
        write(dmN, out.resolve(dmCls));
        String dwCls = "net/spectre/client/gui/mainmenu/DuskWidgets.class";
        ClassNode dwN = read(in.resolve(dwCls));
        int swapped = 0;
        for (MethodNode mm : dwN.methods) {
            if ((mm.access & Opcodes.ACC_STATIC) == 0) continue;
            if (!java.util.Set.of("cartouche", "cartoucheButton", "shenRing", "ringButton", "tag", "panel", "row", "field").contains(mm.name)) continue;
            InsnList fl = new InsnList();
            int slot = 0;
            for (Type at : Type.getArgumentTypes(mm.desc)) { fl.add(new VarInsnNode(at.getOpcode(Opcodes.ILOAD), slot)); slot += at.getSize(); }
            fl.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FM, mm.name, mm.desc, false));
            fl.add(new InsnNode(Type.getReturnType(mm.desc).getOpcode(Opcodes.IRETURN)));
            mm.instructions = fl; mm.tryCatchBlocks.clear(); if (mm.localVariables != null) mm.localVariables.clear();
            swapped++;
        }
        if (swapped != 8) throw new IllegalStateException("DuskWidgets helpers found: " + swapped);
        write(dwN, out.resolve(dwCls));
        // Accounts window box: the shadow before, and the fill + border after, the panel colour constant become FrostMenu calls.
        String cpCls = "net/spectre/client/gui/mainmenu/ConnectionsPanel.class";
        ClassNode cpN = read(in.resolve(cpCls));
        MethodNode cpD = method(cpN, "draw", "()V");
        AbstractInsnNode mark = null;
        for (AbstractInsnNode n : cpD.instructions) if (n instanceof LdcInsnNode ld && Integer.valueOf(-15461610).equals(ld.cst)) { mark = n; break; }
        if (mark == null) throw new IllegalStateException("ConnectionsPanel panel colour not found");
        String DLX = "Limgui/ImDrawList;";
        AbstractInsnNode back = mark;
        while (back != null && !(back instanceof MethodInsnNode mi && mi.name.equals("addRectFilled"))) back = back.getPrevious();
        AbstractInsnNode fwd = mark;
        while (fwd != null && !(fwd instanceof MethodInsnNode mi && mi.name.equals("addRectFilled"))) fwd = fwd.getNext();
        AbstractInsnNode brd = fwd;
        while (brd != null && !(brd instanceof MethodInsnNode mi && mi.name.equals("addRect"))) brd = brd.getNext();
        if (back == null || fwd == null || brd == null) throw new IllegalStateException("ConnectionsPanel box calls not found");
        cpD.instructions.set(back, new MethodInsnNode(Opcodes.INVOKESTATIC, FM, "windowShadow", "(" + DLX + "FFFFI)V", false));
        cpD.instructions.set(fwd, new MethodInsnNode(Opcodes.INVOKESTATIC, FM, "windowFill", "(" + DLX + "FFFFI)V", false));
        cpD.instructions.set(brd, new MethodInsnNode(Opcodes.INVOKESTATIC, FM, "windowBorder", "(" + DLX + "FFFFIFIF)V", false));
        write(cpN, out.resolve(cpCls));

        // Title screen + loading screen backdrop: after the picture, crystal snowflakes fall (FrostDecor.backdropSnow).
        String sbCls = "net/spectre/client/gui/SpectreBrand.class";
        ClassNode sbN = read(in.resolve(sbCls));
        MethodNode bd = method(sbN, "backdrop", "(" + DL + "FFFF)V");
        int rets = 0;
        for (AbstractInsnNode n : bd.instructions.toArray()) {
            if (n.getOpcode() != Opcodes.RETURN) continue;
            InsnList sn = new InsnList();
            sn.add(new VarInsnNode(Opcodes.ALOAD, 0)); sn.add(new VarInsnNode(Opcodes.FLOAD, 1)); sn.add(new VarInsnNode(Opcodes.FLOAD, 2)); sn.add(new VarInsnNode(Opcodes.FLOAD, 4));
            sn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, "backdropSnow", "(" + DL + "FFF)V", false));
            bd.instructions.insertBefore(n, sn); rets++;
        }
        if (rets == 0) throw new IllegalStateException("SpectreBrand.backdrop has no return");
        write(sbN, out.resolve(sbCls));

        // Main menu: keep the backdrop, then draw falling snow.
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

        // HUD cards: after the border in HudChrome.card(dl, surface, x, y, w, h, rounding, alpha, ...), add the icy trim.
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

        // Module list: grow the array in BuiltinModuleProvider.createModules and add the Frost modules at the end.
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
        String[] added = {"net/spectre/client/module/impl/render/FrostPackModule", "net/spectre/client/module/impl/render/SnowTrailModule", "net/spectre/client/module/impl/render/SnowfallModule", "net/spectre/client/module/impl/render/FrostSightModule", "net/spectre/client/module/impl/render/FrostWardrobeModule", "net/spectre/client/module/impl/render/MediaBaseFinderModule", "net/spectre/client/module/impl/render/EntityBaseFinderModule", "net/spectre/client/module/impl/render/PetModule", "net/spectre/client/module/impl/combat/PvpBotModule"};
        size.operand = count + added.length;
        InsnList d = new InsnList();
        for (int i = 0; i < added.length; i++) {
            d.add(new InsnNode(Opcodes.DUP)); d.add(new IntInsnNode(Opcodes.SIPUSH, count + i));
            d.add(new TypeInsnNode(Opcodes.NEW, added[i])); d.add(new InsnNode(Opcodes.DUP));
            d.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, added[i], "<init>", "()V", false));
            d.add(new InsnNode(Opcodes.AASTORE));
        }
        create.instructions.insertBefore(listOf, d);
        // Frost Wardrobe adopts the Knife and 3D Character modules (they leave the list; their settings move into the wardrobe)
        create.instructions.insert(listOf, new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/impl/render/FrostWardrobeModule", "adopt", "(Ljava/util/List;)Ljava/util/List;", false));
        write(bn, out.resolve(bp));

        // Sus Chunk Finder: Frost's Ice Chime, chunk squares and default settings (net/spectre/client/module/FrostSusChunk).
        // init(this) at the end of the constructor adds the settings; tick(this, visible) and render(this, visible, event)
        // run first in onTick and onRender3D. "visible" is the module's map of flagged chunks.
        String sc = "net/spectre/client/module/impl/render/SusChunkFinderModule";
        String hook = "net/spectre/client/module/FrostSusChunk", cm = "Lnet/spectre/client/module/ClientModule;";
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

        // SkyMesh.draw (all Frost Sky meshes)
        String skm = "net/spectre/client/module/impl/render/SkyMesh";
        ClassNode mn = read(in.resolve(skm + ".class"));
        MethodNode skyDraw = method(mn, "draw", "(Lcom/mojang/blaze3d/vertex/PoseStack;F)V");
        // The real hand bug: SkyMesh.draw handed the live model-view stack to DynamicUniforms.writeTransform. The
        // stored Transform keeps that object, so after popMatrix it silently "equals" the hand's transform and the
        // hand is drawn with the sky's stale uniform slice. Vanilla passes a copy; so do we now.
        int copied = 0;
        for (AbstractInsnNode n : skyDraw.instructions.toArray()) {
            if (!(n instanceof MethodInsnNode mi) || !mi.owner.equals("com/mojang/blaze3d/systems/RenderSystem") || !mi.name.equals("getDynamicUniforms")) continue;
            AbstractInsnNode load = mi.getNext();
            if (!(load instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ALOAD) throw new IllegalStateException("SkyMesh.draw transform argument changed");
            InsnList cp = new InsnList();
            cp.add(new TypeInsnNode(Opcodes.NEW, "org/joml/Matrix4f"));
            cp.add(new InsnNode(Opcodes.DUP));
            cp.add(new VarInsnNode(Opcodes.ALOAD, v.var));
            cp.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "org/joml/Matrix4f", "<init>", "(Lorg/joml/Matrix4fc;)V", false));
            skyDraw.instructions.insertBefore(load, cp);
            skyDraw.instructions.remove(load);
            copied++;
        }
        if (copied != 1) throw new IllegalStateException("SkyMesh.draw writeTransform calls changed: " + copied);

        // Frost Sky: new "Galaxy" palette (deep indigo sky, violet and pink nebula clouds, lavender milky way).
        String am = "net/spectre/client/module/impl/render/AtmosphereModule";
        String ms = "net/spectre/client/module/setting/ModeSetting";
        String th = am + "$Theme";
        ClassNode an = read(in.resolve(am + ".class"));
        MethodNode actor = method(an, "<init>", "()V");
        AbstractInsnNode custom = null;
        for (AbstractInsnNode n : actor.instructions.toArray()) {
            if (n instanceof LdcInsnNode crim && "Crimson".equals(crim.cst)) {
                AbstractInsnNode x = n.getNext();
                while (x != null && !(x instanceof LdcInsnNode cl && "Custom".equals(cl.cst))) x = x.getNext();
                custom = x;
                break;
            }
        }
        if (custom == null || custom.getNext().getOpcode() != Opcodes.AASTORE) throw new IllegalStateException("Sky palette list changed");
        AbstractInsnNode idx = custom.getPrevious();
        int customAt = idx instanceof IntInsnNode in2 ? in2.operand : ((InsnNode) idx).getOpcode() - Opcodes.ICONST_0;
        AbstractInsnNode arr = custom;
        while (arr != null && arr.getOpcode() != Opcodes.ANEWARRAY) arr = arr.getPrevious();
        if (!(arr.getPrevious() instanceof IntInsnNode palSize) || palSize.operand != customAt + 1) throw new IllegalStateException("Sky palette array size changed");
        palSize.operand = customAt + 2;
        InsnList g = new InsnList();
        g.add(new InsnNode(Opcodes.DUP)); g.add(new IntInsnNode(Opcodes.BIPUSH, customAt + 1));
        g.add(new LdcInsnNode("Galaxy")); g.add(new InsnNode(Opcodes.AASTORE));
        actor.instructions.insert(custom.getNext(), g);
        MethodNode cur = method(an, "currentTheme", "()L" + th + ";");
        InsnList h = new InsnList();
        LabelNode notGalaxy = new LabelNode();
        h.add(new VarInsnNode(Opcodes.ALOAD, 0));
        h.add(new FieldInsnNode(Opcodes.GETFIELD, am, "theme", "L" + ms + ";"));
        h.add(new LdcInsnNode("Galaxy"));
        h.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, ms, "is", "(Ljava/lang/String;)Z", false));
        h.add(new JumpInsnNode(Opcodes.IFEQ, notGalaxy));
        h.add(new TypeInsnNode(Opcodes.NEW, th)); h.add(new InsnNode(Opcodes.DUP));
        h.add(new LdcInsnNode("Galaxy"));
        for (int col : new int[]{0x0A0624, 0x2B1552, 0x9C5AC8, 0x7B4DFF, 0xE27BD6, 0xD8B0F2}) h.add(new LdcInsnNode(col));
        h.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, th, "<init>", "(Ljava/lang/String;IIIIII)V", false));
        h.add(new InsnNode(Opcodes.ARETURN));
        h.add(notGalaxy);
        h.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));   // same state as method entry, so later frames stay valid
        cur.instructions.insert(h);
        write(an, out.resolve(am + ".class"));

        // Frost Sky stars: rebuild + re-upload the 5,200-quad star field for twinkling every 100 ms instead of 50 ms
        // (half the CPU work, same look).
        String ast = "net/spectre/client/module/impl/render/AtmosphereStars";
        ClassNode stn = read(in.resolve(ast + ".class"));
        int twinkle = 0;
        for (AbstractInsnNode n : method(stn, "renderStars", "(Lcom/mojang/blaze3d/vertex/PoseStack;FF)V").instructions.toArray())
            if (n instanceof LdcInsnNode tw && Long.valueOf(50_000_000L).equals(tw.cst)) { tw.cst = 100_000_000L; twinkle++; }
        if (twinkle != 1) throw new IllegalStateException("AtmosphereStars twinkle interval changed");
        write(stn, out.resolve(ast + ".class"));

        // Frost Sky: Spectre rebuilt and re-uploaded the sky dome and the sun corona on every frame. The original
        // methods are kept (renamed frostRenderDomeFull / frostSunFull); the new ones draw the meshes already on the GPU
        // while FrostSky says they are fresh (dome: 20 rebuilds a second, corona: about 60).
        String sky = "net/spectre/client/module/impl/render/AtmosphereSky";
        String scn = "net/spectre/client/module/impl/render/SkyScenery";
        String dsk = "net/spectre/client/module/impl/render/FrostSky";
        String meshT = "L" + skm + ";", ps = "Lcom/mojang/blaze3d/vertex/PoseStack;";
        ClassNode skyN = read(in.resolve(sky + ".class"));
        MethodNode domeOld = method(skyN, "renderDome", "(" + ps + ")V");
        domeOld.name = "frostRenderDomeFull";
        domeOld.access = (domeOld.access & ~(Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PRIVATE;
        MethodNode domeNew = new MethodNode(Opcodes.ASM9, 0, "renderDome", "(" + ps + ")V", null, null);
        {
            InsnList dq = domeNew.instructions; LabelNode dFull = new LabelNode();
            dq.add(new VarInsnNode(Opcodes.ALOAD, 0)); dq.add(new FieldInsnNode(Opcodes.GETFIELD, sky, "dome", meshT));
            dq.add(new MethodInsnNode(Opcodes.INVOKESTATIC, dsk, "skipDome", "(" + meshT + ")Z", false));
            dq.add(new JumpInsnNode(Opcodes.IFEQ, dFull));
            dq.add(new VarInsnNode(Opcodes.ALOAD, 0)); dq.add(new FieldInsnNode(Opcodes.GETFIELD, sky, "dome", meshT));
            dq.add(new VarInsnNode(Opcodes.ALOAD, 1)); dq.add(new InsnNode(Opcodes.FCONST_1));
            dq.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, skm, "draw", "(" + ps + "F)V", false));
            dq.add(new InsnNode(Opcodes.RETURN));
            dq.add(dFull); dq.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            dq.add(new VarInsnNode(Opcodes.ALOAD, 0)); dq.add(new VarInsnNode(Opcodes.ALOAD, 1));
            dq.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, sky, "frostRenderDomeFull", "(" + ps + ")V", false));
            dq.add(new InsnNode(Opcodes.RETURN));
        }
        skyN.methods.add(domeNew);
        write(skyN, out.resolve(sky + ".class"));

        ClassNode scnN = read(in.resolve(scn + ".class"));
        String sunDesc = "(" + ps + "FIF)V";
        MethodNode sunOld = method(scnN, "sun", sunDesc);
        int coronaDraws = 0, sunDraws = 0;
        for (AbstractInsnNode sn0 : sunOld.instructions.toArray()) {
            if (sn0 instanceof FieldInsnNode sf && sf.owner.equals(scn) && sf.getOpcode() == Opcodes.GETFIELD) {
                AbstractInsnNode sNext = sf.getNext();
                boolean psNext = sNext instanceof VarInsnNode sv && sv.getOpcode() == Opcodes.ALOAD && sv.var == 1;
                if (psNext && sf.name.equals("corona")) coronaDraws++;
                if (psNext && sf.name.equals("sun")) sunDraws++;
            }
        }
        if (coronaDraws != 1 || sunDraws != 1) throw new IllegalStateException("SkyScenery.sun draws changed: " + coronaDraws + "/" + sunDraws);
        sunOld.name = "frostSunFull";
        sunOld.access = (sunOld.access & ~(Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PRIVATE;
        MethodNode sunNew = new MethodNode(Opcodes.ASM9, 0, "sun", sunDesc, null, null);
        {
            InsnList sq = sunNew.instructions; LabelNode sFull = new LabelNode();
            sq.add(new VarInsnNode(Opcodes.ALOAD, 0)); sq.add(new FieldInsnNode(Opcodes.GETFIELD, scn, "corona", meshT));
            sq.add(new VarInsnNode(Opcodes.ALOAD, 0)); sq.add(new FieldInsnNode(Opcodes.GETFIELD, scn, "sun", meshT));
            sq.add(new VarInsnNode(Opcodes.ALOAD, 0)); sq.add(new FieldInsnNode(Opcodes.GETFIELD, scn, "sunTint", "I"));
            sq.add(new VarInsnNode(Opcodes.ILOAD, 3)); sq.add(new VarInsnNode(Opcodes.FLOAD, 2));
            sq.add(new MethodInsnNode(Opcodes.INVOKESTATIC, dsk, "skipSun", "(" + meshT + meshT + "IIF)Z", false));
            sq.add(new JumpInsnNode(Opcodes.IFEQ, sFull));
            sq.add(new VarInsnNode(Opcodes.ALOAD, 0)); sq.add(new FieldInsnNode(Opcodes.GETFIELD, scn, "corona", meshT));
            sq.add(new VarInsnNode(Opcodes.ALOAD, 1)); sq.add(new VarInsnNode(Opcodes.FLOAD, 2)); sq.add(new VarInsnNode(Opcodes.FLOAD, 4));
            sq.add(new InsnNode(Opcodes.FMUL));
            sq.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, skm, "draw", "(" + ps + "F)V", false));
            sq.add(new VarInsnNode(Opcodes.ALOAD, 0)); sq.add(new FieldInsnNode(Opcodes.GETFIELD, scn, "sun", meshT));
            sq.add(new VarInsnNode(Opcodes.ALOAD, 1)); sq.add(new VarInsnNode(Opcodes.FLOAD, 2));
            sq.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, skm, "draw", "(" + ps + "F)V", false));
            sq.add(new InsnNode(Opcodes.RETURN));
            sq.add(sFull); sq.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            sq.add(new VarInsnNode(Opcodes.ALOAD, 0)); sq.add(new VarInsnNode(Opcodes.ALOAD, 1)); sq.add(new VarInsnNode(Opcodes.FLOAD, 2));
            sq.add(new VarInsnNode(Opcodes.ILOAD, 3)); sq.add(new VarInsnNode(Opcodes.FLOAD, 4));
            sq.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, scn, "frostSunFull", sunDesc, false));
            sq.add(new InsnNode(Opcodes.RETURN));
        }
        scnN.methods.add(sunNew);
        write(scnN, out.resolve(scn + ".class"));
        // Anti Vanish: FrostVanishFx runs the vanished player's character across the screen (see FrostVanishFx).
        String avm = "net/spectre/client/module/impl/misc/AntiVanishModule";
        String fx = "net/spectre/client/module/FrostVanishFx", cmd = "(Lnet/spectre/client/module/ClientModule;)V";
        ClassNode avn = read(in.resolve(avm + ".class"));
        MethodNode avCtor = method(avn, "<init>", "()V");
        int avReturns = 0;
        for (AbstractInsnNode n : avCtor.instructions.toArray()) {
            if (n.getOpcode() != Opcodes.RETURN) continue;
            InsnList i = new InsnList();
            i.add(new VarInsnNode(Opcodes.ALOAD, 0));
            i.add(new MethodInsnNode(Opcodes.INVOKESTATIC, fx, "init", cmd, false));
            avCtor.instructions.insertBefore(n, i);
            avReturns++;
        }
        if (avReturns == 0) throw new IllegalStateException("AntiVanishModule.<init> has no return");
        InsnList en = new InsnList();
        en.add(new VarInsnNode(Opcodes.ALOAD, 0));
        en.add(new MethodInsnNode(Opcodes.INVOKESTATIC, fx, "enable", cmd, false));
        method(avn, "onEnable", "()V").instructions.insert(en);
        InsnList rh = new InsnList();
        rh.add(new VarInsnNode(Opcodes.ALOAD, 1)); rh.add(new VarInsnNode(Opcodes.ALOAD, 2));
        rh.add(new MethodInsnNode(Opcodes.INVOKESTATIC, fx, "trigger", "(Ljava/util/UUID;Ljava/lang/String;)V", false));
        method(avn, "reportHidden", "(Ljava/util/UUID;Ljava/lang/String;ZLjava/lang/String;Ljava/lang/String;I)V").instructions.insert(rh);
        write(avn, out.resolve(avm + ".class"));
        write(mn, out.resolve(skm + ".class"));

        // ESP tracers: EspModule gets a "Tracer Width" setting (FrostEsp.init) and TracerEngine draws its lines that wide
        // instead of exactly 1 pixel (nearly invisible on big fullscreen windows).
        // Every module that has tracers gets the slider (they stay in sync), so the thickness can be set from any of them.
        // Amethyst Bypass also gets "Min Growth" (FrostAmethyst) and its bud checks go through it.
        String amb = "net/spectre/client/module/impl/misc/AmethystBypassModule";
        for (String tm : new String[]{"render/EspModule", "render/TracersModule", "render/ItemEspModule", "render/StorageEspModule",
                "render/BlockEspModule", "render/BlockEntityDebugModule", "render/ChunkScannerModule", "render/PrimeChunkFinderModule",
                "misc/PlayerBypassModule", "misc/AmethystBypassModule", "misc/NetheriteFinderModule"}) {
            String cn = "net/spectre/client/module/impl/" + tm;
            ClassNode tcn = read(in.resolve(cn + ".class"));
            int trets = 0;
            MethodNode tctor = method(tcn, "<init>", "()V");
            for (AbstractInsnNode tn0 : tctor.instructions.toArray()) {
                if (tn0.getOpcode() != Opcodes.RETURN) continue;
                InsnList til = new InsnList();
                til.add(new VarInsnNode(Opcodes.ALOAD, 0));
                til.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostEsp", "init", cmd, false));
                if (cn.equals(amb)) {
                    til.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    til.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostAmethyst", "init", cmd, false));
                }
                tctor.instructions.insertBefore(tn0, til);
                trets++;
            }
            if (trets == 0) throw new IllegalStateException(cn + ".<init> has no return");
            // onRender3D tells FrostEsp which module is drawing, so its tracers use that module's width and colour.
            MethodNode trm = method(tcn, "onRender3D", "(Lnet/spectre/client/event/impl/Render3DEvent;)V");
            int rrets = 0;
            for (AbstractInsnNode rn0 : trm.instructions.toArray()) {
                if (rn0.getOpcode() != Opcodes.RETURN) continue;
                trm.instructions.insertBefore(rn0, new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostEsp", "end", "()V", false));
                rrets++;
            }
            if (rrets == 0) throw new IllegalStateException(cn + ".onRender3D has no return");
            InsnList rbeg = new InsnList();
            rbeg.add(new VarInsnNode(Opcodes.ALOAD, 0));
            rbeg.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostEsp", "begin", cmd, false));
            trm.instructions.insert(rbeg);
            if (cn.equals(amb)) {
                // Spectre's isBud / isBudLight now just ask FrostAmethyst (they are also used through method references).
                for (String[] bm : new String[][]{{"isBud", "(Lnet/minecraft/world/level/block/state/BlockState;)Z", "bud"},
                        {"isBudLight", "(I)Z", "budLight"}}) {
                    MethodNode tmn = method(tcn, bm[0], bm[1]);
                    tmn.instructions.clear();
                    tmn.tryCatchBlocks.clear();
                    if (tmn.localVariables != null) tmn.localVariables.clear();
                    tmn.instructions.add(new VarInsnNode(bm[1].startsWith("(I") ? Opcodes.ILOAD : Opcodes.ALOAD, 0));
                    tmn.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostAmethyst", bm[2], bm[1], false));
                    tmn.instructions.add(new InsnNode(Opcodes.IRETURN));
                }
            }
            write(tcn, out.resolve(cn + ".class"));
        }
        // Xray: no longer switches itself off when Sodium is installed (frost.sodium.mixins.json does the Sodium side).
        String xr = "net/spectre/client/module/impl/render/XrayModule";
        ClassNode xn = read(in.resolve(xr + ".class"));
        int sod = 0;
        for (AbstractInsnNode n : method(xn, "onEnable", "()V").instructions.toArray()) {
            if (n instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.GETSTATIC && fi.owner.equals(xr) && fi.name.equals("SODIUM")) {
                method(xn, "onEnable", "()V").instructions.set(n, new InsnNode(Opcodes.ICONST_0));
                sod++;
            }
        }
        if (sod != 1) throw new IllegalStateException("XrayModule Sodium check changed: " + sod);
        write(xn, out.resolve(xr + ".class"));

        String te = "net/spectre/client/util/TracerEngine";
        ClassNode tn = read(in.resolve(te + ".class"));
        int widths = 0;
        for (String mname : new String[]{"draw", "stem"}) {
            for (MethodNode tm : tn.methods) {
                if (!tm.name.equals(mname)) continue;
                for (AbstractInsnNode n : tm.instructions.toArray()) {
                    if (n instanceof MethodInsnNode mi && mi.name.equals("line") && mi.owner.equals("net/spectre/client/util/FoglessLines")
                            && mi.getPrevious().getOpcode() == Opcodes.FCONST_1) {
                        tm.instructions.set(mi.getPrevious(), new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostEsp", "width", "()F", false));
                        widths++;
                    }
                }
            }
        }
        if (widths != 2) throw new IllegalStateException("TracerEngine line widths changed: " + widths);
        // draw(Vec3, int colour) and stem(Vec3, double, int colour): the colour goes through FrostEsp.color first.
        int tcols = 0;
        for (MethodNode tm : tn.methods) {
            int slot = tm.name.equals("draw") && tm.desc.equals("(Lnet/minecraft/world/phys/Vec3;I)V") ? 1
                    : tm.name.equals("stem") && tm.desc.equals("(Lnet/minecraft/world/phys/Vec3;DI)V") ? 3 : -1;
            if (slot < 0) continue;
            InsnList tcl = new InsnList();
            tcl.add(new VarInsnNode(Opcodes.ILOAD, slot));
            tcl.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostEsp", "color", "(I)I", false));
            tcl.add(new VarInsnNode(Opcodes.ISTORE, slot));
            tm.instructions.insert(tcl);
            tcols++;
        }
        if (tcols != 2) throw new IllegalStateException("TracerEngine draw/stem changed: " + tcols);
        // Tracers also draw while the module menu / HUD editor is open (Spectre only allowed chat).
        int screens = 0;
        MethodNode bf = method(tn, "beginFrame", "(Lorg/joml/Matrix4fc;Lorg/joml/Matrix4fc;)V");
        for (AbstractInsnNode n : bf.instructions.toArray()) {
            if (n instanceof TypeInsnNode ti && ti.getOpcode() == Opcodes.INSTANCEOF && ti.desc.equals("net/minecraft/client/gui/screens/ChatScreen")) {
                bf.instructions.set(n,
                        new MethodInsnNode(Opcodes.INVOKESTATIC, "net/spectre/client/module/FrostEsp", "screenOk", "(Ljava/lang/Object;)Z", false));
                screens++;
            }
        }
        if (screens != 1) throw new IllegalStateException("TracerEngine screen check changed: " + screens);
        write(tn, out.resolve(te + ".class"));

        // 3D Character: ten new winter and Christmas characters (FrostCharacters) and High detail by default.
        String cc = "net/spectre/client/module/impl/render/character/CharacterCatalog";
        String dsg = "net/spectre/client/module/impl/render/character/designs/FrostCharacters$";
        String[] newChars = {dsg + "Snowman", dsg + "Santa", dsg + "Elf", dsg + "Reindeer", dsg + "Gingerbread",
                dsg + "Penguin", dsg + "PolarBear", dsg + "Yeti", dsg + "Nutcracker", dsg + "IceKnight"};
        ClassNode ccn = read(in.resolve(cc + ".class"));
        MethodNode clinit = method(ccn, "<clinit>", "()V");
        IntInsnNode csize = null; AbstractInsnNode clist = null;
        for (AbstractInsnNode n : clinit.instructions) {
            if (csize == null && n instanceof IntInsnNode ii && n.getNext() instanceof TypeInsnNode tt && tt.getOpcode() == Opcodes.ANEWARRAY) csize = ii;
            if (clist == null && n instanceof MethodInsnNode mi && mi.owner.equals("java/util/List") && mi.name.equals("of")) clist = n;
        }
        if (csize == null || clist == null) throw new IllegalStateException("CharacterCatalog layout changed");
        int ccount = csize.operand;
        csize.operand = ccount + newChars.length;
        InsnList ci = new InsnList();
        for (int i = 0; i < newChars.length; i++) {
            ci.add(new InsnNode(Opcodes.DUP)); ci.add(new IntInsnNode(Opcodes.BIPUSH, ccount + i));
            ci.add(new TypeInsnNode(Opcodes.NEW, newChars[i])); ci.add(new InsnNode(Opcodes.DUP));
            ci.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, newChars[i], "<init>", "()V", false));
            ci.add(new InsnNode(Opcodes.AASTORE));
        }
        clinit.instructions.insertBefore(clist, ci);
        write(ccn, out.resolve(cc + ".class"));
        String chm = "net/spectre/client/module/impl/render/character/CharacterModule";
        String det = "net/spectre/client/module/impl/render/character/kit/Detail";
        ClassNode chn = read(in.resolve(chm + ".class"));
        boolean high = false;
        for (AbstractInsnNode n : method(chn, "<init>", "()V").instructions) {
            if (n instanceof FieldInsnNode fi && fi.owner.equals(det) && fi.name.equals("MEDIUM")) { fi.name = "HIGH"; high = true; break; }
        }
        if (!high) throw new IllegalStateException("CharacterModule detail default changed");
        write(chn, out.resolve(chm + ".class"));

        // Loading screens: the progress bar becomes a snowflake trail with a snowman sledding toward a pine (FrostDecor.gauge*).
        String ls = "net/spectre/client/gui/LoadingScreens";
        ClassNode lsn = read(in.resolve(ls + ".class"));
        MethodNode lsd = method(lsn, "draw", "(FFLjava/lang/String;J)V");
        int lines = 0, quads = 0;
        for (AbstractInsnNode n : lsd.instructions.toArray()) {
            if (!(n instanceof MethodInsnNode mi) || !mi.owner.equals("imgui/ImDrawList")) continue;
            if (mi.name.equals("addLine") && mi.desc.equals("(FFFFIF)V") && lines < 2) {
                lsd.instructions.set(mi, new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, lines == 0 ? "gaugeTrack" : "gaugeFill", "(" + DL + "FFFFIF)V", false));
                lines++;
            } else if (mi.name.equals("addQuadFilled") && mi.desc.equals("(FFFFFFFFI)V")) {
                lsd.instructions.set(mi, new MethodInsnNode(Opcodes.INVOKESTATIC, DECOR, "gaugeHead", "(" + DL + "FFFFFFFFI)V", false));
                quads++;
            }
        }
        if (lines != 2 || quads != 1) throw new IllegalStateException("LoadingScreens.draw gauge changed: " + lines + " lines, " + quads + " quads");
        write(lsn, out.resolve(ls + ".class"));
        System.out.println("patched WorkspaceMascot.drawRig/drawSplash, ClickGuiRenderer (FrostGui frame + Modules page), DuskMenu.render + DuskWidgets helpers (FrostMenu), SurfaceBackground.draw, DuskScene.draw, HudChrome.card, SusChunkFinderModule (chime + chunk squares), BuiltinModuleProvider.createModules (" + count + " -> " + (count + added.length) + " modules)");
    }
}
