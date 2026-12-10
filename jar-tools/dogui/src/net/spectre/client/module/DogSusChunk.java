// Doglover Client (new file, not part of Spectre): extras for Spectre's Sus Chunk Finder.
// dogui/Patch.java makes SusChunkFinderModule call init() at the end of its constructor, tick() at the start of
// onTick and render() at the start of onRender3D, passing its map of flagged chunks ("visible").
//  - "Dark Bark": plays a deep dog bark when a newly flagged chunk shows up (optional).
//  - "Chunk Squares": draws every flagged chunk as a flat, see-through 16x16 square, red for the strongest
//    finds shading through purple to blue for the weakest (or one colour you pick), drawn through the ground.
//    The square follows you a few blocks below your feet (or sits at your feet, or at sea level).
//  - Default settings: Simulation Distance 4, Sensitivity 1; kelp, vine and bee-nest clues off.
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
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.module.setting.Setting;

public final class DogSusChunk {
    private static final SoundEvent BARK = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("entity.wolf_big.ambient"));
    private static final SoundEvent GROWL = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("entity.wolf_big.growl"));
    private static final long BARK_GAP_MS = 1500;
    private static final int STRONG = 0xFF2A2A, MID = 0xB34DFF, WEAK = 0x2E6BFF;

    private static BooleanSetting bark;
    private static BooleanSetting alert;
    private static long lastAlert;
    private static final long ALERT_GAP_MS = 3000;
    private static BooleanSetting squares;
    private static ModeSetting height;
    private static BooleanSetting byStrength;
    private static ColorSetting color;
    private static NumberSetting alpha;

    private static final LongOpenHashSet known = new LongOpenHashSet();
    private static ClientLevel lastLevel;
    private static long lastBark;

    private DogSusChunk() {}

    public static void init(ClientModule module) {
        // default settings (before the module's defaults are captured, so a saved config still wins)
        for (Setting s : module.settings()) {
            String id = s.id();
            if (id == null) continue;
            if (s instanceof NumberSetting n) {
                if (id.equals("spread-radius")) n.set(4.0F);
                else if (id.equals("packet-sensitivity")) n.set(1.0F);
            } else if (s instanceof BooleanSetting b) {
                if (id.equals("clue-kelp") || id.equals("clue-vines") || id.equals("clue-bees")) b.set(false);
            }
        }
        bark = module.addSetting("dog-bark", new BooleanSetting("Dark Bark", true));
        alert = module.addSetting("dog-screen-alert", new BooleanSetting("Screen Alert", true));
        squares = module.addSetting("dog-squares", new BooleanSetting("Chunk Squares", true));
        height = module.addSetting("dog-square-height", new ModeSetting("Square Height", "Below Me", "Below Me", "At My Feet", "Sea Level"));
        alpha = module.addSetting("dog-square-alpha", new NumberSetting("Alpha", 80.0F, 10.0F, 255.0F));
        alpha.step(1.0F);
        byStrength = module.addSetting("dog-square-strength", new BooleanSetting("Color By Strength", true));
        color = module.addSetting("dog-square-color", new ColorSetting("Square Color", 0xFFFF2A2A));
        height.visibleWhen(() -> squares.get());
        alpha.visibleWhen(() -> squares.get());
        byStrength.visibleWhen(() -> squares.get());
        color.visibleWhen(() -> squares.get() && !byStrength.get());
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
        long freshKey = 0;
        for (LongIterator it = visible.keySet().iterator(); it.hasNext(); ) {
            long k = it.nextLong();
            if (known.add(k)) { fresh = true; freshKey = k; }
        }
        long now = System.currentTimeMillis();
        if (fresh && alert.get() && mc.player != null && now - lastAlert > ALERT_GAP_MS) {
            lastAlert = now;
            // a small pop-up in the corner of the screen with where the chunk is
            net.spectre.client.gui.ChallengeToast.addOrUpdate(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE),
                    "Sus Chunk Found", net.minecraft.network.chat.Component.literal("Chunk at "
                            + ((ChunkPos.getX(freshKey) << 4) + 8) + ", " + ((ChunkPos.getZ(freshKey) << 4) + 8)), false);
        }
        if (fresh && bark.get() && mc.player != null && now - lastBark > BARK_GAP_MS) {
            lastBark = now;
            // a deep (slowed-down) big-wolf bark over a low growl
            mc.getSoundManager().play(SimpleSoundInstance.forUI(BARK, 0.62F, 1.0F));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(GROWL, 0.5F, 0.55F));
        }
    }

    private static int mix(int a, int b, float t) {
        return ARGB.color(0, Mth.lerpInt(t, (a >> 16) & 255, (b >> 16) & 255),
                Mth.lerpInt(t, (a >> 8) & 255, (b >> 8) & 255), Mth.lerpInt(t, a & 255, b & 255));
    }

    public static void render(ClientModule module, Long2IntOpenHashMap visible, Render3DEvent event) {
        if (squares == null || !squares.get() || visible == null || visible.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        double range = (mc.options.getEffectiveRenderDistance() + 1) * 16.0;
        double feet = Math.floor(mc.player.getY());
        double y = height.is("Sea Level") ? level.getSeaLevel() - 0.98 : height.is("At My Feet") ? feet - 0.98 : feet - 6.0;
        int a = Mth.clamp(Math.round(alpha.get()), 10, 255);
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        if (byStrength.get()) {
            for (Long2IntMap.Entry e : visible.long2IntEntrySet()) {
                min = Math.min(min, e.getIntValue());
                max = Math.max(max, e.getIntValue());
            }
        }
        int pick = color.argb();
        for (Long2IntMap.Entry e : visible.long2IntEntrySet()) {
            long key = e.getLongKey();
            int x0 = ChunkPos.getX(key) << 4;
            int z0 = ChunkPos.getZ(key) << 4;
            double dx = x0 + 8 - eye.x, dz = z0 + 8 - eye.z;
            if (dx * dx + dz * dz > range * range) continue;
            // a flat square over the whole chunk, a few pixels thick
            AABB box = new AABB(x0, y, z0, x0 + 16, y + 0.06, z0 + 16);
            if (event.frustum != null && !event.frustum.isVisible(box)) continue;
            int rgb;
            if (byStrength.get()) {
                float t = max > min ? (e.getIntValue() - min) / (float) (max - min) : 1.0F;
                rgb = t < 0.5F ? mix(WEAK, MID, t * 2.0F) : mix(MID, STRONG, (t - 0.5F) * 2.0F);
            } else {
                rgb = pick & 0xFFFFFF;
            }
            // drawn on top of the world, so the squares show through the ground like a map overlay
            Gizmos.cuboid(box, GizmoStyle.strokeAndFill(ARGB.color(Math.min(255, a + 120), rgb), 1.5F, ARGB.color(a, rgb))).setAlwaysOnTop();
        }
    }
}
