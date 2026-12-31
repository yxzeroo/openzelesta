#version 150

layout(std140) uniform GlassRegion {
    vec4 uRegion; // Left, top, right, bottom in framebuffer UVs.
};

out vec2 vUV;

void main() {
    vec2 corners[4] = vec2[](vec2(0, 0), vec2(1, 0), vec2(1, 1), vec2(0, 1));
    int indices[6] = int[](0, 1, 2, 2, 3, 0);
    vUV = mix(uRegion.xy, uRegion.zw, corners[indices[gl_VertexID]]);
    gl_Position = vec4(vUV * 2.0 - 1.0, 0.0, 1.0);
}
