#version 150

layout(std140) uniform ClickGuiDotsData {
    vec4 uRect;
    vec4 uScreen;
    vec4 uParams;
    vec4 uPrimary;
    vec4 uSecondary;
};

out vec2 screenPosOut;
out vec2 fragPos;

void main() {
    vec2 positions[6] = vec2[](
        vec2(0.0, 0.0), vec2(1.0, 0.0), vec2(1.0, 1.0),
        vec2(0.0, 0.0), vec2(1.0, 1.0), vec2(0.0, 1.0)
    );

    vec2 pos = positions[gl_VertexID];
    vec2 screenPos = uRect.xy + pos * uRect.zw;
    vec2 ndcPos = (screenPos / uScreen.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;

    gl_Position = vec4(ndcPos, 0.0, 1.0);
    screenPosOut = screenPos / uScreen.xy;
    fragPos = screenPos;
}
