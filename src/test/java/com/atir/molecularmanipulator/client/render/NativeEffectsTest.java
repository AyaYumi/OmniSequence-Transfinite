package com.atir.molecularmanipulator.client.render;

import static org.junit.jupiter.api.Assertions.*;
import com.atir.molecularmanipulator.starcomputation.StarOrreryLayout;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.Vec3;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

class NativeEffectsTest {
    private static PoseStack poses() {
        var p = new PoseStack();
        p.last().pose().translation(17, -26, 3).rotateXYZ(.17F, .56F, -.4F).scale(-1.2F, .65F, 2.1F);
        return p;
    }

    @Test void backendMatchesBuild() {
        assertEquals(Boolean.getBoolean("omni.test.nativeEffects"), NativeEffects.AVAILABLE);
    }

    @Test void bulkAppendSurvivesGrowthAndImmediateVerticesOnEitherSide() {
        if (!NativeEffects.AVAILABLE) return;
        var format = DefaultVertexFormat.POSITION_COLOR;
        var data = NativeEffects.direct(16 * 1024);
        for (int i = 0; i < 1024; i++) data.putFloat(i).putFloat(-i).putFloat(2).putInt(0xff765432);
        data.flip();
        try (var storage = new ByteBufferBuilder(64)) {
            var builder = new BufferBuilder(storage, VertexFormat.Mode.QUADS, format);
            builder.addVertex(1, 2, 3);
            assertFalse(VanillaEffectBatch.append(builder, format, data, 0, 4));
            builder.setColor(-1);
            assertFalse(VanillaEffectBatch.append(builder, format, data, 0, 4));
            for (int i = 1; i < 4; i++) builder.addVertex(1, 2, 3).setColor(-1);
            assertFalse(VanillaEffectBatch.append(builder, DefaultVertexFormat.POSITION_TEX, data, 0, 4));
            assertFalse(VanillaEffectBatch.append(builder, format, data, 4, 1024));
            assertTrue(VanillaEffectBatch.append(builder, format, data, 0, 1024));
            for (int i = 0; i < 4; i++) builder.addVertex(-2, 3, 4).setColor(0x12345678);
            try (var result = builder.buildOrThrow()) {
                assertEquals(1032, result.drawState().vertexCount());
                var bytes = result.vertexBuffer();
                assertEquals(-1, bytes.slice(64, 1024 * 16).mismatch(data));
                assertEquals(1F, bytes.getFloat(0));
                assertEquals(-2F, bytes.getFloat(1028 * 16));
            }
            assertFalse(VanillaEffectBatch.append(builder, format, data, 0, 4));
        }
    }

    @Test void glyphBatchesMatchIndividualStrokesAcrossFlushes() {
        var pose = poses().last();
        var expected = new RecordingColorConsumer();
        var actual = new RecordingColorConsumer();
        var glyphs = new NativeEffects.Glyphs(pose, actual);
        var tangent = new Vec3(-.72, .02, .8);
        for (int i = 0; i < 527; i++) {
            int mask = StarOrreryCoreEffects.glyphMask(i);
            var origin = new Vec3(i*.18, i*.57, 7);
            StarOrreryCoreEffects.glyph(pose, expected, origin, tangent, mask, .13, 0x1247ab, i);
            glyphs.add(origin, tangent, mask, .13, 0x1247ab, i);
        }
        glyphs.flush();
        assertEquals(expected.vertices(), actual.vertices());
    }

    @Test void cachedColorsAndMaterialAppendWithoutOverwritingEarlierVertices() {
        var pose = poses().last();
        int color = 0x8123ab56;
        var mesh = LocalColorMesh.bake((unused, out) -> {
            for (int i = 0; i < 256; i++) out.addVertex(i, -i, 1).setColor(color);
        });
        var expected = new RecordingColorConsumer();
        for (int i = 0; i < 4; i++) expected.addVertex(0, 0, 0).setColor(-1);
        for (int tint : new int[]{color, 0x236734ac, 0x1a23ab56}) {
            for (int i = 0; i < 256; i++) expected.addVertex(pose, i, -i, 1).setColor(tint);
        }
        long ids = 0x0000abcd1234ef12L;
        var state = new SingularityVertexLayout.State(SingularityVertexLayout.of(
                SingularityVertexLayout.COLOR_MATERIAL_FORMAT), ids, false);
        var compact = new SingularityShaderVertices(state, (stack, address, count) -> {
            assertEquals(expected.vertices().size(), count);
            for (int i = 0; i < count; i++) assertEquals(ids, MemoryUtil.memGetLong(address + i * 24L + 16));
        });
        try (var prepared = new PreparedColorVertices()) {
            prepared.captureTarget(compact);
            var out = prepared.begin();
            for (int i = 0; i < 4; i++) out.addVertex(0, 0, 0).setColor(-1);
            mesh.submit(pose, out);
            mesh.tinted(pose, out, 0x236734ac);
            mesh.withOpacity(pose, out, 26);
            prepared.submit(compact);
            var actual = new RecordingColorConsumer();
            prepared.submit(actual);
            assertEquals(expected.vertices(), actual.vertices());
        }
    }

    @Test void anchorVisibilityAndInstanceBytesMatchOriginalAcrossViews() {
        if (!NativeEffects.AVAILABLE) return;
        int capacity = 0;
        for (int i = 0; i < 9; i++) capacity += StarOrreryLayout.slotCount(i);
        var instances = new StarOrreryGpuAnchors.Instances(capacity);
        var pose = poses().last().pose();
        for (var clip : new Matrix4f[]{new Matrix4f().ortho(-200, 200, -200, 200, -200, 200),
                new Matrix4f().perspective(1.2F, 1.5F, .1F, 200).rotateY(1.4F), new Matrix4f().translate(500,0,0)}) {
            var view = new FrustumIntersection(clip);
            for (int lit : new int[]{4, 9}) for (int quality = 0; quality <= 2; quality++) {
                var camera = new Vec3(70, 4, -6);
                float time = 897.781F;
                assertTrue(instances.prepare(lit, quality, camera, clip, pose, time));
                for (int kind = 0; kind < 4; kind++) {
                    try (var ref = new ByteBufferBuilder(1024); var result = new ByteBufferBuilder(1024)) {
                        var expected = new BufferBuilder(ref, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                        var actual = new BufferBuilder(result, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                        int count = 0;
                        for (int ring = 0; ring < lit; ring++) for (int slot = 0; slot < StarOrreryLayout.slotCount(ring); slot++) {
                            var p = StarOrreryAnchorEffects.marker(ring, slot);
                            if (!view.testSphere(p.getX(), p.getY(), p.getZ(), .4F)
                                    || StarOrreryAnchorEffects.detailLevel(quality, camera, p) != Math.min(kind, 2)) continue;
                            count++;
                            float phase = quality == 0 ? 0 : StarOrreryAnchorEffects.scanProgress(ring, slot, time);
                            StarOrreryGpuAnchors.instance(expected, pose, p.getX(), p.getY(), p.getZ(), phase,
                                    kind, StarOrreryAnchorEffects.tierColor(ring));
                        }
                        assertEquals(count, instances.count(kind));
                        if (count == 0) continue;
                        instances.submit(kind, actual);
                        try (var a = expected.buildOrThrow(); var b = actual.buildOrThrow()) {
                            assertEquals(-1, a.vertexBuffer().mismatch(b.vertexBuffer()));
                        }
                    }
                }
            }
        }
    }

    @Test void paletteKeepsPerVertexOpacity() {
        var pose = poses().last();
        int[] colors = {0x711223, 0x334455, 0x466224, 0x881733};
        var mesh = LocalColorMesh.bake((unused, out) -> {
            for (int i = 0; i < 256; i++) out.addVertex(i, i, 0).setColor(i << 24 | i % 4);
        });
        var actual = new RecordingColorConsumer();
        var expected = new RecordingColorConsumer();
        mesh.withPalette(pose, actual, colors);
        for (int i = 0; i < 256; i++) expected.addVertex(pose, i, i, 0).setColor(i << 24 | colors[i % 4]);
        assertEquals(expected.vertices(), actual.vertices());
    }
}
