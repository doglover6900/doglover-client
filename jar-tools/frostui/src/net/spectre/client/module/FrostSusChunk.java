// Frost Client (new file, not part of Spectre): extras for Spectre's Sus Chunk Finder.
// frostui/Patch.java makes SusChunkFinderModule call init() at the end of its constructor, tick() at the start of
// onTick and render() at the start of onRender3D, passing its map of flagged chunks ("visible").
//  - "Ice Chime": plays an icy chime when a newly flagged chunk shows up (optional).
//  - "Chunk Squares": draws every flagged chunk as a flat, see-through 16x16 square, red for the strongest
//    finds shading through purple to blue for the weakest (or one colour you pick), drawn through the ground.
//    Each square sits on the ground of its own chunk (or at your feet, or at sea level).
//  - "Tracers": a line from the middle of your screen to every flagged chunk.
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.module.setting.Setting;

public final class FrostSusChunk {
    private static final SoundEvent CHIME = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.amethyst_block.chime"));
    private static final SoundEvent CRACK = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.glass.break"));
    private static final long CHIME_GAP_MS = 1500;
    private static final int STRONG = 0xFF2A2A, MID = 0xB34DFF, WEAK = 0x2E6BFF;

    private static BooleanSetting chime;
    private static BooleanSetting alert;
    private static long lastAlert;
    private static final long ALERT_GAP_MS = 3000;
    private static BooleanSetting squares;
    private static ModeSetting height;
    private static BooleanSetting byStrength;
    private static ColorSetting color;
    private static NumberSetting alpha;
    private static BooleanSetting tracers;
    private static BooleanSetting tracerByStrength;
    private static ColorSetting tracerColor;

    private static final LongOpenHashSet known = new LongOpenHashSet();
    private static ClientLevel lastLevel;
    private static long lastChime;

    private FrostSusChunk() {}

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
        chime = module.addSetting("frost-chime", new BooleanSetting("Ice Chime", true));
        alert = module.addSetting("frost-screen-alert", new BooleanSetting("Screen Alert", true));
        squares = module.addSetting("frost-squares", new BooleanSetting("Chunk Squares", true));
        // new id: the old "Below Me" choice followed your height around; "Ground" is now the default for everyone
        height = module.addSetting("frost-square-level", new ModeSetting("Square Height", "Ground", "Ground", "At My Feet", "Sea Level"));
        alpha = module.addSetting("frost-square-alpha", new NumberSetting("Alpha", 80.0F, 10.0F, 255.0F));
        alpha.step(1.0F);
        byStrength = module.addSetting("frost-square-strength", new BooleanSetting("Color By Strength", true));
        color = module.addSetting("frost-square-color", new ColorSetting("Square Color", 0xFFFF2A2A));
        tracers = module.addSetting("frost-tracers", new BooleanSetting("Tracers", true));
        tracerByStrength = module.addSetting("frost-tracer-strength", new BooleanSetting("Tracer Color By Strength", true));
        tracerColor = module.addSetting("frost-tracer-color", new ColorSetting("Tracer Color", 0xFFFF2A2A));
        tracerByStrength.visibleWhen(() -> tracers.get());
        tracerColor.visibleWhen(() -> tracers.get() && !tracerByStrength.get());
        height.visibleWhen(() -> squares.get());
        alpha.visibleWhen(() -> squares.get());
        byStrength.visibleWhen(() -> squares.get());
        color.visibleWhen(() -> squares.get() && !byStrength.get());
        FrostEsp.init(module);   // Tracer Width
    }

    public static void tick(ClientModule module, Long2IntOpenHashMap visible) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            known.clear();
        }
        if (level == null || visible == null || chime == null) return;
        // the finder empties its map when it is switched off or rescans; chunks found again then chime again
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
            net.spectre.client.gui.ChallengeToast.addOrUpdate(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL),
                    "Sus Chunk Found", net.minecraft.network.chat.Component.literal("Chunk at "
                            + ((ChunkPos.getX(freshKey) << 4) + 8) + ", " + ((ChunkPos.getZ(freshKey) << 4) + 8)), false);
        }
        if (fresh && chime.get() && mc.player != null && now - lastChime > CHIME_GAP_MS) {
            lastChime = now;
            // an icy amethyst chime
            mc.getSoundManager().play(SimpleSoundInstance.forUI(CHIME, 0.62F, 1.0F));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(CRACK, 0.5F, 0.55F));
        }
    }

    private static int mix(int a, int b, float t) {
        return ARGB.color(0, Mth.lerpInt(t, (a >> 16) & 255, (b >> 16) & 255),
                Mth.lerpInt(t, (a >> 8) & 255, (b >> 8) & 255), Mth.lerpInt(t, a & 255, b & 255));
    }

    /**
     * The ground in a chunk: the median of five heightmap samples (so one tree or pillar doesn't lift the square),
     * or {@code fallback} when the chunk isn't loaded or the dimension has a roof (the Nether).
     */
    public static double groundY(ClientLevel level, int x0, int z0, double fallback) {
        if (level.dimension() == Level.NETHER || !level.hasChunk(x0 >> 4, z0 >> 4)) return fallback;
        int a = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0 + 8, z0 + 8);
        int b = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0 + 3, z0 + 3);
        int c = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0 + 12, z0 + 3);
        int d = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0 + 3, z0 + 12);
        int e = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x0 + 12, z0 + 12);
        int[] h = {a, b, c, d, e};
        java.util.Arrays.sort(h);
        return h[2] <= level.getMinY() ? fallback : h[2] + 0.02;
    }

    public static void render(ClientModule module, Long2IntOpenHashMap visible, Render3DEvent event) {
        if (squares == null || visible == null || visible.isEmpty()) return;
        boolean sq = squares.get(), tr = tracers.get();
        if (!sq && !tr) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        double feet = Math.floor(mc.player.getY());
        int a = Mth.clamp(Math.round(alpha.get()), 10, 255);
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (Long2IntMap.Entry e : visible.long2IntEntrySet()) {
            min = Math.min(min, e.getIntValue());
            max = Math.max(max, e.getIntValue());
        }
        int pick = color.argb();
        for (Long2IntMap.Entry e : visible.long2IntEntrySet()) {
            long key = e.getLongKey();
            int x0 = ChunkPos.getX(key) << 4;
            int z0 = ChunkPos.getZ(key) << 4;
            double y = height.is("Sea Level") ? level.getSeaLevel() - 0.98 : height.is("At My Feet") ? feet - 0.98 : groundY(level, x0, z0, feet - 0.98);
            float t = max > min ? (e.getIntValue() - min) / (float) (max - min) : 1.0F;
            int strength = t < 0.5F ? mix(WEAK, MID, t * 2.0F) : mix(MID, STRONG, (t - 0.5F) * 2.0F);
            // every flagged chunk gets its tracer (no distance cut-off, so far and corner chunks keep theirs)
            if (tr) { FrostEsp.begin(module); net.spectre.client.util.TracerEngine.draw(new Vec3(x0 + 8, y, z0 + 8), ARGB.opaque(tracerByStrength.get() ? strength : tracerColor.argb())); FrostEsp.end(); }
            if (!sq) continue;
            // a flat square over the whole chunk, a few pixels thick
            AABB box = new AABB(x0, y, z0, x0 + 16, y + 0.06, z0 + 16);
            if (event.frustum != null && !event.frustum.isVisible(box)) continue;
            int rgb = byStrength.get() ? strength : pick & 0xFFFFFF;
            // drawn on top of the world, so the squares show through the ground like a map overlay
            Gizmos.cuboid(box, GizmoStyle.strokeAndFill(ARGB.color(Math.min(255, a + 120), rgb), 1.5F, ARGB.color(a, rgb))).setAlwaysOnTop();
        }
    }
}