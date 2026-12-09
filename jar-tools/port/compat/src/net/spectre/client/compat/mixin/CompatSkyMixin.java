// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Lets Doglover Sky run inside 26.3's single sky render pass; see SkyPass.
package net.spectre.client.compat.mixin;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.minecraft.client.renderer.SkyRenderer;
import net.spectre.client.compat.SkyPass;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class CompatSkyMixin {
    private CompatSkyMixin() {}

    @Mixin(SkyRenderer.class)
    public abstract static class Renderer {
        @Redirect(method = "render", at = @At(value = "INVOKE",
                target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
        private RenderPass doglover$pausablePass(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor,
                                                 GpuTextureView depth, OptionalDouble clearDepth) {
            return SkyPass.open(encoder, label, color, clearColor, depth, clearDepth);
        }
    }

    @Pseudo
    @Mixin(targets = "net.spectre.client.module.impl.render.SkyMesh")
    public abstract static class Mesh {
        @Inject(method = {"upload", "draw"}, at = @At("HEAD"))
        private void doglover$pauseSky(CallbackInfo ci) {
            SkyPass.pause();
        }

        @Inject(method = {"upload", "draw"}, at = @At("RETURN"))
        private void doglover$resumeSky(CallbackInfo ci) {
            SkyPass.resume();
        }
    }
}
