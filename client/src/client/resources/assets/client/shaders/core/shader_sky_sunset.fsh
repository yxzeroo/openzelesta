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

float cloudShape(vec3 d, float altitude, vec2 wind, float scale, float low, float high, int oct) {
    if (d.y < 0.001) return 0.0;
    vec3 p = d * (altitude / max(d.y, 0.001));
    p.xz += wind;
    float n = fbm(vec3(p.x * scale, p.z * scale, altitude * 0.5), oct);
    return smoothstep(low, high, n) * smoothstep(0.001, 0.08, d.y);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float t = data[0].z * data[4].y * 0.5;
    float alpha = data[0].w;
    float inten = clamp(data[4].w, 0.1, 1.0);
    float scaleMul = clamp(data[4].z, 0.45, 3.0);
    vec3 accent = max(clamp(data[1].rgb, vec3(0.0), vec3(1.0)), vec3(0.05));
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);

    vec3 sunDir = normalize(vec3(0.55 + sin(t * 0.04) * 0.04, 0.09, 0.80 + cos(t * 0.04) * 0.04));
    float toSun = max(0.0, dot(d, sunDir));

    vec3 skyZenith = vec3(0.045, 0.025, 0.165);
    vec3 skyHigh   = vec3(0.420, 0.180, 0.420);
    vec3 skyMid    = vec3(0.950, 0.400, 0.350);
    vec3 skyLow    = vec3(1.000, 0.620, 0.250);
    vec3 skyEmber  = vec3(0.450, 0.050, 0.100);

    vec3 sky;
    if (d.y > 0.55) {
        sky = mix(skyHigh, skyZenith, smoothstep(0.55, 1.0, d.y));
    } else if (d.y > 0.18) {
        sky = mix(skyMid, skyHigh, smoothstep(0.18, 0.55, d.y));
    } else if (d.y > 0.0) {
        sky = mix(skyLow, skyMid, smoothstep(0.0, 0.18, d.y));
    } else {
        sky = mix(skyEmber, skyLow, smoothstep(-0.45, 0.0, d.y));
    }

    sky = mix(sky, sky * mix(vec3(1.0), accent * 1.5, 0.45), 0.24);
    sky += vec3(1.00, 0.65, 0.25) * pow(toSun, 8.0) * 0.55;
    sky += vec3(1.00, 0.85, 0.40) * pow(toSun, 24.0) * 0.85;

    vec2 wind = vec2(t * 0.45, t * 0.26);
    float c1 = cloudShape(d, 1.20, wind, 0.55 * scaleMul, 0.42, 0.78, 5);
    float c2 = cloudShape(d, 0.55, wind * 0.85, 1.10 * scaleMul, 0.45, 0.82, 5);
    float c3 = cloudShape(d, 0.30, wind * 0.65, 2.00 * scaleMul, 0.50, 0.85, 4);
    float cloudDepth = clamp(c1 + c2 * 0.85 + c3 * 0.65, 0.0, 1.0);

    float sunFacing = pow(clamp(dot(normalize(d * 0.85 + sunDir * 0.15), sunDir), 0.0, 1.0), 2.5);
    float backlight = pow(toSun, 4.5);
    vec3 cloudShadow = mix(vec3(0.18, 0.10, 0.22), vec3(0.45, 0.25, 0.35), 0.5 + 0.5 * d.y);
    vec3 cloudLit = mix(vec3(1.00, 0.78, 0.45), vec3(1.00, 0.55, 0.30), 0.4);
    vec3 cloudFire = vec3(1.00, 0.92, 0.65);
    vec3 cloudColor = mix(cloudShadow, cloudLit, sunFacing);
    cloudColor = mix(cloudColor, cloudFire, backlight * 0.55);

    float edgeMask = clamp(c2 - c3, 0.0, 1.0) * smoothstep(0.0, 0.4, c2) * (1.0 - smoothstep(0.6, 0.95, c2));
    cloudColor += cloudFire * edgeMask * backlight * 0.85;
    vec3 color = mix(sky, cloudColor, cloudDepth);

    float sunAng = acos(clamp(toSun, -1.0, 1.0));
    float sunDisc = smoothstep(0.032, 0.024, sunAng);
    float sunCorona = exp(-sunAng * 24.0) * 0.45;
    float sunWideHalo = exp(-sunAng * 4.0) * 0.20;
    color += vec3(1.00, 0.95, 0.72) * sunDisc * 4.2 * (1.0 - cloudDepth * 0.82);
    color += vec3(1.00, 0.65, 0.30) * sunCorona;
    color += vec3(1.00, 0.55, 0.25) * sunWideHalo * (1.0 - cloudDepth * 0.5);

    float hazeBand = exp(-d.y * d.y * 80.0);
    vec3 hazeCol = mix(skyEmber, skyLow, 0.6);
    color = mix(color, color * 0.85 + hazeCol * 0.25, hazeBand * 0.5);

    color *= (0.55 + 0.45 * inten);
    color = color / (1.0 + color * 0.45);
    color = pow(max(color, vec3(0.0)), vec3(0.92));
    fragColor = vec4(color, alpha);
}
