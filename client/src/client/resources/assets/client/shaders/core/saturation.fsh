#version 150

layout(std140) uniform SaturationData {
    vec4 params;
    vec4 gains;
};

uniform sampler2D Sampler0;

in vec2 fragUv;
out vec4 fragColor;

void main() {
    vec4 base = texture(Sampler0, fragUv);
    vec3 color = base.rgb * gains.rgb;
    color = (color - 0.5) * params.z + 0.5;
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(vec3(luma), color, params.x);
    color += params.y;
    fragColor = vec4(clamp(color, 0.0, 1.0), base.a);
}
