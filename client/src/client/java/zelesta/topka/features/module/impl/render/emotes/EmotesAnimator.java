package zelesta.topka.features.module.impl.render.emotes;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;

@Environment(EnvType.CLIENT)
public final class EmotesAnimator {
    public static final float WITCH_DURATION = 5.0F;
    public static final float HORSE_DURATION = 4.8F;
    public static final float BEAR_DURATION = 6.4F;
    public static final float BEAR_SEAT = 7.0F;
    public static final float BROOM_Y = 11.5F;
    public static final float BROOM_FRONT_Z = -22.0F;
    public static final float BROOM_BACK_Z = 24.0F;
    public static final float TNT_DURATION = 6.0F;
    public static final float CARPET_DURATION = 7.0F;
    public static final float GUITAR_DURATION = 4.4F;
    public static final float PIG_DURATION = 5.0F;
    public static final float PIG_SEAT = 2.5F;
    public static final float MONEY_DURATION = 4.0F;
    public static final float AK_DURATION = 3.2F;
    public static final float MAYBACH_DURATION = 4.8F;
    public static final float MAYBACH_SEAT = 1.5F;
    public static final float TNT_TOP_Y = 13.0F;
    public static final float TNT_BOTTOM_Y = 23.0F;
    public static final float CARPET_Y = 13.5F;
    public static final float GUITAR_Y = 11.0F;
    public static final float GUITAR_Z = -4.2F;
    private static final float WITCH_LIFT = 20.0F;
    private static final float WITCH_ORBIT_RADIUS = 40.0F;
    private static final float WITCH_ORBIT_LAPS = 5.0F;
    private static final float HORSE_ORBIT_RADIUS = 26.0F;
    private static final float HORSE_ORBIT_LAPS = 2.0F;
    private static final float HORSE_GALLOP_RATE = 9.0F;
    private static final float BEAR_ORBIT_RADIUS = 22.0F;
    private static final float BEAR_STRIDE_RATE = 7.0F;
    private static final float BEAR_REAR_PITCH = 0.6F;
    private static final float BEAR_REAR_DURATION = 1.0F;
    private static final float[] BEAR_REAR_TIMES = new float[]{1.9F, 5.2F};
    private static final float BEAR_PIVOT_Y = 31.0F;
    private static final float BEAR_PIVOT_Z = 10.0F;
    private static final float FLOAT_NEG_12_0 = -12.0F;
    private static final float TNT_RAISE_SECONDS = 0.3F;
    private static final float TNT_LAUNCH_TIME = 1.2F;
    private static final float TNT_EXPLODE_TIME = 2.6F;
    private static final float TNT_APEX_TIME = 3.0F;
    private static final float TNT_LAND_TIME = 4.6F;
    private static final float TNT_FLIGHT_HEIGHT = 64.0F;
    private static final float TNT_HEIGHT_OVERSHOOT = 6.0F;
    private static final float CARPET_LIFT = 16.0F;
    private static final float GUITAR_BPM = 130.0F;
    private static final float GUITAR_SOLO_START = 2.2F;
    private static final float PIG_ORBIT_RADIUS = 30.0F;
    private static final float PIG_STRIDE_RATE = 14.0F;
    private static final Vector3f PIVOT = new Vector3f();
    private static final Vector3f ROTATED_PIVOT = new Vector3f();
    private static final Vector3f PROP_POINT = new Vector3f();

    private EmotesAnimator() {
    }

    static void witchFlight(EmotePose emotePose, float f) {
        float f2 = f % 5.0F;
        float f3 = smoothstep(f2 / 0.35F);
        float delta = flyCircle(emotePose, clamp01((f2 - 0.5F) / 3.6F), 5.0F, WITCH_ORBIT_RADIUS);
        float f4 = smoothstep((f2 - 4.0F) / 0.8F);
        emotePose.rootUp = 20.0F * smoothstep(f2 / 0.7F) * (1.0F - f4) + MathHelper.sin(f2 * 6.0F) * 3.0F * delta;
        emotePose.rootPitch = 0.3F * delta;
        emotePose.legs(-1.41F * f3, 0.07F * f3, -1.41F * f3, -0.07F * f3);
        emotePose.rightLegYaw = 0.31F * f3;
        emotePose.leftLegYaw = -0.31F * f3;
        emotePose.rightArmPitch = -0.9F * f3;
        emotePose.rightArmYaw = -0.3F * f3;
        emotePose.leftArmPitch = MathHelper.lerp(delta, -0.9F, -2.8F) * f3;
        emotePose.leftArmYaw = 0.3F * f3 * (1.0F - delta);
        emotePose.leftArmRoll = (-0.25F + MathHelper.sin(f2 * 14.0F) * 0.3F) * delta;
        emotePose.head(-0.15F * f3, 0.35F * delta, 0.0F);
        emotePose.bodyPitch = 0.15F * f3;
    }

    static void hobbyHorse(EmotePose emotePose, float f) {
        float f2 = f % 4.8F;
        float f3 = smoothstep(f2 / 0.3F);
        float delta = flyCircle(emotePose, clamp01((f2 - 0.3F) / 4.2F), 2.0F, HORSE_ORBIT_RADIUS);
        float value = f2 * 9.0F;
        float f4 = MathHelper.lerp(delta, 0.35F, 1.0F) * f3;
        emotePose.rootUp = Math.abs(MathHelper.sin(value)) * 3.0F * f4;
        emotePose.rootPitch = 0.12F * delta;
        emotePose.legs(MathHelper.sin(value) * 0.9F * f4 - 0.2F * f3, 0.0F, MathHelper.sin(value + 0.9F) * 0.9F * f4 - 0.2F * f3, 0.0F);
        emotePose.arms(-0.5F * f3, -0.25F * f3, 0.1F * f3, -2.7F * f3, 0.0F, (-0.3F + MathHelper.sin(f2 * 7.0F) * 0.35F) * f3);
        emotePose.head(MathHelper.sin(value * 2.0F) * 0.08F - 0.05F, 0.25F * delta, 0.0F);
        emotePose.bodyPitch = 0.08F * f4;
    }

    static void bearRide(EmotePose emotePose, float f) {
        float f2 = f % 6.4F;
        float f3 = smoothstep(f2 / 0.4F);
        float f4 = flyCircle(emotePose, bearRideProgress(f2), 1.0F, 22.0F);
        float bearRear2 = bearRear(f2);
        emotePose.rootUp = 7.0F + Math.abs(MathHelper.sin(f2 * 7.0F)) * 0.8F * f4;
        emotePose.rootPitch = -0.6F * bearRear2;
        pivotRootAround(emotePose, 31.0F, 10.0F);
        emotePose.legs(-0.9F * f3, 0.55F * f3, -0.9F * f3, -0.55F * f3);
        emotePose.arms(-2.9F * f3, MathHelper.sin(f2 * 10.0F) * 0.6F * f3, 0.3F * f3, -0.7F * f3, 0.3F * f3, 0.0F);
        emotePose.head(0.05F - 0.2F * bearRear2, MathHelper.sin(f2 * 1.7F) * 0.3F, 0.0F);
        emotePose.bodyPitch = 0.3F * bearRear2;
    }

    static void tntRocket(EmotePose emotePose, float f) {
        float f2 = f % 6.0F;
        float f3 = smoothstep(f2 / 0.3F);
        float f4 = f3 * (1.0F - smoothstep((f2 - 2.6F) / 0.15F));
        float delta = smoothstep((f2 - 1.2F) / 0.2F) * (1.0F - smoothstep((f2 - 2.6F) / 0.15F));
        float delta2 = smoothstep((f2 - 2.6F) / 0.15F) * (1.0F - smoothstep((f2 - 4.6F) / 0.15F));
        float delta3 = smoothstep((f2 - 4.6F) / 0.1F) * (1.0F - smoothstep((f2 - 4.6F - 0.5F) / 0.6F));
        float f5 = MathHelper.sin(f2 * 20.0F) * 0.5F;
        float end = MathHelper.sin(f2 * 18.0F) * 0.7F;
        emotePose.rootUp = tntHeight(f2) - 10.0F * delta3;
        emotePose.rootX = f2 < 1.2F ? MathHelper.sin(f2 * 60.0F) * 0.6F * smoothstep(f2 / 1.2F) : 0.0F;
        emotePose.rootYaw = (float) (Math.PI * 6) * smoothstep((f2 - 1.2F) / 3.3999999F);
        float rightArmPitch = MathHelper.lerp(delta3, MathHelper.lerp(delta2, MathHelper.lerp(delta, -0.6F, -2.9F) * f4, -2.6F + f5), -0.4F);
        float rightArmRoll = MathHelper.lerp(delta3, MathHelper.lerp(delta2, MathHelper.lerp(delta, 0.35F, 0.2F) * f4, 0.6F + f5 * 0.6F), 1.2F);
        float leftArmPitch = MathHelper.lerp(delta3, MathHelper.lerp(delta2, -0.6F * f4, -2.6F - f5), -0.4F);
        float leftArmRoll = MathHelper.lerp(delta3, MathHelper.lerp(delta2, -0.35F * f4, -0.6F + f5 * 0.6F), -1.2F);
        emotePose.arms(rightArmPitch, 0.0F, rightArmRoll, leftArmPitch, 0.0F, leftArmRoll);
        emotePose.legs(
            MathHelper.lerp(delta3, MathHelper.lerp(delta2, -0.35F * f4, end), -1.4F),
            MathHelper.lerp(delta2, 0.6F * f4, 0.25F),
            MathHelper.lerp(delta3, MathHelper.lerp(delta2, -0.35F * f4, -end), -1.4F),
            MathHelper.lerp(delta2, -0.6F * f4, -0.25F)
        );
        emotePose.head(-0.2F * delta - 0.3F * delta2, MathHelper.sin(f2 * 25.0F) * 0.3F * delta2, 0.0F);
        emotePose.bodyPitch = 0.3F * delta3;
    }

    static void magicCarpet(EmotePose emotePose, float f) {
        float f2 = f % 7.0F;
        float f3 = smoothstep(f2 / 0.4F);
        float delta = flyFigureEight(emotePose, clamp01((f2 - 0.9F) / 5.2F), 2.0F, 44.0F, 36.0F);
        float f4 = smoothstep((f2 - 0.4F) / 0.9F) * (1.0F - smoothstep((f2 - 6.1F) / 0.8F));
        emotePose.rootUp = (16.0F + MathHelper.sin(f2 * 2.5F) * 2.0F) * f4;
        emotePose.legs(-1.45F * f3, 0.1F * f3, -1.45F * f3, -0.1F * f3);
        emotePose.rightLegYaw = -0.7F * f3;
        emotePose.leftLegYaw = 0.7F * f3;
        emotePose.arms(
            MathHelper.lerp(delta, -0.5F, -2.6F) * f3,
            0.2F * f3 * (1.0F - delta),
            (0.4F + MathHelper.sin(f2 * 8.0F) * 0.3F) * delta,
            -0.5F * f3,
            -0.2F * f3,
            0.0F
        );
        emotePose.head(-0.05F, MathHelper.sin(f2 * 1.5F) * 0.4F, 0.0F);
        emotePose.bodyPitch = 0.05F * f3;
    }

    static void guitarSolo(EmotePose emotePose, float f) {
        float f2 = f % 4.4F;
        float f3 = f2 * GUITAR_BPM / 60.0F;
        float f4 = Math.abs(MathHelper.sin((float) Math.PI * f3));
        float guitarSoloWeight2 = guitarSoloWeight(f2);
        emotePose.rootUp = -f4 * 0.8F;
        emotePose.legs(-0.15F * f4, 0.12F + 0.15F * guitarSoloWeight2, 0.1F * f4, -0.12F - 0.15F * guitarSoloWeight2);
        emotePose.arms(-0.75F + MathHelper.sin((float) (Math.PI * 2) * f3 * 2.0F) * 0.22F, -0.5F, 0.0F, -1.35F - 0.3F * guitarSoloWeight2, -0.66F, 0.0F);
        emotePose.head(0.12F + f4 * 0.35F * (1.0F - guitarSoloWeight2) - 0.35F * guitarSoloWeight2, 0.0F, MathHelper.sin((float) Math.PI * f3) * 0.1F * guitarSoloWeight2);
        emotePose.rootPitch = -0.22F * guitarSoloWeight2;
        pivotRootAround(emotePose, 24.0F, 0.0F);
    }

    static void pigRacer(EmotePose emotePose, float f) {
        float f2 = f % 5.0F;
        float f3 = smoothstep(f2 / 0.3F);
        float delta = flyCircle(emotePose, pigRideProgress(f2), 3.0F, PIG_ORBIT_RADIUS);
        emotePose.rootUp = 2.5F + Math.abs(MathHelper.sin(f2 * 14.0F)) * 1.2F * delta;
        emotePose.rootPitch = 0.15F * delta;
        emotePose.legs(-1.0F * f3, 0.5F * f3, -1.0F * f3, -0.5F * f3);
        emotePose.arms(
            -1.5F * f3,
            0.0F,
            0.0F,
            MathHelper.lerp(delta, -0.6F, -2.7F) * f3,
            0.0F,
            (-0.3F + MathHelper.sin(f2 * 12.0F) * 0.4F) * delta
        );
        emotePose.head(-0.1F, 0.3F * delta, 0.0F);
    }

    public static boolean tntVisible(float f) {
        return f % 6.0F < 2.6F;
    }

    public static float tntFlash(float f) {
        float f2 = f % 6.0F;
        return f2 < 1.2F && MathHelper.sin(f2 * (8.0F + f2 * 14.0F)) > 0.3F ? 0.45F : 0.0F;
    }

    public static float guitarLift(float f) {
        return guitarSoloWeight(f % 4.4F) * 0.3F;
    }

    public static float pigStride(float f) {
        return f % 5.0F * 14.0F;
    }

    public static float pigRunning(float f) {
        return flightEnvelope(pigRideProgress(f % 5.0F));
    }

    public static float horseNod(float f) {
        return MathHelper.sin(f % 4.8F * 9.0F * 2.0F) * 0.12F;
    }

    public static float bearStride(float f) {
        return f % 6.4F * 7.0F;
    }

    public static float bearWalking(float f) {
        return flightEnvelope(bearRideProgress(f % 6.4F));
    }

    public static float bearRear(float f) {
        float f2 = f % 6.4F;
        float f3 = 0.0F;

        for (float f4 : BEAR_REAR_TIMES) {
            float f5 = (f2 - f4) / 1.0F;
            if (f5 > 0.0F && f5 < 1.0F) {
                f3 = Math.max(f3, smoothstep(f5 / 0.3F) * (1.0F - smoothstep((f5 - 0.75F) / 0.25F)));
            }
        }

        return f3;
    }

    public static void spawnParticles(EmoteProp emoteProp, EmotePose emotePose, float f, float f2, PlayerEntity player, ClientWorld clientWorld) {
        Random random = clientWorld.random;
        switch (emoteProp) {
            case BROOM:
                Vec3d vec3d = propWorldPos(emotePose, player, 0.0F, BROOM_Y, 24.0F);

                for (int i = 0; i < 3; i++) {
                    spawnSpread(clientWorld, ParticleTypes.WITCH, vec3d, random, 0.15F, 0.0F);
                }

                spawnSpread(clientWorld, ParticleTypes.REVERSE_PORTAL, vec3d, random, 0.1F, 0.02F);
                spawnSpread(clientWorld, ParticleTypes.WITCH, propWorldPos(emotePose, player, 0.0F, BROOM_Y, BROOM_FRONT_Z), random, 0.05F, 0.0F);
                break;
            case HOBBY_HORSE:
                if (random.nextInt(6) == 0) {
                    spawnSpread(clientWorld, ParticleTypes.HEART, propWorldPos(emotePose, player, 0.0F, -12.0F, 0.0F), random, 0.2F, 0.0F);
                }
                break;
            case BEAR:
                spawnSpread(clientWorld, ParticleTypes.SNOWFLAKE, propWorldPos(emotePose, player, 0.0F, 15.0F, 0.0F), random, 0.8F, 0.01F);
                if (bearRear(f2) > 0.3F && bearRear(f) <= 0.3F) {
                    Vec3d vec3d2 = propWorldPos(emotePose, player, 0.0F, 31.0F, -12.0F);

                    for (int j = 0; j < 12; j++) {
                        spawnSpread(clientWorld, ParticleTypes.POOF, vec3d2, random, 0.4F, 0.08F);
                    }
                }
                break;
            case TNT:
                float f3 = f % 6.0F;
                float f4 = f2 % 6.0F;
                if (f3 < 1.2F) {
                    spawnSpread(clientWorld, ParticleTypes.SMOKE, propWorldPos(emotePose, player, 0.0F, TNT_TOP_Y, -5.0F), random, 0.05F, 0.02F);
                } else if (f3 < 2.6F) {
                    Vec3d vec3d3 = propWorldPos(emotePose, player, 0.0F, TNT_BOTTOM_Y, 0.0F);

                    for (int k = 0; k < 3; k++) {
                        spawnSpread(clientWorld, ParticleTypes.FLAME, vec3d3, random, 0.2F, 0.05F);
                    }

                    spawnSpread(clientWorld, ParticleTypes.LARGE_SMOKE, vec3d3, random, 0.25F, 0.02F);
                }

                if (crossed(f4, f3, 2.6F)) {
                    Vec3d vec3d4 = propWorldPos(emotePose, player, 0.0F, 18.0F, 0.0F);

                    for (int l = 0; l < 3; l++) {
                        spawnSpread(clientWorld, ParticleTypes.EXPLOSION, vec3d4, random, 0.5F, 0.0F);
                    }

                    for (int m = 0; m < 24; m++) {
                        spawnSpread(clientWorld, ParticleTypes.FIREWORK, vec3d4, random, 0.2F, 0.3F);
                    }
                }

                if (crossed(f4, f3, 4.6F)) {
                    Vec3d vec3d5 = propWorldPos(emotePose, player, 0.0F, 24.0F, 0.0F);

                    for (int n = 0; n < 10; n++) {
                        spawnSpread(clientWorld, ParticleTypes.POOF, vec3d5, random, 0.4F, 0.06F);
                    }
                }
                break;
            case CARPET:
                if (emotePose.rootUp > 2.0F) {
                    spawnSpread(
                        clientWorld,
                        ParticleTypes.END_ROD,
                        propWorldPos(emotePose, player, random.nextFloat() * 16.0F - 8.0F, 14.5F, random.nextFloat() * 24.0F - 12.0F),
                        random,
                        0.05F,
                        0.01F
                    );
                    spawnSpread(clientWorld, ParticleTypes.ENCHANT, propWorldPos(emotePose, player, 0.0F, CARPET_Y, 0.0F), random, 0.6F, 0.0F);
                }
                break;
            case GUITAR:
                if (random.nextInt(3) == 0) {
                    Vec3d vec3d6 = propWorldPos(emotePose, player, 0.0F, 7.0F, -6.2F);
                    clientWorld.addParticleClient(
                        ParticleTypes.NOTE,
                        vec3d6.x + random.nextGaussian() * 0.3F,
                        vec3d6.y,
                        vec3d6.z + random.nextGaussian() * 0.3F,
                        random.nextInt(25) / 24.0,
                        0.0,
                        0.0
                    );
                }

                if (guitarSoloWeight(f % 4.4F) > 0.5F) {
                    spawnSpread(clientWorld, ParticleTypes.CRIT, propWorldPos(emotePose, player, 0.0F, GUITAR_Y, -6.2F), random, 0.3F, 0.15F);
                }
                break;
            case PIG:
                if (pigRunning(f) > 0.5F && random.nextInt(3) == 0) {
                    spawnSpread(clientWorld, ParticleTypes.CLOUD, propWorldPos(emotePose, player, 0.0F, 26.5F, 6.0F), random, 0.2F, 0.01F);
                }
                break;
            case CASH:
                if (random.nextInt(2) == 0) {
                    Vec3d vec3d7 = propWorldPos(emotePose, player, (random.nextFloat() - 0.5F) * 6.0F, 6.0F, -8.0F);
                    spawnSpread(clientWorld, ParticleTypes.HAPPY_VILLAGER, vec3d7, random, 0.22F, 0.05F);
                    spawnSpread(clientWorld, ParticleTypes.END_ROD, vec3d7, random, 0.18F, 0.03F);
                }
                break;
            case AK47:
                float f5 = f * 10.0F % 1.0F;
                if (f5 < 0.35F) {
                    Vec3d vec3d8 = propWorldPos(emotePose, player, -5.0F, 5.0F, -20.0F);
                    spawnSpread(clientWorld, ParticleTypes.FLAME, vec3d8, random, 0.06F, 0.06F);
                    spawnSpread(clientWorld, ParticleTypes.SMOKE, vec3d8, random, 0.1F, 0.04F);
                }
                break;
            case MAYBACH:
                if (random.nextInt(3) == 0) {
                    Vec3d vec3d9 = propWorldPos(emotePose, player, random.nextBoolean() ? -7.0F : 7.0F, 22.0F, 20.0F);
                    spawnSpread(clientWorld, ParticleTypes.CLOUD, vec3d9, random, 0.12F, 0.03F);
                    spawnSpread(clientWorld, ParticleTypes.WAX_ON, propWorldPos(emotePose, player, 0.0F, 18.0F, 0.0F), random, 0.8F, 0.02F);
                }
            case NONE:
        }
    }

    private static boolean crossed(float f, float f2, float f3) {
        return f < f3 && f2 >= f3;
    }

    private static void spawnSpread(ClientWorld clientWorld, ParticleEffect particleEffect, Vec3d vec, Random random, float f, float f2) {
        clientWorld.addParticleClient(
            particleEffect,
            vec.x + random.nextGaussian() * f,
            vec.y + random.nextGaussian() * f,
            vec.z + random.nextGaussian() * f,
            random.nextGaussian() * f2,
            Math.abs(random.nextGaussian()) * f2,
            random.nextGaussian() * f2
        );
    }

    private static Vec3d propWorldPos(EmotePose emotePose, PlayerEntity player, float f, float f2, float f3) {
        Vector3f vector3f = PROP_POINT.set(f, f2, f3)
            .rotateX(emotePose.rootPitch)
            .rotateY(emotePose.rootYaw)
            .add(emotePose.rootX, -emotePose.rootUp, emotePose.rootZ);
        vector3f.set(-vector3f.x / 16.0F, 1.501F - vector3f.y / 16.0F, vector3f.z / 16.0F).rotateY((180.0F - player.bodyYaw) * (float) (Math.PI / 180.0));
        return player.getEntityPos().add(vector3f.x, vector3f.y, vector3f.z);
    }

    static void moneySpread(EmotePose emotePose, float f) {
        float f2 = f % 4.0F;
        float f3 = smoothstep(f2 / 0.35F);
        float f4 = MathHelper.sin(f * 9.5F);
        float f5 = Math.abs(MathHelper.sin(f * 4.8F));
        emotePose.rootUp = f5 * 1.1F;
        emotePose.arms(-1.25F * f3 + f4 * 0.18F, -0.35F + f4 * 0.2F, 0.25F, -1.35F * f3 - f4 * 0.22F, 0.35F - f4 * 0.25F, -0.25F);
        emotePose.bodyPitch = 0.06F;
        emotePose.bodyYaw = f4 * 0.14F;
        emotePose.head(0.2F, f4 * 0.18F, -f4 * 0.08F);
        emotePose.legs(-0.08F * f5, 0.05F, 0.08F * f5, -0.05F);
    }

    static void akSpray(EmotePose emotePose, float f) {
        float f2 = smoothstep(f % AK_DURATION / 0.25F);
        float f3 = Math.max(0.0F, MathHelper.sin(f * 32.0F));
        float f4 = MathHelper.sin(f * 2.6F) * 0.35F;
        emotePose.arms(-1.55F * f2 - f3 * 0.12F, -0.22F + f4, 0.05F, -1.35F * f2 - f3 * 0.1F, 0.58F + f4, -0.05F);
        emotePose.bodyYaw = f4 * 0.8F;
        emotePose.bodyPitch = 0.08F - f3 * 0.04F;
        emotePose.head(0.06F - f3 * 0.06F, f4 * 0.6F, -0.1F);
        emotePose.legs(-0.22F, 0.12F, 0.18F, -0.12F);
    }

    static void maybachBounce(EmotePose emotePose, float f) {
        float value = f * 6.0F;
        float f2 = Math.abs(MathHelper.sin(value));
        float f3 = MathHelper.sin(value * 0.5F);
        emotePose.rootUp = 1.5F + f2 * 1.8F;
        emotePose.arms(-0.9F, -0.2F + f3 * 0.15F, 0.25F, -0.9F, 0.2F + f3 * 0.15F, -0.25F);
        emotePose.bodyPitch = 0.12F - f2 * 0.08F;
        emotePose.bodyRoll = f3 * 0.12F;
        emotePose.head(f2 * 0.18F, f3 * 0.25F, -f3 * 0.08F);
        emotePose.legs(-1.35F, 0.25F, -1.35F, -0.25F);
    }

    private static float bearRideProgress(float f) {
        return clamp01((f - 0.4F) / 4.4F);
    }

    private static float pigRideProgress(float f) {
        return clamp01((f - 0.4F) / 4.2F);
    }

    private static float guitarSoloWeight(float f) {
        return smoothstep((f - GUITAR_SOLO_START) / 0.3F) * (1.0F - smoothstep((f - 4.0F) / 0.3F));
    }

    private static float tntHeight(float f) {
        if (f < 1.2F || f >= 4.6F) {
            return 0.0F;
        } else if (f < 2.6F) {
            float f2 = (f - 1.2F) / 1.3999999F;
            return 64.0F * f2 * f2;
        } else if (f < 3.0F) {
            return 64.0F + 6.0F * MathHelper.sin((f - 2.6F) / 0.4000001F * (float) Math.PI * 0.5F);
        } else {
            float f3 = (f - 3.0F) / 1.5999999F;
            return 70.0F * (1.0F - f3 * f3);
        }
    }

    private static float flyFigureEight(EmotePose emotePose, float f, float f2, float f3, float f4) {
        float value = (float) (Math.PI * 2) * f2 * smoothstep(f);
        float f5 = smoothstep(f / 0.15F) * (1.0F - smoothstep((f - 0.85F) / 0.15F));
        float flightEnvelope2 = flightEnvelope(f);
        emotePose.rootX = MathHelper.sin(value) * f3 * f5;
        emotePose.rootZ = -MathHelper.sin(2.0F * value) * 0.5F * f4 * f5;
        float f7 = MathHelper.cos(value) * f3;
        float f8 = -MathHelper.cos(2.0F * value) * f4;
        emotePose.rootYaw = (float)Math.atan2(-f7, -f8) * flightEnvelope2;
        return flightEnvelope2;
    }

    private static float flyCircle(EmotePose emotePose, float f, float f2, float f3) {
        float value = (float) (Math.PI * 2) * f2 * smoothstep(f);
        float f4 = f3 * smoothstep(f / 0.15F) * (1.0F - smoothstep((f - 0.85F) / 0.15F));
        float flightEnvelope2 = flightEnvelope(f);
        emotePose.rootX = MathHelper.sin(value) * f4;
        emotePose.rootZ = -MathHelper.cos(value) * f4;
        emotePose.rootYaw = MathHelper.wrapDegrees((float)Math.toDegrees(-value - (float) (Math.PI / 2))) * (float) (Math.PI / 180.0) * flightEnvelope2;
        return flightEnvelope2;
    }

    private static float flightEnvelope(float f) {
        return smoothstep(f / 0.1F) * (1.0F - smoothstep((f - 0.9F) / 0.1F));
    }

    private static void pivotRootAround(EmotePose emotePose, float f, float f2) {
        PIVOT.set(0.0F, f, f2);
        ROTATED_PIVOT.set(PIVOT).rotateX(emotePose.rootPitch);
        PIVOT.sub(ROTATED_PIVOT).rotateY(emotePose.rootYaw);
        emotePose.rootX = emotePose.rootX + PIVOT.x;
        emotePose.rootUp = emotePose.rootUp - PIVOT.y;
        emotePose.rootZ = emotePose.rootZ + PIVOT.z;
    }

    private static float clamp01(float value) {
        return MathHelper.clamp(value, 0.0F, 1.0F);
    }

    private static float smoothstep(float f) {
        float f2 = clamp01(f);
        return f2 * f2 * (3.0F - 2.0F * f2);
    }
}
