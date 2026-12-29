package com.atir.molecularmanipulator.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Clips actual POSITION_COLOR polygons to the printing plane, including partially intersected faces. */
public final class MatterLayerClipper implements VertexConsumer {
    private final VertexConsumer output;
    private final Vec3 origin, normal;
    private final Vector3f transformed = new Vector3f();
    private final Point[] quad = {new Point(), new Point(), new Point(), new Point()};
    private int count;
    // A non-planar quad can cross the plane on all four edges.
    private final Point[] crossings = {new Point(), new Point(), new Point(), new Point()};
    private final Point[] clipped = new Point[6];

    private static final class Point {
        double x, y, z, distance;
        int r, g, b, a;

        void interpolate(Point p, Point q, double t) {
            x = p.x + (q.x - p.x) * t;
            y = p.y + (q.y - p.y) * t;
            z = p.z + (q.z - p.z) * t;
            r = mix(p.r, q.r, t);
            g = mix(p.g, q.g, t);
            b = mix(p.b, q.b, t);
            a = mix(p.a, q.a, t);
        }

        private static int mix(int a, int b, double t) { return (int) Math.round(a + (b - a) * t); }
    }

    public MatterLayerClipper(VertexConsumer output, PoseStack.Pose pose, float height) {
        this.output = output;
        var point = pose.pose().transformPosition(new Vector3f(0, height, 0));
        var direction = pose.normal().transform(new Vector3f(0, 1, 0)).normalize();
        origin = new Vec3(point.x,point.y,point.z); normal = new Vec3(direction.x,direction.y,direction.z);
    }

    @Override public VertexConsumer addVertex(org.joml.Matrix4fc pose, float x, float y, float z) {
        pose.transformPosition(x, y, z, transformed);
        return addVertex(transformed.x, transformed.y, transformed.z);
    }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
        var p = quad[count];
        p.x = x; p.y = y; p.z = z;
        p.distance = (x - origin.x) * normal.x + (y - origin.y) * normal.y + (z - origin.z) * normal.z;
        return this;
    }

    @Override public VertexConsumer setColor(int color) {
        return setColor(color >>> 16 & 255, color >>> 8 & 255, color & 255, color >>> 24);
    }

    @Override public VertexConsumer setColor(int r, int g, int b, int a) {
        var p = quad[count];
        p.r = r; p.g = g; p.b = b; p.a = a;
        if (++count == 4) {
            count = 0;
            clip();
        }
        return this;
    }

    private void clip() {
        int mask = 0;
        for (int i = 0; i < 4; i++) if (quad[i].distance <= 1e-6) mask |= 1 << i;
        if (mask == 0) return;
        if (mask == 15) {
            for (var p : quad) emit(p);
            return;
        }
        int size = 0;
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) & 3;
            var p = quad[i];
            var q = quad[next];
            boolean inside = (mask & (1 << i)) != 0;
            if (inside) clipped[size++] = p;
            if (inside != ((mask & (1 << next)) != 0)) {
                crossings[i].interpolate(p, q, Math.clamp(p.distance / (p.distance - q.distance), 0, 1));
                clipped[size++] = crossings[i];
            }
        }
        if (size == 4) {
            for (int i = 0; i < size; i++) emit(clipped[i]);
            return;
        }
        for (int i = 1; i + 1 < size; i++) {
            emit(clipped[0]); emit(clipped[i]); emit(clipped[i + 1]); emit(clipped[i + 1]);
        }
    }

    private void emit(Point p) { output.addVertex((float)p.x, (float)p.y, (float)p.z).setColor(p.r, p.g, p.b, p.a); }
    @Override public VertexConsumer setUv(float u,float v){throw new UnsupportedOperationException("POSITION_COLOR only");}
    @Override public VertexConsumer setUv1(int u,int v){throw new UnsupportedOperationException("POSITION_COLOR only");}
    @Override public VertexConsumer setUv2(int u,int v){throw new UnsupportedOperationException("POSITION_COLOR only");}
    @Override public VertexConsumer setLineWidth(float width) { return this; }
    @Override public VertexConsumer setNormal(float x,float y,float z){throw new UnsupportedOperationException("POSITION_COLOR only");}
}
