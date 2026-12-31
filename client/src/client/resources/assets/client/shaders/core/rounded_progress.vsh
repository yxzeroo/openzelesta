#version 150

layout(std140) uniform ProgressData {
    vec4 screen;
    vec4 shapes[256];
};

flat out int shapeIndex;
out vec2 localPos;

void main() {
    int item = gl_VertexID / 6;
    int corner = gl_VertexID % 6;

    vec2 cornerPos = vec2(
        corner == 1 || corner == 2 || corner == 4 ? 1.0 : 0.0,
        corner == 2 || corner == 4 || corner == 5 ? 1.0 : 0.0
    );

    vec4 bounds = shapes[item * 4];
    vec2 size = bounds.zw;

    localPos = cornerPos * size;

    vec2 screenPos = (bounds.xy + localPos) * screen.z;
    vec2 ndc = screenPos / (screen.xy * screen.z) * 2.0 - 1.0;

    gl_Position = vec4(ndc.x, -ndc.y, 0.0, 1.0);
}
