// Frost Client (new file, not part of Spectre): Entity Base Finder (Base Raid).
// Media Base Finder looks at blocks; this one looks at the entities players leave around their bases: item frames,
// armor stands, paintings, packed villagers (trading halls), tamed pets, name-tagged mobs, crowded animal pens,
// hopper/furnace/TNT minecarts, donkeys and llamas carrying chests, allays and display entities. Every second it scores
// each chunk from the entities your client can see; chunks at or over "Min Score" get the same see-through squares as
// Sus Chunk Finder and Media Base Finder, plus optional tracers, chime and a "Screen Alert" pop-up.
// It only reads entities the server already sent you; it sends nothing.
package net.spectre.client.module.impl.render;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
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
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.gui.ChallengeToast;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.FrostEsp;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.util.TracerEngine;

public final class EntityBaseFinderModule extends ClientModule {
    private static final SoundEvent CHIME = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.amethyst_block.chime"));
    private static final SoundEvent CRACK = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.glass.break"));
    private static final int STRONG = 0xFF2A2A, MID = 0xB34DFF, WEAK = 0x2E6BFF;
    private static final long CHIME_GAP_MS = 1500, ALERT_GAP_MS = 3000;

    // categories: index, display name (for the toast) and how much one entity is worth
    private static final int FRAMES = 0, STANDS = 1, PAINTINGS = 2, VILLAGERS = 3, PETS = 4, NAMED = 5, ANIMALS = 6,
            CARTS = 7, CHEST_CARTS = 8, CHESTED = 9, ALLAYS = 10, DISPLAYS = 11, N = 12;
    private static final String[] WHAT = {"item frames", "armor stands", "paintings", "villagers", "tamed pets",
            "named mobs", "penned animals", "minecarts", "chest minecarts", "chest donkeys/llamas", "allays", "display entities"};
    private static final int[] WORTH = {2, 3, 1, 2, 4, 3, 1, 2, 1, 3, 3, 1};
    /** Villages and natural herds have some of these; only the extra ones in a single chunk count. */
    private static final int[] FREE = {0, 0, 0, 3, 0, 0, 8, 0, 2, 0, 0, 0};

    private final BooleanSetting[] use = new BooleanSetting[N];
    private final NumberSetting minScore;
    private final ModeSetting height;
    private final NumberSetting alpha;
    private final BooleanSetting byStrength;
    private final ColorSetting color;
    private final BooleanSetting tracers;
    private final BooleanSetting tracerByStrength;
    private final ColorSetting tracerColor;
    private final BooleanSetting chime;
    private final BooleanSetting alert;

    private final Long2IntOpenHashMap found = new Long2IntOpenHashMap();
    private final Long2IntOpenHashMap foundY = new Long2IntOpenHashMap();
    private final LongOpenHashSet announced = new LongOpenHashSet();
    private ClientLevel lastLevel;
    private int ticks;
    private long lastChime, lastAlert;

    public EntityBaseFinderModule() {
        super("entity-base-finder", "Entity Base Finder",
                "Finds bases from the entities players leave around them: item frames, armor stands, trading halls, pets, farms...",
                ModuleCategory.BASE_RAID);
        String[] names = {"Item Frames", "Armor Stands", "Paintings", "Trading Halls", "Tamed Pets", "Named Mobs",
                "Animal Pens", "Hopper/Furnace/TNT Minecarts", "Chest Minecarts", "Chest Donkeys/Llamas", "Allays", "Display Entities"};
        String[] ids = {"frames", "armor-stands", "paintings", "villagers", "pets", "named-mobs", "animal-pens", "minecarts",
                "chest-minecarts", "chested-animals", "allays", "displays"};
        // chest minecarts are all over mineshafts and display entities fill server spawn hubs, so those start off
        boolean[] on = {true, true, true, true, true, true, true, true, false, true, true, false};
        for (int i = 0; i < N; i++) {
            use[i] = addSetting("find-" + ids[i], new BooleanSetting(names[i], on[i]));
            use[i].onChange(this::clear);
        }
        minScore = addSetting("min-score", new NumberSetting("Min Score", 10.0F, 1.0F, 100.0F));
        minScore.step(1.0F);
        minScore.onChange(this::clear);
        // new id: the old "Below Me" choice followed your height around; "Ground" is now the default for everyone
        height = addSetting("square-level", new ModeSetting("Square Height", "Ground", "Ground", "At My Feet", "At The Entities", "Sea Level"));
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
        clear();
        announced.clear();
        ticks = 19;
        on(TickEvent.TYPE, e -> tick());
        on(Render3DEvent.TYPE, this::render);
    }

    @Override
    protected void onDisable() {
        clear();
        announced.clear();
    }

    private void clear() {
        found.clear();
        foundY.clear();
    }

    private int category(Entity e) {
        if (e instanceof Player) return -1;
        if (e instanceof ItemFrame) return FRAMES;
        if (e instanceof ArmorStand) return STANDS;
        if (e instanceof Painting) return PAINTINGS;
        if (e instanceof Villager) return VILLAGERS;
        if (e instanceof TamableAnimal t && t.isTame()) return PETS;
        if (e instanceof AbstractChestedHorse h && h.hasChest()) return CHESTED;
        if (e instanceof Allay) return ALLAYS;
        if (e instanceof MinecartHopper || e instanceof MinecartFurnace || e instanceof MinecartTNT) return CARTS;
        if (e instanceof MinecartChest) return CHEST_CARTS;
        if (e instanceof Display) return DISPLAYS;
        if (e.hasCustomName()) return NAMED;
        if (e instanceof Animal) return ANIMALS;
        return -1;
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            lastLevel = level;
            clear();
            announced.clear();
        }
        if (level == null || mc.player == null || ++ticks < 20) return;
        ticks = 0;
        // count every entity the client can see, per chunk and per category
        Long2ObjectOpenHashMap<int[]> counts = new Long2ObjectOpenHashMap<>();
        Long2ObjectOpenHashMap<double[]> ys = new Long2ObjectOpenHashMap<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e == null || e.isRemoved() || e.getId() == PetModule.PET_ID) continue;   // never count your own Frost pet
            int c = category(e);
            if (c < 0 || !use[c].get()) continue;
            long k = ChunkPos.pack(Mth.floor(e.getX()) >> 4, Mth.floor(e.getZ()) >> 4);
            counts.computeIfAbsent(k, x -> new int[N])[c]++;
            double[] y = ys.computeIfAbsent(k, x -> new double[2]);
            y[0] += e.getY(); y[1]++;
        }
        int min = Math.round(minScore.get());
        Long2IntOpenHashMap now = new Long2IntOpenHashMap();
        long bestKey = 0; int bestScore = 0, bestWhy = 0, bestWhyCount = 0;
        for (Long2ObjectOpenHashMap.Entry<int[]> en : counts.long2ObjectEntrySet()) {
            int[] n = en.getValue();
            int score = 0, why = 0, whyPts = -1;
            for (int c = 0; c < N; c++) {
                int pts = Math.max(0, n[c] - FREE[c]) * WORTH[c];
                score += pts;
                if (pts > whyPts) { whyPts = pts; why = c; }
            }
            if (score < min) continue;
            long k = en.getLongKey();
            now.put(k, score);
            double[] y = ys.get(k);
            foundY.put(k, (int) Math.floor(y[0] / y[1]));
            if (announced.add(k) && score > bestScore) {
                bestScore = score; bestKey = k; bestWhy = why; bestWhyCount = n[why];
            }
        }
        found.clear();
        found.putAll(now);
        foundY.keySet().retainAll(now.keySet());
        if (bestScore > 0) {
            long t = System.currentTimeMillis();
            if (chime.get() && t - lastChime > CHIME_GAP_MS) {
                lastChime = t;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(CHIME, 0.62F, 1.0F));
                mc.getSoundManager().play(SimpleSoundInstance.forUI(CRACK, 0.5F, 0.55F));
            }
            if (alert.get() && t - lastAlert > ALERT_GAP_MS) {
                lastAlert = t;
                ChallengeToast.addOrUpdate(new ItemStack(Items.ITEM_FRAME), "Entity Base Found",
                        Component.literal(bestWhyCount + " " + WHAT[bestWhy] + " at " + ((ChunkPos.getX(bestKey) << 4) + 8)
                                + ", " + ((ChunkPos.getZ(bestKey) << 4) + 8)), false);
            }
        }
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
                    : height.is("At The Entities") ? foundY.get(key) - 0.98
                    : net.spectre.client.module.FrostSusChunk.groundY(level, x0, z0, feet - 0.98);
            float t = max > min ? (e.getIntValue() - min) / (float) (max - min) : 1.0F;
            int strength = t < 0.5F ? mix(WEAK, MID, t * 2.0F) : mix(MID, STRONG, (t - 0.5F) * 2.0F);
            if (tracers.get())
                FrostEsp.begin(this); TracerEngine.draw(new Vec3(x0 + 8, y, z0 + 8), ARGB.opaque(tracerByStrength.get() ? strength : tracerColor.argb())); FrostEsp.end();
            AABB box = new AABB(x0, y, z0, x0 + 16, y + 0.06, z0 + 16);
            if (event.frustum != null && !event.frustum.isVisible(box)) continue;
            int rgb = byStrength.get() ? strength : color.argb() & 0xFFFFFF;
            Gizmos.cuboid(box, GizmoStyle.strokeAndFill(ARGB.color(Math.min(255, a + 120), rgb), 1.5F, ARGB.color(a, rgb))).setAlwaysOnTop();
        }
    }
}
