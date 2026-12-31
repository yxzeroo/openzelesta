#version 150

#moj_import <client:sky_stars.glsl>

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 cameraRay(vec2 uv) {
    float yaw = data[6].x;
    float pitch = data[6].y;
    float cy = cos(yaw);
    float sy = sin(yaw);
    float cp = cos(pitch);
    float sp = sin(pitch);
    vec3 forward = vec3(sy * cp, -sp, cy * cp);
    vec3 right = vec3(-cy, 0.0, sy);
    vec3 up = vec3(sy * sp, cp, cy * sp);
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float lens = tan(radians(clamp(data[6].z, 1.0, 170.0)) * 0.5);
    return normalize(forward + right * uv.x * lens * safeRes.x / safeRes.y + up * uv.y * lens);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y;
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    float scale = clamp(data[4].z, 0.4, 3.0);
    float inten = clamp(data[4].w, 0.1, 1.0);
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    vec3 sky = vec3(0.003, 0.005, 0.012) + c1 * 0.045;
    sky += skyStars(d, 0.3 + 1.4 * data[5].x, data[0].z) * (0.25 + data[5].x);
    float cycles = mod(time * 0.35, 4.0);
    for (int i = 0; i < 3; ++i) {
        float slot = float(i) * 1.33;
        float lit = step(0.0, cycles - slot) * step(cycles - slot, 0.55);
        if (lit <= 0.0) continue;
        float h1 = hash13(vec3(floor(time * 0.35 / 4.0), float(i), 1.0));
        float h2 = hash13(vec3(floor(time * 0.35 / 4.0), float(i), 2.0));
        vec3 origin = normalize(vec3(mix(-0.8, 0.8, h1), mix(0.25, 0.85, h2), mix(-0.6, 0.6, h1 * h2)));
        float progress = (cycles - slot) / 0.55;
        vec3 path = vec3(0.85, -0.65, 0.2);
        vec3 head = normalize(origin + path * progress);
        vec3 tailEnd = normalize(origin + path * max(progress - 0.3, 0.0));
        vec3 ab = head - tailEnd;
        float along = clamp(dot(d - tailEnd, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
        vec3 offset = d - tailEnd - ab * along;
        float width = mix(0.0008, 0.0035, along) * scale;
        float streak = exp(-dot(offset, offset) / (width * width)) * along * along;
        vec3 toHead = d - head;
        streak += exp(-dot(toHead, toHead) / (width * width * 4.0)) * 1.5;
        float fade = smoothstep(0.0, 0.1, progress) * (1.0 - smoothstep(0.7, 1.0, progress));
        sky += mix(vec3(1.0), c1, 0.35) * streak * fade * (0.6 + 1.4 * inten);
    }
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
