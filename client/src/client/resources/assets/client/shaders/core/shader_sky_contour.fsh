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

float fbm3(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; ++i) {
        v += a * valueNoise3(p);
        p = p * 2.07 + vec3(5.2, 9.1, 17.3);
        a *= 0.5;
    }
    return v;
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
    float intensity = clamp(data[4].w, 0.1, 1.0);
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    float t = time * 0.11;
    vec3 p = d * (1.4 * scale);
    vec3 q = vec3(fbm3(p + vec3(0.0, 0.0, t)),
                  fbm3(p + vec3(4.7, 1.3, t) + 5.2),
                  fbm3(p + vec3(-3.1, 2.9, -t) + 9.7));
    float n = fbm3(p + (q - 0.5) * 2.6 + vec3(0.0, -t * 0.6, t * 0.5));
    float bands = n * (9.0 + 11.0 * scale);
    float fw = max(fwidth(bands), 1e-4);
    float f = abs(fract(bands + 0.5) - 0.5);
    float rnd = hash13(vec3(floor(bands + 0.5) * 0.37, floor(bands + 0.5) * 1.91, floor(bands + 0.5) * 0.73));
    float width = mix(0.035, 0.10, smoothstep(0.72, 0.98, rnd));
    float bright = mix(0.4, 1.0, rnd);
    float line = 1.0 - smoothstep(width, width + fw * 1.5, f);
    line *= 1.0 - smoothstep(0.9, 2.2, fw);
    float halo = (1.0 - smoothstep(width, 0.30, f)) * 0.2;
    vec3 lineCol = mix(vec3(1.0), c1, 0.35);
    lineCol = mix(lineCol, c2, smoothstep(0.6, 1.0, rnd) * 0.45);
    vec3 sky = vec3(0.006, 0.007, 0.010);
    sky += lineCol * (line * bright + halo) * (0.55 + 0.45 * intensity);
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
