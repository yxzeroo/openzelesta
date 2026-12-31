#version 150

layout(std140) uniform MotionBlurData {
    mat4 Reprojection;
    vec4 Amount;
};

uniform sampler2D SceneSampler;
uniform sampler2D HistorySampler;

in vec2 fragUv;
out vec4 fragColor;

void main() {
    vec4 base = texture(SceneSampler, fragUv);
    vec3 history = texture(HistorySampler, fragUv).rgb;
    vec3 difference = history - base.rgb;
    vec3 decay = max(abs(difference) * (1.0 - Amount.x), min(abs(difference), vec3(1.0 / 255.0)));
    fragColor = vec4(history - sign(difference) * decay, base.a);
}
