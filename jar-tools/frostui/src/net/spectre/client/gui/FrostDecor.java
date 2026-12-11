// Frost Client addition (GPL-3.0-only, like Spectre). Draws the snowman mascot, a frozen backdrop inside the module
// workspace, faint snowflakes on themed panels, falling snow on the main menu, icy HUD card trim and the loading bar
// (a snowman sledding along a trail of snowflakes toward a pine tree). Nothing follows the mouse, so dragging panels
// and windows stays easy.
package net.spectre.client.gui;

import imgui.ImDrawList;

public final class FrostDecor {
    private static final String MASCOT = "/assets/spectre/textures/gui/snowman_mascot.png";
    private static final String WORKSPACE = "/assets/spectre/textures/gui/frost_workspace_bg.png";
    private static final int ICE = 0xFF7FD4FF, FROST = 0xFFE6F7FF, DEEP = 0xFF2B6FA8;

    private FrostDecor() {}

    private static float seconds() {
        float speed = GuiPalette.animationSpeed();
        if (speed <= 0f) return 0f;
        return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f * speed;
    }

    /** Top-left (x, y), side length size. The snowman bobs and wobbles a little. */
    public static void mascot(ImDrawList dl, float x, float y, float size, float alpha) {
        if (alpha <= 0.01f || size <= 1f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(MASCOT);
        if (tex == null) return;
        float t = seconds();
        float bob = (float) Math.sin(t * 1.8) * size * 0.02f;
        float squash = (float) Math.sin(t * 3.6) * 0.012f;
        float cx = x + size * 0.5f, cy = y + size * 0.5f + bob;
        float hw = size * 0.5f * (1f + squash), hh = size * 0.5f * (1f - squash);
        int col = SpectreWidgets.c(SpectreDraw.col(0xFFFFFFFF, alpha));
        dl.addImage((long) tex.id(), cx - hw, cy - hh, cx + hw, cy + hh, 0f, 0f, 1f, 1f, col);
    }

    /** Splash box of 256 * (size / 160) centred on (cx, cy). */
    public static void splash(ImDrawList dl, float cx, float cy, float size, float alpha, float progress) {
        float box = 256f * (size / 160f);
        mascot(dl, cx - box * 0.5f, cy - box * 0.5f, box, alpha);
    }

    /** Faint snowflakes on every themed surface. */
    public static void flakes(ImDrawList dl, float x, float y, float w, float h, float alpha) {
        if (alpha <= 0.01f || w < 24f || h < 24f) return;
        float cell = SpectreWidgets.s(96f), flake = SpectreWidgets.s(9f);
        dl.pushClipRect(x, y, x + w, y + h, true);
        int r0 = (int) Math.floor(y / cell) - 1, r1 = (int) Math.floor((y + h) / cell) + 1;
        int c0 = (int) Math.floor(x / cell) - 1, c1 = (int) Math.floor((x + w) / cell) + 1;
        for (int r = r0; r <= r1; r++) {
            float off = (r & 1) == 0 ? 0f : cell * 0.5f;
            for (int c = c0; c <= c1; c++) {
                int hsh = (r * 73856093) ^ (c * 19349663);
                float jx = ((hsh >>> 3) & 15) / 15f - 0.5f, jy = ((hsh >>> 9) & 15) / 15f - 0.5f;
                float s = flake * (0.7f + ((hsh >>> 15) & 7) / 14f);
                float px = c * cell + off + jx * cell * 0.3f, py = r * cell + jy * cell * 0.3f;
                if (px + s < x || py + s < y || px - s > x + w || py - s > y + h) continue;
                snowflake(dl, px, py, s, ((hsh >>> 20) & 63) / 63f, SpectreWidgets.c(SpectreDraw.col(0xFFFFFFFF, 0.06f * alpha)), Math.max(1f, s * 0.12f));
            }
        }
        dl.popClipRect();
    }

    /** Six-armed snowflake centred on (cx, cy) with arm length r. */
    public static void snowflake(ImDrawList dl, float cx, float cy, float r, float turn, int col, float thick) {
        for (int i = 0; i < 6; i++) {
            double a = (i / 6.0 + turn / 6.0) * Math.PI * 2;
            float ex = cx + (float) Math.cos(a) * r, ey = cy + (float) Math.sin(a) * r;
            dl.addLine(cx, cy, ex, ey, col, thick);
            float bx = cx + (float) Math.cos(a) * r * 0.55f, by = cy + (float) Math.sin(a) * r * 0.55f;
            for (int s = -1; s <= 1; s += 2) {
                double b = a + s * 0.7;
                dl.addLine(bx, by, bx + (float) Math.cos(b) * r * 0.32f, by + (float) Math.sin(b) * r * 0.32f, col, thick);
            }
        }
    }

    /** Main menu: snow falling gently over the frozen night backdrop. */
    public static void menu(ImDrawList dl, float w, float h) {
        if (w <= 1f || h <= 1f) return;
        float t = seconds(), u = Math.min(w, h);
        for (int i = 0; i < 70; i++) {
            int hsh = i * 73856093 ^ 0x5bd1e995;
            float fx = ((hsh >>> 4) & 1023) / 1023f, speed = 0.025f + ((hsh >>> 14) & 15) / 15f * 0.04f;
            float phase = ((hsh >>> 20) & 255) / 255f;
            float life = (phase + t * speed) % 1f;            // 0 = top, 1 = bottom
            float big = ((hsh >>> 9) & 7) / 7f;
            float px = fx * w + (float) Math.sin(t * 0.7f + i) * u * 0.025f;
            float py = h * (-0.05f + life * 1.1f);
            float a = 0.5f * (float) Math.sin(Math.PI * life);
            int col = SpectreWidgets.c(SpectreDraw.col(0xFFF2FAFF, Math.min(0.6f, a)));
            if (big > 0.75f) snowflake(dl, px, py, u * 0.012f, t * 0.05f + i, col, Math.max(1f, u * 0.0016f));
            else dl.addCircleFilled(px, py, u * (0.0018f + big * 0.003f), col);
        }
    }

    /** HUD cards: icy trim with a small snowflake badge in the top-right corner. */
    public static void hudCard(ImDrawList dl, float x, float y, float w, float h, float rounding, float alpha) {
        if (alpha <= 0.01f || w < 12f || h < 12f) return;
        int top = SpectreWidgets.c(SpectreDraw.col(ICE, 0.14f * alpha)), clear = SpectreWidgets.c(SpectreDraw.col(ICE, 0f));
        float band = Math.min(h, Math.max(6f, h * 0.45f));
        dl.pushClipRect(x, y, x + w, y + h, true);
        dl.addRectFilledMultiColor(x, y, x + w, y + band, top, top, clear, clear);
        dl.popClipRect();
        dl.addRect(x, y, x + w, y + h, SpectreWidgets.c(SpectreDraw.col(ICE, 0.40f * alpha)), rounding, 0, Math.max(1f, SpectreWidgets.s(1.2f)));
        if (h >= 18f) {
            float s = Math.min(h * 0.22f, SpectreWidgets.s(6.5f)), m = Math.max(2f, s * 0.7f);
            snowflake(dl, x + w - m - s, y + m + s, s, 0f, SpectreWidgets.c(SpectreDraw.col(FROST, 0.6f * alpha)), Math.max(1f, s * 0.16f));
        }
    }

    // ---- Loading gauge (LoadingScreens.draw: frostui/Patch.java swaps its two addLine calls and the addQuadFilled head
    // for the three methods below, with the same arguments). A snowy pine waits at the end of the bar, the filled part
    // is a trail of snowflakes, and a snowman on a sled rides at the progress head.
    private static float gaugeX0, gaugeX1, gaugeY;

    private static int gc(int argb, float alpha) { return SpectreWidgets.c(SpectreDraw.col(argb, alpha)); }

    private static float alphaOf(int col) { return ((col >>> 24) & 255) / 255f; }

    /** Track (was a faint line): a faint snowy path plus a pine tree at the far end. */
    public static void gaugeTrack(ImDrawList dl, float x1, float y1, float x2, float y2, int col, float thick) {
        gaugeX0 = x1; gaugeX1 = x2; gaugeY = y1;
        float a = Math.min(1f, alphaOf(col) / 0.18f);
        float u = Math.max(0.6f, thick / 1.5f);
        dl.addLine(x1, y1 + 1.5f * u, x2 - 12f * u, y1 + 1.5f * u, gc(FROST, 0.18f * a), 2.2f * u);
        pine(dl, x2 - 6f * u, y1 + 1.5f * u, u * 1.2f, a);
    }

    /** Filled part (was a bright line): snowflakes from the start to the progress head. */
    public static void gaugeFill(ImDrawList dl, float x1, float y1, float x2, float y2, int col, float thick) {
        float a = Math.max(0.35f, Math.min(1f, alphaOf(col)));
        float u = Math.max(0.6f, thick / 1.5f);
        float t = seconds();
        dl.addLine(x1, y1 + 1.5f * u, x2, y1 + 1.5f * u, gc(ICE, 0.55f * a), 2.2f * u);
        float step = 9f * u;
        int i = 0;
        for (float x = x1 + step * 0.5f; x < x2 - 16f * u; x += step, i++) {
            float py = y1 - 2.5f * u + ((i & 1) == 0 ? -1.2f : 1.2f) * u;
            snowflake(dl, x, py, 2.6f * u, t * 0.3f + i * 0.17f, gc(FROST, 0.9f * a), Math.max(1f, 0.55f * u));
        }
    }

    /** Progress head (was a small diamond): a snowman riding a sled. */
    public static void gaugeHead(ImDrawList dl, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int col) {
        float cx = (x1 + x2 + x3 + x4) * 0.25f, cy = (y1 + y2 + y3 + y4) * 0.25f;
        float size = Math.max(Math.abs(x1 - x3), Math.abs(y2 - y4)) + Math.max(Math.abs(x2 - x4), Math.abs(y1 - y3));
        float u = Math.max(0.6f, size / 7f) * 1.1f;
        float a = Math.max(0.35f, Math.min(1f, alphaOf(col)));
        if (gaugeX1 > gaugeX0) cx = Math.min(cx, gaugeX1 - 24f * u);
        sledSnowman(dl, cx, cy + 1.5f * u, u, a);
    }

    private static void pine(ImDrawList dl, float cx, float base, float u, float a) {
        int green = gc(0xFF1F5E4A, a), snow = gc(0xFFF4FBFF, a), trunk = gc(0xFF5A3A26, a);
        dl.addRectFilled(cx - 0.9f * u, base - 3f * u, cx + 0.9f * u, base, trunk);
        for (int i = 0; i < 3; i++) {
            float w = (6.5f - i * 1.7f) * u, yb = base - 2.5f * u - i * 4f * u, yt = yb - 6f * u;
            dl.addTriangleFilled(cx - w, yb, cx + w, yb, cx, yt, green);
            dl.addTriangleFilled(cx - w * 0.45f, yt + 2.6f * u, cx + w * 0.45f, yt + 2.6f * u, cx, yt, snow);
        }
    }

    /** Side view of a snowman on a sled facing right; (cx, cy) is where the sled runner touches the bar. */
    private static void sledSnowman(ImDrawList dl, float cx, float cy, float u, float a) {
        float t = seconds();
        float bob = Math.abs((float) Math.sin(t * 9f)) * 0.9f * u;
        float by = cy - bob;
        int wood = gc(0xFF8A5A34, a), runner = gc(0xFFB8C6D6, a), snow = gc(0xFFF7FCFF, a), shade = gc(0xFFCFE3F2, a);
        int coal = gc(0xFF1A2130, a), carrot = gc(0xFFFF8A2A, a), scarf = gc(0xFFE0394A, a), hat = gc(0xFF1C2433, a);
        // sled: curled runner and a wooden deck
        dl.addLine(cx - 10f * u, cy, cx + 8f * u, cy, runner, 1.3f * u);
        dl.addBezierCubic(cx + 8f * u, cy, cx + 11f * u, cy, cx + 11.5f * u, cy - 3.5f * u, cx + 9f * u, cy - 4f * u, runner, 1.3f * u, 8);
        dl.addRectFilled(cx - 10f * u, by - 4.2f * u, cx + 8.5f * u, by - 2.2f * u, wood, 0.8f * u);
        // body (two snowballs) and head
        dl.addCircleFilled(cx - 1f * u, by - 8.5f * u, 5.2f * u, shade);
        dl.addCircleFilled(cx - 1.5f * u, by - 9f * u, 4.9f * u, snow);
        dl.addCircleFilled(cx, by - 15.5f * u, 3.8f * u, snow);
        dl.addCircleFilled(cx + 0.6f * u, by - 21.2f * u, 3.1f * u, snow);
        // coal buttons, eyes, carrot nose, scarf blowing back, top hat
        dl.addCircleFilled(cx + 1.6f * u, by - 14.6f * u, 0.55f * u, coal);
        dl.addCircleFilled(cx + 1.9f * u, by - 16.8f * u, 0.55f * u, coal);
        dl.addCircleFilled(cx + 2.2f * u, by - 22f * u, 0.55f * u, coal);
        dl.addTriangleFilled(cx + 3.2f * u, by - 21.4f * u, cx + 3.2f * u, by - 20.2f * u, cx + 7.6f * u, by - 20.9f * u, carrot);
        float flap = (float) Math.sin(t * 14f) * 1.0f * u;
        dl.addRectFilled(cx - 2.6f * u, by - 19.2f * u, cx + 3.4f * u, by - 17.8f * u, scarf, 0.6f * u);
        dl.addTriangleFilled(cx - 2.4f * u, by - 19f * u, cx - 2.4f * u, by - 17.9f * u, cx - 7.5f * u, by - 18.6f * u + flap, scarf);
        dl.addRectFilled(cx - 3f * u, by - 24.2f * u, cx + 4.2f * u, by - 23.4f * u, hat);
        dl.addRectFilled(cx - 1.8f * u, by - 28.2f * u, cx + 3f * u, by - 23.6f * u, hat, 0.4f * u);
        dl.addRectFilled(cx - 1.8f * u, by - 25.2f * u, cx + 3f * u, by - 24.4f * u, gc(0xFF7FD4FF, a));
    }

    /** Frozen-lake artwork filling the module workspace frame. */
    public static void workspace(ImDrawList dl, float x, float y, float w, float h, float alpha) {
        if (alpha <= 0.01f || w <= 1f || h <= 1f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(WORKSPACE);
        if (tex == null || tex.width() <= 0 || tex.height() <= 0) return;
        float ia = (float) tex.width() / tex.height(), ra = w / h;
        float u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f;
        if (ia > ra) { float k = ra / ia; u0 = (1f - k) * 0.5f; u1 = u0 + k; }
        else { float k = ia / ra; v0 = (1f - k) * 0.5f; v1 = v0 + k; }
        int col = SpectreWidgets.c(SpectreDraw.col(0xFFFFFFFF, alpha));
        dl.addImageRounded((long) tex.id(), x, y, x + w, y + h, u0, v0, u1, v1, col, 18f, 0);
    }
}
