// Frost Client (new file, not part of Spectre): the "Frost Pack" module.
// Every part of the pack is its own bundled resource pack, resourcepacks/frostpack_<part> (painted by
// frostui/gen_frostpack.py). Each part has an on/off setting; while the module is on, the packs of the parts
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

public final class FrostPackModule extends ClientModule {
    private static boolean registered;
    /** part id -> setting; the pack for a part is resourcepacks/frostpack_<part>. */
    private final Map<String, BooleanSetting> parts = new LinkedHashMap<>();
    /** The set of parts last applied, or null when it still has to be applied. */
    private String applied;
    private String pending;
    private long pendingSince;

    public FrostPackModule() {
        super("frost_pack", "Frost Pack",
                "Winter and Christmas textures you can switch on part by part: ice crystal hearts, a hot cocoa hunger bar, "
                        + "an optional snowflake crosshair, ice orb snowballs, a snowman totem, candy cane sticks, an ice bow, "
                        + "gingerbread cookies, a cocoa bowl, ornament name tags, a Santa hat helmet, a frosty bed and a pale winter sun.",
                ModuleCategory.VISUALS);
        part("hearts", "Ice Crystal Hearts", true);
        part("food", "Hot Cocoa Hunger Bar", true);
        part("crosshair", "Snowflake Crosshair", false);
        part("totem", "Snowman Totem", true);
        part("balls", "Ice Orbs", true);
        part("gingerbread", "Gingerbread Cookies", true);
        part("canes", "Candy Cane Sticks", true);
        part("bow", "Ice Bow & Arrows", true);
        part("cocoa", "Hot Cocoa Bowl", true);
        part("ornament", "Ornament Name Tag", true);
        part("hat", "Santa Hat Helmet", true);
        part("bed", "Frosty Bed", true);
        part("particles", "Snowflake Particles", true);
        part("path", "Snowy Paths", true);
        part("sun", "Winter Sun", true);
        if (!registered) {
            registered = true;
            FabricLoader.getInstance().getModContainer("spectre").ifPresent(mod -> {
                for (Map.Entry<String, BooleanSetting> e : parts.entrySet())
                    ResourceLoader.registerBuiltinPack(Identifier.fromNamespaceAndPath("spectre", "frostpack_" + e.getKey()), mod,
                            Component.literal("Frost Pack: " + e.getValue().name()), PackActivationType.NORMAL);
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
        for (Map.Entry<String, BooleanSetting> e : parts.entrySet()) if (e.getValue().get()) want.add("frostpack_" + e.getKey());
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

    /** Makes exactly the wanted Frost Pack parts selected and reloads resources if that changed; false if the game is not ready yet. */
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

    /** "frostpack_<part>" for a Frost Pack id (ids may carry a namespace prefix), otherwise null. */
    private static String partOf(String id) {
        int i = id.lastIndexOf("frostpack_");
        if (i < 0) return null;
        if (i > 0 && Character.isLetterOrDigit(id.charAt(i - 1))) return null;
        return id.substring(i);
    }

    private static String find(PackRepository repo, String part) {
        for (String id : repo.getAvailableIds()) if (part.equals(partOf(id))) return id;
        return null;
    }
}
