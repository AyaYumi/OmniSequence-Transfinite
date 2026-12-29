#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:globals.glsl>

#moj_import <minecraft:fog.glsl>

in float vertexDistance;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 color = vertexColor * ColorModulator;
    color.a *= (1.0 - linear_fog_value(vertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd));
    if (color.a <= 0.0) discard;
    fragColor = color;
}
