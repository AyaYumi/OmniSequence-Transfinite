#version 150

#moj_import <molecularmanipulator:instance_fog.glsl>
#moj_import <molecularmanipulator:star_orrery_volume.glsl>

uniform vec2 MarchSize;
uniform int HistoryMode;
uniform sampler2D HistoryColor;
uniform mat4 LastClip;
uniform vec4 LastBounds;
out vec4 fragColor;

void main() {
    ivec2 pixel = nebulaTexel(ivec2(gl_FragCoord.xy), PackedColumns);
    vec2 center = vec2(pixel) + 0.5;
    vec2 uv = center / MarchSize;
    bool fresh = true;
    if (HistoryMode != 0) {
        vec3 origin = (ViewToNebula * vec4(RayOrigin,1.0)).xyz;
        // A depth surface intersecting the enclosing sphere must be evaluated this frame.
        fresh = surfaceDistance(uv) > length(origin) + FieldRadius;
        if (fresh && HistoryMode >= 2 && ((pixel.x + pixel.y + HistoryMode) & 1) == 0) {
            vec3 ray = normalize(mat3(ViewToNebula) * (viewPoint(uv,0.5)-RayOrigin));
            float slope = (rotate(0.96)*ray.yz).x;
            float travel = abs(slope) > 0.01 ? -(rotate(0.96)*origin.yz).x / slope : -1.0;
            vec3 disk = origin + ray * travel;
            vec4 clip = LastClip * vec4(disk,1.0);
            if (travel > 0.0 && clip.w > 0.0 && dot(disk,disk) < FieldRadius*FieldRadius) {
                vec2 prev = (clip.xy / clip.w * 0.5 + 0.5) * MarchSize;
                if (all(greaterThanEqual(prev,LastBounds.xy)) && all(lessThan(prev,LastBounds.zw))
                        && distance(prev,center) < 1.5) {
                    ivec2 oldPixel = ivec2(prev);
                    if (PackedColumns.y > 0.0) oldPixel = nebulaTexel(oldPixel,LastBounds.xz);
                    vec4 old = texelFetch(HistoryColor,oldPixel,0);
                    if (old.a > 0.0) {
                        fragColor = vec4(old.rgb,-old.a);
                        return;
                    }
                }
            }
        }
    }
    fragColor = integrateNebula(uv);
    // Sign marks occluded and already reprojected texels; never reuse either next frame.
    if (!fresh) fragColor.a = -fragColor.a;
}
