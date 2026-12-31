#version 150

uniform sampler2D Source;

layout(std140) uniform FogStep {
    vec4 Step;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 s = Step.xy;
    vec4 c = texture(Source, texCoord) * 0.227027;
    c += (texture(Source, texCoord + s) + texture(Source, texCoord - s)) * 0.194595;
    c += (texture(Source, texCoord + s * 2.0) + texture(Source, texCoord - s * 2.0)) * 0.121622;
    c += (texture(Source, texCoord + s * 3.0) + texture(Source, texCoord - s * 3.0)) * 0.054054;
    c += (texture(Source, texCoord + s * 4.0) + texture(Source, texCoord - s * 4.0)) * 0.016216;
    fragColor = c;
}
