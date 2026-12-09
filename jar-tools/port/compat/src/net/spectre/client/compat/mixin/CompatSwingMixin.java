// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Slow Swing and Swing Animation's swing speed, rewritten for 26.3: the swing length is now worked out
// in LivingEntity.getModifiedSwingDuration and kept in a SwingState, instead of getCurrentSwingDuration.
package net.spectre.client.compat.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.impl.misc.SlowSwingModule;
import net.spectre.client.module.impl.render.SwingAnimationModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class CompatSwingMixin {
    private boolean doglover$isLocalPlayer() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.player != null && (Object) this == mc.player;
    }

    @Inject(method = "getModifiedSwingDuration", at = @At("RETURN"), cancellable = true)
    private void doglover$swingDuration(SwingAnimation animation, CallbackInfoReturnable<Integer> cir) {
        if (!doglover$isLocalPlayer()) return;
        int ticks = cir.getReturnValueI();
        SlowSwingModule slow = ModuleRegistry.get(SlowSwingModule.class);
        if (slow != null && slow.isEnabled()) ticks = slow.getModifiedSwingDuration(ticks);
        SwingAnimationModule style = SwingAnimationModule.active;
        if (style != null) ticks = style.swingTicks(ticks);
        if (ticks != cir.getReturnValueI()) cir.setReturnValue(Math.max(1, ticks));
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", at = @At("RETURN"))
    private void doglover$latchSwing(InteractionHand hand, SwingAnimation animation, boolean sendPacket, CallbackInfoReturnable<Boolean> cir) {
        SwingAnimationModule style = SwingAnimationModule.active;
        if (style != null && cir.getReturnValueZ() && doglover$isLocalPlayer()) style.latch();
    }
}
