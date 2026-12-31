#version 150

in vec2 texCoord;
out vec4 fragColor;

uniform sampler2D maskTexture;
uniform sampler2D glowTexture;
uniform sampler2D patternTexture;

layout(std140) uniform EspData {
    vec4 mainColor;
    vec4 friendColor;
    vec4 params1;
    vec4 params2;
    vec4 params3;
    vec4 params4;
    vec4 params5;
    vec4 params6;
};

const int BLOOM_TAPS = 24;
const float GOLDEN_ANGLE = 2.3999632;

float maxChan(vec3 c) {
    return max(c.r, max(c.g, c.b));
}

float maskCoverage(vec4 mask) {
    return params6.y > 0.5 ? mask.a : maxChan(mask.rgb);
}

bool isFriendTint(vec3 c) {
    return c.g > c.r * 1.5;
}

float edgeDistance(int w, bool inside) {
    vec2 ts = params1.xy;
    float best = 1e6;
    for (int y = -w; y <= w; y++) {
        for (int x = -w; x <= w; x++) {
            vec2 off = vec2(float(x), float(y));
            float m = maskCoverage(textureLod(maskTexture, texCoord + off * ts, 0.0));
            bool other = inside ? (m < 0.5) : (m >= 0.5);
            if (other) best = min(best, length(off));
        }
    }
    return best;
}

vec3 patternBloom(float radiusPx) {
    vec3 sum = vec3(0.0);
    for (int i = 0; i < BLOOM_TAPS; i++) {
        float r = sqrt((float(i) + 0.5) / float(BLOOM_TAPS));
        float a = float(i) * GOLDEN_ANGLE;
        vec2 off = vec2(cos(a), sin(a)) * r * radiusPx * params1.xy;
        sum += textureLod(patternTexture, texCoord + off, 0.0).rgb;
    }
    return sum / float(BLOOM_TAPS);
}

void main() {
    vec4 maskS = texture(maskTexture, texCoord);
    vec3 glowS = texture(glowTexture, texCoord).rgb;

    float sharp = maskCoverage(maskS);
    float blur = clamp(maxChan(glowS), 0.0, 1.0);
    bool inside = sharp >= 0.5;
    bool modelPattern = params6.x > 0.5;

    if (!inside && blur < 0.0015) discard;

    if (friendColor.a > 1.5) {
        float peak = maxChan(glowS);
        if (peak < 0.0015) discard;
        float amount = pow(max(blur, 0.0), params2.y) * params2.x * 1.3 * (1.0 - params6.z * smoothstep(0.0, 0.35, sharp));
        float alpha = clamp(amount, 0.0, 0.9) * mainColor.a;
        vec3 hue = friendColor.a > 2.5 ? mainColor.rgb : glowS / peak;
        fragColor = vec4(hue * alpha, alpha);
        return;
    }

    vec3 tint = mainColor.rgb;
    if (friendColor.a > 0.5 && isFriendTint(inside ? maskS.rgb : glowS)) {
        tint = friendColor.rgb;
    }
    float grey = dot(tint, vec3(0.2126, 0.7152, 0.0722));
    tint = clamp(mix(vec3(grey), tint, params5.z), 0.0, 1.0);

    float pulse = 1.0 + params5.x * sin(params5.y * 6.2831853);

    float halo = 0.0;
    if (params3.z > 0.5 && !inside) {
        halo = pow(max(blur, 0.0), params2.y) * params2.x;
        if (modelPattern) halo *= 0.8;
    }

    vec3 bodyRgb = vec3(0.0);
    float bodyAlpha = 0.0;
    if (params3.w > 0.5 && inside) {
        float inner = pow(clamp(1.0 - blur, 0.0, 1.0), 1.5);
        if (modelPattern) {
            vec4 pat = texture(patternTexture, texCoord);
            bool armorHidden = pat.a > 0.001 && pat.a < 0.02;
            if (armorHidden) {
                bodyRgb = vec3(0.0);
                bodyAlpha = 0.0;
            } else {
                float patGrey = dot(pat.rgb, vec3(0.2126, 0.7152, 0.0722));
                bodyRgb = max(mix(vec3(patGrey), pat.rgb, params5.z), 0.0) * (0.5 + params2.z);
                bodyAlpha = pat.a;
                bodyRgb += tint * inner * params2.w;
            }
        } else {
            bodyRgb = tint * params2.z;
            bodyRgb += tint * inner * params2.w;
        }
    }

    vec3 bloom = vec3(0.0);
    if (modelPattern && params3.z > 0.5 && (inside || blur > 0.02)) {
        bloom = (patternBloom(4.0) * 0.2 + patternBloom(12.0) * 0.3) * params2.x * 0.5;
    }

    float rim = 0.0;
    int w = int(params1.z + 0.5);
    if (params5.w > 0.5 && w > 0) {
        int mode = int(params1.w + 0.5);
        if ((mode == 2 || (mode == 0 && !inside) || (mode == 1 && inside)) && (inside || blur > 0.01)) {
            float d = edgeDistance(w, inside);
            if (d <= float(w)) {
                rim = (1.0 - d / (float(w) + 1.0)) * params3.x;
            }
        }
    }

    vec3 rgb = tint * halo * pulse + (bodyRgb + bloom) * pulse;
    rgb += mix(tint, vec3(1.0), clamp(params3.y, 0.0, 1.0)) * rim * pulse;

    if (params4.y > 0.5) {
        float sweep = 1.0 - smoothstep(0.0, params4.z, abs(texCoord.y - params4.x));
        float bodyLum = max(maxChan(bodyRgb), max(halo, rim));
        rgb += vec3(sweep * params4.w * bodyLum);
    }

    if (modelPattern) rgb = 1.0 - exp(-rgb * 1.15);

    rgb *= mainColor.a;
    float alpha = bodyAlpha * mainColor.a;

    if (maxChan(rgb) < 0.002 && alpha < 0.002) discard;

    fragColor = vec4(rgb, alpha);
}
