#version 330

layout(std140) uniform PreviewData {
    mat4 uMVP;
    vec4 uState;
};

in vec3 Position;
in vec2 UV0;
in vec4 Color;

out vec4 FragColor;

void main() {
    FragColor = Color;
    gl_Position = uMVP * vec4(Position, 1.0);
}
