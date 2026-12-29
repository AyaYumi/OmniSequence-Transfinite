#version 150
#moj_import <molecularmanipulator:instance_fog.glsl>

in vec3 Position;
in vec3 Origin;
in vec2 UV0; // scan phase, template index
in vec3 AxisX;
in vec3 AxisY;
in vec3 AxisZ;
in vec2 TintRG;
in float TintB;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
out float vertexDistance;
out vec4 vertexColor;

vec3 shade(vec3 a, vec3 b, float t) {
    return floor(mix(a,b,t)+0.5);
}

void main() {
    vec3 local = Position;
    float phase = UV0.x;
    int kind = int(UV0.y);
    int index = gl_VertexID;
    vec3 tint = vec3(TintRG, TintB);
    vec3 warm = vec3(255,245,222);
    vec3 rgb = tint;
    float pulse = 0.5 - 0.5*cos(phase*6.28318530718);
    // The shared CPU template emits six nucleus faces, then a cross or 25 bars and a scan.
    if (kind == 3 || index >= 224) {
        float shift = 0.32*(1.0-abs(phase*2.0-1.0));
        if (index % 16 < 8) local.x += shift;
        else local.y += shift;
        if (kind != 3) rgb = shade(tint,warm,0.22);
    } else if (index < 24) {
        local *= (0.033+pulse*0.009)/0.033;
        int face = index / 4;
        if (face == 4) rgb = shade(tint,warm,0.30+pulse*0.26);
        else if (face == 1 || face == 3) rgb = shade(tint,warm,0.12+pulse*0.22);
        else rgb = shade(vec3(44,55,62),tint,0.65);
    } else if (kind == 1) {
        rgb = shade(tint,warm,pulse*0.25);
    } else if (index < 216) {
        float d = abs(float((index-24)/8)-phase*24.0);
        rgb = shade(shade(vec3(53,64,71),tint,0.70),shade(tint,warm,0.28),
                max(0.0,1.0-min(d,24.0-d)/3.0));
    }
    vec3 point = Origin + mat3(AxisX,AxisY,AxisZ)*local;
    gl_Position = ProjMat * ModelViewMat * vec4(point,1.0);
    vertexDistance = fog_distance(point,FogShape);
    vertexColor = vec4(rgb,kind == 3 ? 28.0 : 255.0)/255.0;
}
