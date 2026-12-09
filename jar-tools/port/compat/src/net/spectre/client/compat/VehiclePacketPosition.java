// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Takes the place of the 26.2 accessor AccessorBoatFlyServerboundMoveVehiclePacket (mc26.3.map renames it to
// this). CompatMoveVehiclePacketMixin adds it to 26.3's vehicle-move packet, so Vehicle Anti-Kick can still
// change the height the packet reports.
package net.spectre.client.compat;

import net.minecraft.world.phys.Vec3;

public interface VehiclePacketPosition {
    void spectre$setPosition(Vec3 position);
}
