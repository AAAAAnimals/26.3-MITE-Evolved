// Canonical foil texture transforms: bgw:177–204, 304–351; bhb:118–149.
vec2 mite_glint_rotate(vec2 uv, float angle) {
    float c = cos(radians(angle));
    float s = sin(radians(angle));
    return vec2(c * uv.x - s * uv.y, s * uv.x + c * uv.y);
}

vec4 mite_world_glint_uv(vec2 uv, vec2 phase) {
    return vec4(mite_glint_rotate(uv, -50.0) * 0.125 + vec2(phase.x, 0.0),
                mite_glint_rotate(uv, 10.0) * 0.125 - vec2(phase.y, 0.0));
}

vec4 mite_gui_glint_uv(vec2 uv, vec2 phase) {
    vec2 p = (uv * 16.0 + 2.0) / 256.0;
    return vec4(p.x + 4.0 * p.y + phase.x, p.y, p.x - p.y + phase.y, p.y);
}

vec4 mite_armor_glint_uv(vec2 uv, vec2 phase) {
    return vec4(mite_glint_rotate(uv + vec2(0.0, phase.x), 30.0) * 0.33333334,
                mite_glint_rotate(uv + vec2(0.0, phase.y), -30.0) * 0.33333334);
}

vec3 mite_glint_energy(sampler2D sprite, vec4 uv, float intensity) {
    vec3 tint = vec3(0.5, 0.25, 0.8) * intensity;
    vec3 first = texture(sprite, uv.xy).rgb * tint;
    vec3 second = texture(sprite, uv.zw).rgb * tint;
    return first * first + second * second;
}
