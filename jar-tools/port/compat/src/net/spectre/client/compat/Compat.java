// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Stand-ins for Minecraft 26.2 calls that 26.3 removed or changed. The 26.3 jar build
// (port/mc26.3.fixes) points the old call sites here; for instance methods the old receiver
// is the first argument.
package net.spectre.client.compat;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.model.Model;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.component.SwingAnimation;

import java.net.URI;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

public final class Compat {
    private Compat() {}

    // ---------------- input (client side keeps GLFW numbers, Minecraft 26.3 uses SDL) ----------------

    public static boolean isKeyDown(Window window, int glfwKey) {
        int sdl = Keys.glfwToSdl(glfwKey);
        return sdl > 0 && InputConstants.isKeyDown(sdl);
    }

    /** InputConstants.Key.getValue() as a GLFW number (keys and mouse buttons). */
    public static int keyValue(InputConstants.Key key) {
        int v = key.getValue();
        if (key.getType() == InputConstants.Type.MOUSE) return Keys.buttonSdlToGlfw(v);
        if (key.getType() == InputConstants.Type.KEYBOARD) return Keys.sdlToGlfw(v);
        return v;
    }

    public static int key(KeyEvent e) { return Keys.sdlToGlfw(e.key()); }
    public static int scancode(KeyEvent e) { return e.key(); }
    public static int modifiers(KeyEvent e) { return Keys.modsSdlToGlfw(e.modifiers()); }
    public static int button(MouseButtonInfo i) { return Keys.buttonSdlToGlfw(i.button()); }
    public static int modifiers(MouseButtonInfo i) { return Keys.modsSdlToGlfw(i.modifiers()); }

    public static KeyEvent newKeyEvent(int glfwKey, int scancode, int glfwMods) {
        int sdl = Keys.glfwToSdl(glfwKey);
        int keycode = 0;
        try { keycode = org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(sdl, (short) 0, false); } catch (Throwable ignored) {}
        return new KeyEvent(sdl, keycode, Keys.modsGlfwToSdl(glfwMods));
    }

    public static MouseButtonInfo newMouseButtonInfo(int glfwButton, int glfwMods) {
        return new MouseButtonInfo(Keys.buttonGlfwToSdl(glfwButton), Keys.modsGlfwToSdl(glfwMods));
    }

    public static KeyMapping newKeyMapping(String name, InputConstants.Type type, int glfwKey, KeyMapping.Category category) {
        int v = glfwKey;
        if (type == InputConstants.Type.KEYBOARD) v = glfwKey < 0 ? -1 : Keys.glfwToSdl(glfwKey);
        else if (type == InputConstants.Type.MOUSE) v = Keys.buttonGlfwToSdl(glfwKey);
        return new KeyMapping(name, type, v, category);
    }

    // ---------------- swinging ----------------

    public static void swing(LocalPlayer player, InteractionHand hand) {
        player.swing(hand, SwingAnimation.DEFAULT, false);
    }

    public static void piercingAttack(MultiPlayerGameMode gm, PiercingWeapon weapon) {
        gm.piercingAttack(SwingAnimation.DEFAULT, weapon);
    }

    public static HumanoidArm attackArm(AvatarRenderState s) {
        if (s.currentSwing == null || s.currentSwing.hand() == InteractionHand.MAIN_HAND) return s.mainArm;
        return s.mainArm.getOpposite();
    }

    public static float attackTime(AvatarRenderState s) { return s.swingAnimation; }

    public static SwingAnimationType swingAnimationType(AvatarRenderState s) {
        return s.currentSwing == null ? SwingAnimation.DEFAULT.type() : s.currentSwing.animation().type();
    }

    // ---------------- misc removed helpers ----------------

    public static void openPath(Util.OS os, Path path) { Blaze3D.openPath(path); }
    public static void openUri(Util.OS os, String uri) { Blaze3D.openUri(URI.create(uri)); }

    public static Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> blockEntityTags(ClientboundLevelChunkPacketData data, int x, int z) {
        return out -> data.forEachBlockEntityTag(x, z, out);
    }

    public static boolean shade(BakedQuad.MaterialInfo info) { return true; }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void submitModel(SubmitNodeStorage storage, Model model, Object state, com.mojang.blaze3d.vertex.PoseStack pose,
                                   net.minecraft.client.renderer.rendertype.RenderType type, int light, int overlay, int color,
                                   TextureAtlasSprite sprite, int outline, Object crumbling) {
        storage.submitModel(model, state, pose, type, light, overlay, color, sprite, outline);
    }

    public static RuntimeException unavailable(String what) {
        return new UnsupportedOperationException(what + " is not available in the Minecraft 26.3 build of Doglover Client");
    }


    // ---------------- ImGui target ----------------
    // 26.3 draws the frame into the main render target and copies it to the window at the end, so
    // the GUI has to draw into that target (the window framebuffer would be painted over).

    private static int guiFbo, guiFboTexture, previousFbo;

    public static void bindGuiTarget(int target, int fbo) {
        previousFbo = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER_BINDING);
        if (fbo == 0) {
            try {
                var tex = Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTexture();
                int id = ((com.mojang.renderpearl.backend.opengl.GlTexture) tex).glId();
                if (guiFbo == 0) guiFbo = org.lwjgl.opengl.GL30.glGenFramebuffers();
                org.lwjgl.opengl.GL30.glBindFramebuffer(target, guiFbo);
                if (guiFboTexture != id) {
                    org.lwjgl.opengl.GL30.glFramebufferTexture2D(target, org.lwjgl.opengl.GL30.GL_COLOR_ATTACHMENT0, org.lwjgl.opengl.GL11.GL_TEXTURE_2D, id, 0);
                    guiFboTexture = id;
                }
                return;
            } catch (Throwable ignored) {}
        }
        org.lwjgl.opengl.GL30.glBindFramebuffer(target, fbo);
    }

    public static void renderDrawData(imgui.gl3.ImGuiImplGl3 gl3, imgui.ImDrawData data) {
        try {
            gl3.renderDrawData(data);
        } finally {
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER, previousFbo);
        }
    }

    /** Test builds only: with -Ddoglover.autoshot, a "shot.request" file in the game folder saves one screenshot (GUI included). */
    private static final boolean AUTOSHOT = Boolean.getBoolean("doglover.autoshot");

    public static void testShot() {
        if (!AUTOSHOT) return;
        Minecraft mc = Minecraft.getInstance();
        java.io.File req = new java.io.File(mc.gameDirectory, "shot.request");
        if (req.exists() && req.delete())
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.gameRenderer.mainRenderTarget(), msg -> {});
    }

    // ---------------- rendering ----------------

    /** 26.2 had RenderSystem.outputColor/DepthTextureOverride; 26.3 passes targets explicitly. */
    public static GpuTextureView outputColorTextureOverride;
    public static GpuTextureView outputDepthTextureOverride;

    public static final BindGroupLayout MATRICES_PROJECTION = BindGroupLayout.builder()
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .build();

    public static BindGroupLayout.Builder withSampler(BindGroupLayout.Builder b, String name) {
        return b.withUniform(name, UniformType.COMBINED_IMAGE_SAMPLER);
    }

    public static void setPipeline(RenderPass pass, RenderPipeline pipeline) {
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
    }

    public static CompiledRenderPipeline precompile(Object device, RenderPipeline pipeline) {
        try { return RenderSystem.getCompiledPipelineNullable(pipeline); } catch (Throwable t) { return null; }
    }

    public static boolean isValid(CompiledRenderPipeline p) { return p != null && !p.isClosed(); }

    public static net.minecraft.resources.Identifier fragmentShader(RenderPipeline p) {
        return p.getShaders().get(ShaderType.FRAGMENT);
    }

    public static TextureTarget newTextureTarget(String name, int w, int h, boolean depth, GpuFormat color) {
        return new TextureTarget(name, w, h, color, depth ? GpuFormat.D32_FLOAT : null);
    }

    private static GpuTextureView[] targets() {
        GpuTextureView color = outputColorTextureOverride, depth = outputDepthTextureOverride;
        if (color == null) {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            color = main.getColorTextureView();
            if (depth == null) depth = main.getDepthTextureView();
        }
        return new GpuTextureView[]{color, depth};
    }

    public static void renderAllFeatures(FeatureRenderDispatcher dispatcher, SubmitNodeStorage storage) {
        GpuTextureView[] t = targets();
        try (FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(storage)) {
            if (frame.isEmpty()) return;
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                    .createRenderPass(() -> "Doglover features", t[0], Optional.empty(), t[1], OptionalDouble.empty())) {
                RenderSystem.bindDefaultUniforms(pass);
                FeatureRenderDispatcher.renderAllFeatures(pass, frame);
            }
        }
    }

    public static void executeOutline(FeatureRenderDispatcher.PreparedFrame frame) {
        GpuTextureView[] t = targets();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Doglover outline", t[0], Optional.empty(), t[1], OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            frame.executeOutline(pass);
        }
    }

    // 26.3 removed Window.isFullscreen() (used by borderless fullscreen)
    public static boolean isFullscreen(Window window) {
        return ((FullscreenState) (Object) window).doglover$isFullscreen();
    }

    // 26.3 removed BlockState.blocksMotion() (used by seed ore prediction); same test as 26.2's
    public static boolean blocksMotion(net.minecraft.world.level.block.state.BlockState state) {
        net.minecraft.world.level.block.Block block = state.getBlock();
        return block != net.minecraft.world.level.block.Blocks.COBWEB && block != net.minecraft.world.level.block.Blocks.BAMBOO_SAPLING && state.isSolid();
    }

}
