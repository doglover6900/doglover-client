// Frost Client addition (GPL-3.0-only, like Spectre): Frost's own title screen and the look of the Accounts / Proxies panel.
// frostui/Patch.java points DuskMenu.render at render() and the DuskWidgets drawing helpers (cartouche, cartoucheButton,
// shenRing, ringButton, tag, panel, row, field) at the methods below with the same arguments. Clicks, text fields and
// account logic are untouched: only the drawing changes.
package net.spectre.client.gui.mainmenu;

import imgui.ImDrawList;
import imgui.ImFont;
import net.spectre.client.gui.FrostDecor;
import net.spectre.client.gui.FrostGui;
import net.spectre.client.gui.SpectreDraw;

public final class FrostMenu {
    static final int ICE = 0xFF7FD4FF, ICE_DEEP = 0xFF2E7FB8, FROST = 0xFFEAF6FF, NAVY = 0xFF0A1424, PANEL = 0xFF0B1628,
            INK = 0xFF06182A, TEXT = 0xFFE8F1FB, MUTED = 0xFF8EA3BD, LINE = 0xFF9CC4EA, DANGER = 0xFFF07A7A;

    private FrostMenu() {}

    static int col(int argb, float a) { return SpectreDraw.col(argb, a); }

    // ------------------------------------------------------------------ title screen
    public static void render(MenuContext c) {
        ImDrawList bg = c.bg();
        float W = c.width(), H = c.height(), s = c.scale(), t = c.time();
        DuskScene.draw(bg, W, H, s, t, 0f, W * 0.5f, 0f, 0f, c.lookX(), c.lookY());

        java.util.List<MenuAction> main = MenuAction.MAIN;
        ImFont tag = c.tagFont(), item = c.itemFont();
        float bw = c.px(330f), bh = c.px(46f), gap = c.px(10f);
        float fs = item.getFontSize() * 2.1f;                       // big wordmark size
        float logoR = c.px(44f);
        float block = logoR * 2 + c.px(18f) + fs + c.px(26f) + main.size() * (bh + gap) + c.px(14f);
        float cx0 = W * 0.5f, top = Math.max(c.px(20f), (H - block) * 0.5f - c.px(10f));
        float in = c.intro(0.05f);

        // logo: a big turning crystal snowflake with a halo, the FROST wordmark and a caption, all centred
        float ly = top + logoR + (1f - in) * c.px(-20f);
        for (int g = 4; g >= 1; g--) bg.addCircleFilled(cx0, ly, logoR * (1f + g * 0.32f), col(ICE, 0.025f * in), 48);
        FrostGui.crystal(bg, cx0, ly, logoR, t * 0.15f, in);
        float wy = ly + logoR + c.px(16f);
        float ww = c.textWidth(item, "FROST") * (fs / item.getFontSize());
        bg.addText(item, Math.round(fs), cx0 - ww * 0.5f + c.px(2f), wy + c.px(2f), col(0xFF000000, 0.35f * in), "FROST");
        bg.addText(item, Math.round(fs), cx0 - ww * 0.5f, wy, col(FROST, in), "FROST");
        String cap = "CLIENT  \u00b7  WINTER EDITION";
        float ty = wy + fs + c.px(2f);
        c.text(bg, tag, cx0 - c.textWidth(tag, cap) * 0.5f, ty, 0xFFBFE6FF, in * 0.9f, cap);
        float ry = ty + c.textHeight(tag) + c.px(10f);
        bg.addRectFilledMultiColor(cx0 - bw * 0.5f, ry, cx0, ry + 1, col(ICE, 0f), col(ICE, 0.55f * in), col(ICE, 0.55f * in), col(ICE, 0f));
        bg.addRectFilledMultiColor(cx0, ry, cx0 + bw * 0.5f, ry + 1, col(ICE, 0.55f * in), col(ICE, 0f), col(ICE, 0f), col(ICE, 0.55f * in));

        // main buttons: a centred column of frosted-glass buttons
        float by = ry + c.px(16f);
        for (int i = 0; i < main.size(); i++) {
            MenuAction act = main.get(i);
            if (act == MenuAction.QUIT) by += c.px(14f);
            float a = c.intro(0.12f + i * 0.05f);
            float bx = cx0 - bw * 0.5f, yy = by + (1f - a) * c.px(14f);
            float hv = c.control(act, bx, yy, bw, bh);
            boolean on = c.enabled(act), quit = act == MenuAction.QUIT;
            int accent = quit ? DANGER : ICE;
            float rr = bh * 0.5f;
            if (hv > 0.01f) bg.addRectFilled(bx - c.px(4f), yy - c.px(4f), bx + bw + c.px(4f), yy + bh + c.px(4f), col(accent, 0.10f * hv * a), rr + c.px(4f));
            bg.addRectFilled(bx, yy, bx + bw, yy + bh, col(quit ? 0xFF24121C : 0xFF0E1D33, (0.72f + 0.2f * hv) * a), rr);
            bg.addRectFilledMultiColor(bx + rr * 0.5f, yy + 1, bx + bw - rr * 0.5f, yy + bh * 0.5f, col(0xFFFFFFFF, 0.05f * a), col(0xFFFFFFFF, 0.05f * a), col(0xFFFFFFFF, 0f), col(0xFFFFFFFF, 0f));
            bg.addRect(bx, yy, bx + bw, yy + bh, col(hv > 0.01f ? accent : LINE, (0.22f + 0.55f * hv) * a), rr, 0, Math.max(1f, c.px(1.2f)));
            String label = act.label();
            float lw = c.textWidth(item, label), iconW = c.px(26f);
            float lx = cx0 - (lw + iconW) * 0.5f + iconW;
            int fg = on ? SpectreDraw.mix(TEXT, quit ? 0xFFFFD0D0 : 0xFFFFFFFF, hv) : MUTED;
            glyph(bg, act, lx - c.px(16f), yy + bh * 0.5f, c.px(8f), col(on ? SpectreDraw.mix(accent, 0xFFFFFFFF, hv * 0.4f) : MUTED, a), Math.max(1.2f, c.px(1.6f)));
            c.text(bg, item, lx, yy + (bh - c.textHeight(item)) * 0.5f, fg, (on ? 1f : 0.5f) * a, label);
            if (hv > 0.01f) {   // tiny snowflakes slide in on both ends when hovered
                FrostDecor.snowflake(bg, bx + c.px(22f), yy + bh * 0.5f, c.px(6f) * hv, t * 0.6f, col(accent, hv * a), Math.max(1f, c.px(1.2f)));
                FrostDecor.snowflake(bg, bx + bw - c.px(22f), yy + bh * 0.5f, c.px(6f) * hv, -t * 0.6f, col(accent, hv * a), Math.max(1f, c.px(1.2f)));
            }
            by += bh + gap;
        }

        // account chip in the bottom-left corner: player head, name, opens the Accounts panel
        ImFont name = c.nameFont(), small = c.detailFont();
        float aw = c.px(230f), ah = c.px(50f), ax = c.px(24f), ay = H - c.px(24f) - ah;
        float aa = c.intro(0.45f);
        float hv = c.control(MenuAction.ACCOUNTS, ax, ay, aw, ah);
        cartouche(bg, ax, ay, aw, ah, hv, s, aa);
        float hs = ah - c.px(16f);
        c.image(bg, c.head(), ax + c.px(8f), ay + c.px(8f), ax + c.px(8f) + hs, ay + c.px(8f) + hs, 0xFFFFFFFF, aa);
        float tx = ax + c.px(16f) + hs;
        c.text(bg, name, tx, ay + ah * 0.5f - c.textHeight(name) - c.px(1f), TEXT, aa, c.displayName());
        c.text(bg, small, tx, ay + ah * 0.5f + c.px(2f), SpectreDraw.mix(MUTED, ICE, hv), aa, "Accounts and proxies");
        // corner buttons: language, accessibility, Frost settings, mods
        MenuAction[] corner = {MenuAction.LANGUAGE, MenuAction.ACCESSIBILITY, MenuAction.SPECTRE, MenuAction.MODS};
        float size = c.px(40f), step = c.px(48f), ix = W - c.px(28f) - size - (corner.length - 1) * step, iy = H - c.px(28f) - size;
        float ia = c.intro(0.6f);
        for (MenuAction act : corner) {
            float h2 = c.control(act, ix, iy, size, size);
            float cx = ix + size * 0.5f, cy = iy + size * 0.5f;
            shenRing(bg, cx, cy, size * 0.48f, h2, s, ia);
            int ic = col(SpectreDraw.mix(0xFFB9CCE2, ICE, h2), ia);
            if (act == MenuAction.SPECTRE) FrostGui.crystal(bg, cx, cy, size * 0.26f, t * 0.4f, ia);
            else MenuIcons.draw(bg, act, cx, cy, size * 0.22f, ic, Math.max(1.2f, c.px(1.5f)));
            if (h2 > 0.5f) c.tooltip(act.label(), cx - c.textWidth(tag, act.label()) * 0.5f, iy - c.px(26f));
            ix += step;
        }
        String ver = "Frost Client 0.9.24";
        c.text(bg, tag, W - c.px(24f) - c.textWidth(tag, ver), c.px(18f), MUTED, c.intro(0.7f) * 0.8f, ver);
    }

    /** Small line icons for the main buttons. */
    static void glyph(ImDrawList dl, MenuAction act, float cx, float cy, float r, int col, float th) {
        switch (act) {
            case SINGLEPLAYER -> {   // an isometric block
                dl.addNgon(cx, cy, r, col, 6, th);
                dl.addLine(cx, cy, cx, cy + r, col, th);
                dl.addLine(cx, cy, cx - r * 0.866f, cy - r * 0.5f, col, th);
                dl.addLine(cx, cy, cx + r * 0.866f, cy - r * 0.5f, col, th);
            }
            case MULTIPLAYER -> MenuIcons.globe(dl, cx, cy, r, col, th);
            case REALMS -> {         // a castle tower
                dl.addRect(cx - r * 0.7f, cy - r * 0.3f, cx + r * 0.7f, cy + r, col, 1f, 0, th);
                for (int i = -1; i <= 1; i++) dl.addRectFilled(cx + i * r * 0.55f - r * 0.18f, cy - r * 0.75f, cx + i * r * 0.55f + r * 0.18f, cy - r * 0.3f, col);
                dl.addRectFilled(cx - r * 0.2f, cy + r * 0.35f, cx + r * 0.2f, cy + r, col);
            }
            case OPTIONS -> {        // a gear
                dl.addCircle(cx, cy, r * 0.55f, col, 18, th);
                for (int i = 0; i < 8; i++) {
                    double g = i * Math.PI / 4;
                    float ux = (float) Math.cos(g), uy = (float) Math.sin(g);
                    dl.addLine(cx + ux * r * 0.62f, cy + uy * r * 0.62f, cx + ux * r, cy + uy * r, col, th * 1.4f);
                }
            }
            case QUIT -> {           // a power symbol
                dl.pathArcTo(cx, cy, r * 0.82f, (float) (-Math.PI / 2 + 0.7), (float) (Math.PI * 1.5 - 0.7), 20);
                dl.pathStroke(col, 0, th);
                dl.addLine(cx, cy - r, cx, cy - r * 0.1f, col, th);
            }
            default -> MenuIcons.draw(dl, act, cx, cy, r, col, th);
        }
    }

    // ------------------------------------------------------------------ shared drawing (DuskWidgets replacements)
    /** Button frame. */
    public static void cartouche(ImDrawList dl, float x, float y, float w, float h, float hover, float s, float a) {
        float r = Math.min(h * 0.5f, 11f * s);
        dl.addRectFilled(x, y + 2f * s, x + w, y + h + 2f * s, col(0xFF000000, 0.25f * a), r);
        dl.addRectFilled(x, y, x + w, y + h, col(SpectreDraw.mix(0xFF0F1D33, 0xFF16345A, hover), 0.9f * a), r);
        dl.addRectFilledMultiColor(x + 1, y + 1, x + w - 1, y + h * 0.5f, col(0xFFFFFFFF, 0.05f * a), col(0xFFFFFFFF, 0.05f * a), col(0xFFFFFFFF, 0f), col(0xFFFFFFFF, 0f));
        dl.addRect(x, y, x + w, y + h, col(SpectreDraw.mix(LINE, ICE, hover), (0.22f + 0.55f * hover) * a), r, 0, Math.max(1f, s));
    }

    public static void cartoucheButton(ImDrawList dl, ImFont font, float x, float y, float w, float h, String label, boolean enabled,
                                       float hover, float s, float a) {
        cartouche(dl, x, y, w, h, enabled ? hover : 0f, s, enabled ? a : a * 0.6f);
        float fs = font != null ? font.getFontSize() : 15f * s;
        int c = enabled ? SpectreDraw.mix(TEXT, 0xFFFFFFFF, hover) : MUTED;
        SpectreDraw.drawSpaced(dl, font, x + w * 0.5f, y + (h - fs) * 0.5f, label, 0.6f * s, c, enabled ? a : a * 0.7f, false);
    }

    /** Round icon-button frame: a hexagon of frosted glass. */
    public static void shenRing(ImDrawList dl, float cx, float cy, float r, float hover, float s, float a) {
        dl.addNgonFilled(cx, cy + 1.5f * s, r, col(0xFF000000, 0.25f * a), 6);
        dl.addNgonFilled(cx, cy, r, col(SpectreDraw.mix(0xFF0F1D33, 0xFF16345A, hover), 0.88f * a), 6);
        dl.addNgon(cx, cy, r, col(SpectreDraw.mix(LINE, ICE, hover), (0.25f + 0.6f * hover) * a), 6, Math.max(1f, 1.2f * s));
    }

    public static void ringButton(ImDrawList dl, DuskWidgets.Icon icon, float x, float y, float size, float hover, float s, float a) {
        float cx = x + size * 0.5f, cy = y + size * 0.5f, r = size * 0.46f;
        shenRing(dl, cx, cy, r, hover, s, a);
        icon.draw(dl, cx, cy, r * 0.48f, col(SpectreDraw.mix(0xFFB9CCE2, ICE, hover), a), Math.max(1.2f, 1.6f * s));
    }

    /** Small label pill (centred on cx); returns its width. */
    public static float tag(ImDrawList dl, ImFont font, float cx, float y, float h, String text, float s, float a) {
        float sp = 2f * s, w = SpectreDraw.spacedWidth(font, text, sp) + 24f * s, x = cx - w * 0.5f;
        dl.addRectFilled(x, y, x + w, y + h, col(ICE, 0.16f * a), h * 0.5f);
        dl.addRect(x, y, x + w, y + h, col(ICE, 0.55f * a), h * 0.5f, 0, Math.max(1f, s));
        float fs = font != null ? font.getFontSize() : 15f * s;
        SpectreDraw.drawSpaced(dl, font, cx, y + (h - fs) * 0.5f, text, sp, 0xFFCFEFFF, a, false);
        return w;
    }

    /** Big frosted-glass panel with a soft shadow and an icy top edge. */
    public static void panel(ImDrawList dl, float x, float y, float w, float h, float s, float a) {
        float r = 18f * s;
        for (int i = 3; i >= 1; i--) dl.addRectFilled(x - i * 4f * s, y - i * 3f * s, x + w + i * 4f * s, y + h + i * 6f * s, col(0xFF000000, 0.07f * a), r + i * 4f * s);
        dl.addRectFilled(x, y, x + w, y + h, col(PANEL, 0.86f * a), r);
        dl.addRectFilledMultiColor(x + 1, y + 1, x + w - 1, y + Math.min(h, 140f * s), col(ICE, 0.08f * a), col(ICE, 0.03f * a), col(ICE, 0f), col(ICE, 0f));
        dl.addRect(x, y, x + w, y + h, col(LINE, 0.2f * a), r, 0, Math.max(1f, s));
        dl.addLine(x + r, y + 0.5f, x + w - r, y + 0.5f, col(0xFFFFFFFF, 0.18f * a), Math.max(1f, s));
    }

    // Accounts / Proxies window box (ConnectionsPanel.draw): its square shadow, fill and border become rounded glass.
    private static float alphaOf(int abgr) { return ((abgr >>> 24) & 255) / 255f; }

    public static void windowShadow(ImDrawList dl, float x0, float y0, float x1, float y1, int col) {
        dl.addRectFilled(x0, y0, x1, y1, col, 22f);
    }

    public static void windowFill(ImDrawList dl, float x0, float y0, float x1, float y1, int col) {
        float a = alphaOf(col);
        dl.addRectFilled(x0, y0, x1, y1, col(PANEL, 0.94f * a), 16f);
        dl.addRectFilledMultiColor(x0 + 1, y0 + 1, x1 - 1, y0 + Math.min(y1 - y0, 120f), col(ICE, 0.09f * a), col(ICE, 0.03f * a), col(ICE, 0f), col(ICE, 0f));
        dl.addLine(x0 + 16f, y0 + 0.5f, x1 - 16f, y0 + 0.5f, col(0xFFFFFFFF, 0.2f * a), 1f);
    }

    public static void windowBorder(ImDrawList dl, float x0, float y0, float x1, float y1, int col, float rounding, int flags, float th) {
        float a = Math.min(1f, alphaOf(col) / 0.1f);   // Spectre drew this border at 10% opacity
        dl.addRect(x0, y0, x1, y1, col(LINE, 0.28f * a), 16f, 0, th);
    }

    /** List row (accounts, proxies). */
    public static void row(ImDrawList dl, float x, float y, float w, float h, float hover, boolean selected, float s, float a) {
        float r = 10f * s;
        float fill = selected ? 0.16f : 0.05f + 0.07f * hover;
        dl.addRectFilled(x, y, x + w, y + h, col(selected ? ICE : 0xFF8FB8E0, fill * a), r);
        if (selected || hover > 0.01f)
            dl.addRect(x, y, x + w, y + h, col(ICE, (selected ? 0.6f : 0.3f * hover) * a), r, 0, Math.max(1f, s));
        if (selected) dl.addRectFilled(x + 4f * s, y + h * 0.25f, x + 7f * s, y + h * 0.75f, col(ICE, a), 2f * s);
    }

    /** Text field frame. */
    public static void field(ImDrawList dl, float x, float y, float w, float h, float hover, float focus, float s, float a) {
        float r = 9f * s;
        if (focus > 0.01f) dl.addRect(x - 3f * s, y - 3f * s, x + w + 3f * s, y + h + 3f * s, col(ICE, 0.18f * focus * a), r + 3f * s, 0, 3f * s);
        dl.addRectFilled(x, y, x + w, y + h, col(0xFF050B16, 0.78f * a), r);
        dl.addRect(x, y, x + w, y + h, col(SpectreDraw.mix(LINE, ICE, Math.max(focus, hover * 0.5f)), (0.2f + 0.2f * hover + 0.5f * focus) * a), r, 0, Math.max(1f, s));
    }
}
