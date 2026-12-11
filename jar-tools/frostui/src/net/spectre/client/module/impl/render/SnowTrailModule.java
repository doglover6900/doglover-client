// Frost Client (new file, not part of Spectre): the "Snow Trail" module.
// Leaves fading snowflakes on the ground where you walk (optionally other players too).
// The prints are client-side particles lying flat on the ground; the texture is
// assets/spectre/textures/particle/snow_print.png (painted by frostui/gen_frostpack.py).
package net.spectre.client.module.impl.render;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.NumberSetting;

public final class SnowTrailModule extends ClientModule {
    private static final Identifier SPRITE = Identifier.fromNamespaceAndPath("spectre", "snow_print");
    private static final double STEP = 0.6;    // blocks walked between prints
    private static final double SIDE = 0.14;   // left/right offset of each print

    private final ColorSetting color = addSetting("color", new ColorSetting("Color", 0xFF8A5A2B));
    private final NumberSetting duration = addSetting("duration", new NumberSetting("Duration", 5.0f, 1.0f, 15.0f).step(0.5f));
    private final NumberSetting size = addSetting("size", new NumberSetting("Size", 1.0f, 0.5f, 2.0f).step(0.1f));
    private final BooleanSetting others = addSetting("others", new BooleanSetting("Others", false));

    /** Per player: last print x, z and whether the next print is the left foot. */
    private final Map<Integer, double[]> walkers = new HashMap<>();
    private ClientLevel lastLevel;

    public SnowTrailModule() {
        super("snow_trail", "Snow Trail", "Leaves fading snowflakes on the ground where you walk.", ModuleCategory.VISUALS);
    }

    @Override
    protected void onEnable() {
        walkers.clear();
        on(TickEvent.TYPE, e -> tick());
    }

    @Override
    protected void onDisable() {
        walkers.clear();
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        if (level != lastLevel) { walkers.clear(); lastLevel = level; }
        if (others.get()) {
            for (AbstractClientPlayer p : level.players()) track(mc, level, p);
        } else {
            track(mc, level, mc.player);
        }
    }

    private void track(Minecraft mc, ClientLevel level, AbstractClientPlayer p) {
        double x = p.getX(), z = p.getZ();
        double[] w = walkers.get(p.getId());
        if (w == null) { walkers.put(p.getId(), new double[]{x, z, 0}); return; }
        double dx = x - w[0], dz = z - w[1];
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > 4) { w[0] = x; w[1] = z; return; }   // teleported
        if (dist < STEP) return;
        w[0] = x; w[1] = z;
        if (!p.onGround() || p.isSpectator() || p.isInWater() || p.isInvisible()) return;
        double nx = dx / dist, nz = dz / dist;           // walking direction
        boolean left = w[2] == 0;
        w[2] = left ? 1 : 0;
        double sx = -nz * (left ? SIDE : -SIDE), sz = nx * (left ? SIDE : -SIDE);
        TextureAtlasSprite sprite = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
        int life = Math.max(20, Math.round(duration.get() * 20));
        mc.particleEngine.add(new SnowPrint(level, x + sx, p.getY() + 0.015, z + sz, sprite,
                (float) (Math.atan2(nx, nz) + Math.PI), life, 0.16f * size.get(), color.rgb()));
    }

    /** One flat snowflake: no movement, fades out over the last third of its life. */
    static final class SnowPrint extends SingleQuadParticle {
        private final float yaw, size;

        SnowPrint(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite, float yaw, int life, float size, int rgb) {
            super(level, x, y, z, sprite);
            this.yaw = yaw; this.size = size;
            this.hasPhysics = false; this.gravity = 0; this.xd = 0; this.yd = 0; this.zd = 0;
            this.lifetime = life;
            setColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
            setAlpha(0.85f);
        }

        @Override
        public void tick() {
            xo = x; yo = y; zo = z;
            if (age++ >= lifetime) { remove(); return; }
            float left = 1f - (float) age / lifetime;
            setAlpha(0.85f * Math.min(1f, left * 3f));
        }

        @Override
        public float getQuadSize(float partialTick) { return size; }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            // Lie flat on the ground, toes pointing the way the player walked.
            return (q, camera, partialTick) -> q.rotationY(yaw).rotateX((float) (-Math.PI / 2));
        }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }
}
