#version 150

#moj_import <client:sky_stars.glsl>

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

float hash(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}

float valueNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(hash(i), hash(i + vec3(1.0, 0.0, 0.0)), f.x),
            mix(hash(i + vec3(0.0, 1.0, 0.0)), hash(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
        mix(mix(hash(i + vec3(0.0, 0.0, 1.0)), hash(i + vec3(1.0, 0.0, 1.0)), f.x),
            mix(hash(i + vec3(0.0, 1.0, 1.0)), hash(i + vec3(1.0, 1.0, 1.0)), f.x), f.y),
        f.z);
}

float fbm(vec3 p) {
    float v = 0.0;
    float w = 0.55;
    for (int i = 0; i < 4; i++) {
        v += valueNoise3(p) * w;
        p = p * 2.03 + vec3(7.1, 13.3, 4.8);
        w *= 0.48;
    }
    return v;
}

float capsule(vec2 p, vec2 a, vec2 b, float radius) {
    vec2 line = b - a;
    return length(p - a - line * clamp(dot(p - a, line) / dot(line, line), 0.0, 1.0)) - radius;
}

float triangle(vec2 p, vec2 a, vec2 b, vec2 c) {
    vec2 e0 = b - a, e1 = c - b, e2 = a - c;
    vec2 v0 = p - a, v1 = p - b, v2 = p - c;
    vec2 q0 = v0 - e0 * clamp(dot(v0, e0) / dot(e0, e0), 0.0, 1.0);
    vec2 q1 = v1 - e1 * clamp(dot(v1, e1) / dot(e1, e1), 0.0, 1.0);
    vec2 q2 = v2 - e2 * clamp(dot(v2, e2) / dot(e2, e2), 0.0, 1.0);
    float s = sign(e0.x * e2.y - e0.y * e2.x);
    vec2 edge = min(min(vec2(dot(q0, q0), s * (v0.x * e0.y - v0.y * e0.x)),
                        vec2(dot(q1, q1), s * (v1.x * e1.y - v1.y * e1.x))),
                        vec2(dot(q2, q2), s * (v2.x * e2.y - v2.y * e2.x)));
    return -sqrt(edge.x) * sign(edge.y);
}

float witch(vec2 p, float t) {
    float flutter = sin(t * 2.4) * 0.055;
    float shape = capsule(p, vec2(-1.12, -0.31), vec2(1.10, -0.20), 0.025);
    shape = min(shape, triangle(p, vec2(-0.83, -0.26), vec2(-1.38, -0.12 + flutter), vec2(-1.32, -0.52 + flutter)));
    shape = min(shape, capsule(p, vec2(-1.29, -0.25 + flutter), vec2(-0.85, -0.29), 0.028));
    shape = min(shape, capsule(p, vec2(-1.28, -0.40 + flutter), vec2(-0.85, -0.30), 0.028));
    shape = min(shape, triangle(p, vec2(-0.16, 0.26), vec2(-0.67, -0.20 + flutter), vec2(0.27, -0.22)));
    shape = min(shape, capsule(p, vec2(-0.08, 0.16), vec2(0.22, -0.12), 0.12));
    shape = min(shape, capsule(p, vec2(0.17, -0.14), vec2(0.49, -0.31), 0.075));
    shape = min(shape, capsule(p, vec2(0.49, -0.31), vec2(0.36, -0.63), 0.058));
    shape = min(shape, triangle(p, vec2(0.31, -0.58), vec2(0.36, -0.69), vec2(0.61, -0.69)));
    shape = min(shape, capsule(p, vec2(-0.02, 0.22), vec2(0.40, 0.02), 0.052));
    shape = min(shape, capsule(p, vec2(0.40, 0.02), vec2(0.61, -0.24), 0.043));
    shape = min(shape, length((p - vec2(0.02, 0.45)) / vec2(0.15, 0.19)) * 0.15 - 0.15);
    shape = min(shape, triangle(p, vec2(0.12, 0.49), vec2(0.29, 0.40), vec2(0.12, 0.36)));
    shape = min(shape, triangle(p, vec2(-0.09, 0.51), vec2(-0.45, 0.25 + flutter), vec2(-0.04, 0.29)));
    shape = min(shape, capsule(p, vec2(-0.32, 0.61), vec2(0.30, 0.58), 0.035));
    shape = min(shape, triangle(p, vec2(-0.23, 0.61), vec2(0.19, 0.61), vec2(-0.06, 1.02)));
    shape = min(shape, triangle(p, vec2(-0.06, 1.02), vec2(-0.14, 0.83), vec2(-0.40, 0.91)));
    return shape;
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float t = data[0].z * data[4].y;
    float alpha = data[0].w;
    float inten = clamp(data[4].w, 0.1, 1.0);
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);

    vec3 amber = mix(vec3(0.95, 0.43, 0.12), c1, 0.18);
    vec3 midnight = vec3(0.035, 0.018, 0.028);
    vec3 horizonBase = data[3].w > 0.5 ? data[3].rgb : vec3(0.14, 0.055, 0.028);
    vec3 color = mix(horizonBase, midnight, smoothstep(-0.04, 0.18, d.y));
    color += vec3(0.09, 0.032, 0.008) * exp(-pow((d.y - 0.16) * 2.5, 2.0)) * smoothstep(0.0, 0.14, d.y) * inten;

    // Harvest moon with procedural craters
    vec3 m = normalize(vec3(-0.451, 0.52, 0.72));
    vec3 right = normalize(cross(vec3(0.0, 1.0, 0.0), m));
    vec3 up = cross(m, right);
    vec2 uv = vec2(dot(d, right), dot(d, up)) / 0.165;
    float r = length(uv);
    float alignment = max(0.0, dot(d, m));
    float halo = exp(-max(0.0, r - 1.0) * 3.2) * 0.24 * inten * step(0.0, dot(d, m));
    color += amber * halo;

    if (r < 1.015 && alignment > 0.85) {
        float edge = 1.0 - smoothstep(0.985, 1.015, r);
        vec3 n = vec3(uv, sqrt(max(0.0, 1.0 - dot(uv, uv))));
        float maria = fbm(n * 5.7 + vec3(3.0, 7.0, 1.0));
        float surface = 0.52 + 0.38 * maria + 0.10 * valueNoise3(n * 43.0);
        for (int i = 0; i < 8; i++) {
            float k = float(i);
            vec2 cp = vec2(sin(k * 7.31), cos(k * 4.17)) * 0.74;
            float radius = 0.07 + fract(k * 0.371) * 0.13;
            float cr = length(uv - cp) / radius;
            surface -= 0.17 * (1.0 - smoothstep(0.0, 0.85, cr));
            surface += 0.12 * exp(-pow((cr - 0.92) * 9.0, 2.0));
        }
        float diffuse = 0.26 + 0.74 * max(0.0, dot(n, normalize(vec3(-0.55, 0.35, 1.0))));
        vec3 moon = amber * surface * diffuse * (1.05 + 0.25 * inten);
        color = mix(color, moon, edge);
    }

    // Drifting amber mist clouds
    float clouds = fbm(d * 5.5 + vec3(t * 0.02, 0.0, t * 0.008));
    float mist = smoothstep(0.30, 0.65, clouds) * smoothstep(0.03, 0.20, d.y);
    vec3 cloudColor = mix(vec3(0.14, 0.035, 0.009), vec3(0.38, 0.11, 0.022), smoothstep(0.32, 0.68, clouds));
    color = mix(color, cloudColor + amber * halo * 0.75, mist * 0.76 * inten);

    // Subtle warm stars
    color += vec3(0.95, 0.58, 0.28) * skyStars(d, 0.3 + data[5].x * 0.8, data[0].z) * (0.45 + 0.55 * data[5].x)
        * smoothstep(0.12, 0.55, d.y) * (1.0 - mist) * smoothstep(1.02, 1.25, r);

    // Flying witch silhouette passing across the moon area
    float phase = t * 0.12 - 0.8;
    float heading = cos(phase);
    vec2 flight = vec2(0.58 * sin(phase), 0.075 * sin(phase * 2.0) + 0.02);
    vec2 wp = (vec2(dot(d, right), dot(d, up)) - flight) / 0.072;
    float turn = max(0.001, abs(heading));
    wp.x /= (heading < 0.0 ? -turn : turn);
    float mask = 0.0;
    if (dot(d, m) > 0.62 && abs(wp.x) < 1.6 && abs(wp.y) < 1.2) {
        float wEdge = witch(wp, t * 2.5);
        float aa = max(fwidth(wEdge), 0.003);
        mask = 1.0 - smoothstep(-aa, aa, wEdge);
    }
    color = mix(color, vec3(0.009, 0.005, 0.012), mask * 0.97);

    fragColor = vec4(max(color, vec3(0.0)), alpha);
}
