#version 150

out vec2 fragUv;

void main() {
    int corner = gl_VertexID % 6;
    vec2 pos = vec2(
        (corner == 1 || corner == 2 || corner == 4) ? 1.0 : 0.0,
        (corner == 2 || corner == 4 || corner == 5) ? 1.0 : 0.0
    );
    fragUv = pos;
    gl_Position = vec4(pos * 2.0 - 1.0, 0.0, 1.0);
}
