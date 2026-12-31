#version 150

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
    vec3 d = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    float visibility = 1.0;
    vec3 sunDir = normalize(vec3(0.35, 0.55, -0.62));
    float cosA = dot(d, sunDir);
    float horizonGrad = smoothstep(0.0, 0.6, abs(d.y));
    vec3 sky = mix(vec3(0.05, 0.07, 0.13), vec3(0.14, 0.22, 0.4), horizonGrad);
    sky += c2 * 0.06 * visibility;
    float dist = acos(clamp(cosA, -1.0, 1.0));
    float disc = 1.0 - smoothstep(0.05 - fwidth(dist), 0.05 + fwidth(dist), dist);
    float corona = exp(-max(dist - 0.05, 0.0) * 7.0);
    float halo = exp(-max(dist - 0.05, 0.0) * 2.1) * 0.35;
    float rays = 0.0;
    if (dist > 0.05 && dist < 0.9) {
        vec3 sunRight = normalize(cross(vec3(0.0, 1.0, 0.0), sunDir));
        vec3 sunUp = cross(sunDir, sunRight);
        float ang = atan(dot(d, sunUp), dot(d, sunRight));
        rays = pow(max(0.0, sin(ang * 12.0 + time * 0.25) * 0.5 + 0.5), 3.0)
             * exp(-max(dist - 0.05, 0.0) * 5.0) * 0.4;
    }
    vec3 sunColor = mix(vec3(1.0, 0.93, 0.72), c1, 0.25);
    sky += sunColor * (disc * 3.2 + (corona * 0.9 + halo + rays) * (0.3 + 0.7 * clamp(data[4].w, 0.1, 1.0))) * visibility;
    float clouds = valueNoise3(d * 5.0 + vec3(time * 0.02, 0.0, 0.0));
    sky *= 1.0 - 0.25 * clouds * (1.0 - disc);
    fragColor = vec4(vec3(1.0) - exp(-max(sky, vec3(0.0))), alpha);
}
