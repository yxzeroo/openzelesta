#version 150

layout(std140) uniform ShaderSkyData {
    vec4 data[8];
};

out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 cameraRay(vec2 uv) {
    float yaw = data[6].x;
    float pitch = data[6].y;
    float cy = cos(yaw);
    float sy = sin(yaw);
    float cp = cos(pitch);
    float sp = sin(pitch);
    vec3 forward = vec3(sy * cp, -sp, cy * cp);
    vec3 right = vec3(-cy, 0.0, sy);
    vec3 up = vec3(sy * sp, cp, cy * sp);
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float lens = tan(radians(clamp(data[6].z, 1.0, 170.0)) * 0.5);
    return normalize(forward + right * uv.x * lens * safeRes.x / safeRes.y + up * uv.y * lens);
}

void main() {
    vec2 safeRes = max(data[0].xy, vec2(1.0));
    float time = data[0].z * data[4].y;
    float alpha = data[0].w;
    vec3 c1 = clamp(data[1].rgb, vec3(0.0), vec3(1.0));
    float scale = clamp(data[4].z, 0.4, 3.0);
    float inten = clamp(data[4].w, 0.1, 1.0);

    vec3 ray = cameraRay(gl_FragCoord.xy / safeRes * 2.0 - 1.0);
    float columns = floor(56.0 * scale);
    float cellAngle = 6.2831853 / columns;
    float az = (atan(ray.z, ray.x) + 3.14159265) / 6.2831853;
    float elevation = asin(clamp(ray.y, -1.0, 1.0));
    vec2 grid = vec2(az * columns, elevation / (cellAngle * 1.35));
    float column = mod(floor(grid.x), columns);
    float row = floor(grid.y);
    vec2 cell = fract(grid);

    float colSeed = hash(vec3(column, 1.0, 7.0));
    float fallSpeed = 5.0 + colSeed * 7.0;
    float trailLength = 14.0 + colSeed * 18.0;
    float drop = fract((-row - time * fallSpeed) / trailLength + colSeed * 13.7);
    float lit = step(0.25, hash(vec3(column, 3.0, floor((row + time * fallSpeed) / 64.0))));
    float trail = pow(drop, 2.2) * lit;

    float glyphTick = floor(time * (1.5 + colSeed * 3.0) + hash(vec3(column, row, 2.0)) * 10.0);
    vec2 margin = step(vec2(0.14, 0.08), cell) * step(cell, vec2(0.86, 0.92));
    vec2 sub = floor((cell - vec2(0.14, 0.08)) / vec2(0.72, 0.84) * vec2(3.0, 5.0));
    float bit = step(0.42, hash(vec3(column * 7.0 + sub.x, row * 11.0 + sub.y, glyphTick)));
    float glyph = bit * margin.x * margin.y;

    float head = smoothstep(0.93, 1.0, drop) * lit;
    float fade = 1.0 - smoothstep(0.82, 0.97, abs(ray.y));
    vec3 col = c1 * 0.015;
    col += c1 * glyph * trail * (0.5 + 1.1 * inten) * fade;
    col += mix(c1, vec3(0.92, 1.0, 0.92), 0.7) * glyph * head * (0.6 + 0.8 * inten) * fade;

    fragColor = vec4(col, alpha);
}
