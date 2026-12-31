#version 150

#define MAX_PANELS 64

layout(std140) uniform GlassPanels {
    vec4 uViewport; // Scaled GUI width, height, panel count, unused.
    vec4 uRects[MAX_PANELS];
    vec4 uCorners[MAX_PANELS]; // Top-left, top-right, bottom-right, bottom-left.
    vec4 uStyle[MAX_PANELS]; // Merge distance, opacity, unused, unused.
};

uniform sampler2D Sampler0;

in vec2 vUV;
out vec4 fragColor;

const vec3 SHADE = vec3(0.108, 0.111, 0.120);
const float TRANSMIT = 0.53;

float panelDistance(vec2 pixel, int index) {
    vec4 rect = uRects[index];
    vec2 halfSize = rect.zw * 0.5;
    vec2 p = pixel - (rect.xy + halfSize);
    vec4 radii = uCorners[index];
    float r = p.x > 0.0 ? (p.y > 0.0 ? radii.z : radii.y) : (p.y > 0.0 ? radii.w : radii.x);
    vec2 q = abs(p) - halfSize + r;
    return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float coverage(float distance, float pixelWidth) {
    return 1.0 - smoothstep(-pixelWidth, pixelWidth, distance);
}

void main() {
    vec2 pixel = vec2(vUV.x, 1.0 - vUV.y) * uViewport.xy;
    float pixelWidth = 0.5 * max(fwidth(pixel.x), fwidth(pixel.y));
    float distance = panelDistance(pixel, 0);
    float opacity = uStyle[0].y;
    float alpha = coverage(distance, pixelWidth) * opacity;

    int count = int(uViewport.z);
    for (int i = 1; i < count; ++i) {
        float nextDistance = panelDistance(pixel, i);
        float merge = uStyle[i].x;
        float weight = merge > 0.001 ? clamp(0.5 + 0.5 * (nextDistance - distance) / merge, 0.0, 1.0)
                                    : step(distance, nextDistance);
        float mergedDistance = mix(nextDistance, distance, weight) - merge * weight * (1.0 - weight);
        float nextOpacity = uStyle[i].y;
        // Blend coverage of the old and new panes during a transition. Selecting only
        // the nearest contour makes a fading pane hide the one underneath.
        alpha += coverage(nextDistance, pixelWidth) * nextOpacity;
        float nearest = min(distance, nextDistance);
        float bridgeOpacity = min(opacity, nextOpacity);
        alpha += (coverage(mergedDistance, pixelWidth) - coverage(nearest, pixelWidth)) * bridgeOpacity;
        distance = mergedDistance;
        opacity = mix(nextOpacity, opacity, weight);
    }

    alpha = clamp(alpha, 0.0, 1.0);
    if (alpha <= 0.0) discard;

    vec3 glass = texture(Sampler0, vUV).rgb * TRANSMIT + SHADE;
    fragColor = vec4(glass, alpha);
}
