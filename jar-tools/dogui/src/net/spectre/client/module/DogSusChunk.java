// Doglover Client (new file, not part of Spectre): extras for Spectre's Sus Chunk Finder.
// dogui/Patch.java makes SusChunkFinderModule call init() at the end of its constructor, tick() at the start of
// onTick and render() at the start of onRender3D, passing its map of flagged chunks ("visible").
//  - "Dark Bark": plays a deep dog bark when a newly flagged chunk shows up (optional).
//  - "Highlight Chunks": fills every flagged chunk completely, the whole 16x16 column from the bottom of the
//    world to the build limit, with outlined edges (optional, colour adjustable).
// This class lives in net.spectre.client.module so it can use ClientModule's protected addSetting.
package net.spectre.client.module;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;

public final class DogSusChunk {
    private static final SoundEvent BARK = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("entity.wolf_big.ambient"));
    private static final SoundEvent GROWL = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("entity.wolf_big.growl"));
    private static final long BARK_GAP_MS = 1500;

    private static BooleanSetting bark;
    private static BooleanSetting highlight;
    private static ColorSetting color;

    private static final LongOpenHashSet known = new LongOpenHashSet();
    private static ClientLevel lastLevel;
    private static long lastBark;

    private DogSusChunk() {}

    public static void init(ClientModule module) {
        bark = module.addSetting("dog-bark", new BooleanSetting("Dark Bark", true));
        highlight = module.addSetting("dog-highlight", new BooleanSetting("Highlight Chunks", true));
        color = module.addSetting("dog-highlight-color", new ColorSetting("Chunk Color", 0x55FF7A2E));
        color.visibleWhen(() -> highlight.get());
    }

    public static void tick(ClientModule module, Long2IntOpenHashMap visible) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            known.clear();
        }
        if (level == null || visible == null || bark == null) return;
        // the finder empties its map when it is switched off or rescans; chunks found again then bark again
        if (visible.isEmpty()) known.clear();
        boolean fresh = false;
        for (LongIterator it = visible.keySet().iterator(); it.hasNext(); ) if (known.add(it.nextLong())) fresh = true;
        long now = System.currentTimeMillis();
        if (fresh && bark.get() && mc.player != null && now - lastBark > BARK_GAP_MS) {
            lastBark = now;
            // a deep (slowed-down) big-wolf bark over a low growl
            mc.getSoundManager().play(SimpleSoundInstance.forUI(BARK, 0.62F, 1.0F));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(GROWL, 0.5F, 0.55F));
        }
    }

    public static void render(ClientModule module, Long2IntOpenHashMap visible, Render3DEvent event) {
        if (highlight == null || !highlight.get() || visible == null || visible.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        int argb = color.argb();
        int fill = ARGB.color(Math.max(24, Math.min(160, ARGB.alpha(argb))), argb);
        int stroke = ARGB.color(230, argb);
        GizmoStyle style = GizmoStyle.strokeAndFill(stroke, 2.0F, fill);
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        double range = (mc.options.getEffectiveRenderDistance() + 1) * 16.0;
        int minY = level.getMinY();
        int maxY = level.getMaxY() + 1;
        for (Long2IntMap.Entry e : visible.long2IntEntrySet()) {
            long key = e.getLongKey();
            int x0 = ChunkPos.getX(key) << 4;
            int z0 = ChunkPos.getZ(key) << 4;
            double dx = x0 + 8 - eye.x, dz = z0 + 8 - eye.z;
            if (dx * dx + dz * dz > range * range) continue;
            // the whole chunk: bottom of the world to the build limit
            AABB box = new AABB(x0, minY, z0, x0 + 16, maxY, z0 + 16);
            if (event.frustum != null && !event.frustum.isVisible(box)) continue;
            Gizmos.cuboid(box, style);
        }
    }
}
