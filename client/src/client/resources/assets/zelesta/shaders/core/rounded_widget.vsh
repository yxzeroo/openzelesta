#version 330

struct Widget {
    vec4 bounds;
    vec4 shape;
    vec4 fill;
    vec4 border;
};

layout(std140) uniform WidgetData {
    vec4 screen;
    Widget widgets[64];
};

out vec2 localPosition;
flat out vec2 halfSize;
flat out float radius;
flat out vec4 fill;
flat out vec4 border;

const vec2 corners[6] = vec2[6](
    vec2(-1, -1), vec2(1, -1), vec2(1, 1),
    vec2(-1, -1), vec2(1, 1), vec2(-1, 1)
);

void main() {
    Widget widget = widgets[gl_VertexID / 6];
    halfSize = widget.bounds.zw * 0.5;
    radius = widget.shape.x;
    fill = widget.fill;
    border = widget.border;

    localPosition = corners[gl_VertexID % 6] * (halfSize + 1.0);
    vec2 pixel = widget.bounds.xy + halfSize + localPosition;
    vec2 ndc = pixel / (screen.xy * screen.z) * 2.0 - 1.0;
    gl_Position = vec4(ndc.x, -ndc.y, 0.0, 1.0);
}
