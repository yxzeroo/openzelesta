#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:chunksection.glsl>
#moj_import <minecraft:projection.glsl>

layout(std140) uniform WindParams {
    vec4 Wind;
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;

vec4 minecraft_sample_lightmap(sampler2D lightMap, ivec2 uv) {
    return texture(lightMap, clamp((uv / 256.0) + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
}

vec3 windOffset(vec3 world, int tag) {
    float t = Wind.x;
    float gust = 1.0;
    if (Wind.w > 0.5) {
        float g = sin(t * 0.21 + world.x * 0.012 + world.z * 0.009) * 0.5 + 0.5;
        gust = 0.65 + 0.9 * g * g;
    }
    if (tag == 254) {
        float a = Wind.y * gust;
        float sx = sin(t * 2.1 + world.x * 0.55 + world.z * 0.35) + 0.35 * sin(t * 4.3 + world.z * 1.3);
        float sz = cos(t * 1.7 + world.z * 0.6 + world.x * 0.25) * 0.7;
        return vec3(sx * 0.065, 0.0, sz * 0.045) * a;
    }
    if (tag == 253) {
        float a = Wind.z * gust;
        float lx = sin(t * 1.6 + world.x * 0.9 + world.y * 0.5);
        float ly = sin(t * 2.3 + world.z * 0.8 + world.x * 0.3) * 0.4;
        float lz = cos(t * 1.4 + world.z * 0.9 + world.y * 0.4);
        return vec3(lx, ly, lz) * 0.03 * a;
    }
    float a = Wind.z * gust;
    return vec3(sin(t * 1.3 + world.y * 0.7 + world.z * 0.4), 0.0, cos(t * 1.1 + world.y * 0.6 + world.x * 0.4)) * 0.045 * a;
}

void main() {
    vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    vec4 color = Color;
    int tag = int(Color.a * 255.0 + 0.5);
    if (tag >= 252 && tag <= 254) {
        color.a = 1.0;
        pos += windOffset(Position + vec3(ChunkPosition), tag);
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = color * minecraft_sample_lightmap(Sampler2, UV2);
    texCoord0 = UV0;
}
