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
    for (int i = 0; i < 5; ++i) {
        v += a * valueNoise3(p);
        p = p * 2.11 + vec3(7.3, 13.7, 3.1);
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
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    float effY = max(abs(d.y), 0.05);
    vec3 sky = mix(vec3(0.05, 0.07, 0.12), vec3(0.16, 0.25, 0.42), smoothstep(0.0, 0.6, effY));
    sky += c1 * 0.10;
    vec3 sp = d / effY;
    vec2 uv = sp.xz * 0.35 * scale + vec2(time * 0.03, time * 0.011);
    float cl = fbm3(vec3(uv, time * 0.05));
    float cover = smoothstep(0.42, 0.78, cl);
    float shade = smoothstep(0.55, 0.9, fbm3(vec3(uv * 1.7 + 3.3, time * 0.08)));
    vec3 cloudColor = mix(c2 * 0.55 + 0.18, vec3(1.0), shade * 0.55);
    cloudColor = mix(cloudColor, cloudColor * c1, 0.25);
    sky = mix(sky, cloudColor, cover * smoothstep(0.01, 0.25, effY) * (0.3 + 0.7 * clamp(data[4].w, 0.1, 1.0)));
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
