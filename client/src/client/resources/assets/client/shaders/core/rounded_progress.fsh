#version 150

layout(std140) uniform ProgressData {
    vec4 screen;
    vec4 shapes[256];
};

flat in int shapeIndex;
in vec2 localPos;
out vec4 fragColor;

const float TAU = 6.283185307179586;

float roundBoxDistance(vec2 point, vec2 halfSize, float cornerRadius) {
    vec2 q = abs(point) - halfSize + cornerRadius;
    return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - cornerRadius;
}

void main() {
    int base = shapeIndex * 4;
    vec4 bounds = shapes[base];
    vec4 style = shapes[base + 1];
    vec4 fillColor = shapes[base + 2];
    vec4 trackColor = shapes[base + 3];

    vec2 halfSize = bounds.zw * 0.5;
    vec2 point = localPos - halfSize;

    float radius = clamp(style.x, 0.0, min(halfSize.x, halfSize.y));
    float band = style.y;

    float outside = roundBoxDistance(point, halfSize, radius);
    float shape = band > 0.0 ? max(outside, -band - outside) : outside;
    float coverage = clamp(0.5 - shape, 0.0, 1.0);
    if (coverage <= 0.0) discard;

    float progress = clamp(style.z, 0.0, 1.0);
    float mask = 1.0;
    if (progress < 1.0) {
        float angle = atan(point.x, -point.y) / TAU;
        float clockwise = angle < 0.0 ? angle + 1.0 : angle;
        mask = progress <= 0.0 ? 0.0 : 1.0 - smoothstep(progress - 0.0025, progress + 0.0025, clockwise);
    }

    vec4 color = mix(trackColor, fillColor, mask);
    fragColor = vec4(color.rgb, color.a * coverage);
}
