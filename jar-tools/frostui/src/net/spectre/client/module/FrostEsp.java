// Frost Client (new file, not part of Spectre): tracer thickness and colour for every module that draws tracers.
// Spectre's TracerEngine drew every tracer exactly 1 pixel wide, which is almost invisible on a large fullscreen
// window (and with a white tracer colour). frostui/Patch.java makes each tracer module call init() at the end of its
// constructor, wraps its onRender3D in begin(this) / end(), and makes TracerEngine.draw/stem use width() instead of
// 1 pixel and pass their colour through color().
// Each module has its own "Tracer Width"; modules without a tracer colour option of their own also get
// "Custom Tracer Color" + "Tracer Color".
// This class lives in net.spectre.client.module so it can use ClientModule's protected addSetting.
package net.spectre.client.module;

import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.module.setting.Setting;

public final class FrostEsp {
    private static final class Opts {
        NumberSetting width;
        BooleanSetting custom;
        ColorSetting color;
    }

    private static final java.util.Map<ClientModule, Opts> opts = new java.util.IdentityHashMap<>();
    /** The module whose tracers are being drawn right now (null outside a tracer module's render). */
    private static Opts current;

    private FrostEsp() {}

    public static void init(ClientModule module) {
        if (opts.containsKey(module)) return;
        Opts o = new Opts();
        boolean hasColor = false;
        for (Setting s : module.settings()) {
            String id = s.id() == null ? "" : s.id().toLowerCase(java.util.Locale.ROOT);
            String name = s.name() == null ? "" : s.name().toLowerCase(java.util.Locale.ROOT);
            if (id.contains("tracer-color") || name.contains("tracer color")) hasColor = true;
        }
        o.width = module.addSetting("frost-tracer-width", new NumberSetting("Tracer Width", 2.5F, 1.0F, 6.0F));
        o.width.step(0.5F);
        if (!hasColor) {
            BooleanSetting custom = module.addSetting("frost-tracer-custom", new BooleanSetting("Custom Tracer Color", false));
            ColorSetting color = module.addSetting("frost-tracer-custom-color", new ColorSetting("Tracer Color", 0xFFFFFFFF));
            color.visibleWhen(custom::get);
            o.custom = custom;
            o.color = color;
        }
        opts.put(module, o);
    }

    /** Called before a module draws its tracers. */
    public static void begin(ClientModule module) {
        current = opts.get(module);
    }

    /** Called after a module has drawn its tracers. */
    public static void end() {
        current = null;
    }

    /** Tracer line width in screen pixels for the module drawing right now. */
    public static float width() {
        Opts o = current;
        return o == null ? 2.5F : Math.max(1.0F, o.width.get());
    }

    /** The tracer colour to draw: the module's custom colour if it is switched on, otherwise the module's own colour. */
    public static int color(int c) {
        Opts o = current;
        if (o == null || o.custom == null || !o.custom.get()) return c;
        return (c & 0xFF000000) | (o.color.argb() & 0x00FFFFFF);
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
