#version 150

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float valueNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash13(i), hash13(i + vec3(1.0, 0.0, 0.0)), u.x),
                   mix(hash13(i + vec3(0.0, 1.0, 0.0)), hash13(i + vec3(1.0, 1.0, 0.0)), u.x), u.y),
               mix(mix(hash13(i + vec3(0.0, 0.0, 1.0)), hash13(i + vec3(1.0, 0.0, 1.0)), u.x),
                   mix(hash13(i + vec3(0.0, 1.0, 1.0)), hash13(i + vec3(1.0, 1.0, 1.0)), u.x), u.y), u.z);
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
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    float scale = clamp(data[4].z, 0.4, 3.0);
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    vec3 sky = vec3(0.01, 0.008, 0.03);
    float y = abs(d.y);
    float wave = sin(y * 14.0 * scale - time * 1.4 + sin(d.x * 5.0 + time * 0.5) * 1.2);
    float inten = clamp(data[4].w, 0.1, 1.0);
    float band = pow(max(wave, 0.0), 3.5) * inten;
    float glow = pow(max(wave, 0.0), 1.4) * 0.35 * inten;
    sky += c1 * band * 0.95 + c2 * glow;
    sky += c2 * band * band * 0.4;
    float grid = smoothstep(0.94, 1.0, sin(y * 90.0 * scale) * 0.5 + 0.5);
    sky += c1 * grid * 0.12 * smoothstep(0.5, 0.05, y);
    sky *= 1.0 - 0.35 * valueNoise3(d * 6.0 + vec3(0.0, time * 0.1, 0.0));
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
