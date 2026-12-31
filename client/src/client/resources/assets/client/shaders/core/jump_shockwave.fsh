#version 150

layout(std140) uniform RippleData {
    mat4 InvView;
    mat4 InvProj;
    vec4 Screen;
    vec4 Look;
    vec4 Tint;
    vec4 Extra;
    vec4 Ripples[32];
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

out vec4 fragColor;

const int MAX_WAVES = 16;
const float REFRACTION = 0.04;

void main() {
    vec2 uv = gl_FragCoord.xy / Screen.xy;
    vec2 ndc = uv * 2.0 - 1.0;

    vec4 farView = InvProj * vec4(ndc, 1.0, 1.0);
    vec3 rayDir = normalize(mat3(InvView) * (farView.xyz / farView.w));

    float depth = textureLod(Sampler1, uv, 0.0).r;
    vec4 sceneView = InvProj * vec4(ndc, depth * 2.0 - 1.0, 1.0);
    float sceneDist = depth < 1.0 ? length(sceneView.xyz / sceneView.w) : 1.0e9;

    int count = int(Screen.z);
    vec2 distortion = vec2(0.0);
    float glow = 0.0;
    for (int i = 0; i < count && i < MAX_WAVES; i++) {
        vec4 shape = Ripples[2 * i];
        vec4 motion = Ripples[2 * i + 1];
        float t = abs(rayDir.y) > 1.0e-4 ? shape.y / rayDir.y : -1.0;
        float d = length(rayDir.xz * t - shape.xz);
        vec2 grad = vec2(dFdx(d), dFdy(d));

        float thickness = motion.x;
        float ringDist = abs(d - shape.w);
        if (t <= 0.0 || thickness <= 1.0e-4 || ringDist >= thickness
                || t > sceneDist + max(0.05, sceneDist * 0.005)) {
            continue;
        }

        float band = 1.0 - ringDist / thickness;
        float bandSq = band * band;
        float gradLength = length(grad);
        if (gradLength > 1.0e-6) {
            distortion += grad / gradLength * (REFRACTION * bandSq * motion.y) * sign(d - shape.w);
        }
        glow += bandSq * bandSq * motion.z;
    }

    if (glow <= 0.0 && dot(distortion, distortion) <= 0.0) {
        discard;
    }

    vec3 refracted = textureLod(Sampler0, clamp(uv + distortion, vec2(0.0), vec2(1.0)), 0.0).rgb;
    fragColor = vec4(refracted + Tint.rgb * glow, 1.0);
}
