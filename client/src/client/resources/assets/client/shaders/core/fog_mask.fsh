#version 150

uniform sampler2D Scene;
uniform sampler2D DepthSampler;

layout(std140) uniform FogPost {
    mat4 CamRot;
    vec4 Screen;
    vec4 Proj;
    vec4 Range;
    vec4 Look;
    vec4 ColorA;
    vec4 ColorB;
    vec4 Light;
};

layout(std140) uniform FogStep {
    vec4 Step;
};

in vec2 texCoord;
out vec4 fragColor;

float fogAmount(vec2 uv) {
    float depth = texture(DepthSampler, uv).r;
    if (depth >= 0.99999) return Look.x;
    vec2 ndc = uv * 2.0 - 1.0;
    float viewZ = Proj.w / (depth * 2.0 - 1.0 + Proj.z);
    float dist = viewZ * length(vec3(ndc * Proj.xy, 1.0));
    return smoothstep(Range.x, max(Range.y, Range.x + 0.5), dist);
}

void main() {
    float w[5] = float[](0.227027, 0.194595, 0.121622, 0.054054, 0.016216);
    vec4 acc = vec4(0.0);
    for (int i = -4; i <= 4; i++) {
        vec2 uv = texCoord + Step.xy * float(i);
        float m = fogAmount(uv);
        acc += vec4(texture(Scene, uv).rgb * m, m) * w[abs(i)];
    }
    fragColor = acc;
}
