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
const int MAX_BUBBLES = 16;
const int BLUR_TAPS = 14;
const int SURFACE_RIPPLES = 0;
const int SURFACE_HEX = 2;
const vec3 LIGHT = vec3(-0.35, 0.8, 0.45);

float sq(float x) {
    return x * x;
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

float hexEdge(vec2 p) {
    vec2 r = vec2(1.0, 1.7320508);
    vec2 h = r * 0.5;
    vec2 a = mod(p, r) - h;
    vec2 b = mod(p - h, r) - h;
    vec2 g = dot(a, a) < dot(b, b) ? a : b;
    vec2 q = abs(g);
    return max(dot(q, normalize(r)), q.x);
}

vec3 shapeSurface(vec3 n, vec3 axis, float age, int surface, out float sparkle) {
    sparkle = 0.0;
    if (surface == SURFACE_RIPPLES) {
        float cosAngle = clamp(dot(n, axis), -1.0, 1.0);
        vec3 tangent = axis - n * cosAngle;
        float tangentLength = length(tangent);
        if (tangentLength < 1e-4) {
            return n;
        }
        float phase = acos(cosAngle) * 9.0 - age * 5.5;
        float wave = sin(phase);
        sparkle = smoothstep(0.85, 1.0, wave) * 0.6;
        return normalize(n + tangent / tangentLength * wave * 0.32);
    }
    if (surface == SURFACE_HEX) {
        vec2 sphereUv = vec2(atan(n.z, n.x) / TAU * 22.0, acos(clamp(n.y, -1.0, 1.0)) / PI * 12.0);
        sphereUv.y += age * 0.6;
        float edge = hexEdge(sphereUv);
        float border = smoothstep(0.40, 0.5, edge);
        sparkle = border;
        vec3 bend = vec3(sin(sphereUv.x * 2.1 + sphereUv.y), cos(sphereUv.y * 1.7 - sphereUv.x), sin(sphereUv.x + sphereUv.y * 1.3));
        return normalize(n + (bend - n * dot(bend, n)) * (0.12 - 0.25 * border));
    }
    return n;
}

void main() {
    vec2 uv = gl_FragCoord.xy / Screen.xy;
    int count = int(Screen.z);
    int surface = int(Look.x + 0.5);
    float refraction = Look.y;
    float frostPx = Look.z * Screen.y / 1080.0;
    float tintAmount = Look.w;
    float chromatic = Tint.w;
    float wallShift = Extra.y;
    float rimGlow = Extra.z;
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * TAU;

    float depth = textureLod(Sampler1, uv, 0.0).r;
    vec4 viewPos = InvProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    viewPos /= max(viewPos.w, 0.0001);
    vec3 scenePos = (InvView * viewPos).xyz;
    vec3 dir = normalize(scenePos);
    bool sky = depth >= 1.0;
    float sceneT = sky ? 1e6 : length(scenePos);
    mat3 toView = transpose(mat3(InvView));
    vec3 viewDir = -dir;

    vec2 offset = vec2(0.0);
    float mask = 0.0;
    float rim = 0.0;
    float glow = 0.0;
    float spec = 0.0;
    float inside = 0.0;
    float phaseTint = 0.0;

    for (int i = 0; i < count && i < MAX_BUBBLES; i++) {
        vec4 shape = Ripples[2 * i];
        vec4 motion = Ripples[2 * i + 1];
        vec3 center = shape.xyz;
        float radius = motion.x;
        float amp = motion.y;
        float age = motion.z;
        float band = max(motion.w, 0.1);
        if (amp <= 0.001 || radius <= 0.01) {
            continue;
        }
        float camGap = abs(length(center) - radius);
        float weight = amp * smoothstep(0.0, 0.9, camGap);
        vec3 axis = normalize(-center + vec3(0.0, 1e-4, 0.0));

        float b = dot(dir, center);
        float disc = b * b - dot(center, center) + radius * radius;
        if (disc > 0.0 && weight > 0.001) {
            float root = sqrt(disc);
            float tNear = b - root;
            float tFar = b + root;
            for (int face = 0; face < 2; face++) {
                float t = face == 0 ? tNear : tFar;
                if (t <= 0.05 || t >= sceneT) {
                    continue;
                }
                vec3 p = dir * t;
                vec3 n = normalize(p - center);
                if (dot(n, viewDir) < 0.0) {
                    n = -n;
                }
                float sparkle;
                vec3 shaped = shapeSurface(n, axis, age, surface, sparkle);
                float facing = clamp(dot(shaped, viewDir), 0.0, 1.0);
                float fresnel = pow(1.0 - facing, 3.0);
                float faceWeight = weight * (face == 0 ? 1.0 : 0.55);
                vec3 viewNormal = toView * shaped;
                offset -= viewNormal.xy * refraction * 0.045 * (0.35 + 0.65 * fresnel) * faceWeight;
                mask = max(mask, faceWeight * (0.3 + 0.7 * fresnel));
                rim += faceWeight * fresnel;
                glow += faceWeight * sparkle * 0.5;
                vec3 halfway = normalize(normalize(LIGHT) + viewDir);
                spec += faceWeight * pow(max(dot(shaped, halfway), 0.0), 120.0);
                phaseTint = max(phaseTint, faceWeight);
            }
        }

        if (!sky && wallShift > 0.0) {
            vec3 rel = scenePos - center;
            float dist = length(rel);
            float behind = radius - dist;
            float cover = smoothstep(-0.12 * band, 0.04 * band, behind)
                    * (1.0 - smoothstep(0.65 * band, band, behind)) * amp;
            if (cover > 0.001) {
                float s = clamp(behind / band, 0.0, 1.0);
                vec3 radial = dist > 1e-4 ? rel / dist : vec3(0.0);
                vec2 radialView = (toView * radial).xy;
                float rings = sin(s * TAU * 2.5 - age * 4.0) * exp(-s * 2.2);
                offset += radialView * rings * cover * wallShift * 0.03 / (1.0 + 0.08 * sceneT);
                mask = max(mask, cover * min(wallShift, 1.0));
                inside = max(inside, cover * smoothstep(0.0, 0.25, s));
                phaseTint = max(phaseTint, cover);
            }
            float contourWidth = 0.05 + 0.004 * sceneT;
            float contour = exp(-sq(behind / contourWidth)) * amp;
            glow += contour * wallShift;
            mask = max(mask, contour * 0.8);
        }
    }

    if (mask <= 0.002 && glow <= 0.002) {
        discard;
    }

    float offsetLength = length(offset);
    offset *= min(1.0, 0.08 / max(offsetLength, 1e-5));
    vec2 splitDir = offsetLength > 1e-5 ? offset / offsetLength : vec2(1.0, 0.0);
    vec2 split = splitDir * chromatic * (0.004 * mask + 0.003 * inside);

    vec3 base = sceneAt(uv);
    vec3 col = blurAt(uv + offset, frostPx * (0.35 * mask + 0.65 * inside), jitter);
    col.r = mix(col.r, sceneAt(uv + offset * (1.0 + 0.18 * chromatic) + split).r, 0.75);
    col.b = mix(col.b, sceneAt(uv + offset * (1.0 - 0.18 * chromatic) - split).b, 0.75);

    vec3 tint = Tint.rgb;
    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, tint * (0.35 + 1.1 * luma), tintAmount * clamp(phaseTint, 0.0, 1.0) * 0.6);
    col = mix(col, mix(vec3(luma), col, 0.75) * (0.92 + 0.12 * tint), inside * 0.35);

    vec3 iridescence = 0.5 + 0.5 * cos(TAU * (clamp(rim, 0.0, 1.0) * 1.3 + Extra.x * 0.15 + vec3(0.0, 0.33, 0.67)));
    vec3 rimColor = mix(vec3(1.0), iridescence, clamp(chromatic * 0.5, 0.0, 0.8)) * mix(vec3(1.0), tint, tintAmount);
    col += rimColor * (rim * 0.45 + glow * 0.55) * rimGlow;
    col += vec3(spec) * 1.4;

    fragColor = vec4(mix(base, col, clamp(max(mask * 1.4, glow * rimGlow), 0.0, 1.0)), 1.0);
}
