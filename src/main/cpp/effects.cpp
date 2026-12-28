#include <jni.h>
#include <emmintrin.h>
#include <cmath>
#include <cstdint>
#include <cstring>

// Only direct byte buffers cross the boundary. No GL calls or retained JVM pointers.
namespace {
using Byte = unsigned char;
using Color = std::uint32_t;
struct Vertex { float x, y, z; Color rgba; };
struct Angle { double c, s; };
struct Glyph { double x, y, z, tx, ty, tz, pixel; Color mask, rgba; };
static_assert(sizeof(Vertex) == 16 && sizeof(Glyph) == 64);

Byte* bytes(JNIEnv* env, jobject buffer, jlong size) {
    if (!buffer || env->GetDirectBufferCapacity(buffer) < size) return nullptr;
    return static_cast<Byte*>(env->GetDirectBufferAddress(buffer));
}

struct Transform {
    __m128 x, y, z, translation;
    explicit Transform(const float* m) : x(_mm_loadu_ps(m)), y(_mm_loadu_ps(m+4)),
        z(_mm_loadu_ps(m+8)), translation(_mm_loadu_ps(m+12)) {}
    Vertex point(float a, float b, float c, Color color) const {
        // Match JOML's nested x + (y + (z + translation)) without FMA contraction.
        auto p = _mm_add_ps(_mm_mul_ps(z, _mm_set1_ps(c)), translation);
        p = _mm_add_ps(_mm_mul_ps(y, _mm_set1_ps(b)), p);
        p = _mm_add_ps(_mm_mul_ps(x, _mm_set1_ps(a)), p);
        alignas(16) float result[4];
        _mm_store_ps(result, p);
        return {result[0], result[1], result[2], color};
    }
};

struct Writer {
    Byte* dst;
    int stride;
    jlong material;
    void put(Vertex v) {
        std::memcpy(dst, &v, sizeof(v));
        if (stride == 24) std::memcpy(dst + 16, &material, 8);
        dst += stride;
    }
    void quad(Vertex a, Vertex b, Vertex c, Vertex d) { put(a); put(b); put(c); put(d); }
};

void glyphs(const Transform& t, Writer& out, const Glyph* items, int count) {
    for (int i = 0; i < count; ++i) {
        const auto& g = items[i];
        for (int row = 0; row < 5; ++row) {
            unsigned bits = (g.mask >> (12 - row * 3)) & 7;
            for (int col = 0; col < 3;) {
                if (!(bits & (4u >> col))) { ++col; continue; }
                double start = (col - 1.5) * g.pixel;
                do { ++col; } while (col < 3 && (bits & (4u >> col)));
                double end = (col - 1.5) * g.pixel - .018;
                auto corner = [&](double side, double height) {
                    return t.point(float(g.x + g.tx * side), float(g.y + g.ty * side - row * g.pixel + height),
                                   float(g.z + g.tz * side), g.rgba);
                };
                double h = -g.pixel + .018;
                out.quad(corner(start, 0), corner(end, 0), corner(end, h), corner(start, h));
            }
        }
    }
}

void shape(const Transform& t, Writer& out, int kind, const Angle* angles, int n, int m,
           double x, double y, double z, float a, float b, float c, Color color) {
    if (kind == 1) { // Four one-sided walls of an annular prism.
        Vertex last[4];
        for (int i = 0; i <= n; ++i) {
            float u = float(angles[i].c), v = float(angles[i].s);
            Vertex next[] = {t.point(u*a, c, v*a, color), t.point(u*b, c, v*b, color),
                             t.point(u*a, -c, v*a, color), t.point(u*b, -c, v*b, color)};
            if (i) {
                out.quad(last[0], last[1], next[1], next[0]);
                out.quad(next[2], next[3], last[3], last[2]);
                out.quad(last[2], next[2], next[0], last[0]);
                out.quad(next[3], last[3], last[1], next[1]);
            }
            std::memcpy(last, next, sizeof(last));
        }
        return;
    }
    const auto* minor = angles + n + 1;
    auto point = [&](int i, int j) {
        if (kind == 2) {
            double r = a + b * minor[j].c;
            return t.point(float(x + r * angles[i].c), float(y + b * minor[j].s), float(z + r * angles[i].s), color);
        }
        return t.point(float(x + minor[j].c * (angles[i].c * a)), float(y + angles[i].s * b),
                       float(z + minor[j].s * (angles[i].c * c)), color);
    };
    // Java bounds the minor axis at 128. Roll a single row in place so each
    // shared grid point is transformed once, including the exact seam samples.
    Vertex row[129];
    if (m <= 128) for (int j = 0; j <= m; ++j) row[j] = point(0, j);
    for (int i = 0; i < n; ++i) {
        auto first = m <= 128 ? row[0] : point(i, 0), second = point(i+1, 0);
        if (m <= 128) row[0] = second;
        for (int j = 1; j <= m; ++j) {
            auto third = point(i+1, j), fourth = m <= 128 ? row[j] : point(i, j);
            if (m <= 128) row[j] = third;
            if (kind == 2) {
                out.quad(first, second, third, fourth);
                out.quad(fourth, third, second, first);
            } else {
                out.quad(first, fourth, third, second);
                out.quad(second, third, fourth, first);
            }
            first = fourth; second = third;
        }
    }
}
} // namespace

#define JNI_EFFECT(name) Java_com_atir_molecularmanipulator_client_render_NativeEffects_##name
extern "C" JNIEXPORT jint JNICALL JNI_EFFECT(version)(JNIEnv*, jclass) { return 1; }

extern "C" JNIEXPORT jint JNICALL JNI_EFFECT(emit)(JNIEnv* env, jclass, jint kind, jobject input,
        jint n, jint m, jobject matrix, jobject dest, jint offset, jint stride, jlong material,
        jint mask, jint tint, jdouble x, jdouble y, jdouble z, jfloat a, jfloat b, jfloat c) {
    if (n < 1 || n > 1048576 || m < 0 || m > 4096 || offset < 0 || (stride != 16 && stride != 24)) return -1;
    jlong vertices, size;
    switch (kind) {
        case 0: vertices = n; size = n * 16LL; break;
        case 1: vertices = n * 16LL; size = (n+1) * 16LL; break;
        case 2: case 3: vertices = n * 8LL * m; size = (n + m + 2) * 16LL; break;
        case 4: vertices = n * 40LL; size = n * 64LL; break;
        case 5:
            if (m != 2 && m != 4) return -1;
            vertices = n * (m == 2 ? 8LL : 32LL); size = (n+1) * m * 12LL; break;
        default: return -1;
    }
    if (vertices <= 0 || vertices > 1048576 || vertices % 4) return -1;
    auto* src = bytes(env, input, size);
    auto* pose = bytes(env, matrix, kind == 0 && m == 4 ? 80 : 64);
    auto* dst = bytes(env, dest, offset + vertices * stride);
    if (!src || !pose || !dst) return -1;
    Transform t(reinterpret_cast<const float*>(pose));
    Writer out{dst + offset, stride, material};
    if (kind == 0) {
        auto* mesh = reinterpret_cast<const Vertex*>(src);
        auto* palette = reinterpret_cast<const Color*>(pose + 64);
        for (int i = 0; i < n; ++i) {
            auto v = mesh[i];
            Color color = (v.rgba & mask) | tint;
            if (m == 4) {
                unsigned index = (v.rgba >> 16) & 255;
                if (index >= 4 || (v.rgba & 65535)) return -1;
                color = (v.rgba & 0xff000000) | palette[index];
            }
            out.put(t.point(v.x, v.y, v.z, color));
        }
    } else if (kind == 4) {
        glyphs(t, out, reinterpret_cast<const Glyph*>(src), n);
    } else if (kind == 5) {
        auto* xyz = reinterpret_cast<const float*>(src);
        Vertex sections[2][4];
        for (int i = 0; i <= n; ++i) {
            auto* prev = sections[(i+1) & 1];
            auto* next = sections[i & 1];
            for (int j = 0; j < m; ++j, xyz += 3) next[j] = t.point(xyz[0], xyz[1], xyz[2], tint);
            if (i == 0) continue;
            for (int j = 0; j < (m == 2 ? 1 : 4); ++j) {
                int k = (j + 1) & (m-1);
                out.quad(prev[j], next[j], next[k], prev[k]);
                out.quad(prev[k], next[k], next[j], prev[j]);
            }
        }
    } else {
        shape(t, out, kind, reinterpret_cast<const Angle*>(src), n, m, x, y, z, a, b, c, tint);
    }
    return jint((out.dst - dst - offset) / stride);
}

// Match the four POSITION_TEX corners consumed by the existing instanced anchor shader.
extern "C" JNIEXPORT jboolean JNICALL JNI_EFFECT(anchors)(JNIEnv* env, jclass, jobject input,
        jobject matrices, jobject output, jint capacity, jint count, jint quality, jdouble x,
        jdouble y, jdouble z, jdouble time, jdouble nearSq, jdouble farSq) {
    struct Marker { float x, y, z; Color rgb; int ring, slot; };
    static_assert(sizeof(Marker) == 24);
    if (count < 1 || count > capacity || capacity > 65536 || quality < 0 || quality > 2) return JNI_FALSE;
    auto* markers = reinterpret_cast<const Marker*>(bytes(env, input, 24LL * count));
    auto* m = reinterpret_cast<const float*>(bytes(env, matrices, 64 + 6 * 16));
    auto* dst = bytes(env, output, 16 + 4LL * capacity * 80);
    if (!markers || !m || !dst) return JNI_FALSE;
    int counts[4]{};
    Transform t(m);
    for (int i = 0; i < count; ++i) {
        const auto& p = markers[i];
        bool visible = true;
        for (int k = 16; k < 40; k += 4) {
            if (m[k]*p.x + m[k+1]*p.y + m[k+2]*p.z + m[k+3] < -.4f) { visible = false; break; }
        }
        if (!visible) continue;
        double dx = x - p.x, dy = y - p.y, dz = z - p.z;
        double d = dx*dx + dy*dy + dz*dz;
        int group = quality == 0 || d >= farSq ? 0 : quality == 1 || d >= nearSq ? 1 : 2;
        double scan = time - p.slot * .61803398875 - p.ring * .173;
        float phase = quality ? float(scan - std::floor(scan)) : 0.f;
        auto origin = t.point(p.x, p.y, p.z, 0);
        float record[20] = {origin.x, origin.y, origin.z, phase, float(group),
                m[0], m[1], m[2], float((p.rgb >> 16) & 255), float((p.rgb >> 8) & 255),
                m[4], m[5], m[6], float(p.rgb & 255), 0, m[8], m[9], m[10], 0, 0};
        std::memcpy(dst + 16 + (group * capacity + counts[group]++) * 80, record, 80);
        if (group == 2) {
            record[4] = 3;
            std::memcpy(dst + 16 + (3 * capacity + counts[3]++) * 80, record, 80);
        }
    }
    std::memcpy(dst, counts, sizeof(counts));
    return JNI_TRUE;
}
