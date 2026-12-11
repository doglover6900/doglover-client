// Frost Client addition (GPL-3.0-only, like Spectre): Frost's own module menu.
// frostui/Patch.java makes ClickGuiRenderer's members public, replaces renderWorkspaceFrame with frame() and starts
// renderProfessionalWorkspace with modules() (which returns false to let Spectre draw the Base Builder page).
// The settings rows themselves are still drawn by ClickGuiRenderer.renderSetting, so every setting type keeps working.
package net.spectre.client.gui;

import imgui.ImDrawList;
import imgui.ImFont;
import imgui.ImGui;
import imgui.type.ImString;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.spectre.client.imgui.ImGuiManager;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.setting.Setting;

public final class FrostGui {
    static final int ICE = 0xFF7FD4FF, ICE_DEEP = 0xFF2E7FB8, FROST = 0xFFEAF6FF, NAVY = 0xFF0A1424, NAVY_2 = 0xFF0E1B30,
            INK = 0xFF06182A, TEXT = 0xFFE8F1FB, MUTED = 0xFF8EA3BD, FAINT = 0xFF5E7290, LINE = 0xFF9CC4EA;
    private static final int WIN = 1 | 2 | 4 | 32 | 128 | 256;   // no title, resize, move, collapse, background, saved settings
    static final float HEADER = 76f;

    private static float alpha = 1f, navX = -1f, navW = 0f;
    private static ModuleCategory category;            // null = all modules
    private static final ImString search = new ImString(64);
    private static final java.util.Map<ClientModule, float[]> anim = new java.util.IdentityHashMap<>();
    private static float drawerOpen;

    private FrostGui() {}

    // ---------------------------------------------------------------- helpers
    /** ARGB colour times alpha, in ImGui's draw-list format. */
    static int k(int argb, float a) { return SpectreDraw.col(argb, a); }
    /** ARGB colour times alpha, still ARGB (for Spectre helpers that convert themselves). */
    static int argb(int argb, float a) { return (Math.round(((argb >>> 24) & 255) * Math.max(0f, Math.min(1f, a))) << 24) | (argb & 0xFFFFFF); }
    static float s(float v) { return SpectreWidgets.s(v); }
    static void xmark(ImDrawList dl, float cx, float cy, float r, int col) { dl.addLine(cx - r, cy - r, cx + r, cy + r, col, 1.6f); dl.addLine(cx - r, cy + r, cx + r, cy - r, col, 1.6f); }
    static void chev(ImDrawList dl, float cx, float cy, float r, int col) { dl.addLine(cx - r * 0.4f, cy - r, cx + r * 0.5f, cy, col, 1.6f); dl.addLine(cx + r * 0.5f, cy, cx - r * 0.4f, cy + r, col, 1.6f); }
    static void mag(ImDrawList dl, float cx, float cy, float r, int col) { dl.addCircle(cx - r * 0.2f, cy - r * 0.2f, r * 0.75f, col, 16, 1.6f); dl.addLine(cx + r * 0.35f, cy + r * 0.35f, cx + r, cy + r, col, 1.8f); }
    static ImGuiManager fonts() { return ImGuiManager.getInstance(); }
    static float now() { return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f; }
    static float approach(float v, float target, float speed) {
        float d = Math.min(1f, ImGui.getIO().getDeltaTime() * speed);
        return v + (target - v) * d;
    }
    static boolean hover(float x0, float y0, float x1, float y1) { return ImGui.isMouseHoveringRect(x0, y0, x1, y1); }
    static void text(ImDrawList dl, ImFont f, float x, float y, int argb, float a, String str) { SpectreDraw.text(dl, f, x, y, str, k(argb, a)); }
    static float tw(ImFont f, String str) { return SpectreWidgets.textWidth(f, str); }
    static float lh(ImFont f) { return SpectreWidgets.lineHeight(f); }

    /** Frost's crystal snowflake (drawn by FrostDecor). */
    public static void crystal(ImDrawList dl, float cx, float cy, float r, float turn, float a) { FrostDecor.crystal(dl, cx, cy, r, turn, a); }

    // ---------------------------------------------------------------- frame (replaces renderWorkspaceFrame)
    public static void frame(ClickGuiRenderer r, float a, float unused) {
        alpha = a;
        float dw = ImGui.getIO().getDisplaySizeX(), dh = ImGui.getIO().getDisplaySizeY();
        float scale = Math.min(s(1f), Math.min(dw / 1000f, dh / 620f));
        r.workspaceW = Math.min(dw - 32f, 1320f * scale);
        r.workspaceH = Math.min(dh - 32f, 830f * scale);
        r.workspaceX = (dw - r.workspaceW) / 2f;
        r.workspaceY = (dh - r.workspaceH) / 2f + 12f * (1f - a);
        float x = r.workspaceX, y = r.workspaceY, w = r.workspaceW, h = r.workspaceH;
        ImDrawList dl = ImGui.getBackgroundDrawList();
        ClickGuiRenderer.drawShadow(x, y, w, h, 16f, 10);
        // body: deep navy with a soft icy light from the top-left
        dl.addRectFilled(x, y, x + w, y + h, k(NAVY, 0.97f * a), 16f);
        dl.addRectFilledMultiColor(x + 1, y + 1, x + w * 0.6f, y + h * 0.5f, k(ICE, 0.07f * a), k(ICE, 0f), k(ICE, 0f), k(ICE, 0f));
        drift(dl, x, y, w, h, a);
        crystal(dl, x + w - 120f, y + h - 110f, 150f, now() * 0.03f, 0.10f * a);
        dl.addRect(x, y, x + w, y + h, k(LINE, 0.22f * a), 16f, 0, 1f);
        // header
        float hy = y + HEADER;
        dl.addRectFilled(x + 1, y + 1, x + w - 1, hy, k(NAVY_2, 0.75f * a), 16f, 16 | 32);   // ImDrawFlags_RoundCornersTopLeft | TopRight
        float lx = x + 18f, ly = y + HEADER * 0.5f;
        crystal(dl, lx + 18f, ly, 17f, now() * 0.25f, a);
        ImFont title = fonts().titleFont(), small = fonts().smallFont(), body = fonts().moduleFont();
        SpectreDraw.drawSpaced(dl, title, lx + 46f + SpectreDraw.spacedWidth(title, "FROST", 3f) * 0.5f, ly - lh(title) * 0.5f - 6f, "FROST", 3f, FROST, a, false);
        text(dl, small, lx + 47f, ly + 7f, MUTED, a, "client  ·  0.9.24");
        // nav pill
        ClickGuiRenderer.Tab[] tabs = ClickGuiRenderer.Tab.values();
        String[] labels = {"Modules", "HUD", "Friends", "Themes", "Profiles"};
        float pad = 18f, gap = 4f, ph = 36f, total = 0f;
        float[] widths = new float[tabs.length];
        for (int i = 0; i < tabs.length; i++) { widths[i] = tw(body, labels[i]) + pad * 2 + 22f; total += widths[i] + gap; }
        total -= gap;
        float nx = x + (w - total) * 0.5f, ny = ly - ph * 0.5f;
        if (nx < lx + 170f) nx = lx + 170f;
        dl.addRectFilled(nx - 5f, ny - 5f, nx + total + 5f, ny + ph + 5f, k(0xFF050B16, 0.75f * a), (ph + 10f) * 0.5f);
        dl.addRect(nx - 5f, ny - 5f, nx + total + 5f, ny + ph + 5f, k(LINE, 0.14f * a), (ph + 10f) * 0.5f, 0, 1f);
        float cx = nx, ax = 0f, aw = 0f;
        for (int i = 0; i < tabs.length; i++) {
            if (tabs[i] == r.tab) { ax = cx; aw = widths[i]; }
            cx += widths[i] + gap;
        }
        if (navX < 0f) { navX = ax; navW = aw; }
        navX = approach(navX, ax, 14f); navW = approach(navW, aw, 14f);
        dl.addRectFilled(navX, ny, navX + navW, ny + ph, k(ICE, 0.95f * a), ph * 0.5f);
        cx = nx;
        for (int i = 0; i < tabs.length; i++) {
            boolean on = tabs[i] == r.tab, hov = hover(cx, ny, cx + widths[i], ny + ph);
            if (!on && hov) dl.addRectFilled(cx, ny, cx + widths[i], ny + ph, k(ICE, 0.08f * a), ph * 0.5f);
            int col = on ? INK : (hov ? TEXT : MUTED);
            tabIcon(dl, i, cx + pad + 7f, ny + ph * 0.5f, 7f, k(col, a));
            text(dl, body, cx + pad + 22f, ny + (ph - lh(body)) * 0.5f, col, a, labels[i]);
            if (hov && ImGui.isMouseClicked(0) && !on) r.switchTab(tabs[i]);
            cx += widths[i] + gap;
        }
        // right side: active count and close
        int active = ModuleRegistry.enabled().size();
        String chip = active + " active";
        float cw = tw(small, chip) + 30f, bx = x + w - 18f - 34f, chx = bx - 12f - cw;
        dl.addRectFilled(chx, ly - 13f, chx + cw, ly + 13f, k(ICE, 0.10f * a), 13f);
        dl.addCircleFilled(chx + 13f, ly, 3.5f, k(0xFF5BD69B, a), 12);
        text(dl, small, chx + 22f, ly - lh(small) * 0.5f, TEXT, a, chip);
        boolean ch = hover(bx, ly - 17f, bx + 34f, ly + 17f);
        dl.addCircleFilled(bx + 17f, ly, 17f, k(ch ? 0xFFE06A6A : 0xFFFFFFFF, (ch ? 0.9f : 0.06f) * a), 28);
        xmark(dl, bx + 17f, ly, 5.5f, k(ch ? 0xFFFFFFFF : MUTED, a));
        if (ch && ImGui.isMouseClicked(0)) { var open = Minecraft.getInstance().gui.screen(); if (open != null) open.onClose(); }
        // header rule: icy line that fades at both ends
        float mid = x + w * 0.5f;
        dl.addRectFilledMultiColor(x + 16f, hy - 1f, mid, hy, k(ICE, 0f), k(ICE, 0.45f * a), k(ICE, 0.45f * a), k(ICE, 0f));
        dl.addRectFilledMultiColor(mid, hy - 1f, x + w - 16f, hy, k(ICE, 0.45f * a), k(ICE, 0f), k(ICE, 0f), k(ICE, 0.45f * a));
    }

    private static void tabIcon(ImDrawList dl, int i, float cx, float cy, float r, int col) {
        switch (i) {
            case 0 -> { float q = r * 0.42f; for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2)
                    dl.addRectFilled(cx + a * q - q * 0.8f, cy + b * q - q * 0.8f, cx + a * q + q * 0.8f, cy + b * q + q * 0.8f, col, 1.5f); }
            case 1 -> { dl.addRect(cx - r, cy - r * 0.7f, cx + r, cy + r * 0.45f, col, 2f, 0, 1.5f); dl.addLine(cx - r * 0.45f, cy + r * 0.85f, cx + r * 0.45f, cy + r * 0.85f, col, 1.5f); }
            case 2 -> { dl.addCircle(cx - r * 0.35f, cy - r * 0.25f, r * 0.42f, col, 16, 1.5f); dl.addCircle(cx + r * 0.45f, cy - r * 0.1f, r * 0.34f, col, 16, 1.5f);
                    dl.addBezierCubic(cx - r, cy + r, cx - r, cy + r * 0.2f, cx + r * 0.3f, cy + r * 0.2f, cx + r * 0.3f, cy + r, col, 1.5f, 10); }
            case 3 -> { for (int a = 0; a < 3; a++) { double g = a * Math.PI / 3; float ex = (float) Math.cos(g) * r, ey = (float) Math.sin(g) * r; dl.addLine(cx - ex, cy - ey, cx + ex, cy + ey, col, 1.6f); } }
            default -> { dl.addRect(cx - r * 0.8f, cy - r, cx + r * 0.8f, cy + r, col, 2f, 0, 1.5f); dl.addLine(cx - r * 0.4f, cy - r * 0.3f, cx + r * 0.4f, cy - r * 0.3f, col, 1.5f); dl.addLine(cx - r * 0.4f, cy + r * 0.25f, cx + r * 0.4f, cy + r * 0.25f, col, 1.5f); }
        }
    }

    /** Crystal snowflakes falling behind the menu content. */
    private static void drift(ImDrawList dl, float x, float y, float w, float h, float a) {
        dl.pushClipRect(x, y, x + w, y + h, true);
        FrostDecor.snowfall(dl, x, y, w, h, 0.55f * a, 60, s(1f), 0x2d39, true);
        dl.popClipRect();
    }

    // ---------------------------------------------------------------- modules page
    /** Draws the Modules page (replaces renderProfessionalWorkspace). Base Builder opens its own tool panel in the same space. */
    public static void modules(ClickGuiRenderer r, float p1, float p2, float p3) {
        if (BuilderPanel.takeOpenRequest()) category = ModuleCategory.BASE_BUILDER;
        r.workspaceCategory = category == ModuleCategory.BASE_BUILDER ? category : null;
        float a = alpha;
        float x0 = r.workspaceX + 20f, y0 = r.workspaceY + HEADER + 16f, x1 = r.workspaceX + r.workspaceW - 20f, y1 = r.workspaceY + r.workspaceH - 18f;
        ImFont title = fonts().titleFont(), body = fonts().moduleFont(), small = fonts().smallFont();

        ImGui.setNextWindowPos(x0, y0, 0);
        ImGui.setNextWindowSize(x1 - x0, y1 - y0, 0);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 0f, 0f);
        if (!ImGui.begin("##frost_modules", WIN | 8 | 16)) { ImGui.end(); ImGui.popStyleVar(); return; }
        ImDrawList dl = ImGui.getWindowDrawList();
        float w = x1 - x0;

        // title + search
        String heading = category == null ? "All modules" : category.displayName();
        text(dl, title, x0, y0 + 2f, TEXT, a, heading);
        List<ModuleCategory> cats = new ArrayList<>();
        for (ModuleCategory c : ModuleCategory.values()) if (c == ModuleCategory.BASE_BUILDER || !r.modulesFor(c).isEmpty()) cats.add(c);
        boolean builder = category == ModuleCategory.BASE_BUILDER;
        List<ClientModule> list = new ArrayList<>();
        String q = builder ? "" : search.get().trim().toLowerCase(Locale.ROOT);
        for (ModuleCategory c : cats) {
            if (c == ModuleCategory.BASE_BUILDER) continue;
            if (category != null && c != category && q.isEmpty()) continue;
            for (ClientModule m : r.modulesFor(c)) {
                if (q.isEmpty() || m.name().toLowerCase(Locale.ROOT).contains(q) || m.description().toLowerCase(Locale.ROOT).contains(q)) list.add(m);
            }
        }
        int on = 0; for (ClientModule m : list) if (m.isEnabled()) on++;
        text(dl, small, x0, y0 + 4f + lh(title), MUTED, a, list.size() + " modules  ·  " + on + " on" + (q.isEmpty() ? "" : "  ·  matching \"" + search.get().trim() + "\""));
        float sw = Math.min(300f, w * 0.32f), sh = 34f, sx = x1 - sw, sy = y0 + 4f;
        dl.addRectFilled(sx, sy, x1, sy + sh, k(0xFF050B16, 0.8f * a), 10f);
        dl.addRect(sx, sy, x1, sy + sh, k(LINE, (ImGui.isMouseHoveringRect(sx, sy, x1, sy + sh) ? 0.35f : 0.16f) * a), 10f, 0, 1f);
        mag(dl, sx + 18f, sy + sh * 0.5f, 6f, k(MUTED, a));
        ImGui.setCursorScreenPos(sx + 32f, sy + (sh - ImGui.getFrameHeight()) * 0.5f);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.FrameBg, 0);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.FrameBgHovered, 0);
        ImGui.pushStyleColor(imgui.flag.ImGuiCol.FrameBgActive, 0);
        ImGui.setNextItemWidth(sw - 40f);
        ImGui.inputTextWithHint("##frost_search", "Search modules", search);
        ImGui.popStyleColor(3);

        // category chips (wrap onto more rows when needed)
        float cy = y0 + lh(title) + lh(small) + 22f, chH = 30f, cxp = x0;
        for (int i = -1; i < cats.size(); i++) {
            ModuleCategory c = i < 0 ? null : cats.get(i);
            String label = c == null ? "All" : c.displayName();
            float cw = tw(body, label) + 28f + (c == null ? 0f : 18f);
            if (cxp + cw > x1) { cxp = x0; cy += chH + 8f; }
            boolean sel = c == category, hov = hover(cxp, cy, cxp + cw, cy + chH);
            dl.addRectFilled(cxp, cy, cxp + cw, cy + chH, sel ? k(ICE, 0.95f * a) : k(ICE, (hov ? 0.12f : 0.05f) * a), chH * 0.5f);
            if (!sel) dl.addRect(cxp, cy, cxp + cw, cy + chH, k(LINE, 0.14f * a), chH * 0.5f, 0, 1f);
            int col = sel ? INK : (hov ? TEXT : MUTED);
            float tx = cxp + 14f;
            if (c != null) { ClickGuiRenderer.drawCategoryIcon(dl, c, tx + 6f, cy + chH * 0.5f, 6f, argb(col, a)); tx += 18f; }
            text(dl, body, tx, cy + (chH - lh(body)) * 0.5f, col, a, label);
            if (hov && ImGui.isMouseClicked(0)) { category = c; r.workspaceSelected = null; }
            cxp += cw + 8f;
        }
        float gy = cy + chH + 16f;

        if (builder) {   // Base Builder: its own tool panel fills the page
            ImGui.setCursorScreenPos(x0, gy);
            if (ImGui.beginChild("##frost_builder", w, y1 - gy, false, 0)) BuilderPanel.renderContents();
            ImGui.endChild();
            ImGui.end();
            ImGui.popStyleVar();
            return;
        }

        // settings drawer on the right when a module is picked
        ClientModule selected = r.workspaceSelected;
        if (selected != null && !list.contains(selected) && q.isEmpty() && category != null && selected.category() != category) selected = null;
        drawerOpen = approach(drawerOpen, selected != null ? 1f : 0f, 12f);
        float drawerW = Math.max(340f, w * 0.38f) * drawerOpen;
        float gw = w - (drawerW > 1f ? drawerW + 16f : 0f);

        // module grid
        ImGui.setCursorScreenPos(x0, gy);
        if (ImGui.beginChild("##frost_grid", gw, y1 - gy, false, 128)) {
            ImDrawList gd = ImGui.getWindowDrawList();
            float colsW = 260f, tileH = 70f, g = 12f;
            int cols = Math.max(1, (int) ((gw - 10f + g) / (colsW + g)));
            float tileW = (gw - 10f - g * (cols - 1)) / cols;
            if (list.isEmpty()) {
                float bx = ImGui.getCursorScreenPosX(), by = ImGui.getCursorScreenPosY() + 40f;
                crystal(gd, bx + gw * 0.5f, by + 30f, 26f, now() * 0.3f, 0.6f * a);
                String m1 = "No modules found", m2 = "Try another name or category.";
                text(gd, body, bx + (gw - tw(body, m1)) * 0.5f, by + 70f, TEXT, a, m1);
                text(gd, small, bx + (gw - tw(small, m2)) * 0.5f, by + 74f + lh(body), MUTED, a, m2);
            }
            float ox = ImGui.getCursorScreenPosX(), oy = ImGui.getCursorScreenPosY();
            for (int i = 0; i < list.size(); i++) {
                ClientModule m = list.get(i);
                float tx = ox + (i % cols) * (tileW + g), ty = oy + (i / cols) * (tileH + g);
                tile(r, gd, m, tx, ty, tileW, tileH, a, m == selected, body, small);
            }
            int rows = (list.size() + cols - 1) / cols;
            ImGui.setCursorScreenPos(ox, oy + rows * (tileH + g));
            ImGui.dummy(1f, 8f);
        }
        ImGui.endChild();

        if (drawerW > 40f && selected != null) drawer(r, selected, x1 - drawerW, gy, drawerW, y1 - gy, a, title, body, small);
        ImGui.end();
        ImGui.popStyleVar();
    }

    private static void tile(ClickGuiRenderer r, ImDrawList dl, ClientModule m, float x, float y, float w, float h, float a, boolean sel,
                             ImFont body, ImFont small) {
        float[] an = anim.computeIfAbsent(m, z -> new float[]{m.isEnabled() ? 1f : 0f, 0f});
        an[0] = approach(an[0], m.isEnabled() ? 1f : 0f, 16f);
        ImGui.setCursorScreenPos(x, y);
        ImGui.pushID(m.id());
        ImGui.invisibleButton("##tile", w, h);
        boolean hov = ImGui.isItemHovered();
        an[1] = approach(an[1], hov ? 1f : 0f, 18f);
        float sx = x + w - 54f, sy = y + h * 0.5f - 11f;
        boolean onSwitch = hover(sx - 4f, sy - 4f, sx + 44f, sy + 26f);
        if (ImGui.isItemClicked(0)) {
            if (onSwitch) { if (m.isAction()) m.runAction(); else m.toggle(); }
            else r.workspaceSelected = (r.workspaceSelected == m ? null : m);
        }
        if (ImGui.isItemClicked(1)) { if (m.isAction()) m.runAction(); else m.toggle(); }
        ImGui.popID();
        float on = an[0];
        dl.addRectFilled(x, y, x + w, y + h, k(0xFF101E34, (0.85f + 0.15f * an[1]) * a), 12f);
        if (on > 0.01f) dl.addRectFilledMultiColor(x, y, x + w * 0.7f, y + h, k(ICE, 0.10f * on * a), k(ICE, 0f), k(ICE, 0f), k(ICE, 0.10f * on * a));
        dl.addRect(x, y, x + w, y + h, sel ? k(ICE, 0.9f * a) : k(LINE, (0.10f + 0.16f * an[1] + 0.16f * on) * a), 12f, 0, sel ? 1.6f : 1f);
        // status bar on the left edge
        dl.addRectFilled(x + 7f, y + 16f, x + 10f, y + h - 16f, k(on > 0.5f ? ICE : FAINT, (0.35f + 0.65f * on) * a), 2f);
        float tx = x + 22f, maxw = sx - tx - 10f;
        text(dl, body, tx, y + 15f, on > 0.5f ? FROST : TEXT, a, SpectreWidgets.ellipsize(body, m.name(), maxw));
        String desc = m.description() == null ? "" : m.description();
        text(dl, small, tx, y + 19f + lh(body), MUTED, a, SpectreWidgets.ellipsize(small, desc, maxw));
        if (m.keybind() > 0) {
            String key = ClickGuiRenderer.keyName(m.keybind());
            float kw = tw(small, key) + 12f;
            dl.addRectFilled(sx - kw - 8f, sy + 2f, sx - 8f, sy + 20f, k(ICE, 0.10f * a), 5f);
            text(dl, small, sx - kw - 2f, sy + 11f - lh(small) * 0.5f, MUTED, a, key);
        }
        if (m.isAction()) {
            dl.addRect(sx, sy, sx + 40f, sy + 22f, k(ICE, (onSwitch ? 0.9f : 0.5f) * a), 11f, 0, 1.2f);
            chev(dl, sx + 20f, sy + 11f, 4.5f, k(ICE, a));
        } else {
            toggle(dl, sx, sy, 40f, 22f, on, onSwitch, a);
        }
    }

    static void toggle(ImDrawList dl, float x, float y, float w, float h, float on, boolean hov, float a) {
        int track = SpectreDraw.mix(0xFF26364E, ICE, on);
        dl.addRectFilled(x, y, x + w, y + h, k(track, a), h * 0.5f);
        if (hov) dl.addRect(x - 1, y - 1, x + w + 1, y + h + 1, k(FROST, 0.35f * a), h * 0.5f + 1f, 0, 1f);
        float kx = x + h * 0.5f + (w - h) * on;
        dl.addCircleFilled(kx, y + h * 0.5f, h * 0.5f - 3f, k(on > 0.5f ? INK : 0xFFDCE8F5, a), 20);
        if (on > 0.5f) crystalDot(dl, kx, y + h * 0.5f, h * 0.22f, k(ICE, a));
    }

    private static void crystalDot(ImDrawList dl, float cx, float cy, float r, int col) {
        for (int i = 0; i < 3; i++) { double g = i * Math.PI / 3 + Math.PI / 6; float ex = (float) Math.cos(g) * r, ey = (float) Math.sin(g) * r; dl.addLine(cx - ex, cy - ey, cx + ex, cy + ey, col, 1.2f); }
    }

    private static void drawer(ClickGuiRenderer r, ClientModule m, float x, float y, float w, float h, float a, ImFont title, ImFont body, ImFont small) {
        ImDrawList dl = ImGui.getWindowDrawList();
        dl.addRectFilled(x, y, x + w, y + h, k(0xFF0D192C, 0.98f * a), 14f);
        dl.addRectFilledMultiColor(x, y, x + w, y + 90f, k(ICE, 0.09f * a), k(ICE, 0.09f * a), k(ICE, 0f), k(ICE, 0f));
        dl.addRect(x, y, x + w, y + h, k(LINE, 0.18f * a), 14f, 0, 1f);
        float px = x + 20f, pw = w - 40f;
        text(dl, small, px, y + 16f, ICE, a, m.category().displayName().toUpperCase(Locale.ROOT));
        text(dl, title, px, y + 20f + lh(small), TEXT, a, SpectreWidgets.ellipsize(title, m.name(), pw - 50f));
        // close
        float bx = x + w - 40f, by = y + 14f;
        boolean ch = hover(bx, by, bx + 26f, by + 26f);
        dl.addCircleFilled(bx + 13f, by + 13f, 13f, k(0xFFFFFFFF, (ch ? 0.12f : 0.05f) * a), 20);
        xmark(dl, bx + 13f, by + 13f, 4.5f, k(ch ? FROST : MUTED, a));
        if (ch && ImGui.isMouseClicked(0)) { r.workspaceSelected = null; return; }
        float yy = y + 26f + lh(small) + lh(title);
        String desc = m.description() == null ? "" : m.description();
        if (!desc.isEmpty()) {
            float lineY = yy;
            for (String line : wrap(small, desc, pw)) { text(dl, small, px, lineY, MUTED, a, line); lineY += lh(small) + 2f; }
            yy = lineY + 4f;
        }
        // enable row
        float rowY = yy + 6f;
        dl.addRectFilled(px, rowY, px + pw, rowY + 44f, k(0xFF132440, 0.9f * a), 10f);
        String state = m.isAction() ? "Run this action" : (m.isEnabled() ? "Enabled" : "Disabled");
        text(dl, body, px + 14f, rowY + 22f - lh(body) * 0.5f, m.isEnabled() ? FROST : TEXT, a, state);
        float tx = px + pw - 54f, ty = rowY + 11f;
        boolean th = hover(px, rowY, px + pw, rowY + 44f);
        if (m.isAction()) { dl.addRect(tx, ty, tx + 40f, ty + 22f, k(ICE, 0.7f * a), 11f, 0, 1.2f); chev(dl, tx + 20f, ty + 11f, 4.5f, k(ICE, a)); }
        else toggle(dl, tx, ty, 40f, 22f, m.isEnabled() ? 1f : 0f, th, a);
        if (th && ImGui.isMouseClicked(0)) { if (m.isAction()) m.runAction(); else m.toggle(); }
        float sy = rowY + 56f;
        // settings: Spectre's own setting rows inside a scrolling child
        ImGui.setCursorScreenPos(x, sy);
        String id = "##frost_settings_" + m.id();
        float ch2 = Math.max(1f, y + h - sy - 10f);
        if (ImGui.beginChild(id, w, ch2, false, 24 | 128)) {
            ImGui.pushID(m.id());
            float ix = 20f, iw = w - 40f;
            ImGui.setCursorPos(0f, 4f);
            boolean any = false;
            for (Setting st : m.settings()) {
                if (!st.isVisible()) continue;
                if (m.isAction() && st == m.showInHud()) continue;
                any = true;
                ImGui.pushID(st.id());
                r.renderSetting(m, st, ix, iw);
                ImGui.popID();
            }
            if (!any) { ImGui.setCursorPosX(ix); ImGui.textDisabled("This module has no settings."); }
            r.sectionLabel("Keybind", ix);
            r.renderKeybindRow(m, ix, iw);
            if (ClickGuiRenderer.isHudModule(m)) r.renderHudActions(ix, iw);
            r.sectionLabel("Configuration", ix);
            r.renderModuleConfigActions(m, ix, iw);
            if (m.hasModifiedSettings()) {
                ImGui.setCursorPosX(ix);
                if (ImGui.button("Reset module settings", iw, 30f) && r.confirmClick("frost_reset_" + m.id())) m.resetSettings();
            }
            ImGui.dummy(1f, 20f);
            r.applySmoothScroll(id, a);
            ImGui.popID();
        }
        ImGui.endChild();
    }

    static List<String> wrap(ImFont f, String s, float max) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String tryLine = line.length() == 0 ? word : line + " " + word;
            if (tw(f, tryLine) > max && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
            else line = new StringBuilder(tryLine);
        }
        if (line.length() > 0) out.add(line.toString());
        return out.size() > 4 ? out.subList(0, 4) : out;
    }
}
