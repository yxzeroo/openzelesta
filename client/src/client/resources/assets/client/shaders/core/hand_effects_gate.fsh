#version 330

layout(std140) uniform Uniforms {
    vec4 uScreen;
    vec4 uColor;
    vec4 uParams;
};

uniform sampler2D Sampler0;

in vec2 vUV;
out vec4 fragColor;

void main() {
    vec2 texel = uScreen.xy;
    float tapStep = uScreen.z;
    int taps = int(uScreen.w + 0.5);
    float bias = uColor.x;
    float found = 0.0;

    for (int y = 0; y < taps; y++) {
        for (int x = 0; x < taps; x++) {
            vec2 offset = (vec2(float(x), float(y)) * tapStep + bias) * texel;
            found = max(found, texture(Sampler0, clamp(vUV + offset, vec2(0.0), vec2(1.0))).a);
        }
    }

    fragColor = vec4(found > 0.0 ? 1.0 : 0.0);
}
