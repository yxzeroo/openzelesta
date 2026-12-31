#version 150

layout(std140) uniform FogDomeData {
    vec4 view;
    vec4 params;
    vec4 color;
    vec4 extra;
};

out vec4 fragColor;

void main() {
    vec2 res = max(view.xy, vec2(1.0));
    vec2 uv = gl_FragCoord.xy / res * 2.0 - 1.0;
    float cy = cos(view.z);
    float sy = sin(view.z);
    float cp = cos(view.w);
    float sp = sin(view.w);
    vec3 forward = vec3(sy * cp, -sp, cy * cp);
    vec3 right = vec3(-cy, 0.0, sy);
    vec3 up = vec3(sy * sp, cp, cy * sp);
    float lens = tan(radians(clamp(params.x, 1.0, 170.0)) * 0.5);
    vec3 rd = normalize(forward + right * uv.x * lens * res.x / res.y + up * uv.y * lens);

    vec3 tint = color.rgb;
    float alpha = mix(1.0, params.y, smoothstep(-0.02, 0.65, rd.y));
    fragColor = vec4(tint, alpha);
}
