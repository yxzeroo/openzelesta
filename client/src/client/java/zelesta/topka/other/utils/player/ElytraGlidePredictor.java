package zelesta.topka.other.utils.player;

import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.PreLaunch;

@Environment(EnvType.CLIENT)
public final class ElytraGlidePredictor {
    private static final int SEARCH_DEPTH = 11;
    private static final float MAX_PITCH = 90.0F;
    private static final int TERRAIN_SAMPLES = 24;
    private static final double SAMPLE_SPACING = 2.0;
    private static final double DOUBLE_NEG_4096_0 = -4096.0;
    private static final float[] PITCH_OFFSETS = new float[]{-60.0F, -35.0F, -15.0F, 0.0F, 15.0F, 40.0F, 65.0F, 90.0F};
    private final Track track = new Track(TERRAIN_SAMPLES, 2.0);
    private final Terminal[] beamStates = newStates();
    private final Terminal[] nextStates = newStates();
    private final double[] beamScores = new double[PITCH_OFFSETS.length];
    private final double[] nextScores = new double[PITCH_OFFSETS.length];
    private final float[] beamPitches = new float[PITCH_OFFSETS.length];
    private final float[] nextPitches = new float[PITCH_OFFSETS.length];
    private final float[] testedPitches = new float[PITCH_OFFSETS.length];
    private final Terminal terminal = new Terminal();
    private final Terminal startState = new Terminal();
    private boolean active;
    private boolean shouldJump;
    private boolean shouldSprint;
    private boolean lastShouldJump;
    private boolean wasActive;
    private int glideGraceTicks;
    private float targetPitch;

    public boolean isActive() {
        return this.active;
    }

    public boolean shouldJump() {
        return this.shouldJump;
    }

    public boolean shouldSprint() {
        return this.shouldSprint;
    }

    public float targetPitch() {
        return this.targetPitch;
    }

    public void reset() {
        this.active = false;
        this.shouldJump = false;
        this.shouldSprint = false;
        this.lastShouldJump = false;
        this.wasActive = false;
        this.glideGraceTicks = 0;
        this.targetPitch = 0.0F;
    }

    public void update(MinecraftClient client) {
        this.active = false;
        this.shouldJump = false;
        this.shouldSprint = false;
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || player.networkHandler == null) {
            return;
        }

        if (this.canControlFlight(client, player)) {
            boolean gliding = player.isGliding();
            boolean onGround = player.isOnGround();
            if (gliding) {
                this.glideGraceTicks = 10;
            } else if (this.glideGraceTicks > 0) {
                this.glideGraceTicks--;
            }

            if (MoveUtil.isMoving()) {
                boolean flag3 = onGround || !gliding && this.canStartGliding(player);
                boolean pressed = client.options.jumpKey.isPressed();
                if (this.wasActive) {
                    pressed = this.lastShouldJump;
                }

                this.active = true;
                this.wasActive = true;
                this.shouldJump = flag3 && !pressed;
                this.shouldSprint = true;
                this.lastShouldJump = this.shouldJump;
                if (gliding || this.glideGraceTicks > 0) {
                    this.planPitch(client, player, gliding, onGround);
                }

                return;
            }

            this.lastShouldJump = false;
        } else {
            this.lastShouldJump = false;
        }

        this.wasActive = false;
    }

    private boolean canControlFlight(MinecraftClient client, ClientPlayerEntity player) {
        return client.currentScreen == null
            && !player.isSpectator()
            && !player.hasVehicle()
            && !player.isClimbing()
            && !player.isTouchingWater()
            && !player.isInLava()
            && !player.getAbilities().flying
            && this.hasGlider(player);
    }

    private boolean canStartGliding(ClientPlayerEntity player) {
        return !player.isOnGround() && !player.isTouchingWater() && this.hasGlider(player);
    }

    private boolean hasGlider(ClientPlayerEntity player) {
        EquipmentSlot[] equipmentSlots = EquipmentSlot.values();
        int length = equipmentSlots.length;
        int i = 0;

        while (i < length) {
            EquipmentSlot slot = equipmentSlots[i];
            if (!LivingEntity.canGlideWith(player.getEquippedStack(slot), slot)) {
                i++;
                continue;
            }

            return true;
        }

        return false;
    }

    private void planPitch(MinecraftClient client, ClientPlayerEntity player, boolean gliding, boolean onGround) {
        double radians = Math.toRadians(player.getYaw());
        double d = Math.sin(radians);
        double d2 = Math.cos(radians);
        this.sampleTerrain(client, player, -d, d2);
        Vec3d velocity = player.getVelocity();
        this.startState.distance = 0.0;
        this.startState.height = player.getY();
        Terminal startState = this.startState;
        double x = velocity.x;
        startState.forwardSpeed = Math.max(0.0, d2 * velocity.z + x * -d);
        this.startState.verticalSpeed = velocity.y;
        this.startState.gliding = gliding;
        this.startState.onGround = onGround;
        this.startState.jumpHeld = this.lastShouldJump;
        this.startState.glideStopCountdown = -1;
        this.targetPitch = MathHelper.clamp(this.bestPitch(player.getPitch(), this.latencyTicks(client)), -90.0F, 90.0F);
    }

    private void sampleTerrain(MinecraftClient client, ClientPlayerEntity player, double d, double d2) {
        this.track.clear();
        Vec3d entityPos = player.getEntityPos();

        for (int i = 0; i < this.track.sampleCount(); i++) {
            double spacing = this.track.sampleSpacing();
            Track track = this.track;
            double x = entityPos.x;
            double y = entityPos.y;
            double z = entityPos.z;
            double d4 = spacing * i;
            track.add(this.groundHeight(client, player, x + d4 * d, y, z + d4 * d2));
        }
    }

    private double groundHeight(MinecraftClient client, ClientPlayerEntity player, double d, double d2, double d3) {
        double y = d2 + 2.5;
        double d4 = this.raycastDown(client, player, d, y, d3, 32.0);
        if (!Double.isNaN(d4)) {
            return d4;
        }

        if (client.world.getBlockState(BlockPos.ofFloored(d, y, d3)).isAir()) {
            return -4096.0;
        }

        double d5 = d2 + 24.0;
        d4 = this.raycastDown(client, player, d, d5, d3, 21.5);
        return Double.isNaN(d4) ? d5 : d4;
    }

    private double raycastDown(MinecraftClient client, ClientPlayerEntity player, double d, double d2, double d3, double d4) {
        Vec3d start = new Vec3d(d, d2, d3);
        RaycastContext context = new RaycastContext(start, start.add(0.0, -d4, 0.0), ShapeType.COLLIDER, FluidHandling.ANY, player);
        BlockHitResult blockHitResult = client.world.raycast(context);
        return blockHitResult.getType() == Type.MISS ? Double.NaN : blockHitResult.getPos().y;
    }

    private int latencyTicks(MinecraftClient client) {
        if (client.getNetworkHandler() == null) {
            return 2;
        }

        if (client.player == null) {
            return 2;
        }

        PlayerListEntry playerListEntry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        if (playerListEntry == null) {
            return 2;
        }

        int latency = playerListEntry.getLatency();
        int i = 50;
        int i2 = latency / i;
        if (i == -1 && latency == Integer.MIN_VALUE) {
            i2 = latency;
        }

        return MathHelper.clamp(i2 + 1, 1, 6);
    }

    private float bestPitch(float f, int i) {
        float best = f;
        double bestScore = Double.NEGATIVE_INFINITY;
        int tested = 0;

        for (float offset : PITCH_OFFSETS) {
            float pitch = shiftPitch(f, offset, 90.0F);
            boolean known = false;

            for (int index = 0; index < tested; index++) {
                if (this.testedPitches[index] == pitch) {
                    known = true;
                    break;
                }
            }

            if (!known) {
                this.testedPitches[tested++] = pitch;
                double score = this.scorePitch(pitch, i);
                if (score > bestScore) {
                    best = pitch;
                    bestScore = score;
                }
            }
        }

        return best;
    }

    private double scorePitch(float f, int i) {
        Arrays.fill(this.beamScores, Double.NEGATIVE_INFINITY);
        this.beamStates[0].copyFrom(this.startState);
        this.beamScores[0] = this.stepScore(this.beamStates[0], f, i);
        this.beamPitches[0] = f;

        for (int j = 1; j < SEARCH_DEPTH; j++) {
            Arrays.fill(this.nextScores, Double.NEGATIVE_INFINITY);

            for (int k = 0; k < PITCH_OFFSETS.length; k++) {
                double d = this.beamScores[k];
                if (d != Double.NEGATIVE_INFINITY) {
                    for (int l = 0; l < PITCH_OFFSETS.length; l++) {
                        float f2 = shiftPitch(this.beamPitches[k], PITCH_OFFSETS[l], 90.0F);
                        this.terminal.copyFrom(this.beamStates[k]);
                        double d2 = this.beamScores[k];
                        double d3 = this.stepScore(this.terminal, f2, i);
                        double d4 = this.nextScores[l];
                        double d5 = d2 + d3;
                        if (d5 > d4) {
                            this.nextScores[l] = d5;
                            this.nextPitches[l] = f2;
                            this.nextStates[l].copyFrom(this.terminal);
                        }
                    }
                }
            }

            for (int m = 0; m < PITCH_OFFSETS.length; m++) {
                this.beamScores[m] = this.nextScores[m];
                this.beamPitches[m] = this.nextPitches[m];
                double d6 = this.nextScores[m];
                if (d6 != Double.NEGATIVE_INFINITY) {
                    this.beamStates[m].copyFrom(this.nextStates[m]);
                }
            }
        }

        double[] valueArray = this.beamScores;
        int length = valueArray.length;
        int i2 = 0;
        double negativeInfinity = Double.NEGATIVE_INFINITY;

        while (i2 < length) {
            negativeInfinity = Math.max(negativeInfinity, valueArray[i2]);
            i2 = i2 + 1;
        }

        return negativeInfinity;
    }

    private double stepScore(Terminal helper, float f, int glideStopCountdown) {
        double distance = helper.distance;
        double forwardSpeed = helper.forwardSpeed;
        double forwardSpeed2 = helper.forwardSpeed;
        double lowestHeightNear = this.track.lowestHeightNear(distance);
        Track track = this.track;
        double d5 = forwardSpeed + distance;
        double d6 = simulateTick(helper, f, lowestHeightNear, track.lowestHeightNear(d5), this.track.highestHeightNear(d5), glideStopCountdown) ? Math.max(0.0, forwardSpeed2) * 100.0 + 50.0 : 0.0;
        return helper.distance - distance - d6;
    }

    private static boolean simulateTick(Terminal helper, float f, double d, double d2, double d3, int glideStopCountdown) {
        boolean jumpHeld;
        if (!helper.onGround && helper.gliding) {
            jumpHeld = false;
        } else if (helper.jumpHeld) {
            jumpHeld = false;
        } else {
            jumpHeld = true;
            if (helper.onGround) {
                helper.verticalSpeed = Math.max(0.42, helper.verticalSpeed);
                helper.forwardSpeed += 0.2;
            }

            if (jumpHeld && !helper.onGround && !helper.gliding) {
                helper.gliding = true;
            }
        }

        if (helper.gliding) {
            applyGlidePhysics(helper, f);
        } else if (helper.onGround) {
            helper.forwardSpeed = (helper.forwardSpeed + 0.13) * 0.546;
            helper.verticalSpeed = (helper.verticalSpeed - 0.08) * 0.98;
        } else {
            helper.forwardSpeed = (helper.forwardSpeed + 0.026) * 0.91;
            helper.verticalSpeed = (helper.verticalSpeed - 0.08) * 0.98;
        }

        if (helper.glideStopCountdown >= 0) {
            int glideStopCountdown2 = helper.glideStopCountdown - 1;
            helper.glideStopCountdown = glideStopCountdown2;
            if (glideStopCountdown2 < 0) {
                helper.gliding = false;
            }
        }

        double height = helper.height;
        double height2 = helper.verticalSpeed + height;
        boolean flag4 = d3 > d2 + 0.6 && d3 > Math.max(helper.height, height2);
        if (flag4) {
            helper.forwardSpeed = 0.0;
        } else {
            helper.distance += helper.forwardSpeed;
        }

        double height3 = flag4 ? d2 : d3;
        if (height2 <= height3) {
            helper.height = height3;
            helper.verticalSpeed = 0.0;
            helper.onGround = true;
            if (helper.glideStopCountdown < 0 && helper.gliding) {
                helper.glideStopCountdown = glideStopCountdown;
            }
        } else {
            helper.height = height2;
            helper.onGround = false;
        }

        helper.jumpHeld = jumpHeld;
        return flag4;
    }

    private static void applyGlidePhysics(Terminal helper, float f) {
        double pitch = Math.toRadians(f);
        double cos = Math.cos(pitch);
        double speed = Math.abs(helper.forwardSpeed);
        double cosSquared = cos * cos;
        helper.verticalSpeed += 0.08 * (-1.0 + cosSquared * 0.75);
        if (helper.verticalSpeed < 0.0 && cos > 0.0) {
            double lift = helper.verticalSpeed * -0.1 * cosSquared;
            helper.forwardSpeed += lift;
            helper.verticalSpeed += lift;
        }

        if (pitch < 0.0 && cos > 0.0) {
            double lift = speed * -Math.sin(pitch) * 0.04;
            helper.forwardSpeed -= lift;
            helper.verticalSpeed += lift * 3.2;
        }

        if (cos > 0.0) {
            helper.forwardSpeed += (speed - helper.forwardSpeed) * 0.1;
        }

        helper.forwardSpeed *= 0.99;
        helper.verticalSpeed *= 0.98;
    }

    public static float shiftPitch(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(15753, f, f2, f3);
    }

    private static Terminal[] newStates() {
        Terminal[] terminals = new Terminal[PITCH_OFFSETS.length];

        for (int i = 0; i < terminals.length; i++) {
            terminals[i] = new Terminal();
        }

        return terminals;
    }

    public static float predictHeight(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(15754, f, f2, f3);
    }

    public static float predictPitchDecay(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(15755, f, f2, f3);
    }

    @Environment(EnvType.CLIENT)
    private static final class Terminal {
        private double distance;
        private double height;
        private double forwardSpeed;
        private double verticalSpeed;
        private boolean gliding;
        private boolean onGround;
        private boolean jumpHeld;
        private int glideStopCountdown;

        private void copyFrom(Terminal helper) {
        this.distance = helper.distance;
        this.height = helper.height;
        this.forwardSpeed = helper.forwardSpeed;
        this.verticalSpeed = helper.verticalSpeed;
        this.gliding = helper.gliding;
        this.onGround = helper.onGround;
        this.jumpHeld = helper.jumpHeld;
        this.glideStopCountdown = helper.glideStopCountdown;
    }
    }

    @Environment(EnvType.CLIENT)
    private static final class Track {
        private final double[] beamScores;
        private final double spacing;
        private int size;

        private Track(int i, double spacing) {
            this.beamScores = new double[i];
            this.spacing = spacing;
        }

        private int sampleCount() {
            return this.beamScores.length;
        }

        private double sampleSpacing() {
            return this.spacing;
        }

        private void clear() {
            this.size = 0;
        }

        private void add(double d) {
        if (this.size < this.beamScores.length) {
            double[] valueArray = this.beamScores;
            int i = this.size++;
            valueArray[i] = d;
        }
    }

        private double lowestHeightNear(double d) {
        if (this.size == 0) {
            return -4096.0;
        }

        int index = this.sampleIndex(d);
        double[] valueArray;
        int i2;
        if (index >= 0) {
            if (index < this.size - 1) {
                return Math.min(this.beamScores[index], this.beamScores[index + 1]);
            }

            valueArray = this.beamScores;
            i2 = this.size - 1;
        } else {
            valueArray = this.beamScores;
            i2 = 0;
        }

        return valueArray[i2];
    }

        private double highestHeightNear(double d) {
        if (this.size == 0) {
            return -4096.0;
        }

        int index = this.sampleIndex(d);
        double[] valueArray;
        int i2;
        if (index >= 0) {
            if (index < this.size - 1) {
                return Math.max(this.beamScores[index], this.beamScores[index + 1]);
            }

            valueArray = this.beamScores;
            i2 = this.size - 1;
        } else {
            valueArray = this.beamScores;
            i2 = 0;
        }

        return valueArray[i2];
    }

        private int sampleIndex(double d) {
        double d2 = d / this.spacing;
        return d2 <= 0.0 ? -1 : (int)d2;
    }
    }
}
