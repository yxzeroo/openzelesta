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
const float RINGS = 6.0;
const int BLUR_TAPS = 20;
const int MAX_RIPPLES = 16;
const float LIFT = 0.16;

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
        vec2 offset = vec2(cos(angle), sin(angle)) * (sqrt(t) * radiusPx);
        sum += sceneAt(uv + offset * texel) * weight;
        total += weight;
    }
    return sum / total;
}

float waveHeight(float d, float front, float age, float wl) {
    float behind = front - d;
    float lead = smoothstep(-0.3 * wl, 0.12 * wl, behind);
    float train = exp(-max(behind, 0.0) / (2.6 * wl));
    float spread = inversesqrt(1.0 + front / wl);
    float crest = sin(behind * TAU / wl);
    float plop = exp(-(d * d) / (0.5 * wl * wl)) * cos(age * 14.0) * exp(-age * 3.0);
    return lead * train * spread * crest * 1.2 + 0.6 * plop;
}

float waveSlope(float d, float front, float age, float wl) {
    float e = 0.04 * wl;
    return (waveHeight(d + e, front, age, wl) - waveHeight(d - e, front, age, wl)) / (2.0 * e) * wl / TAU;
}

void main() {
    vec2 uv = gl_FragCoord.xy / Screen.xy;
    vec3 base = sceneAt(uv);
    bool world = Screen.w < 0.5;
    int count = int(Screen.z);
    float pxScale = Screen.y / 1080.0;
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * TAU;

    vec3 wp = vec3(0.0);
    float viewDist = 1.0;
    float floorMask = 1.0;
    if (world) {
        float depth = textureLod(Sampler1, uv, 0.0).r;
        vec4 viewPos = InvProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
        viewPos /= max(viewPos.w, 0.0001);
        wp = (InvView * viewPos).xyz;
        viewDist = max(length(wp), 0.5);
        vec3 faceNormal = cross(dFdx(wp), dFdy(wp));
        float normalLength = length(faceNormal);
        float upright = normalLength > 1e-12 ? abs(faceNormal.y) / normalLength : 1.0;
        floorMask = (depth < 1.0 ? 1.0 : 0.0) * smoothstep(0.55, 0.85, upright);
    }

    vec2 slope = vec2(0.0);
    float mask = 0.0;
    float height = 0.0;
    float crest = 0.0;
    float rim = 0.0;
    int style = int(Look.x + 0.5);
    for (int i = 0; i < count && i < MAX_RIPPLES; i++) {
        vec4 shape = Ripples[2 * i];
        vec4 motion = Ripples[2 * i + 1];
        float front = motion.x;
        float amp = motion.y;
        float age = motion.z;
        if (world && style == 4) {
            vec3 rel = wp - shape.xyz;
            float yTol = 1.4 + 0.0025 * viewDist;
            float onPlane = 1.0 - smoothstep(0.7 * yTol, yTol, abs(rel.y));
            float d = length(rel.xz);
            float edge = max(front * 0.1, 0.02);
            float cover = onPlane * floorMask * amp * (1.0 - smoothstep(front - edge, front, d));
            if (cover <= 0.001) {
                continue;
            }
            float ring = smoothstep(front - 3.0 * edge, front - 0.5 * edge, d) * cover;
            vec2 dir = d > 1e-4 ? rel.xz / d : vec2(0.0);
            vec3 viewDir = transpose(mat3(InvView)) * vec3(dir.x, 0.0, dir.y);
            slope += viewDir.xy * ring;
            rim = max(rim, ring);
            mask = max(mask, cover);
        } else if (world) {
            vec3 rel = wp - shape.xyz;
            float yTol = 1.4 + 0.0025 * viewDist;
            float onPlane = 1.0 - smoothstep(0.7 * yTol, yTol, abs(rel.y));
            float cover = onPlane * floorMask * amp;
            if (cover <= 0.001) {
                continue;
            }
            float wl = max(front, 0.05 * shape.w) / RINGS;
            float d = length(rel.xz);
            cover *= (1.0 - smoothstep(front - 0.35 * wl, front + 0.2 * wl, d)) * (1.0 - smoothstep(0.8 * shape.w, shape.w, d));
            if (cover <= 0.001) {
                continue;
            }
            vec2 dir = d > 1e-4 ? rel.xz / d : vec2(0.0);
            float dh = waveSlope(d, front, age, wl);
            vec3 viewSlope = transpose(mat3(InvView)) * vec3(dir.x * dh, 0.0, dir.y * dh);
            slope += viewSlope.xy * cover;
            mask = max(mask, cover);
            float lifted = waveHeight(d, front, age, wl) * cover;
            crest += lifted;
            height += lifted * wl;
        } else {
            vec2 delta = gl_FragCoord.xy - shape.xy;
            float d = length(delta);
            float width = max(motion.w, 1.0);
            float inner = front - width;
            float soft = max(1.5, 0.3 * width);
            float innerCover = inner <= 0.0 ? 1.0 : smoothstep(inner - soft, inner + soft, d);
            float cover = innerCover * (1.0 - smoothstep(front - soft, front + soft, d)) * amp;
            if (cover <= 0.001) {
                continue;
            }
            float s = clamp((d - inner) / width, 0.0, 1.0);
            vec2 dir = d > 0.5 ? delta / d : vec2(0.0);
            slope += dir * cos(PI * s) * cover;
            mask = max(mask, cover);
        }
    }

    if (mask <= 0.002) {
        discard;
    }

    vec2 offsetUv;
    if (world) {
        vec2 viewUp = (transpose(mat3(InvView)) * vec3(0.0, 1.0, 0.0)).xy;
        offsetUv = 0.5 * (slope * (Look.y * 0.5) - viewUp * height * LIFT) / (viewDist * vec2(InvProj[0][0], InvProj[1][1]));
    } else {
        offsetUv = slope * (Look.y * 14.0 * pxScale) / Screen.xy;
    }
    offsetUv *= min(1.0, 0.06 / max(length(offsetUv), 1e-5));

    float slopeMag = clamp(length(slope) * 1.5, 0.0, 1.0);
    float blurPx = Look.z * pxScale;
    float body = smoothstep(0.0, 0.3, mask);
    vec3 col;

    if (style == 4) {
        vec3 blurred = blurAt(uv + offsetUv * 0.5, blurPx * body, jitter);
        float luma = dot(blurred, vec3(0.299, 0.587, 0.114));
        vec3 glass = mix(blurred, Tint.rgb * (0.55 + 0.7 * luma), Look.w * 0.45 * mask);
        glass += Tint.rgb * rim * 0.35 + vec3(rim * 0.28);
        col = glass;
    } else if (style == 0) {
        vec3 refracted = blurAt(uv + offsetUv, blurPx * slopeMag * 0.6 * body, jitter);
        refracted.r = mix(refracted.r, sceneAt(uv + offsetUv * 1.12).r, 0.6);
        refracted.b = mix(refracted.b, sceneAt(uv + offsetUv * 0.88).b, 0.6);
        vec3 normal = normalize(vec3(-slope * 1.3, 1.0));
        float spec = pow(max(dot(normal, normalize(vec3(-0.35, 0.55, 0.9))), 0.0), 48.0);
        float fresnel = 1.0 - normal.z;
        float shade = dot(slope, vec2(-0.55, 0.83));
        col = refracted * (1.0 + shade * 0.7) + vec3(spec * 0.9 + min(fresnel * 0.8, 0.2)) * mask;
    } else if (style == 1) {
        float refractionScale = world ? 0.35 : 0.0;
        col = blurAt(uv + offsetUv * refractionScale, blurPx * body * (0.55 + 0.45 * slopeMag), jitter);
    } else if (style == 2) {
        vec3 blurred = blurAt(uv + offsetUv * 0.6, blurPx * body * (0.5 + 0.5 * slopeMag), jitter);
        float luma = dot(blurred, vec3(0.299, 0.587, 0.114));
        col = mix(blurred, Tint.rgb * (0.45 + 0.9 * luma), Look.w * mask);
        vec3 normal = normalize(vec3(-slope * 1.3, 1.0));
        col += vec3(min((1.0 - normal.z) * 0.6, 0.15)) * mask;
    } else {
        vec2 wobble = vec2(sin(gl_FragCoord.y * 0.05 + Extra.x * 8.0), cos(gl_FragCoord.x * 0.05 - Extra.x * 7.0)) * 0.003 * mask;
        vec2 shimmer = vec2(0.011 * pxScale, 0.0) * mask;
        vec3 front1 = blurAt(uv + offsetUv * 2.0 + shimmer + wobble, blurPx * 0.4 * body, jitter);
        vec3 ghost = sceneAt(uv - offsetUv * 1.4 - shimmer - wobble);
        col = mix(front1, ghost, 0.5);
    }

    if (world) {
        col *= 1.0 + clamp(crest, -1.0, 1.0) * 0.18;
    }

    fragColor = vec4(mix(base, col, clamp(mask * 1.6, 0.0, 1.0)), 1.0);
}
