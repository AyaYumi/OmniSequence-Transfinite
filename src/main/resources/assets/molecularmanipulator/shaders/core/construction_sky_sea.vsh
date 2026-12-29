#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

#moj_import <minecraft:fog.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;

out float vertexDistance;
out vec2 seaUV;
out vec3 worldOffset;
out vec4 vertexColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = fog_cylindrical_distance(Position);
    seaUV = UV0;
    // Position is already in camera-relative world space (worldPos - camPos),
    // giving the fragment shader the exact 3D viewing ray for multi-layer cosmic parallax.
    worldOffset = Position;
    vertexColor = Color;
}
