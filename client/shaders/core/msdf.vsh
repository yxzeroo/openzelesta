#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

layout(std140) uniform FontData {
    vec4 screenData;
    vec4 outlineColor;
    vec4 atlasData;
};

out vec2 texCoord;
out vec4 charColor;
out float outlineWidth;
out vec4 outColor;
out float pxRange;
out vec2 atlasSize;

void main() {
    vec2 ndcPos = (Position.xy / screenData.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;

    gl_Position = vec4(ndcPos, 0.0, 1.0);

    texCoord = UV0;
    charColor = Color;
    outlineWidth = screenData.w;
    outColor = outlineColor;
    atlasSize = atlasData.xy;
    pxRange = atlasData.z;
}