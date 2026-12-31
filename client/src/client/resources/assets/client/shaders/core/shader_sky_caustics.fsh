#version 150

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

const float TAU = 6.28318530718;
const int MAX_ITER = 5;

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

vec3 causticsColor(vec3 worldDirection, float time, vec3 tint) {
    float skyHeight = abs(worldDirection.y);
    vec2 uv = worldDirection.xz / max(0.36 + skyHeight, 0.32) * clamp(data[4].z, 0.4, 3.0);
    vec2 p = mod(uv * TAU, TAU) - 250.0;
    vec2 i = p;
    float c = 1.0;
    float inten = 0.005;
    float localTime = time * 1.5 + 23.0;
    for (int n = 0; n < MAX_ITER; n++) {
        float t = localTime * (1.0 - (3.5 / float(n + 1)));
        i = p + vec2(cos(t - i.x) + sin(t + i.y), sin(t - i.y) + cos(t + i.x));
        c += 1.0 / length(vec2(p.x / (sin(i.x + t) / inten), p.y / (cos(i.y + t) / inten)));
    }
    c /= float(MAX_ITER);
    c = 1.17 - pow(max(c, 0.0), 1.4);
    vec3 shaderColor = vec3(pow(abs(c), 8.0));
    shaderColor = clamp(shaderColor + tint, 0.0, 1.0);
    float zenith = 1.0 - smoothstep(0.86, 1.0, skyHeight);
    vec3 baseColor = mix(tint * 0.10, tint * 0.28, smoothstep(0.0, 0.72, skyHeight));
    return mix(baseColor, shaderColor, zenith);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y;
    float alpha = data[0].w;
    float intensity = clamp(data[4].w, 0.1, 2.0);
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    if (length(c1) < 0.05) c1 = vec3(0.65, 0.25, 0.95);
    vec3 skyDirection = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    vec3 shaderColor = causticsColor(skyDirection, time, c1);
    fragColor = vec4(shaderColor * (0.8 + 0.35 * intensity), alpha);
}
