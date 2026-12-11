package net.spectre.client.module.impl.render;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.impl.render.character.CharacterModule;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.Setting;

/**
 * Frost: one module for everything you wear. It takes over the Knife and 3D Character modules (they leave the
 * module list and their settings show up here under "Section") and adds capes and pickaxe/axe/shovel/hoe/sword skins.
 * Cosmetics are client-side: only you see them, and only on your own player and items.
 */
public final class FrostWardrobeModule extends ClientModule {
    public static volatile FrostWardrobeModule active;

    static final String[] CAPES = {"None", "Snowflake", "Candy Cane", "Christmas Tree", "Santa", "Reindeer", "Gingerbread",
            "Ugly Sweater", "Northern Lights", "Frozen", "Holly", "Present", "Snowman", "Blizzard", "Icicle", "Starry Night",
            "Peppermint", "Glacier"};
    static final String[] SKINS = {"Default", "Ice", "Candy Cane", "Gingerbread", "Holly", "Snowflake", "Aurora", "Glacier",
            "Ornament", "Present", "Evergreen", "Starlight", "Frostbite", "Peppermint", "Golden Star"};
    private static final String[] TOOLS = {"pickaxe", "axe", "shovel", "hoe", "sword"};
    private static final Identifier[][] MODELS = new Identifier[TOOLS.length][SKINS.length];
    private static final ClientAsset.Texture[] CAPE_TEXTURES = new ClientAsset.Texture[CAPES.length];

    static {
        for (int t = 0; t < TOOLS.length; t++)
            for (int s = 1; s < SKINS.length; s++)
                MODELS[t][s] = Identifier.fromNamespaceAndPath("spectre", "frost_" + TOOLS[t] + "_" + slug(SKINS[s]));
        for (int c = 1; c < CAPES.length; c++)
            CAPE_TEXTURES[c] = new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath("spectre", "entity/frost_cape/" + slug(CAPES[c])));
    }

    private final ModeSetting section;
    private final BooleanSetting characterOn;
    private final BooleanSetting knifeOn;
    private final ModeSetting cape;
    private final ModeSetting[] tools = new ModeSetting[TOOLS.length];
    private ClientModule knife;
    private ClientModule character;

    public FrostWardrobeModule() {
        super("frost-wardrobe", "Frost Wardrobe", "Your 3D character, knife, cape and tool skins in one place. Only you see them.", ModuleCategory.VISUALS);
        section = addSetting("wardrobe-section", new ModeSetting("Section", "Character", "Character", "Knife", "Cape", "Tools"));
        characterOn = addSetting("wardrobe-character", new BooleanSetting("3D Character", false));
        characterOn.visibleWhen(() -> section.is("Character"));
        characterOn.onChange(this::apply);
        knifeOn = addSetting("wardrobe-knife", new BooleanSetting("Knife", false));
        knifeOn.visibleWhen(() -> section.is("Knife"));
        knifeOn.onChange(this::apply);
        cape = addSetting("wardrobe-cape", new ModeSetting("Cape", "Snowflake", CAPES));
        cape.visibleWhen(() -> section.is("Cape"));
        String[] names = {"Pickaxe", "Axe", "Shovel", "Hoe", "Sword"};
        for (int t = 0; t < TOOLS.length; t++) {
            tools[t] = addSetting("wardrobe-" + TOOLS[t], new ModeSetting(names[t], "Default", SKINS));
            tools[t].visibleWhen(() -> section.is("Tools"));
        }
    }

    /** Called at the end of BuiltinModuleProvider.createModules: the wardrobe adopts the Knife and 3D Character modules. */
    public static List<ClientModule> adopt(List<ClientModule> modules) {
        // Frost also drops Spectre's Larp Blocks module from the module list (nothing else uses it)
        List<ClientModule> kept = new ArrayList<>(modules);
        kept.removeIf(m -> m instanceof LarpBlocksModule);
        modules = kept;
        FrostWardrobeModule wardrobe = null; ClientModule knife = null, character = null;
        for (ClientModule m : modules) {
            if (m instanceof FrostWardrobeModule w) wardrobe = w;
            else if (m instanceof KnifeModule) knife = m;
            else if (m instanceof CharacterModule) character = m;
        }
        if (wardrobe == null || knife == null || character == null) return modules;
        try {
            wardrobe.take(character, wardrobe.characterOn, "Character");
            wardrobe.take(knife, wardrobe.knifeOn, "Knife");
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("[Frost] Frost Wardrobe could not take over Knife/3D Character: " + e);
            return modules;
        }
        wardrobe.knife = knife; wardrobe.character = character;
        try {
            wardrobe.migrate();
        } catch (Exception e) {
            System.err.println("[Frost] Frost Wardrobe could not read the old Knife/3D Character settings: " + e);
        }
        List<ClientModule> out = new ArrayList<>(modules);
        out.remove(knife); out.remove(character);
        return out;
    }

    @SuppressWarnings("unchecked")
    private void take(ClientModule child, BooleanSetting toggle, String tab) throws ReflectiveOperationException {
        Field list = ClientModule.class.getDeclaredField("settings"); list.setAccessible(true);
        Field vis = Setting.class.getDeclaredField("visibility"); vis.setAccessible(true);
        Field msg = ClientModule.class.getDeclaredField("toggleMessage"); msg.setAccessible(true);
        ((BooleanSetting) msg.get(child)).set(false);
        List<Setting> mine = (List<Setting>) list.get(this);
        int at = mine.indexOf(toggle) + 1;
        for (Setting s : (List<Setting>) list.get(child)) {
            String id = s.id();
            if (id == null || id.equals(ClientModule.SHOW_IN_HUD_SETTING) || id.equals("toggle-message") || id.equals("notifications")) continue;
            BooleanSupplier old = (BooleanSupplier) vis.get(s);
            s.visibleWhen(old == null ? () -> section.is(tab) : () -> section.is(tab) && old.getAsBoolean());
            mine.add(at++, s);
        }
    }

    private boolean migratedOn;

    /** First start with the wardrobe: carry over the old Knife and 3D Character settings and on/off states. */
    private void migrate() throws java.io.IOException {
        java.nio.file.Path file = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("spectre").resolve("modules.json");
        if (!java.nio.file.Files.isRegularFile(file)) return;
        com.google.gson.JsonElement root = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file));
        if (!root.isJsonObject() || !root.getAsJsonObject().has("modules")) return;
        com.google.gson.JsonObject modules = root.getAsJsonObject().getAsJsonObject("modules");
        if (modules.has(id())) return;
        boolean any = false;
        Object[][] old = {{"knife", knife, knifeOn}, {"character-3d", character, characterOn}};
        for (Object[] o : old) {
            if (!modules.has((String) o[0]) || !modules.get((String) o[0]).isJsonObject()) continue;
            com.google.gson.JsonObject entry = modules.getAsJsonObject((String) o[0]);
            com.google.gson.JsonObject values = entry.has("settings") && entry.get("settings").isJsonObject() ? entry.getAsJsonObject("settings") : new com.google.gson.JsonObject();
            for (Setting s : ((ClientModule) o[1]).settings()) {
                String sid = s.id();
                if (sid == null || sid.equals(ClientModule.SHOW_IN_HUD_SETTING) || sid.equals("toggle-message") || sid.equals("notifications")) continue;
                if (values.has(sid)) s.deserialize(values.get(sid));
            }
            boolean on = entry.has("enabled") && entry.get("enabled").getAsBoolean();
            ((BooleanSetting) o[2]).set(on);
            any |= on;
        }
        migratedOn = any;
    }

    @Override public boolean enabledByDefault() { return migratedOn || super.enabledByDefault(); }

    private void apply() {
        boolean on = isEnabled();
        if (character != null && character.isEnabled() != (on && characterOn.get())) character.setEnabled(on && characterOn.get());
        if (knife != null && knife.isEnabled() != (on && knifeOn.get())) knife.setEnabled(on && knifeOn.get());
    }

    @Override protected void onEnable() { active = this; apply(); }

    @Override protected void onDisable() { active = null; apply(); }

    // ---- hooks used by the Frost mixins ----

    /** Item model to draw for this stack: a Frost skin for your own pickaxe/axe/shovel/hoe, otherwise the original. */
    public static Identifier itemModel(Identifier original, ItemStack stack, ItemOwner owner) {
        FrostWardrobeModule w = active;
        if (w == null || original == null || stack == null || stack.isEmpty()) return original;
        Minecraft mc = Minecraft.getInstance();
        if (owner != null && owner != mc.player) return original;
        int t = toolIndex(stack);
        if (t < 0) return original;
        int s = w.tools[t].modes().indexOf(w.tools[t].get());
        return s > 0 && s < SKINS.length ? MODELS[t][s] : original;
    }

    private static int toolIndex(ItemStack stack) {
        TagKey<Item>[] tags = tagList();
        for (int i = 0; i < tags.length; i++) if (stack.is(tags[i])) return i;
        return -1;
    }

    @SuppressWarnings("unchecked")
    private static TagKey<Item>[] tagList() {
        return new TagKey[]{ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.SWORDS};
    }

    /** Your skin with the chosen cape (also used on an elytra), or the original skin. */
    public static PlayerSkin capeSkin(Object avatar, PlayerSkin skin) {
        FrostWardrobeModule w = active;
        if (w == null || skin == null || avatar != Minecraft.getInstance().player) return skin;
        int c = w.cape.modes().indexOf(w.cape.get());
        if (c <= 0 || c >= CAPES.length) return skin;
        return new PlayerSkin(skin.body(), CAPE_TEXTURES[c], skin.elytra(), skin.model(), skin.secure());
    }

    static String slug(String name) {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }
}
