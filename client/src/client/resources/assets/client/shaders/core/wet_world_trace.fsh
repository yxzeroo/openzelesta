#version 150

#moj_import <client:wet_world.glsl>

in vec2 texCoord;
out vec4 fragColor;

float dither(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

vec4 project(vec3 p) {
    vec4 clip = uProjection * vec4(p, 1.0);
    return vec4(clip.xyz / clip.w * 0.5 + 0.5, 1.0 / clip.w);
}

float sceneDepth(vec2 uv) {
    return linearDepth(uv, textureLod(DepthSampler, uv, 0.0).r);
}

vec4 trace(vec3 origin, vec3 ray, float distance) {
    float reach = 72.0;
    vec4 clipOrigin = uProjection * vec4(origin, 1.0);
    vec4 clipRay = uProjection * vec4(ray, 0.0);
    if (clipRay.w < 0.0) reach = min(reach, (clipOrigin.w - 0.06) / -clipRay.w);
    if (reach <= 0.05) return vec4(0.0);

    vec4 a = project(origin);
    vec4 b = project(origin + ray * reach);
    vec2 delta = b.xy - a.xy;
    vec2 limit = (step(vec2(0.0), delta) - a.xy) / (sign(delta) * max(abs(delta), vec2(1e-6)));
    float end = clamp(min(limit.x, limit.y), 0.0, 1.0);
    float pixels = length(delta * end * uScreen.xy);
    if (pixels < 1.5) return vec4(0.0);

    int steps = int(clamp(pixels * 0.34, 6.0, uQuality.x));
    float jitter = dither(gl_FragCoord.xy);
    float last = 0.0;
    float lastW = 1.0 / a.w;
    float bias = 0.02 + distance * 0.0015;

    for (int i = 0; i < steps; i++) {
        float s = end * pow((float(i) + 0.35 + 0.65 * jitter) / float(steps), 1.12);
        vec2 uv = a.xy + delta * s;
        float w = 1.0 / mix(a.w, b.w, s);
        float scene = sceneDepth(uv);
        float thick = 0.45 + 0.03 * w;
        if (scene < max(w, lastW) - bias && scene > min(w, lastW) - thick) {
            float low = last;
            float high = s;
            for (int j = 0; j < int(uQuality.y); j++) {
                float middle = (low + high) * 0.5;
                float depth = sceneDepth(a.xy + delta * middle);
                if (depth < 1.0 / mix(a.w, b.w, middle) - bias * 0.5) high = middle;
                else low = middle;
            }
            vec2 hit = a.xy + delta * high;
            float gap = 1.0 / mix(a.w, b.w, high) - sceneDepth(hit);
            float slack = abs(w - lastW) * exp2(1.0 - uQuality.y) + bias * 2.0 + 0.04 + 0.006 * w;
            if (gap > -slack && gap < slack) {
                return vec4(textureLod(Scene, hit, 0.0).rgb, insideScreen(hit, 0.09));
            }
        }
        last = s;
        lastW = w;
    }
    return vec4(0.0);
}

void main() {
    fragColor = vec4(0.0);
    ivec2 pixel = min(ivec2(gl_FragCoord.xy * uScreen.xy / uScreen.zw), ivec2(uScreen.xy) - 1);
    float depth = texelFetch(DepthSampler, pixel, 0).r;
    if (depth >= SKY_DEPTH) return;

    vec2 uv = (vec2(pixel) + 0.5) / uScreen.xy;
    vec3 position = viewPosition(uv, depth);
    float distance = length(position);
    float clear = 1.0 - fogAmount(distance);
    if (clear < 0.02) return;

    vec3 eye = position / distance;
    Wet wet = wetSurface(position, surfaceNormal(pixel, position));
    vec3 normal = transpose(mat3(uViewRot)) * wet.normal;
    vec3 eyeWorld = mat3(uViewRot) * eye;
    if (reflectance(wet, -eyeWorld) * clear < 0.015) return;

    vec3 ray = reflect(eye, normal);
    vec3 rayWorld = mat3(uViewRot) * ray;
    if (wet.ground > 0.5 && rayWorld.y < 0.01) {
        rayWorld = normalize(vec3(rayWorld.x, 0.01, rayWorld.z));
        ray = transpose(mat3(uViewRot)) * rayWorld;
    }

    vec3 sky = skyGradient(rayWorld, texelFetch(Scene, pixel, 0).rgb);
    vec4 far = uProjection * vec4(ray, 0.0);
    if (far.w > 0.001) {
        vec2 at = far.xy / far.w * 0.5 + 0.5;
        float inside = insideScreen(at, 0.14);
        if (inside > 0.0 && textureLod(DepthSampler, at, 0.0).r >= SKY_DEPTH) {
            sky = mix(sky, textureLod(Scene, at, 0.0).rgb, inside);
        }
    }

    vec4 hit = trace(position + normal * (0.02 + distance * 0.002), ray, distance);
    fragColor = vec4(mix(sky, hit.rgb, hit.a), 0.25 + 0.75 * (1.0 - hit.a));
}
