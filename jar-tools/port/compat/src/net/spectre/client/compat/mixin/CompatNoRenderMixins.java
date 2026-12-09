// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// No Render's "falling blocks" and "totem animation" options, rewritten for 26.3:
// shouldRender gained a partial-tick argument, and the totem animation moved from GameRenderer to LocalPlayer.
package net.spectre.client.compat.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.FallingBlockRenderer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.spectre.client.module.impl.render.NoRenderModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class CompatNoRenderMixins {
    private CompatNoRenderMixins() {}

    @Mixin(FallingBlockRenderer.class)
    public abstract static class FallingBlocks {
        @Inject(method = "shouldRender(Lnet/minecraft/world/entity/item/FallingBlockEntity;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z",
                at = @At("HEAD"), cancellable = true)
        private void doglover$hideFallingBlock(FallingBlockEntity entity, Frustum frustum, double x, double y, double z, float partialTick,
                                               CallbackInfoReturnable<Boolean> cir) {
            if (NoRenderModule.hideFallingBlocks()) cir.setReturnValue(false);
        }
    }

    @Mixin(LocalPlayer.class)
    public abstract static class Totem {
        @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
        private void doglover$hideTotemAnimation(ItemStack stack, CallbackInfo ci) {
            if (NoRenderModule.hideTotemAnimation()) ci.cancel();
        }
    }
}
