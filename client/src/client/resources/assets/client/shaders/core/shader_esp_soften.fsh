#version 330

uniform sampler2D Sampler0;

in vec2 texCoord;

out vec4 fragColor;

const vec2 BOX[3] = vec2[](vec2(-1.5, 2.0), vec2(0.5, 2.0), vec2(2.0, 1.0));
const vec2 WIDE[4] = vec2[](vec2(-2.3333333, 3.0), vec2(-0.5, 6.0), vec2(1.4, 5.0), vec2(3.0, 1.0));
const vec2 TALL[4] = vec2[](vec2(-2.5, 2.0), vec2(-0.5, 4.0), vec2(1.3333333, 3.0), vec2(3.0, 1.0));
const float TOTAL = 125.0;

void main() {
    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        for (int j = 0; j < 4; j++) {
            sum += texture(Sampler0, texCoord + vec2(WIDE[j].x, BOX[i].x) * texel).rgb * (WIDE[j].y * BOX[i].y);
            sum += texture(Sampler0, texCoord + vec2(BOX[i].x, TALL[j].x) * texel).rgb * (BOX[i].y * TALL[j].y);
        }
    }
    fragColor = vec4(sum / TOTAL, 1.0);
}
