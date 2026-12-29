#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

#moj_import <minecraft:fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 worldPos;

out vec3 viewPos;

void main() {
    vec3 localPos = Position;
    vec4 mvPos = ModelViewMat * vec4(localPos, 1.0);
    gl_Position = ProjMat * mvPos;
    vertexDistance = fog_cylindrical_distance(localPos);
    vertexColor = Color;
    texCoord0 = UV0;
    worldPos = ModelOffset + Position;
    viewPos = mvPos.xyz;

}
