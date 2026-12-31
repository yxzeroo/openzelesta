#version 330

layout(std140) uniform EchoHand {
    vec4 uScreen;
    vec4 uColor;
    vec4 uParams;
    vec4 uNoise;
    vec4 uWind;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 vUV;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 345.45));
    p += dot(p, p + 34.345);
    return fract(p.x * p.y);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float maskAt(vec2 uv) {
    return texture(Sampler1, uv).a;
}

float plumeRow(vec2 uv, vec2 radius, float height, float bend, float width) {
    vec2 center = uv - radius * vec2(bend * height, height);
    vec2 side = vec2(radius.x * width, 0.0);
    return maskAt(center) * 0.40 + (maskAt(center - side) + maskAt(center + side)) * 0.30;
}

float flameCoverage(vec2 uv, vec2 radius, float bend) {
    float coverage = plumeRow(uv, radius, -0.30, bend, 0.45) * 0.13
                   + plumeRow(uv, radius,  0.18, bend, 0.78) * 0.23
                   + plumeRow(uv, radius,  0.66, bend, 0.74) * 0.23
                   + plumeRow(uv, radius,  1.14, bend, 0.60) * 0.18
                   + plumeRow(uv, radius,  1.60, bend, 0.40) * 0.14
                   + plumeRow(uv, radius,  2.05, bend, 0.22) * 0.09;
    return 1.0 - exp2(-coverage * 4.0);
}

void main() {
    float current = maskAt(vUV);
    if (current >= 0.995) {
        fragColor = vec4(0.0, current, 0.0, 1.0);
        return;
    }

    float dt = uScreen.z;
    float time = uScreen.w * uNoise.x;
    float swirl = uNoise.z / 2.25;
    vec2 aspect = vec2(uScreen.x / uScreen.y, 1.0);
    vec2 referencePixel = 1.0 / (1080.0 * aspect);
    vec2 p = (vUV - 0.5) * aspect * uNoise.y;

    vec2 plume = p * vec2(2.10, 1.48) - vec2(0.0, time * 0.70);
    float rolling = valueNoise(plume);
    float detail = valueNoise(plume * 2.05 + vec2(rolling * 1.4, -time * 0.37));
    float crest = smoothstep(0.16, 0.82, rolling * 0.82 + detail * 0.18);
    float bend = (mix(rolling, detail, 0.35) - 0.5) * swirl + clamp(uWind.x * 0.08, -0.65, 0.65);

    vec2 radius = referencePixel * (uWind.w * 5.85);
    radius *= vec2(mix(0.80, 1.32, crest), mix(0.68, 1.64, crest));
    float coverage = flameCoverage(vUV, radius, bend);
    float heat = mix(0.34, 1.0, smoothstep(0.12, 0.77, crest * 0.81 + detail * 0.19));
    float flame = coverage * heat * (0.72 + 0.15 * uNoise.w) * (0.5 + 0.34 * uWind.z);
    flame = (flame / (0.32 + flame)) * (1.0 - current);

    vec2 velocity = vec2(bend * 66.0 + uWind.x * 22.0,
                         mix(37.0, 112.0, crest) + uWind.y * 20.0);
    float previousTrail = texture(Sampler0, vUV - velocity * referencePixel * dt).r;
    float previousMask = texture(Sampler0, vUV).g;
    float exposed = smoothstep(0.02, 0.55, previousMask - current);
    float fading = max(previousTrail * uParams.x - dt * mix(0.6, 0.32, heat), 0.0);
    float trail = max(fading, max(exposed * 0.62, flame * 0.72));
    fragColor = vec4(trail, current, flame, 1.0);
}
