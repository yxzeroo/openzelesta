#version 330

in vec2 vUv;
in vec4 vColor;

out vec4 fragColor;

const float FALLOFF = 3.6;

void main() {
    float d = length(vUv);
    if (d >= 1.0) {
        discard;
    }
    float a = exp(-d * d * FALLOFF);
    a *= smoothstep(1.0, 0.82, d);
    fragColor = vec4(vColor.rgb, vColor.a * a);
}
