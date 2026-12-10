// Doglover Client (new file, not part of Spectre): less CPU for the Doglover Sky.
// Spectre rebuilt and re-uploaded the whole sky dome and the sun's corona rays on every frame. The dome's colours
// only follow the time of day and the weather, so Doglover rebuilds it 20 times a second; the corona's slow ray
// shimmer is rebuilt 60 times a second. In between, the meshes already on the GPU are drawn again as they are.
// Called from AtmosphereSky.renderDome and SkyScenery.sun (patched by dogui/Patch.java).
package net.spectre.client.module.impl.render;

import java.util.Map;
import java.util.WeakHashMap;

public final class DogSky {
    static final long DOME_NANOS = 50_000_000L;     // 20 rebuilds a second
    static final long CORONA_NANOS = 16_000_000L;   // about 60 a second

    private static final Map<Object, long[]> LAST = new WeakHashMap<>();

    private DogSky() {}

    /** True when the mesh was built less than {@code nanos} ago (and is still built), so it can be drawn as it is. */
    static boolean fresh(SkyMesh mesh, long nanos) {
        if (mesh == null || !mesh.isBuilt()) return false;
        long now = System.nanoTime();
        long[] at = LAST.computeIfAbsent(mesh, k -> new long[]{now - nanos - 1});
        if (now - at[0] < nanos) return true;
        at[0] = now;
        return false;
    }

    /** AtmosphereSky.renderDome: reuse the dome mesh while it is fresh. */
    public static boolean skipDome(SkyMesh dome) {
        return fresh(dome, DOME_NANOS);
    }

    /** SkyScenery.sun: reuse the sun disc and corona when nothing about them changed and the corona is fresh. */
    public static boolean skipSun(SkyMesh corona, SkyMesh sun, int builtTint, int tint, float alpha) {
        if (alpha <= 0.002f || sun == null || !sun.isBuilt() || builtTint != tint) return false;
        return fresh(corona, CORONA_NANOS);
    }
}
