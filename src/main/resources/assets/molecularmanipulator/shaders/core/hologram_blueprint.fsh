#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

#moj_import <minecraft:fog.glsl>

uniform sampler2D Sampler0;
const float ScanY = -100000.0;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in vec3 worldPos;

in vec3 viewPos;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.08) discard;

    float t = GameTime * 1200.0;

    // Star-Orrery Matrix Compile palette: Star-Cyan (#35C9FF) + Star-Gold (#FFD166) + Bright (#FFF7D6)
    vec3 cyan = vec3(0.21, 0.79, 1.00);
    vec3 gold = vec3(1.00, 0.82, 0.40);
    vec3 bright = vec3(1.00, 0.97, 0.84);

    // Preserve subtle block texture silhouette while recasting into holographic light
    float luma = dot(tex.rgb, vec3(0.299, 0.587, 0.114));

    // Fresnel rim highlight for crisp sci-fi hologram silhouette
    vec3 viewDir = normalize(-viewPos);
    float ndotv = abs(dot(normalize(cross(dFdx(viewPos), dFdy(viewPos))), viewDir));
    float fresnel = pow(clamp(1.0 - ndotv, 0.0, 1.0), 1.85);

    // Scrolling horizontal matrix scanlines + subtle voxel wireframe edges
    float scanWave = 0.5 + 0.5 * sin(worldPos.y * 14.0 - t * 3.8);
    float fineLines = smoothstep(0.62, 0.95, sin(worldPos.y * 52.0 - t * 11.0));
    vec3 cell = abs(fract(worldPos) - 0.5);
    float edgeMask = smoothstep(0.42, 0.495, max(max(cell.x, cell.y), cell.z));

    vec3 holo = mix(cyan, gold, clamp(luma * 0.55 + fresnel * 0.45, 0.0, 1.0));
    holo = mix(holo, bright, edgeMask * 0.35 + fineLines * 0.16);
    holo *= (0.78 + 0.34 * luma);

    float alpha = vertexColor.a * tex.a * (0.52 + 0.24 * scanWave + 0.28 * fresnel + 0.22 * edgeMask);

    // Active decoding band just above the rising laser scan plane
    if (ScanY > -90000.0) {
        float dy = worldPos.y - ScanY;
        float band = exp(-abs(dy - 0.55) * 1.45);
        float glint = 0.5 + 0.5 * sin((worldPos.x + worldPos.z) * 5.0 + t * 8.0);
        holo = mix(holo, bright, clamp(band * (0.70 + 0.30 * glint), 0.0, 1.0));
        alpha += band * 0.36;
    }

    vec4 color = vec4(holo, clamp(alpha, 0.0, 0.92)) * ColorModulator;
    color.a *= (1.0 - linear_fog_value(vertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd));
    if (color.a <= 0.01) discard;
    fragColor = color;
}
