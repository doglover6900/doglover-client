// Doglover Client 26.3 port (GPL-3.0-only, like Spectre).
// 26.3 draws the whole sky inside one render pass (SkyRenderer.render), but Doglover Sky (Spectre's SkyMesh, written
// for 26.2) uploads its meshes and opens its own render passes from inside the sky hooks. renderpearl refuses any
// command while another pass is open, which crashed the game as soon as the sky was switched on.
// SkyRenderer.render now gets this pass instead (CompatSkyMixin): it forwards everything to the real pass, and
// SkyMesh pauses it (closes the real pass) around its own work, after which it is reopened on the same targets
// without clearing them and with the default uniforms bound again. Vanilla's sky steps each set their own pipeline
// and buffers, so they carry on normally.
package net.spectre.client.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Collection;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import org.joml.Vector4fc;
import org.lwjgl.PointerBuffer;

public final class SkyPass implements RenderPass {
    private static SkyPass active;
    private static int paused;

    private final Supplier<String> label;
    private final GpuTextureView color;
    private final GpuTextureView depth;
    private RenderPass cur;

    private SkyPass(Supplier<String> label, GpuTextureView color, GpuTextureView depth) {
        this.label = label;
        this.color = color;
        this.depth = depth;
    }

    public static RenderPass open(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor,
                                  GpuTextureView depth, OptionalDouble clearDepth) {
        SkyPass p = new SkyPass(label, color, depth);
        p.cur = encoder.createRenderPass(label, color, clearColor, depth, clearDepth);
        active = p;
        paused = 0;
        return p;
    }

    /** Closes the sky's real pass so other commands may run; no-op outside the sky. */
    public static void pause() {
        if (active == null) return;
        if (paused++ == 0 && active.cur != null) {
            active.cur.close();
            active.cur = null;
        }
    }

    /** Reopens the sky's pass on the same targets (nothing cleared) after pause(). */
    public static void resume() {
        if (active == null || paused == 0) return;
        if (--paused == 0) active.reopen();
    }

    private void reopen() {
        if (cur != null) return;
        cur = RenderSystem.getDevice().createCommandEncoder().createRenderPass(label, color, Optional.empty(), depth, OptionalDouble.empty());
        RenderSystem.bindDefaultUniforms(cur);
    }

    private RenderPass pass() {
        if (cur == null) reopen();
        return cur;
    }

    @Override
    public void close() {
        if (cur != null) cur.close();
        cur = null;
        if (active == this) {
            active = null;
            paused = 0;
        }
    }

    @Override public void pushDebugGroup(Supplier<String> s) { pass().pushDebugGroup(s); }
    @Override public void popDebugGroup() { pass().popDebugGroup(); }
    @Override public void writeTimestamp(GpuQueryPool pool, int i) { pass().writeTimestamp(pool, i); }
    @Override public void setPipeline(CompiledRenderPipeline p) { pass().setPipeline(p); }
    @Override public void setUniform(String n, GpuTextureView v, GpuSampler s) { pass().setUniform(n, v, s); }
    @Override public void setUniform(String n, GpuBuffer b) { pass().setUniform(n, b); }
    @Override public void setUniform(String n, GpuBufferSlice b) { pass().setUniform(n, b); }
    @Override public void pushConstants(ByteBuffer b) { pass().pushConstants(b); }
    @Override public void enableScissor(int x, int y, int w, int h) { pass().enableScissor(x, y, w, h); }
    @Override public void disableScissor() { pass().disableScissor(); }
    @Override public void setVertexBuffer(int i, GpuBufferSlice b) { pass().setVertexBuffer(i, b); }
    @Override public void setIndexBuffer(GpuBuffer b, IndexType t) { pass().setIndexBuffer(b, t); }
    @Override public void drawIndexed(int a, int b, int c, int d, int e) { pass().drawIndexed(a, b, c, d, e); }
    @Override public void multiDrawIndexed(IntBuffer a, int b, int c, int d) { pass().multiDrawIndexed(a, b, c, d); }
    @Override public void multiDrawIndexed(PointerBuffer a, IntBuffer b, IntBuffer c, int d) { pass().multiDrawIndexed(a, b, c, d); }
    @Override public void drawIndexedIndirect(GpuBufferSlice a, int b) { pass().drawIndexedIndirect(a, b); }
    @Override public <T> void drawMultipleIndexed(Collection<RenderPass.Draw<T>> d, GpuBuffer b, IndexType t, Collection<String> u, T x) { pass().drawMultipleIndexed(d, b, t, u, x); }
    @Override public void draw(int a, int b, int c, int d) { pass().draw(a, b, c, d); }
    @Override public void multiDraw(IntBuffer a, int b, int c, int d) { pass().multiDraw(a, b, c, d); }
    @Override public void multiDraw(IntBuffer a, IntBuffer b, int c) { pass().multiDraw(a, b, c); }
    @Override public void drawIndirect(GpuBufferSlice a, int b) { pass().drawIndirect(a, b); }
}
