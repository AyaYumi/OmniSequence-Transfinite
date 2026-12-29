package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.resources.Identifier;
import java.lang.reflect.Method;

/** Two-sided ribbons need no duplicated back faces; solid structures use their own layers. */
public final class SingularityEffectLayers {
    private static final RenderType GLOW = layer("singularity_tianyi_glow", false);
    private static final RenderType CRYSTAL = layer("singularity_tianyi_crystal", true);
    private static final Identifier EFFECT_TEXTURE = Identifier.fromNamespaceAndPath(
            "molecularmanipulator", "textures/effect/singularity_white.png");
    private static final Identifier STAR_TEXTURE = Identifier.fromNamespaceAndPath(
            "molecularmanipulator", "textures/effect/singularity_star.png");
    private static final RenderType STAR = OmniRenderLayers.entity("singularity_stellar_core", STAR_TEXTURE, null);
    private static final RenderType SHADER_GLOW = shaderLayer("singularity_shader_glow", false);
    private static final RenderType SHADER_CRYSTAL = shaderLayer("singularity_shader_crystal", true);
    private static final RenderType HELIAN_GLOW = entityLayer("singularity_helian_glow", false);
    private static final RenderType HELIAN_CRYSTAL = entityLayer("singularity_helian_crystal", true);
    private static final Method IRIS_ACTIVE = irisActiveMethod();
    private static final Object IRIS_API = irisApi();

    private SingularityEffectLayers() {}
    static void initialize() { /* Load all pipelines before the registration event completes. */ }

    public static RenderType glow() { return GLOW; }
    public static RenderType crystal() { return CRYSTAL; }
    public static VertexConsumer glow(MultiBufferSource buffers) { return consumer(buffers, false); }
    public static VertexConsumer crystal(MultiBufferSource buffers) { return consumer(buffers, true); }
    public static VertexConsumer star(MultiBufferSource buffers) {
        if (!shadersActive()) return buffers.getBuffer(CRYSTAL);
        var gpu = GpuEffectLayers.consumer(buffers, STAR);
        return gpu != null ? gpu : new SingularityShaderVertices(buffers.getBuffer(STAR));
    }

    private static VertexConsumer consumer(MultiBufferSource buffers, boolean crystal) {
        boolean shaders = shadersActive();
        boolean entity = shaders && entityEffectsActive();
        var layer = shaders ? entity ? crystal ? HELIAN_CRYSTAL : HELIAN_GLOW
                : crystal ? SHADER_CRYSTAL : SHADER_GLOW : crystal ? CRYSTAL : GLOW;
        if (shaders) {
            var gpu = GpuEffectLayers.consumer(buffers, layer);
            if (gpu != null) return gpu;
        }
        var target = buffers.getBuffer(layer);
        return shaders ? new SingularityShaderVertices(target) : target;
    }
    private static Method irisActiveMethod() {
        try { return Class.forName("net.irisshaders.iris.api.v0.IrisApi").getMethod("isShaderPackInUse"); }
        catch (ReflectiveOperationException | LinkageError ignored) { return null; }
    }
    private static Object irisApi() {
        if (IRIS_ACTIVE == null) return null;
        try { return IRIS_ACTIVE.getDeclaringClass().getMethod("getInstance").invoke(null); }
        catch (ReflectiveOperationException | LinkageError ignored) { return null; }
    }
    public static boolean shadersActive() {
        if (IRIS_API == null) return false;
        try { return Boolean.TRUE.equals(IRIS_ACTIVE.invoke(IRIS_API)); }
        catch (ReflectiveOperationException ignored) { return false; }
    }
    private static boolean entityEffectsActive() {
        try {
            var iris = Class.forName("net.irisshaders.iris.Iris");
            var config = iris.getMethod("getIrisConfig").invoke(null);
            var name = (java.util.Optional<?>) config.getClass().getMethod("getShaderPackName").invoke(config);
            var pack = name.map(Object::toString).orElse("").toLowerCase(java.util.Locale.ROOT);
            return pack.contains("helian") || pack.contains("photon") || pack.contains("iterationrp");
        } catch (ReflectiveOperationException | LinkageError ignored) { return false; }
    }
    private static RenderType entityLayer(String name, boolean crystal) {
        return OmniRenderLayers.entity(name, EFFECT_TEXTURE, crystal ? BlendFunction.TRANSLUCENT : BlendFunction.LIGHTNING);
    }
    private static RenderType shaderLayer(String name, boolean crystal) {
        return OmniRenderLayers.beacon(name, crystal, crystal);
    }
    private static RenderType layer(String name, boolean crystal) {
        return OmniRenderLayers.color(name, crystal ? BlendFunction.TRANSLUCENT : BlendFunction.LIGHTNING, crystal, false, false);
    }
}
