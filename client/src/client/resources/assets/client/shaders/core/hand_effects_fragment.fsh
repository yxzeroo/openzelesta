#version 330

layout(std140) uniform Uniforms {
    vec4 uScreen;
    vec4 uColor;
    vec4 uParams;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 vUV;
out vec4 fragColor;

float sampleMask(vec2 uv) {
    return texture(Sampler0, clamp(uv, vec2(0.0), vec2(1.0))).a;
}

float outlineMask(vec2 uv, float mask, float widthPx) {
    vec2 texel = 1.0 / max(uScreen.xy, vec2(1.0));
    float width = max(widthPx, 0.5);
    float outer = 0.0;
    float inner = mask;

    for (int i = 0; i < 16; i++) {
        float a = 6.2831853 * (float(i) / 16.0);
        vec2 dir = vec2(cos(a), sin(a));
        outer = max(outer, sampleMask(uv + dir * texel * width));
        inner = min(inner, sampleMask(uv + dir * texel * (width + 1.25)));
    }

    float outsideLine = outer * (1.0 - smoothstep(0.02, 0.18, mask));
    float edgeLine = smoothstep(0.08, 0.35, outer - inner) * (1.0 - smoothstep(0.2, 0.98, mask));
    return clamp(max(outsideLine, edgeLine), 0.0, 1.0);
}

float glowMask(vec2 uv, float mask, float widthPx) {
    vec2 texel = 1.0 / max(uScreen.xy, vec2(1.0));
    float radius = max(widthPx * 6.5, 8.0);
    float glow = 0.0;
    float weightSum = 0.0;

    for (int ring = 1; ring <= 7; ring++) {
        float r = radius * (float(ring) / 7.0);
        float weight = exp(-float(ring - 1) * 0.36);
        for (int i = 0; i < 20; i++) {
            float a = 6.2831853 * ((float(i) + float(ring) * 0.37) / 20.0);
            vec2 dir = vec2(cos(a), sin(a));
            glow += sampleMask(uv + dir * texel * r) * weight;
            weightSum += weight;
        }
    }

    glow = glow / max(weightSum, 0.001);
    glow *= 1.0 - smoothstep(0.02, 0.42, mask);
    return clamp(pow(glow, 0.72), 0.0, 1.0);
}

vec4 over(vec4 top, vec4 bottom) {
    float alpha = top.a + bottom.a * (1.0 - top.a);
    if (alpha <= 0.001) {
        return vec4(0.0);
    }
    vec3 color = (top.rgb * top.a + bottom.rgb * bottom.a * (1.0 - top.a)) / alpha;
    return vec4(color, alpha);
}

void main() {
    vec4 pattern = texture(Sampler0, vUV);
    float mask = pattern.a;
    float fillAlpha = uParams.x;
    float outlineWidth = uParams.z;
    float glowStrength = uParams.w;

    vec4 edge = vec4(0.0);
    if (uParams.y > 0.5 && mask < 0.98 && texture(Sampler1, vUV).r > 0.0) {
        float line = outlineMask(vUV, mask, outlineWidth) * 0.88;
        float glow = mask < 0.42 ? clamp(glowMask(vUV, mask, outlineWidth) * glowStrength * 1.65, 0.0, 1.0) : 0.0;
        edge = vec4(uColor.rgb, max(glow, line));
    }

    vec4 fill = mask > 0.001 ? vec4(pattern.rgb / mask, mask * fillAlpha) : vec4(0.0);
    vec4 color = over(fill, edge);
    if (color.a <= 0.001) {
        discard;
    }
    fragColor = color;
}
