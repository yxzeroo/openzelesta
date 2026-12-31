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

vec3 hash3(vec3 p) {
    p = vec3(dot(p, vec3(127.1, 311.7, 74.7)),
             dot(p, vec3(269.5, 183.3, 246.1)),
             dot(p, vec3(113.5, 271.9, 124.6)));
    return fract(sin(p) * 43758.5453123);
}

vec2 voronoi(vec3 x, float t) {
    vec3 n = floor(x);
    vec3 f = fract(x);
    float m1 = 8.0;
    float m2 = 8.0;
    for (int k = -1; k <= 1; k++) {
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                vec3 g = vec3(float(i), float(j), float(k));
                vec3 o = hash3(n + g);
                vec3 r = g + 0.5 + 0.4 * sin(t + 6.2831853 * o) - f;
                float d = dot(r, r);
                if (d < m1) {
                    m2 = m1;
                    m1 = d;
                } else if (d < m2) {
                    m2 = d;
                }
            }
        }
    }
    return vec2(sqrt(m1), sqrt(m2));
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y * 0.5;
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    float scale = clamp(data[4].z, 0.4, 3.0);
    float inten = clamp(data[4].w, 0.1, 3.0);

    vec3 ray = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    vec3 p = ray * (scale * 3.0);

    vec2 v = voronoi(p, time);
    float edge = v.y - v.x;
    float lineGlow = exp(-edge * 12.0);
    float cellGlow = smoothstep(0.0, 0.8, v.x) * 0.25;
    float totalGlow = (lineGlow * 1.8 + cellGlow) * (inten * 1.2);

    vec3 color = mix(c2, c1, clamp(v.x, 0.0, 1.0)) * totalGlow;
    fragColor = vec4(color, alpha);
}
