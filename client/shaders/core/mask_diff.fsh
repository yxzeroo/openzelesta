#version 150

in vec2 texCoord;

out vec4 fragColor;

uniform sampler2D BeforeSampler;
uniform sampler2D AfterSampler;
uniform sampler2D DepthBeforeSampler;
uniform sampler2D DepthAfterSampler;

layout(std140) uniform MaskData {
    vec4 params;
    vec4 tint;
};

void main() {
    float depthBefore = texture(DepthBeforeSampler, texCoord).r;
    float depthAfter = texture(DepthAfterSampler, texCoord).r;

    float depthDiff = depthBefore - depthAfter;

    bool isHand = depthDiff > 0.0001;

    if (!isHand) {
        vec4 before = texture(BeforeSampler, texCoord);
        vec4 after = texture(AfterSampler, texCoord);
        vec3 colorDiff = abs(after.rgb - before.rgb);
        float maxColorDiff = max(max(colorDiff.r, colorDiff.g), colorDiff.b);
        isHand = maxColorDiff > 0.01;
    }

    if (params.z > 0.5) {
        if (!isHand) {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
        vec3 beforeRgb = texture(BeforeSampler, texCoord).rgb;
        vec3 afterRgb = texture(AfterSampler, texCoord).rgb;
        vec3 diff = afterRgb - beforeRgb;
        float change = max(abs(diff.r), max(abs(diff.g), abs(diff.b)));
        if (params.w > 0.5) {
            vec3 axis = tint.rgb - beforeRgb;
            float span = dot(axis, axis);
            float alpha = span > 0.0025 ? dot(diff, axis) / span : 0.0;
            fragColor = vec4(vec3(clamp(max(alpha, change) * 1.5, 0.0, 1.0)), 1.0);
            return;
        }
        float bright = smoothstep(0.45, 0.9, max(beforeRgb.r, max(beforeRgb.g, beforeRgb.b)));
        vec3 source = clamp(beforeRgb + diff * 3.0, 0.0, 1.0);
        source /= max(max(source.r, max(source.g, source.b)), 0.001);
        vec3 pure = tint.rgb / max(max(tint.r, max(tint.g, tint.b)), 0.001);
        float cover = clamp(change * 1.5 * (1.0 + bright * 1.5), 0.0, 1.0);
        fragColor = vec4(mix(source, pure, bright * tint.a) * cover, 1.0);
        return;
    }

    float result = isHand ? 1.0 : 0.0;
    fragColor = vec4(result, result, result, 1.0);
}