// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Time Changer, rewritten for 26.3: each world clock is now its own ClientClockInstance, read through
// totalTicks(). The overworld clock is tagged when it is looked up, and while Time Changer is on it reports
// the chosen time. The real clock keeps ticking underneath, so turning the module off goes straight back.
package net.spectre.client.compat.mixin;

import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.spectre.client.compat.OverworldClockTag;
import net.spectre.client.module.impl.render.TimeChangerModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class CompatTimeMixins {
    private CompatTimeMixins() {}

    @Mixin(ClientClockManager.class)
    public abstract static class Manager {
        @Inject(method = "getInstance(Lnet/minecraft/core/Holder;)Lnet/minecraft/client/ClientClockManager$ClientClockInstance;", at = @At("RETURN"))
        private void doglover$tag(Holder<WorldClock> clock, CallbackInfoReturnable<ClientClockManager.ClientClockInstance> cir) {
            if (cir.getReturnValue() instanceof OverworldClockTag tag) tag.doglover$setOverworld(clock.is(WorldClocks.OVERWORLD));
        }
    }

    @Mixin(ClientClockManager.ClientClockInstance.class)
    public abstract static class Instance implements OverworldClockTag {
        @Unique private boolean doglover$overworld;

        @Override
        public void doglover$setOverworld(boolean overworld) { doglover$overworld = overworld; }

        @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
        private void doglover$forcedTime(CallbackInfoReturnable<Long> cir) {
            TimeChangerModule time = TimeChangerModule.active;
            if (doglover$overworld && time != null) cir.setReturnValue(time.forcedDayTime());
        }

        @Inject(method = "partialTick", at = @At("RETURN"), cancellable = true)
        private void doglover$forcedPartial(CallbackInfoReturnable<Float> cir) {
            if (doglover$overworld && TimeChangerModule.active != null) cir.setReturnValue(0f);
        }
    }
}
