#version 330
#moj_import <minecraft:dynamictransforms.glsl>

#moj_import <zelesta:shape.glsl>
#moj_import <zelesta:paint.glsl>



layout(std140) uniform MineeParams {
    vec2 Size;
    vec4 Radius;
    vec4 Corner;
    int Mode;
    float Thickness;
    float Blur;
    float Spread;
    vec2 Offset;
    int PaintType;
    int PaintCount;
    float PaintLab[16];
    vec4 PaintPos;
    vec2 PaintDir;
    vec2 PaintCenter;
    float PaintRadius;
};


in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec2 halfSize = Size * 0.5;
    vec2 p = texCoord0 - halfSize;
    float coverage;

    if (Mode == 2) {
        float d = zelesta_roundedBox(p - Offset, halfSize, Radius, Corner) - Spread;
        coverage = 0.5 - 0.5 * zelesta_erf(d / (max(Blur, 0.001) * 1.41421356));
    } else {
        float d = zelesta_roundedBox(p, halfSize, Radius, Corner);
        float pixel = max(fwidth(d), 0.0001);
        float inside = clamp(0.5 - d / pixel, 0.0, 1.0);
        if (Mode == 0) {
            coverage = inside;
        } else if (Mode == 1) {
            coverage = inside - clamp(0.5 - (d + Thickness) / pixel, 0.0, 1.0);
        } else if (Mode == 3) {
            float shifted = zelesta_roundedBox(p - Offset, halfSize, Radius, Corner) + Spread;
            coverage = inside * (0.5 + 0.5 * zelesta_erf(shifted / (max(Blur, 0.001) * 1.41421356)));
        } else {
            coverage = 1.0 - inside;
        }
    }

    vec4 color = PaintType == 4 ? vertexColor
            : zelesta_paint(texCoord0, Size, PaintType, PaintCount, PaintLab, PaintPos, PaintDir, PaintCenter, PaintRadius) * vertexColor;
    color *= ColorModulator;
    color.a *= coverage;
    if (color.a <= 0.0) {
        discard;
    }
    color.rgb += (zelesta_noise(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = color;
}

