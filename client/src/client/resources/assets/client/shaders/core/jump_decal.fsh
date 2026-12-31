#version 150

uniform sampler2D Scene;
uniform sampler2D DepthSampler;

layout(std140) uniform JumpDecal {
    vec4 header;
    vec4 header2;
    mat4 invViewProj;
    vec4 data[96];
};

in vec2 texCoord;
out vec4 fragColor;

const float TAU = 6.28318531;

vec3 worldAt(vec2 uv, float depth) {
    vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 world = invViewProj * clip;
    return world.xyz / world.w;
}

float hash(float n) {
    return fract(sin(n * 12.9898) * 43758.5453);
}

float jagNoise(float x) {
    float i = floor(x);
    float f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(hash(i), hash(i + 1.0), f);
}

float angleDiff(float a, float b) {
    float d = mod(a - b + TAU * 0.5, TAU) - TAU * 0.5;
    return abs(d);
}

float upFacing(vec2 uv, vec2 px, vec3 p) {
    vec3 l = p - worldAt(uv - vec2(px.x, 0.0), textureLod(DepthSampler, uv - vec2(px.x, 0.0), 0.0).r);
    vec3 r = worldAt(uv + vec2(px.x, 0.0), textureLod(DepthSampler, uv + vec2(px.x, 0.0), 0.0).r) - p;
    vec3 d = p - worldAt(uv - vec2(0.0, px.y), textureLod(DepthSampler, uv - vec2(0.0, px.y), 0.0).r);
    vec3 u = worldAt(uv + vec2(0.0, px.y), textureLod(DepthSampler, uv + vec2(0.0, px.y), 0.0).r) - p;
    vec3 dx = dot(l, l) < dot(r, r) ? l : r;
    vec3 dy = dot(d, d) < dot(u, u) ? d : u;
    vec3 n = cross(dx, dy);
    return abs(n.y) / max(length(n), 1e-9);
}

void main() {
    vec2 uv = texCoord;
    vec2 px = 1.0 / max(header.zw, vec2(1.0));
    float depth = texture(DepthSampler, uv).r;
    if (depth >= 1.0) {
        fragColor = vec4(texture(Scene, uv).rgb, 1.0);
        return;
    }

    vec3 p = worldAt(uv, depth);
    int count = int(header.x + 0.5);
    float time = header.y;
    float warp = header2.x;
    float chroma = header2.y;
    float glow = header2.z;

    vec2 offset = vec2(0.0);
    vec2 chromaOffset = vec2(0.0);
    vec3 add = vec3(0.0);
    vec3 paint = vec3(0.0);
    float cover = 0.0;
    float facing = header2.w > 0.5 ? mix(0.35, 1.0, smoothstep(0.3, 0.8, upFacing(uv, px, p))) : 1.0;

    for (int i = 0; i < count && i < 24; i++) {
        vec4 a = data[i * 4];
        vec4 b = data[i * 4 + 1];
        vec4 c = data[i * 4 + 2];
        vec4 e = data[i * 4 + 3];

        vec3 rel = p - a.xyz;
        float vfade = b.w > 1.5 ? 1.0 - smoothstep(1.05, 1.7, abs(rel.y)) : 1.0 - smoothstep(0.55, 1.3, abs(rel.y + 0.1));
        if (vfade <= 0.0) continue;

        float d = length(rel.xz);
        float radius = max(a.w, 1e-3);
        float width = max(b.x, 1e-3);
        float alpha = b.y * vfade;
        float seed = b.z;
        float style = b.w;
        vec3 color = c.rgb;
        vec2 sdir = uv - e.xy;
        float slen = length(sdir);
        sdir = slen > 1e-5 ? sdir / slen : vec2(0.0);

        if (style < 0.5) {
            float x = (d - radius) / width;
            float ring = exp(-x * x);
            float lens = -x * ring;
            offset += sdir * (ring * 0.45 + lens * 1.3) * warp * alpha;
            chromaOffset += sdir * ring * chroma * alpha * 3.0;
            float inner = exp(-pow(max(radius - d, 0.0) / (width * 3.0), 2.0)) * step(d, radius) * 0.25;
            add += color * (ring + inner) * glow * alpha * 0.35;
        } else if (style > 1.5) {
            float x = d - radius;
            float spread = x < 0.0 ? 0.42 * radius : 0.34 * radius;
            float halo = exp(-(x * x) / (spread * spread)) * glow;
            float ring = 1.0 - smoothstep(width * 0.3, width, abs(x));
            float blend = 0.5 + 0.5 * sin(atan(rel.z, rel.x) + seed);
            vec3 tint = mix(color, vec3(c.w, e.z, e.w), blend);
            float body = clamp(ring * 0.9 + halo * 0.42, 0.0, 1.0) * alpha * facing;
            paint = mix(paint, mix(tint, vec3(1.0), ring * 0.3), body);
            cover = 1.0 - (1.0 - cover) * (1.0 - body);
            add += tint * halo * 0.22 * alpha * facing;
        } else {
            float reach = radius;
            if (d > reach * 1.15) continue;
            float ang = atan(rel.z, rel.x);
            float lines = 0.0;
            float halo = 0.0;
            for (int k = 0; k < 7; k++) {
                float fk = float(k);
                float theta = (fk + hash(seed + fk * 3.7) * 0.6) / 7.0 * TAU;
                float len = reach * (0.55 + 0.45 * hash(seed * 1.7 + fk));
                float jag = (jagNoise(d * 3.5 + seed * 13.0 + fk * 5.0) - 0.5) * 0.55 / max(d, 0.35);
                float arc = angleDiff(ang, theta + jag) * d;
                float taper = 1.0 - smoothstep(len * 0.6, len, d);
                float w = width * (0.35 + 0.65 * taper);
                lines += (1.0 - smoothstep(w * 0.25, w, arc)) * taper;
                float haloArg = arc / (w * 4.0);
                halo += exp(-(haloArg * haloArg)) * taper;

                float forkAt = len * (0.35 + 0.3 * hash(seed + fk * 9.1));
                if (d > forkAt) {
                    float side = hash(seed + fk * 2.3) > 0.5 ? 1.0 : -1.0;
                    float forkTheta = theta + side * (0.35 + 0.25 * hash(fk + seed)) * (d - forkAt) / max(d, 0.4);
                    float forkArc = angleDiff(ang, forkTheta + jag * 0.7) * d;
                    float forkTaper = taper * (1.0 - smoothstep(forkAt, forkAt + len * 0.45, d));
                    lines += (1.0 - smoothstep(w * 0.15, w * 0.7, forkArc)) * forkTaper;
                    float forkArg = forkArc / (w * 3.0);
                    halo += exp(-(forkArg * forkArg)) * forkTaper * 0.6;
                }
            }
            float core = exp(-d / (reach * 0.18)) * 0.6;
            float pulse = 0.85 + 0.15 * sin(time * 9.0 + seed * 20.0);
            float lit = clamp(lines, 0.0, 1.0) * 1.6 + halo * 0.35 * glow + core;
            add += mix(color, vec3(1.0), clamp(lines, 0.0, 1.0) * 0.45) * lit * alpha * pulse;
            offset += sdir * halo * warp * alpha * 0.25;
        }
    }

    vec2 base = uv + offset * px;
    vec3 col;
    if (dot(chromaOffset, chromaOffset) > 1e-4) {
        col.r = texture(Scene, base + chromaOffset * px).r;
        col.g = texture(Scene, base).g;
        col.b = texture(Scene, base - chromaOffset * px).b;
    } else {
        col = texture(Scene, base).rgb;
    }
    fragColor = vec4(col * (1.0 - cover) + paint + add, 1.0);
}
