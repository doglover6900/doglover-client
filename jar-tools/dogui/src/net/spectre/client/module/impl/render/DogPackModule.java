// Doglover Client (new file, not part of Spectre): the "Dog Pack" module.
// Turning it on adds the bundled resource pack resourcepacks/dogpack (painted by dogui/gen_dogpack.py)
// on top of the selected resource packs; turning it off removes it again.
package net.spectre.client.module.impl.render;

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

public final class DogPackModule extends ClientModule {
    private static boolean registered;
    private boolean applied;

    public DogPackModule() {
        super("dog_pack", "Dog Pack",
                "Dog-themed textures: paw hearts, a bone hunger bar, a paw crosshair, tennis-ball snowballs and pearls, a dog totem, bone sticks, dog biscuits and a smiling dog sun.",
                ModuleCategory.VISUALS);
        if (!registered) {
            registered = true;
            FabricLoader.getInstance().getModContainer("spectre").ifPresent(mod -> ResourceLoader.registerBuiltinPack(
                    Identifier.fromNamespaceAndPath("spectre", "dogpack"), mod,
                    Component.literal("Doglover Dog Pack"), PackActivationType.NORMAL));
        }
    }

    @Override
    protected void onEnable() {
        // At startup the game is still loading, so keep trying each tick until the pack is on.
        applied = apply(true);
        on(TickEvent.TYPE, e -> {
            if (!applied) applied = apply(true);
        });
    }

    @Override
    protected void onDisable() {
        applied = false;
        apply(false);
    }

    /** Selects or deselects the pack and reloads resources; false if the game is not ready yet. */
    private static boolean apply(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !mc.isGameLoadFinished()) return false;
        PackRepository repo = mc.getResourcePackRepository();
        String id = find(repo);
        if (id == null) {
            repo.reload();
            id = find(repo);
            if (id == null) return true;
        }
        if (repo.getSelectedIds().contains(id) == on) return true;
        if (on) repo.addPack(id); else repo.removePack(id);
        mc.options.updateResourcePacks(repo);
        return true;
    }

    private static String find(PackRepository repo) {
        for (String id : repo.getAvailableIds()) if (id.endsWith("dogpack")) return id;
        return null;
    }
}
