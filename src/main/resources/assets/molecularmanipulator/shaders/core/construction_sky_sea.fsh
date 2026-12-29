#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

#moj_import <minecraft:fog.glsl>

in float vertexDistance;
in vec2 seaUV;
in vec3 worldOffset;
in vec4 vertexColor;

out vec4 fragColor;

const float TAU = 6.28318530718;

float hash21(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec2 hash22(vec2 p) {
    return vec2(hash21(p + vec2(4.1, 11.3)), hash21(p + vec2(17.7, 2.9)));
}

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(cell), hash21(cell + vec2(1.0, 0.0)), f.x),
        mix(hash21(cell + vec2(0.0, 1.0)), hash21(cell + vec2(1.0, 1.0)), f.x),
        f.y
    );
}

float fbm(vec2 p) {
    float v = 0.0;
    float w = 0.52;
    mat2 rot = mat2(1.62, 1.18, -1.18, 1.62);
    for (int i = 0; i < 4; i++) {
        v += noise(p) * w;
        p = rot * p + vec2(13.7, 7.9);
        w *= 0.5;
    }
    return v;
}

mat2 rot2(float a) {
    float s = sin(a), c = cos(a);
    return mat2(c, -s, s, c);
}

// Sharp pinpoint starfield layer with color temperature variation and subtle scintillation.
vec3 pinpointStars(vec2 uv, float scale, float density, float time, float seed) {
    vec2 g = uv * scale;
    vec2 cell = floor(g);
    vec2 f = fract(g);
    float rnd = hash21(cell + seed);
    if (rnd < density) return vec3(0.0);

    vec2 center = 0.16 + 0.68 * hash22(cell + seed * 1.7);
    vec2 d = f - center;
    float dist = length(d);
    float px = max(fwidth(dist), 0.014);
    float size = mix(0.032, 0.095, hash21(cell + seed * 3.1));
    float core = 1.0 - smoothstep(size * 0.45 - px, size + px, dist);
    float halo = exp(-dist * 14.0) * 0.25;

    float twinkle = 0.68 + 0.32 * sin(time * (2.4 + rnd * 4.5) + rnd * 47.0);
    float mag = mix(0.45, 1.45, pow((rnd - density) / max(1.0 - density, 0.001), 1.6));

    float temp = hash21(cell + seed * 5.3);
    vec3 col = temp < 0.35
        ? vec3(0.68, 0.88, 1.00)
        : (temp < 0.72 ? vec3(0.98, 0.99, 1.00) : vec3(1.00, 0.86, 0.64));
    return col * (core + halo) * twinkle * mag;
}

// Crisp 4-pointed hero diamond stars embedded inside the cosmic spiral arms.
vec3 diamondStars(vec2 uv, float scale, float time) {
    vec2 g = uv * scale;
    vec2 cell = floor(g);
    vec2 f = fract(g);
    float rnd = hash21(cell + 71.3);
    if (rnd < 0.83) return vec3(0.0);

    vec2 center = 0.22 + 0.56 * hash22(cell + 19.4);
    vec2 d = abs(f - center);
    float r = length(d);
    float px = max(fwidth(r), 0.012);
    float span = mix(0.18, 0.34, hash21(cell + 37.9));
    vec2 n = d / span;
    float sx = (1.0 - smoothstep(0.08 * (1.0 - n.x) - px, 0.08 * (1.0 - n.x) + px, n.y)) * (1.0 - smoothstep(0.90, 1.0, n.x));
    float sy = (1.0 - smoothstep(0.08 * (1.0 - n.y) - px, 0.08 * (1.0 - n.y) + px, n.x)) * (1.0 - smoothstep(0.90, 1.0, n.y));
    float core = 1.0 - smoothstep(0.15 - px, 0.17 + px, n.x + n.y);
    float star = clamp(max(max(sx, sy), core), 0.0, 1.0);
    if (star <= 0.001) return vec3(0.0);

    float twinkle = 0.65 + 0.35 * sin(time * (2.2 + rnd * 3.8) + rnd * 61.0);
    float tint = hash21(cell + 91.1);
    vec3 col = tint < 0.45 ? vec3(0.70, 0.94, 1.00) : vec3(1.00, 0.90, 0.68);
    return mix(col, vec3(1.0, 0.99, 0.96), core * 0.75) * star * twinkle * 1.45;
}

void main() {
    float open = clamp(vertexColor.a, 0.0, 1.0);
    float fog = (1.0 - linear_fog_value(vertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd));
    if (open <= 0.004 || fog < 0.004) discard;
    bool detailed = vertexColor.r > 0.5;

    vec2 p = seaUV * 2.0 - 1.0;
    float r = length(p);
    if (r >= 1.0) discard;

    // Vanilla GameTime wraps every 1200s; keep periodic motion smooth.
    float time = GameTime * 1200.0;
    float spin = -time * TAU / 96.0 + (1.0 - open) * 2.2;

    // Organic cloud-feathered sky rift silhouette (ZERO hard white outline!).
    vec2 rimUv = rot2(spin * 0.25) * p;
    vec2 rimPoint = rimUv * 3.2 + vec2(cos(time * TAU / 120.0), sin(time * TAU / 120.0)) * 0.45;
    float rimWarpA = (detailed ? fbm(rimPoint) : noise(rimPoint)) - 0.5;
    float rimWarpB = noise(rimUv * 7.8 - vec2(sin(time * TAU / 80.0), cos(time * TAU / 80.0)) * 0.55) - 0.5;
    float organicR = (r + rimWarpA * 0.20 + rimWarpB * 0.08) / max(open, 0.001);

    float coreMask = 1.0 - smoothstep(0.46, 0.88, organicR);
    float veilMask = 1.0 - smoothstep(0.62, 1.00, organicR);
    float hardEdgeFade = 1.0 - smoothstep(0.84, 1.00, r);
    float riftAlpha = clamp(max(coreMask * 0.94, veilMask * 0.72), 0.0, 1.0) * hardEdgeFade;
    if (riftAlpha < 0.004) discard;

    // True 3D camera-relative parallax ray into the deep cosmos above!
    vec3 ray = worldOffset / max(length(worldOffset), 0.001);
    vec2 parallax = ray.xz / (abs(ray.y) + 0.44);

    // Layer 1 (Deepest infinite cosmos): slow deep starfield with strong parallax shift
    vec2 deepP = rot2(spin * 0.35) * (p + parallax * 0.56);
    float deepMist = detailed ? fbm(deepP * 2.6 + vec2(4.2, -3.1)) : 0.5;
    vec3 cosmos = mix(vec3(0.012, 0.020, 0.062), vec3(0.042, 0.045, 0.145), deepMist);
    cosmos += pinpointStars(deepP, 26.0, 0.74, time, 11.7) * 0.95;
    if (detailed) cosmos += pinpointStars(deepP + vec2(0.37, -0.21), 48.0, 0.77, time, 29.3) * 0.72;

    // Layer 2 (Mid-depth Spiral Milky Way & Nebula Clouds, inspired by star_orrery_volume.glsl)
    vec2 galP = rot2(spin) * (p / max(0.38 + 0.62 * open, 0.38) + parallax * 0.26);
    float gRad = max(length(galP), 0.0005);
    float gAz = atan(galP.y, galP.x);
    vec2 swirlP = rot2(3.1 * log(gRad + 0.08)) * galP;
    float turb = fbm(swirlP * 4.4 + vec2(time * 0.025, -time * 0.018));
    float grain = noise(swirlP * 16.0 + vec2(7.3, 12.1));
    float haze = noise(galP * 2.8 + vec2(-3.1, 5.4));

    float spiral = gAz + 4.5 * log(gRad + 0.065) + (turb - 0.5) * 0.52 + (haze - 0.5) * 0.42;
    float mainArms = pow(0.5 + 0.5 * cos(3.0 * spiral + turb * 1.25), 2.5);
    float branches = pow(0.5 + 0.5 * cos(6.0 * spiral - gRad * 7.5 + grain * 1.35), 4.0);
    float filaments = pow(0.5 + 0.5 * cos(11.0 * spiral + gRad * 19.0 + turb * 2.1), 7.5);
    float dustLanes = pow(0.5 + 0.5 * cos(6.0 * spiral + 0.95 + gRad * 6.8 + grain * 1.8), 6.0);
    float clumps = smoothstep(0.30, 0.74, turb);
    float galFalloff = 1.0 - smoothstep(0.30, 1.05, gRad);

    float nebulaDensity = (0.14 + mainArms * 0.95 + branches * 0.46 + filaments * 0.22)
        * (0.34 + clumps * 1.05) * (0.58 + grain * 0.52) * galFalloff;
    float dust = dustLanes * (0.40 + grain * 0.55) * galFalloff * (0.28 + mainArms * 0.62);

    // Authentic OmniSequence deep-space palette: sapphire -> violet -> nebula rose -> cyan stardust -> warm gold heart
    float tint = 0.5 + 0.5 * sin(spiral + gRad * 8.5 + turb * 3.4);
    vec3 blue = vec3(0.14, 0.39, 0.86);
    vec3 violet = vec3(0.47, 0.29, 0.84);
    vec3 rose = vec3(0.82, 0.44, 0.84);
    vec3 cyanDust = vec3(0.32, 0.84, 1.00);
    vec3 goldHeart = vec3(1.00, 0.80, 0.54);

    vec3 nebColor = mix(blue, violet, tint) * (0.55 + clumps * 0.72);
    nebColor = mix(nebColor, rose, clamp(branches * 0.52, 0.0, 0.65));
    nebColor += filaments * cyanDust * 0.48 * galFalloff;

    // Luminous warm golden-white galactic core (intensifies cleanly while condensing shut!)
    float coreTight = exp(-gRad * gRad * (16.0 + (1.0 - open) * 24.0));
    float corePin = exp(-gRad * gRad * 95.0);
    vec3 coreGlow = goldHeart * coreTight * (0.85 + (1.0 - open) * 0.65)
                  + vec3(1.00, 0.96, 0.88) * corePin * (0.95 + (1.0 - open) * 0.85);

    // Dark cosmic dust lanes carve real depth out of the spiral clouds
    float dustMask = 1.0 - clamp(dust * 0.68, 0.0, 0.72);
    cosmos += nebColor * nebulaDensity * 0.92 * dustMask;
    cosmos += coreGlow * (0.75 + 0.25 * dustMask);

    // Layer 3 (Foreground twinkling hero diamond stars & drifting stardust wisps)
    vec2 nearP = rot2(spin * 1.15) * (p + parallax * 0.11);
    cosmos += diamondStars(nearP, 9.5, time) * (0.55 + mainArms * 0.65) * veilMask;
    if (detailed) cosmos += pinpointStars(nearP, 18.0, 0.82, time, 53.9) * 0.90;

    // Soft glowing nebula wisps feathering seamlessly along the outer sky-rift clouds (NO hard circle!)
    float rimMist = smoothstep(0.46, 0.78, organicR) * (1.0 - smoothstep(0.76, 1.00, organicR));
    float wisp = 0.0;
    if (rimMist > 0.0) {
        wisp = smoothstep(0.32, 0.78, detailed ? fbm(rimUv * 6.4 - vec2(time * 0.05, -time * 0.04)) : turb);
    }
    vec3 rimTint = mix(vec3(0.28, 0.68, 0.98), vec3(0.68, 0.46, 0.95), wisp);
    cosmos += rimTint * rimMist * wisp * 0.62;

    // Apply subtle vertex tint bias + smooth fade with distance fog
    vec3 finalColor = cosmos * mix(vec3(1.0), vec3(1.0, vertexColor.gb), 0.18);
    float alpha = clamp(riftAlpha * (0.62 + 0.38 * clamp(nebulaDensity + coreTight + wisp * rimMist, 0.0, 1.0)), 0.0, 0.96) * fog;
    alpha *= smoothstep(0.0, 0.18, open);
    if (alpha < 0.004) discard;

    fragColor = vec4(finalColor * ColorModulator.rgb, alpha * ColorModulator.a);
}
