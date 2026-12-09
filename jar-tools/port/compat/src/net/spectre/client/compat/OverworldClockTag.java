// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// Added to Minecraft's client clocks by CompatTimeMixins so the overworld clock can be recognised.
package net.spectre.client.compat;

public interface OverworldClockTag {
    void doglover$setOverworld(boolean overworld);
}
