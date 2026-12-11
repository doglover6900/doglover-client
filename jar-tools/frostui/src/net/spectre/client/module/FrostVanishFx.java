// Frost Client (new file, not part of Spectre): screen alert for Spectre's Anti Vanish.
// frostui/Patch.java makes AntiVanishModule call init() at the end of its constructor, enable() at the start of
// onEnable and trigger() at the start of reportHidden (where Spectre reports a vanished player).
// When it triggers, the vanished player's character (drawn flat from their skin: head, body, arms, legs and the
// outer hat/jacket layers) runs across the middle of the screen with "<name> VANISHED" under it, and an icy chime plays.
// Skins of players on the tab list are remembered, because a vanished player is usually already gone from it.
// This class lives in net.spectre.client.module so it can use ClientModule's protected addSetting and on.
package net.spectre.client.module;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.spectre.client.event.impl.Render2DEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.setting.BooleanSetting;

public final class FrostVanishFx {
    private static final SoundEvent CHIME = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.amethyst_block.chime"));
    private static final long RUN_MS = 2600;

    private static BooleanSetting screenAlert;
    private static final Map<UUID, PlayerSkin> skins = new HashMap<>();
    private static int skinTick;
    private static final Map<String, Long> lastRun = new HashMap<>();   // one run per player per minute

    private static String runName;
    private static PlayerSkin runSkin;
    private static long runStart;

    private FrostVanishFx() {}

    public static void init(ClientModule module) {
        screenAlert = module.addSetting("frost-screen-alert", new BooleanSetting("Screen Alert", true));
    }

    public static void enable(ClientModule module) {
        module.on(TickEvent.TYPE, e -> tick());
        module.on(Render2DEvent.TYPE, e -> render(e.graphics));
    }

    private static void tick() {
        if (++skinTick < 20) return;
        skinTick = 0;
        ClientPacketListener c = Minecraft.getInstance().getConnection();
        if (c == null) { skins.clear(); return; }
        if (skins.size() > 2000) skins.clear();
        for (PlayerInfo info : c.getOnlinePlayers()) skins.put(info.getProfile().id(), info.getSkin());
    }

    public static void trigger(UUID id, String name) {
        if (screenAlert == null || !screenAlert.get() || name == null || name.isEmpty()) return;
        long now = System.currentTimeMillis();
        Long prev = lastRun.get(name);
        if (prev != null && now - prev < 60_000L) return;
        lastRun.put(name, now);
        Minecraft mc = Minecraft.getInstance();
        PlayerSkin skin = null;
        ClientPacketListener c = mc.getConnection();
        if (id != null && c != null) {
            PlayerInfo info = c.getPlayerInfo(id);
            if (info != null) skin = info.getSkin();
        }
        if (skin == null && id != null) skin = skins.get(id);
        if (skin == null) skin = id != null ? DefaultPlayerSkin.get(id) : DefaultPlayerSkin.getDefaultSkin();
        runSkin = skin;
        runName = name;
        runStart = System.currentTimeMillis();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(CHIME, 0.8F, 1.0F));
    }

    private static void render(GuiGraphicsExtractor g) {
        if (runSkin == null) return;
        float t = (System.currentTimeMillis() - runStart) / (float) RUN_MS;
        if (t >= 1F) { runSkin = null; return; }
        int w = g.guiWidth(), h = g.guiHeight();
        int px = Math.max(2, h / 64);              // one skin pixel on screen
        int figW = 16 * px, figH = 32 * px;
        // runs from off the left edge to off the right edge, easing through the middle, with a little hop
        float e = t < 0.5F ? 2 * t * t : 1 - (float) Math.pow(-2 * t + 2, 2) / 2;
        int x = (int) (-figW + e * (w + figW));
        int hop = (int) (Math.abs(Math.sin(t * Math.PI * 6)) * px * 3);
        int y = (h - figH) / 2 - hop - px * 3;
        Identifier tex = runSkin.body().texturePath();
        boolean slim = runSkin.model() == PlayerModelType.SLIM;
        int aw = slim ? 3 : 4;
        int swing = (int) (Math.sin(t * Math.PI * 12) * px * 1.5);
        // legs (swing opposite each other), body, arms, head; outer layers on top
        part(g, tex, x + 4 * px, y + 20 * px + Math.max(0, swing), 4, 20, 4, 12, px);           // right leg
        part(g, tex, x + 8 * px, y + 20 * px + Math.max(0, -swing), 20, 52, 4, 12, px);         // left leg
        part(g, tex, x + 4 * px, y + 20 * px + Math.max(0, swing), 4, 36, 4, 12, px);           // right pants
        part(g, tex, x + 8 * px, y + 20 * px + Math.max(0, -swing), 4, 52, 4, 12, px);          // left pants
        part(g, tex, x + 4 * px, y + 8 * px, 20, 20, 8, 12, px);                                // body
        part(g, tex, x + 4 * px, y + 8 * px, 20, 36, 8, 12, px);                                // jacket
        part(g, tex, x + (4 - aw) * px, y + 8 * px - swing / 2, 44, 20, aw, 12, px);            // right arm
        part(g, tex, x + 12 * px, y + 8 * px + swing / 2, 36, 52, aw, 12, px);                  // left arm
        part(g, tex, x + (4 - aw) * px, y + 8 * px - swing / 2, 44, 36, aw, 12, px);            // right sleeve
        part(g, tex, x + 12 * px, y + 8 * px + swing / 2, 52, 52, aw, 12, px);                  // left sleeve
        part(g, tex, x + 4 * px, y, 8, 8, 8, 8, px);                                            // head
        part(g, tex, x + 4 * px, y, 40, 8, 8, 8, px);                                           // hat
        Minecraft mc = Minecraft.getInstance();
        String label = runName + " VANISHED";
        int ty = y + figH + px * 2;
        int tw = mc.font.width(label);
        g.fill(x + figW / 2 - tw / 2 - 4, ty - 3, x + figW / 2 + tw / 2 + 4, ty + 11, 0xC0140A1E);
        g.centeredText(mc.font, label, x + figW / 2, ty, 0xFFFF8FD8);
    }

    private static void part(GuiGraphicsExtractor g, Identifier tex, int x, int y, int u, int v, int pw, int ph, int px) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, pw * px, ph * px, pw, ph, 64, 64);
    }
}
