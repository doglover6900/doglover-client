// Doglover Client (new file, not part of Spectre): thicker ESP tracers.
// Spectre's TracerEngine drew every tracer exactly 1 pixel wide, which is almost invisible on a large fullscreen
// window (and with a white tracer colour). dogui/Patch.java makes EspModule call init() at the end of its
// constructor (adds the "Tracer Width" setting) and makes TracerEngine.draw/stem use width() instead of 1 pixel.
// This class lives in net.spectre.client.module so it can use ClientModule's protected addSetting.
package net.spectre.client.module;

import net.spectre.client.module.setting.NumberSetting;

public final class DogEsp {
    // Every module with tracers gets its own "Tracer Width" slider; they all control the same line width, so moving
    // one moves the others.
    private static final java.util.List<NumberSetting> widths = new java.util.ArrayList<>();
    private static float current = -1F;
    private static boolean syncing;

    private DogEsp() {}

    public static void init(ClientModule module) {
        NumberSetting w = module.addSetting("dog-tracer-width", new NumberSetting("Tracer Width", 2.5F, 1.0F, 6.0F));
        w.step(0.5F);
        widths.add(w);
        w.onChange(() -> {
            if (syncing) return;
            syncing = true;
            try {
                current = w.get();
                for (NumberSetting o : widths) if (o != w && o.get() != current) o.set(current);
            } finally {
                syncing = false;
            }
        });
    }

    /** Tracer line width in screen pixels, used by every module's tracers. */
    public static float width() {
        float c = current;
        if (c < 0F) c = widths.isEmpty() ? 2.5F : widths.get(0).get();
        return Math.max(1.0F, c);
    }

    /**
     * Whether tracers may draw while this screen is open. Spectre only allowed the chat screen, so every tracer
     * (ESP, Tracers, Storage ESP, Xray, finders...) vanished while the module menu or HUD editor was open, which
     * made them look broken while you turned them on. Patch.java calls this from TracerEngine.beginFrame.
     */
    public static boolean screenOk(Object screen) {
        return screen instanceof net.minecraft.client.gui.screens.ChatScreen
                || screen instanceof net.spectre.client.gui.ImGuiScreen
                || screen instanceof net.spectre.client.gui.HudEditorScreen;
    }
}
