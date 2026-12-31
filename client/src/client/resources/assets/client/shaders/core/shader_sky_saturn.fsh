#version 150

#moj_import <client:sky_stars.glsl>

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

vec3 cameraRay(vec2 uv) {
    float yaw = data[6].x;
    float pitch = data[6].y;
    float cy = cos(yaw);
    float sy = sin(yaw);
    float cp = cos(pitch);
    float sp = sin(pitch);
    vec3 forward = vec3(sy * cp, -sp, cy * cp);
    vec3 right = vec3(-cy, 0.0, sy);
    vec3 up = vec3(sy * sp, cp, cy * sp);
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float lens = tan(radians(clamp(data[6].z, 1.0, 170.0)) * 0.5);
    return normalize(forward + right * uv.x * lens * safeRes.x / safeRes.y + up * uv.y * lens);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y;
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    float scale = clamp(data[4].z, 0.4, 3.0);
    float inten = clamp(data[4].w, 0.1, 1.0);
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    vec3 sky = vec3(0.003, 0.005, 0.013) + c2 * 0.04;
    sky += skyStars(d, 0.3 + data[5].x, data[0].z) * data[5].x * 0.7;
    vec3 planetDir = normalize(vec3(0.42, 0.5, -0.55));
    float cosA = dot(d, planetDir);
    if (cosA > 0.0) {
        vec3 tangent = normalize(cross(vec3(0.0, 1.0, 0.0), planetDir));
        vec3 bitangent = cross(planetDir, tangent);
        vec2 q = vec2(dot(d, tangent), dot(d, bitangent)) / cosA;
        float planetR = 0.08 + 0.07 * scale;
        float pd = length(q);
        float aa = fwidth(pd) + 1e-4;
        sky += c1 * exp(-max(pd - planetR, 0.0) / planetR * 3.0) * 0.22 * inten;
        float tilt = -0.35;
        mat2 tiltRot = mat2(cos(tilt), sin(tilt), -sin(tilt), cos(tilt));
        vec2 rq = tiltRot * q;
        float ringRadius = length(vec2(rq.x, rq.y / 0.28)) / planetR;
        float ringT = (ringRadius - 1.35) / (2.4 - 1.35);
        float ringMask = 0.0;
        if (ringT > 0.0 && ringT < 1.0) {
            float gaps = 0.6 + 0.4 * sin(ringT * 46.0) * sin(ringT * 17.0 + 1.3);
            gaps *= 1.0 - 0.9 * (1.0 - smoothstep(0.0, 0.025, abs(ringT - 0.62)));
            ringMask = smoothstep(0.0, 0.05, ringT) * smoothstep(1.0, 0.95, ringT) * gaps * 0.85;
        }
        vec3 ringColor = mix(c1, vec3(1.0, 0.9, 0.7), 0.45) * (0.5 + 0.5 * inten);
        bool front = rq.y < 0.0;
        if (!front) sky = mix(sky, ringColor, ringMask);
        float body = 1.0 - smoothstep(planetR - aa, planetR + aa, pd);
        if (body > 0.0) {
            vec2 n2 = q / max(pd, planetR);
            vec3 n = vec3(n2, sqrt(max(0.0, 1.0 - dot(n2, n2))));
            float light = max(dot(n, normalize(vec3(-0.5, 0.45, 0.75))), 0.0);
            vec2 bq = tiltRot * n2;
            float bands = 0.5 + 0.5 * sin(bq.y * 14.0 + sin(bq.x * 3.0 + time * 0.05) * 0.4);
            vec3 surface = mix(c2 * 0.8 + 0.15, c1 * 0.9 + 0.2, bands);
            surface *= (0.06 + 1.1 * light) * (0.5 + 0.5 * inten);
            float ringShadow = smoothstep(0.03, 0.0, abs(bq.y + 0.05)) * 0.5;
            surface *= 1.0 - ringShadow;
            sky = mix(sky, surface, body);
        }
        if (front) sky = mix(sky, ringColor, ringMask);
    }
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
