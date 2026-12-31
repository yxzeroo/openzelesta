#version 150

layout(std140) uniform MotionBlurData {
    mat4 Reprojection;
    vec4 Amount;
};

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

in vec2 fragUv;
out vec4 fragColor;

const int SAMPLES = 12;
const float MAX_LENGTH = 0.08;

void main() {
    vec4 base = texture(SceneSampler, fragUv);
    fragColor = base;

    float depth = texture(DepthSampler, fragUv).r;
    vec4 previous = Reprojection * vec4(vec3(fragUv, depth) * 2.0 - 1.0, 1.0);
    if (previous.w <= 0.0) return;

    vec2 velocity = (fragUv - (previous.xy / previous.w * 0.5 + 0.5)) * Amount.x;
    float distance = length(velocity);
    if (distance * float(textureSize(SceneSampler, 0).y) < 0.5) return;
    velocity *= min(1.0, MAX_LENGTH / distance);

    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 color = vec3(0.0);
    for (int i = 0; i < SAMPLES; i++) {
        float offset = (float(i) + noise) / float(SAMPLES) - 0.5;
        color += texture(SceneSampler, clamp(fragUv + velocity * offset, 0.0, 1.0)).rgb;
    }
    fragColor = vec4(color / float(SAMPLES), base.a);
}
