#version 150

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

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
    float tBase = data[0].z * data[4].y;
    float scale = data[4].z * 2.4;
    float inten = clamp(data[4].w, 0.1, 1.0);
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    vec3 rd = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);

    vec3 p = rd * scale;
    vec3 i = p;
    float c = 0.0;
    for (int n = 0; n < 4; n++) {
        float t = tBase * 0.08 * (11.0 - (3.0 / float(n + 1)));
        i = p + vec3(
            cos(t - i.x) + sin(t + i.y),
            sin(t - i.y) + cos(t + i.z),
            cos(t - i.z) + sin(t + i.x)
        );
        vec3 wave = vec3(sin(i.x + t), cos(i.y + t), sin(i.z + t));
        vec3 denom = sqrt(wave * wave + vec3(0.004));
        vec3 field = p / denom;
        c += inversesqrt(dot(field, field) + 0.001);
    }
    c /= 4.0;
    float caustic = pow(clamp(c * 1.05, 0.0, 1.6), 3.2);
    vec3 deep = mix(vec3(0.01, 0.05, 0.12), c2 * 0.45, 0.4);
    vec3 bright = mix(vec3(0.22, 0.72, 1.0), c1, 0.45);
    vec3 color = deep + bright * caustic * 0.85 * inten;
    color = color / (1.0 + color * 0.35);
    fragColor = vec4(color, alpha);
}
