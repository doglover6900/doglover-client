// Doglover Client addition (GPL-3.0-only, like Spectre). Draws the dog mascot, a dog-park
// backdrop inside the module workspace, and paw prints on themed panels. Everything reacts
// smoothly to the mouse: the backdrop drifts, a warm glow follows the cursor, paw prints glide
// out of its way, and the dog leans toward it.
package net.spectre.client.gui;

import imgui.ImDrawList;
import imgui.ImGui;

public final class DogDecor {
    private static final String MASCOT = "/assets/spectre/textures/gui/dog_mascot.png";
    private static final String WORKSPACE = "/assets/spectre/textures/gui/dog_workspace_bg.png";

    private static int frame = -1;
    private static long lastNanos;
    private static float mx, my, sx, sy; // raw and smoothed mouse position
    private static boolean mouseOk, seeded;

    private DogDecor() {}

    private static float seconds() {
        float speed = GuiPalette.animationSpeed();
        if (speed <= 0f) return 0f;
        return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f * speed;
    }

    private static boolean animated() { return GuiPalette.animationSpeed() > 0f; }

    /** Reads the mouse once per ImGui frame and eases a smoothed copy toward it. */
    private static void mouse() {
        int f = ImGui.getFrameCount();
        if (f == frame) return;
        frame = f;
        float x = ImGui.getIO().getMousePosX(), y = ImGui.getIO().getMousePosY();
        mouseOk = x > -10000f && y > -10000f && !Float.isNaN(x) && !Float.isNaN(y);
        if (!mouseOk) return;
        mx = x; my = y;
        long now = System.nanoTime();
        float dt = seeded ? Math.min(0.1f, (now - lastNanos) / 1e9f) : 1f;
        lastNanos = now;
        float k = !animated() || !seeded ? 1f : 1f - (float) Math.exp(-dt * 7.0);
        sx += (mx - sx) * k; sy += (my - sy) * k;
        seeded = true;
    }

    private static float displayW() { return Math.max(1f, ImGui.getIO().getDisplaySizeX()); }
    private static float displayH() { return Math.max(1f, ImGui.getIO().getDisplaySizeY()); }

    /** Top-left (x, y), side length size. */
    public static void mascot(ImDrawList dl, float x, float y, float size, float alpha) {
        if (alpha <= 0.01f || size <= 1f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(MASCOT);
        if (tex == null) return;
        mouse();
        float t = seconds();
        float bob = (float) Math.sin(t * 2.2) * size * 0.025f;
        float squash = (float) Math.sin(t * 4.4) * 0.015f;
        float cx = x + size * 0.5f, cy = y + size * 0.5f + bob;
        if (mouseOk && animated()) { // lean a little toward the cursor
            float dx = sx - cx, dy = sy - cy, d = (float) Math.sqrt(dx * dx + dy * dy) + 1f;
            float lean = Math.min(1f, d / (size * 3f)) * size * 0.05f;
            cx += dx / d * lean; cy += dy / d * lean;
        }
        float hw = size * 0.5f * (1f + squash), hh = size * 0.5f * (1f - squash);
        int col = SpectreWidgets.c(SpectreDraw.col(0xFFFFFFFF, alpha));
        dl.addImage((long) tex.id(), cx - hw, cy - hh, cx + hw, cy + hh, 0f, 0f, 1f, 1f, col);
    }

    /** Splash box of 256 * (size / 160) centred on (cx, cy). */
    public static void splash(ImDrawList dl, float cx, float cy, float size, float alpha, float progress) {
        float box = 256f * (size / 160f);
        mascot(dl, cx - box * 0.5f, cy - box * 0.5f, box, alpha);
    }

    /** Faint paw prints on every themed surface; prints near the cursor glide away from it and light up. */
    public static void paws(ImDrawList dl, float x, float y, float w, float h, float alpha) {
        if (alpha <= 0.01f || w < 24f || h < 24f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(SpectreBrand.LOGO_RESOURCE);
        if (tex == null) return;
        mouse();
        float cell = SpectreWidgets.s(96f), paw = SpectreWidgets.s(24f), reach = SpectreWidgets.s(150f), push = SpectreWidgets.s(22f);
        boolean react = mouseOk && animated();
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
                if (react) {
                    float dx = px + s * 0.5f - sx, dy = py + s * 0.5f - sy, d = (float) Math.sqrt(dx * dx + dy * dy) + 0.001f;
                    if (d < reach) {
                        float k = 1f - d / reach; k = k * k * (3f - 2f * k);
                        px += dx / d * push * k; py += dy / d * push * k;
                        a += 0.14f * k;
                    }
                }
                if (px + s < x || py + s < y || px > x + w || py > y + h) continue;
                int col = SpectreWidgets.c(SpectreDraw.col(0xFFFFFFFF, a * alpha));
                dl.addImage((long) tex.id(), px, py, px + s, py + s, 0f, 0f, 1f, 1f, col);
            }
        }
        dl.popClipRect();
    }

    /** Dog-park artwork filling the module workspace frame; drifts with the mouse, with a warm glow at the cursor. */
    public static void workspace(ImDrawList dl, float x, float y, float w, float h, float alpha) {
        if (alpha <= 0.01f || w <= 1f || h <= 1f) return;
        ThemeImages.Texture tex = SpectreDraw.texture(WORKSPACE);
        if (tex == null || tex.width() <= 0 || tex.height() <= 0) return;
        mouse();
        float ia = (float) tex.width() / tex.height(), ra = w / h;
        float u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f;
        if (ia > ra) { float k = ra / ia; u0 = (1f - k) * 0.5f; u1 = u0 + k; }
        else { float k = ia / ra; v0 = (1f - k) * 0.5f; v1 = v0 + k; }
        // zoom in 6% so there is room to drift, then shift opposite to the cursor
        float zu = (u1 - u0) * 0.03f, zv = (v1 - v0) * 0.03f;
        u0 += zu; u1 -= zu; v0 += zv; v1 -= zv;
        if (mouseOk && animated()) {
            float nx = Math.max(-1f, Math.min(1f, (sx / displayW()) * 2f - 1f));
            float ny = Math.max(-1f, Math.min(1f, (sy / displayH()) * 2f - 1f));
            u0 -= nx * zu; u1 -= nx * zu; v0 -= ny * zv; v1 -= ny * zv;
        }
        int col = SpectreWidgets.c(SpectreDraw.col(0xFFFFFFFF, alpha));
        dl.addImageRounded((long) tex.id(), x, y, x + w, y + h, u0, v0, u1, v1, col, 18f, 0);
        if (mouseOk && sx > x && sy > y && sx < x + w && sy < y + h) { // soft amber glow under the cursor
            dl.pushClipRect(x, y, x + w, y + h, true);
            float R = SpectreWidgets.s(170f);
            for (int i = 6; i >= 1; i--) {
                float rr = R * i / 6f;
                dl.addCircleFilled(sx, sy, rr, SpectreWidgets.c(SpectreDraw.col(0xFFFFB347, 0.022f * alpha)), 40);
            }
            dl.popClipRect();
        }
    }
}
