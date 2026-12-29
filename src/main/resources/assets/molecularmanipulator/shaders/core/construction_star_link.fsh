#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

#moj_import <minecraft:fog.glsl>

in float vertexDistance;
in vec2 pulseUV;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float across = abs(pulseUV.y * 2.0 - 1.0);
    float px = max(fwidth(across), 0.02);

    // Razor-sharp laser-etched filament core + minimal controlled rim glow
    float core = 1.0 - smoothstep(0.18 - px, 0.26 + px, across);
    float tightHalo = exp(-across * 6.5) * 0.24;

    float time = GameTime * 1200.0;
    float pulse = 0.65 + 0.35 * exp(-pow(fract(pulseUV.x - time * 0.65) - 0.5, 2.0) / 0.022);

    float alpha = vertexColor.a * clamp(core + tightHalo, 0.0, 1.0) * pulse * (1.0 - linear_fog_value(vertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd));
    if (alpha < 0.005) discard;

    vec3 bright = vec3(1.0, 0.99, 0.91);
    vec3 color = mix(vertexColor.rgb, bright, clamp(core * 0.72 + (pulse - 0.65) * 1.1, 0.0, 1.0));
    fragColor = vec4(color * ColorModulator.rgb, alpha * ColorModulator.a);
}
