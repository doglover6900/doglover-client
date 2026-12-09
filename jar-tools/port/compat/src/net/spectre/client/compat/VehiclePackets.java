// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Vehicle Anti-Kick, made to work with 26.3's vehicle-move packet, which became a record holding a
// PositionAndRotation instead of separate position/rotation fields. The 26.3 build points the old calls here.
package net.spectre.client.compat;

import net.minecraft.core.PositionAndRotation;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.world.phys.Vec3;

public final class VehiclePackets {
    private VehiclePackets() {}

    public static ServerboundMoveVehiclePacket create(Vec3 position, float yRot, float xRot, boolean onGround) {
        return new ServerboundMoveVehiclePacket(PositionAndRotation.of(position, yRot, xRot), onGround);
    }

    public static Vec3 position(ServerboundMoveVehiclePacket packet) {
        return packet.movingTo().position();
    }

    public static float yRot(ServerboundMoveVehiclePacket packet) {
        return packet.movingTo().yRot();
    }

    public static float xRot(ServerboundMoveVehiclePacket packet) {
        return packet.movingTo().xRot();
    }
}
