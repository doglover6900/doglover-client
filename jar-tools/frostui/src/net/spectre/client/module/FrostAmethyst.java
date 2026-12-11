// Frost Client (new file, not part of Spectre): "Min Growth" for Amethyst Bypass.
// Spectre's Amethyst Bypass picked up every amethyst bud (small, medium, large) and, in Light mode, every bud glow.
// frostui/Patch.java makes AmethystBypassModule call init() at the end of its constructor and swaps its isBud /
// isBudLight checks for bud() / budLight() below, so you can choose how grown a bud has to be before it's shown.
// Bud glow (block light) in vanilla: small bud 1, medium 2, large 4, full cluster 5.
package net.spectre.client.module;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.spectre.client.module.setting.ModeSetting;

public final class FrostAmethyst {
    private static final String ANY = "Any";
    private static final String MEDIUM = "Medium+";
    private static final String LARGE = "Large+";
    private static final String CLUSTER = "Full Cluster";
    private static ModeSetting growth;

    private FrostAmethyst() {}

    public static void init(ClientModule module) {
        growth = module.addSetting("frost-min-growth", new ModeSetting("Min Growth", ANY, ANY, MEDIUM, LARGE, CLUSTER));
        // rescan with the new choice
        growth.onChange(() -> {
            try {
                java.lang.reflect.Method m = module.getClass().getDeclaredMethod("restart");
                m.setAccessible(true);
                m.invoke(module);
            } catch (ReflectiveOperationException ignored) {
            }
        });
    }

    /** 0 = any bud (Spectre's behaviour), 1 = medium and up, 2 = large and up, 3 = full clusters only. */
    private static int level() {
        ModeSetting g = growth;
        if (g == null) return 0;
        String s = g.get();
        return CLUSTER.equals(s) ? 3 : LARGE.equals(s) ? 2 : MEDIUM.equals(s) ? 1 : 0;
    }

    /** Replaces AmethystBypassModule.isBud (Bypass mode: bud blocks leaking through anti-xray). */
    public static boolean bud(BlockState state) {
        Block b = state.getBlock();
        switch (level()) {
            case 0: return b == Blocks.SMALL_AMETHYST_BUD || b == Blocks.MEDIUM_AMETHYST_BUD || b == Blocks.LARGE_AMETHYST_BUD;
            case 1: return b == Blocks.MEDIUM_AMETHYST_BUD || b == Blocks.LARGE_AMETHYST_BUD || b == Blocks.AMETHYST_CLUSTER;
            case 2: return b == Blocks.LARGE_AMETHYST_BUD || b == Blocks.AMETHYST_CLUSTER;
            default: return b == Blocks.AMETHYST_CLUSTER;
        }
    }

    /** Replaces AmethystBypassModule.isBudLight (Light mode: the glow a hidden bud gives off). */
    public static boolean budLight(int light) {
        if (light != 1 && light != 2 && light != 4 && light != 5) return false;
        switch (level()) {
            case 0: return true;
            case 1: return light >= 2;
            case 2: return light >= 4;
            default: return light == 5;
        }
    }
}
