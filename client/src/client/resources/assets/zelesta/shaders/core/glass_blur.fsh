#version 330

uniform sampler2D DiffuseSampler;

layout(std140) uniform MineeParams {
    vec3 Kernel; // Tap spacing in destination UVs, then the reconstruction flag.
};

in vec2 texCoord;
out vec4 fragColor;

vec3 tap(vec2 offset) {
    return texture(DiffuseSampler, clamp(texCoord + offset, 0.0, 1.0)).rgb;
}

void main() {
    vec2 halfTexel = Kernel.xy;
    vec2 diagonal = vec2(halfTexel.x, -halfTexel.y);
    vec3 corners = tap(halfTexel) + tap(-halfTexel) + tap(diagonal) + tap(-diagonal);
    if (Kernel.z < 0.5) {
        // Five-tap reduction. Off-center taps gather the neighboring detail before decimation.
        fragColor = vec4((4.0 * tap(vec2(0.0)) + corners) * 0.125, 1.0);
    } else {
        // Reconstruct from the smaller target using a wider, eight-tap kernel.
        vec2 x = vec2(2.0 * halfTexel.x, 0.0);
        vec2 y = vec2(0.0, 2.0 * halfTexel.y);
        fragColor = vec4((2.0 * corners + tap(x) + tap(-x) + tap(y) + tap(-y)) / 12.0, 1.0);
    }
}
