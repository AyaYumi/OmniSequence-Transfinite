#version 150
#moj_import <molecularmanipulator:instance_fog.glsl>
in vec3 Position;
in vec4 Color;
in mat4 Transform;
in vec3 Params;
uniform ivec3 Ranges;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
out float vertexDistance;
out vec4 vertexColor;
void main() {
    vec3 local = Position;
    if (gl_VertexID >= Ranges.x) {
        float angle = gl_VertexID < Ranges.y ? Params.x : gl_VertexID < Ranges.z ? Params.y : Params.z;
        float c = cos(angle), s = sin(angle);
        local.xz = mat2(c,s,-s,c) * local.xz;
    }
    vec3 point = (Transform * vec4(local,1.0)).xyz;
    gl_Position = ProjMat * ModelViewMat * vec4(point, 1.0);
    vertexDistance = fog_distance(point, FogShape);
    vertexColor = Color;
}
