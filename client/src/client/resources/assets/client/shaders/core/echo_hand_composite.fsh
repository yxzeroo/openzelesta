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

vec2 fieldAt(vec2 uv) {
    return texture(Sampler0, uv).rb;
}

vec2 blurField(vec2 uv, vec2 center, vec2 radius) {
    vec2 x = vec2(radius.x, 0.0);
    vec2 y = vec2(0.0, radius.y);
    return (center * 4.0
          + (fieldAt(uv + x) + fieldAt(uv - x) + fieldAt(uv + y) + fieldAt(uv - y)) * 2.0
          + fieldAt(uv + x + y) + fieldAt(uv + x - y)
          + fieldAt(uv - x + y) + fieldAt(uv - x - y)) * 0.0625;
}

void main() {
    float visibility = 1.0 - texture(Sampler1, vUV).a;
    if (visibility <= 0.005) discard;

    vec2 referencePixel = vec2(uScreen.y / uScreen.x, 1.0) / 1080.0;
    vec2 center = fieldAt(vUV);
    vec2 radius = referencePixel * (uParams.z * 2.85);
    vec2 wide = blurField(vUV, center, radius);
    if (max(wide.x, wide.y) <= 0.001) discard;

    vec2 near = blurField(vUV, center, radius * 0.29);
    vec2 mid = blurField(vUV, center, radius * 0.62);
    vec2 field = near * 0.28 + mid * 0.39 + wide * 0.33;
    vec2 haloField = mix(mid, wide, 0.65);
    float halo = smoothstep(0.005, 0.45, max(haloField.x, haloField.y));
    float body = smoothstep(0.04, 0.66, max(field.x * 0.83, field.y));
    float core = smoothstep(0.24, 0.82, field.y);
    vec3 glowColor = mix(uColor.rgb, vec3(1.0), body * 0.22 + core * 0.58);

    float intensity = (halo * 0.52 + body * 0.88 + core * 1.05) * uParams.y;
    float alpha = intensity / (1.0 + intensity) * uColor.a * visibility;
    fragColor = vec4(glowColor, alpha);
}
