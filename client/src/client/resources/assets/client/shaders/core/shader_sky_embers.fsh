#version 150

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(443.897, 441.423));
    p += dot(p, p.yx + 19.19);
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

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y * 0.6;
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    float scale = clamp(data[4].z, 0.4, 3.0);
    float inten = clamp(data[4].w, 0.1, 3.0);

    vec3 ray = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    float az = (atan(ray.z, ray.x) + 3.14159265) / 6.2831853;

    float heatHaze = noise(vec2(ray.x * 3.0 + ray.z * 1.7, ray.y * 9.0 - time * 0.4) * scale) * 0.2;
    vec3 col = mix(c1 * 0.1, c2 * 0.25, clamp(ray.y * 0.5 + 0.5, 0.0, 1.0));

    float embers = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float density = (8.0 + fi * 6.0) * scale;
        vec2 suv = vec2(az * floor(12.566 * density), ray.y * 3.0 * density) + vec2(0.0, -time * (1.2 + fi * 0.5) + heatHaze);
        vec2 grid = floor(suv);
        vec2 gpos = fract(suv) - 0.5;
        float h = hash(grid + fi * 13.7);
        if (h > 0.72) {
            vec2 offset = vec2(sin(time * 2.0 + h * 6.28) * 0.2, cos(time * 1.5 + h * 6.28) * 0.2);
            float dist = length(gpos + offset);
            float spark = exp(-dist * (15.0 + fi * 8.0)) * (0.8 + 0.5 * sin(time * 5.0 + h * 20.0));
            embers += spark;
        }
    }

    vec3 emberCol = mix(c2 * 1.5, vec3(1.0, 0.9, 0.6), clamp(embers * 0.8, 0.0, 1.0));
    col += emberCol * embers * inten * (1.0 - smoothstep(0.75, 0.95, abs(ray.y)));
    fragColor = vec4(col, alpha);
}
