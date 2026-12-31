#version 150

#moj_import <client:sky_stars.glsl>

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float valueNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash13(i), hash13(i + vec3(1.0, 0.0, 0.0)), u.x),
                   mix(hash13(i + vec3(0.0, 1.0, 0.0)), hash13(i + vec3(1.0, 1.0, 0.0)), u.x), u.y),
               mix(mix(hash13(i + vec3(0.0, 0.0, 1.0)), hash13(i + vec3(1.0, 0.0, 1.0)), u.x),
                   mix(hash13(i + vec3(0.0, 1.0, 1.0)), hash13(i + vec3(1.0, 1.0, 1.0)), u.x), u.y), u.z);
}

float fbm3(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; ++i) {
        v += a * valueNoise3(p);
        p = p * 2.05 + vec3(13.1, 7.4, 2.9);
        a *= 0.5;
    }
    return v;
}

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
    float visibility = clamp(data[4].w, 0.1, 1.0);
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    vec3 sky = vec3(0.003, 0.005, 0.011);
    vec3 bandAxis = normalize(vec3(0.62, 0.42, -0.66));
    float bandDist = abs(dot(d, bandAxis));
    float warp = (valueNoise3(d * 7.0 * scale + vec3(2.7)) - 0.5) * 0.09;
    float bandArg = (bandDist + warp) * 5.2;
    float band = exp(-(bandArg * bandArg));
    float wisps = fbm3(d * 15.0 * scale + vec3(21.7, 0.0, time * 0.01));
    float rift = smoothstep(0.36, 0.68, fbm3(d * 27.0 * scale + vec3(5.3)));
    float dust = band * (0.25 + 0.75 * wisps) * (1.0 - 0.8 * rift);
    vec3 dustColor = mix(vec3(0.6, 0.66, 0.78), mix(c1, c2, wisps), 0.4);
    sky += dustColor * dust * 0.5 * visibility;
    sky += c1 * band * band * 0.12 * visibility;
    float density = 0.3 + 1.2 * data[5].x + band * 0.8;
    sky += skyStars(d, density, data[0].z) * (0.25 + data[5].x);
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
