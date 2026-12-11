// Frost Client (new file, not part of Spectre): the "Frost Sight" module.
// While it is on, the game uses low-quality, high-FPS video settings (each one can be skipped in the module's
// settings), and an optional bundled PvP pack (resourcepacks/frostsight_pvp, made by frostui/gen_frostsight.py) is turned on.
// Your own video settings are saved to config/spectre/frostsight-restore.txt when the module turns on and put back
// when it turns off, so they also come back after a crash or after closing the game with the module on.
package net.spectre.client.module.impl.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.packs.repository.PackRepository;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.NumberSetting;

public final class FrostSightModule extends ClientModule {
    private static final String PACK = "frostsight_pvp";
    private static boolean registered;

    private final BooleanSetting pvpPack;
    private final NumberSetting maxRender;
    private final BooleanSetting lowParticles;
    private final BooleanSetting noClouds;
    private final BooleanSetting fastLeaves;
    private final BooleanSetting noSmoothLight;
    private final BooleanSetting noShadows;
    private final BooleanSetting noMipmaps;
    private final BooleanSetting noVignette;

    /** true once the low settings are applied for this enable; false while waiting for the game to finish loading. */
    private boolean applied;
    private Boolean packWanted;

    public FrostSightModule() {
        super("frost_sight", "Frost Sight",
                "Low-quality graphics for the most FPS: fast leaves, no clouds, minimal particles, no smooth lighting, "
                        + "no shadows and a shorter render distance. Turns on the optional Frost Sight PvP pack too "
                        + "(lower fire, smaller held items and shield, clear glass and pumpkin view). "
                        + "Your own settings come back when you turn it off.",
                ModuleCategory.VISUALS);
        pvpPack = addSetting("pvp-pack", new BooleanSetting("PvP Pack", true));
        maxRender = addSetting("max-render-distance", new NumberSetting("Max Render Distance", 8.0F, 2.0F, 32.0F));
        maxRender.step(1.0F);
        lowParticles = addSetting("minimal-particles", new BooleanSetting("Minimal Particles", true));
        noClouds = addSetting("no-clouds", new BooleanSetting("No Clouds", true));
        fastLeaves = addSetting("fast-leaves", new BooleanSetting("Fast Leaves", true));
        noSmoothLight = addSetting("no-smooth-lighting", new BooleanSetting("No Smooth Lighting", true));
        noShadows = addSetting("no-shadows", new BooleanSetting("No Entity Shadows", true));
        noMipmaps = addSetting("no-mipmaps", new BooleanSetting("No Mipmaps", true));
        noVignette = addSetting("no-vignette", new BooleanSetting("No Vignette", true));
        if (!registered) {
            registered = true;
            FabricLoader.getInstance().getModContainer("spectre").ifPresent(mod ->
                    ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath("spectre", PACK), mod,
                            Component.literal("Frost Sight PvP Pack"), PackActivationType.NORMAL));
        }
    }

    @Override
    protected void onEnable() {
        applied = false;
        packWanted = null;
        tick();
        on(TickEvent.TYPE, e -> tick());
    }

    @Override
    protected void onDisable() {
        applied = false;
        restore();
        setPack(false);
        packWanted = null;
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !mc.isGameLoadFinished() || mc.options == null) return;
        if (!applied) { applyLow(mc.options); applied = true; }
        boolean want = pvpPack.get();
        if (packWanted == null || packWanted != want) { if (setPack(want)) packWanted = want; }
    }

    /** The video options Frost Sight may change, by save key; only the ones whose setting is on. */
    private Map<String, OptionInstance<?>> touched(Options o) {
        Map<String, OptionInstance<?>> m = new LinkedHashMap<>();
        m.put("renderDistance", o.renderDistance());
        if (lowParticles.get()) m.put("particles", o.particles());
        if (noClouds.get()) m.put("renderClouds", o.cloudStatus());
        if (fastLeaves.get()) { m.put("cutoutLeaves", o.cutoutLeaves()); m.put("improvedTransparency", o.improvedTransparency()); }
        if (noSmoothLight.get()) { m.put("ao", o.ambientOcclusion()); m.put("biomeBlendRadius", o.biomeBlendRadius()); }
        if (noShadows.get()) m.put("entityShadows", o.entityShadows());
        if (noMipmaps.get()) m.put("mipmapLevels", o.mipmapLevels());
        if (noVignette.get()) m.put("vignette", o.vignette());
        m.put("chunkSectionFadeInTime", o.chunkSectionFadeInTime());
        return m;
    }

    private void applyLow(Options o) {
        Map<String, OptionInstance<?>> m = touched(o);
        Path file = restoreFile();
        // Save the user's own values once; if the file is already there (game closed with Frost Sight on), keep it.
        if (!Files.exists(file)) {
            List<String> lines = new ArrayList<>();
            for (Map.Entry<String, OptionInstance<?>> e : m.entrySet()) lines.add(e.getKey() + "=" + encode(e.getValue().get()));
            try { Files.createDirectories(file.getParent()); Files.write(file, lines, StandardCharsets.UTF_8); } catch (IOException ignored) {}
        }
        int cap = Math.round(maxRender.get());
        if (o.renderDistance().get() > cap) o.renderDistance().set(cap);
        if (lowParticles.get()) o.particles().set(ParticleStatus.MINIMAL);
        if (noClouds.get()) o.cloudStatus().set(CloudStatus.OFF);
        if (fastLeaves.get()) { o.cutoutLeaves().set(false); o.improvedTransparency().set(false); }
        if (noSmoothLight.get()) { o.ambientOcclusion().set(false); o.biomeBlendRadius().set(0); }
        if (noShadows.get()) o.entityShadows().set(false);
        if (noMipmaps.get()) o.mipmapLevels().set(0);
        if (noVignette.get()) o.vignette().set(false);
        o.chunkSectionFadeInTime().set(0.0);
        o.save();
    }

    private void restore() {
        Minecraft mc = Minecraft.getInstance();
        Path file = restoreFile();
        if (mc == null || mc.options == null || !Files.exists(file)) return;
        Options o = mc.options;
        Map<String, OptionInstance<?>> all = new LinkedHashMap<>();
        all.put("renderDistance", o.renderDistance()); all.put("particles", o.particles());
        all.put("renderClouds", o.cloudStatus()); all.put("cutoutLeaves", o.cutoutLeaves());
        all.put("improvedTransparency", o.improvedTransparency()); all.put("ao", o.ambientOcclusion());
        all.put("biomeBlendRadius", o.biomeBlendRadius()); all.put("entityShadows", o.entityShadows());
        all.put("mipmapLevels", o.mipmapLevels()); all.put("vignette", o.vignette());
        all.put("chunkSectionFadeInTime", o.chunkSectionFadeInTime());
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                int i = line.indexOf('=');
                if (i <= 0) continue;
                OptionInstance<?> opt = all.get(line.substring(0, i));
                if (opt != null) decodeInto(opt, line.substring(i + 1));
            }
            o.save();
            Files.deleteIfExists(file);
        } catch (Exception ignored) {}
    }

    private static Path restoreFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("spectre").resolve("frostsight-restore.txt");
    }

    private static String encode(Object v) {
        return v instanceof Enum<?> e ? e.name() : String.valueOf(v);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void decodeInto(OptionInstance<?> opt, String s) {
        Object cur = opt.get();
        Object v;
        if (cur instanceof Boolean) v = Boolean.parseBoolean(s);
        else if (cur instanceof Integer) v = Integer.parseInt(s);
        else if (cur instanceof Double) v = Double.parseDouble(s);
        else if (cur instanceof Enum<?> e) v = Enum.valueOf((Class) e.getDeclaringClass(), s);
        else return;
        if (!v.equals(cur)) ((OptionInstance) opt).set(v);
    }

    /** Selects or removes the PvP pack and reloads resources if that changed; false if the pack is not available yet. */
    private static boolean setPack(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !mc.isGameLoadFinished()) return false;
        PackRepository repo = mc.getResourcePackRepository();
        String id = find(repo);
        if (id == null && on) { repo.reload(); id = find(repo); }
        if (id == null) return !on;
        if (repo.getSelectedIds().contains(id) == on) return true;
        if (on) repo.addPack(id); else repo.removePack(id);
        mc.options.updateResourcePacks(repo);
        return true;
    }

    private static String find(PackRepository repo) {
        for (String id : repo.getAvailableIds()) if (id.endsWith(PACK)) return id;
        return null;
    }
}
