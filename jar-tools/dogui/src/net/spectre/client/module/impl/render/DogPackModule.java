// Doglover Client (new file, not part of Spectre): the "Dog Pack" module.
// Every part of the pack is its own bundled resource pack, resourcepacks/dogpack_<part> (painted by
// dogui/gen_dogpack.py). Each part has an on/off setting; while the module is on, the packs of the parts
// that are switched on are added on top of the selected resource packs. Turning the module off removes them all.
package net.spectre.client.module.impl.render;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;

public final class DogPackModule extends ClientModule {
    private static boolean registered;
    /** part id -> setting; the pack for a part is resourcepacks/dogpack_<part>. */
    private final Map<String, BooleanSetting> parts = new LinkedHashMap<>();
    /** The set of parts last applied, or null when it still has to be applied. */
    private String applied;
    private String pending;
    private long pendingSince;

    public DogPackModule() {
        super("dog_pack", "Dog Pack",
                "Dog-themed textures you can switch on part by part: paw hearts, a bone hunger bar, an optional paw crosshair, "
                        + "tennis balls, a dog idol totem, bone sticks and bows, dog biscuits, a dog bowl, collar tags, "
                        + "dog-ear helmets, a dog bed and a smiling dog sun.",
                ModuleCategory.VISUALS);
        part("hearts", "Paw Hearts", true);
        part("food", "Bone Hunger Bar", true);
        part("crosshair", "Paw Crosshair", false);
        part("totem", "Dog Idol Totem", true);
        part("balls", "Tennis Balls", true);
        part("biscuit", "Dog Biscuits", true);
        part("sticks", "Bone Sticks", true);
        part("bow", "Bone Bow & Arrows", true);
        part("bowl", "Dog Bowl", true);
        part("collar", "Collar Name Tag", true);
        part("helmet", "Dog-Ear Helmet", true);
        part("bed", "Dog Bed", true);
        part("particles", "Paw Heart Particles", true);
        part("path", "Paw Path Blocks", true);
        part("sun", "Dog Sun", true);
        if (!registered) {
            registered = true;
            FabricLoader.getInstance().getModContainer("spectre").ifPresent(mod -> {
                for (Map.Entry<String, BooleanSetting> e : parts.entrySet())
                    ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath("spectre", "dogpack_" + e.getKey()), mod,
                            Component.literal("Dog Pack: " + e.getValue().name()), PackActivationType.NORMAL);
            });
        }
    }

    private void part(String id, String name, boolean on) {
        parts.put(id, addSetting("part-" + id, new BooleanSetting(name, on)));
    }

    @Override
    protected void onEnable() {
        // At startup the game is still loading, so keep trying each tick; a changed part setting is applied on the next tick.
        applied = null;
        sync();
        on(TickEvent.TYPE, e -> sync());
    }

    @Override
    protected void onDisable() {
        applied = null;
        apply(new TreeSet<>());
    }

    private void sync() {
        TreeSet<String> want = new TreeSet<>();
        for (Map.Entry<String, BooleanSetting> e : parts.entrySet()) if (e.getValue().get()) want.add("dogpack_" + e.getKey());
        String key = want.toString();
        if (key.equals(applied)) { pending = null; return; }
        // Each reload freezes the game for a few seconds, so wait until the parts stop changing (1.5 s) and then
        // reload once, instead of reloading for every part clicked. The first apply after enabling is immediate.
        long now = System.currentTimeMillis();
        if (applied != null) {
            if (!key.equals(pending)) { pending = key; pendingSince = now; return; }
            if (now - pendingSince < 1500L) return;
        }
        if (apply(want)) { applied = key; pending = null; }
    }

    /** Makes exactly the wanted Dog Pack parts selected and reloads resources if that changed; false if the game is not ready yet. */
    private static boolean apply(TreeSet<String> want) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !mc.isGameLoadFinished()) return false;
        PackRepository repo = mc.getResourcePackRepository();
        if (!want.isEmpty() && find(repo, want.first()) == null) repo.reload();
        boolean changed = false;
        for (String id : repo.getAvailableIds()) {
            String part = partOf(id);
            if (part == null) continue;
            boolean on = want.contains(part);
            if (repo.getSelectedIds().contains(id) == on) continue;
            if (on) repo.addPack(id); else repo.removePack(id);
            changed = true;
        }
        if (changed) mc.options.updateResourcePacks(repo);
        return true;
    }

    /** "dogpack_<part>" for a Dog Pack id (ids may carry a namespace prefix), otherwise null. */
    private static String partOf(String id) {
        int i = id.lastIndexOf("dogpack_");
        if (i < 0) return null;
        if (i > 0 && Character.isLetterOrDigit(id.charAt(i - 1))) return null;
        return id.substring(i);
    }

    private static String find(PackRepository repo, String part) {
        for (String id : repo.getAvailableIds()) if (part.equals(partOf(id))) return id;
        return null;
    }
}
