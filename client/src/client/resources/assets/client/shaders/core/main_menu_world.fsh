#version 150

layout(std140) uniform MainMenuWorldData {
    vec4 data[140];
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

out vec4 fragColor;

#define LETTER_POS 7
#define LETTER_ROT 15
#define SPRITES 39
#define EXTRA 80
#define PASS 88
#define PLAYER 89
#define PLAYER_INFO 137
#define PLAYER_PARTS 12
#define LETTERS 7
#define WEATHER 139
#define DEPTH_RANGE 32.0
#define ANIMATED_WATER_FADE 22.0
#define ANIMATED_WATER_RANGE 30.0
#define WATER_BODY vec3(0.02, 0.10, 0.13)
#define WATER_ABSORPTION vec3(0.42, 0.14, 0.08)

#define S_GRASS_TOP 0
#define S_GRASS_SIDE 1
#define S_DIRT 2
#define S_STONE 3
#define S_SAND 4
#define S_SANDSTONE 5
#define S_SNOW 6
#define S_SNOW_SIDE 7
#define S_OAK_LOG 8
#define S_OAK_TOP 9
#define S_OAK_LEAVES 10
#define S_SPRUCE_LOG 11
#define S_SPRUCE_LEAVES 12
#define S_BIRCH_LOG 13
#define S_BIRCH_LEAVES 14
#define S_CHERRY_LOG 15
#define S_CHERRY_LEAVES 16
#define S_CACTUS 17
#define S_SHORT_GRASS 19
#define S_POPPY 20
#define S_DANDELION 21
#define S_CORNFLOWER 22
#define S_DEAD_BUSH 23
#define S_RED_SAND 24
#define S_TERRACOTTA 25
#define S_ORANGE_TC 26
#define S_YELLOW_TC 27
#define S_WHITE_TC 28
#define S_RED_TC 29
#define S_FERN 30
#define S_CACTUS_TOP 31
#define S_NETHERRACK 32
#define S_CRIMSON_STEM 33
#define S_WART 34
#define S_LAVA 35
#define S_CRIMSON_ROOTS 36
#define S_END_STONE 37
#define S_CHORUS_PLANT 38
#define S_CHORUS_FLOWER 39
#define S_GLOWSTONE 40

#define AIR 0
#define SURFACE 1
#define SUB 2
#define STONE 3
#define LOG 4
#define LEAVES 5
#define WATER 6
#define PLANT 7
#define CACTUS 8
#define CHORUS_FLOWER 9
#define GLOWSTONE 10

#define TREE_NONE 0
#define TREE_OAK 1
#define TREE_SPRUCE 2
#define TREE_BIRCH 3
#define TREE_CHERRY 4
#define TREE_CACTUS 5
#define TREE_CRIMSON 6
#define TREE_CHORUS 7

struct Biome {
    int top;
    int side;
    int sub;
    int tree;
    float treeChance;
    float plantChance;
    float base;
    float amp;
    float water;
    vec3 grassTint;
    vec3 leafTint;
    bool mesa;
};

Biome biome = Biome(0, 0, 0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, vec3(1.0), vec3(1.0), false);
vec3 sunDir = vec3(0.3, 0.6, -0.7);
vec3 sunColor = vec3(1.0);
vec3 ambientColor = vec3(0.2);
vec3 zenithColor = vec3(0.05, 0.08, 0.16);
vec3 horizonColor = vec3(0.2, 0.25, 0.35);
float nightAmount = 0.0;
float sunsetAmount = 0.0;
float topY = 0.0;
float overcast = 0.0;
float wetness = 0.0;
int dimension = 0;
float starAmount = 0.0;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1.0, 0.0)), u.x),
               mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), u.x), u.y);
}

Biome makeBiome(int id) {
    Biome b;
    b.top = S_GRASS_TOP;
    b.side = S_GRASS_SIDE;
    b.sub = S_DIRT;
    b.tree = TREE_OAK;
    b.treeChance = 0.2;
    b.plantChance = 0.35;
    b.base = 8.0;
    b.amp = 4.0;
    b.water = 5.0;
    b.grassTint = vec3(0.57, 0.74, 0.35);
    b.leafTint = vec3(0.47, 0.67, 0.19);
    b.mesa = false;
    if (id == 1) {
        b.tree = TREE_BIRCH;
        b.treeChance = 0.55;
        b.plantChance = 0.28;
        b.amp = 5.0;
        b.water = 3.0;
        b.grassTint = vec3(0.53, 0.73, 0.33);
        b.leafTint = vec3(0.50, 0.65, 0.33);
    } else if (id == 2) {
        b.tree = TREE_CHERRY;
        b.treeChance = 0.4;
        b.plantChance = 0.3;
        b.base = 10.0;
        b.amp = 8.0;
        b.water = 3.0;
        b.grassTint = vec3(0.47, 0.80, 0.35);
    } else if (id == 3) {
        b.top = S_SNOW;
        b.side = S_SNOW_SIDE;
        b.tree = TREE_SPRUCE;
        b.treeChance = 0.5;
        b.plantChance = 0.12;
        b.amp = 7.0;
        b.water = 3.0;
        b.grassTint = vec3(0.50, 0.71, 0.58);
        b.leafTint = vec3(0.38, 0.60, 0.38);
    } else if (id == 4) {
        b.top = S_SAND;
        b.side = S_SAND;
        b.sub = S_SANDSTONE;
        b.tree = TREE_CACTUS;
        b.treeChance = 0.12;
        b.plantChance = 0.05;
        b.amp = 3.5;
        b.water = -100.0;
    } else if (id == 5) {
        b.top = S_RED_SAND;
        b.side = S_TERRACOTTA;
        b.sub = S_TERRACOTTA;
        b.tree = TREE_NONE;
        b.plantChance = 0.04;
        b.base = 6.0;
        b.amp = 16.0;
        b.water = -100.0;
        b.mesa = true;
    } else if (id == 6) {
        b.treeChance = 0.38;
        b.plantChance = 0.4;
        b.base = 7.0;
        b.amp = 3.0;
        b.water = 6.0;
        b.grassTint = vec3(0.42, 0.48, 0.25);
        b.leafTint = vec3(0.35, 0.42, 0.15);
    } else if (id == 7) {
        b.top = S_NETHERRACK;
        b.side = S_NETHERRACK;
        b.sub = S_NETHERRACK;
        b.tree = TREE_CRIMSON;
        b.treeChance = 0.3;
        b.plantChance = 0.35;
        b.base = 7.0;
        b.amp = 5.0;
        b.water = 6.0;
        b.leafTint = vec3(1.0);
    } else if (id == 8) {
        b.top = S_END_STONE;
        b.side = S_END_STONE;
        b.sub = S_END_STONE;
        b.tree = TREE_CHORUS;
        b.treeChance = 0.3;
        b.plantChance = 0.0;
        b.amp = 3.0;
        b.water = -100.0;
    } else if (id == 9) {
        b.treeChance = 0.26;
        b.plantChance = 0.3;
    }
    return b;
}

vec3 ink(vec3 c, float k) {
    return vec3(dot(c, vec3(0.299, 0.587, 0.114)) * k);
}

int bareBranch(vec2 cellId, vec2 d, float dy, float trunkHeight) {
    for (int k = 0; k < 4; k++) {
        vec2 dir = k == 0 ? vec2(1.0, 0.0) : (k == 1 ? vec2(-1.0, 0.0) : (k == 2 ? vec2(0.0, 1.0) : vec2(0.0, -1.0)));
        if (hash12(cellId * 2.3 + float(k) * 5.1) > 0.6) continue;
        float start = trunkHeight - 2.0 + floor(hash12(cellId * 1.9 + float(k)) * 2.0);
        if (d == dir && dy == start) return LOG;
        if (d == dir * 2.0 && dy == start + 1.0) return LOG;
    }
    return AIR;
}

float rawHeight(vec2 c) {
    float hill = clamp((-c.y - 18.0) / 16.0, 0.0, 1.0);
    float hillFactor = hill * hill * (3.0 - 2.0 * hill);
    float n = valueNoise(c * 0.035) * 0.7 + valueNoise(c * 0.09 + 17.0) * 0.3;
    if (dimension == 1) {
        float valley = (n - 0.5) * 2.0 * biome.amp * 0.55 * hillFactor;
        float pool = sin(c.x * 0.14) * cos(c.y * 0.14);
        if (pool < -0.32 && c.y < -12.0) {
            valley -= 2.0;
        }
        return floor(biome.base + valley);
    }
    if (biome.mesa) {
        float plateau = smoothstep(0.42, 0.5, n);
        return floor(biome.base + (plateau * biome.amp + (n - 0.5) * 4.0) * 0.55 * hillFactor);
    }
    return floor(biome.base + (n - 0.5) * 2.0 * biome.amp * 0.55 * hillFactor);
}

float heightAt(vec2 c) {
    vec4 stage = data[EXTRA + 1];
    vec2 outside = max(abs(c + 0.5 - stage.xz) - vec2(stage.y + 1.0, 3.0), 0.0);
    float weight = 1.0 - smoothstep(0.0, 10.0, length(outside));
    return floor(mix(rawHeight(c), stage.w, weight) + 0.5);
}

float treeRadius() {
    if (biome.tree == TREE_CHERRY) return 3.0;
    if (biome.tree == TREE_CACTUS) return 1.0;
    return 2.0;
}

int chorusAt(vec2 cellId, vec2 d, float dy, float trunkHeight) {
    if (d.x == 0.0 && d.y == 0.0) return dy == trunkHeight + 1.0 ? CHORUS_FLOWER : AIR;
    for (int k = 0; k < 4; k++) {
        vec2 dir = k == 0 ? vec2(1.0, 0.0) : (k == 1 ? vec2(-1.0, 0.0) : (k == 2 ? vec2(0.0, 1.0) : vec2(0.0, -1.0)));
        if (hash12(cellId * 3.1 + float(k) * 7.7) > 0.6) continue;
        float rise = 1.0 + floor(hash12(cellId + float(k) * 2.3) * 3.0);
        float start = 2.0 + floor(hash12(cellId * 1.7 + float(k)) * (trunkHeight - 2.0));
        if (d == dir) {
            if (dy == start) return LOG;
        } else if (d == dir * 2.0) {
            if (dy >= start && dy <= start + rise) return LOG;
            if (dy == start + rise + 1.0) return CHORUS_FLOWER;
        }
    }
    return AIR;
}

bool onSlope(vec2 trunk, float ground, float radius) {
    for (int i = 0; i < 4; i++) {
        vec2 corner = trunk + radius * vec2(i < 2 ? -1.0 : 1.0, mod(float(i), 2.0) == 0.0 ? -1.0 : 1.0);
        if (abs(heightAt(corner) - ground) > 1.0) return true;
    }
    return false;
}

int treeAt(vec3 v, out bool isTrunk) {
    isTrunk = false;
    if (biome.tree == TREE_NONE) return AIR;
    if (biome.tree == TREE_CHERRY) {
        vec2 fTrunk = vec2(31.0, -15.0);
        vec2 fd = v.xz - fTrunk;
        vec2 fad = abs(fd);
        float fcheb = max(fad.x, fad.y);
        if (fcheb <= 3.0) {
            float fground = heightAt(fTrunk);
            float fdy = v.y - fground;
            float fTrunkHeight = 5.0;
            if (fd.x == 0.0 && fd.y == 0.0 && fdy >= 1.0 && fdy <= fTrunkHeight) {
                isTrunk = true;
                return LOG;
            }
            float flayer = v.y - (fground + fTrunkHeight);
            if (flayer >= -1.0 && flayer <= 0.0) {
                if (fad.x + fad.y <= 4.0 && fcheb <= 3.0) return LEAVES;
            } else if (flayer == 1.0 && fad.x + fad.y <= 3.0 && fcheb <= 2.0) {
                return LEAVES;
            } else if (flayer == -2.0 && fcheb == 3.0 && fad.x + fad.y <= 4.0) {
                return LEAVES;
            }
        }
    }
    float radius = treeRadius();
    float cell = radius * 2.0 + 2.0;
    vec2 cellId = floor(v.xz / cell);
    if (hash12(cellId * 1.37 + 11.0) > biome.treeChance) return AIR;
    vec2 trunk = cellId * cell + radius + floor(vec2(hash12(cellId + 5.3), hash12(cellId + 9.1)) * 2.0);
    float clearing = trunk.y - data[6].w;
    if (clearing > -20.0 && clearing < 4.0) return AIR;
    vec2 d = v.xz - trunk;
    vec2 ad = abs(d);
    float cheb = max(ad.x, ad.y);
    if (cheb > radius) return AIR;
    float ground = heightAt(trunk);
    if (ground <= biome.water) return AIR;
    float dy = v.y - ground;
    if (dy < 1.0) return AIR;
    if (onSlope(trunk, ground, radius)) return AIR;
    float variant = hash12(cellId + 2.7);
    float trunkHeight;
    if (biome.tree == TREE_CACTUS) trunkHeight = 1.0 + floor(variant * 3.0);
    else if (biome.tree == TREE_CHORUS) trunkHeight = 3.0 + floor(variant * 4.0);
    else if (biome.tree == TREE_BIRCH) trunkHeight = 5.0 + floor(variant * 3.0);
    else if (biome.tree == TREE_SPRUCE) trunkHeight = 6.0 + floor(variant * 3.0);
    else trunkHeight = 4.0 + floor(variant * 2.0);
    if (d.x == 0.0 && d.y == 0.0 && dy <= trunkHeight) {
        isTrunk = true;
        return biome.tree == TREE_CACTUS ? CACTUS : LOG;
    }
    if (biome.tree == TREE_CACTUS) return AIR;
    if (biome.tree == TREE_CHORUS) return chorusAt(cellId, d, dy, trunkHeight);
    if (dimension == 3 && variant < 0.3) return bareBranch(cellId, d, dy, trunkHeight);
    float layer = v.y - (ground + trunkHeight);
    float cut = hash13(v + 0.5);
    if (biome.tree == TREE_SPRUCE) {
        float k = -layer + 1.0;
        if (k < 0.0 || k > trunkHeight - 2.0) return AIR;
        float r = k == 0.0 ? 0.0 : (mod(k, 2.0) == 1.0 ? 1.0 : 2.0);
        if (k <= 2.0) r = min(r, 1.0);
        if (cheb > r) return AIR;
        if (r == 2.0 && ad.x == 2.0 && ad.y == 2.0) return AIR;
        return LEAVES;
    }
    if (biome.tree == TREE_CHERRY) {
        if (layer >= -1.0 && layer <= 0.0) {
            if (ad.x + ad.y > 4.0 || cheb > 3.0) return AIR;
            if (cheb == 3.0 && cut < 0.35) return AIR;
            return LEAVES;
        }
        if (layer == 1.0 && ad.x + ad.y <= 3.0 && cheb <= 2.0) return LEAVES;
        if (layer == -2.0 && cheb == 3.0 && ad.x + ad.y <= 4.0 && cut < 0.3) return LEAVES;
        return AIR;
    }
    if (layer >= -2.0 && layer <= -1.0) {
        if (cheb > 2.0) return AIR;
        if (ad.x == 2.0 && ad.y == 2.0 && cut < 0.5) return AIR;
        return LEAVES;
    }
    if (layer == 0.0) {
        if (cheb > 1.0) return AIR;
        if (ad.x == 1.0 && ad.y == 1.0 && cut < 0.5) return AIR;
        return LEAVES;
    }
    if (layer == 1.0 && ad.x + ad.y <= 1.0) return LEAVES;
    return AIR;
}

int blockAt(vec3 v, float h) {
    if (v.y <= h) {
        if (v.y == h) return SURFACE;
        if (v.y >= h - 3.0) return SUB;
        return STONE;
    }
    if (dimension == 1) {
        float ceiling = 31.0 - floor(pow(valueNoise(v.xz * 0.11 + 5.0), 2.0) * 7.0);
        if (v.y >= ceiling) {
            bool glowing = v.y < ceiling + 2.0 && hash12(floor(v.xz / 3.0) + 7.0) < 0.25 && hash12(v.xz * 1.3) < 0.8;
            return glowing ? GLOWSTONE : STONE;
        }
    }
    bool trunk;
    int tree = treeAt(v, trunk);
    if (tree != AIR) return tree;
    if (v.y <= biome.water) return WATER;
    vec4 stage = data[EXTRA + 1];
    bool underLetters = abs(v.z + 0.5 - stage.z) < 3.0 && abs(v.x + 0.5 - stage.x) < stage.y + 1.5;
    if (v.y == h + 1.0 && h > biome.water && !underLetters && hash12(v.xz * 0.917 + 3.1) < biome.plantChance) return PLANT;
    return AIR;
}

int mesaBand(float y) {
    int band = int(mod(y + 40.0, 7.0));
    if (band == 0) return S_ORANGE_TC;
    if (band == 1) return S_TERRACOTTA;
    if (band == 2) return S_YELLOW_TC;
    if (band == 3) return S_WHITE_TC;
    if (band == 4) return S_RED_TC;
    if (band == 5) return S_ORANGE_TC;
    return S_TERRACOTTA;
}

int plantSprite(vec3 v, out bool tinted) {
    float pick = hash12(v.xz * 1.731 + 7.7);
    tinted = false;
    if (dimension == 1) return S_CRIMSON_ROOTS;
    if (dimension == 3) return pick < 0.35 ? S_FERN : S_SHORT_GRASS;
    if (biome.top == S_SAND || biome.mesa) return S_DEAD_BUSH;
    if (biome.top == S_SNOW) {
        tinted = true;
        return S_FERN;
    }
    if (pick < 0.12) return S_POPPY;
    if (pick < 0.24) return S_DANDELION;
    if (pick < 0.30) return S_CORNFLOWER;
    tinted = true;
    return pick < 0.45 ? S_FERN : S_SHORT_GRASS;
}

int faceSprite(int block, vec3 n, vec3 v, out vec3 tint) {
    tint = vec3(1.0);
    bool up = n.y > 0.5;
    bool down = n.y < -0.5;
    if (block == SURFACE) {
        if (up) {
            if (biome.top == S_GRASS_TOP) tint = biome.grassTint;
            return biome.top;
        }
        if (down) return biome.sub;
        return biome.mesa ? mesaBand(v.y) : biome.side;
    }
    if (block == SUB) return biome.mesa ? mesaBand(v.y) : biome.sub;
    if (block == STONE) return dimension != 0 ? biome.sub : (biome.mesa ? mesaBand(v.y) : (biome.top == S_SAND ? S_SANDSTONE : S_STONE));
    if (block == CACTUS) return up || down ? S_CACTUS_TOP : S_CACTUS;
    if (block == LOG) {
        if (biome.tree == TREE_SPRUCE) return S_SPRUCE_LOG;
        if (biome.tree == TREE_BIRCH) return S_BIRCH_LOG;
        if (biome.tree == TREE_CHERRY) return S_CHERRY_LOG;
        if (biome.tree == TREE_CRIMSON) return S_CRIMSON_STEM;
        if (biome.tree == TREE_CHORUS) return S_CHORUS_PLANT;
        return up || down ? S_OAK_TOP : S_OAK_LOG;
    }
    if (block == CHORUS_FLOWER) return S_CHORUS_FLOWER;
    if (block == GLOWSTONE) return S_GLOWSTONE;
    if (block == LEAVES) {
        if (biome.tree == TREE_CHERRY) return S_CHERRY_LEAVES;
        if (biome.tree == TREE_CRIMSON) return S_WART;
        tint = biome.leafTint;
        if (biome.tree == TREE_SPRUCE) return S_SPRUCE_LEAVES;
        if (biome.tree == TREE_BIRCH) return S_BIRCH_LEAVES;
        return S_OAK_LEAVES;
    }
    return S_STONE;
}

vec4 sprite(int id, vec2 uv, float lod) {
    vec4 rect = data[SPRITES + id];
    vec2 texel = (floor(clamp(uv, 0.0, 0.9999) * 16.0) + 0.5) / 16.0;
    return textureLod(Sampler0, mix(rect.xy, rect.zw, texel), lod);
}

vec2 faceUv(vec3 p, vec3 n) {
    vec3 f = fract(p);
    if (abs(n.y) > 0.5) return f.xz;
    if (abs(n.x) > 0.5) return vec2(f.z, 1.0 - f.y);
    return vec2(f.x, 1.0 - f.y);
}

void updateLighting() {
    nightAmount = data[3].w;
    sunsetAmount = data[4].y;
    float day = clamp(1.0 - nightAmount - sunsetAmount, 0.0, 1.0);
    vec3 rawSunDir = data[3].xyz;
    sunDir = normalize(dot(rawSunDir, rawSunDir) > 1.0e-8 ? rawSunDir : vec3(0.3, 0.6, -0.7));
    sunColor = vec3(1.0, 0.95, 0.85) * 1.05 * day + vec3(1.25, 0.72, 0.38) * sunsetAmount + vec3(0.40, 0.48, 0.70) * nightAmount;
    ambientColor = vec3(0.55, 0.62, 0.75) * day + vec3(0.55, 0.45, 0.48) * sunsetAmount + vec3(0.14, 0.17, 0.28) * nightAmount;
    zenithColor = vec3(0.22, 0.45, 0.95) * day + vec3(0.32, 0.36, 0.60) * sunsetAmount + vec3(0.01, 0.015, 0.05) * nightAmount;
    horizonColor = vec3(0.60, 0.77, 1.0) * day + vec3(1.0, 0.66, 0.42) * sunsetAmount + vec3(0.05, 0.07, 0.14) * nightAmount;
    starAmount = nightAmount;
    if (dimension == 1) {
        nightAmount = 0.0;
        sunsetAmount = 0.0;
        sunColor = vec3(0.30, 0.13, 0.07);
        ambientColor = vec3(0.30, 0.17, 0.15);
        zenithColor = vec3(0.07, 0.012, 0.008);
        horizonColor = vec3(0.17, 0.035, 0.018);
        overcast = 0.0;
        wetness = 0.0;
        return;
    }
    if (dimension == 2) {
        starAmount = 1.0;
        nightAmount = 0.0;
        sunsetAmount = 0.0;
        sunColor = vec3(0.8, 0.75, 1.0) * 0.7;
        ambientColor = vec3(0.50, 0.46, 0.66);
        zenithColor = vec3(0.02, 0.0, 0.05);
        horizonColor = vec3(0.12, 0.07, 0.20);
        overcast = 0.0;
        wetness = 0.0;
        return;
    }
    int weather = int(data[WEATHER].x + 0.5);
    overcast = weather == 1 ? 0.7 : (weather == 2 ? 1.0 : (weather == 3 ? 0.35 : 0.0));
    wetness = max(data[WEATHER].y, weather == 1 || weather == 2 ? 0.6 : 0.0);
    if (dimension == 3) {
        starAmount = 1.0 - 0.8 * overcast;
        nightAmount = 0.0;
        sunsetAmount = 0.0;
        sunColor = vec3(1.0, 1.04, 1.15) * (1.0 - 0.6 * overcast);
        ambientColor = vec3(0.2, 0.21, 0.24);
        zenithColor = vec3(0.004, 0.005, 0.01);
        horizonColor = vec3(0.085, 0.088, 0.1);
        return;
    }
    vec3 gray = vec3(0.50, 0.53, 0.58) * day + vec3(0.45, 0.38, 0.40) * sunsetAmount + vec3(0.03, 0.035, 0.05) * nightAmount;
    sunColor *= 1.0 - 0.75 * overcast;
    ambientColor = mix(ambientColor, gray * 1.05, overcast * 0.6);
    zenithColor = mix(zenithColor, gray * 0.85, overcast * 0.85);
    horizonColor = mix(horizonColor, gray, overcast * 0.85);
}

vec3 sky(vec3 rd, vec3 ro, bool withClouds) {
    float y = rd.y;
    vec3 col = mix(horizonColor, zenithColor, pow(clamp(y, 0.0, 1.0), 0.5));
    if (y < 0.0) col = mix(horizonColor, horizonColor * 0.55, clamp(-y * 3.0, 0.0, 1.0));
    float sd = max(dot(rd, sunDir), 0.0);
    vec3 disc = abs(rd - sunDir);
    float square = step(max(disc.x, max(disc.y, disc.z)), 0.045);
    if (dimension == 0) {
        col += sunColor * (square * (2.5 - nightAmount * 1.2) + pow(sd, 10.0) * 0.35 + pow(sd, 3.0) * 0.12 * sunsetAmount);
    }
    if (dimension == 3) {
        vec2 face = rd.xy / max(-rd.z, 0.001) - sunDir.xy / -sunDir.z;
        float box = rd.z < 0.0 ? max(abs(face.x), abs(face.y)) : 1.0;
        float disc = 1.0 - smoothstep(0.052, 0.056, box);
        float crater = 0.62 + 0.38 * fract(sin(dot(floor(face * 78.0), vec2(12.9898, 78.233))) * 43758.5453);
        col += vec3(0.96, 0.97, 1.0) * disc * 1.05 * crater * starAmount;
        col += vec3(0.72, 0.78, 0.9) * (pow(sd, 160.0) * 0.5 + pow(sd, 18.0) * 0.12 + pow(sd, 4.0) * 0.035) * starAmount;
    }
    if (starAmount > 0.01 && y > 0.0) {
        vec3 cell = floor(rd * 220.0);
        float star = step(dimension == 3 ? 0.996 : 0.9975, hash13(cell));
        col += vec3(star) * starAmount * clamp(y * 4.0, 0.0, 1.0) * (0.5 + 0.5 * hash13(cell + 3.0));
        if (dimension == 3) {
            vec3 big = floor(rd * 150.0);
            col += vec3(0.86, 0.9, 1.0) * step(0.9994, hash13(big + 11.0)) * starAmount * clamp(y * 3.0, 0.0, 1.0) * 1.3;
        }
    }
    if (withClouds && y > 0.0 && dimension == 0) {
        float t = (72.0 - ro.y) / y;
        vec2 p = ro.xz + rd.xz * t;
        vec2 cell = floor(p / 12.0);
        float cloud = step(0.6 - 0.35 * overcast, valueNoise(cell * 0.35));
        float fade = exp(-t * 0.004);
        vec3 cloudColor = mix(vec3(1.0), horizonColor * 1.1, 0.35) * (0.75 + 0.25 * (1.0 - nightAmount)) * (1.0 - 0.45 * overcast);
        col = mix(col, cloudColor * (nightAmount > 0.5 ? 0.25 : 1.0), cloud * fade * 0.85);
    }
    return col;
}

float shadowRay(vec3 ro) {
    if (data[4].w < 0.5) return 1.0;
    vec3 rd = sunDir;
    if (rd.y <= 0.02) return 0.4;
    vec3 cellPos = floor(ro);
    vec3 stepDir = sign(rd);
    vec3 tDelta = abs(1.0 / rd);
    vec3 tMax = (stepDir * (cellPos - ro) + stepDir * 0.5 + 0.5) * tDelta;
    float light = 1.0;
    for (int i = 0; i < 40; i++) {
        if (tMax.x < tMax.y && tMax.x < tMax.z) {
            cellPos.x += stepDir.x;
            tMax.x += tDelta.x;
        } else if (tMax.y < tMax.z) {
            cellPos.y += stepDir.y;
            tMax.y += tDelta.y;
        } else {
            cellPos.z += stepDir.z;
            tMax.z += tDelta.z;
        }
        if (cellPos.y > topY) break;
        int block = blockAt(cellPos, heightAt(cellPos.xz));
        if (block == LEAVES) {
            light *= 0.55;
        } else if (block != AIR && block != WATER && block != PLANT) {
            return 0.0;
        }
        if (light < 0.1) return 0.0;
    }
    return light;
}

vec3 lit(vec3 albedo, vec3 n, vec3 p, bool foliage) {
    float face = n.y > 0.5 ? 1.0 : (n.y < -0.5 ? 0.5 : (abs(n.x) > 0.5 ? 0.6 : 0.8));
    float diffuse = foliage ? 0.75 : max(dot(n, sunDir), 0.0);
    float shade = diffuse > 0.0 ? shadowRay(p + n * 0.003 + vec3(0.0, foliage ? 0.3 : 0.0, 0.0)) : 0.0;
    vec3 lavaGlow = dimension == 1 ? vec3(1.0, 0.38, 0.1) * 1.3 * exp(-max(p.y - biome.water - 1.0, 0.0) * 0.45) * (0.35 + 0.65 * face) : vec3(0.0);
    return albedo * (ambientColor * (0.45 + 0.55 * face) + sunColor * diffuse * shade * 0.85 + lavaGlow);
}

bool plantHit(vec3 o, vec3 rd, float tEnter, float tExit, out vec2 uv, out float tHit) {
    float best = 1e9;
    float t1 = (o.z - o.x) / (rd.x - rd.z);
    float t2 = (1.0 - o.x - o.z) / (rd.x + rd.z);
    bool found = false;
    for (int k = 0; k < 2; k++) {
        float t = k == 0 ? min(t1, t2) : max(t1, t2);
        if (t < tEnter - 0.001 || t > tExit + 0.001 || t >= best) continue;
        vec3 p = o + rd * t;
        if (p.y < 0.0 || p.y >= 1.0 || p.x < 0.0 || p.x > 1.0 || p.z < 0.0 || p.z > 1.0) continue;
        uv = vec2(p.x, 1.0 - p.y);
        best = t;
        found = true;
        break;
    }
    tHit = best;
    return found;
}

vec3 wetSurface(vec3 color, vec3 n, vec3 p, vec3 rd, vec3 cell) {
    if (n.y < 0.5) return color * (1.0 - 0.2 * wetness);
    float puddle = smoothstep(0.45, 0.62, valueNoise(cell.xz * 0.23 + 4.0));
    float gloss = wetness * mix(0.5, 1.0, puddle);
    vec3 refl = reflect(rd, n);
    float fresnel = 0.04 + 0.96 * pow(1.0 - abs(rd.y), 5.0);
    vec3 mirrored = sky(refl, p, true) + sunColor * pow(max(dot(refl, sunDir), 0.0), 90.0) * 2.0;
    return mix(color * (1.0 - 0.4 * gloss), mirrored, gloss * (0.15 + 0.65 * fresnel) * (0.45 + 0.55 * puddle));
}

vec3 terrain(vec3 ro, vec3 rd, float pixelSpread, out float sceneDist) {
    sceneDist = 1e4;
    vec3 skyCol = sky(rd, ro, true);
    float maxDist = 150.0;
    int steps = int(data[2].w);
    float tOffset = 0.0;
    vec3 start = ro;
    if (start.y > topY) {
        if (rd.y >= 0.0) return skyCol;
        tOffset = (start.y - topY) / -rd.y;
        start += rd * tOffset;
    }
    vec3 cellPos = floor(start);
    vec3 stepDir = sign(rd);
    vec3 tDelta = abs(1.0 / rd);
    vec3 tMax = (stepDir * (cellPos - start) + stepDir * 0.5 + 0.5) * tDelta;
    vec3 normal = vec3(0.0, 1.0, 0.0);
    float t = 0.0;
    float columnKey = 1e9;
    float columnHeight = 0.0;
    float waterT = -1.0;
    vec3 waterColor = vec3(0.0);
    vec3 color = vec3(0.0);
    bool hit = false;
    for (int i = 0; i < 320; i++) {
        if (i >= steps) break;
        float key = cellPos.x * 4096.0 + cellPos.z;
        if (key != columnKey) {
            columnKey = key;
            columnHeight = heightAt(cellPos.xz);
        }
        int block = blockAt(cellPos, columnHeight);
        float tExit = min(tMax.x, min(tMax.y, tMax.z));
        if (block != AIR) {
            vec3 p = start + rd * t;
            float dist = t + tOffset;
            float lod = clamp(log2(max(dist * pixelSpread * 16.0, 1.0)), 0.0, 4.0);
            if (block == WATER) {
                if (waterT < 0.0) {
                    waterT = t;
                    if (dimension == 1) {
                        waterColor = sprite(S_LAVA, fract(p.xz), lod).rgb * 1.7;
                    } else {
                        vec3 refl = sky(reflect(rd, vec3(0.0, 1.0, 0.0)), p, true);
                        float fresnel = 0.02 + 0.98 * pow(1.0 - abs(rd.y), 5.0);
                        vec3 body = dimension == 3 ? vec3(0.012, 0.013, 0.016) : WATER_BODY * (ambientColor + sunColor * 0.6);
                        waterColor = mix(body, refl, fresnel * smoothstep(ANIMATED_WATER_FADE, ANIMATED_WATER_RANGE, dist));
                    }
                }
            } else if (block == PLANT) {
                vec2 uv;
                float tHit;
                if (plantHit(start - cellPos, rd, t, tExit, uv, tHit)) {
                    bool tinted;
                    int id = plantSprite(cellPos, tinted);
                    vec4 tex = sprite(id, uv, lod);
                    if (tex.a > 0.5) {
                        t = tHit;
                        vec3 plantAlbedo = dimension == 3 ? ink(tex.rgb, 0.22) : tex.rgb * (tinted ? biome.grassTint : vec3(1.0));
                        color = lit(plantAlbedo, vec3(0.0, 1.0, 0.0), start + rd * t, true);
                        hit = true;
                        break;
                    }
                }
            } else {
                vec3 tint;
                int id = faceSprite(block, normal, cellPos, tint);
                vec4 tex = sprite(id, faceUv(p, normal), lod);
                if (block != LEAVES || tex.a > 0.5) {
                    vec3 albedo = tex.rgb * tint;
                    if (dimension == 1 && (block == SURFACE || block == SUB || block == STONE)) {
                        albedo *= 0.78 + 0.32 * hash13(cellPos * 0.731);
                    }
                    if (dimension == 3) {
                        float k = block == SURFACE ? (normal.y > 0.5 ? 0.24 : 0.17) : (block == LOG ? 0.12 : (block == LEAVES ? 0.18 : 0.14));
                        albedo = ink(tex.rgb, k) * (0.85 + 0.3 * hash13(cellPos * 0.613));
                    }
                    color = block == GLOWSTONE ? tex.rgb * 1.8 : lit(albedo, normal, p, false);
                    if (wetness > 0.0 && block != LEAVES) {
                        color = wetSurface(color, normal, p, rd, cellPos);
                    }
                    hit = true;
                    break;
                }
            }
        }
        if (tMax.x < tMax.y && tMax.x < tMax.z) {
            cellPos.x += stepDir.x;
            t = tMax.x;
            tMax.x += tDelta.x;
            normal = vec3(-stepDir.x, 0.0, 0.0);
        } else if (tMax.y < tMax.z) {
            cellPos.y += stepDir.y;
            t = tMax.y;
            tMax.y += tDelta.y;
            normal = vec3(0.0, -stepDir.y, 0.0);
        } else {
            cellPos.z += stepDir.z;
            t = tMax.z;
            tMax.z += tDelta.z;
            normal = vec3(0.0, 0.0, -stepDir.z);
        }
        if (t + tOffset > maxDist) break;
        if (cellPos.y > topY && rd.y > 0.0) break;
    }
    float dist = hit ? t + tOffset : maxDist;
    if (waterT >= 0.0) {
        float depth = hit ? t - waterT : 12.0;
        vec3 under = hit ? color * exp(-depth * WATER_ABSORPTION) : waterColor;
        color = dimension == 1 ? waterColor : mix(under, waterColor, 1.0 - exp(-depth * 0.32));
        dist = waterT + tOffset;
        hit = true;
    }
    if (!hit) {
        return skyCol;
    }
    float fogDensity = data[4].x;
    float fog = 1.0 - exp(-dist * (0.001 + fogDensity * 0.012 + (dimension == 1 ? 0.012 : 0.0)));
    fog = max(fog, smoothstep(maxDist * 0.6, maxDist, dist));
    vec3 fogColor = sky(normalize(vec3(rd.x, max(rd.y, 0.02), rd.z)), ro, false);
    fogColor += sunColor * pow(max(dot(rd, sunDir), 0.0), 6.0) * 0.35 * (sunsetAmount + 0.3);
    sceneDist = dist;
    return mix(color, fogColor, clamp(fog, 0.0, 1.0));
}

float segment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h);
}

float arc(vec2 p, vec2 c, float r, float a0, float a1) {
    vec2 q = p - c;
    if (mod(atan(q.y, q.x) - a0, 6.2831853) <= a1 - a0) return abs(length(q) - r);
    vec2 e0 = c + r * vec2(cos(a0), sin(a0));
    vec2 e1 = c + r * vec2(cos(a1), sin(a1));
    return min(length(p - e0), length(p - e1));
}

float glyph(int id, vec2 p) {
    if (id == 0) {
        float d = segment(p, vec2(-0.38, 0.68), vec2(0.38, 0.68));
        d = min(d, segment(p, vec2(0.38, 0.68), vec2(-0.38, -0.68)));
        return min(d, segment(p, vec2(-0.38, -0.68), vec2(0.38, -0.68)));
    }
    if (id == 1 || id == 3) {
        float d = segment(p, vec2(-0.34, -0.68), vec2(-0.34, 0.68));
        d = min(d, segment(p, vec2(-0.34, 0.68), vec2(0.34, 0.68)));
        d = min(d, segment(p, vec2(-0.34, 0.0), vec2(0.22, 0.0)));
        return min(d, segment(p, vec2(-0.34, -0.68), vec2(0.34, -0.68)));
    }
    if (id == 2) {
        float d = segment(p, vec2(-0.3, -0.68), vec2(-0.3, 0.68));
        return min(d, segment(p, vec2(-0.3, -0.68), vec2(0.32, -0.68)));
    }
    if (id == 5) {
        float d = segment(p, vec2(-0.4, 0.68), vec2(0.4, 0.68));
        return min(d, segment(p, vec2(0.0, 0.68), vec2(0.0, -0.68)));
    }
    if (id == 6) {
        float d = segment(p, vec2(-0.42, -0.68), vec2(0.0, 0.68));
        d = min(d, segment(p, vec2(0.0, 0.68), vec2(0.42, -0.68)));
        return min(d, segment(p, vec2(-0.25, -0.18), vec2(0.25, -0.18)));
    }
    float d = arc(p, vec2(0.0, 0.34), 0.34, 0.45, 4.712389);
    return min(d, arc(p, vec2(0.0, -0.34), 0.34, 3.6, 7.853982));
}

vec3 letterLocal(int index, vec3 p) {
    vec4 pos = data[LETTER_POS + index];
    vec3 q = p - pos.xyz;
    int r = LETTER_ROT + index * 3;
    return vec3(dot(data[r].xyz, q), dot(data[r + 1].xyz, q), dot(data[r + 2].xyz, q)) / pos.w;
}

float letterDistance(int index, vec3 p) {
    vec3 local = letterLocal(index, p);
    float stroke = glyph(index, local.xy) - 0.14;
    vec2 w = vec2(stroke + 0.05, abs(local.z) - 0.2 + 0.05);
    return (min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - 0.05) * data[LETTER_POS + index].w;
}

float lettersMap(vec3 p, int mask, out int which) {
    float best = 1e9;
    which = -1;
    for (int i = 0; i < LETTERS; i++) {
        if ((mask & (1 << i)) == 0) continue;
        float d = letterDistance(i, p);
        if (d < best) {
            best = d;
            which = i;
        }
    }
    return best;
}

vec3 lettersNormal(vec3 p, int mask) {
    const vec2 k = vec2(1.0, -1.0);
    const float e = 0.002;
    int w;
    return normalize(k.xyy * lettersMap(p + k.xyy * e, mask, w)
                   + k.yyx * lettersMap(p + k.yyx * e, mask, w)
                   + k.yxy * lettersMap(p + k.yxy * e, mask, w)
                   + k.xxx * lettersMap(p + k.xxx * e, mask, w));
}

int raySpheres(vec3 ro, vec3 rd, float tMaxLimit, out float tNear, out float tFar) {
    int mask = 0;
    tNear = 1e9;
    tFar = 0.0;
    for (int i = 0; i < LETTERS; i++) {
        vec4 pos = data[LETTER_POS + i];
        vec3 oc = ro - pos.xyz;
        float b = dot(oc, rd);
        float c = dot(oc, oc) - pos.w * pos.w * 1.1;
        float h = b * b - c;
        if (h <= 0.0) continue;
        h = sqrt(h);
        if (-b + h <= 0.0 || -b - h > tMaxLimit) continue;
        mask |= 1 << i;
        tNear = min(tNear, max(-b - h, 0.0));
        tFar = max(tFar, -b + h);
    }
    return mask;
}

void playerPart(int k, bool slim, out vec3 boxMin, out vec3 boxMax, out vec2 uvOrigin, out vec3 size) {
    float arm = slim ? 1.5 : 2.0;
    if (k == 0) {
        boxMin = vec3(-4.0, 0.0, -4.0);
        boxMax = vec3(4.0, 8.0, 4.0);
        uvOrigin = vec2(0.0, 0.0);
        size = vec3(8.0, 8.0, 8.0);
    } else if (k == 1) {
        boxMin = vec3(-4.5, -0.5, -4.5);
        boxMax = vec3(4.5, 8.5, 4.5);
        uvOrigin = vec2(32.0, 0.0);
        size = vec3(8.0, 8.0, 8.0);
    } else if (k == 2 || k == 7) {
        float low = k == 2 ? -6.0 : 0.0;
        boxMin = vec3(-4.0, low, -2.0);
        boxMax = vec3(4.0, low + 12.0, 2.0);
        uvOrigin = vec2(16.0, 16.0);
        size = vec3(8.0, 12.0, 4.0);
    } else if (k == 3 || k == 4 || k == 8 || k == 9) {
        float low = k >= 8 ? -6.0 : -10.0;
        boxMin = vec3(-arm, low, -2.0);
        boxMax = vec3(arm, low + 12.0, 2.0);
        uvOrigin = (k == 3 || k == 8) ? vec2(40.0, 16.0) : vec2(32.0, 48.0);
        size = vec3(arm * 2.0, 12.0, 4.0);
    } else {
        float low = k >= 10 ? -6.0 : -12.0;
        boxMin = vec3(-2.0, low, -2.0);
        boxMax = vec3(2.0, low + 12.0, 2.0);
        uvOrigin = (k == 5 || k == 10) ? vec2(0.0, 16.0) : vec2(16.0, 48.0);
        size = vec3(4.0, 12.0, 4.0);
    }
}

vec2 partCut(int k, vec3 boxMin, vec3 boxMax) {
    if (k == 2) return vec2(-0.5, 6.0);
    if (k == 7) return vec2(0.0, 6.5);
    if (k == 3 || k == 4) return vec2(-4.5, 2.0);
    if (k == 8 || k == 9) return vec2(-6.0, 0.5);
    if (k == 5 || k == 6) return vec2(-6.5, 0.0);
    if (k >= 10) return vec2(-6.0, 0.5);
    return vec2(boxMin.y, boxMax.y);
}

bool partRay(int k, bool slim, vec3 ro, vec3 rd, out float tEnter, out vec3 localHit, out vec3 localNormal) {
    int b = PLAYER + k * 4;
    vec4 origin = data[b + 3];
    vec3 q = ro - origin.xyz;
    vec3 lo = vec3(dot(data[b].xyz, q), dot(data[b + 1].xyz, q), dot(data[b + 2].xyz, q)) / origin.w;
    vec3 ld = vec3(dot(data[b].xyz, rd), dot(data[b + 1].xyz, rd), dot(data[b + 2].xyz, rd)) / origin.w;
    vec3 boxMin;
    vec3 boxMax;
    vec2 uvOrigin;
    vec3 size;
    playerPart(k, slim, boxMin, boxMax, uvOrigin, size);
    vec2 cut = partCut(k, boxMin, boxMax);
    vec3 inv = 1.0 / ld;
    vec3 t0 = (vec3(boxMin.x, cut.x, boxMin.z) - lo) * inv;
    vec3 t1 = (vec3(boxMax.x, cut.y, boxMax.z) - lo) * inv;
    vec3 tNear = min(t0, t1);
    vec3 tFar = max(t0, t1);
    tEnter = max(max(tNear.x, tNear.y), tNear.z);
    float tExit = min(min(tFar.x, tFar.y), tFar.z);
    if (tEnter > tExit || tExit <= 0.0) return false;
    localHit = lo + ld * tEnter;
    localNormal = tEnter == tNear.x ? vec3(-sign(ld.x), 0.0, 0.0)
            : (tEnter == tNear.y ? vec3(0.0, -sign(ld.y), 0.0) : vec3(0.0, 0.0, -sign(ld.z)));
    return true;
}

bool playerBound(vec3 ro, vec3 rd) {
    vec4 bound = data[PLAYER_INFO + 1];
    vec3 oc = ro - bound.xyz;
    float b = dot(oc, rd);
    float c = dot(oc, oc) - bound.w * bound.w;
    return b * b - c > 0.0 && (b < 0.0 || c < 0.0);
}

float playerShadow(vec3 p) {
    if (data[PLAYER_INFO].x < 0.5 || sunDir.y < 0.04 || !playerBound(p, sunDir)) return 1.0;
    bool slim = data[PLAYER_INFO].y > 0.5;
    for (int k = 0; k < PLAYER_PARTS; k++) {
        if (k == 1) continue;
        float t;
        vec3 hit;
        vec3 n;
        if (partRay(k, slim, p, sunDir, t, hit, n) && t > 0.0) return 0.5 + 0.2 * nightAmount;
    }
    return 1.0;
}

float groundShade(vec3 p) {
    float shade = playerShadow(p);
    int near = 0;
    for (int i = 0; i < LETTERS; i++) {
        vec4 pos = data[LETTER_POS + i];
        if (distance(p, pos.xyz) < pos.w * 1.9) near |= 1 << i;
    }
    int w;
    if (near != 0) {
        shade *= mix(0.5, 1.0, smoothstep(0.0, 0.8, lettersMap(p, near, w)));
    }
    if (sunDir.y < 0.04) return shade;
    float tNear;
    float tFar;
    int mask = raySpheres(p, sunDir, 40.0, tNear, tFar);
    if (mask == 0) return shade;
    float light = 1.0;
    float t = max(tNear, 0.06);
    for (int i = 0; i < 32; i++) {
        float d = lettersMap(p + sunDir * t, mask, w);
        light = min(light, 9.0 * d / t);
        if (light < 0.02 || t > tFar) break;
        t += clamp(d, 0.03, 0.5);
    }
    return shade * mix(0.42 + 0.25 * nightAmount, 1.0, clamp(light, 0.0, 1.0));
}

vec3 tonemap(vec3 x) {
    x = x / (1.0 + x * 0.18) * 1.1;
    float luma = dot(x, vec3(0.299, 0.587, 0.114));
    x = mix(vec3(luma), x, 1.32);
    x = clamp((x - 0.035) * 1.07, 0.0, 1.0);
    return mix(x, x * x * (3.0 - 2.0 * x), 0.38);
}

vec3 letterColor(vec3 ro, vec3 p, vec3 n, vec3 rd, int which, int mask, vec2 uv) {
    vec4 pos = data[LETTER_POS + which];
    float gradient = clamp((p.y - pos.y) / (1.7 * pos.w) + 0.5, 0.0, 1.0);
    vec3 albedo = mix(data[6].rgb, data[5].rgb, gradient);
    float metal = data[4].z;
    float glass = data[EXTRA].y;
    float hover = data[LETTER_ROT + which * 3].w;
    float diffuse = max(dot(n, sunDir), 0.0);
    float spec = pow(max(dot(n, normalize(sunDir - rd)), 0.0), 64.0);
    vec3 refl = reflect(rd, n);
    vec3 env = refl.y > 0.0 ? sky(refl, ro, false) : texture(Sampler1, clamp(uv + vec2(refl.x, -abs(refl.y)) * 0.18, 0.0, 1.0)).rgb;
    float fresnel = pow(1.0 - max(dot(n, -rd), 0.0), 4.0);
    int w;
    float occlusion = clamp(lettersMap(p + n * 0.1 * pos.w, mask, w) / (0.1 * pos.w), 0.4, 1.0);
    vec3 light = sunColor * diffuse + ambientColor * 0.9 + (dimension == 3 ? vec3(0.95) : vec3(0.0));
    vec3 solid = albedo * light * (1.0 - metal * 0.5) * occlusion;
    solid += env * albedo * metal * 0.8;
    solid += spec * sunColor * mix(vec3(1.0), albedo, metal) * 1.2;
    solid += fresnel * env * 0.35;
    solid += hover * 0.1 * (albedo + 0.15);
    vec3 color = tonemap(solid);
    if (glass > 0.0) {
        float edge = 1.0 - abs(dot(n, rd));
        vec2 bend = n.xy * (0.05 + 0.07 * edge);
        vec3 refracted = vec3(0.0);
        for (int tap = 0; tap < 4; tap++) {
            vec2 jitter = vec2(tap == 0 ? 1.0 : (tap == 1 ? -1.0 : 0.0), tap == 2 ? 1.0 : (tap == 3 ? -1.0 : 0.0)) * 0.004;
            refracted += vec3(texture(Sampler1, clamp(uv - bend + jitter, 0.0, 1.0)).r,
                              texture(Sampler1, clamp(uv - bend * 1.08 + jitter, 0.0, 1.0)).g,
                              texture(Sampler1, clamp(uv - bend * 1.16 + jitter, 0.0, 1.0)).b);
        }
        refracted *= 0.25;
        vec3 glassColor = mix(refracted, albedo, 0.12) * (1.0 - 0.5 * smoothstep(0.35, 0.95, edge)) * (0.85 + 0.15 * occlusion);
        glassColor += vec3(smoothstep(0.7, 1.0, edge)) * 0.55;
        glassColor += vec3(max(n.y, 0.0)) * 0.16;
        glassColor += tonemap(env) * fresnel * 0.9;
        glassColor += sunColor * (spec * 2.2 + pow(max(dot(n, normalize(sunDir - rd)), 0.0), 10.0) * 0.12);
        glassColor += hover * 0.08;
        color = mix(color, clamp(glassColor, 0.0, 1.0), glass);
    }
    return color;
}

vec4 letters(vec3 ro, vec3 rd, float pixelSpread, float sceneDist, vec2 uv, out float hitT, out float nearRatio) {
    hitT = 1e4;
    nearRatio = 1e9;
    float tNear;
    float tFar;
    int mask = raySpheres(ro, rd, sceneDist, tNear, tFar);
    if (mask == 0) return vec4(0.0);
    tFar = min(tFar, sceneDist);
    float t = tNear;
    float closestRatio = 1e9;
    float closestT = tNear;
    int which = -1;
    bool hit = false;
    for (int i = 0; i < 128; i++) {
        float d = lettersMap(ro + rd * t, mask, which);
        float ratio = d / t;
        if (ratio < closestRatio) {
            closestRatio = ratio;
            closestT = t;
        }
        if (d < 0.0006 * t) {
            hit = true;
            break;
        }
        t += d * 0.9;
        if (t > tFar) break;
    }
    nearRatio = hit ? 0.0 : closestRatio;
    float coverage = hit ? 1.0 : 1.0 - smoothstep(0.0, pixelSpread * 2.0, closestRatio);
    if (coverage <= 0.0) return vec4(0.0);
    hitT = hit ? t : closestT;
    vec3 p = ro + rd * hitT;
    if (!hit) {
        p -= lettersNormal(p, mask) * lettersMap(p, mask, which);
    }
    lettersMap(p, mask, which);
    vec3 n = lettersNormal(p, mask);
    return vec4(letterColor(ro, p, n, rd, which, mask, uv), coverage);
}

vec4 skinTexel(int k, bool slim, vec3 localHit, vec3 n) {
    vec3 boxMin;
    vec3 boxMax;
    vec2 uv;
    vec3 size;
    playerPart(k, slim, boxMin, boxMax, uv, size);
    vec3 f = clamp((localHit - boxMin) / (boxMax - boxMin), 0.0, 0.9999);
    float w = size.x;
    float h = size.y;
    float d = size.z;
    vec2 texel;
    if (n.z > 0.5) texel = uv + vec2(d + f.x * w, d + (1.0 - f.y) * h);
    else if (n.z < -0.5) texel = uv + vec2(2.0 * d + w + (1.0 - f.x) * w, d + (1.0 - f.y) * h);
    else if (n.x < -0.5) texel = uv + vec2(f.z * d, d + (1.0 - f.y) * h);
    else if (n.x > 0.5) texel = uv + vec2(d + w + (1.0 - f.z) * d, d + (1.0 - f.y) * h);
    else if (n.y > 0.5) texel = uv + vec2(d + f.x * w, f.z * d);
    else texel = uv + vec2(d + w + f.x * w, f.z * d);
    ivec2 skinSize = textureSize(Sampler2, 0);
    ivec2 coord = ivec2(floor(texel * vec2(skinSize) / 64.0));
    return texelFetch(Sampler2, clamp(coord, ivec2(0), skinSize - 1), 0);
}

bool playerHit(vec3 ro, vec3 rd, float limit, out float hitT, out vec3 color) {
    hitT = limit;
    color = vec3(0.0);
    if (data[PLAYER_INFO].x < 0.5 || !playerBound(ro, rd)) return false;
    bool slim = data[PLAYER_INFO].y > 0.5;
    bool found = false;
    vec4 overlay = vec4(0.0);
    float overlayT = limit;
    for (int k = 0; k < PLAYER_PARTS; k++) {
        float t;
        vec3 localHit;
        vec3 localNormal;
        if (!partRay(k, slim, ro, rd, t, localHit, localNormal) || t >= (k == 1 ? overlayT : hitT) || t <= 0.0) continue;
        vec4 texel = skinTexel(k, slim, localHit, localNormal);
        if (texel.a < (k == 1 ? 0.02 : 0.5)) continue;
        int b = PLAYER + k * 4;
        vec3 n = normalize(localNormal.x * data[b].xyz + localNormal.y * data[b + 1].xyz + localNormal.z * data[b + 2].xyz);
        float face = localNormal.y > 0.5 ? 1.0 : (localNormal.y < -0.5 ? 0.5 : (abs(localNormal.x) > 0.5 ? 0.6 : 0.8));
        vec3 light = ambientColor * (0.45 + 0.55 * face) + sunColor * max(dot(n, sunDir), 0.0) * 0.85
                + (dimension == 3 ? vec3(0.36, 0.37, 0.4) * (0.5 + 0.5 * face) : vec3(0.0));
        vec3 shaded = tonemap(texel.rgb * light * 1.08);
        if (k == 1) {
            overlay = vec4(shaded, texel.a);
            overlayT = t;
            continue;
        }
        color = shaded;
        hitT = t;
        found = true;
    }
    if (overlay.a > 0.0 && overlayT < hitT) {
        if (found) {
            color = mix(color, overlay.rgb, overlay.a);
            hitT = overlayT;
        } else if (overlay.a >= 0.5) {
            color = overlay.rgb;
            hitT = overlayT;
            found = true;
        }
    }
    color = mix(color, vec3(0.85, 0.08, 0.06) * (0.4 + 0.6 * dot(color, vec3(0.333))), data[PLAYER_INFO].z * 0.55);
    return found;
}

float particleShape(int weather, vec2 local, float radius, float spin) {
    if (weather == 4) {
        float c = cos(spin);
        float s = sin(spin);
        local = vec2(local.x * c - local.y * s, local.x * s + local.y * c) / vec2(1.0, 0.55);
    }
    return 1.0 - smoothstep(radius * 0.45, radius, length(local));
}

vec4 weatherParticles(vec3 ro, vec3 rd, float limit, float pixelSpread, float time) {
    int weather = int(data[WEATHER].x + 0.5);
    vec4 acc = vec4(0.0);
    if (weather == 0 || rd.z > -0.05) return acc;
    bool rain = weather == 1 || weather == 2;
    bool motes = weather == 5;
    vec3 light = motes ? vec3(1.0) : ambientColor * 1.1 + sunColor * 0.45;
    vec3 tint = rain ? vec3(0.72, 0.78, 0.9) : (weather == 4 ? vec3(1.0, 0.72, 0.82) : (motes ? vec3(0.9, 0.93, 1.0) : vec3(1.0)));
    for (int j = 0; j < 7; j++) {
        float plane = 1.6 + float(j) * (rain ? 2.4 : 2.2);
        float t = plane / -rd.z;
        if (t > limit) break;
        vec2 q = (ro + rd * t).xy;
        float layer = float(j) * 7.13;
        float width = max(pixelSpread * t * 1.2, 0.006);
        float alpha;
        if (motes) {
            float cellSize = 1.1;
            q.x += time * 0.08;
            float column = floor(q.x / cellSize);
            float columnSeed = hash12(vec2(column, layer));
            float rise = q.y - time * (0.1 + 0.12 * columnSeed) + columnSeed * 30.0;
            float row = floor(rise / cellSize);
            float seed = hash12(vec2(column, row) + layer);
            if (seed > 0.2) continue;
            vec2 center = vec2(0.25 + 0.5 * hash12(vec2(row, column) + layer + 1.7), 0.25 + 0.5 * seed / 0.2) * cellSize;
            center += vec2(sin(time * (0.5 + seed) + seed * 40.0), cos(time * (0.4 + seed * 0.7) + seed * 23.0)) * 0.1 * cellSize;
            vec2 local = vec2(fract(q.x / cellSize) * cellSize, fract(rise / cellSize) * cellSize) - center;
            float radius = max(0.022 * (0.6 + 0.8 * seed / 0.2), width);
            float twinkle = 0.45 + 0.55 * pow(0.5 + 0.5 * sin(time * (1.3 + seed * 6.0) + seed * 91.0), 2.0);
            float core = 1.0 - smoothstep(radius * 0.3, radius, length(local));
            float halo = exp(-length(local) / (radius * 2.2)) * 0.35;
            alpha = min(core + halo, 1.0) * twinkle * 0.85;
        } else if (rain) {
            q.x += q.y * 0.16;
            vec2 cell = vec2(0.24, 1.3);
            float column = floor(q.x / cell.x);
            float columnSeed = hash12(vec2(column, layer));
            float fall = q.y + time * (13.0 + 5.0 * columnSeed) + columnSeed * 40.0;
            float row = floor(fall / cell.y);
            float seed = hash12(vec2(column, row) + layer);
            if (seed > (weather == 2 ? 0.55 : 0.4)) continue;
            float dx = (fract(q.x / cell.x) - 0.3 - seed * 0.6) * cell.x;
            float dy = fract(fall / cell.y) * cell.y;
            alpha = (1.0 - smoothstep(width * 0.5, width * 1.5, abs(dx))) * smoothstep(0.0, 0.1, dy) * (1.0 - smoothstep(0.25, 0.5, dy)) * 0.32;
        } else {
            bool petals = weather == 4;
            float cellSize = petals ? 0.75 : 0.55;
            q.x += petals ? time * 0.35 : 0.0;
            float column = floor(q.x / cellSize);
            float columnSeed = hash12(vec2(column, layer));
            float fall = q.y + time * (petals ? 0.55 + 0.3 * columnSeed : 0.8 + 0.5 * columnSeed) + columnSeed * 30.0;
            float row = floor(fall / cellSize);
            float seed = hash12(vec2(column, row) + layer);
            if (seed > (petals ? 0.35 : 0.5)) continue;
            vec2 center = vec2(0.3 + 0.4 * hash12(vec2(row, column) + layer + 1.7), 0.3 + 0.4 * seed / 0.5) * cellSize;
            center.x += sin(time * (0.8 + seed) + seed * 40.0) * 0.12 * cellSize;
            vec2 local = vec2(fract(q.x / cellSize) * cellSize, fract(fall / cellSize) * cellSize) - center;
            float radius = max((petals ? 0.05 : 0.035) * (0.7 + 0.6 * seed), width);
            alpha = particleShape(weather, local, radius, time * (1.0 + seed * 2.0) + seed * 6.28) * (petals ? 0.9 : 0.8);
        }
        alpha *= 1.0 - float(j) * 0.08;
        acc.rgb += (1.0 - acc.a) * tint * light * alpha;
        acc.a += (1.0 - acc.a) * alpha;
    }
    return acc;
}

vec3 cameraRay(vec2 ndc, float tanX, float tanY) {
    vec3 ray = normalize(vec3(ndc.x * tanX, ndc.y * tanY, -1.0));
    float cp = cos(data[1].y);
    float sp = sin(data[1].y);
    ray = vec3(ray.x, ray.y * cp - ray.z * sp, ray.y * sp + ray.z * cp);
    float cy = cos(data[1].x);
    float sy = sin(data[1].x);
    return normalize(vec3(ray.x * cy + ray.z * sy, ray.y, -ray.x * sy + ray.z * cy));
}

vec2 wave(vec2 p, vec2 dir, float freq, float speed, float amp, float time) {
    return dir * (amp * freq * cos(dot(p, dir) * freq + time * speed));
}

vec2 waveGradient(vec2 p, float time) {
    return wave(p, normalize(vec2(1.0, 0.35)), 0.9, 1.3, 0.035, time)
            + wave(p, normalize(vec2(-0.6, 1.0)), 1.6, 1.9, 0.022, time)
            + wave(p, normalize(vec2(0.25, -1.0)), 2.7, 2.6, 0.012, time)
            + wave(p, normalize(vec2(-1.0, -0.4)), 4.3, 3.4, 0.007, time);
}

vec3 animatedWater(vec3 ro, vec3 rd, float waterT, vec2 uv, vec3 base, float time) {
    float fade = 1.0 - smoothstep(ANIMATED_WATER_FADE, ANIMATED_WATER_RANGE, waterT);
    if (fade <= 0.0) return base;
    vec3 p = ro + rd * waterT;
    vec2 slope = waveGradient(p.xz, time) * fade;
    vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));
    vec4 refracted = texture(Sampler1, uv + slope * 0.6 / max(waterT, 2.0));
    vec3 under = refracted.a * DEPTH_RANGE > waterT - 0.3 ? refracted.rgb : base;
    vec3 r = reflect(rd, n);
    r.y = abs(r.y);
    float fresnel = 0.02 + 0.98 * pow(1.0 - max(dot(-rd, n), 0.0), 5.0);
    vec3 reflection = tonemap(sky(r, p, true) * 1.08);
    float glint = pow(max(dot(r, sunDir), 0.0), 600.0) * (1.0 - 0.7 * nightAmount) * (1.0 - overcast);
    return mix(under, reflection, fresnel * fade) + sunColor * glint * 3.0 * fade;
}

vec3 darkMist(vec3 color, vec3 ro, vec3 rd, float dist, float time) {
    float strength = data[4].x * 1.8;
    if (strength <= 0.0) return color;
    float limit = min(dist, 70.0);
    float stepLen = limit / 8.0;
    float jitter = hash12(gl_FragCoord.xy);
    float floorY = biome.base + 1.0;
    vec2 drift = vec2(time * 0.35, time * 0.12);
    float optical = 0.0;
    for (int i = 0; i < 8; i++) {
        vec3 p = ro + rd * ((float(i) + jitter) * stepLen);
        float layer = exp(-max(p.y - floorY, 0.0) * 0.5);
        float n = valueNoise(p.xz * 0.09 + drift * 0.09) * 0.65 + valueNoise(p.xz * 0.23 - drift * 0.17 + 9.0) * 0.35;
        optical += layer * (0.25 + smoothstep(0.3, 0.75, n)) * stepLen;
    }
    float amount = (1.0 - exp(-optical * 0.04 * strength)) * 0.9;
    float glow = pow(max(dot(rd, sunDir), 0.0), 5.0);
    vec3 mist = vec3(0.14, 0.145, 0.155) + vec3(0.22, 0.23, 0.26) * glow;
    return mix(color, mist, amount);
}

float shootingStars(vec2 p, float time) {
    float total = 0.0;
    for (int k = 0; k < 2; k++) {
        float shifted = time + float(k) * 4.3;
        float period = 7.0 + float(k) * 4.1;
        float slot = floor(shifted / period);
        float progress = (shifted - slot * period) / 0.85;
        if (progress > 1.0) continue;
        vec2 seed = vec2(slot, float(k) * 13.0);
        if (hash12(seed + 0.3) > 0.75) continue;
        vec2 start = vec2(mix(-0.6, 1.5, hash12(seed + 1.1)), mix(0.45, 0.92, hash12(seed + 2.3)));
        float angle = mix(3.55, 3.95, hash12(seed + 3.7));
        vec2 dir = vec2(cos(angle), sin(angle));
        if (hash12(seed + 4.9) > 0.5) dir.x = -dir.x;
        vec2 head = start + dir * progress * 0.75;
        float len = 0.22 * smoothstep(0.0, 0.35, progress);
        vec2 pa = p - (head - dir * len);
        float h = clamp(dot(pa, dir) / max(len, 1e-4), 0.0, 1.0);
        float d = length(pa - dir * h * len);
        float fade = sin(progress * 3.14159);
        total += (1.0 - smoothstep(0.0, 0.0032, d)) * h * h * fade;
        total += exp(-length(p - head) / 0.006) * fade * 0.7;
    }
    return total;
}

vec3 moltenLava(vec3 p, vec3 base, float time) {
    float flow = valueNoise(p.xz * 0.7 + vec2(time * 0.25, time * 0.1)) * 0.6 + valueNoise(p.xz * 1.9 - time * 0.18) * 0.4;
    return clamp(base * (0.8 + 0.45 * flow), 0.0, 1.0);
}

void main() {
    vec2 resolution = max(data[0].xy, vec2(1.0));
    vec2 ndc = gl_FragCoord.xy / resolution * 2.0 - 1.0;
    float tanY = data[EXTRA].x;
    float tanX = tanY * resolution.x / resolution.y;
    float zoom = data[2].z;

    int biomeId = int(data[1].w);
    biome = makeBiome(biomeId);
    dimension = biomeId == 7 ? 1 : (biomeId == 8 ? 2 : (biomeId == 9 ? 3 : 0));
    topY = dimension == 1 ? 40.0 : biome.base + biome.amp + 14.0;
    updateLighting();
    vec3 ro = vec3(data[1].z, data[5].w, data[6].w);

    if (data[PASS].x < 0.5) {
        float sceneDist = 1e4;
        vec3 color = terrain(ro, cameraRay(ndc, tanX, tanY), 2.0 * tanY / resolution.y, sceneDist);
        fragColor = vec4(tonemap(color * 1.08), clamp(sceneDist / DEPTH_RANGE, 0.0, 1.0));
        return;
    }

    vec2 sceneNdc = ndc / zoom + data[2].xy;
    vec2 uv = sceneNdc * 0.5 + 0.5;
    vec3 color = texture(Sampler1, uv).rgb;
    ivec2 size = textureSize(Sampler1, 0);
    float depth = texelFetch(Sampler1, clamp(ivec2(uv * vec2(size)), ivec2(0), size - 1), 0).a;
    float sceneDist = depth >= 0.999 ? 1e4 : depth * DEPTH_RANGE;
    vec3 rd = cameraRay(sceneNdc, tanX, tanY);
    if (sceneDist < DEPTH_RANGE) {
        color *= groundShade(ro + rd * sceneDist);
    }
    float playerT;
    vec3 playerColor;
    if (playerHit(ro, rd, sceneDist, playerT, playerColor)) {
        color = playerColor;
        sceneDist = playerT;
    }
    float pixelSpread = 2.0 * tanY / resolution.y / zoom;
    float waterTop = biome.water + 1.0;
    float waterT = rd.y < 0.0 && ro.y > waterTop ? (ro.y - waterTop) / -rd.y : -1.0;
    bool waterSurface = waterT > 0.0 && abs(waterT - sceneDist) < 0.35;
    if (waterSurface) {
        color = dimension == 1 ? moltenLava(ro + rd * waterT, color, data[0].z) : animatedWater(ro, rd, waterT, uv, color, data[0].z);
    }
    if (dimension == 3) {
        if (depth >= 0.999 && sceneDist > DEPTH_RANGE) {
            color += vec3(0.92, 0.95, 1.0) * shootingStars(sceneNdc * vec2(resolution.x / resolution.y, 1.0), data[0].z) * starAmount;
        }
        color = darkMist(color, ro, rd, sceneDist, data[0].z);
    }
    float letterT = 1e4;
    float letterNear = 1e4;
    vec4 letter = letters(ro, rd, pixelSpread, waterSurface ? waterT + 8.0 : sceneDist, uv, letterT, letterNear);
    if (dimension == 3 && letter.a < 1.0) {
        color += vec3(0.85, 0.88, 0.95) * exp(-letterNear / max(pixelSpread * 9.0, 1e-5)) * 0.22 * (1.0 - letter.a);
    }
    if (waterSurface && letterT > waterT) {
        float depth = letterT - waterT;
        vec3 shallowTint = dimension == 1 ? vec3(1.0, 0.6, 0.3) : vec3(0.55, 0.8, 0.9);
        vec3 deepTint = dimension == 1 ? vec3(0.7, 0.2, 0.04) : vec3(0.08, 0.28, 0.38) * (ambientColor + sunColor * 0.5);
        vec3 under = mix(letter.rgb * shallowTint, deepTint, 1.0 - exp(-depth * 0.45));
        letter = vec4(mix(under, color, 0.3), letter.a * (1.0 - smoothstep(4.0, 8.0, depth)));
    }
    color = mix(color, letter.rgb, letter.a);
    vec4 particles = weatherParticles(ro, rd, min(sceneDist, letterT), pixelSpread, data[0].z);
    color = color * (1.0 - particles.a) + particles.rgb;
    float flash = data[WEATHER].z;
    color = mix(color, color * 1.6 + vec3(0.22, 0.24, 0.32), flash * 0.8);
    float vignette = 1.0 - (dimension == 3 ? 0.34 : 0.14) * dot(ndc * vec2(0.7, 0.9), ndc * vec2(0.7, 0.9));
    if (dimension == 3) {
        color += (hash12(gl_FragCoord.xy + fract(data[0].z * 7.31) * 517.0) - 0.5) * 0.02;
    }
    fragColor = vec4(max(color, 0.0) * vignette * data[0].w, 1.0);
}
