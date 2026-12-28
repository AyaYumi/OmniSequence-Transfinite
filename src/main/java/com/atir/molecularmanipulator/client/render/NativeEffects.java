package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.diagnostics.RateLimitedLog;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Client-only CPU kernels. The original consumer still owns the layer and draw order. */
final class NativeEffects {
    static final int MESH = 0, RING = 1, TORUS = 2, SPHERE = 3, GLYPHS = 4, STRIP = 5;
    static final boolean AVAILABLE = load();
    private static final ThreadLocal<NativeEffects> WORK = ThreadLocal.withInitial(NativeEffects::new);
    private static final ConcurrentHashMap<Integer, ByteBuffer> ANGLES = new ConcurrentHashMap<>();
    private final ByteBuffer matrix = direct(80);
    private ByteBuffer scratch = direct(16384);
    private boolean submitting;

    private static boolean load() {
        if (!System.getProperty("os.name", "").startsWith("Windows") || !"amd64".equals(System.getProperty("os.arch"))
                || !Boolean.parseBoolean(System.getProperty("omni.nativeEffects", "true"))) return false;
        try (var source = NativeEffects.class.getResourceAsStream("/natives/omni/windows-x86_64/omni_effects.dll")) {
            if (source == null) return false;
            // Windows locks a loaded DLL until after deleteOnExit. Reuse one file per build.
            byte[] library = source.readAllBytes();
            String key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(library));
            var file = Path.of(System.getProperty("java.io.tmpdir"), "omni-effects-" + key + ".dll").toAbsolutePath();
            try {
                Files.write(file, library, StandardOpenOption.CREATE_NEW);
            } catch (FileAlreadyExistsException reused) {
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) != library.length
                        || !Arrays.equals(Files.readAllBytes(file), library)) throw new IOException("Invalid native cache");
            }
            System.load(file.toString());
            if (version() != 1) throw new UnsatisfiedLinkError("Incompatible effect library");
            return true;
        } catch (IOException | LinkageError | SecurityException | NoSuchAlgorithmException failure) {
            RateLimitedLog.warn("Using Java building effects", failure);
            return false;
        }
    }

    static ByteBuffer direct(int bytes) { return ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()); }
    static int rgba(int color) { return color & 0xFF00FF00 | color >>> 16 & 255 | (color & 255) << 16; }

    private static native int version();
    static native boolean anchors(ByteBuffer markers, ByteBuffer matrices, ByteBuffer output, int capacity,
            int count, int quality, double x, double y, double z, double time, double nearSq, double farSq);
    private static native int emit(int kind, ByteBuffer input, int n, int m, ByteBuffer matrix,
            ByteBuffer target, int offset, int stride, long material, int mask, int tint,
            double x, double y, double z, float a, float b, float c);

    static boolean mesh(Matrix4f pose, VertexConsumer out, ByteBuffer template, int count, int mask, int tint) {
        return template != null && WORK.get().write(pose, out, MESH, template, count, 0, count,
                mask, tint, Vec3.ZERO, 0, 0, 0);
    }

    static boolean palette(Matrix4f pose, VertexConsumer out, ByteBuffer template, int count, int[] colors) {
        if (template == null || colors.length != 4) return false;
        var work = WORK.get();
        for (int i = 0; i < 4; i++) work.matrix.putInt(64 + i*4, rgba(colors[i]) & 0xffffff);
        return work.write(pose, out, MESH, template, count, 4, count, 0, 0, Vec3.ZERO, 0, 0, 0);
    }

    static boolean strip(Matrix4f pose, VertexConsumer out, ByteBuffer data, int corners, int color) {
        // Java already reuses strip corners; a second per-vertex replay costs more than it saves.
        if (data == null || !(out instanceof PreparedColorVertices
                || out instanceof SingularityShaderVertices adapter && adapter.acceptsPreparedColor())) return false;
        int segments = data.capacity() / (corners * 12) - 1;
        return WORK.get().write(pose, out, STRIP, data, segments, corners, segments * (corners == 2 ? 8 : 32),
                0, color, Vec3.ZERO, 0, 0, 0);
    }

    static boolean shape(Matrix4f pose, VertexConsumer out, int kind, int n, int m, Vec3 center,
            float a, float b, float c, int color) {
        if (!AVAILABLE || n > 256 || m > 128) return false;
        int key = kind << 24 | n << 8 | m;
        var angles = ANGLES.get(key);
        if (angles == null) {
            if (ANGLES.size() >= 128) return false;
            angles = ANGLES.computeIfAbsent(key, ignored -> {
                var data = direct((n + m + 2) * 16);
                for (int i = 0; i <= n; i++) {
                    double angle = kind == SPHERE ? -Math.PI * .5 + Math.PI * (i / (double) n)
                            : Math.PI * 2 * (kind == TORUS ? i % n : i) / n;
                    data.putDouble(Math.cos(angle)).putDouble(Math.sin(angle));
                }
                if (m > 0) for (int j = 0; j <= m; j++) {
                    double angle = Math.PI * 2 * (kind == TORUS ? j % m : j) / m;
                    data.putDouble(Math.cos(angle)).putDouble(Math.sin(angle));
                }
                return data.flip();
            });
        }
        return WORK.get().write(pose, out, kind, angles, n, m, kind == RING ? 16 * n : 8 * n * m,
                0, color, center, a, b, c);
    }

    private boolean write(Matrix4f pose, VertexConsumer out, int kind, ByteBuffer input, int n, int m, int capacity,
            int mask, int tint, Vec3 center, float a, float b, float c) {
        if (submitting || capacity > 1_048_576) return false;
        var prepared = out instanceof PreparedColorVertices p ? p : null;
        var adapter = out instanceof SingularityShaderVertices s && s.acceptsPreparedColor() ? s : null;
        int stride = prepared != null ? prepared.stride() : adapter != null ? adapter.preparedColorStride() : 16;
        long materials = prepared != null ? prepared.materials() : adapter != null ? adapter.preparedColorMaterials() : 0;
        int offset = prepared == null ? 0 : prepared.count() * stride;
        if (prepared == null && scratch.capacity() < capacity * stride) {
            scratch = direct(Integer.highestOneBit(capacity * stride - 1) << 1);
        }
        ByteBuffer dst = prepared == null ? scratch : prepared.reserve(capacity);
        pose.get(0, matrix);
        int vertices = emit(kind, input, n, m, matrix, dst, offset, stride, materials,
                rgba(mask), rgba(tint), center.x, center.y, center.z, a, b, c);
        if (vertices < 0) return false;
        if (prepared != null) prepared.advance(vertices);
        else if (vertices != 0) {
            submitting = true;
            try { PreparedColorVertices.submitPacked(out, scratch, vertices, stride, materials); }
            finally { submitting = false; }
        }
        return true;
    }

    /** One pose per stream. Bound temporary storage even for large construction sites. */
    static final class Glyphs {
        private static final ThreadLocal<ByteBuffer> INPUT = ThreadLocal.withInitial(() -> direct(256 * 64));
        private final PoseStack.Pose pose;
        private final VertexConsumer out;
        private final ByteBuffer input;
        private int size;

        Glyphs(PoseStack.Pose pose, VertexConsumer out) {
            this.pose = pose;
            this.out = out;
            input = AVAILABLE && !WORK.get().submitting ? INPUT.get().clear() : null;
        }

        void add(Vec3 origin, Vec3 tangent, int mask, double pixel, int color, int alpha) {
            add(origin.x, origin.y, origin.z, tangent, mask, pixel, color, alpha);
        }

        void add(double x, double y, double z, Vec3 tangent, int mask, double pixel, int color, int alpha) {
            if (input == null) {
                StarOrreryCoreEffects.glyph(pose, out, new Vec3(x, y, z), tangent, mask, pixel, color, alpha);
                return;
            }
            input.putDouble(x).putDouble(y).putDouble(z)
                    .putDouble(tangent.x).putDouble(tangent.y).putDouble(tangent.z)
                    .putDouble(pixel).putInt(mask).putInt(rgba(OmniRenderGeometry.argb(color, alpha)));
            if (++size == 256) flush();
        }

        void flush() {
            if (size == 0) return;
            if (!WORK.get().write(pose.pose(), out, GLYPHS, input, size, 0, size * 40, 0, 0, Vec3.ZERO, 0, 0, 0))
                throw new IllegalStateException("Invalid glyph buffer");
            input.clear();
            size = 0;
        }
    }
}
