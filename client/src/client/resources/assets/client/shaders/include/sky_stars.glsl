float skyStarHash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 skyStarChart(vec3 d, float seed, float pixelAngle, float density, float time) {
    float axis = abs(d.z);
    if (axis <= 0.48) return vec3(0.0);
    vec2 p = d.xy / max(axis, 0.35) * 78.0;
    float chartWeight = smoothstep(0.48, 0.76, axis);
    vec2 cell = floor(p);
    vec3 light = vec3(0.0);
    float side = d.z < 0.0 ? -1.0 : 1.0;
    float chartSeed = seed + (side < 0.0 ? 47.0 : 0.0);
    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 id = cell + vec2(float(x), float(y));
            float h = skyStarHash(vec3(id, chartSeed));
            if (h > 0.095 * density) continue;
            float a = skyStarHash(vec3(id + 13.4, chartSeed + 8.7));
            float b = skyStarHash(vec3(id + 57.8, chartSeed + 21.2));
            vec2 center = id + 0.22 + 0.56 * vec2(a, b);
            vec3 starDir = normalize(vec3(center / 78.0, side));
            float radius = (0.040 + 0.060 * pow(a, 7.0)) / 78.0;
            float sigma = max(radius, pixelAngle * 0.43);
            vec3 delta = d - starDir;
            float profile = exp(-0.5 * dot(delta, delta) / (sigma * sigma));
            float coverage = min(1.0, radius * radius / (sigma * sigma));
            float lum = mix(0.55, 3.8, pow(b, 5.0));
            float twinkle = 1.0 + 0.12 * sin(time * (0.65 + 1.25 * a) + b * 62.83);
            vec3 tint = mix(vec3(0.73, 0.84, 1.0), vec3(1.0, 0.91, 0.76), a);
            light += tint * profile * coverage * lum * twinkle * chartWeight;
        }
    }
    return light;
}

vec3 skyStars(vec3 d, float density, float time) {
    float pixelAngle = max(length(dFdx(d)), length(dFdy(d)));
    return skyStarChart(d.xyz, 7.0, pixelAngle, density, time)
         + skyStarChart(d.yzx, 103.0, pixelAngle, density, time)
         + skyStarChart(d.zxy, 213.0, pixelAngle, density, time);
}
