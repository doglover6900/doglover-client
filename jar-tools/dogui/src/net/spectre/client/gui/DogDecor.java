// Doglover Client addition (GPL-3.0-only, like Spectre). Draws the dog mascot, a dog-park
// backdrop inside the module workspace, and paw prints on themed panels. Nothing follows the
// mouse, so dragging panels and windows stays easy.
package net.spectre.client.gui;

import imgui.ImDrawList;

public final class DogDecor {
    private static final String MASCOT = "/assets/spectre/textures/gui/dog_mascot.png";
    private static final String WORKSPACE = "/assets/spectre/textures/gui/dog_workspace_bg.png";

    private DogDecor() {}

    private static float seconds() {
        float speed = GuiPalette.animationSpeed();
        if (speed <= 0f) return 0f;
        return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f * speed;
    }

    /** Top-left (x, y), side length size. */
    public static void mascot(ImDrawList dl, float x, float y, float size, float alpha) {
        if (alpha <= 0.01f || size <= 1f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(MASCOT);
        if (tex == null) return;
        float t = seconds();
        float bob = (float) Math.sin(t * 2.2) * size * 0.025f;
        float squash = (float) Math.sin(t * 4.4) * 0.015f;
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

    /** Faint paw prints on every themed surface. */
    public static void paws(ImDrawList dl, float x, float y, float w, float h, float alpha) {
        if (alpha <= 0.01f || w < 24f || h < 24f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(SpectreBrand.LOGO_RESOURCE);
        if (tex == null) return;
        float cell = SpectreWidgets.s(96f), paw = SpectreWidgets.s(24f);
        dl.pushClipRect(x, y, x + w, y + h, true);
        int r0 = (int) Math.floor(y / cell) - 1, r1 = (int) Math.floor((y + h) / cell) + 1;
        int c0 = (int) Math.floor(x / cell) - 1, c1 = (int) Math.floor((x + w) / cell) + 1;
        for (int r = r0; r <= r1; r++) {
            float off = (r & 1) == 0 ? 0f : cell * 0.5f;
            for (int c = c0; c <= c1; c++) {
                int hsh = (r * 73856093) ^ (c * 19349663);
                float jx = ((hsh >>> 3) & 15) / 15f - 0.5f, jy = ((hsh >>> 9) & 15) / 15f - 0.5f;
                float s = paw * (0.8f + ((hsh >>> 15) & 7) / 20f);
                float px = c * cell + off + jx * cell * 0.3f, py = r * cell + jy * cell * 0.3f;
                float a = 0.055f;
                if (px + s < x || py + s < y || px > x + w || py > y + h) continue;
                int col = SpectreWidgets.c(SpectreDraw.col(0xFFFFFFFF, a * alpha));
                dl.addImage((long) tex.id(), px, py, px + s, py + s, 0f, 0f, 1f, 1f, col);
            }
        }
        dl.popClipRect();
    }

    /** Main menu: paw prints drifting slowly up over the dog-park backdrop. */
    public static void menu(ImDrawList dl, float w, float h) {
        if (w <= 1f || h <= 1f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(SpectreBrand.LOGO_RESOURCE);
        float t = seconds(), u = Math.min(w, h);
        if (tex != null) {
            for (int i = 0; i < 16; i++) {
                int hsh = i * 73856093 ^ 0x5bd1e995;
                float fx = ((hsh >>> 4) & 1023) / 1023f, speed = 0.018f + ((hsh >>> 14) & 15) / 15f * 0.022f;
                float phase = ((hsh >>> 20) & 255) / 255f;
                float life = (phase + t * speed) % 1f;            // 0 = bottom, 1 = top
                float s = u * (0.026f + ((hsh >>> 9) & 7) / 7f * 0.02f);
                float px = fx * w + (float) Math.sin(t * 0.6f + i) * u * 0.02f;
                float py = h * (1.05f - life * 1.15f);
                float a = 0.16f * (float) Math.sin(Math.PI * life);
                dl.addImage((long) tex.id(), px - s * 0.5f, py - s * 0.5f, px + s * 0.5f, py + s * 0.5f, 0f, 0f, 1f, 1f,
                        SpectreWidgets.c(SpectreDraw.col(0xFFFFF1DC, Math.min(0.45f, a))));
            }
        }
    }

    /** HUD cards: warm amber trim with a small paw badge in the top-right corner. */
    public static void hudCard(ImDrawList dl, float x, float y, float w, float h, float rounding, float alpha) {
        if (alpha <= 0.01f || w < 12f || h < 12f) return;
        int top = SpectreWidgets.c(SpectreDraw.col(0xFFFFB347, 0.16f * alpha)), clear = SpectreWidgets.c(SpectreDraw.col(0xFFFFB347, 0f));
        float band = Math.min(h, Math.max(6f, h * 0.45f));
        dl.pushClipRect(x, y, x + w, y + h, true);
        dl.addRectFilledMultiColor(x, y, x + w, y + band, top, top, clear, clear);
        dl.popClipRect();
        dl.addRect(x, y, x + w, y + h, SpectreWidgets.c(SpectreDraw.col(0xFFFFB347, 0.38f * alpha)), rounding, 0, Math.max(1f, SpectreWidgets.s(1.2f)));
        ThemeImages.Texture tex = SpectreDraw.texture(SpectreBrand.LOGO_RESOURCE);
        if (tex != null && h >= 18f) {
            float s = Math.min(h * 0.42f, SpectreWidgets.s(13f)), m = Math.max(2f, s * 0.35f);
            dl.addImage((long) tex.id(), x + w - m - s, y + m, x + w - m, y + m + s, 0f, 0f, 1f, 1f,
                    SpectreWidgets.c(SpectreDraw.col(0xFFFFD9A0, 0.55f * alpha)));
        }
    }

    // ---- Loading gauge (LoadingScreens.draw: dogui/Patch.java swaps its two addLine calls and the addQuadFilled head
    // for the three methods below, with the same arguments). A dog bone waits at the end of the bar, the filled part is
    // a trail of paw prints, and a running dog at the progress head chases the bone.
    private static float gaugeX0, gaugeX1, gaugeY;

    private static int gc(int argb, float alpha) { return SpectreWidgets.c(SpectreDraw.col(argb, alpha)); }

    private static float alphaOf(int col) { return ((col >>> 24) & 255) / 255f; }

    /** Track (was a faint line): faint dotted path plus the bone at the far end. */
    public static void gaugeTrack(ImDrawList dl, float x1, float y1, float x2, float y2, int col, float thick) {
        gaugeX0 = x1; gaugeX1 = x2; gaugeY = y1;
        float a = Math.min(1f, alphaOf(col) / 0.18f);
        float u = Math.max(0.6f, thick / 1.5f);
        for (float x = x1; x < x2 - 16f * u; x += 6f * u)
            dl.addCircleFilled(x, y1, 0.9f * u, gc(0xFFFFE0B0, 0.22f * a));
        float t = seconds();
        float wob = (float) Math.sin(t * 5.0) * 1.2f * u;
        bone(dl, x2 - 9f * u, y1 - 1.5f * u + wob, u * 1.3f, a);
    }

    /** Filled part (was a bright line): paw prints from the start to the progress head. */
    public static void gaugeFill(ImDrawList dl, float x1, float y1, float x2, float y2, int col, float thick) {
        float a = Math.max(0.35f, Math.min(1f, alphaOf(col)));
        float u = Math.max(0.6f, thick / 1.5f);
        ThemeImages.Texture tex = SpectreDraw.texture(SpectreBrand.LOGO_RESOURCE);
        float step = 9f * u, s = 5.2f * u;
        int i = 0;
        for (float x = x1 + step * 0.5f; x < x2 - 14f * u; x += step, i++) {
            float py = y1 + ((i & 1) == 0 ? -1.8f : 1.8f) * u;
            if (tex != null)
                dl.addImage((long) tex.id(), x - s * 0.5f, py - s * 0.5f, x + s * 0.5f, py + s * 0.5f, 0f, 0f, 1f, 1f, gc(0xFFFFB347, 0.9f * a));
            else
                dl.addCircleFilled(x, py, s * 0.4f, gc(0xFFFFB347, 0.9f * a));
        }
    }

    /** Progress head (was a small diamond): a running dog chasing the bone. */
    public static void gaugeHead(ImDrawList dl, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, int col) {
        float cx = (x1 + x2 + x3 + x4) * 0.25f, cy = (y1 + y2 + y3 + y4) * 0.25f;
        float size = Math.max(Math.abs(x1 - x3), Math.abs(y2 - y4)) + Math.max(Math.abs(x2 - x4), Math.abs(y1 - y3));
        float u = Math.max(0.6f, size / 7f) * 1.1f;
        float a = Math.max(0.35f, Math.min(1f, alphaOf(col)));
        // keep the dog behind the bone
        if (gaugeX1 > gaugeX0) cx = Math.min(cx, gaugeX1 - 30f * u);
        dog(dl, cx, cy + 4f * u, u, a);
    }

    private static void bone(ImDrawList dl, float cx, float cy, float u, float a) {
        int fill = gc(0xFFFFF4E0, a), edge = gc(0xFF8A5A2E, 0.9f * a);
        float hl = 6.5f * u, r = 2.6f * u, h = 1.7f * u;
        for (int pass = 0; pass < 2; pass++) {
            float g = pass == 0 ? 0.9f * u : 0f;
            int c = pass == 0 ? edge : fill;
            dl.addRectFilled(cx - hl - g, cy - h - g, cx + hl + g, cy + h + g, c, h);
            dl.addCircleFilled(cx - hl, cy - r * 0.75f, r + g, c);
            dl.addCircleFilled(cx - hl, cy + r * 0.75f, r + g, c);
            dl.addCircleFilled(cx + hl, cy - r * 0.75f, r + g, c);
            dl.addCircleFilled(cx + hl, cy + r * 0.75f, r + g, c);
        }
    }

    /** Side view of a running golden dog facing right; (cx, cy) is where its paws touch the bar. */
    private static void dog(ImDrawList dl, float cx, float cy, float u, float a) {
        float t = seconds() * 1.0f;
        float ph = t * 13f;
        float bob = Math.abs((float) Math.sin(ph)) * 1.6f * u;
        float by = cy - bob;
        int fur = gc(0xFFD89A4A, a), dark = gc(0xFFA8692A, a), cream = gc(0xFFF3D9A6, a), ink = gc(0xFF2A1A10, a);
        float leg = 6.5f * u, lw = 1.9f * u;
        // far legs (darker), then tail, body, near legs, head
        legPair(dl, cx + 5f * u, by - 7f * u, leg, lw, ph + 1.2f, dark);
        legPair(dl, cx - 6f * u, by - 7f * u, leg, lw, ph + 2.6f, dark);
        float wag = (float) Math.sin(t * 22f) * 2.2f * u;
        dl.addLine(cx - 9f * u, by - 11.5f * u, cx - 14f * u, by - 16.5f * u + wag, fur, 2.2f * u);
        dl.addRectFilled(cx - 10f * u, by - 14.5f * u, cx + 8f * u, by - 6f * u, fur, 4.2f * u);
        dl.addRectFilled(cx - 2f * u, by - 9f * u, cx + 7f * u, by - 6f * u, cream, 2.5f * u);
        legPair(dl, cx + 5f * u, by - 7f * u, leg, lw, ph, fur);
        legPair(dl, cx - 6f * u, by - 7f * u, leg, lw, ph + 1.4f, fur);
        float hx = cx + 9.5f * u, hy = by - 15.5f * u;
        dl.addCircleFilled(hx, hy, 4.3f * u, fur);
        dl.addRectFilled(hx + 1.5f * u, hy - 0.8f * u, hx + 7.2f * u, hy + 3.0f * u, cream, 1.8f * u);
        dl.addCircleFilled(hx + 7.0f * u, hy - 0.1f * u, 1.25f * u, ink);
        dl.addCircleFilled(hx + 1.6f * u, hy - 1.6f * u, 0.85f * u, ink);
        dl.addCircleFilled(hx + 4.0f * u, hy + 3.6f * u + bob * 0.3f, 1.1f * u, gc(0xFFE86A7A, a));
        float ear = (float) Math.sin(ph) * 1.2f * u;
        dl.addTriangleFilled(hx - 2.8f * u, hy - 3.0f * u, hx + 0.2f * u, hy - 3.8f * u, hx - 3.8f * u + ear, hy + 3.4f * u, dark);
    }

    private static void legPair(ImDrawList dl, float x, float y, float len, float w, float phase, int col) {
        float sw = (float) Math.sin(phase) * 0.75f;
        float ex = x + (float) Math.sin(sw) * len, ey = y + (float) Math.cos(sw) * len;
        dl.addLine(x, y, ex, ey, col, w);
        dl.addCircleFilled(ex + w * 0.3f, ey, w * 0.65f, col);
    }

    /** Dog-park artwork filling the module workspace frame. */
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
