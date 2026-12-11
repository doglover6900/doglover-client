// Frost Client (new file, not part of Spectre): Xray with Sodium.
// The neighbours of an ore are still stone when Sodium decides which faces of the ore to draw, so it would skip the
// faces that touch (now hidden) stone. While Xray is on, every face of a shown block is drawn, like Spectre's
// MixinBlock does for vanilla. Only used when Sodium is installed (frost.sodium.mixins.json).
package net.spectre.client.mixin.frost;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.spectre.client.module.impl.render.XrayModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap = false)
public abstract class FrostSodiumCullMixin {
    @Shadow(remap = false)
    protected BlockState state;

    @Inject(method = "shouldDrawSide", remap = false, require = 0, at = @At("HEAD"), cancellable = true)
    private void frost$xrayDrawSide(Direction side, CallbackInfoReturnable<Boolean> cir) {
        XrayModule.Snapshot xray = XrayModule.active;
        if (xray != null && state != null && xray.isWhitelisted(state.getBlock())) cir.setReturnValue(true);
    }
}
