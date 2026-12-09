// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Hand Aura, rewritten for 26.3. On 26.2 the hand was drawn while RenderSystem's output override pointed at
// Hand Aura's own target. 26.3 opens the hand's render pass with an explicit target, so this starts the
// capture just before that pass is opened, points the pass at the capture target, and composites the aura
// (HandAuraPass.compose, via HandAuraModule.endCapture) after the pass is finished.
package net.spectre.client.compat.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.GameRenderer;
import net.spectre.client.compat.Compat;
import net.spectre.client.module.impl.render.HandAuraModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class CompatHandAuraMixin {
    private static final String CREATE_PASS = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;";

    @Unique private boolean doglover$auraCapturing;

    // just before the hand's frame is prepared (which is before its render pass is opened)
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;prepareFrame(Lnet/minecraft/client/renderer/SubmitNodeStorage;)Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;"))
    private void doglover$beginAura(CallbackInfo ci) {
        doglover$auraCapturing = HandAuraModule.active != null && HandAuraModule.beginCapture();
    }

    @ModifyArg(method = "renderItemInHand", at = @At(value = "INVOKE", target = CREATE_PASS), index = 1)
    private GpuTextureView doglover$auraColor(GpuTextureView color) {
        return doglover$auraCapturing && Compat.outputColorTextureOverride != null ? Compat.outputColorTextureOverride : color;
    }

    @ModifyArg(method = "renderItemInHand", at = @At(value = "INVOKE", target = CREATE_PASS), index = 3)
    private GpuTextureView doglover$auraDepth(GpuTextureView depth) {
        return doglover$auraCapturing && Compat.outputDepthTextureOverride != null ? Compat.outputDepthTextureOverride : depth;
    }

    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;close()V", shift = At.Shift.AFTER))
    private void doglover$endAura(CallbackInfo ci) {
        if (!doglover$auraCapturing) return;
        doglover$auraCapturing = false;
        HandAuraModule.endCapture(true);
    }
}
