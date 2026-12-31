#version 150

layout(std140) uniform ClickGuiDotsData {
    vec4 uRect;
    vec4 uScreen;
    vec4 uParams;
    vec4 uPrimary;
    vec4 uSecondary;
};

in vec2 screenPosOut;
in vec2 fragPos;

out vec4 fragColor;

void main() {
    float alpha = uScreen.w;
    if (alpha < 0.01) {
        discard;
    }

    vec2 resolution = uScreen.xy;
    float spacing = 26.0;
    vec2 parallax = (uParams.xy - resolution * 0.5) * 0.02;
    vec2 p = fragPos + parallax;

    vec2 cell = mod(p, vec2(spacing)) - spacing * 0.5;
    float d = length(cell);
    float radius = 1.35;
    float dotMask = 1.0 - smoothstep(radius - 0.8, radius + 0.8, d);
    if (dotMask <= 0.002) {
        discard;
    }

    float rowWave = sin(p.y * 0.055 + uParams.z * 0.8) * 0.5 + 0.5;
    vec3 color = mix(uPrimary.rgb, uSecondary.rgb, rowWave * 0.45);
    float twinkle = 0.75 + 0.25 * sin(uParams.z * 1.4 + p.x * 0.05 + p.y * 0.05);

    fragColor = vec4(color, dotMask * alpha * 0.30 * twinkle);
}
