// Frost Client addition (GPL-3.0-only, like Spectre). Draws the crystal snowflake mascot, faint snowflakes on themed panels,
// falling snow on the main menu, icy HUD card trim and the loading bar (a spinning snowflake gliding along a frost line). Nothing follows the mouse, so dragging panels
// and windows stays easy.
package net.spectre.client.gui;

import imgui.ImDrawList;

public final class FrostDecor {
    private static final int ICE = 0xFF7FD4FF, FROST = 0xFFE6F7FF, DEEP = 0xFF2B6FA8;

    private FrostDecor() {}

    private static float seconds() {
        float speed = GuiPalette.animationSpeed();
        if (speed <= 0f) return 0f;
        return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f * speed;
    }

    /** Top-left (x, y), side length size: Frost's crystal snowflake, turning slowly and floating up and down. */
    public static void mascot(ImDrawList dl, float x, float y, float size, float alpha) {
        if (alpha <= 0.01f || size <= 1f) return;
        float t = seconds();
        float bob = (float) Math.sin(t * 1.6) * size * 0.025f;
        crystal(dl, x + size * 0.5f, y + size * 0.5f + bob, size * 0.42f, t * 0.12f, alpha);
    }

    /** A crystalline six-armed snowflake: soft glow, tapered arms with three pairs of branches, a hexagon core. */
    public static void crystal(ImDrawList dl, float cx, float cy, float r, float turn, float a) {
        if (a <= 0.01f || r < 1f) return;
        for (int g = 3; g >= 1; g--) dl.addCircleFilled(cx, cy, r * (0.55f + g * 0.22f), gc(ICE, 0.035f * a), 40);
        for (int i = 0; i < 6; i++) {
            double ang = turn + i * Math.PI / 3;
            float ux = (float) Math.cos(ang), uy = (float) Math.sin(ang), px = -uy, py = ux;
            float base = r * 0.10f, w0 = r * 0.085f;
            dl.addQuadFilled(cx + ux * base + px * w0, cy + uy * base + py * w0, cx + ux * r, cy + uy * r,
                    cx + ux * base - px * w0, cy + uy * base - py * w0, cx, cy, gc(FROST, 0.95f * a));
            dl.addLine(cx, cy, cx + ux * r * 0.96f, cy + uy * r * 0.96f, gc(ICE, 0.9f * a), Math.max(1f, r * 0.035f));
            float[] at = {0.36f, 0.58f, 0.78f}, len = {0.30f, 0.24f, 0.14f};
            for (int b = 0; b < 3; b++) {
                float bx = cx + ux * r * at[b], by = cy + uy * r * at[b];
                for (int sd = -1; sd <= 1; sd += 2) {
                    double ba = ang + sd * 1.0;
                    dl.addLine(bx, by, bx + (float) Math.cos(ba) * r * len[b], by + (float) Math.sin(ba) * r * len[b],
                            gc(FROST, 0.9f * a), Math.max(1f, r * (0.05f - b * 0.01f)));
                }
            }
            float tx = cx + ux * r, ty = cy + uy * r, d = r * 0.07f;
            dl.addQuadFilled(tx + ux * d, ty + uy * d, tx + px * d * 0.7f, ty + py * d * 0.7f, tx - ux * d, ty - uy * d,
                    tx - px * d * 0.7f, ty - py * d * 0.7f, gc(ICE, a));
        }
        dl.addNgonFilled(cx, cy, r * 0.2f, gc(DEEP, 0.95f * a), 6);
        dl.addNgon(cx, cy, r * 0.2f, gc(FROST, 0.9f * a), 6, Math.max(1f, r * 0.03f));
        dl.addNgonFilled(cx, cy, r * 0.09f, gc(FROST, a), 6);
    }
    /** Splash box of 256 * (size / 160) centred on (cx, cy). */
    public static void splash(ImDrawList dl, float cx, float cy, float size, float alpha, float progress) {
        float box = 256f * (size / 160f);
        mascot(dl, cx - box * 0.5f, cy - box * 0.5f, box, alpha);
    }

    /** Themed surfaces (panels, cards, the module menu): snowflakes slowly falling inside them. */
    public static void flakes(ImDrawList dl, float x, float y, float w, float h, float alpha) {
        if (alpha <= 0.01f || w < 24f || h < 24f) return;
        float s = SpectreWidgets.s(1f);
        int n = Math.max(3, Math.min(36, Math.round(w * h / (120f * 120f * s * s))));
        dl.pushClipRect(x, y, x + w, y + h, true);
        snowfall(dl, x, y, w, h, 0.45f * alpha, n, s * 0.8f, Float.floatToIntBits(w) ^ Float.floatToIntBits(h) * 31, false);
        dl.popClipRect();
    }

    /**
     * Falling snow in three depths: tiny far dots, mid snowflakes, and (when big is true) a few large glowing crystals up
     * close. Each flake sways, spins and loops from the top again. scale is the pixel size of one unit.
     */
    public static void snowfall(ImDrawList dl, float x, float y, float w, float h, float alpha, int count, float scale, int seed, boolean big) {
        if (alpha <= 0.01f || w <= 1f || h <= 1f) return;
        float t = seconds();
        for (int i = 0; i < count; i++) {
            int hsh = hash(i * 0x9E3779B9 + seed);
            float depth = ((hsh >>> 8) & 255) / 255f;                 // 0 = far, 1 = close
            if (!big && depth > 0.82f) depth *= 0.8f;
            float fx = ((hsh >>> 16) & 1023) / 1023f, phase = (hash(hsh) & 1023) / 1023f;
            float r = scale * (1.6f + depth * depth * (big ? 15f : 7f));
            float fall = scale * (18f + depth * 55f);                  // pixels per second
            float span = h + r * 4f;
            float py = y - r * 2f + ((phase * span + t * fall) % span);
            float sway = (float) Math.sin(t * (0.35f + depth * 0.5f) + phase * 6.28f) * scale * (8f + depth * 22f);
            float px = x + ((fx * w + sway + t * scale * 6f * depth) % (w + r * 2f) + w + r * 2f) % (w + r * 2f) - r;
            float a = alpha * (0.25f + 0.7f * depth);
            float turn = t * (0.15f + depth * 0.35f) * ((hsh & 1) == 0 ? 1f : -1f) + phase * 6.28f;
            if (depth < 0.38f) dl.addCircleFilled(px, py, Math.max(0.8f, r * 0.45f), gc(FROST, a * 0.8f), 8);
            else if (!big || depth < 0.86f) snowflake(dl, px, py, r, turn, gc(FROST, a), Math.max(1f, r * 0.13f));
            else crystal(dl, px, py, r, turn, a * 0.85f);
        }
    }

    /** Backdrop of the title screen and the loading screen: heavy snowfall of crystal snowflakes. */
    public static void backdropSnow(ImDrawList dl, float w, float h, float alpha) {
        float u = Math.min(w, h);
        snowfall(dl, 0f, 0f, w, h, alpha, 110, u / 720f, 0x51ed, true);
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

    /** Main menu: the snow is drawn by backdropSnow (after the backdrop picture), so nothing extra here. */
    public static void menu(ImDrawList dl, float w, float h) {}

    /** Well-mixed 32-bit hash (MurmurHash3 finaliser) so snowflakes scatter evenly instead of lining up. */
    public static int hash(int h) { h ^= h >>> 16; h *= 0x85ebca6b; h ^= h >>> 13; h *= 0xc2b2ae35; return h ^ (h >>> 16); }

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
    // is a glowing frost line, and a crystal snowflake spins at the progress head.
    private static float gaugeX0, gaugeX1, gaugeY;

    private static int gc(int argb, float alpha) { return SpectreWidgets.c(SpectreDraw.col(argb, alpha)); }

    private static float alphaOf(int col) { return ((col >>> 24) & 255) / 255f; }

    /** Track (was a faint line): a faint frost line plus a hollow snowflake outline waiting at the far end. */
    public static void gaugeTrack(ImDrawList dl, float x1, float y1, float x2, float y2, int col, float thick) {
        gaugeX0 = x1; gaugeX1 = x2; gaugeY = y1;
        float a = Math.min(1f, alphaOf(col) / 0.18f);
        float u = Math.max(0.6f, thick / 1.5f);
        dl.addLine(x1, y1, x2 - 16f * u, y1, gc(FROST, 0.16f * a), 2f * u);
        snowflake(dl, x2 - 6f * u, y1, 7f * u, seconds() * 0.05f, gc(FROST, 0.35f * a), Math.max(1f, 0.9f * u));
    }

    /** Filled part (was a bright line): a glowing ice line dusted with tiny flakes. */
    public static void gaugeFill(ImDrawList dl, float x1, float y1, float x2, float y2, int col, float thick) {
        float a = Math.max(0.35f, Math.min(1f, alphaOf(col)));
        float u = Math.max(0.6f, thick / 1.5f);
        float t = seconds();
        dl.addLine(x1, y1, x2, y1, gc(ICE, 0.25f * a), 6f * u);
        dl.addLine(x1, y1, x2, y1, gc(ICE, 0.9f * a), 2f * u);
        float step = 11f * u;
        int i = 0;
        for (float x = x1 + step * 0.5f; x < x2 - 14f * u; x += step, i++) {
            float py = y1 + ((i & 1) == 0 ? -4.5f : 4.5f) * u;
            snowflake(dl, x, py, 1.8f * u, t * 0.3f + i * 0.17f, gc(FROST, 0.7f * a), Math.max(1f, 0.45f * u));
        }
        // the goal flake fills in as loading finishes
        if (gaugeX1 > gaugeX0) {
            float p = Math.max(0f, Math.min(1f, (x2 - gaugeX0) / (gaugeX1 - gaugeX0)));
            if (p > 0.6f) crystal(dl, gaugeX1 - 6f * u, gaugeY, 7f * u, t * 0.05f, (p - 0.6f) / 0.4f * a);
        }
    }

    /** Progress head (was a small diamond): a glowing crystal snowflake spinning along the bar. */
    public static void gaugeHead(ImDrawList dl, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int col) {
        float cx = (x1 + x2 + x3 + x4) * 0.25f, cy = (y1 + y2 + y3 + y4) * 0.25f;
        float size = Math.max(Math.abs(x1 - x3), Math.abs(y2 - y4)) + Math.max(Math.abs(x2 - x4), Math.abs(y1 - y3));
        float u = Math.max(0.6f, size / 7f);
        float a = Math.max(0.35f, Math.min(1f, alphaOf(col)));
        if (gaugeX1 > gaugeX0) cx = Math.min(cx, gaugeX1 - 20f * u);
        crystal(dl, cx, cy, 9f * u, seconds() * 2.2f, a);
    }
}
