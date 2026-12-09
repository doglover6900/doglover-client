// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Lets Vehicle Anti-Kick change the position in 26.3's vehicle-move packet (a record), keeping its rotation.
package net.spectre.client.compat.mixin;

import net.minecraft.core.PositionAndRotation;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.compat.VehiclePacketPosition;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ServerboundMoveVehiclePacket.class)
public abstract class CompatMoveVehiclePacketMixin implements VehiclePacketPosition {
    @Shadow @Final @Mutable private PositionAndRotation movingTo;

    @Override
    public void spectre$setPosition(Vec3 position) {
        movingTo = PositionAndRotation.of(position, movingTo.yRot(), movingTo.xRot());
    }
}
