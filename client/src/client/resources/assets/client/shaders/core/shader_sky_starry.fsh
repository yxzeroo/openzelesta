#version 150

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
    for (int i = 0; i < 4; ++i) {
        v += a * valueNoise3(p);
        p = p * 2.03 + vec3(11.7, 3.1, 19.2);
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

vec3 starTint() {
    int rgb = int(data[7].w);
    if (rgb <= 0) return vec3(1.0);
    return vec3(
        float((rgb >> 16) & 255),
        float((rgb >> 8) & 255),
        float(rgb & 255)) / 255.0;
}

vec3 starChart(vec3 d, float chartSeed, float pixelAngle) {
    float axis = abs(d.z);
    vec2 p = d.xy / max(axis, 0.35) * 78.0;
    float chartWeight = smoothstep(0.48, 0.76, axis);
    if (axis <= 0.48) return vec3(0.0);
    vec2 cell = floor(p);
    vec3 light = vec3(0.0);
    float density = clamp(data[6].w, 0.25, 2.0);
    float size = mix(0.60, 1.65, (clamp(data[4].z, 1.0, 20.0) - 1.0) / 19.0);
    float time = data[0].z;
    float twinkleSpeed = clamp(data[4].y, 0.1, 5.0);
    float seed = chartSeed + (d.z < 0.0 ? 47.0 : 0.0);
    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 id = cell + vec2(float(x), float(y));
            float h = hash13(vec3(id, seed));
            if (h > 0.095 * density) continue;
            float a = hash13(vec3(id + 13.4, seed + 8.7));
            float b = hash13(vec3(id + 57.8, seed + 21.2));
            vec2 center = id + 0.22 + 0.56 * vec2(a, b);
            vec3 starDir = normalize(vec3(center / 78.0, 1.0));
            starDir.z *= (d.z < 0.0 ? -1.0 : 1.0);
            float radius = (0.040 + 0.060 * pow(a, 7.0)) * size / 78.0;
            float sigma = max(radius, pixelAngle * 0.43);
            float dist2 = dot(d - starDir, d - starDir);
            float profile = exp(-0.5 * dist2 / (sigma * sigma));
            float coverage = min(1.0, radius * radius / (sigma * sigma));
            float lum = mix(0.55, 3.8, pow(b, 5.0));
            float twinkle = 1.0 + 0.075 * sin(time * twinkleSpeed * (0.65 + 1.25 * a) + b * 62.83);
            vec3 tint = mix(vec3(0.73, 0.84, 1.0), vec3(1.0, 0.91, 0.76), a) * starTint();
            light += tint * profile * coverage * lum * twinkle * chartWeight;
        }
    }
    return light;
}

float crater(vec3 n, vec3 center, float radius) {
    float q = length(n - normalize(center)) / radius;
    float rimArg = (q - 0.90) * 7.0;
    return -0.13 * exp(-q * q * 3.0) + 0.075 * exp(-(rimArg * rimArg));
}

vec3 lunarSurface(vec2 q) {
    vec3 n = vec3(q, sqrt(max(0.0, 1.0 - dot(q, q))));
    float coarse = fbm3(n * 5.5 + vec3(4.2, 11.1, 8.7));
    float fine = valueNoise3(n * 95.0 + vec3(14.0));
    float maria = smoothstep(0.43, 0.65, coarse + 0.06 * n.x - 0.035 * n.y);
    float albedo = 0.91 - 0.34 * maria + 0.10 * (fine - 0.5);
    albedo += crater(n, vec3(-0.38, -0.45, 0.81), 0.16);
    albedo += crater(n, vec3(0.39, -0.28, 0.88), 0.12);
    albedo += crater(n, vec3(0.60, 0.35, 0.71), 0.105);
    albedo += crater(n, vec3(-0.62, 0.22, 0.75), 0.085);
    albedo += crater(n, vec3(0.09, 0.55, 0.83), 0.075);
    float illumination = max(dot(n, normalize(vec3(-0.34, 0.22, 0.91))), 0.0);
    float limb = 0.82 + 0.18 * sqrt(max(n.z, 0.0));
    return vec3(1.0, 0.965, 0.90) * albedo * (0.055 + 1.65 * illumination) * limb;
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    float brightness = data[7].x;
    float milkyWay = data[7].y;
    float moonOn = data[7].z;
    float exposureIn = data[4].w;
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    float pixelAngle = max(length(dFdx(d)), length(dFdy(d)));
    float visibility = 1.0;
    vec3 sky = mix(vec3(0.003, 0.005, 0.012), vec3(0.024, 0.044, 0.092), smoothstep(0.0, 0.6, abs(d.y)));
    float hazeArg = (abs(d.y) - 0.025) * 7.5;
    float haze = exp(-(hazeArg * hazeArg));
    sky += mix(vec3(0.023, 0.045, 0.084), c1 * 0.13, 0.23) * haze;
    float bandDistance = dot(d, normalize(vec3(0.55, 0.40, -0.73)));
    float warp = (valueNoise3(d * 8.0 + vec3(3.7)) - 0.5) * 0.055;
    float bandArg = (bandDistance + warp) * 7.6;
    float band = exp(-(bandArg * bandArg));
    float wisps = fbm3(d * 17.0 + vec3(21.7));
    float rift = smoothstep(0.38, 0.67, fbm3(d * 31.0 + vec3(5.3)));
    float dust = band * (0.21 + 0.79 * wisps) * (1.0 - 0.78 * rift);
    vec3 dustTint = mix(vec3(0.65, 0.70, 0.80), mix(c1, c2, wisps), 0.20);
    sky += dustTint * dust * 0.18 * clamp(milkyWay, 0.0, 1.5) * visibility;
    vec3 stars = starChart(d.xyz, 7.0, pixelAngle)
               + starChart(d.yzx, 103.0, pixelAngle)
               + starChart(d.zxy, 213.0, pixelAngle);
    sky += stars * clamp(brightness, 0.2, 2.5) * visibility;
    vec3 moonDir = normalize(vec3(0.4, 0.55, 0.7));
    vec3 moonRight = normalize(cross(vec3(0.0, 1.0, 0.0), moonDir));
    vec3 moonUp = cross(moonDir, moonRight);
    float facing = dot(d, moonDir);
    vec2 moonQ = vec2(dot(d, moonRight), dot(d, moonUp)) / max(facing, 0.01) / tan(radians(1.65));
    float moonR = length(moonQ);
    float moonAA = max(fwidth(moonR), pixelAngle / tan(radians(1.65))) * 0.65;
    if (moonOn > 0.5 && facing > 0.0) {
        float halo = exp(-max(moonR - 1.0, 0.0) * 3.8) * (1.0 - smoothstep(2.2, 3.2, moonR));
        sky += vec3(0.018, 0.024, 0.035) * halo * visibility;
        if (moonR < 1.0 + moonAA) {
            float mask = 1.0 - smoothstep(1.0 - moonAA, 1.0 + moonAA, moonR);
            vec2 surfaceQ = moonQ / max(1.0, moonR);
            sky = mix(sky, lunarSurface(surfaceQ) * visibility, mask);
        }
    }
    float exposure = clamp(pow(clamp(exposureIn, 0.001, 0.05) / 0.01, 0.28), 0.52, 1.57);
    sky *= exposure * clamp(alpha, 0.3, 1.0);
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
