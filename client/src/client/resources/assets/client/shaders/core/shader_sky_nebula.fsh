#version 150

#moj_import <client:sky_stars.glsl>

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(443.8975, 397.2973));
    p += dot(p, p + 19.19);
    return fract(p.x * p.y);
}

float smoothNoise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5, freq = 1.0;
    for (int k = 0; k < 5; k++) {
        v += a * smoothNoise2D(p * freq);
        freq *= 2.1;
        a *= 0.48;
    }
    return v;
}

vec2 warp(vec2 p, float t) {
    vec2 q = vec2(fbm(p + vec2(0.0, 0.0) + t * 0.12),
                  fbm(p + vec2(5.2, 1.3) + t * 0.09));
    vec2 r = vec2(fbm(p + 4.0 * q + vec2(1.7, 9.2) + t * 0.06),
                  fbm(p + 4.0 * q + vec2(8.3, 2.8) + t * 0.07));
    return p + 1.8 * r;
}

vec3 calcRayDir(vec2 sp, float aspect, float tanV) {
    vec3 ray = normalize(vec3(sp.x * tanV * aspect, sp.y * tanV, -1.0));
    float phi = data[6].x;
    float pitch = data[6].y;
    float cp = cos(pitch);
    float spp = sin(pitch);
    float cf = cos(phi);
    float sf = sin(phi);
    vec3 right = vec3(-cf, 0.0, sf);
    vec3 up = vec3(sf * spp, cp, cf * spp);
    vec3 back = vec3(-sf * cp, spp, -cf * cp);
    return mat3(right, up, back) * ray;
}

void main() {
    vec2 uResolution = data[0].xy;
    float time = data[0].z;
    float alpha = data[0].w;
    float intensity = data[4].w;
    float speed = data[4].y;
    float fov = data[6].z;
    vec3 nebColor1 = data[1].rgb;
    vec3 nebColor2 = data[2].rgb;
    float scale = clamp(data[4].z, 0.4, 3.0);

    vec3 dir = normalize(calcRayDir(gl_FragCoord.xy / uResolution.xy * 2.0 - 1.0, uResolution.x / uResolution.y, tan(radians(fov) * 0.5)));
    float anim = time * speed;

    float up = abs(dir.y);

    vec3 drift = vec3(0.0, anim * 0.025, anim * 0.04);

    vec2 p = dir.xz * scale + drift.xz * 0.9;
    p.y += dir.y * 0.2;

    float t = anim * 0.045;
    vec2 wp = warp(p, t);

    float n1 = fbm(wp * 0.9 + vec2(0.0, 0.0));
    float n2 = fbm(wp * 1.5 + vec2(2.7, 4.3));
    float n3 = fbm(wp * 0.5 + vec2(-1.8, 3.1));
    float n4 = fbm(wp * 2.2 + vec2(-3.0, 1.2));

    float juice = (n1 * 0.4 + n2 * 0.25 + n3 * 0.20 + n4 * 0.15);
    juice = smoothstep(0.15, 0.85, juice);

    float heightMask = 0.7 + 0.3 * smoothstep(0.0, 0.6, up);
    float flicker = 0.8 + 0.2 * sin(anim * 0.5 + dir.x * 14.0 + dir.z * 10.0);
    flicker *= 0.9 + 0.1 * sin(anim * 0.9 + dir.y * 18.0);
    juice = juice * heightMask * flicker;

    float mix1 = 0.5 + 0.5 * sin(anim * 0.06 + p.x * 1.2 + p.y * 0.8 + juice * 1.5);
    float mix2 = 0.5 + 0.5 * cos(anim * 0.08 + p.x * 0.9 - p.y * 1.1 + juice * 2.0);
    vec3 color1 = mix(nebColor1, nebColor2, mix1);
    vec3 color2 = mix(nebColor2, vec3(1.0, 0.9, 0.8), 0.3);
    vec3 color = mix(color1, color2, mix2);

    float hot = exp(-abs(juice - 0.4) * 6.0) * 0.6;
    color += vec3(1.0, 0.95, 0.7) * hot;

    float bloom = exp(-juice * 3.0) * 0.4;
    color += vec3(0.9, 0.8, 1.0) * bloom * 0.5;

    float finalIntensity = juice * 1.3 + hot * 0.3;
    vec3 finalColor = clamp(color * finalIntensity * intensity, 0.0, 1.0);

    vec3 base = vec3(0.004, 0.005, 0.014) + nebColor2 * 0.03 + skyStars(dir, 0.8, time) * 0.7;
    float cover = clamp(finalIntensity * 1.5, 0.0, 1.0);
    fragColor = vec4(mix(base, finalColor, cover), alpha);
}
