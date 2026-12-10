// Doglover Client (new file, not part of Spectre): thicker ESP tracers.
// Spectre's TracerEngine drew every tracer exactly 1 pixel wide, which is almost invisible on a large fullscreen
// window (and with a white tracer colour). dogui/Patch.java makes EspModule call init() at the end of its
// constructor (adds the "Tracer Width" setting) and makes TracerEngine.draw/stem use width() instead of 1 pixel.
// This class lives in net.spectre.client.module so it can use ClientModule's protected addSetting.
package net.spectre.client.module;

import net.spectre.client.module.setting.NumberSetting;

public final class DogEsp {
    private static NumberSetting width;

    private DogEsp() {}

    public static void init(ClientModule module) {
        width = module.addSetting("dog-tracer-width", new NumberSetting("Tracer Width", 2.5F, 1.0F, 6.0F));
        width.step(0.5F);
    }

    /** Tracer line width in screen pixels (used for ESP tracers and the Tracers module's lines). */
    public static float width() {
        NumberSetting w = width;
        return w == null ? 2.5F : Math.max(1.0F, w.get());
    }
}
