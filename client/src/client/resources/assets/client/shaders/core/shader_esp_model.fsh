#version 330

#ifndef UNTEXTURED
uniform sampler2D Sampler0;
#endif

layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    vec3 CameraOffset;
    vec2 ScreenSize;
    float GlintAlpha;
    float GameTime;
    int MenuBlurRadius;
    int UseRgss;
};

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;
in vec3 patternPos;
flat in ivec2 patternCode;
flat in int patternSource;

out vec4 fragColor;

const vec3 LIGHT_DIR = vec3(-0.35, 0.75, 0.56);

float hash21(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), u.x),
               mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float sum = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 5; i++) {
        sum += valueNoise(p) * amp;
        p = p * 2.03 + vec2(17.3, 9.1);
        amp *= 0.5;
    }
    return sum;
}

vec3 hsv2rgb(vec3 c) {
    vec3 k = clamp(abs(fract(c.x + vec3(0.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
    return c.z * mix(vec3(1.0), k, c.y);
}

float hueOf(vec3 c) {
    float mx = max(c.r, max(c.g, c.b));
    float d = mx - min(c.r, min(c.g, c.b));
    if (d < 1e-4) return 0.0;
    float h = mx == c.r ? mod((c.g - c.b) / d, 6.0) : (mx == c.g ? (c.b - c.r) / d + 2.0 : (c.r - c.g) / d + 4.0);
    return h / 6.0;
}

float footprint(vec2 texel) {
    return max(fwidth(texel.x), fwidth(texel.y));
}

mat3 cotangentFrame(vec2 uv, vec3 n) {
    vec3 dp1 = dFdx(viewPos);
    vec3 dp2 = dFdy(viewPos);
    vec2 duv1 = dFdx(uv);
    vec2 duv2 = dFdy(uv);
    vec3 dp2perp = cross(dp2, n);
    vec3 dp1perp = cross(n, dp1);
    vec3 tangent = dp2perp * duv1.x + dp1perp * duv2.x;
    vec3 bitangent = dp2perp * duv1.y + dp1perp * duv2.y;
    float invMax = inversesqrt(max(max(dot(tangent, tangent), dot(bitangent, bitangent)), 1e-24));
    return mat3(tangent * invMax, bitangent * invMax, n);
}

vec3 toSurface(vec3 v, mat3 tbn, float minUp) {
    vec3 s = v * tbn;
    s.z = max(s.z, minUp);
    return normalize(s);
}

vec2 cellPoint(vec2 id) {
    return 0.15 + 0.7 * vec2(hash21(id), hash21(id + 19.19));
}

vec3 voronoiCell(vec2 p, out vec2 cellId) {
    vec2 ip = floor(p);
    vec2 fp = fract(p);
    vec2 nearestCell = vec2(0.0);
    vec2 nearestOffset = vec2(0.0);
    float nearest = 8.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 cell = vec2(float(x), float(y));
            vec2 offset = cell + cellPoint(ip + cell) - fp;
            float d = dot(offset, offset);
            if (d < nearest) {
                nearest = d;
                nearestOffset = offset;
                nearestCell = cell;
            }
        }
    }
    float border = 8.0;
    for (int y = -2; y <= 2; y++) {
        for (int x = -2; x <= 2; x++) {
            vec2 cell = nearestCell + vec2(float(x), float(y));
            vec2 offset = cell + cellPoint(ip + cell) - fp;
            vec2 delta = offset - nearestOffset;
            if (dot(delta, delta) > 1e-5) {
                border = min(border, dot(0.5 * (nearestOffset + offset), normalize(delta)));
            }
        }
    }
    cellId = ip + nearestCell;
    return vec3(nearestOffset, border);
}

vec3 honeycomb(vec2 texel, vec3 tint, float t) {
    vec2 p = texel / 2.0;
    float fp = footprint(p);
    vec3 average = tint * 0.8;
    if (fp > 0.6) return average;

    vec2 id;
    vec3 cell = voronoiCell(p, id);
    float border = cell.z;
    float seed = hash21(id);
    float aa = max(fp, 0.004);
    const float CRACK = 0.04;
    float plate = smoothstep(CRACK * 0.5 - aa, CRACK + aa, border);
    float inner = smoothstep(CRACK, CRACK + 0.18, border);

    float clock = t * 0.6 + seed * 5.0;
    float lit = step(0.86, hash21(id + floor(clock) * 1.7));
    float phase = fract(clock);
    float glow = lit * smoothstep(0.0, 0.25, phase) * (1.0 - smoothstep(0.7, 1.0, phase));
    float breathe = 0.88 + 0.12 * sin(t * 1.3 + seed * 6.2831853);
    float flicker = 0.94 + 0.06 * sin(t * 7.0 + seed * 40.0);

    float tone = 0.8 + 0.2 * hash21(id + 3.7);
    vec3 warm = mix(tint, vec3(1.0), 0.3);
    vec3 plateColor = tint * tone * (0.78 + 0.32 * inner) * breathe + warm * 0.18 * inner * flicker;
    vec3 hot = mix(tint, vec3(1.0), 0.5) * (1.15 + 0.35 * inner);
    plateColor = mix(plateColor, hot, glow);
    vec3 crackColor = tint * 0.16 + tint * 0.22 * breathe + hot * glow * 0.55;
    vec3 col = mix(crackColor, plateColor, plate);
    return mix(col, average, smoothstep(0.3, 0.6, fp));
}

vec2 cubeState(vec2 id, float t) {
    float columnSeed = hash21(vec2(id.x, 91.7));
    float speed = 0.08 + columnSeed * 0.14;
    float d = fract(columnSeed * 7.0 + t * speed - id.y * 0.045);
    float trail = exp(-d * 6.0) * smoothstep(0.0, 0.025, d);
    float seed = hash21(id);
    float idle = 0.06 + 0.1 * seed * (0.5 + 0.5 * sin(t * (0.6 + seed) + seed * 30.0));
    return vec2(idle + 0.3 * trail, trail);
}

vec3 glyphCubes(vec2 p, vec3 tint, float t, vec3 n, vec3 v) {
    const float TOP = 0.5;
    const int STEPS = 12;
    mat3 tbn = cotangentFrame(p, n);
    vec3 vt = toSurface(v, tbn, 0.35);
    vec3 lt = toSurface(normalize(LIGHT_DIR), tbn, 0.2);
    vec2 par = vt.xy / vt.z;
    float fp = footprint(p);

    vec2 id = floor(p + par * TOP);
    vec2 state = cubeState(id, t);
    vec2 previous = id;
    float z = 0.0;
    for (int i = 1; i <= STEPS; i++) {
        z = TOP * (1.0 - float(i) / float(STEPS));
        vec2 next = floor(p + par * z);
        vec2 nextState = next == id ? state : cubeState(next, t);
        previous = id;
        id = next;
        state = nextState;
        if (z <= state.x) break;
    }

    float seed = hash21(id);
    vec3 col;
    if (previous != id) {
        vec2 step2 = id - previous;
        vec3 sideNormal = step2.x != 0.0 ? vec3(-sign(step2.x), 0.0, 0.0) : vec3(0.0, -sign(step2.y), 0.0);
        float height = clamp(z / max(state.x, 1e-3), 0.0, 1.0);
        float diffuse = 0.3 + 0.7 * max(dot(sideNormal, lt), 0.0);
        col = tint * (0.14 * diffuse * mix(0.35, 1.0, height) + state.y * 0.55 * height);
    } else {
        vec2 f = clamp(p + par * state.x - id, 0.0, 1.0);
        float aa = max(fp, 0.002);
        vec2 edge = min(f, 1.0 - f);
        const float BEVEL = 0.12;
        vec2 tilt = vec2(f.x < 0.5 ? -1.0 : 1.0, f.y < 0.5 ? -1.0 : 1.0) * (1.0 - smoothstep(0.0, BEVEL, edge));
        vec3 topNormal = normalize(vec3(tilt * 0.9, 1.0));
        float diffuse = 0.3 + 0.7 * max(dot(topNormal, lt), 0.0);
        float spec = pow(max(dot(topNormal, normalize(lt + vt)), 0.0), 50.0);
        float groove = smoothstep(0.0, 0.03 + aa, min(edge.x, edge.y));

        col = tint * (0.22 + 0.1 * seed) * diffuse + vec3(spec * 0.25);
        vec2 g = (f - 0.2) / 0.6 * 5.0;
        vec2 gi = floor(g);
        if (all(greaterThanEqual(gi, vec2(0.0))) && all(lessThan(gi, vec2(5.0)))) {
            float column = gi.x <= 2.0 ? gi.x : 4.0 - gi.x;
            float symbol = floor(t * (0.4 + seed * 1.2) + seed * 10.0);
            float bit = step(0.48, hash21(id * 1.37 + vec2(column, gi.y) * 0.173 + symbol * 3.71));
            vec2 gf = fract(g);
            vec2 gEdge = min(gf, 1.0 - gf);
            float gaa = max(fwidth(g.x), 0.01);
            float pixel = smoothstep(0.1 - gaa, 0.1 + gaa, min(gEdge.x, gEdge.y));
            float flicker = 0.85 + 0.15 * sin(t * (5.0 + seed * 4.0) + seed * 50.0);
            vec3 glyph = tint * (0.55 + 1.8 * state.y) * flicker + vec3(pow(max(state.y, 0.0), 3.0) * 0.8);
            col = mix(col, glyph, bit * pixel);
        }
        col *= mix(0.2, 1.0, groove);
    }

    float detail = 1.0 - smoothstep(0.2, 0.5, fp);
    return mix(tint * 0.22, col, detail);
}

vec3 flame(vec2 texel, vec3 tint, float t) {
    vec2 uv = texel / 20.0;
    float sway = sin(uv.y * 2.1 + t * 1.7) * 0.2;
    vec2 q = vec2(uv.x * 1.1 + sway, uv.y + t * 1.05);
    float warp = fbm(q * 1.5 + vec2(0.0, t * 0.35));
    float n = fbm(q * 2.0 + vec2(warp * 1.6, warp * 0.8 + t * 0.5));
    float tongues = fbm(vec2(uv.x * 2.6 + warp, uv.y * 0.9 + t * 1.8));
    float heat = clamp(n * 1.35 + tongues * 0.4 - 0.2, 0.0, 1.0);
    vec3 ember = tint * 0.18;
    vec3 hot = mix(tint, vec3(1.0), 0.35);
    vec3 col = mix(ember, tint, smoothstep(0.1, 0.5, heat));
    col = mix(col, hot, smoothstep(0.45, 0.8, heat));
    col = mix(col, mix(tint, vec3(1.0), 0.7), smoothstep(0.85, 1.0, heat));
    return col * (0.3 + 0.95 * heat);
}

vec3 crystal(vec2 texel, vec3 tint, float t, float facing) {
    vec2 p = texel / 6.0;
    vec2 ip = floor(p);
    vec2 fp = fract(p);
    float best = 8.0;
    float second = 8.0;
    vec2 bestId = vec2(0.0);
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 o = vec2(float(x), float(y));
            vec2 id = ip + o;
            vec2 pt = o + vec2(hash21(id), hash21(id + 7.7)) - fp;
            float d = dot(pt, pt);
            if (d < best) { second = best; best = d; bestId = id; }
            else if (d < second) { second = d; }
        }
    }
    float h = hash21(bestId);
    float edge = smoothstep(0.0, 0.35, sqrt(second) - sqrt(best));
    float glint = 0.5 + 0.5 * sin(t * 0.9 + h * 6.2831853 + facing * 3.0);
    vec3 facet = mix(tint, vec3(1.0), 0.1 + 0.2 * h) * (0.3 + 0.65 * glint);
    float spark = pow(glint, 30.0) * step(0.55, h);
    return facet * mix(0.35, 1.0, edge) + vec3(spark * 1.1);
}

vec3 galaxy(vec2 texel, vec3 tint, float t) {
    vec2 p = texel / 16.0;
    float swirl = fbm(p * 0.9 + vec2(t * 0.03, -t * 0.02));
    vec2 q = p + vec2(sin(swirl * 6.2831853 + t * 0.2), cos(swirl * 6.2831853 + t * 0.17)) * 0.6;
    float neb = fbm(q * 1.6 - vec2(0.0, t * 0.05));
    float dust = fbm(q * 3.2 + 11.0);
    vec3 other = mix(tint, vec3(1.0), dust * 0.35);
    vec3 col = mix(tint * 0.15, other, smoothstep(0.3, 0.8, neb)) * (0.15 + 1.0 * neb * neb);
    vec2 sg = texel * 0.55;
    float sh = hash21(floor(sg));
    float star = step(0.93, sh) * (0.5 + 0.5 * sin(t * (2.0 + sh * 4.0) + sh * 60.0));
    star *= 1.0 - smoothstep(0.1, 0.36, length(fract(sg) - 0.5));
    return col + vec3(star * 1.3);
}

vec3 hologramRim(vec2 texel, vec3 tint, float t, float rim) {
    float scan = 0.5 + 0.5 * sin(texel.y * 1.1 - t * 3.0);
    float band = pow(0.5 + 0.5 * sin(texel.y * 0.18 + t * 1.6), 8.0);
    return tint * (0.12 + 0.14 * scan + band * 0.7) + mix(tint, vec3(1.0), 0.35) * rim * 1.6;
}

float ridged(vec2 p) {
    float sum = 0.0;
    float amp = 0.55;
    for (int i = 0; i < 4; i++) {
        sum += (1.0 - abs(valueNoise(p) * 2.0 - 1.0)) * amp;
        p = p * 2.18 + vec2(3.1, 9.2);
        amp *= 0.52;
    }
    return sum;
}

vec3 energy(vec2 texel, vec3 tint, float t) {
    vec2 flow = texel / 10.0;
    vec2 drift = vec2(t * 0.22, t * 0.15);
    vec2 warp = vec2(fbm(flow * 0.85 + drift * 0.55 + vec2(0.0, 4.1)), fbm(flow * 0.8 - drift * 0.42 + vec2(3.7, 1.8)));
    vec2 q = flow + (warp - 0.5) * 1.6;
    float mist = fbm(q * 0.7 - drift * 0.18 + vec2(4.2, 8.1));
    float band = pow(clamp(1.0 - abs(sin((q.x * 1.02 + q.y * 0.38 + t * 0.2) * 1.85 + mist * 4.8)), 0.0, 1.0), 4.0);
    float veins = pow(clamp(ridged(q * 1.9 + mist * vec2(2.7, 1.9) - drift * 0.55), 0.0, 1.0), 2.6);
    float core = smoothstep(0.16, 0.98, clamp(mist * 0.24 + band * 0.7 + veins * 0.84, 0.0, 1.0));
    return tint * (0.24 + mist * 0.2 + core * 0.88 + pow(max(veins, band), 1.35) * 0.5);
}

vec3 circuit(vec2 texel, vec3 tint, float t) {
    vec2 g = texel / 4.0;
    vec2 id = floor(g);
    vec2 f = fract(g) - 0.5;
    float h = hash21(id);
    bool horizontal = h > 0.5;
    float aa = max(fwidth(g.x), 0.004);
    float trace = 1.0 - smoothstep(0.08 - aa, 0.08 + aa, horizontal ? abs(f.y) : abs(f.x));
    float pad = (1.0 - smoothstep(0.17 - aa, 0.17 + aa, length(f))) * step(0.72, hash21(id + 3.1));
    float pulse = pow(fract((horizontal ? g.x : g.y) * 0.25 - t * (0.4 + h * 0.6) + h), 12.0);
    float lit = max(trace, pad);
    vec3 col = tint * 0.12 + tint * lit * (0.55 + pulse * 1.6) + vec3(pulse * trace * 0.35);
    float detail = 1.0 - smoothstep(0.25, 0.6, footprint(texel) / 4.0);
    return mix(tint * 0.2, col, detail);
}

vec3 liquid(vec2 texel, vec3 tint, float t) {
    vec2 p = texel * 0.15;
    float wave1 = sin(p.x * 2.1 + p.y * 1.7 + t * 2.2);
    float wave2 = cos(-p.x * 1.8 + p.y * 2.4 + t * 1.8);
    float wave3 = sin(p.x * 3.4 - p.y * 2.9 + t * 3.1);
    float surface = (wave1 + wave2 + wave3 * 0.5) * 0.33;
    float specular = pow(max(0.0, surface + 0.7), 6.0);
    vec3 waterColor = tint * 0.75;
    return waterColor * (0.8 + 0.4 * surface) + vec3(specular * 0.6);
}



vec2 skinInnerLayer(vec2 texel) {
    if (texel.y < 16.0) return texel.x >= 32.0 ? texel - vec2(32.0, 0.0) : texel;
    if (texel.y < 32.0) return texel;
    if (texel.y < 48.0) return texel - vec2(0.0, 16.0);
    if (texel.x < 16.0) return texel + vec2(16.0, 0.0);
    if (texel.x >= 48.0) return texel - vec2(16.0, 0.0);
    return texel;
}

vec4 shadePattern(int style, vec2 texel, vec3 tint, float t, float facing, float rim, vec3 n, vec3 v) {
    if (style == 1) return vec4(honeycomb(texel, tint, t), 1.0);
    if (style == 2) return vec4(glyphCubes(texel, tint, t, n, v), 1.0);
    if (style == 3) return vec4(flame(texel, tint, t), 0.85);
    if (style == 5) return vec4(crystal(texel, tint, t, facing), 0.85);
    if (style == 6) return vec4(galaxy(texel, tint, t), 1.0);
    if (style == 7) return vec4(hologramRim(texel, tint, t, rim), 0.8);
    if (style == 10) return vec4(tint * 0.85, 0.9);
    if (style == 14) return vec4(circuit(texel, tint, t), 0.9);
    if (style == 17) return vec4(liquid(texel, tint, t), 0.85);
    return vec4(energy(texel, tint, t), 0.9);
}

void main() {
#ifndef UNTEXTURED
    if (texture(Sampler0, texCoord0).a < 0.1) {
        discard;
    }
#endif

    int style = patternCode.x & 31;
    bool rainbow = (patternCode.x & 32) != 0;
    bool opaque = (patternCode.x & 64) != 0;
    float t = GameTime * 1200.0 * (style == 3 ? max(0.05, float(patternCode.y) / 100.0) : 1.0);
    vec3 p = patternPos;
#ifndef UNTEXTURED
    if (patternSource == 0 && textureSize(Sampler0, 0) == ivec2(64))
        p.xy = skinInnerLayer(p.xy);
#endif
    if (style == 2) p /= 2.0;

    vec3 tint = vertexColor.rgb;
    if (rainbow) {
        float hue = hueOf(tint) + viewPos.x * 0.35 + viewPos.y * 0.5 + texCoord0.y * 0.5;
        tint = hsv2rgb(vec3(fract(hue), 0.85, 1.0));
    }

    vec3 v = normalize(-viewPos);
    vec3 n = normalize(cross(dFdx(viewPos), dFdy(viewPos)));
    if (dot(n, v) < 0.0) n = -n;
    float facing = clamp(dot(n, v), 0.0, 1.0);
    float rim = pow(1.0 - facing, 2.2);
    float shade = 0.7 + 0.35 * facing;

    vec4 result;
    if (patternSource == 1) {
        vec3 localNormal = cross(dFdx(p), dFdy(p));
        vec3 weights = pow(abs(localNormal / max(length(localNormal), 1e-12)), vec3(4.0));
        weights /= max(weights.x + weights.y + weights.z, 1e-6);
        result = shadePattern(style, p.zy, tint, t, facing, rim, n, v) * weights.x
               + shadePattern(style, p.xz, tint, t, facing, rim, n, v) * weights.y
               + shadePattern(style, p.xy, tint, t, facing, rim, n, v) * weights.z;
    } else
    result = shadePattern(style, p.xy, tint, t, facing, rim, n, v);

    vec3 rgb = result.rgb;
    if (style != 7) {
        rgb *= shade;
        rgb += mix(tint, vec3(1.0), 0.45) * rim * 0.5;
    }

    fragColor = vec4(rgb, opaque ? 1.0 : result.a * vertexColor.a);
}
