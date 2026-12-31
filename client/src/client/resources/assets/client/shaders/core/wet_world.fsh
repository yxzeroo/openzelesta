#version 150

#moj_import <client:wet_world.glsl>

uniform sampler2D Reflection;

in vec2 texCoord;
out vec4 fragColor;

vec4 gather(vec3 position, vec3 normal, float puddle) {
    ivec2 size = ivec2(uScreen.zw);
    vec2 at = texCoord * uScreen.zw - 0.5;
    bool wide = uQuality.z > 0.5;
    ivec2 base = wide ? ivec2(floor(at + 0.5)) - 1 : ivec2(floor(at));
    int side = wide ? 3 : 2;
    vec2 falloff = mix(vec2(0.55, 0.28), vec2(1.7, 1.5), puddle);
    float flatness = 6.0 / (0.15 + length(position) * 0.06);
    vec3 color = vec3(0.0);
    float open = 0.0;
    float total = 0.0;
    for (int y = 0; y < side; y++) {
        for (int x = 0; x < side; x++) {
            ivec2 texel = clamp(base + ivec2(x, y), ivec2(0), size - 1);
            vec4 tap = texelFetch(Reflection, texel, 0);
            if (tap.a < 0.1) continue;
            ivec2 pixel = min(ivec2((vec2(texel) + 0.5) * uScreen.xy / uScreen.zw), ivec2(uScreen.xy) - 1);
            vec3 other = viewPosition((vec2(pixel) + 0.5) / uScreen.xy, texelFetch(DepthSampler, pixel, 0).r);
            vec2 d = vec2(texel) - at;
            float weight = exp(-dot(d * d, falloff) - abs(dot(other - position, normal)) * flatness);
            color += tap.rgb * weight;
            open += (tap.a - 0.25) / 0.75 * weight;
            total += weight;
        }
    }
    return total > 1e-3 ? vec4(color, open) / total : vec4(-1.0);
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(DepthSampler, pixel, 0).r;
    if (depth >= SKY_DEPTH) discard;

    vec3 position = viewPosition(texCoord, depth);
    float distance = length(position);
    float clear = 1.0 - fogAmount(distance);
    if (clear < 0.01) discard;

    vec3 original = texelFetch(Scene, pixel, 0).rgb;
    vec3 flatNormal = surfaceNormal(pixel, position);
    Wet wet = wetSurface(position, flatNormal);
    vec3 eye = mat3(uViewRot) * (position / distance);

    float soak = wet.film * clear;
    float luma = dot(original, vec3(0.299, 0.587, 0.114));
    vec3 color = max(mix(vec3(luma), original, 1.0 + 0.30 * soak), 0.0);
    color *= 1.0 - uSurface.y * soak * mix(0.85, 1.15, wet.puddle);

    float amount = reflectance(wet, -eye) * clear;
    if (amount > 0.012) {
        vec3 ray = reflect(eye, wet.normal);
        vec4 mirror = gather(position, transpose(mat3(uViewRot)) * flatNormal, wet.puddle);
        if (mirror.a < 0.0) mirror = vec4(skyGradient(ray, original), 1.0);
        color = mix(color, mirror.rgb, amount);

        float heading = max(dot(normalize(ray.xz + 1e-5), normalize(uSunDir.xz + 1e-5)), 0.0);
        float rise = ray.y - uSunDir.y;
        float column = exp(-rise * rise * 14.0);
        float glint = mix(pow(heading, 90.0) * 0.16, pow(heading, 700.0) * 0.42 + pow(heading, 60.0) * 0.16, wet.puddle) * column;
        glint += pow(max(dot(ray, uSunDir.xyz), 0.0), 2600.0) * 0.6 * wet.puddle;
        vec3 light = uSunColor.rgb * min(glint * uSunDir.w * wet.film * clear * mirror.a, 1.0);
        color = 1.0 - (1.0 - min(color, 1.0)) * (1.0 - light);
    }

    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    fragColor = vec4(color + grain / 255.0, 1.0);
}
