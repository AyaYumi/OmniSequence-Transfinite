package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.client.render.SingularityLensProjection.ScreenBounds;
import java.lang.ref.WeakReference;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.GlStateBackup;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** Depth-clipped volume integration, followed by a native-resolution, depth-aware composition. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class StarOrreryNebulaRenderer {
    public static final float FIELD_RADIUS = 13.4F;
    private record Volume(Object owner, Matrix4f pose, float time, float flowTime, int quality, double distanceSqr,
            float fogStart, float fogEnd, int fogShape) {}
    private record Projection(Volume volume, Matrix4f clip, ScreenBounds bounds, ScreenBounds march, ScreenBounds source) {}
    private record History(WeakReference<Object> owner, Matrix4f clip, Matrix4f pose, ScreenBounds bounds,
            float time, float flowTime, float detail, float fogStart, float fogEnd, int shape, int frame) {}
    private static final List<Volume> PENDING = new ArrayList<>();
    private static final List<Projection> VISIBLE = new ArrayList<>();
    private static RenderTarget scene, volumeTarget, previous;
    private static History history;
    private static int frame;
    private static long lastUse;

    private StarOrreryNebulaRenderer() {}

    static boolean visible(int lit, double distanceSqr) { return lit > 0; }

    public static void enqueue(Object owner, PoseStack poses, int lit, float time, float flowTime, int quality, double distanceSqr) {
        if (quality > 0 && visible(lit, distanceSqr)) {
            // AFTER_LEVEL runs after vanilla disables terrain fog. Capture its real values here.
            PENDING.add(new Volume(owner, new Matrix4f(poses.last().pose()), time,
                    flowTime, quality, distanceSqr, RenderSystem.getShaderFogStart(),
                    RenderSystem.getShaderFogEnd(), RenderSystem.getShaderFogShape().getIndex()));
        }
    }

    static Matrix4f viewToNebula(Matrix4f pose, Matrix4f view) {
        return new Matrix4f(view).mul(pose).invert();
    }

    static int marchDimension(int size) { return Math.max(1, (size + 1) / 2); }

    /** Tiny distant volumes remain native-resolution; no blur or extra integration pass for them. */
    static boolean reducedResolution(SingularityLensProjection.ScreenBounds bounds) {
        return (long) bounds.width() * bounds.height() >= 128L * 128;
    }

    /** Preserve close full-quality rays. Use fewer samples only for small or distant disks. */
    static float samplingDetail(int quality, double distanceSqr, SingularityLensProjection.ScreenBounds bounds) {
        if (StarOrreryEffects.isDetailed(quality, distanceSqr)) return 1F;
        long pixels = (long) bounds.width() * bounds.height();
        int threshold = quality > 1 ? 128 : 224;
        if (StarOrreryPerformance.pressure() >= 1 && distanceSqr > 160D * 160D) return -1F;
        if (StarOrreryPerformance.pressure() == 2 && distanceSqr > 112D * 112D) return -1F;
        return pixels < threshold * threshold ? -1F : 0F;
    }

    /** Round outwards when mapping rectangles, including odd window sizes and boundary texels. */
    static SingularityLensProjection.ScreenBounds scaleBounds(SingularityLensProjection.ScreenBounds bounds,
            int fromWidth, int fromHeight, int toWidth, int toHeight) {
        int left = (int) ((long) bounds.x() * toWidth / fromWidth);
        int bottom = (int) ((long) bounds.y() * toHeight / fromHeight);
        int right = (int) (((long) (bounds.x() + bounds.width()) * toWidth + fromWidth - 1) / fromWidth);
        int top = (int) (((long) (bounds.y() + bounds.height()) * toHeight + fromHeight - 1) / fromHeight);
        return new SingularityLensProjection.ScreenBounds(left, bottom, right - left, top - bottom);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (EarlyFrameGeometry.shadowPass()) return;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) { PENDING.clear(); return; }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        frame++;
        if (PENDING.isEmpty() || OmniShaders.starOrreryNebula() == null
                || OmniShaders.starOrreryNebulaComposite() == null) {
            PENDING.clear();
            if (scene != null && System.nanoTime() - lastUse > 15_000_000_000L) release();
            return;
        }
        var target = Minecraft.getInstance().getMainRenderTarget();
        if (target.width <= 0 || target.height <= 0) { PENDING.clear(); return; }
        try (var state = new SavedState()) {
            StarOrreryPerformance.NEBULA.begin();
            RenderSystem.disableScissor();
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.disableColorLogicOp();
            RenderSystem.colorMask(true, true, true, true);
            boolean hardware = OmniShaders.starOrreryNebulaComposite().getUniform("HardwareBlend") != null;
            ScreenBounds shared = null;
            // One inverse projection/eye for every machine and both stages in this frame.
            var inverse = SingularityLensProjection.inverseProjection(event.getProjectionMatrix());
            var eye = SingularityLensProjection.viewOrigin(inverse);
            PENDING.sort(Comparator.comparingDouble(Volume::distanceSqr).reversed());
            for (var volume : PENDING) {
                var clipFromLocal = new Matrix4f(event.getProjectionMatrix())
                        .mul(event.getModelViewMatrix()).mul(volume.pose);
                var bounds = SingularityLensProjection.screenBounds(clipFromLocal, FIELD_RADIUS,
                        target.width, target.height);
                if (bounds.isEmpty()) continue;
                if (VISIBLE.isEmpty()) {
                    ensureTargets(target);
                    lastUse = System.nanoTime();
                    RenderSystem.disableDepthTest();
                    RenderSystem.depthMask(false);
                    RenderSystem.disableBlend();
                    RenderSystem.disableCull();
                }
                boolean reduced = reducedResolution(bounds);
                var marchBounds = scaleBounds(bounds, target.width, target.height, volumeTarget.width, volumeTarget.height)
                        .expand(1, volumeTarget.width, volumeTarget.height);
                // Every depth/color sample used by the padded low-resolution pass must be fresh.
                var sourceBounds = scaleBounds(marchBounds, volumeTarget.width, volumeTarget.height,
                        target.width, target.height).expand(1, target.width, target.height);
                var source = reduced ? sourceBounds : bounds;
                VISIBLE.add(new Projection(volume, clipFromLocal, bounds, marchBounds, source));
                shared = shared == null ? source : union(shared, source);
            }
            if (hardware && shared != null) copyScene(target, shared, GL11.GL_DEPTH_BUFFER_BIT);
            for (int index = 0; index < VISIBLE.size(); index++) {
                var projection = VISIBLE.get(index);
                var volume = projection.volume;
                var bounds = projection.bounds;
                var marchBounds = projection.march;
                boolean reduced = reducedResolution(bounds);
                var viewToLocal = viewToNebula(volume.pose, event.getModelViewMatrix());
                float detail = samplingDetail(volume.quality, volume.distanceSqr, bounds);
                if (!hardware) copyScene(target, projection.source, GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
                boolean temporal = hardware && index == VISIBLE.size() - 1 && reduced
                        && (long) bounds.width() * bounds.height() >= 256L * 256
                        && OmniShaders.starOrreryNebula().getUniform("HistoryMode") != null;
                var composite = OmniShaders.starOrreryNebulaComposite();
                var shader = OmniShaders.starOrreryNebula();
                // Resource packs can replace either pass independently. Both must agree on storage.
                boolean packed = temporal && shader.getUniform("PackedColumns") != null
                        && composite.getUniform("PackedColumns") != null;
                float left = packed ? marchBounds.x() : 0;
                float right = packed ? marchBounds.x() + marchBounds.width() : 0;
                if (reduced) {
                    if (temporal && previous == null) {
                        previous = halfTarget(target);
                        // RenderTarget.resize enables depth testing even for color-only targets.
                        RenderSystem.disableDepthTest();
                    }
                    RenderSystem.disableBlend();
                    volumeTarget.bindWrite(true);
                    shader.safeGetUniform("PackedColumns").set(left, right);
                    configureVolume(shader, volume, viewToLocal, inverse, eye, detail);
                    configureHistory(shader, volume, temporal, detail);
                    RenderSystem.setShader(() -> shader);
                    drawQuad(marchBounds, volumeTarget.width, volumeTarget.height);
                }
                target.bindWrite(true);
                composite.safeGetUniform("PackedColumns").set(left, right);
                configureVolume(composite, volume, viewToLocal, inverse, eye, detail);
                composite.setSampler("SceneColor", scene.getColorTextureId());
                composite.setSampler("VolumeColor", volumeTarget.getColorTextureId());
                composite.safeGetUniform("SceneSize").set((float) scene.width, (float) scene.height);
                composite.safeGetUniform("MarchBounds").set((float) marchBounds.x(), (float) marchBounds.y(),
                        (float) (marchBounds.x() + marchBounds.width() - 1),
                        (float) (marchBounds.y() + marchBounds.height() - 1));
                composite.safeGetUniform("IntegrateDirect").set(reduced ? 0 : 1);
                composite.safeGetUniform("HardwareBlend").set(hardware ? 1 : 0);
                if (hardware) {
                    RenderSystem.enableBlend();
                    RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
                }
                RenderSystem.setShader(() -> composite);
                drawQuad(bounds, target.width, target.height);
                if (temporal) {
                    // Swap only after the last volume. Earlier machines share the scratch target.
                    var tmp = previous;
                    previous = volumeTarget;
                    volumeTarget = tmp;
                    history = new History(new WeakReference<>(volume.owner), projection.clip, volume.pose, marchBounds,
                            volume.time, volume.flowTime, detail, volume.fogStart, volume.fogEnd, volume.fogShape, frame);
                }
            }
            if (VISIBLE.isEmpty() && scene != null && System.nanoTime() - lastUse > 15_000_000_000L) destroyTargets();
        } finally {
            StarOrreryPerformance.NEBULA.end();
            VISIBLE.clear();
            PENDING.clear();
        }
    }

    static ScreenBounds union(ScreenBounds a, ScreenBounds b) {
        int x = Math.min(a.x(), b.x()), y = Math.min(a.y(), b.y());
        return new ScreenBounds(x, y, Math.max(a.x() + a.width(), b.x() + b.width()) - x,
                Math.max(a.y() + a.height(), b.y() + b.height()) - y);
    }

    private static void configureHistory(ShaderInstance shader, Volume v, boolean temporal, float detail) {
        var h = history;
        boolean reuse = temporal && h != null && h.frame == frame - 1 && h.owner.get() == v.owner
                && h.detail == detail && h.shape == v.fogShape && h.fogStart == v.fogStart && h.fogEnd == v.fogEnd
                && Math.abs(h.time - v.time) <= .075F && Math.abs(h.flowTime - v.flowTime) <= .25F
                && h.pose.equals(v.pose, .12F);
        shader.safeGetUniform("HistoryMode").set(!temporal ? 0 : !reuse ? 1 : 2 + (frame & 1));
        shader.setSampler("HistoryColor", temporal ? previous.getColorTextureId() : scene.getColorTextureId());
        if (!reuse) return;
        shader.safeGetUniform("LastClip").set(h.clip);
        shader.safeGetUniform("LastBounds").set((float) h.bounds.x(), (float) h.bounds.y(),
                (float) (h.bounds.x() + h.bounds.width()), (float) (h.bounds.y() + h.bounds.height()));
    }

    private static void ensureTargets(RenderTarget target) {
        if (scene != null && (scene.width != target.width || scene.height != target.height
                || scene.isStencilEnabled() != target.isStencilEnabled())) destroyTargets();
        if (scene == null) {
            scene = new TextureTarget(target.width, target.height, true, Minecraft.ON_OSX);
            if (target.isStencilEnabled()) scene.enableStencil();
            scene.setFilterMode(GL11.GL_NEAREST);
        }
        if (volumeTarget == null) volumeTarget = halfTarget(target);
    }

    private static RenderTarget halfTarget(RenderTarget target) {
        var half = new TextureTarget(marchDimension(target.width), marchDimension(target.height), false, Minecraft.ON_OSX);
        GlStateManager._bindTexture(half.getColorTextureId());
        GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F,
                half.width, half.height, 0, GL11.GL_RGBA, GL11.GL_FLOAT, null);
        GlStateManager._bindTexture(0);
        return half;
    }

    private static void copyScene(RenderTarget target, ScreenBounds bounds, int mask) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
        int right = bounds.x() + bounds.width(), top = bounds.y() + bounds.height();
        GlStateManager._glBlitFrameBuffer(bounds.x(), bounds.y(), right, top, bounds.x(), bounds.y(), right, top,
                mask, GL11.GL_NEAREST);
    }

    private static void configureVolume(ShaderInstance shader, Volume volume, Matrix4f viewToLocal,
            Matrix4f inverse, Vector3f eye, float detail) {
        shader.setSampler("SceneDepth", scene.getDepthTextureId());
        shader.safeGetUniform("MarchSize").set((float) volumeTarget.width, (float) volumeTarget.height);
        shader.safeGetUniform("InverseProjection").set(inverse);
        shader.safeGetUniform("ViewToNebula").set(viewToLocal);
        shader.safeGetUniform("RayOrigin").set(eye);
        shader.safeGetUniform("FieldRadius").set(FIELD_RADIUS);
        shader.safeGetUniform("NebulaToCamera").set(volume.pose);
        shader.safeGetUniform("VolumeFogStart").set(volume.fogStart);
        shader.safeGetUniform("VolumeFogEnd").set(volume.fogEnd);
        shader.safeGetUniform("VolumeFogShape").set(volume.fogShape);
        shader.safeGetUniform("NebulaTime").set(volume.time);
        shader.safeGetUniform("FlowTime").set(volume.flowTime);
        shader.safeGetUniform("Detail").set(detail);
        shader.safeGetUniform("Dynamics").set(volume.quality > 0 ? 1F : 0F);
    }

    private static void drawQuad(SingularityLensProjection.ScreenBounds bounds, int width, int height) {
        float left = 2F * bounds.x() / width - 1F, bottom = 2F * bounds.y() / height - 1F;
        float right = 2F * (bounds.x() + bounds.width()) / width - 1F;
        float top = 2F * (bounds.y() + bounds.height()) / height - 1F;
        var mesh = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        mesh.addVertex(left, bottom, 0); mesh.addVertex(right, bottom, 0);
        mesh.addVertex(right, top, 0); mesh.addVertex(left, top, 0);
        BufferUploader.drawWithShader(mesh.buildOrThrow());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { release(); }

    private static void destroyTargets() {
        history = null;
        if (previous != null) { previous.destroyBuffers(); previous = null; }
        if (scene != null) { scene.destroyBuffers(); scene = null; }
        if (volumeTarget != null) { volumeTarget.destroyBuffers(); volumeTarget = null; }
    }

    public static void release() {
        RenderSystem.assertOnRenderThreadOrInit();
        PENDING.clear();
        if (scene != null || volumeTarget != null) {
            try (var state = new SavedState()) { destroyTargets(); }
        }
    }

    /** Allocation/resize and the extra viewport/sampler must not escape into Iris or the next effect. */
    private static final class SavedState implements AutoCloseable {
        private final GlStateBackup flags = new GlStateBackup();
        private final ShaderInstance shader = RenderSystem.getShader();
        private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        private final int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        private final int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        private final int array = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        private final int buffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        private final boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        private final int[] viewport = new int[4], textures = new int[3];
        private final float[] clearColor = new float[4];
        private final double clearDepth = GL11.glGetDouble(GL11.GL_DEPTH_CLEAR_VALUE);
        private final int activeTexture = GlStateManager._getActiveTexture();
        private final int activeBinding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        SavedState() {
            RenderSystem.backupGlState(flags);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
            for (int unit = 0; unit < textures.length; unit++) {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
                textures[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            }
            GlStateManager._activeTexture(activeTexture);
        }

        @Override public void close() {
            RenderSystem.setShader(() -> shader);
            GlStateManager._glUseProgram(program);
            BufferUploader.invalidate();
            GlStateManager._glBindVertexArray(array);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
            for (int unit = 0; unit < textures.length; unit++) {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
                GlStateManager._bindTexture(textures[unit]);
            }
            GlStateManager._activeTexture(activeTexture);
            GlStateManager._bindTexture(activeBinding);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
            RenderSystem.clearDepth(clearDepth);
            if (stencil) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.restoreGlState(flags);
        }
    }
}
