#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const float CORE_WHITE = 0.55;
const float GLOW_GAIN = 1.6;

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    float light = max(texel.r, max(texel.g, texel.b)) * texel.a;
    if (light <= 0.0) {
        discard;
    }
    vec3 tint = mix(vertexColor.rgb, vec3(1.0), CORE_WHITE * pow(light, 4.0));
    fragColor = vec4(tint, clamp(light * vertexColor.a * GLOW_GAIN, 0.0, 1.0)) * ColorModulator;
}
