#version 150

#moj_import <client:sky_stars.glsl>

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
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

float diskStreaks(float radius, float angle, float time) {
    float spin = angle + time * 1.4 / max(radius, 0.5);
    vec2 p = vec2(radius * 7.0, 0.0) + vec2(cos(spin), sin(spin)) * 3.0;
    return 0.55 + 0.45 * noise(p) * noise(p * 2.3 + 5.1);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y * 0.5;
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    float scale = clamp(data[4].z, 0.4, 3.0);
    float inten = clamp(data[4].w, 0.1, 1.0);

    vec3 ray = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    vec3 col = vec3(0.006, 0.006, 0.018) + skyStars(ray, 0.6, data[0].z) * 0.5;

    vec3 center = normalize(vec3(0.0, 0.6, 0.8));
    float cosA = dot(ray, center);
    if (cosA > 0.0) {
        vec3 bx = normalize(cross(vec3(0.0, 1.0, 0.0), center));
        vec3 by = cross(center, bx);
        float horizon = 0.07 * scale;
        vec2 u = vec2(dot(ray, bx), dot(ray, by)) / cosA / horizon;
        float r = length(u);
        float aa = fwidth(r) + 1e-4;

        float tilt = 0.18;
        vec2 ru = mat2(cos(tilt), sin(tilt), -sin(tilt), cos(tilt)) * u;
        vec2 du = vec2(ru.x, ru.y / 0.22);
        float diskR = length(du);
        float diskAng = atan(du.y, du.x);
        float diskT = clamp((diskR - 1.6) / 3.4, 0.0, 1.0);
        float diskMask = smoothstep(1.5, 1.8, diskR) * (1.0 - smoothstep(4.4, 5.0, diskR));
        float doppler = 1.0 + 0.65 * cos(diskAng);
        vec3 diskCol = mix(mix(vec3(1.0, 0.95, 0.85), c1, 0.35), c2, diskT) * doppler;
        vec3 disk = diskCol * diskMask * (1.0 - diskT) * diskStreaks(diskR, diskAng, time) * 2.0 * (0.4 + 0.6 * inten);

        float lensMask = smoothstep(1.15, 1.45, r) * (1.0 - smoothstep(2.0, 2.9, r)) * smoothstep(-0.2, 0.6, ru.y / max(r, 1e-3));
        float lensAng = atan(ru.y, ru.x);
        vec3 lensed = diskCol * lensMask * diskStreaks(r * 1.9, lensAng, time) * 0.9 * (0.4 + 0.6 * inten);

        col += c1 * exp(-max(r - 1.0, 0.0) * 1.6) * 0.12 * inten;
        col += lensed;
        col += mix(c2, vec3(1.0), 0.7) * exp(-abs(r - 1.08) * 40.0) * 1.6 * inten;
        bool front = ru.y < 0.0;
        if (!front) col += disk * smoothstep(1.0, 1.0 + aa, r);
        col *= smoothstep(1.0 - aa, 1.0 + aa, r);
        if (front) col += disk;
    }

    fragColor = vec4(vec3(1.0) - exp(-max(col, vec3(0.0)) * 1.4), alpha);
}
