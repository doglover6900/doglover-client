// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Test builds only: runs Compat.testShot once per frame, right before the finished frame is copied to the window.
// Does nothing unless the game was started with -Ddoglover.autoshot=true.
package net.spectre.client.compat.mixin;

import net.minecraft.client.Minecraft;
import net.spectre.client.compat.Compat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class CompatShotMixin {
    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/GpuSurface;blitFromTexture(Lcom/mojang/renderpearl/api/commands/CommandEncoder;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"))
    private void doglover$testShot(boolean advance, CallbackInfo ci) {
        Compat.testShot();
    }
}
