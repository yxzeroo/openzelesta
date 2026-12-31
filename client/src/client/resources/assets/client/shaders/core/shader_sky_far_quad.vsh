#version 150

void main() {
    int corner = gl_VertexID % 6;
    vec2 cornerPos = vec2(
        (corner == 1 || corner == 2 || corner == 4) ? 1.0 : 0.0,
        (corner == 2 || corner == 4 || corner == 5) ? 1.0 : 0.0
    );
    gl_Position = vec4(cornerPos * 2.0 - 1.0, 1.0, 1.0);
}
