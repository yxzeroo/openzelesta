#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

#ifndef UNTEXTURED
uniform sampler2D Sampler0;
#endif

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;

out vec4 vertexColor;
out vec2 texCoord0;
out vec3 viewPos;
out vec3 patternPos;
flat out ivec2 patternCode;
flat out int patternSource;

const int NO_SURFACE_COORDS = -32768;
const float SURFACE_SUBTEXELS = 16.0;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * view;
    viewPos = view.xyz;
    vertexColor = Color;
    texCoord0 = UV0;
    patternCode = UV2;
    patternSource = 0;
#ifdef UNTEXTURED
    patternPos = vec3(UV0, 0.0);
#else
    patternPos = vec3(UV0 * vec2(textureSize(Sampler0, 0)), 0.0);
#endif
    if (UV1.y != NO_SURFACE_COORDS) {
#ifdef UNTEXTURED
        patternPos.z = float(UV1.x) / SURFACE_SUBTEXELS;
        patternSource = 1;
#else
        patternPos = vec3(vec2(UV1) / SURFACE_SUBTEXELS, 0.0);
        patternSource = 2;
#endif
    }
}
