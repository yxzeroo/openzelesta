#version 150

#moj_import <client:sky_stars.glsl>

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

mat2 mm2(float a) {
    float c = cos(a), s = sin(a);
    return mat2(c, s, -s, c);
}

const mat2 m2 = mat2(0.95534, 0.29552, -0.29552, 0.95534);

float tri(float x) {
    return clamp(abs(fract(x) - 0.5), 0.01, 0.49);
}

vec2 tri2(vec2 p) {
    return vec2(tri(p.x) + tri(p.y), tri(p.y + tri(p.x)));
}

float hash21(vec2 n) {
    return fract(sin(dot(n, vec2(12.9898, 4.1414))) * 43758.5453);
}

float triNoise2d(vec2 p, float time) {
    float z = 1.8;
    float z2 = 2.5;
    float rz = 0.0;
    p *= mm2(p.x * 0.06);
    vec2 bp = p;
    for (int i = 0; i < 5; i++) {
        vec2 dg = tri2(bp * 1.85) * 0.75;
        dg *= mm2(time * 0.25);
        p -= dg / z2;
        bp *= 1.3;
        z2 *= 0.45;
        z *= 0.42;
        p *= 1.21 + (rz - 1.0) * 0.02;
        rz += tri(p.x + tri(p.y)) * z;
        p *= -m2;
    }
    return clamp(1.0 / pow(rz * 29.0, 1.3), 0.0, 0.55);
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

vec4 aurora(vec3 rd, float time, vec3 low, vec3 high) {
    vec4 col = vec4(0.0);
    vec4 avg = vec4(0.0);
    float jitter = hash21(gl_FragCoord.xy);
    float invDen = 1.0 / (rd.y * 2.0 + 0.4);
    vec2 drift = vec2(time * 0.035, time * 0.012);
    for (int i = 0; i < 40; i++) {
        float fi = float(i);
        float pt = (0.8 + pow(fi, 1.4) * 0.002) * invDen - 0.006 * jitter * smoothstep(0.0, 15.0, fi);
        vec2 p = rd.zx * pt + drift;
        float rz = triNoise2d(p, time);
        vec3 layer = mix(low, high, smoothstep(0.0, 39.0, fi));
        avg = mix(avg, vec4(layer * rz, rz), 0.5);
        col += avg * exp2(-fi * 0.065 - 2.5) * smoothstep(0.0, 5.0, fi);
    }
    col *= clamp(rd.y * 15.0 + 0.4, 0.0, 1.0);
    return col * 1.8;
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y;
    float alpha = data[0].w;
    float inten = clamp(data[4].w, 0.1, 1.0);
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 rd = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);

    vec3 col = mix(vec3(0.012, 0.022, 0.05), vec3(0.04, 0.06, 0.11), 1.0 - smoothstep(0.0, 0.6, abs(rd.y)));
    col += skyStars(rd, 0.3 + data[5].x, data[0].z) * data[5].x * 0.8 * smoothstep(-0.05, 0.1, rd.y);
    if (rd.y > 0.0) {
        vec3 low = mix(vec3(0.12, 1.0, 0.45), c1, 0.3);
        vec3 high = mix(vec3(0.55, 0.25, 1.0), c1, 0.3);
        vec4 aur = smoothstep(0.0, 1.5, aurora(rd, time, low, high)) * inten;
        col = col * (1.0 - aur.a) + aur.rgb * 1.6;
        col += low * 0.05 * (1.0 - smoothstep(0.0, 0.3, rd.y)) * inten;
    }
    fragColor = vec4(col, alpha);
}
