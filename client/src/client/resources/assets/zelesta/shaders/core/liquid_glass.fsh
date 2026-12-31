#version 330
#moj_import <minecraft:dynamictransforms.glsl>

#moj_import <zelesta:shape.glsl>
#moj_import <zelesta:paint.glsl>




uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;

layout(std140) uniform MineeParams {
    vec2 OutSize;
    float PixelScale;
    float Time;
    float Shapes[32];
    float Radii[32];
    float Corners[32];
    int ShapeCount;
    float Merge;
    vec4 Bounds;
    float Blur;
    float Refraction;
    float Bevel;
    float Curve;
    float Magnify;
    float Dispersion;
    float Specular;
    float Sharpness;
    vec3 SpecularColor;
    vec2 LightDir;
    float Rim;
    float RimWidth;
    float Fresnel;
    float Saturation;
    float Brightness;
    float Contrast;
    float Grain;
    float Wobble;
    float WobbleScale;
    float WobbleSpeed;
    float Depth;
    int TintType;
    int TintCount;
    float TintLab[16];
    vec4 TintPos;
    vec2 TintDir;
    vec2 TintCenter;
    float TintRadius;
    float Ripples[16];
    int RippleCount;
};





in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

float shapeDistance(vec2 p, int i) {
    int o = i * 4;
    vec2 center = vec2(Shapes[o], Shapes[o + 1]);
    vec2 halfSize = vec2(Shapes[o + 2], Shapes[o + 3]);
    vec4 radius = vec4(Radii[o], Radii[o + 1], Radii[o + 2], Radii[o + 3]);
    vec4 corner = vec4(Corners[o], Corners[o + 1], Corners[o + 2], Corners[o + 3]);
    return zelesta_roundedBox(p - center, halfSize, radius, corner);
}

float scene(vec2 p) {
    float d = 100000.0;
    for (int i = 0; i < ShapeCount; i++) {
        d = zelesta_smoothMin(d, shapeDistance(p, i), Merge);
    }
    return d;
}

vec2 nearestCenter(vec2 p) {
    float best = 100000.0;
    vec2 center = p;
    for (int i = 0; i < ShapeCount; i++) {
        float d = shapeDistance(p, i);
        if (d < best) {
            best = d;
            center = vec2(Shapes[i * 4], Shapes[i * 4 + 1]);
        }
    }
    return center;
}


vec3 backdrop(vec2 uv) {
    float level = clamp(Blur, 0.0, 1.0) * 3.0;
    if (level < 1.0) {
        return mix(texture(Sampler0, uv).rgb, zelesta_toGamma(texture(Sampler1, uv).rgb), level);
    }
    if (level < 2.0) {
        return mix(zelesta_toGamma(texture(Sampler1, uv).rgb), zelesta_toGamma(texture(Sampler2, uv).rgb), level - 1.0);
    }
    return mix(zelesta_toGamma(texture(Sampler2, uv).rgb), zelesta_toGamma(texture(Sampler3, uv).rgb), level - 2.0);
}

vec2 flow(vec2 p) {
    float t = Time * WobbleSpeed;
    vec2 q = p * (0.04 / max(WobbleScale, 0.05));
    return vec2(zelesta_valueNoise(q + vec2(t * 0.7, t * 0.3)),
                zelesta_valueNoise(q + vec2(-t * 0.4, t * 0.6) + 19.3)) * 2.0 - 1.0;
}

void main() {
    vec2 p = texCoord0;
    float d = scene(p);
    float pixel = max(fwidth(d), 0.0001);
    float mask = clamp(0.5 - d / pixel, 0.0, 1.0);
    if (mask <= 0.0) {
        discard;
    }


    vec2 gradient = vec2(scene(p + vec2(0.5, 0.0)) - scene(p - vec2(0.5, 0.0)),
                         scene(p + vec2(0.0, 0.5)) - scene(p - vec2(0.0, 0.5)));
    float gradientLength = length(gradient);
    vec2 normal = gradientLength > 0.00001 ? gradient / gradientLength : vec2(0.0);


    float edge = 1.0 - clamp(-d / max(Bevel, 0.001), 0.0, 1.0);
    float lens = pow(edge, max(Curve, 0.1));

    vec2 shiftGui = normal * Refraction * lens;
    if (abs(Magnify - 1.0) > 0.001) {
        shiftGui += (nearestCenter(p) - p) * (1.0 - 1.0 / max(Magnify, 0.05));
    }
    if (Wobble > 0.0) {
        shiftGui += flow(p) * Wobble;
    }


    float rippleLight = 0.0;
    for (int i = 0; i < RippleCount; i++) {
        int o = i * 4;
        vec2 delta = p - vec2(Ripples[o], Ripples[o + 1]);
        float dist = length(delta);
        float age = Ripples[o + 2];
        float front = dist - age * 190.0;
        float spread = 9.0 + age * 26.0;
        float envelope = exp(-front * front / (2.0 * spread * spread)) * exp(-age * 2.6);
        float wave = sin(front * 0.42) * envelope * Ripples[o + 3];
        if (dist > 0.001) {
            shiftGui += delta / dist * wave;
        }
        rippleLight += max(wave, 0.0);
    }

    vec2 uv = gl_FragCoord.xy / OutSize;
    vec2 shift = vec2(shiftGui.x, -shiftGui.y) * PixelScale / OutSize;

    vec3 color;
    float spread = Dispersion * lens;
    if (spread > 0.0) {
        color = vec3(backdrop(uv + shift * (1.0 + spread)).r,
                     backdrop(uv + shift).g,
                     backdrop(uv + shift * (1.0 - spread)).b);
    } else {
        color = backdrop(uv + shift);
    }


    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(vec3(luma), color, Saturation);
    color = (color - 0.5) * Contrast + 0.5 + Brightness;


    vec4 tint = zelesta_paint(p - Bounds.xy, Bounds.zw, TintType, TintCount, TintLab, TintPos, TintDir, TintCenter, TintRadius);
    color = mix(color, tint.rgb, tint.a);


    float facing = dot(normal, normalize(LightDir));
    float highlight = pow(max(facing, 0.0), 2.0) + 0.4 * pow(max(-facing, 0.0), 2.0);
    color += SpecularColor * highlight * pow(edge, max(Sharpness, 0.1)) * Specular;
    color += SpecularColor * Fresnel * edge * edge * 0.5;
    color += SpecularColor * rippleLight * 0.03;


    float rim = smoothstep(-(max(RimWidth, 0.0) + 1.0) * pixel, -0.5 * pixel, d);
    color += SpecularColor * rim * Rim * (0.35 + 0.65 * max(facing, 0.0));


    color -= Depth * edge * edge * max(normal.y, 0.0);


    color += (zelesta_noise(gl_FragCoord.xy) - 0.5) * (Grain + 1.0 / 255.0);

    vec4 modulate = vertexColor * ColorModulator;
    fragColor = vec4(clamp(color, 0.0, 1.0) * modulate.rgb, mask * modulate.a);
}

