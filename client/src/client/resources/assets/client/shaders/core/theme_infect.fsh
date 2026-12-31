#version 150

layout(std140) uniform InfectData {
    vec4 Screen;
    vec4 Origin;
    vec4 Accent;
    vec4 Live;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float value = 0.0;
    float amplitude = 0.5;
    for (int i = 0; i < 5; i++) {
        value += amplitude * noise(p);
        p = p * 2.03 + vec2(17.3, 9.1);
        amplitude *= 0.5;
    }
    return value;
}

vec3 sampleSplit(sampler2D tex, vec2 p, vec2 shift, vec2 screenSize) {
    return vec3(texture(tex, (p + shift) / screenSize).r,
                texture(tex, p / screenSize).g,
                texture(tex, (p - shift) / screenSize).b);
}

void main() {
    vec2 screenSize = max(Screen.xy, vec2(1.0));
    float progress = Screen.z;
    float time = Screen.w;
    float gs = max(Origin.w, 1.0);
    float themed = Accent.w;
    vec2 p = gl_FragCoord.xy;

    vec2 delta = p - Origin.xy;
    float dist = length(delta);
    vec2 dir = dist > 0.001 ? delta / dist : vec2(1.0, 0.0);
    vec2 tangent = vec2(-dir.y, dir.x);

    float eased = 0.5 - 0.5 * cos(3.14159265 * progress);
    eased = mix(eased, 1.0 - pow(1.0 - progress, 1.6), 0.35);
    float reach = Origin.z * 2.8 * eased;

    vec2 warped = dir * 1.6 + vec2(fbm(dir * 2.4 + time * 0.12), fbm(dir * 2.4 - time * 0.1)) * 0.9;
    float lobes = fbm(warped + vec2(3.1, 7.7));
    float tendrils = fbm(dir * 7.0 + p / (120.0 * gs) + vec2(-time * 0.35, time * 0.25));
    float fringe = noise(p / (9.0 * gs) + dir * 3.0 + time * 0.8) - 0.5;
    float front = dist - (reach * (0.42 + 0.95 * lobes) + reach * 0.2 * (tendrils - 0.5)) + fringe * 5.0 * gs * eased;

    float band = 46.0 * gs;
    float bandArg = front / band;
    float bend = exp(-(bandArg * bandArg));
    float wobble = noise(p / (22.0 * gs) + vec2(time * 1.4)) - 0.5;
    vec2 warp = (dir * 13.0 * gs + tangent * wobble * 9.0 * gs) * bend;
    vec2 split = dir * bend * 1.6 * gs;

    vec3 oldColor = sampleSplit(Sampler0, p - warp, split, screenSize);
    vec3 newColor = sampleSplit(Sampler1, p + warp * 0.55, split, screenSize);
    vec3 color = mix(newColor, oldColor, smoothstep(-1.2 * gs, 1.2 * gs, front));

    float fade = (1.0 - smoothstep(0.86, 1.0, progress)) * smoothstep(0.0, 0.06, progress);
    float rimArg = front / (2.0 * gs);
    float rim = exp(-(rimArg * rimArg)) * fade;
    float halo = exp(-abs(front) / (20.0 * gs)) * fade;
    float ahead = front > 0.0 ? exp(-front / (26.0 * gs)) * fade : 0.0;
    float behind = front < 0.0 ? exp(front / (34.0 * gs)) * fade : 0.0;

    if (themed > 0.5) {
        float veinLine = smoothstep(0.06, 0.0, abs(fbm(p / (32.0 * gs) + vec2(time * 0.25)) - 0.5));
        float veins = front < 0.0 ? veinLine * exp(front / (80.0 * gs)) * fade : 0.0;
        color = mix(color, Accent.rgb, halo * 0.38);
        color += Accent.rgb * veins * 0.28;
        color = mix(color, mix(Accent.rgb, vec3(1.0), 0.4), rim * 0.9);
    } else {
        color *= 1.0 - ahead * 0.32;
        color += behind * 0.07;
    }

    if (Live.z > Live.x) {
        vec2 lo = Live.xy - 6.0 * gs;
        vec2 hi = Live.zw + 6.0 * gs;
        vec2 inside = smoothstep(lo, Live.xy, p) * (1.0 - smoothstep(Live.zw, hi, p));
        color = mix(color, texture(Sampler1, p / screenSize).rgb, inside.x * inside.y);
    }

    fragColor = vec4(color, 1.0);
}
