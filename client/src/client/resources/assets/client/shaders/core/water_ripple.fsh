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

const float PI = 3.1415927;
const float TAU = 6.2831853;
const int MAX_SPLASHES = 16;
const int MARCH_STEPS = 56;
const int REFINE_STEPS = 6;
const int BLUR_TAPS = 10;
const int MAX_DROPLETS = 24;
const float GRAVITY = 11.0;
const float BASE_LIFT = 0.012;
const float BODY_LIFT = 0.45;
const vec3 SUN = vec3(0.30, 0.90, 0.35);
const vec3 SKY = vec3(0.62, 0.74, 0.88);

const int ANIM_RIPPLE = 0;
const int ANIM_SWELL = 1;
const int ANIM_PUDDLE = 2;
const int ANIM_SPLASH = 3;
const int ANIM_WAVE = 4;
const int ANIM_BURST = 5;

float sq(float x) {
    return x * x;
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec3 sceneAt(vec2 uv) {
    return textureLod(Sampler0, clamp(uv, vec2(0.001), vec2(0.999)), 0.0).rgb;
}

vec3 blurAt(vec2 uv, float radiusPx, float jitter) {
    if (radiusPx < 0.75) {
        return sceneAt(uv);
    }
    vec2 texel = 1.0 / Screen.xy;
    vec3 sum = sceneAt(uv);
    float total = 1.0;
    for (int i = 1; i <= BLUR_TAPS; i++) {
        float t = float(i) / float(BLUR_TAPS);
        float angle = float(i) * 2.399963 + jitter;
        float weight = 1.0 - 0.5 * t;
        sum += sceneAt(uv + vec2(cos(angle), sin(angle)) * (sqrt(t) * radiusPx) * texel) * weight;
        total += weight;
    }
    return sum / total;
}

float packet(float d, float front, float wl, float trainLength) {
    float behind = front - d;
    float lead = smoothstep(-0.35 * wl, 0.1 * wl, behind);
    float train = exp(-max(behind, 0.0) / (trainLength * wl));
    return lead * train * sin(behind * TAU / wl);
}

float spreadLoss(float d, float wl) {
    return inversesqrt(1.0 + d / wl);
}

void waveAt(float d, float age, float R, float A, int anim, out float h, out float reach) {
    if (anim == ANIM_RIPPLE) {
        float wl = 0.2 * R;
        float front = R * (1.0 - exp(-age * 1.8));
        h = A * (packet(d, front, wl, 2.2) + 0.6 * packet(d, front * 0.6, wl * 0.75, 1.5)) * spreadLoss(d, wl)
                + A * 0.8 * exp(-sq(d / (0.12 * R))) * cos(age * 15.0) * exp(-age * 5.0);
        reach = front + 0.1 * wl;
    } else if (anim == ANIM_SWELL) {
        float wl = 0.42 * R;
        float front = R * (1.0 - exp(-age * 1.15));
        float behind = front - d;
        float lead = smoothstep(-0.3 * wl, 0.05 * wl, behind);
        float train = exp(-max(behind, 0.0) / (1.6 * wl));
        float crestShape = 0.5 + 0.5 * cos(behind * TAU / wl);
        float crest = max(crestShape, 0.0);
        h = A * 1.3 * lead * train * (crest * crest * crest * 2.0 - 0.35) * spreadLoss(d, wl);
        reach = front + 0.15 * wl;
    } else if (anim == ANIM_PUDDLE) {
        float wl = 0.15 * R;
        float front = R * (1.0 - exp(-age * 3.0));
        float impact = sin(PI * clamp(age / 0.25, 0.0, 1.0));
        float rim = 0.16 * R * (1.0 - exp(-age * 12.0));
        float crown = A * 1.2 * impact * exp(-sq((d - rim) / (0.05 * R + 0.02)));
        h = crown + A * 0.7 * packet(d, front, wl, 1.8) * spreadLoss(d, wl)
                - A * 0.4 * impact * exp(-sq(d / (0.1 * R)));
        reach = max(front, rim) + 0.1 * wl;
    } else if (anim == ANIM_SPLASH) {
        float impact = sin(PI * clamp(age / 0.38, 0.0, 1.0));
        float rim = 0.24 * R * (1.0 - exp(-age * 7.0)) + 0.04 * R;
        float crown = A * 1.15 * impact * exp(-sq((d - rim) / (0.055 * R + 0.02)));
        float crater = -A * 0.55 * impact * exp(-sq(d / (0.16 * R)));
        float jetPhase = clamp((age - 0.24) / 0.65, 0.0, 1.0);
        float jet = A * 1.8 * sin(PI * jetPhase) * (1.0 - 0.3 * jetPhase) * exp(-sq(d / (0.045 * R + 0.03)));
        float wl = 0.13 * R;
        float front = R * (1.0 - exp(-max(age - 0.15, 0.0) * 1.6));
        h = crown + crater + jet + A * 0.85 * packet(d, front, wl, 2.6) * spreadLoss(d, wl);
        reach = max(front, rim + 0.08 * R);
    } else if (anim == ANIM_WAVE) {
        float front = R * (1.0 - exp(-age * 1.05));
        float w = 0.11 * R + 0.05;
        float grow = 1.0 - exp(-age * 5.0);
        float x = d - front;
        float face = x > 0.0 ? exp(-sq(x / (0.45 * w))) : exp(x / (1.7 * w));
        float trough = -0.4 * exp(-sq((x + 2.6 * w) / (0.9 * w)));
        float x2 = d - front * 0.55;
        float face2 = x2 > 0.0 ? exp(-sq(x2 / (0.45 * w))) : exp(x2 / (1.7 * w));
        h = A * 1.5 * grow * (face + trough) * inversesqrt(1.0 + d / (3.0 * w))
                + A * 0.6 * grow * face2 * inversesqrt(1.0 + d / (3.0 * w))
                + A * 0.9 * exp(-sq(d / (0.15 * R))) * sin(PI * clamp(age / 0.3, 0.0, 1.0));
        reach = front + 0.5 * w;
    } else {
        float dome = A * 1.35 * exp(-sq(d / (0.2 * R))) * sin(PI * clamp(age / 0.3, 0.0, 1.0));
        float wl = 0.09 * R;
        float front = R * (1.0 - exp(-age * 3.2));
        float shock = A * packet(d, front, wl, 1.1) * spreadLoss(d, wl);
        float wl2 = 0.16 * R;
        float front2 = R * (1.0 - exp(-max(age - 0.2, 0.0) * 1.4));
        h = dome + shock + A * 0.6 * packet(d, front2, wl2, 2.4) * spreadLoss(d, wl2);
        reach = front + 0.1 * wl;
    }
}

vec4 surfaceAt(vec2 xz, int count) {
    float weight = 0.0;
    float baseY = 0.0;
    float lift = 0.0;
    for (int i = 0; i < count && i < MAX_SPLASHES; i++) {
        vec4 shape = Ripples[2 * i];
        vec4 motion = Ripples[2 * i + 1];
        float d = length(xz - shape.xz);
        if (d >= shape.w) {
            continue;
        }
        float fade = motion.w;
        float amp = motion.y * fade;
        float h;
        float reach;
        waveAt(d, motion.x, shape.w, amp, int(motion.z + 0.5), h, reach);
        float env = (1.0 - smoothstep(0.82 * shape.w, shape.w, d))
                * (1.0 - smoothstep(reach - 0.05 * shape.w, reach + 0.06 * shape.w, d))
                * smoothstep(0.0, 0.35, fade);
        weight += env;
        baseY += env * shape.y;
        lift += env * (BODY_LIFT * amp + h);
    }
    if (weight < 1e-4) {
        return vec4(-1e4, 0.0, 0.0, 0.0);
    }
    float ground = baseY / weight;
    return vec4(ground + BASE_LIFT + lift, min(weight, 1.0), 0.0, ground);
}

vec2 slabInterval(vec3 dir, vec3 lo, vec3 hi) {
    vec3 inv = 1.0 / (dir + vec3(1e-6));
    vec3 t0 = lo * inv;
    vec3 t1 = hi * inv;
    vec3 tMin = min(t0, t1);
    vec3 tMax = max(t0, t1);
    return vec2(max(max(tMin.x, tMin.y), tMin.z), min(min(tMax.x, tMax.y), tMax.z));
}

vec2 projectUv(mat4 viewProj, vec3 p) {
    vec4 clip = viewProj * vec4(p, 1.0);
    if (clip.w <= 1e-4) {
        return vec2(-1.0);
    }
    return clip.xy / clip.w * 0.5 + 0.5;
}

bool onScreen(vec2 uv) {
    return all(greaterThan(uv, vec2(0.0))) && all(lessThan(uv, vec2(1.0)));
}

void main() {
    vec2 uv = gl_FragCoord.xy / Screen.xy;
    int count = int(Screen.z);
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * TAU;
    float pxScale = Screen.y / 1080.0;
    float time = Extra.x;
    float chromatic = Tint.w;

    float depth = textureLod(Sampler1, uv, 0.0).r;
    vec4 viewPos = InvProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    viewPos /= max(viewPos.w, 0.0001);
    vec3 scenePos = (InvView * viewPos).xyz;
    vec3 dir = normalize(scenePos);
    bool sky = depth >= 1.0;
    float sceneT = sky ? 1e6 : length(scenePos);

    float enter = 1e6;
    float exit = -1e6;
    for (int i = 0; i < count && i < MAX_SPLASHES; i++) {
        vec4 shape = Ripples[2 * i];
        float amp = Ripples[2 * i + 1].y;
        vec3 lo = vec3(shape.x - shape.w, shape.y - 0.8 * amp, shape.z - shape.w);
        vec3 hi = vec3(shape.x + shape.w, shape.y + 0.05 + 2.4 * amp, shape.z + shape.w);
        vec2 span = slabInterval(dir, lo, hi);
        if (span.y > max(span.x, 0.0)) {
            enter = min(enter, max(span.x, 0.03));
            exit = max(exit, span.y);
        }
    }
    exit = min(exit, sceneT + 0.05);

    bool waterHit = false;
    float hitT = 1e6;
    vec4 hitSurface = vec4(0.0);
    if (exit > enter) {
        float stepT = (exit - enter) / float(MARCH_STEPS);
        float prevT = enter;
        for (int s = 0; s <= MARCH_STEPS; s++) {
            float t = enter + stepT * float(s);
            vec3 p = dir * t;
            vec4 surface = surfaceAt(p.xz, count);
            if (surface.y > 0.0 && p.y <= surface.x) {
                float lo = s == 0 ? t : prevT;
                float hi = t;
                for (int r = 0; r < REFINE_STEPS; r++) {
                    float mid = 0.5 * (lo + hi);
                    vec3 q = dir * mid;
                    vec4 midSurface = surfaceAt(q.xz, count);
                    if (midSurface.y > 0.0 && q.y <= midSurface.x) {
                        hi = mid;
                    } else {
                        lo = mid;
                    }
                }
                hitT = hi;
                hitSurface = surfaceAt((dir * hitT).xz, count);
                waterHit = hitT < sceneT && hitSurface.y > 0.0;
                break;
            }
            prevT = t;
        }
    }

    float dropT = min(hitT, sceneT);
    vec3 dropCenter = vec3(0.0);
    float dropRadius = 0.0;
    float dropAlpha = 0.0;
    int dropletBudget = int(Extra.y + 0.5);
    for (int i = 0; i < count && i < MAX_SPLASHES; i++) {
        vec4 shape = Ripples[2 * i];
        vec4 motion = Ripples[2 * i + 1];
        int anim = int(motion.z + 0.5);
        if (anim < ANIM_PUDDLE) {
            continue;
        }
        int droplets = anim == ANIM_PUDDLE ? dropletBudget / 4 : dropletBudget;
        float amp = motion.y;
        float age = motion.x;
        float energy = sqrt(max(amp, 0.05) / 0.35);
        float reachXZ = shape.w * 1.6 + 0.3;
        vec2 dropBox = slabInterval(dir, shape.xyz - vec3(reachXZ, 0.1, reachXZ), shape.xyz + vec3(reachXZ, 0.6 * sq(5.0 * energy) / GRAVITY + 0.3, reachXZ));
        if (droplets <= 0 || age > 2.0 || dropBox.y <= max(dropBox.x, 0.0) || dropBox.x >= dropT) {
            continue;
        }
        for (int k = 0; k < droplets && k < MAX_DROPLETS; k++) {
            vec2 seed = vec2(float(k) * 7.13 + shape.w * 3.7, amp * 91.7);
            float h1 = hash12(seed);
            float h2 = hash12(seed + 17.1);
            float h3 = hash12(seed + 41.3);
            float h4 = hash12(seed + 73.9);
            float h5 = hash12(seed + 97.5);
            float launch = anim == ANIM_SPLASH ? 0.08 + 0.12 * h4 : 0.02 * h4;
            float flight = age - launch;
            if (flight <= 0.0) {
                continue;
            }
            float angle = TAU * (float(k) + h1 * 0.6) / float(max(droplets, 1));
            float outward = shape.w * (0.28 + 0.35 * h2) * (anim == ANIM_BURST ? 1.5 : 1.0);
            float upward = (2.4 + 2.6 * h3) * energy * (anim == ANIM_WAVE ? 0.7 : 1.0) * (anim == ANIM_PUDDLE ? 0.6 : 1.0);
            float startRadius = shape.w * (anim == ANIM_BURST ? 0.05 : 0.18);
            float lift = 0.05 + upward * flight - 0.5 * GRAVITY * flight * flight;
            if (lift < -0.02) {
                continue;
            }
            float radial = startRadius + outward * flight;
            vec3 center = shape.xyz + vec3(cos(angle) * radial, lift, sin(angle) * radial);
            float radius = (0.03 + 0.035 * h5) * clamp(energy, 0.6, 1.6) * (anim == ANIM_PUDDLE ? 0.6 : 1.0);
            float b = dot(dir, center);
            float disc = b * b - dot(center, center) + radius * radius;
            if (disc <= 0.0) {
                continue;
            }
            float t = b - sqrt(disc);
            if (t > 0.05 && t < dropT) {
                dropT = t;
                dropCenter = center;
                dropRadius = radius;
                dropAlpha = smoothstep(0.0, 0.08, flight) * clamp(lift * 20.0 + 1.0, 0.0, 1.0);
            }
        }
    }

    if (!waterHit && dropAlpha <= 0.0) {
        discard;
    }

    mat4 viewProj = inverse(InvProj) * inverse(InvView);
    vec3 base = sceneAt(uv);
    float sceneLight = clamp(dot(base, vec3(0.299, 0.587, 0.114)) * 1.8 + 0.15, 0.2, 1.0);
    vec3 viewDir = -dir;
    vec3 tint = Tint.rgb;
    vec3 col = base;

    if (waterHit) {
        vec3 p = dir * hitT;
        float e = 0.025;
        float hx = surfaceAt(p.xz + vec2(e, 0.0), count).x - surfaceAt(p.xz - vec2(e, 0.0), count).x;
        float hz = surfaceAt(p.xz + vec2(0.0, e), count).x - surfaceAt(p.xz - vec2(0.0, e), count).x;
        vec3 n = normalize(vec3(-hx / (2.0 * e), 1.0, -hz / (2.0 * e)));
        float ground = hitSurface.w;
        float thickness = max(p.y - ground, 0.03);

        vec3 straight = p + dir * (thickness / max(-dir.y, 0.25));
        vec3 bent = p + refract(dir, n, 0.75) * (thickness / max(-refract(dir, n, 0.75).y, 0.25));
        vec3 target = straight + (bent - straight) * Look.x * 2.5;
        vec2 refrUv = projectUv(viewProj, target);
        refrUv = onScreen(refrUv) ? refrUv : uv;
        vec2 shift = refrUv - uv;
        float slopeMag = clamp(length(n.xz) * 2.0, 0.0, 1.0);
        vec3 refracted = blurAt(refrUv, Look.y * pxScale * slopeMag, jitter);
        refracted.r = mix(refracted.r, sceneAt(uv + shift * (1.0 + 0.15 * chromatic)).r, 0.7);
        refracted.b = mix(refracted.b, sceneAt(uv + shift * (1.0 - 0.15 * chromatic)).b, 0.7);

        float depthTint = 0.35 + 0.65 * clamp(thickness * 2.5, 0.0, 1.0);
        vec3 waterCol = mix(refracted, refracted * tint * 1.15, Look.z * depthTint);

        vec3 reflected = reflect(dir, n);
        vec2 reflUv = projectUv(viewProj, p + reflected * 3.0);
        vec3 reflection = onScreen(reflUv) ? mix(sceneAt(reflUv), SKY * sceneLight, 0.25) : SKY * sceneLight;
        float fresnel = 0.02 + 0.98 * pow(1.0 - max(dot(n, viewDir), 0.0), 5.0);
        waterCol = mix(waterCol, reflection, clamp(fresnel * 0.85, 0.0, 0.85));

        vec3 halfway = normalize(normalize(SUN) + viewDir);
        float nh = max(dot(n, halfway), 0.0);
        waterCol += vec3(pow(nh, 180.0) * 0.5 + pow(nh, 24.0) * 0.04) * sceneLight;

        float overVoid = sky ? 1.0 : smoothstep(0.35, 0.8, ground - scenePos.y);
        float alpha = clamp(hitSurface.y * 1.3, 0.0, 1.0) * (1.0 - overVoid);
        col = mix(base, waterCol, alpha);
    }

    if (dropAlpha > 0.0) {
        vec3 p = dir * dropT;
        vec3 n = normalize(p - dropCenter);
        vec2 dropUv = projectUv(viewProj, p + refract(dir, n, 0.75) * 1.2);
        dropUv = onScreen(dropUv) ? dropUv : uv;
        vec3 inside = sceneAt(dropUv);
        inside = mix(inside, inside * tint * 1.15, Look.z * 0.5);
        float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0);
        vec3 halfway = normalize(normalize(SUN) + viewDir);
        float spec = pow(max(dot(n, halfway), 0.0), 90.0) * 0.6;
        vec3 dropCol = inside * (0.85 + 0.3 * n.y) + vec3(rim * 0.12 + spec) * sceneLight;
        col = mix(col, dropCol, 0.92 * dropAlpha);
    }

    fragColor = vec4(col, 1.0);
}
