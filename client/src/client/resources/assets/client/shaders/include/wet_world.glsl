layout(std140) uniform WetWorld {
    mat4 uInvProjection;
    mat4 uProjection;
    mat4 uViewRot;
    vec4 uCamera;
    vec4 uScreen;
    vec4 uSurface;
    vec4 uQuality;
    vec4 uFog;
    vec4 uHorizon;
    vec4 uZenith;
    vec4 uSunDir;
    vec4 uSunColor;
};

uniform sampler2D Scene;
uniform sampler2D DepthSampler;

const float SKY_DEPTH = 0.99999;
const float TAU = 6.2831853;
const float SPACE = TAU / 1024.0;
const float CLOCK = TAU / 120.0;

float hash(ivec2 cell, int salt) {
    uvec2 q = uvec2(cell + 65536) * uvec2(1597334673u, 3812015801u);
    uint n = (q.x ^ q.y ^ (uint(salt) * 2246822519u)) * 1597334673u;
    n ^= n >> 15u;
    n *= 2246822519u;
    n ^= n >> 13u;
    return float(n & 0xFFFFFFu) / 16777215.0;
}

float noise(vec2 p, int period, int salt) {
    vec2 base = floor(p);
    vec2 f = p - base;
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    int mask = period - 1;
    ivec2 a = ivec2(base) & mask;
    ivec2 b = (a + 1) & mask;
    return mix(
        mix(hash(a, salt), hash(ivec2(b.x, a.y), salt), f.x),
        mix(hash(ivec2(a.x, b.y), salt), hash(b, salt), f.x),
        f.y);
}

vec3 viewPosition(vec2 uv, float depth) {
    vec4 v = uInvProjection * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    return v.xyz / v.w;
}

float linearDepth(vec2 uv, float depth) {
    vec4 ndc = vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    vec4 row = vec4(uInvProjection[0][3], uInvProjection[1][3], uInvProjection[2][3], uInvProjection[3][3]);
    return 1.0 / max(dot(row, ndc), 1e-6);
}

vec3 neighbour(ivec2 pixel, ivec2 offset) {
    ivec2 p = clamp(pixel + offset, ivec2(0), ivec2(uScreen.xy) - 1);
    return viewPosition((vec2(p) + 0.5) / uScreen.xy, texelFetch(DepthSampler, p, 0).r);
}

vec3 surfaceNormal(ivec2 pixel, vec3 position) {
    vec3 left = position - neighbour(pixel, ivec2(-1, 0));
    vec3 right = neighbour(pixel, ivec2(1, 0)) - position;
    vec3 down = position - neighbour(pixel, ivec2(0, -1));
    vec3 up = neighbour(pixel, ivec2(0, 1)) - position;
    vec3 dx = abs(left.z) < abs(right.z) ? left : right;
    vec3 dy = abs(down.z) < abs(up.z) ? down : up;
    vec3 n = cross(dx, dy);
    float len = length(n);
    n = len > 1e-9 ? n / len : -normalize(position);
    n = dot(n, position) > 0.0 ? -n : n;
    vec3 world = mat3(uViewRot) * n;
    return world.y > 0.96 ? vec3(0.0, 1.0, 0.0) : world;
}

vec2 dropRing(vec2 p, float rate, float density, int period, int salt) {
    vec2 base = floor(p);
    ivec2 cell = ivec2(base) & (period - 1);
    float phase = uFog.w * rate + hash(cell, salt);
    int cycle = int(floor(phase));
    float life = fract(phase);
    if (hash(cell, salt + 7 + cycle * 3) > density) return vec2(0.0);
    vec2 center = 0.5 + (vec2(hash(cell, salt + 11 + cycle * 5), hash(cell, salt + 13 + cycle * 7)) - 0.5) * 0.16;
    vec2 d = p - base - center;
    float dist = max(length(d), 1e-3);
    float band = (dist - life * 0.38) / 0.05;
    float fade = (1.0 - life) * (1.0 - life);
    return d / dist * sin(band * 2.2) * exp(-band * band) * fade;
}

vec2 waterSlope(vec2 p, float distance) {
    float t = uFog.w * CLOCK;
    vec2 q = p * SPACE;
    float near = exp(-distance * 0.035);
    vec2 slope = vec2(
        sin(dot(q, vec2(407.0, 293.0)) + t * 61.0) + 0.6 * sin(dot(q, vec2(-831.0, 497.0)) - t * 80.0),
        cos(dot(q, vec2(-358.0, 505.0)) - t * 50.0) + 0.6 * cos(dot(q, vec2(613.0, 922.0)) + t * 67.0)) * 0.0045 * near;
    float rings = 1.0 - smoothstep(14.0, 26.0, distance);
    if (rings > 0.0) {
        float density = mix(0.35, 0.95, uFog.z);
        vec2 drops = dropRing(p * 2.0, 1.3, density, 2048, 17);
        drops += dropRing(p + 0.37, 0.9, density, 1024, 53) * 1.2;
        slope += drops * 0.24 * rings;
    }
    return slope;
}

struct Wet {
    float ground;
    float film;
    float puddle;
    vec3 normal;
};

Wet wetSurface(vec3 position, vec3 normal) {
    Wet wet;
    float distance = length(position);
    wet.ground = smoothstep(0.55, 0.92, normal.y);
    wet.film = mix(0.30 * smoothstep(-0.6, -0.1, normal.y), 1.0, wet.ground);
    wet.puddle = 0.0;
    wet.normal = normal;
    if (wet.ground > 0.01) {
        vec2 p = uCamera.xz + (mat3(uViewRot) * position).xz;
        float pool = noise(p * 0.25, 256, 1) * 0.62 + noise(p * 0.5, 512, 2) * 0.26 + noise(p * 2.0, 2048, 3) * 0.12;
        float level = mix(0.92, 0.22, uSurface.z);
        wet.puddle = smoothstep(level - 0.05, level + 0.07, pool) * wet.ground * step(0.001, uSurface.z);
        vec2 slope = vec2(0.0);
        if (uQuality.w > 0.5) slope = waterSlope(p, distance) * mix(0.35, 1.0, wet.puddle);
        wet.normal = normalize(normal + vec3(-slope.x, 0.0, -slope.y) * wet.ground);
    }
    return wet;
}

float fogAmount(float distance) {
    return smoothstep(uFog.x, max(uFog.y, uFog.x + 0.001), distance);
}

float reflectance(Wet wet, vec3 toEye) {
    float facing = 1.0 - clamp(dot(toEye, wet.normal), 0.0, 1.0);
    float film = 0.04 + 0.96 * facing * facing * facing * facing * facing;
    float pool = 0.10 + 0.90 * facing * facing * facing;
    return min(mix(film, pool, wet.puddle) * wet.film * uSurface.x, mix(0.72, 0.94, wet.puddle));
}

vec3 skyGradient(vec3 direction, vec3 surface) {
    vec3 sky = mix(uHorizon.rgb, uZenith.rgb, sqrt(clamp(direction.y, 0.0, 1.0)));
    return mix(surface * 0.55, sky, uCamera.w);
}

float insideScreen(vec2 uv, float margin) {
    vec2 edge = smoothstep(vec2(0.0), vec2(margin), uv) * smoothstep(vec2(0.0), vec2(margin), 1.0 - uv);
    return edge.x * edge.y;
}
