#version 150

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float hash(float p) {
    return fract(sin(p * 91.3458) * 47453.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(vec2 p) {
    float value = 0.0;
    float amplitude = 0.55;
    for (int i = 0; i < 5; i++) {
        value += noise(p) * amplitude;
        p = mat2(1.62, 1.10, -1.10, 1.62) * p + vec2(18.7, 7.3);
        amplitude *= 0.52;
    }
    return value;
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

vec3 overcastSky(vec3 worldDirection, float time, vec3 c1, vec3 c2) {
    float skyHeight = abs(worldDirection.y);
    vec2 cloudUv = worldDirection.xz / max(0.28 + skyHeight, 0.24);
    cloudUv += vec2(time * 0.012, time * -0.009);
    float broadClouds = fbm(cloudUv * 1.55);
    float tornClouds = fbm(cloudUv * 4.15 + broadClouds * 1.70);
    float stormVeins = fbm(cloudUv * vec2(9.0, 2.1) + vec2(time * -0.04, time * 0.01));
    float cloudMass = smoothstep(0.24, 0.88, broadClouds * 0.78 + tornClouds * 0.50);
    float underside = 1.0 - smoothstep(0.48, 0.96, skyHeight);
    float horizonMist = 1.0 - smoothstep(0.02, 0.52, skyHeight);
    vec3 horizon = vec3(0.28, 0.31, 0.33);
    vec3 zenith = vec3(0.055, 0.065, 0.085);
    vec3 base = mix(horizon, zenith, smoothstep(0.0, 1.0, skyHeight));
    vec3 cloudLight = mix(vec3(0.35, 0.37, 0.39), c2 * 0.5 + 0.2, 0.3);
    vec3 cloudDark = mix(vec3(0.035, 0.040, 0.055), c1 * 0.2, 0.3);
    vec3 clouds = mix(cloudLight, cloudDark, cloudMass * (0.60 + underside * 0.48));
    float streakShadow = fbm(cloudUv * vec2(0.65, 2.4) + vec2(0.0, time * 0.035));
    vec3 sky = mix(base, clouds, 0.58 + cloudMass * 0.34);
    sky *= 0.58 + streakShadow * 0.13 - stormVeins * underside * 0.13;
    sky = mix(sky, vec3(0.30, 0.33, 0.35), horizonMist * 0.24);
    return sky;
}

float rainLayer(vec2 uv, float columns, float speed, float slant, float width, float length, float seed, float time) {
    vec2 rainUv = uv;
    rainUv.x += rainUv.y * slant;
    rainUv.x += sin(time * 0.95 + rainUv.y * 6.0 + seed) * 0.008;
    rainUv.y -= time * speed;
    vec2 grid = vec2(columns, columns * 0.33);
    vec2 cell = floor(rainUv * grid);
    vec2 local = fract(rainUv * grid);
    float random = hash(cell + seed);
    float x = abs(local.x - random);
    float streak = 1.0 - smoothstep(width, width * 2.6, x);
    float body = smoothstep(0.0, length, local.y) * (1.0 - smoothstep(length, 1.0, local.y));
    float head = exp(-local.y * 9.0) * 0.55;
    return streak * (body + head) * step(0.28, random);
}

float rainMist(vec2 uv, float time) {
    float fine = fbm(vec2(uv.x * 24.0 + time * 0.4, uv.y * 5.0 - time * 1.2));
    return smoothstep(0.48, 1.0, fine) * (1.0 - smoothstep(0.70, 1.05, uv.y));
}

float lightningPulse(float time) {
    float stormTime = time * 3.20;
    float cell = floor(stormTime);
    float local = fract(stormTime);
    float strike = step(0.58, hash(cell));
    float firstFlash = exp(-local * 28.0);
    float secondFlash = exp(-abs(local - 0.16) * 36.0) * 0.55;
    float afterGlow = exp(-abs(local - 0.32) * 18.0) * 0.22;
    return strike * clamp(firstFlash + secondFlash + afterGlow, 0.0, 1.0);
}

float lightningBolt(vec3 worldDirection, float pulse, float time) {
    if (pulse <= 0.001) return 0.0;
    float stormCell = floor(time * 3.20);
    float anchor = mix(-0.62, 0.62, hash(stormCell + 3.1));
    vec2 uv = vec2(worldDirection.x - anchor, abs(worldDirection.y) - 0.18);
    uv.x += sin(uv.y * 28.0 + hash(stormCell + 9.2) * 6.2831) * 0.022;
    uv.x += sin(uv.y * 57.0 + time * 0.85) * 0.010;
    float mainBolt = (1.0 - smoothstep(0.006, 0.030, abs(uv.x))) * smoothstep(0.02, 0.22, uv.y) * (1.0 - smoothstep(0.76, 1.02, uv.y));
    float branchA = (1.0 - smoothstep(0.004, 0.022, abs(uv.x - uv.y * 0.34 + 0.13))) * smoothstep(0.20, 0.36, uv.y) * (1.0 - smoothstep(0.36, 0.56, uv.y));
    float branchB = (1.0 - smoothstep(0.004, 0.020, abs(uv.x + uv.y * 0.27 - 0.16))) * smoothstep(0.34, 0.48, uv.y) * (1.0 - smoothstep(0.48, 0.68, uv.y));
    return clamp((mainBolt + branchA * 0.55 + branchB * 0.42) * pulse, 0.0, 1.0);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y;
    float alpha = data[0].w;
    float intensity = clamp(data[4].w, 0.1, 2.0);
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    vec3 c2 = clamp(data[2].rgb, vec3(0.0), vec3(1.0));
    vec2 texCoord = gl_FragCoord.xy / safeRes;
    vec2 ndc = texCoord * 2.0 - 1.0;
    float aspect = safeRes.x / safeRes.y;
    vec3 skyDirection = cameraRay(ndc);
    vec3 color = overcastSky(skyDirection, time, c1, c2);
    vec2 rainUv = vec2(texCoord.x * aspect, 1.0 - texCoord.y);
    float farRain = rainLayer(rainUv * vec2(1.0, 1.35), 42.0, 2.7, -0.34, 0.010, 0.72, 2.0, time);
    float midRain = rainLayer(rainUv * vec2(1.0, 1.18) + 19.3, 62.0, 3.8, -0.42, 0.007, 0.64, 7.0, time);
    float nearRain = rainLayer(rainUv * vec2(1.0, 1.04) + 41.8, 86.0, 5.1, -0.50, 0.006, 0.58, 13.0, time);
    float rain = farRain * 0.42 + midRain * 0.58 + nearRain * 0.74;
    float rainFade = 0.56 + (1.0 - smoothstep(0.12, 0.92, texCoord.y)) * 0.44;
    vec3 rainColor = vec3(0.50, 0.56, 0.61);
    color = mix(color, rainColor, clamp(rain * 0.62 * rainFade, 0.0, 0.36));
    color = mix(color, vec3(0.23, 0.26, 0.28), rainMist(rainUv, time) * 0.10);
    float pulse = lightningPulse(time) * intensity;
    float bolt = lightningBolt(skyDirection, pulse, time);
    float cloudFlash = pulse * smoothstep(0.02, 0.82, abs(skyDirection.y)) * (0.35 + fbm(skyDirection.xz * 9.0) * 0.45);
    vec3 lightningColor = vec3(0.76, 0.84, 0.92);
    color += lightningColor * cloudFlash * 0.42;
    color = mix(color, lightningColor, clamp(bolt, 0.0, 0.86));
    float vignette = 1.0 - smoothstep(0.25, 1.35, length(ndc * vec2(0.72, 1.0)));
    color *= mix(0.52, 0.92, vignette);
    color = mix(vec3(dot(color, vec3(0.299, 0.587, 0.114))), color, 0.58);
    fragColor = vec4(color, alpha);
}
