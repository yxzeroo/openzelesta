#version 150

uniform sampler2D Scene;
uniform sampler2D DepthSampler;
uniform sampler2D LightSampler;
uniform sampler2D HeavySampler;

layout(std140) uniform FogPost {
    mat4 CamRot;
    vec4 Screen;
    vec4 Proj;
    vec4 Range;
    vec4 Look;
    vec4 ColorA;
    vec4 ColorB;
    vec4 Light;
};

in vec2 texCoord;
out vec4 fragColor;

float wave(vec3 p, float t) {
    float v = sin(p.x * 1.7 + t * 0.9 + sin(p.z * 1.3 - t * 0.6) * 1.4);
    v += sin(p.z * 2.3 - t * 0.7 + sin(p.y * 1.9 + t * 0.5) * 1.2) * 0.6;
    v += sin((p.x + p.y) * 3.1 + t * 1.3 + sin(p.x * 2.6 - t) * 0.8) * 0.35;
    return v;
}

vec4 pyramid(vec2 uv, float heavyMix) {
    return mix(texture(LightSampler, uv), texture(HeavySampler, uv), heavyMix);
}

void main() {
    vec3 base = texture(Scene, texCoord).rgb;
    float depth = texture(DepthSampler, texCoord).r;
    bool sky = depth >= 0.99999;
    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 viewRay = vec3(ndc * Proj.xy, -1.0);
    float dist = Range.w;
    if (!sky) {
        float viewZ = Proj.w / (depth * 2.0 - 1.0 + Proj.z);
        dist = viewZ * length(viewRay);
    }
    float present = sky ? Look.x : smoothstep(Range.x, max(Range.y, Range.x + 0.5), dist);
    if (present <= 0.002) {
        fragColor = vec4(base, 1.0);
        return;
    }

    bool liquid = Screen.w > 0.5;
    float heavyMix = smoothstep(0.35, 1.0, present) * (liquid ? 0.55 : 1.0);
    vec2 uv = texCoord;
    vec3 normal = vec3(0.0, 0.0, 1.0);
    float time = Screen.z * ColorA.w;

    if (liquid) {
        vec3 dir = normalize((CamRot * vec4(viewRay, 0.0)).xyz);
        vec3 p = dir * (6.0 / max(ColorB.w, 0.05));
        float e = 0.02;
        float h = wave(p, time);
        float hx = wave(p + vec3(e, 0.0, 0.0), time);
        float hy = wave(p + vec3(0.0, e, 0.0), time);
        normal = normalize(vec3((h - hx) / e, (h - hy) / e, 6.0));
        uv += normal.xy * Look.z * 0.035 * present;
    }

    vec3 blurred;
    float cover;
    if (liquid) {
        vec2 shift = normal.xy * Look.z * 0.006 * present;
        vec4 r = pyramid(uv + shift, heavyMix);
        vec4 g = pyramid(uv, heavyMix);
        vec4 b = pyramid(uv - shift, heavyMix);
        blurred = vec3(r.r / max(r.a, 0.003), g.g / max(g.a, 0.003), b.b / max(b.a, 0.003));
        cover = g.a;
    } else {
        vec4 f = pyramid(uv, heavyMix);
        blurred = f.rgb / max(f.a, 0.003);
        cover = f.a;
    }

    float lum = dot(blurred, vec3(0.299, 0.587, 0.114));
    vec3 tintColor = mix(ColorA.rgb, ColorB.rgb, liquid ? clamp(0.5 + normal.x * 3.0, 0.0, 1.0) : 0.0);
    blurred = mix(blurred, tintColor * (0.35 + 0.65 * lum), clamp(Look.y * present, 0.0, 1.0));

    if (liquid) {
        float spec = pow(max(dot(normal, normalize(vec3(Light.xy, 1.0))), 0.0), 48.0);
        float rim = present * (1.0 - present) * 4.0;
        blurred += ColorB.rgb * Look.w * (spec * 0.9 + rim * 0.12) * present;
    }

    float t = present * clamp(cover * 2.0, 0.0, 1.0);
    if (sky) t = present;
    fragColor = vec4(mix(base, blurred, t), 1.0);
}
