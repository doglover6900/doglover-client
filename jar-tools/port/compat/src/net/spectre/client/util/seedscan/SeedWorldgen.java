// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Spectre's SeedWorldgen (seed ore prediction: regenerates a world's terrain from its seed), rewritten for
// Minecraft 26.3. What changed:
//  - the worldgen registries come from VanillaRegistries.createWorldLookup() (26.3 removed configured features
//    and carvers, so Spectre's hand-picked registry list no longer exists);
//  - 26.3 builds noise, surface and carvers in one step (buildTerrain), which replaces Spectre's own carver loop;
//  - biomes are looked up through 26.3's BiomeResolver.
// Its public methods are the same as Spectre's, so the rest of the predictor is unchanged.
package net.spectre.client.util.seedscan;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.IdMap;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

public final class SeedWorldgen {
    public static final int MIN_Y = -64;
    public static final int HEIGHT = 384;
    public static final int MAX_Y = 319;
    private static final int MIN_QUART = -16;
    private static final int QUARTS_Y = 96;
    private static final int MAX_STORED_BIOMES = 4096;
    private static final Set<ResourceKey<Biome>> TALL_TREES = Set.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE,
            Biomes.SPARSE_JUNGLE, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.MANGROVE_SWAMP);
    // the vanilla worldgen registries never change, so they are built once
    private static volatile HolderLookup.Provider vanilla;

    public final long seed;
    final NoiseBasedChunkGenerator generator;
    final RandomState randomState;
    final MultiNoiseBiomeSource biomeSource;
    final NoiseGeneratorSettings settings;
    private final BiomeResolver noiseBiomes;
    private final List<OreSpec> specs;
    private final PalettedContainerFactory containers;
    private final StructureManager noStructures;
    private final LevelHeightAccessor height = LevelHeightAccessor.create(MIN_Y, HEIGHT);
    private final Map<Long, short[]> storedBiomes = new ConcurrentHashMap<>();
    private final List<Holder<Biome>> biomeIds;
    private final Map<Holder<Biome>, Integer> biomeIndex = new IdentityHashMap<>();
    private final BiomeManager biomeManager;

    private static HolderLookup.Provider vanilla() {
        HolderLookup.Provider lookup = vanilla;
        if (lookup == null) {
            synchronized (SeedWorldgen.class) {
                lookup = vanilla;
                if (lookup == null) vanilla = lookup = VanillaRegistries.createWorldLookup();
            }
        }
        return lookup;
    }

    private SeedWorldgen(long seed) {
        this.seed = seed;
        HolderLookup.Provider lookup = vanilla();
        Holder<NoiseGeneratorSettings> settingsHolder = lookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        settings = settingsHolder.value();
        randomState = RandomState.create(lookup.lookupOrThrow(Registries.NOISE), seed, settings);
        biomeSource = MultiNoiseBiomeSource.createFromPreset(
                lookup.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        generator = new NoiseBasedChunkGenerator(biomeSource, settingsHolder);
        noiseBiomes = biomeSource.createUncachedResolver(randomState);

        List<Holder<Biome>> biomes = List.copyOf(biomeSource.possibleBiomes());
        List<FeatureSorter.StepFeatureData> steps = FeatureSorter.buildFeaturesPerStep(biomes,
                holder -> generator.getBiomeGenerationSettings(holder).features(), true);
        Map<PlacedFeature, String> names = new IdentityHashMap<>();
        lookup.lookupOrThrow(Registries.PLACED_FEATURE).listElements()
                .forEach(reference -> names.put(reference.value(), reference.key().identifier().getPath()));
        specs = OreSpec.derive(steps, biomes, generator, placed -> names.getOrDefault(placed, "?"), MIN_Y, MAX_Y);

        Holder<Biome> plains = lookup.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
        List<Holder<Biome>> ids = new ArrayList<>(biomes);
        if (!ids.contains(plains)) ids.add(plains);
        biomeIds = List.copyOf(ids);
        for (int i = 0; i < biomeIds.size(); i++) biomeIndex.put(biomeIds.get(i), i);

        containers = new PalettedContainerFactory(Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY),
                Blocks.AIR.defaultBlockState(), null, Strategy.createForBiomes(listIds(ids)), plains, null);
        noStructures = new StructureManager(emptyLevel(containers, height), new WorldOptions(seed, false, false), null);
        biomeManager = new BiomeManager(this::storedBiome, BiomeManager.obfuscateSeed(seed));
    }

    public static SeedWorldgen create(long seed) {
        return new SeedWorldgen(seed);
    }

    public List<OreSpec> specs() {
        return specs;
    }

    public int treeAllowance(int chunkX, int chunkZ) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = (chunkX + dx << 4) + 8;
                int z = (chunkZ + dz << 4) + 8;
                for (int y = 60; y <= 130; y += 10) {
                    if (biomeAt(x, y, z).unwrapKey().filter(TALL_TREES::contains).isPresent()) return GateHeights.TALL_TREE_ALLOWANCE;
                }
            }
        }
        return GateHeights.TREE_ALLOWANCE;
    }

    public Holder<Biome> biomeAt(int x, int y, int z) {
        return biomeManager.getBiome(new BlockPos(x, y, z));
    }

    Holder<Biome> storedBiome(int qx, int qy, int qz) {
        int clamped = Math.max(MIN_QUART, Math.min(qy, MIN_QUART + QUARTS_Y - 1));
        short[] quarts = storedBiomes(QuartPos.toSection(qx), QuartPos.toSection(qz));
        return biomeIds.get(quarts[((clamped - MIN_QUART) * 4 + (qz & 3)) * 4 + (qx & 3)]);
    }

    private short[] storedBiomes(int chunkX, int chunkZ) {
        short[] quarts = storedBiomes.get(ChunkPos.pack(chunkX, chunkZ));
        if (quarts != null) return quarts;
        return fillBiomes(new ProtoChunk(new ChunkPos(chunkX, chunkZ), UpgradeData.EMPTY, height, containers, null));
    }

    private short[] fillBiomes(ProtoChunk chunk) {
        generator.createBiomes(randomState, Blender.empty(), noStructures, chunk).join();
        chunk.setPersistedStatus(ChunkStatus.BIOMES);
        int x0 = QuartPos.fromBlock(chunk.getPos().getMinBlockX());
        int z0 = QuartPos.fromBlock(chunk.getPos().getMinBlockZ());
        short[] quarts = new short[QUARTS_Y * 16];
        for (int qy = 0; qy < QUARTS_Y; qy++) {
            for (int qz = 0; qz < 4; qz++) {
                for (int qx = 0; qx < 4; qx++) {
                    Integer id = biomeIndex.get(chunk.getNoiseBiome(x0 + qx, MIN_QUART + qy, z0 + qz));
                    quarts[(qy * 4 + qz) * 4 + qx] = (short) (id == null ? 0 : id);
                }
            }
        }
        if (storedBiomes.size() > MAX_STORED_BIOMES) storedBiomes.clear();
        storedBiomes.put(chunk.getPos().pack(), quarts);
        return quarts;
    }

    // Noise, surface and carvers, the same steps a server runs before features (26.3: one buildTerrain call;
    // with no WorldGenRegion it takes the carver biomes straight from the biome noise, as Spectre did).
    public ProtoChunk generateTerrain(int chunkX, int chunkZ) {
        ProtoChunk chunk = new ProtoChunk(new ChunkPos(chunkX, chunkZ), UpgradeData.EMPTY, height, containers, null);
        fillBiomes(chunk);
        generator.buildTerrain(chunk, Blender.empty(), randomState, noStructures, biomeManager, null, Set.of()).join();
        chunk.setPersistedStatus(ChunkStatus.TERRAIN);
        return chunk;
    }

    public TerrainChunk terrain(int chunkX, int chunkZ) {
        return TerrainChunk.of(generateTerrain(chunkX, chunkZ));
    }

    private static IdMap<Holder<Biome>> listIds(List<Holder<Biome>> list) {
        Map<Holder<Biome>, Integer> ids = new IdentityHashMap<>();
        for (int i = 0; i < list.size(); i++) ids.put(list.get(i), i);
        return new IdMap<>() {
            @Override
            public int getId(Holder<Biome> biome) {
                Integer id = ids.get(biome);
                return id == null ? -1 : id;
            }

            @Override
            public Holder<Biome> byId(int id) {
                return id >= 0 && id < list.size() ? list.get(id) : null;
            }

            @Override
            public int size() {
                return list.size();
            }

            @Override
            public Iterator<Holder<Biome>> iterator() {
                return list.iterator();
            }
        };
    }

    // A level with no chunks loaded: generating terrain asks it for structure starts, and there are none.
    private static LevelAccessor emptyLevel(PalettedContainerFactory containers, LevelHeightAccessor height) {
        ProtoChunk empty = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, height, containers, null);
        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "SeedWorldgen.emptyLevel";
                };
            }
            if (ChunkAccess.class.isAssignableFrom(method.getReturnType()) && method.getParameterCount() == 4) return empty;
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            throw new UnsupportedOperationException(String.valueOf(method));
        };
        return (LevelAccessor) Proxy.newProxyInstance(LevelAccessor.class.getClassLoader(), new Class<?>[]{LevelAccessor.class}, handler);
    }
}
