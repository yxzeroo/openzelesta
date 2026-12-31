#version 150

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

const float PI = 3.14159265359;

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
    float t = data[0].z * data[4].y * 0.75;
    float scale = data[4].z * 2.1;
    float inten = clamp(data[4].w, 0.1, 1.0);
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    vec3 rd = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);

    vec3 p = rd * scale;
    float v1 = sin(p.x * 1.5 + t);
    float v2 = sin(p.y * 1.5 + t * 1.2);
    float v3 = sin(p.z * 1.5 + t * 0.9);
    float v4 = sin(length(p + vec3(sin(t * 0.4), cos(t * 0.3), sin(t * 0.5))) + t * 1.4);

    float plasma = sin((v1 + v2 + v3 + v4) * 0.75 * PI) * 0.5 + 0.5;
    vec3 base = mix(c2 * 0.35 + vec3(0.02, 0.02, 0.05), c1, plasma);
    vec3 iridescence = vec3(sin(plasma * PI), cos(plasma * PI * 0.8), sin(plasma * PI + t * 0.6)) * 0.18;
    vec3 color = max(base + iridescence, vec3(0.0)) * (0.45 + 0.85 * inten);
    color = color / (1.0 + color * 0.35);
    fragColor = vec4(color, alpha);
}
