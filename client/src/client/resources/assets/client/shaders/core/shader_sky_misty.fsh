#version 150

#moj_import <client:sky_stars.glsl>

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
        p = p * 2.05 + vec3(13.1, 7.4, 2.9);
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

vec3 hue(vec3 c) {
    return c / max(max(c.r, max(c.g, c.b)), 0.05);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y;
    float alpha = data[0].w;
    vec3 c1 = hue(clamp(data[1].rgb, vec3(0.0), vec3(1.0)));
    vec3 c2 = hue(clamp(data[2].rgb, vec3(0.0), vec3(1.0)));
    bool fogOn = data[3].a > 0.5;
    vec3 mistColor = fogOn ? clamp(data[3].rgb, vec3(0.0), vec3(1.0)) : c1 * 0.62;
    float fogAmount = fogOn ? data[5].z : 0.6;
    float scale = clamp(data[4].z, 0.4, 3.0);
    float strength = clamp(data[4].w, 0.1, 1.0);
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    float up = clamp(d.y, -1.0, 1.0);

    vec3 zenith = mix(c2, c1, 0.25) * 0.42;
    vec3 horizon = mix(c1, c2, 0.2) * 0.95;
    vec3 sky = mix(horizon, zenith, pow(smoothstep(-0.02, 0.85, up), 0.6));

    vec3 moonDir = normalize(vec3(0.0, 0.035, 1.0));
    vec3 moonSide = normalize(cross(vec3(0.0, 1.0, 0.0), moonDir));
    float mx = dot(d, moonSide);
    float my = d.y - moonDir.y;
    float moonFacing = max(dot(d, moonDir), 0.0);
    vec3 moonTint = mix(vec3(0.82, 1.0, 0.78), c1, 0.25);
    sky += horizon * 0.55 * pow(moonFacing, 10.0) * strength;
    sky += mix(moonTint, c1, 0.4) * exp(-abs(my) * 70.0) * exp(-abs(mx) * 5.0) * step(0.0, dot(d, moonDir)) * 0.55;
    if (moonFacing > 0.99) {
        sky += moonTint * pow(moonFacing, 2500.0) * 2.4;
        sky += vec3(1.0) * pow(moonFacing, 20000.0) * 2.0;
    }

    vec3 bandAxis = normalize(vec3(0.93, 0.0, -0.36));
    vec3 along = normalize(cross(bandAxis, vec3(0.0, 1.0, 0.0)));
    float bandDist = dot(d, bandAxis) - 0.18;
    float warp = (valueNoise3(vec3(d.y * 5.0, dot(d, along) * 5.0, time * 0.01) * scale) - 0.5) * 0.12;
    float bandArg = (bandDist + warp) * 11.0;
    float band = exp(-(bandArg * bandArg)) * smoothstep(0.02, 0.3, up);
    float wisps = fbm3(vec3(dot(d, bandAxis) * 40.0, d.y * 9.0, dot(d, along) * 9.0) * scale + vec3(21.7, time * 0.02, 0.0));
    float streaks = smoothstep(0.38, 0.75, wisps);
    vec3 wispColor = mix(c2, vec3(0.75, 0.8, 1.0), 0.35);
    sky += wispColor * band * (0.06 + 0.42 * streaks) * strength;

    float starFade = smoothstep(0.04, 0.35, up) * (1.0 - band * 0.6);
    sky += skyStars(d, 0.45 + data[5].x * 0.5, data[0].z) * (0.25 + data[5].x * 0.8) * starFade;

    float mistNoise = fbm3(vec3(d.xz * 3.2 / max(abs(up) + 0.25, 0.25), time * 0.03) * scale);
    float mistBand = exp(-pow(max(up + 0.02, 0.0) * mix(10.0, 3.5, fogAmount), 1.4));
    float mist = clamp(mistBand * (0.5 + 0.5 * mistNoise) * (0.3 + fogAmount), 0.0, 1.0);
    if (up < 0.0) mist = max(mist, smoothstep(0.0, -0.2, up));
    sky = mix(sky, mistColor * (0.7 + 0.2 * mistNoise), mist);

    fragColor = vec4(vec3(1.0) - exp(-max(sky * 1.25, vec3(0.0))), alpha);
}
