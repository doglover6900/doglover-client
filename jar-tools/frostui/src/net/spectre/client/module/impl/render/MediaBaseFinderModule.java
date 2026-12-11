// Frost Client (new file, not part of Spectre): Media Base Finder (Base Raid).
// Scans the chunks your client has loaded for the blocks people build bases out of (concrete, quartz, glass, deepslate
// tiles, shulker boxes, ender chests, beacons...). A chunk with enough of the blocks you picked is drawn the same way as
// Frost's Sus Chunk Finder: a flat see-through 16x16 square shown through the ground, red for the chunks with the
// most blocks shading through purple to blue for the fewest. Optional tracers, chime and toast.
// It only reads chunks the server already sent you; it sends nothing.
package net.spectre.client.module.impl.render;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.event.impl.BlockUpdateEvent;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.gui.ChallengeToast;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.FrostEsp;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BlockColorListSetting;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.util.TracerEngine;

public final class MediaBaseFinderModule extends ClientModule {
    /** Blocks picked by default: popular base-building blocks that do not generate in the world on their own. */
    static final List<String> POPULAR = List.of(
            // concrete, every colour
            "minecraft:white_concrete", "minecraft:light_gray_concrete", "minecraft:gray_concrete", "minecraft:black_concrete",
            "minecraft:brown_concrete", "minecraft:red_concrete", "minecraft:orange_concrete", "minecraft:yellow_concrete",
            "minecraft:lime_concrete", "minecraft:green_concrete", "minecraft:cyan_concrete", "minecraft:light_blue_concrete",
            "minecraft:blue_concrete", "minecraft:purple_concrete", "minecraft:magenta_concrete", "minecraft:pink_concrete",
            // quartz
            "minecraft:quartz_block", "minecraft:smooth_quartz", "minecraft:quartz_bricks", "minecraft:quartz_pillar",
            "minecraft:chiseled_quartz_block", "minecraft:quartz_stairs", "minecraft:quartz_slab",
            "minecraft:smooth_quartz_stairs", "minecraft:smooth_quartz_slab",
            // glass
            "minecraft:glass", "minecraft:tinted_glass", "minecraft:white_stained_glass", "minecraft:light_gray_stained_glass",
            "minecraft:gray_stained_glass", "minecraft:black_stained_glass", "minecraft:light_blue_stained_glass",
            "minecraft:cyan_stained_glass",
            // modern builds
            "minecraft:smooth_stone", "minecraft:smooth_stone_slab", "minecraft:polished_andesite", "minecraft:polished_andesite_slab",
            "minecraft:polished_andesite_stairs", "minecraft:polished_diorite", "minecraft:polished_granite",
            "minecraft:polished_deepslate_slab", "minecraft:polished_deepslate_stairs", "minecraft:deepslate_tile_slab",
            "minecraft:deepslate_tile_stairs", "minecraft:mud_bricks", "minecraft:packed_mud",
            "minecraft:stripped_spruce_log", "minecraft:stripped_dark_oak_log", "minecraft:stripped_oak_log",
            "minecraft:stripped_birch_log", "minecraft:stripped_cherry_log", "minecraft:stripped_mangrove_log",
            "minecraft:white_terracotta", "minecraft:cyan_terracotta",
            // lights
            "minecraft:ochre_froglight", "minecraft:verdant_froglight", "minecraft:pearlescent_froglight",
            "minecraft:redstone_lamp",
            // storage and valuables
            "minecraft:ender_chest", "minecraft:shulker_box", "minecraft:white_shulker_box", "minecraft:light_gray_shulker_box",
            "minecraft:gray_shulker_box", "minecraft:black_shulker_box", "minecraft:brown_shulker_box", "minecraft:red_shulker_box",
            "minecraft:orange_shulker_box", "minecraft:yellow_shulker_box", "minecraft:lime_shulker_box",
            "minecraft:green_shulker_box", "minecraft:cyan_shulker_box", "minecraft:light_blue_shulker_box",
            "minecraft:blue_shulker_box", "minecraft:purple_shulker_box", "minecraft:magenta_shulker_box",
            "minecraft:pink_shulker_box", "minecraft:beacon", "minecraft:diamond_block", "minecraft:emerald_block",
            "minecraft:netherite_block", "minecraft:iron_block", "minecraft:gold_block", "minecraft:lapis_block", "minecraft:redstone_block", "minecraft:enchanting_table",
            "minecraft:anvil", "minecraft:respawn_anchor", "minecraft:lodestone", "minecraft:conduit", "minecraft:crafter",
            "minecraft:observer", "minecraft:hopper", "minecraft:comparator");

    private static final SoundEvent CHIME = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.amethyst_block.chime"));
    private static final SoundEvent CRACK = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.glass.break"));
    private static final int STRONG = 0xFF2A2A, MID = 0xB34DFF, WEAK = 0x2E6BFF;
    private static final long SCAN_BUDGET_NANOS = 2_000_000L;
    private static final long CHIME_GAP_MS = 1500;

    private final BlockColorListSetting blocks;
    private final NumberSetting minBlocks;
    private final NumberSetting minY;
    private final NumberSetting weight;
    /** Rare, valuable blocks: each one counts as "Valuable Block Weight" blocks toward Min Blocks. */
    static final Set<String> VALUABLE = Set.of("minecraft:netherite_block", "minecraft:diamond_block", "minecraft:emerald_block",
            "minecraft:gold_block", "minecraft:lapis_block", "minecraft:beacon", "minecraft:ender_chest", "minecraft:conduit",
            "minecraft:respawn_anchor", "minecraft:shulker_box", "minecraft:white_shulker_box", "minecraft:light_gray_shulker_box",
            "minecraft:gray_shulker_box", "minecraft:black_shulker_box", "minecraft:brown_shulker_box", "minecraft:red_shulker_box",
            "minecraft:orange_shulker_box", "minecraft:yellow_shulker_box", "minecraft:lime_shulker_box", "minecraft:green_shulker_box",
            "minecraft:cyan_shulker_box", "minecraft:light_blue_shulker_box", "minecraft:blue_shulker_box",
            "minecraft:purple_shulker_box", "minecraft:magenta_shulker_box", "minecraft:pink_shulker_box");
    private final ModeSetting height;
    private final NumberSetting alpha;
    private final BooleanSetting byStrength;
    private final ColorSetting color;
    private final BooleanSetting tracers;
    private final BooleanSetting tracerByStrength;
    private final ColorSetting tracerColor;
    private final BooleanSetting chime;
    private final BooleanSetting alert;

    /** Chunk -> number of picked blocks in it (only chunks at or over Min Blocks). */
    private final Long2IntOpenHashMap found = new Long2IntOpenHashMap();
    /** Chunk -> average Y of the picked blocks in it (for Square Height "At The Blocks"). */
    private final Long2IntOpenHashMap foundY = new Long2IntOpenHashMap();
    private final LongOpenHashSet announced = new LongOpenHashSet();
    private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
    private final LongOpenHashSet queued = new LongOpenHashSet();
    private final LongOpenHashSet dirty = new LongOpenHashSet();
    private Set<Block> picked = Set.of();
    private ClientLevel lastLevel;
    private int lastCenterX = Integer.MIN_VALUE, lastCenterZ;
    private long lastChime;
    private int sweepTicks;

    public MediaBaseFinderModule() {
        super("media-base-finder", "Media Base Finder",
                "Finds chunks full of popular base-building blocks and highlights them like Sus Chunk Finder.", ModuleCategory.BASE_RAID);
        blocks = addSetting("blocks", BlockColorListSetting.blockList("Blocks", POPULAR));
        blocks.onChange(this::rescan);
        minBlocks = addSetting("min-blocks", new NumberSetting("Min Blocks", 24.0F, 1.0F, 512.0F));
        minBlocks.step(1.0F);
        minBlocks.onChange(this::rescan);
        weight = addSetting("valuable-weight", new NumberSetting("Valuable Block Weight", 8.0F, 1.0F, 32.0F));
        weight.step(1.0F);
        weight.onChange(this::rescan);
        minY = addSetting("min-y", new NumberSetting("Ignore Below Y", -64.0F, -64.0F, 320.0F));
        minY.step(1.0F);
        minY.onChange(this::rescan);
        // new id: the old "Below Me" choice followed your height around; "Ground" is now the default for everyone
        height = addSetting("square-level", new ModeSetting("Square Height", "Ground", "Ground", "At My Feet", "At The Blocks", "Sea Level"));
        alpha = addSetting("square-alpha", new NumberSetting("Alpha", 80.0F, 10.0F, 255.0F));
        alpha.step(1.0F);
        byStrength = addSetting("square-strength", new BooleanSetting("Color By Strength", true));
        color = addSetting("square-color", new ColorSetting("Square Color", 0xFFFF2A2A));
        color.visibleWhen(() -> !byStrength.get());
        tracers = addSetting("tracers", new BooleanSetting("Tracers", true));
        tracerByStrength = addSetting("tracer-strength", new BooleanSetting("Tracer Color By Strength", true));
        tracerByStrength.visibleWhen(tracers::get);
        tracerColor = addSetting("tracer-color", new ColorSetting("Tracer Color", 0xFFFF2A2A));
        tracerColor.visibleWhen(() -> tracers.get() && !tracerByStrength.get());
        FrostEsp.init(this);
        chime = addSetting("chime", new BooleanSetting("Ice Chime", true));
        alert = addSetting("screen-alert", new BooleanSetting("Screen Alert", true));
    }

    @Override
    protected void onEnable() {
        rescan();
        on(TickEvent.TYPE, e -> tick());
        on(Render3DEvent.TYPE, this::render);
        on(BlockUpdateEvent.TYPE, this::blockUpdate);
    }

    @Override
    protected void onDisable() {
        found.clear();
        foundY.clear();
        announced.clear();
        queue.clear();
        queued.clear();
        dirty.clear();
    }

    private void rescan() {
        found.clear();
        foundY.clear();
        queue.clear();
        queued.clear();
        dirty.clear();
        picked = new HashSet<>(blocks.enabledBlocks());
        lastCenterX = Integer.MIN_VALUE;
    }

    private void blockUpdate(BlockUpdateEvent e) {
        if (e.pos == null) return;
        Block a = e.oldState == null ? null : e.oldState.getBlock(), b = e.newState == null ? null : e.newState.getBlock();
        if (picked.contains(a) || picked.contains(b)) dirty.add(ChunkPos.pack(e.pos.getX() >> 4, e.pos.getZ() >> 4));
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            rescan();
            announced.clear();
        }
        if (level == null || mc.player == null || picked.isEmpty()) return;
        int cx = mc.player.getBlockX() >> 4, cz = mc.player.getBlockZ() >> 4;
        int radius = mc.options.getEffectiveRenderDistance() + 1;
        // forget chunks that are now out of range (the client unloaded them)
        if (cx != lastCenterX || cz != lastCenterZ || ++sweepTicks >= 100) {
            sweepTicks = 0;
            lastCenterX = cx; lastCenterZ = cz;
            for (LongIterator it = found.keySet().iterator(); it.hasNext(); ) {
                long k = it.nextLong();
                if (Math.abs(ChunkPos.getX(k) - cx) > radius || Math.abs(ChunkPos.getZ(k) - cz) > radius) {
                    it.remove();
                    foundY.remove(k);
                }
            }
            // queue every loaded chunk in range nearest first; chunks scanned before are scanned again (blocks change)
            if (queue.isEmpty()) {
                for (int r = 0; r <= radius; r++)
                    for (int dx = -r; dx <= r; dx++)
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                            long k = ChunkPos.pack(cx + dx, cz + dz);
                            if (queued.add(k)) queue.enqueue(k);
                        }
            }
        }
        for (LongIterator it = dirty.iterator(); it.hasNext(); ) {
            long k = it.nextLong();
            if (queued.add(k)) queue.enqueue(k);
        }
        dirty.clear();
        long start = System.nanoTime();
        boolean fresh = false;
        int newest = 0;
        while (!queue.isEmpty() && System.nanoTime() - start < SCAN_BUDGET_NANOS) {
            long k = queue.dequeueLong();
            queued.remove(k);
            LevelChunk chunk = level.getChunkSource().getChunk(ChunkPos.getX(k), ChunkPos.getZ(k), ChunkStatus.FULL, false);
            if (chunk == null) {
                found.remove(k);
                foundY.remove(k);
                continue;
            }
            int[] res = scan(level, chunk);
            if (res[0] >= Math.round(minBlocks.get())) {
                found.put(k, res[0]);
                foundY.put(k, res[1]);
                if (announced.add(k)) {
                    fresh = true;
                    if (res[0] > newest) {
                        newest = res[0];
                        if (alert.get())
                            ChallengeToast.addOrUpdate(new ItemStack(Items.SNOWBALL), "Media Base Found",
                                    Component.literal("Score " + res[0] + " at " + ((ChunkPos.getX(k) << 4) + 8) + ", " + ((ChunkPos.getZ(k) << 4) + 8)), false);
                    }
                }
            } else {
                found.remove(k);
                foundY.remove(k);
            }
        }
        long now = System.currentTimeMillis();
        if (fresh && chime.get() && now - lastChime > CHIME_GAP_MS) {
            lastChime = now;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(CHIME, 0.62F, 1.0F));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(CRACK, 0.5F, 0.55F));
        }
    }

    /** Returns {picked block count, their average Y}. Uses each section's palette counts, so it is quick. */
    private int[] scan(ClientLevel level, LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        int lowest = Math.round(minY.get());
        int total = 0;
        long ySum = 0;
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection s = sections[i];
            if (s == null || s.hasOnlyAir()) continue;
            int bottom = level.getSectionYFromSectionIndex(i) << 4;
            if (bottom + 15 < lowest) continue;
            if (!s.maybeHas(st -> picked.contains(st.getBlock()))) continue;
            int[] n = {0};
            int w = Math.max(1, Math.round(weight.get()));
            s.getStates().count((BlockState st, int c) -> {
                Block b = st.getBlock();
                if (picked.contains(b)) n[0] += VALUABLE.contains(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString()) ? c * w : c;
            });
            total += n[0];
            ySum += (long) n[0] * (bottom + 8);
        }
        return new int[] {total, total > 0 ? (int) (ySum / total) : 0};
    }

    private static int mix(int a, int b, float t) {
        return ARGB.color(0, Mth.lerpInt(t, (a >> 16) & 255, (b >> 16) & 255),
                Mth.lerpInt(t, (a >> 8) & 255, (b >> 8) & 255), Mth.lerpInt(t, a & 255, b & 255));
    }

    private void render(Render3DEvent event) {
        if (found.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        double feet = Math.floor(mc.player.getY());
        int a = Mth.clamp(Math.round(alpha.get()), 10, 255);
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (Long2IntMap.Entry e : found.long2IntEntrySet()) {
            min = Math.min(min, e.getIntValue());
            max = Math.max(max, e.getIntValue());
        }
        for (Long2IntMap.Entry e : found.long2IntEntrySet()) {
            long key = e.getLongKey();
            int x0 = ChunkPos.getX(key) << 4;
            int z0 = ChunkPos.getZ(key) << 4;
            double y = height.is("Sea Level") ? level.getSeaLevel() - 0.98
                    : height.is("At My Feet") ? feet - 0.98
                    : height.is("At The Blocks") ? foundY.get(key) - 0.98
                    : net.spectre.client.module.FrostSusChunk.groundY(level, x0, z0, feet - 0.98);
            float t = max > min ? (e.getIntValue() - min) / (float) (max - min) : 1.0F;
            int strength = t < 0.5F ? mix(WEAK, MID, t * 2.0F) : mix(MID, STRONG, (t - 0.5F) * 2.0F);
            if (tracers.get())
                FrostEsp.begin(this); TracerEngine.draw(new Vec3(x0 + 8, y, z0 + 8), ARGB.opaque(tracerByStrength.get() ? strength : tracerColor.argb())); FrostEsp.end();
            AABB box = new AABB(x0, y, z0, x0 + 16, y + 0.06, z0 + 16);
            if (event.frustum != null && !event.frustum.isVisible(box)) continue;
            int rgb = byStrength.get() ? strength : color.argb() & 0xFFFFFF;
            // a flat see-through square over the whole chunk, drawn on top so it shows through the ground
            Gizmos.cuboid(box, GizmoStyle.strokeAndFill(ARGB.color(Math.min(255, a + 120), rgb), 1.5F, ARGB.color(a, rgb))).setAlwaysOnTop();
        }
    }
}
