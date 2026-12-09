// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Spectre's OreSpec (seed ore prediction), rewritten for Minecraft 26.3. 26.2 read each ore's size, air-exposure
// discard chance and target blocks from a ConfiguredFeature's OreConfiguration; 26.3 removed configured features,
// so the placed feature now holds the ore feature itself (AbstractOreFeature). Everything else, including the
// placement reading and the sampling the simulation relies on, is the same as Spectre's. Target blocks are checked by
// testing the rules (kindOf), since 26.3 writes them as height rules instead of plain tags.
package net.spectre.client.util.seedscan;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
import net.minecraft.world.level.levelgen.feature.BlockReplacement;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;

public record OreSpec(String id, int step, int index, int order, int countMin, int countMax, int rarity,
                      boolean trapezoid, int yMin, int yMax, int plateau, int size, float discard, byte kind,
                      Set<Holder<Biome>> biomes) {
    private static final int[] STEPS = {
            GenerationStep.Decoration.UNDERGROUND_ORES.ordinal(),
            GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal()};

    public int reach() {
        return Mth.ceil((size / 16.0F * 2.0F + 1.0F) / 2.0F);
    }

    public int halfWidth() {
        return Mth.ceil(size / 8.0F) + reach();
    }

    public boolean drawsOnTerrain() {
        return discard > 0.0F && discard < 1.0F;
    }

    int sampleCount(WgRandom random) {
        if (rarity > 0) return random.nextFloat() < 1.0F / rarity ? 1 : 0;
        return countMin == countMax ? countMin : random.between(countMin, countMax);
    }

    int sampleY(WgRandom random) {
        if (yMin > yMax) return yMin;
        if (!trapezoid) return random.between(yMin, yMax);
        int k = yMax - yMin;
        if (plateau >= k) return random.between(yMin, yMax);
        int l = (k - plateau) / 2;
        int m = k - l;
        return yMin + random.between(0, m) + random.between(0, l);
    }

    boolean inBiome(Holder<Biome> biome) {
        return biomes == null || biomes.contains(biome);
    }

    @Override
    public String toString() {
        return id + "(" + step + ":" + index + ")";
    }

    static List<OreSpec> derive(List<FeatureSorter.StepFeatureData> steps, List<Holder<Biome>> biomes,
                                ChunkGenerator generator, Function<PlacedFeature, String> names, int minY, int maxY) {
        checkTags();
        List<OreSpec> specs = new ArrayList<>();
        for (int step : STEPS) {
            if (step >= steps.size()) continue;
            List<PlacedFeature> features = steps.get(step).features();
            for (int index = 0; index < features.size(); index++) {
                PlacedFeature placed = features.get(index);
                // 26.2 checked for Feature.ORE (the plain ore feature, not the scattered one): OreFeature in 26.3
                if (!(placed.feature().value() instanceof OreFeature ore)) continue;
                String id = names.apply(placed);
                Set<Holder<Biome>> carriers = Collections.newSetFromMap(new IdentityHashMap<>());
                for (Holder<Biome> biome : biomes)
                    if (generator.getBiomeGenerationSettings(biome).hasFeature(placed)) carriers.add(biome);
                specs.add(read(id, step, index, specs.size(), placed, ore,
                        carriers.size() == biomes.size() ? null : Set.copyOf(carriers), minY, maxY));
            }
        }
        return List.copyOf(specs);
    }

    private static OreSpec read(String id, int step, int index, int order, PlacedFeature placed, AbstractOreFeature ore,
                                Set<Holder<Biome>> biomes, int minY, int maxY) {
        List<PlacementModifier> mods = placed.placement();
        if (mods.size() != 4) throw unsupported(id, "placement " + mods.size() + " modifiers");
        JsonObject first = json(id, mods.get(0));
        int rarity = 0;
        int countMin;
        int countMax;
        switch (type(first)) {
            case "minecraft:count" -> {
                JsonElement count = first.get("count");
                if (count.isJsonPrimitive()) {
                    countMin = countMax = count.getAsInt();
                } else {
                    JsonObject provider = count.getAsJsonObject();
                    if (!type(provider).equals("minecraft:uniform")) throw unsupported(id, "count " + provider);
                    countMin = provider.get("min_inclusive").getAsInt();
                    countMax = provider.get("max_inclusive").getAsInt();
                }
            }
            case "minecraft:rarity_filter" -> {
                countMin = countMax = 1;
                rarity = first.get("chance").getAsInt();
            }
            default -> throw unsupported(id, "first modifier " + first);
        }
        if (!type(json(id, mods.get(1))).equals("minecraft:in_square")) throw unsupported(id, "second modifier");
        JsonObject range = json(id, mods.get(2));
        if (!type(range).equals("minecraft:height_range")) throw unsupported(id, "third modifier");
        if (!type(json(id, mods.get(3))).equals("minecraft:biome")) throw unsupported(id, "fourth modifier");
        JsonObject height = range.getAsJsonObject("height");
        boolean trapezoid = switch (type(height)) {
            case "minecraft:uniform" -> false;
            case "minecraft:trapezoid" -> true;
            default -> throw unsupported(id, "height " + height);
        };
        int plateau = height.has("plateau") ? height.get("plateau").getAsInt() : 0;
        int yMin = anchor(id, height.getAsJsonObject("min_inclusive"), minY, maxY);
        int yMax = anchor(id, height.getAsJsonObject("max_inclusive"), minY, maxY);
        return new OreSpec(id, step, index, order, countMin, countMax, rarity, trapezoid, yMin, yMax, plateau,
                ore.size(), ore.discardChanceOnAirExposure(), kindOf(id, ore, minY, maxY), biomes);
    }

    private static int anchor(String id, JsonObject anchor, int minY, int maxY) {
        if (anchor.has("absolute")) return anchor.get("absolute").getAsInt();
        if (anchor.has("above_bottom")) return minY + anchor.get("above_bottom").getAsInt();
        if (anchor.has("below_top")) return maxY - anchor.get("below_top").getAsInt();
        throw unsupported(id, "anchor " + anchor);
    }

    // the blocks Spectre's simulation lets an ore or stone blob replace: 26.2's base_stone_overworld, which was
    // also stone_ore_replaceables + deepslate_ore_replaceables
    private static final Block[] REPLACED = {Blocks.STONE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.TUFF, Blocks.DEEPSLATE};
    private static final Block[] KEPT = {Blocks.AIR, Blocks.WATER, Blocks.LAVA, Blocks.GRAVEL, Blocks.DIRT, Blocks.CLAY,
            Blocks.COAL_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.BEDROCK};

    // 26.3 builds ore targets from rules (tuff became height_specific_ore_replaceables with a height_match, so ores
    // in tuff turn into the stone or deepslate ore by height). Rather than matching tag names, ask each target rule
    // which blocks it takes at every height: the simulation is exact when that is the same set 26.2 used.
    private static byte kindOf(String id, AbstractOreFeature ore, int minY, int maxY) {
        byte kind = -1;
        for (BlockReplacement target : ore.targetStates()) {
            byte written = VBlock.of(target.state());
            if (written == 12 || written == 0 || (kind != -1 && kind != written)) throw unsupported(id, "writes " + target.state());
            kind = written;
        }
        if (kind == -1) throw unsupported(id, "no targets");
        RandomSource random = RandomSource.create(0L);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = minY; y <= maxY; y++) {
            pos.set(0, y, 0);
            for (Block block : REPLACED)
                if (!takes(ore, block, pos, random)) throw unsupported(id, "targets skip " + block + " at y " + y);
            for (Block block : KEPT)
                if (takes(ore, block, pos, random)) throw unsupported(id, "targets take " + block + " at y " + y);
        }
        return kind;
    }

    private static boolean takes(AbstractOreFeature ore, Block block, BlockPos pos, RandomSource random) {
        for (BlockReplacement target : ore.targetStates())
            if (target.target().test(block.defaultBlockState(), pos, random)) return true;
        return false;
    }

    static void checkTags() {
        expect(BlockTags.BASE_STONE_OVERWORLD, Blocks.STONE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.TUFF, Blocks.DEEPSLATE);
    }
    private static void expect(TagKey<Block> tag, Block... blocks) {
        Set<Block> want = Collections.newSetFromMap(new IdentityHashMap<>());
        Collections.addAll(want, blocks);
        Set<Block> have = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Holder<Block> holder : BuiltInRegistries.BLOCK.getTagOrEmpty(tag)) have.add(holder.value());
        if (!have.equals(want)) throw new IllegalStateException("block tag " + tag + " is not vanilla's: " + have);
    }

    private static JsonObject json(String id, PlacementModifier modifier) {
        try {
            return PlacementModifier.CODEC.encodeStart(JsonOps.INSTANCE, modifier).getOrThrow().getAsJsonObject();
        } catch (RuntimeException e) {
            throw unsupported(id, "modifier " + modifier + ": " + e.getMessage());
        }
    }

    private static String type(JsonObject object) {
        JsonElement type = object.get("type");
        return type == null ? "" : type.getAsString();
    }

    private static IllegalStateException unsupported(String id, String what) {
        return new IllegalStateException("feature " + id + " is not placed like a vanilla ore: " + what);
    }
}
