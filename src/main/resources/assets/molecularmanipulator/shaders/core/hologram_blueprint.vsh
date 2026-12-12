#version 150

#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform vec3 SectionOrigin;
uniform int FogShape;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 worldPos;
out vec3 viewNormal;
out vec3 viewPos;

void main() {
    vec3 localPos = Position + ChunkOffset;
    vec4 mvPos = ModelViewMat * vec4(localPos, 1.0);
    gl_Position = ProjMat * mvPos;
    vertexDistance = fog_distance(localPos, FogShape);
    vertexColor = Color;
    texCoord0 = UV0;
    worldPos = SectionOrigin + Position;
    viewPos = mvPos.xyz;
    viewNormal = normalize(mat3(ModelViewMat) * Normal);
}
