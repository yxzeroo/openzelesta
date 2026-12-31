#version 330

#moj_import <minecraft:globals.glsl>

in vec4 FragColor;
out vec4 OutColor;

const vec3 TINT_COLOR = vec3(0.4, 0.2, 1.0);
const float FADE = 2.5;

float field(vec3 p, float time) {
    float strength = 7.0 + 0.03 * log(1.0e-6 + fract(sin(time) * 4373.11));
    float accum = 0.0, prev = 0.0, tw = 0.0;
    for (int i = 0; i < 6; ++i) {
        float mag = dot(p, p);
        p = abs(p) / mag + vec3(-0.5, -0.8 + 0.1 * sin(time * 0.7 + 2.0), -1.1 + 0.3 * cos(time * 0.3));
        float w = exp(-float(i) / 7.0);
        accum += w * exp(-strength * pow(abs(mag - prev), 2.3));
        tw += w; prev = mag;
    }
    return max(0.0, 5.0 * accum / tw - 0.7);
}

void main() {
    float time = mod(GameTime * 24000.0 / 20.0, 100.0);
    vec2 uv2 = gl_FragCoord.xy / ScreenSize;
    vec2 uv = uv2 * 2.0 - 1.0;

    float time2 = time;
    float speed = -0.004 * cos(time2 * 0.02 + 3.1415926 / 4.0);
    float formuparam = 0.5;

    float a_xz = 0.9;
    float a_yz = -0.6;
    float a_xy = 0.9 + time * 0.04;

    mat2 rot_xz = mat2(cos(a_xz), sin(a_xz), -sin(a_xz), cos(a_xz));
    mat2 rot_yz = mat2(cos(a_yz), sin(a_yz), -sin(a_yz), cos(a_yz));
    mat2 rot_xy = mat2(cos(a_xy), sin(a_xy), -sin(a_xy), cos(a_xy));

    vec3 dir = vec3(uv * 0.900, 1.0);
    vec3 from = vec3(0.0);
    vec3 forward = vec3(0.0, 0.0, 1.0);
    from.x += 0.18 * 6.0 * cos(0.3 * time) + 0.01 * time;
    from.y += 0.18 * 6.0 * sin(0.2 * time) + 0.01 * time;
    dir.x -= 0.4 * (0.18 * 7.0 * cos(0.3 * time) + 0.01 * time);
    dir.y += 0.2 * (0.18 * 7.0 * sin(0.2 * time) + 0.01 * time);
    from.z += 0.009 * time;

    dir.xy *= rot_xy; forward.xy *= rot_xy;
    dir.xz *= rot_xz; forward.xz *= rot_xz;
    dir.yz *= rot_yz; forward.yz *= rot_yz;
    from.xy *= -rot_xy; from.xz *= rot_xz; from.yz *= rot_yz;

    float zooom = (time2 - 3311.0) * speed;
    from += forward * zooom;
    float sampleShift = mod(zooom, 0.290);
    float zoffset = -sampleShift;
    sampleShift /= 0.290;

    float s = 0.24, s3 = 0.24 + 0.290 / 2.0;
    vec3 v = vec3(0.0);
    float t3 = 0.0;
    vec3 backCol2 = vec3(0.0);
    for (int r = 0; r < 8; r++) {
        vec3 p2 = from + (s + zoffset) * dir;
        vec3 p3 = from + (s3 + zoffset) * dir;
        p2 = abs(vec3(0.95) - mod(p2, vec3(0.95 * 2.0)));
        p3 = abs(vec3(0.95) - mod(p3, vec3(0.95 * 2.0)));
        t3 = field(p3, time);
        float pa = 0.0, a = 0.0;
        for (int i = 0; i < 10; i++) {
            p2 = abs(p2) / dot(p2, p2) - formuparam;
            float D = abs(length(p2) - pa);
            a += i > 7 ? min(12.0, D) : D;
            pa = length(p2);
        }
        a *= a * a;
        float s1 = s + zoffset;
        float fade = pow(0.66, max(0.0, float(r) - sampleShift));
        v += fade;
        if (r == 0) fade *= (1.0 - sampleShift);
        if (r == 7) fade *= sampleShift;
        v += vec3(s1, s1 * s1, s1 * s1 * s1 * s1) * a * 0.003 * fade;
        backCol2 += mix(0.0, 1.0, fade) * vec3(1.8 * t3 * t3 * t3, 1.4 * t3 * t3, t3) * fade;
        s += 0.290; s3 += 0.290;
    }
    v = mix(vec3(length(v)), v, 0.800);

    vec3 forCol2 = v * 0.01;
    backCol2 *= 0.31;
    backCol2.b *= 1.8;
    backCol2.r *= 0.05;
    backCol2.b = 0.5 * mix(backCol2.g, backCol2.b, 0.8);
    backCol2.g = 0.0;

    vec3 galaxy = forCol2 + backCol2;
    vec3 result = galaxy * TINT_COLOR * 2.0;

    OutColor = vec4(result, FADE * 0.4 * FragColor.a);
}
