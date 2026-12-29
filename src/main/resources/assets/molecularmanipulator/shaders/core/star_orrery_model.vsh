#version 150
vec4 minecraft_mix_light(vec3 dir0, vec3 dir1, vec3 normal, vec4 color) {
    float diffuse = max(0.0, dot(normalize(dir0), normal)) + max(0.0, dot(normalize(dir1), normal));
    return vec4(color.rgb * min(1.0, 0.4 + 0.6 * diffuse), color.a);
}
#moj_import <molecularmanipulator:instance_fog.glsl>
in vec3 Position;
in vec2 UV0;
in vec3 Normal;
in vec2 Light;
in mat4 Transform;
in vec3 Params;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
out float vertexDistance;
out vec4 vertexColor;
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;
void main() {
    vec4 point = Transform * vec4(Position,1.0);
    gl_Position = ProjMat * ModelViewMat * point;
    vertexDistance = fog_distance(point.xyz,FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction,Light1_Direction,mat3(Transform)*Normal,vec4(1.0));
    lightMapColor = texelFetch(Sampler2, ivec2(max(Params.xy,Light))/16, 0);
    overlayColor = texelFetch(Sampler1, ivec2(0,10), 0);
    texCoord0 = UV0;
}
