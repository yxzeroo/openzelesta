

vec3 zelesta_linearToSrgb(vec3 c) {
    c = max(c, 0.0);
    return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(0.0031308, c));
}


vec3 zelesta_oklabToLinear(vec3 lab) {
    float l = lab.x + 0.3963377774 * lab.y + 0.2158037573 * lab.z;
    float m = lab.x - 0.1055613458 * lab.y - 0.0638541728 * lab.z;
    float s = lab.x - 0.0894841775 * lab.y - 1.2914855480 * lab.z;
    l = l * l * l;
    m = m * m * m;
    s = s * s * s;
    return vec3(
         4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s);
}


vec3 zelesta_toGamma(vec3 c) {
    return pow(max(c, 0.0), vec3(1.0 / 2.2));
}

float zelesta_noise(vec2 fragCoord) {
    return fract(sin(dot(fragCoord, vec2(12.9898, 78.233))) * 43758.5453);
}

float zelesta_hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}


float zelesta_valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(zelesta_hash(i), zelesta_hash(i + vec2(1.0, 0.0)), u.x),
               mix(zelesta_hash(i + vec2(0.0, 1.0)), zelesta_hash(i + vec2(1.0, 1.0)), u.x), u.y);
}





vec4 zelesta_paint(vec2 local, vec2 size, int type, int count, float lab[16], vec4 stops, vec2 direction, vec2 center, float radius) {
    float t = 0.0;
    if (type == 1) {
        float extent = abs(size.x * direction.x) + abs(size.y * direction.y);
        t = dot(local - size * 0.5, direction) / max(extent, 0.0001) + 0.5;
    } else if (type == 2) {
        t = length(local - center * size) / max(radius * length(size) * 0.5, 0.0001);
    } else if (type == 3) {
        vec2 c = local - center * size;
        t = fract((atan(c.y, c.x) - atan(direction.y, direction.x)) / 6.2831853);
    }
    t = clamp(t, 0.0, 1.0);

    vec3 color = vec3(lab[0], lab[1], lab[2]);
    float alpha = lab[3];
    for (int i = 1; i < count; i++) {
        int o = i * 4;
        float k = clamp((t - stops[i - 1]) / max(stops[i] - stops[i - 1], 0.0001), 0.0, 1.0);
        vec3 next = vec3(lab[o], lab[o + 1], lab[o + 2]);

        float a0 = alpha * (1.0 - k);
        float a1 = lab[o + 3] * k;
        float sum = a0 + a1;
        color = sum > 0.0001 ? (color * a0 + next * a1) / sum : mix(color, next, k);
        alpha = sum;
    }
    return vec4(zelesta_linearToSrgb(zelesta_oklabToLinear(color)), alpha);
}
