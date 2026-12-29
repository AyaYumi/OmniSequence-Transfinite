#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

#moj_import <minecraft:fog.glsl>

in float vertexDistance;
in vec2 pulseUV;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 p = pulseUV * 2.0 - 1.0;
    float r = length(p);
    if (r >= 1.0) discard;

    float px = max(fwidth(r), 0.004);
    vec2 ap = abs(p);

    // Crisp geometric 4-pointed diamond starflare (sharp tapered spikes, zero mushy blob!)
    float spikeX = (1.0 - smoothstep(0.055 * (1.0 - ap.x) - px, 0.055 * (1.0 - ap.x) + px, ap.y)) * (1.0 - smoothstep(0.92, 1.0, ap.x));
    float spikeY = (1.0 - smoothstep(0.055 * (1.0 - ap.y) - px, 0.055 * (1.0 - ap.y) + px, ap.x)) * (1.0 - smoothstep(0.92, 1.0, ap.y));
    float diamond = 1.0 - smoothstep(0.14 - px, 0.14 + px, ap.x + ap.y);
    float diag = (1.0 - smoothstep(0.025 * (1.0 - r * 1.6) - px, 0.025 * (1.0 - r * 1.6) + px, abs(ap.x - ap.y)))
               * (1.0 - smoothstep(0.38, 0.56, r)) * 0.55;
    float pulse = abs(fract(GameTime * 600.0) * 2.0 - 1.0);
    float tightAura = exp(-r * 8.5) * (0.258 + 0.004 * pulse);

    float sharp = clamp(max(max(spikeX, spikeY), max(diamond, diag)), 0.0, 1.0);
    float alpha = vertexColor.a * clamp(sharp * 0.98 + tightAura, 0.0, 1.0) * (1.0 - linear_fog_value(vertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd));
    if (alpha < 0.005) discard;

    vec3 bright = vec3(1.0, 0.99, 0.92);
    vec3 color = mix(vertexColor.rgb, bright, clamp(diamond + sharp * 0.55, 0.0, 1.0));
    fragColor = vec4(color * ColorModulator.rgb, alpha * ColorModulator.a);
}
