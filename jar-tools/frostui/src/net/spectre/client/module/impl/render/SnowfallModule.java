// Frost Client (new file, not part of Spectre): the "Snowfall" module.
// Gentle client-side snow falling around you from the sky, in every biome and any weather. Flakes only fall where the sky
// is open (unless Only Outdoors is off) and melt away when they reach the ground. Uses the snowflake sprite
// assets/spectre/textures/particle/snow_print.png (painted by frostui/gen_frostpack.py).
package net.spectre.client.module.impl.render;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.NumberSetting;

public final class SnowfallModule extends ClientModule {
    private static final Identifier SPRITE = Identifier.fromNamespaceAndPath("spectre", "snow_print");
    private static final float RADIUS = 20f;

    private final NumberSetting density = addSetting("density", new NumberSetting("Density", 4.0f, 1.0f, 10.0f).step(1.0f));
    private final NumberSetting size = addSetting("size", new NumberSetting("Size", 1.0f, 0.5f, 2.0f).step(0.1f));
    private final NumberSetting speed = addSetting("speed", new NumberSetting("Fall Speed", 1.0f, 0.3f, 2.0f).step(0.1f));
    private final NumberSetting wind = addSetting("wind", new NumberSetting("Wind", 0.3f, 0.0f, 1.0f).step(0.05f));
    private final ColorSetting color = addSetting("color", new ColorSetting("Color", 0xFFF4FAFF));
    private final BooleanSetting outdoors = addSetting("outdoors", new BooleanSetting("Only Outdoors", true));

    private final Random random = new Random();

    public SnowfallModule() {
        super("snowfall", "Snowfall", "Gentle snow falls from the sky around you, in any biome. Only you can see it.", ModuleCategory.VISUALS);
    }

    @Override
    public boolean enabledByDefault() { return true; }

    @Override
    protected void onEnable() {
        on(TickEvent.TYPE, e -> tick());
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        if (level == null || p == null || mc.isPaused()) return;
        if (!level.dimensionType().hasSkyLight()) return;   // no snow in the Nether or the End
        TextureAtlasSprite sprite = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
        int count = Math.round(density.get() * 3f);
        float windX = wind.get() * 0.06f, windZ = wind.get() * 0.025f;
        for (int i = 0; i < count; i++) {
            double x = p.getX() + (random.nextDouble() * 2 - 1) * RADIUS;
            double z = p.getZ() + (random.nextDouble() * 2 - 1) * RADIUS;
            double y = p.getY() + 6 + random.nextDouble() * 12;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            if (outdoors.get() && y < ground + 1) continue;          // a roof or a mountain is in the way
            if (!outdoors.get()) ground = Math.min(ground, (int) Math.floor(p.getY()) - 1);
            float fall = (0.035f + random.nextFloat() * 0.03f) * speed.get();
            float s = (0.035f + random.nextFloat() * 0.05f) * size.get();
            mc.particleEngine.add(new Flake(level, x, y, z, sprite, fall, windX, windZ, ground, s, color.rgb(), random.nextFloat() * 6.28f));
        }
    }

    /** One falling snowflake that sways as it falls and fades out when it lands. */
    static final class Flake extends SingleQuadParticle {
        private final float fall, windX, windZ, size, phase;
        private final double ground;
        private int landed = -1;

        Flake(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite, float fall, float windX, float windZ,
              double ground, float size, int rgb, float phase) {
            super(level, x, y, z, sprite);
            this.fall = fall; this.windX = windX; this.windZ = windZ; this.ground = ground; this.size = size; this.phase = phase;
            this.hasPhysics = false; this.gravity = 0; this.xd = 0; this.yd = 0; this.zd = 0;
            this.lifetime = 400;
            setColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
            setAlpha(0f);
        }

        @Override
        public void tick() {
            xo = x; yo = y; zo = z;
            if (age++ >= lifetime) { remove(); return; }
            if (landed >= 0) {   // resting on the ground: fade out over one second
                if (++landed > 20) { remove(); return; }
                setAlpha(0.9f * (1f - landed / 20f));
                return;
            }
            float sway = (float) Math.sin(age * 0.08f + phase);
            x += windX + sway * 0.012f;
            z += windZ + (float) Math.cos(age * 0.06f + phase) * 0.01f;
            y -= fall;
            if (y <= ground + 0.02) { y = ground + 0.02; landed = 0; }
            setAlpha(0.9f * Math.min(1f, age / 12f));
        }

        @Override
        public float getQuadSize(float partialTick) { return size; }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }
}
