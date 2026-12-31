#version 150

layout(std140) uniform ShockwaveData {
    vec4 ScreenSize;
    vec4 Waves[16];
};

uniform sampler2D Sampler0;

out vec4 fragColor;

void main() {
    vec2 screenSize = max(ScreenSize.xy, vec2(1.0));
    vec2 uv = gl_FragCoord.xy / screenSize;
    vec2 px = 1.0 / screenSize;

    vec2 totalOffset = vec2(0.0);
    vec2 chromaOffset = vec2(0.0);
    float totalRing = 0.0;
    int count = int(ScreenSize.z);

    for (int i = 0; i < count && i < 8; i++) {
        vec4 p1 = Waves[2 * i];
        vec4 p2 = Waves[2 * i + 1];
        vec2 origin = p1.xy;
        float radius = p1.z;
        float thickness = max(p1.w, 1.0);
        float strength = p2.x;

        vec2 delta = gl_FragCoord.xy - origin;
        float dist = length(delta);
        vec2 dir = dist > 0.001 ? delta / dist : vec2(0.0);

        float x = (dist - radius) / thickness;
        float ring = exp(-x * x);
        float shell = -x * ring * 1.6;
        totalOffset += dir * (ring * 0.6 + shell) * strength;
        chromaOffset += dir * ring * p2.y * 4.0;
        totalRing += ring;
    }

    vec2 base = uv + totalOffset * px;
    vec3 col;
    if (dot(chromaOffset, chromaOffset) > 0.0001) {
        col.r = texture(Sampler0, base + chromaOffset * px).r;
        col.g = texture(Sampler0, base).g;
        col.b = texture(Sampler0, base - chromaOffset * px).b;
    } else {
        col = texture(Sampler0, base).rgb;
    }
    col += totalRing * 0.08 * vec3(1.0, 0.96, 0.88);

    float flash = clamp(ScreenSize.w, 0.0, 1.0);
    col = mix(col, vec3(1.0, 0.97, 0.9), flash * 0.85);

    fragColor = vec4(col, 1.0);
}
