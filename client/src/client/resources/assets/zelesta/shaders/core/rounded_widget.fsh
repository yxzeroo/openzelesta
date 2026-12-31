#version 330

in vec2 localPosition;
flat in vec2 halfSize;
flat in float radius;
flat in vec4 fill;
flat in vec4 border;

out vec4 fragColor;

void main() {
    vec2 q = abs(localPosition) - halfSize + radius;
    float distance = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;

    // Both edges of the border come from the same signed distance in physical pixels.
    float outer = clamp(0.5 - distance, 0.0, 1.0);
    float inner = clamp(0.5 - distance - 1.0, 0.0, 1.0);
    float borderAlpha = border.a * (outer - inner);
    float fillAlpha = fill.a * (outer - borderAlpha);
    float alpha = borderAlpha + fillAlpha;
    if (alpha <= 0.0) discard;

    fragColor = vec4((fill.rgb * fillAlpha + border.rgb * borderAlpha) / alpha, alpha);
}
