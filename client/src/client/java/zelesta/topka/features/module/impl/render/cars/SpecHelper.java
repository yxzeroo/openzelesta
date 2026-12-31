package zelesta.topka.features.module.impl.render.cars;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Vector3f;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.impl.render.RealisticCars;
import zelesta.topka.other.utils.math.KeyName;

@Environment(EnvType.CLIENT)
public final class SpecHelper {
    private static final MountsMotion MOUNTS_MOTION = new MountsMotion();
    private static final Drive DRIVE = new Drive();
    private static final Motion MOTION = new Motion();
    private static final MountsGround MOUNTS_GROUND = new MountsGround();
    private static ClientWorld clientWorld;
    private static Vec3d carPos = Vec3d.ZERO;
    private static Vec3d prevCarPos = Vec3d.ZERO;
    private static Vec3d entityPos;
    private static Vec3d parkTarget;
    private static String lastStyle;
    private static NamesHelper.Spec spec;
    private static Perspective perspective;
    private static int tickCount;
    private static float viewYawAnchor;
    private static float demand;
    private static float indicatorClock;
    private static boolean wantsHop;
    private static boolean engineStarted;
    private static boolean doorSoundPlayed;
    private static final List<Vector3f> ENTRY_PATH = new ArrayList<>();
    private static float[] devCamera;
    private static String preloadedStyle = "";
    private static String statusText = "";
    private static int statusTicks;

    private SpecHelper() {
    }

    public static NamesHelper.Spec spec() {
        String style = RealisticCars.get().style();
        if (spec == null || !style.equals(lastStyle)) {
            lastStyle = style;
            spec = NamesHelper.get(style);
        }

        return spec;
    }

    public static float scale(NamesHelper.Spec spec) {
        if (!spec.car()) {
            return 1.0F;
        } else {
            ClientPlayerEntity player = MinecraftClient.getInstance().player;
            float f = player == null ? 1.0F : Math.clamp(player.getScale(), 0.5F, 2.0F);
            return f * RealisticCars.get().carScale();
        }
    }

    public static void tick(MinecraftClient client) {
        if (clientWorld != client.world) {
            clear();
            clientWorld = client.world;
        }

        if (!RealisticCars.get().isEnabled() || client.world == null || client.player == null || !client.player.isAlive()) {
            clear();
        } else if (!available(client)) {
            if (MOUNTS_MOTION.riding()) {
                dismount();
            }

            entityPos = client.player.getEntityPos();
            EngineSound.stop();
        } else if (client.isPaused()) {
            EngineSound.stop();
        } else {
            tickCount++;
            if (statusTicks > 0) {
                statusTicks--;
            }

            String style = RealisticCars.get().style();
            if (!style.equals(lastStyle)) {
                boolean visible = MOUNTS_MOTION.visible();
                spec();
                if (visible) {
                    clear();
                    summon();
                }
            }

            NamesHelper.Spec spec2 = spec();
            if (!style.equals(preloadedStyle) && PipelineHelper.acquire(spec2.id()) != null) {
                preloadedStyle = style;
            }

            CompositeHelper.warmUp();
            if (!MOUNTS_MOTION.visible()) {
                entityPos = client.player.getEntityPos();
                EngineSound.stop();
            } else {
                Vec3d entityPos2 = client.player.getEntityPos();
                Vec3d vec = entityPos == null ? Vec3d.ZERO : entityPos2.subtract(entityPos);
                double horizontalLength = vec.horizontalLength();
                if (entityPos != null && entityPos2.squaredDistanceTo(entityPos) > 64.0) {
                    if (MOUNTS_MOTION.riding()) {
                        carPos = entityPos2;
                        prevCarPos = entityPos2;
                        MOUNTS_GROUND.reset();
                        MOTION.reset(client.player.getYaw());
                    }

                    entityPos = entityPos2;
                } else {
                    entityPos = entityPos2;
                    boolean controlsAvailable2 = controlsAvailable(client);
                    if (MOUNTS_MOTION.riding() && controlsAvailable2 && client.options.sneakKey.isPressed()) {
                        dismount();
                    }

                    boolean entering2 = entering();
                    if (entering2 && !doorSoundPlayed && spec2.kind() == NamesHelper.CarKind.CAR && MOUNTS_MOTION.boarding(1.0F) > (spec2.x5() ? 0.9F : 0.62F)) {
                        doorSoundPlayed = true;
                        playSound(SoundEvents.BLOCK_IRON_DOOR_CLOSE, 0.72F, 0.55F);
                    }

                    if (MOUNTS_MOTION.riding() && !entering2 && !engineStarted) {
                        engineStarted = true;
                        EngineSound.start(spec2);
                    }

                    if (MOUNTS_MOTION.riding() && client.player.getAbilities().flying) {
                        dismount();
                    }

                    prevCarPos = carPos;
                    boolean flag4 = client.player.isOnGround() || !MOUNTS_GROUND.airborne();
                    if (MOUNTS_MOTION.riding()) {
                        if (!spec2.car() && !client.isIntegratedServerRunning()) {
                            MOTION.heading(client.player.getYaw());
                        }

                        float f = controlsAvailable2 && !entering2 && (spec2.car() || client.isIntegratedServerRunning())
                            ? (client.options.leftKey.isPressed() ? 1 : 0) - (client.options.rightKey.isPressed() ? 1 : 0)
                            : 0.0F;
                        MOTION.tick(0.05F, entering2 ? 0.0 : vec.x, entering2 ? 0.0 : vec.z, f, flag4, controlsAvailable2 && !entering2, spec2);
                        MOUNTS_MOTION.tickDriving(
                            0.05F, entering2 ? 0.0F : (float)(horizontalLength * 20.0), MOTION.yaw(1.0F), MOTION.steering(1.0F), false
                        );
                    } else {
                        MOUNTS_MOTION.tick(0.05F, 0.0F, MOUNTS_MOTION.yaw(1.0F), false);
                    }

                    float demand2 = MOUNTS_MOTION.riding() && controlsAvailable2 && !entering2
                        ? (client.options.forwardKey.isPressed() ? 1 : 0) - (client.options.backKey.isPressed() ? 1 : 0)
                        : 0.0F;
                    demand = demand2;
                    int gear = DRIVE.gear();
                    DRIVE.tick(
                        0.05F,
                        MOUNTS_MOTION.riding() && !entering2,
                        spec2,
                        demand2,
                        MOUNTS_MOTION.riding() && !entering2 ? MOTION.speed() : 0.0F,
                        MOTION.signedDistance() * 20.0F,
                        -MOTION.steering(1.0F),
                        RealisticCars.get().acceleration(),
                        RealisticCars.get().manualGearbox(),
                        MOUNTS_GROUND.landing(1.0F)
                    );
                    if (DRIVE.gear() != gear && controlsAvailable2) {
                        EngineSound.shift();
                        spawnShiftFlames(client);
                    }

                    indicatorClock += 0.05F;
                    wantsHop = client.isIntegratedServerRunning()
                        && MOUNTS_MOTION.riding()
                        && !entering2
                        && controlsAvailable2
                        && client.player.isOnGround()
                        && demand2 != 0.0F
                        && hasStepAhead(client, spec2, demand2);
                    if (!MOUNTS_MOTION.riding()) {
                        if (parkTarget != null) {
                            carPos = carPos.lerp(parkTarget, 0.22);
                            if (carPos.squaredDistanceTo(parkTarget) < 4.0E-4) {
                                carPos = parkTarget;
                                parkTarget = null;
                            }
                        }

                        Vec3d vec2 = carPos.subtract(prevCarPos);
                        MOTION.tick(0.05F, vec2.x, vec2.z, 0.0F, false, false, spec2);
                        if (entityPos2.squaredDistanceTo(carPos) > 16384.0) {
                            clear();
                        }
                    } else {
                        float boarding = MOUNTS_MOTION.boarding(1.0F);
                        if (boarding >= 0.999F) {
                            carPos = entityPos2;
                        } else if (boarding > 0.8F || entityPos2.squaredDistanceTo(carPos) < 0.09) {
                            carPos = carPos.lerp(entityPos2, 0.36);
                        }

                        if (controlsAvailable2 && !entering2) {
                            spawnDrivingParticles(client, horizontalLength, spec2);
                        }
                    }

                    if (MOUNTS_MOTION.visible()) {
                        MOUNTS_GROUND.tick(
                            client,
                            spec2,
                            carPos,
                            yaw(1.0F),
                            MOUNTS_MOTION.riding() ? entityPos2.y : (MOUNTS_GROUND.ready() ? MOUNTS_GROUND.y(1.0F) : carPos.y),
                            MOUNTS_MOTION.riding()
                        );
                        EngineSound.tick(
                            client,
                            MOUNTS_MOTION.riding() && controlsAvailable2 && !entering2,
                            spec2,
                            DRIVE.rpm(1.0F),
                            DRIVE.throttle(1.0F),
                            DRIVE.startup(1.0F),
                            DRIVE.gear(),
                            MOUNTS_MOTION.speed(),
                            DRIVE.stunt(1.0F),
                            MOTION.steering(1.0F)
                        );
                    }
                }
            }
        }
    }

    public static boolean available(MinecraftClient client) {
        return RealisticCars.get().isEnabled()
            && client.world != null
            && client.player != null
            && client.player.isAlive()
            && !client.player.isSpectator()
            && !client.player.hasVehicle()
            && !client.player.isSleeping()
            && !client.player.isGliding()
            && !client.player.isSwimming()
            && !client.player.isSubmergedInWater();
    }

    public static void keyAction() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (available(client)
            && client.currentScreen == null
            && client.getOverlay() == null
            && client.isWindowFocused()
            && client.mouse.isCursorLocked()) {
            boolean flag3 = InputUtil.isKeyPressed(client.getWindow(), 342) || InputUtil.isKeyPressed(client.getWindow(), 346);
            if (flag3) {
                cycle();
            } else {
                summon();
            }
        }
    }

    public static void boardAction() {
        if (controlsAvailable(MinecraftClient.getInstance()) && MOUNTS_MOTION.visible()) {
            interact();
        }
    }

    public static void interact() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (available(client)) {
            if (!MOUNTS_MOTION.visible()) {
                summon();
            } else if (MOUNTS_MOTION.riding()) {
                dismount();
            } else if (client.player.getAbilities().flying) {
                showStatus("Land before entering your ride");
            } else {
                NamesHelper.Spec spec2 = spec();
                float entryPath = buildEntryPath(spec2, toCarSpace(client.player.getEyePos()).div(scale(spec2)));
                if (!spec2.car() && !client.isIntegratedServerRunning()) {
                    entryPath = 0.35F;
                }

                if (!MOUNTS_MOTION.enter(canEnter(), entryPath)) {
                    showStatus("Come closer to your ride");
                } else {
                    DRIVE.enter(spec2);
                    MOTION.heading(MOUNTS_MOTION.yaw(1.0F));
                    if (client.isIntegratedServerRunning()) {
                        client.player.setSprinting(false);
                    }

                    viewYawAnchor = MOTION.yaw(1.0F) - MountsMotion.wrap(MOTION.yaw(1.0F) - client.player.getYaw());
                    demand = 0.0F;
                    doorSoundPlayed = false;
                    engineStarted = false;
                    if (RealisticCars.get().autoCamera()) {
                        perspective = client.options.getPerspective();
                        client.options.setPerspective(Perspective.FIRST_PERSON);
                    }

                    parkTarget = null;
                    entityPos = client.player.getEntityPos();
                    statusTicks = 0;
                }
            }
        }
    }

    private static Vector3f toCarSpace(Vec3d vec) {
        Vec3d vec2 = vec.subtract(renderPosition(1.0F));
        double radians = Math.toRadians(MOUNTS_MOTION.yaw(1.0F));
        double d = Math.cos(radians);
        double d2 = Math.sin(radians);
        return new Vector3f((float)(vec2.x * d + vec2.z * d2), (float)vec2.y, (float)(-vec2.x * d2 + vec2.z * d));
    }

    private static float buildEntryPath(NamesHelper.Spec spec, Vector3f vector3f) {
        Vector3f eye = spec.eye();
        Vector3f seat = spec.seat();
        float f = vector3f.x >= 0.0F ? 1.0F : -1.0F;
        ENTRY_PATH.clear();
        ENTRY_PATH.add(vector3f);
        if (spec.kind() != NamesHelper.CarKind.CAR) {
            ENTRY_PATH.add(new Vector3f(f * 0.55F, eye.y + 0.16F, seat.z - 0.02F));
            ENTRY_PATH.add(new Vector3f(f * 0.14F, eye.y + 0.14F, seat.z + 0.05F));
            ENTRY_PATH.add(new Vector3f(eye));
            return 0.85F;
        } else {
            float halfWidth = spec.halfWidth();
            float f2 = eye.z + 0.08F;
            ENTRY_PATH.add(new Vector3f(f * (halfWidth + 0.14F), eye.y + 0.07F, f2));
            ENTRY_PATH.add(new Vector3f(f * (halfWidth - 0.16F), eye.y - 0.05F, f2 - 0.02F));
            if (f > 0.0F) {
                ENTRY_PATH.add(new Vector3f(eye));
                return 1.2F;
            } else {
                ENTRY_PATH.add(new Vector3f(-eye.x, eye.y, eye.z));
                ENTRY_PATH.add(new Vector3f(-eye.x * 0.4F, eye.y - 0.04F, eye.z - 0.01F));
                ENTRY_PATH.add(new Vector3f(eye));
                return 2.0F;
            }
        }
    }

    public static boolean entering() {
        return MOUNTS_MOTION.riding() && MOUNTS_MOTION.boarding(1.0F) < 1.0F;
    }

    static Vector3f entryEye(float f, Vector3f vector3f) {
        if (ENTRY_PATH.size() < 2) {
            return vector3f.set(spec().eye());
        } else {
            float f2 = Math.clamp(MOUNTS_MOTION.boarding(f), 0.0F, 1.0F);
            int i = ENTRY_PATH.size() - 1;
            float f3 = f2 * f2 * (3.0F - 2.0F * f2) * i;
            int i2 = Math.min(i - 1, (int)f3);
            float f4 = f3 - i2;
            float f5 = f4 * f4;
            float f6 = f5 * f4;
            Vector3f vector3f2 = ENTRY_PATH.get(Math.max(0, i2 - 1));
            Vector3f vector3f3 = ENTRY_PATH.get(i2);
            Vector3f vector3f4 = ENTRY_PATH.get(i2 + 1);
            Vector3f vector3f5 = ENTRY_PATH.get(Math.min(i, i2 + 2));
            return vector3f.set(
                catmullRom(vector3f2.x, vector3f3.x, vector3f4.x, vector3f5.x, f4, f5, f6),
                catmullRom(vector3f2.y, vector3f3.y, vector3f4.y, vector3f5.y, f4, f5, f6),
                catmullRom(vector3f2.z, vector3f3.z, vector3f4.z, vector3f5.z, f4, f5, f6)
            );
        }
    }

    private static float catmullRom(float f, float f2, float f3, float f4, float f5, float f6, float f7) {
        return 0.5F
            * (
                2.0F * f2
                    + (f3 - f) * f5
                    + (2.0F * f - 5.0F * f2 + 4.0F * f3 - f4) * f6
                    + (3.0F * f2 - f - 3.0F * f3 + f4) * f7
            );
    }

    public static void frame(float f) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entering() && client.player != null && client.options.getPerspective().isFirstPerson()) {
            float pitch = client.player.getPitch();
            client.player.setPitch(pitch + (8.0F - pitch) * (1.0F - (float)Math.exp(-f * 5.0F)));
        }
    }

    public static void devCamera(float[] devCamera2) {
        devCamera = devCamera2;
    }

    public static float[] devCamera() {
        return devCamera;
    }

    public static void summon() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (available(client)) {
            NamesHelper.Spec spec2 = spec();
            Vec3d parkingSpot = chooseParkingSpot(
                client,
                spec2,
                client.player.getYaw(),
                new double[]{0.0, 45.0, -45.0, 90.0, -90.0, 180.0},
                Math.max(3.2, spec2.halfLength() * scale(spec2) * 0.5 + 1.9)
            );
            if (parkingSpot == null) {
                showStatus("Find a flat, open space to summon your ride");
            } else {
                restorePerspective();
                EngineSound.stop();
                DRIVE.reset();
                MOUNTS_GROUND.reset();
                demand = 0.0F;
                prevCarPos = parkingSpot;
                carPos = parkingSpot;
                BoardPrompt.reset();
                parkTarget = null;
                float prevHeading = client.player.getYaw() + 160.0F;
                MOUNTS_MOTION.summon(prevHeading);
                MOTION.reset(prevHeading);
                entityPos = client.player.getEntityPos();
                playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.85F, 0.7F);
                if (RealisticCars.get().particles()) {
                    for (int i = 0; i < 28; i++) {
                        double d = i * Math.PI * 2.0 / 28.0;
                        client.world
                            .addParticleClient(
                                ParticleTypes.END_ROD,
                                parkingSpot.x + Math.cos(d) * 1.4,
                                parkingSpot.y + 0.12,
                                parkingSpot.z + Math.sin(d) * 1.4,
                                0.0,
                                0.022,
                                0.0
                            );
                    }
                }

                statusTicks = 0;
            }
        }
    }

    private static Vec3d chooseParkingSpot(MinecraftClient client, NamesHelper.Spec spec, float f, double[] doubles, double d) {
        double radians = Math.toRadians(f);

        for (double d2 : doubles) {
            double d3 = radians + Math.toRadians(d2);
            double x = client.player.getX() - Math.sin(d3) * d;
            double z = client.player.getZ() + Math.cos(d3) * d;
            BlockPos pos = BlockPos.ofFloored(x, client.player.getY(), z);
            if (client.world.isChunkLoaded(pos)) {
                Vec3d start = new Vec3d(x, client.player.getY() + 1.5, z);
                BlockHitResult blockHitResult = client.world
                    .raycast(new RaycastContext(start, start.add(0.0, -4.5, 0.0), ShapeType.COLLIDER, FluidHandling.ANY, client.player));
                if (blockHitResult.getType() == Type.BLOCK
                    && blockHitResult.getSide() == Direction.UP
                    && client.world.getFluidState(blockHitResult.getBlockPos()).isEmpty()) {
                    Vec3d pos2 = blockHitResult.getPos();
                    double d4 = spec.halfWidth() * scale(spec);
                    double d5 = spec.halfLength() * scale(spec);
                    double d6 = spec.height() * scale(spec);
                    double d7 = radians + Math.toRadians(160.0);
                    double d8 = Math.abs(Math.cos(d7)) * d4 + Math.abs(Math.sin(d7)) * d5;
                    double d9 = Math.abs(Math.sin(d7)) * d4 + Math.abs(Math.cos(d7)) * d5;
                    Box box = new Box(pos2.x - d8, pos2.y + 0.05, pos2.z - d9, pos2.x + d8, pos2.y + d6, pos2.z + d9);
                    if (client.world.isSpaceEmpty(client.player, box)) {
                        boolean flag3 = true;

                        for (int i = 0; i < 4; i++) {
                            double d10 = (i % 2 == 0 ? -0.72 : 0.72) * d4;
                            double d11 = (i < 2 ? -0.72 : 0.72) * d5;
                            Vec3d start2 = pos2.add(
                                d10 * Math.cos(d7) - d11 * Math.sin(d7), 0.25, d10 * Math.sin(d7) + d11 * Math.cos(d7)
                            );
                            BlockHitResult raycast = client.world
                                .raycast(
                                    new RaycastContext(
                                        start2, start2.add(0.0, -0.7, 0.0), ShapeType.COLLIDER, FluidHandling.NONE, client.player
                                    )
                                );
                            if (raycast.getType() != Type.BLOCK) {
                                flag3 = false;
                                break;
                            }
                        }

                        if (flag3) {
                            return pos2;
                        }
                    }
                }
            }
        }

        return null;
    }

    public static boolean canEnter() {
        MinecraftClient client = MinecraftClient.getInstance();
        NamesHelper.Spec spec2 = spec();
        double d = Math.max(3.4, spec2.halfLength() * scale(spec2) + 0.9);
        if (MOUNTS_MOTION.visible() && !MOUNTS_MOTION.riding() && available(client) && !(client.player.squaredDistanceTo(carPos) > d * d)) {
            Vec3d end = carPos.add(0.0, 0.7, 0.0);
            BlockHitResult blockHitResult = client.world
                .raycast(new RaycastContext(client.player.getEyePos(), end, ShapeType.COLLIDER, FluidHandling.NONE, client.player));
            return blockHitResult.getType() == Type.MISS || blockHitResult.getPos().squaredDistanceTo(end) < 0.25;
        } else {
            return false;
        }
    }

    public static void dismount() {
        if (MOUNTS_MOTION.riding()) {
            MinecraftClient client = MinecraftClient.getInstance();
            NamesHelper.Spec spec2 = spec();
            MOUNTS_MOTION.leave();
            DRIVE.leave();
            demand = 0.0F;
            EngineSound.stop();
            parkTarget = chooseParkingSpot(
                client,
                spec2,
                MOUNTS_MOTION.yaw(1.0F) - 160.0F,
                new double[]{160.0, 0.0, -20.0, 20.0, 90.0, -90.0},
                spec2.halfLength() * scale(spec2) + 1.1
            );
            restorePerspective();
            statusTicks = 0;
        }
    }

    public static void cycle() {
        clear();
        RealisticCars.get().nextStyle();
        spec();
        summon();
    }

    public static void clear() {
        MOUNTS_MOTION.clear();
        DRIVE.reset();
        MOUNTS_GROUND.reset();
        MOTION.reset(0.0F);
        demand = 0.0F;
        viewYawAnchor = 0.0F;
        EngineSound.stop();
        restorePerspective();
        entityPos = null;
        parkTarget = null;
        statusTicks = 0;
        BoardPrompt.reset();
    }

    private static void restorePerspective() {
        if (perspective != null) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.options.getPerspective() == Perspective.FIRST_PERSON) {
                client.options.setPerspective(perspective);
            }

            perspective = null;
        }
    }

    private static void spawnDrivingParticles(MinecraftClient client, double d, NamesHelper.Spec spec) {
        if (RealisticCars.get().particles() && spec.hasEngine()) {
            if (!spec.bike() && Math.abs(MOTION.steering(1.0F)) > 0.75F && MOUNTS_MOTION.speed() > 4.6F && tickCount % 2 == 0) {
                for (int i = 2; i < 4; i++) {
                    NamesHelper.Wheel data = spec.wheels()[i];
                    if (data != null) {
                        Vec3d vec = carPointToWorld(data.center().x, 0.05F, data.center().z);
                        client.world.addParticleClient(ParticleTypes.CLOUD, vec.x, vec.y, vec.z, 0.0, 0.01, 0.0);
                    }
                }
            }

            int i2 = !(DRIVE.throttle(1.0F) > 0.45F) && !(DRIVE.stunt(1.0F) > 0.2F) ? 7 : 2;
            if (tickCount % i2 == 0) {
                double radians = Math.toRadians(yaw(1.0F));

                for (Vector3f exhaust : spec.exhausts()) {
                    Vec3d vec2 = carPointToWorld(exhaust.x, exhaust.y, exhaust.z);
                    double d2 = 0.028 + DRIVE.throttle(1.0F) * 0.055 + DRIVE.stunt(1.0F) * 0.025;
                    client.world
                        .addParticleClient(
                            ParticleTypes.SMOKE, vec2.x, vec2.y, vec2.z, Math.sin(radians) * d2, 0.012, -Math.cos(radians) * d2
                        );
                }
            }
        }
    }

    private static void spawnShiftFlames(MinecraftClient client) {
        NamesHelper.Spec spec2 = spec();
        if (RealisticCars.get().particles() && !(DRIVE.rpm(1.0F) < 0.5F)) {
            for (Vector3f exhaust : spec2.exhausts()) {
                Vec3d vec = carPointToWorld(exhaust.x, exhaust.y, exhaust.z - 0.05F);
                client.world.addParticleClient(ParticleTypes.SMALL_FLAME, vec.x, vec.y, vec.z, 0.0, 0.003, 0.0);
            }
        }
    }

    private static Vec3d carPointToWorld(float f, float f2, float f3) {
        return CompositeHelper.worldPoint(f, f2, f3, 1.0F);
    }

    private static boolean hasStepAhead(MinecraftClient client, NamesHelper.Spec spec, float f) {
        double radians = Math.toRadians(yaw(1.0F));
        double d = -Math.sin(radians) * f;
        double d2 = Math.cos(radians) * f;
        Vec3d entityPos = client.player.getEntityPos();
        Box boundingBox = client.player.getBoundingBox();

        for (double d3 : new double[]{0.45, 0.85}) {
            Box box = boundingBox.offset(d * d3, 0.07, d2 * d3);
            if (!client.world.isSpaceEmpty(client.player, box)) {
                Box box2 = boundingBox.offset(d * d3, 1.15, d2 * d3);
                return client.world.isSpaceEmpty(client.player, box2) && client.world.isSpaceEmpty(client.player, boundingBox.offset(0.0, 1.25, 0.0));
            }
        }

        return false;
    }

    public static boolean controlsAvailable(MinecraftClient client) {
        return available(client)
            && client.currentScreen == null
            && client.getOverlay() == null
            && !client.isPaused()
            && client.isWindowFocused()
            && client.mouse.isCursorLocked();
    }

    public static void action() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (mounted() && controlsAvailable(client)) {
            NamesHelper.Spec spec2 = spec();
            if (spec2.kind() == NamesHelper.CarKind.BICYCLE) {
                EngineSound.horn();
            } else if (DRIVE.action()) {
                EngineSound.stunt(spec2);
                setStatus(actionLabel());
            }
        }
    }

    public static void horn() {
        if (mounted() && controlsAvailable(MinecraftClient.getInstance())) {
            EngineSound.horn();
        }
    }

    public static void shift(int i) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (mounted() && controlsAvailable(client) && DRIVE.shift(i)) {
            boolean flag3 = !RealisticCars.get().manualGearbox();
            RealisticCars.get().manualGearbox(true);
            EngineSound.shift();
            spawnShiftFlames(client);
            if (flag3) {
                showStatus("Manual · Gear " + DRIVE.gear());
            } else {
                setStatus("Manual · Gear " + DRIVE.gear());
            }
        }
    }

    public static float pedal(float f) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!mounted() || !controlsAvailable(client)) {
            return 0.0F;
        } else if (RealisticCars.get().smoothThrottle() && client.player.isOnGround() && !client.player.getAbilities().flying) {
            boolean manualGearbox = RealisticCars.get().manualGearbox();
            if (spec().car()) {
                return DRIVE.pedal(f, manualGearbox);
            } else {
                return client.isIntegratedServerRunning() ? f * DRIVE.inputScale(manualGearbox) : f;
            }
        } else {
            return f;
        }
    }

    public static boolean driving() {
        return mounted() && available(MinecraftClient.getInstance());
    }

    public static boolean wantsHop() {
        return wantsHop;
    }

    public static Vec2f drivingInput(Vec2f vec2f) {
        if (!driving()) {
            return vec2f;
        } else {
            MinecraftClient client = MinecraftClient.getInstance();
            if (!client.isIntegratedServerRunning() && !spec().car()) {
                return vec2f;
            } else if (!controlsAvailable(client)) {
                return Vec2f.ZERO;
            } else if (entering()) {
                return inputTowardsCar(client);
            } else {
                Motion.MoveInput data = MOTION.input(vec2f.y, client.player.getYaw());
                return new Vec2f(data.sideways(), data.forward());
            }
        }
    }

    private static Vec2f inputTowardsCar(MinecraftClient client) {
        Vec3d vec = carPos.subtract(client.player.getEntityPos());
        double horizontalLength = vec.horizontalLength();
        if (horizontalLength < 0.12) {
            return Vec2f.ZERO;
        } else {
            float f = (float)Math.min(1.0, horizontalLength / 0.45);
            double radians = Math.toRadians(MountsMotion.wrap((float)Math.toDegrees(Math.atan2(-vec.x, vec.z)) - client.player.getYaw()));
            return new Vec2f((float)(-Math.sin(radians)) * f, (float)Math.cos(radians) * f);
        }
    }

    public static float cameraYawOffset(float f) {
        if (driving() && (spec().car() || MinecraftClient.getInstance().isIntegratedServerRunning())) {
            float f2 = MOTION.yaw(f) - viewYawAnchor;
            if (!entering()) {
                return f2;
            } else {
                float f3 = Math.clamp((boarding(f) - 0.08F) / 0.8F, 0.0F, 1.0F);
                return f2 * f3 * f3 * (3.0F - 2.0F * f3);
            }
        } else {
            return 0.0F;
        }
    }

    public static float speedKmh(float f) {
        return driving() ? MOTION.speedKmh(f) : 0.0F;
    }

    public static int dashboardGear() {
        if (driving() && !(startup(1.0F) < 0.1F)) {
            if (MOTION.signedDistance() >= -0.002F && (demand >= 0.0F || MOTION.speedKmh(1.0F) >= 0.4F)) {
                return demand == 0.0F && MOTION.speedKmh(1.0F) < 0.2F ? 0 : gear();
            } else {
                return -1;
            }
        } else {
            return 0;
        }
    }

    public static String actionLabel() {
        return switch (spec().kind()) {
            case MOTORBIKE -> "Wheelie";
            case BICYCLE -> "Bell";
            default -> "Rev engine";
        };
    }

    public static float throttle(float f) {
        return DRIVE.throttle(f);
    }

    public static float rpm(float f) {
        return DRIVE.rpm(f);
    }

    public static float startup(float f) {
        return DRIVE.startup(f);
    }

    public static float stunt(float f) {
        return DRIVE.stunt(f);
    }

    public static float brake(float f) {
        return DRIVE.brake(f);
    }

    public static int gear() {
        return DRIVE.gear();
    }

    public static float actionCooldown() {
        return DRIVE.cooldown();
    }

    public static float demand() {
        return demand;
    }

    public static float indicatorClock() {
        return indicatorClock;
    }

    public static void pose(MountsPose carTransform, float f) {
        NamesHelper.Spec spec2 = spec();
        carTransform.yaw = yaw(f);
        carTransform.groundPitch = MOUNTS_GROUND.pitch(f);
        carTransform.groundRoll = MOUNTS_GROUND.roll(f);
        carTransform.bodyPitch = Math.clamp(DRIVE.pitch(f), -0.06F, 0.06F);
        carTransform.bodyRoll = DRIVE.bank(f);
        float f2 = (float)Math.sin(startup(f) * Math.PI) * (float)Math.sin(time(f) * 32.0F) * 0.006F;
        float f3 = spec2.hasEngine() && mounted()
            ? (float)Math.sin(time(f) * 44.0F) * 0.0014F * (1.0F - Math.min(1.0F, speed() / 3.0F))
            : 0.0F;
        carTransform.heave = DRIVE.heave(f)
            + f2
            + f3
            + (spec2.bike() ? 0.0F : (float)Math.sin(time(f) * 11.0F) * 0.004F * Math.min(1.0F, speed() / 5.6F));
        float f4 = spec2.kind() == NamesHelper.CarKind.MOTORBIKE ? 0.15F : (spec2.kind() == NamesHelper.CarKind.BICYCLE ? -0.075F : 0.0F);
        carTransform.lean = -DRIVE.lean(f) + f4 * (1.0F - boarding(f));
        carTransform.wheelie = spec2.kind() == NamesHelper.CarKind.MOTORBIKE ? DRIVE.stunt(f) * 0.62F : 0.0F;
        carTransform.steer = MOTION.steering(f);
        float f5 = Math.clamp(boarding(f), 0.0F, 1.0F);
        carTransform.door = (float)Math.sin(Math.PI * f5) * (!ENTRY_PATH.isEmpty() && !(ENTRY_PATH.getFirst().x >= 0.0F) ? -1 : 1);
        carTransform.wheelAngle = MOTION.angleRadians(spec2, f);
        carTransform.crank = MOTION.crank(f);
        carTransform.swing = 0.0F;

        for (int i = 0; i < 4; i++) {
            carTransform.spin[i] = MOTION.spin(i, f);
            carTransform.travel[i] = MOUNTS_GROUND.travel(i, f);
        }

        carTransform.needleSpeed = speedKmh(f);
        carTransform.needleRpm = rpm(f);
    }

    private static void playSound(SoundEvent sound, float pitch, float f) {
        RealisticCars realisticCars = RealisticCars.get();
        if (realisticCars.sounds() && realisticCars.volume() > 0.0F) {
            MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(sound, pitch, f * realisticCars.volume()));
        }
    }

    private static void setStatus(String status) {
        statusText = status;
        statusTicks = 90;
    }

    private static void showStatus(String status) {
        setStatus(status);
        Notifications.show(Notifications.Kind.INFO, "Realistic Cars", status);
    }

    public static String notice() {
        return statusTicks > 0 ? statusText : "";
    }

    public static String boardKeyName() {
        return KeyName.keyName(RealisticCars.get().boardKey());
    }

    public static boolean visible() {
        return RealisticCars.get().isEnabled() && MOUNTS_MOTION.visible();
    }

    public static boolean mounted() {
        return visible() && MOUNTS_MOTION.riding();
    }

    public static String style() {
        return spec().name();
    }

    public static boolean bike() {
        return spec().bike();
    }

    public static Vec3d renderPosition(float deltaTicks) {
        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d vec = mounted() && MOUNTS_MOTION.boarding(1.0F) >= 0.999F && client.player != null
            ? client.player.getLerpedPos(deltaTicks)
            : prevCarPos.lerp(carPos, Math.clamp(deltaTicks, 0.0F, 1.0F));
        return MOUNTS_GROUND.ready() ? new Vec3d(vec.x, MOUNTS_GROUND.y(deltaTicks), vec.z) : vec;
    }

    public static float yaw(float f) {
        return MOUNTS_MOTION.yaw(f);
    }

    public static float speed() {
        return MOUNTS_MOTION.speed();
    }

    public static float steering() {
        return steering(1.0F);
    }

    public static float steering(float f) {
        return mounted() ? MOTION.steering(f) : MOUNTS_MOTION.steering();
    }

    public static float boarding(float f) {
        float boarding = MOUNTS_MOTION.boarding(f);
        return !(boarding <= 0.0F) && !(boarding >= 1.0F) && spec().car() ? boarding * boarding * (3.0F - 2.0F * boarding) : boarding;
    }

    public static float time(float f) {
        return MOUNTS_MOTION.time(f);
    }

    public static float crank(float f) {
        return MOTION.crank(f);
    }

    public static float lean(float f) {
        return DRIVE.lean(f);
    }
}
