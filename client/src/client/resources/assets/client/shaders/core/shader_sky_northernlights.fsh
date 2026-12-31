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

float hash13(vec3 p) {
    p = fract(p * vec3(443.8975, 397.2973, 491.1871));
    p += dot(p, p.yxz + 19.19);
    return fract((p.x + p.y) * p.z);
}

float vnoise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(hash13(i + vec3(0.0, 0.0, 0.0)), hash13(i + vec3(1.0, 0.0, 0.0)), f.x),
            mix(hash13(i + vec3(0.0, 1.0, 0.0)), hash13(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
        mix(mix(hash13(i + vec3(0.0, 0.0, 1.0)), hash13(i + vec3(1.0, 0.0, 1.0)), f.x),
            mix(hash13(i + vec3(0.0, 1.0, 1.0)), hash13(i + vec3(1.0, 1.0, 1.0)), f.x), f.y),
        f.z);
}

float fbm(vec3 p, int oct) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 6; i++) {
        if (i >= oct) break;
        v += a * vnoise(p);
        p = p * 2.07 + vec3(1.7, 9.2, 4.3);
        a *= 0.5;
    }
    return v;
}

float auroraCurtain(vec3 d, float t, float baseY, float phase, float speed,
                    float bottomFalloff, float topFalloff) {
    if (d.y < baseY - 0.5 || d.y > baseY + 0.8) return 0.0;
    float az = atan(d.z, d.x);
    float curtainY = baseY
                   + sin(az * 1.0 + t * speed + phase) * 0.16
                   + sin(az * 3.0 + t * speed * 0.6 + phase * 1.3) * 0.06
                   + sin(az * 5.0 - t * speed * 0.35 + phase * 2.1) * 0.025;
    float distFromCurtain = d.y - curtainY;
    float intensity;
    if (distFromCurtain < 0.0) {
        intensity = exp(distFromCurtain * bottomFalloff);
    } else {
        intensity = exp(-distFromCurtain * topFalloff);
    }
    float ribbonHi = sin(az * 32.0 + t * 1.6 + phase * 5.0) * 0.4 + 0.6;
    float ribbonLo = sin(az * 8.0  + t * 0.5 + phase * 2.0) * 0.5 + 0.5;
    float ribbons = ribbonHi * (0.40 + 0.60 * ribbonLo);
    intensity *= 0.35 + 0.75 * ribbons;
    float patches = fbm(vec3(cos(az) * 2.5, sin(az) * 2.5, t * 0.18 + phase), 3);
    intensity *= 0.50 + 0.70 * patches;
    return max(0.0, intensity);
}

vec3 starfield(vec3 d, float t, vec3 tint) {
    vec3 result = vec3(0.0);
    vec3 p = d * 80.0;
    vec3 i = floor(p);
    float h = hash13(i);
    if (h > 0.987) {
        vec3 f = fract(p) - 0.5;
        float dist2 = dot(f, f);
        float core = exp(-dist2 * 800.0);
        float halo = exp(-dist2 *  90.0) * 0.30;
        float bright = (h - 0.987) / 0.013;
        float twinkle = 0.4 + 0.6 * sin(t * 2.0 + h * 113.0);
        float tw = hash13(i + vec3(7.7));
        vec3 col = mix(vec3(0.92, 0.95, 1.00), vec3(1.00, 0.93, 0.85), tw);
        col = mix(col, tint, 0.10);
        result += col * (core + halo) * bright * twinkle;
    }
    vec3 p2 = d * 200.0;
    vec3 i2 = floor(p2);
    float h2 = hash13(i2 + vec3(1.0));
    if (h2 > 0.991) {
        vec3 f2 = fract(p2) - 0.5;
        float dist2 = dot(f2, f2);
        float core = exp(-dist2 * 1500.0);
        float bright = (h2 - 0.991) / 0.009;
        float twinkle = 0.5 + 0.5 * sin(t * 1.5 + h2 * 91.0);
        result += vec3(0.95, 0.95, 1.00) * core * bright * twinkle * 0.7;
    }
    return result;
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float t = data[0].z * data[4].y * 0.8;
    float alpha = data[0].w;
    vec3 accent = clamp(data[1].rgb, vec3(0.05), vec3(1.0));
    float inten = clamp(data[4].w, 0.1, 3.0);

    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);

    vec3 cMain   = accent;
    vec3 cAlt    = clamp(accent.gbr * 1.10, vec3(0.05), vec3(1.0));
    vec3 cWarm   = clamp(accent + vec3(0.20, -0.05, -0.10), vec3(0.05), vec3(1.0));
    vec3 cBright = mix(accent, vec3(1.0), 0.55);
    vec3 cComp   = clamp(vec3(1.0) - accent * 0.75, vec3(0.05), vec3(1.0));

    vec3 nightZenith  = mix(vec3(0.003, 0.003, 0.012), accent * 0.04, 0.40);
    vec3 nightHigh    = mix(vec3(0.018, 0.020, 0.055), accent * 0.10, 0.50);
    vec3 nightHorizon = mix(vec3(0.040, 0.040, 0.085), accent * 0.22, 0.65);
    vec3 nightLow     = vec3(0.004, 0.004, 0.020);

    vec3 sky = nightZenith;
    sky = mix(sky, nightHigh,    smoothstep(1.00, 0.45, d.y));
    sky = mix(sky, nightHorizon, smoothstep(0.45, 0.00, d.y));
    sky = mix(sky, nightLow,     smoothstep(0.00, -0.60, d.y));

    float horizonGlow = exp(-d.y * d.y * 80.0);
    sky += accent * horizonGlow * 0.10;

    float lowMist = exp(-d.y * d.y * 25.0) * smoothstep(-0.10, 0.30, d.y);
    sky += accent * lowMist * 0.07;

    vec3 color = sky;
    color += starfield(d, t, accent) * data[5].x * 1.3;

    vec3 col1 = cMain;
    vec3 col2 = mix(cAlt, cBright, 0.40);
    vec3 col3 = cWarm;
    vec3 col4 = mix(cMain, cComp, 0.30);

    float a1 = auroraCurtain(d, t, 0.18,  0.0, 0.32, 8.0, 3.2);
    float a2 = auroraCurtain(d, t, 0.10,  1.7, 0.42, 7.0, 2.8);
    float a3 = auroraCurtain(d, t, 0.32,  3.4, 0.25, 9.0, 3.6);
    float a4 = auroraCurtain(d, t, 0.05, -2.1, 0.20, 6.0, 2.5);

    color += col1 * a1 * 1.65 * inten;
    color += col2 * a2 * 1.30 * inten;
    color += col3 * a3 * 1.05 * inten;
    color += col4 * a4 * 0.85 * inten;

    float bases = a1 * a1 * 1.0
                + a2 * a2 * 0.8
                + a3 * a3 * 0.6
                + a4 * a4 * 0.5;
    color += cBright * bases * 0.45 * inten;

    color = color / (1.0 + color * 0.42);
    color = pow(max(color, vec3(0.0)), vec3(0.92));

    fragColor = vec4(color, alpha);
}
