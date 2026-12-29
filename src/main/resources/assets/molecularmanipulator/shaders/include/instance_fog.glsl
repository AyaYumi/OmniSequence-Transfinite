float fog_distance(vec3 pos, int shape) {
    return shape == 0 ? length(pos) : max(length(pos.xz), abs(pos.y));
}
float linear_fog_fade(float distanceToCamera, float start, float end) {
    return 1.0 - smoothstep(start, end, distanceToCamera);
}
