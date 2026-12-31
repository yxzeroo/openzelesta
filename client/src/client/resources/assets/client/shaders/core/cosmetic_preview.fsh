#version 150

layout(std140) uniform PreviewData {
    mat4 uMVP;
    vec4 uState;
};

in vec2 texCoord;
in vec4 vertexColor;

out vec4 fragColor;

uniform sampler2D Sampler0;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 texel = texCoord * size;
    vec2 seam = floor(texel + 0.5);
    vec2 footprint = max(fwidth(texel), vec2(1e-4));
    texel = seam + clamp((texel - seam) / footprint, -0.5, 0.5);
    vec4 color = texture(Sampler0, texel / size) * vertexColor;
    if (color.a < 0.06) {
        discard;
    }
    fragColor = vec4(color.rgb, color.a * uState.x);
}
