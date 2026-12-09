// Doglover Client addition (GPL-3.0-only, like Spectre). Draws the dog mascot in place of the
// ghost rig, and a dog-park backdrop inside the module workspace.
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

    /** Same box as the ghost: top-left (x, y), side length size. */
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

    /** Ghost splash used a box of 256 * (size / 160) centred on (cx, cy). */
    public static void splash(ImDrawList dl, float cx, float cy, float size, float alpha, float progress) {
        float box = 256f * (size / 160f);
        mascot(dl, cx - box * 0.5f, cy - box * 0.5f, box, alpha);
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
