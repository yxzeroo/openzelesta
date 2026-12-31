#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    vec2 atlasSize = vec2(textureSize(Sampler0, 0));
    vec2 texel = texCoord0 * atlasSize;
    vec2 footprint = max(fwidth(texel), vec2(0.001));
    // Sample texel centers except where the output pixel crosses a texel boundary.
    vec2 nearestBoundary = floor(texel + 0.5);
    vec2 samplePosition = nearestBoundary + clamp((texel - nearestBoundary) / min(footprint, vec2(1.0)), -0.5, 0.5);
    vec4 color = texture(Sampler0, samplePosition / atlasSize) * vertexColor;
    if (color.a == 0.0) discard;
    fragColor = color * ColorModulator;
}
