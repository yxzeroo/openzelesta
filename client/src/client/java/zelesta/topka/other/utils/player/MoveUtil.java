package zelesta.topka.other.utils.player;

import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.movement.MoveFix;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class MoveUtil implements IMinecraft {
    public static boolean isMoving() {
        return mc.player != null && (mc.player.input.getMovementInput().y != 0.0F || mc.player.input.getMovementInput().x != 0.0F);
    }

    public static float getDirection() {
        float yaw = mc.player.getYaw();
        float f = mc.player.input.playerInput.forward() ? 1.0F : 0.0F;
        if (mc.player.input.playerInput.backward()) {
            f = -1.0F;
        }

        if (f == 0.0F) {
            if (mc.player.input.playerInput.left()) {
                yaw -= 90.0F;
            }

            if (mc.player.input.playerInput.right()) {
                yaw += 90.0F;
            }
        } else {
            boolean left = mc.player.input.playerInput.left();
            float f2 = f * 45.0F;
            if (left) {
                yaw -= f2;
            }

            if (mc.player.input.playerInput.right()) {
                yaw += f2;
            }
        }

        if (f < 0.0F) {
            yaw += -180.0F;
        }

        return (float)Math.toRadians(yaw);
    }

    public static double getDegreesRelativeToView(Vec3d vec, float f) {
        return Math.toDegrees(MathHelper.wrapDegrees((float)Math.atan2(-vec.x, vec.z) - Math.toRadians(MathHelper.wrapDegrees(f))));
    }

    public static PlayerInput getDirectionalInputForDegrees(PlayerInput playerInput, double d) {
        return getDirectionalInputForDegrees(playerInput, d, 20.0F);
    }

    public static void setSpeed(double speed) {
        if (mc.player != null) {
            float yaw = mc.player.getYaw();
            double radians = Math.toRadians(yaw);
            Vec2f movementInput = mc.player.input.getMovementInput();
            float y = movementInput.y;
            float x = movementInput.x;
            double x2;
            double z;
            if (y > 0.0F) {
                x2 = 0.0 - speed * Math.sin(radians);
                z = 0.0 + speed * Math.cos(radians);
            } else {
                x2 = 0.0;
                z = 0.0;
            }

            if (y < 0.0F) {
                x2 += Math.sin(radians) * speed;
                z -= speed * Math.cos(radians);
            }

            if (x > 0.0F) {
                x2 += speed * Math.cos(radians);
                z += speed * Math.sin(radians);
            }

            if (!(x > 0.0F) && x != 0.0F && x < 0.0F) {
                double d = Math.cos(radians);
                z -= speed * Math.sin(radians);
                x2 -= speed * d;
            }

            if (x > 0.0F && y > 0.0F) {
                double d2 = yaw + 45.0F;
                x2 = speed * Math.cos(Math.toRadians(d2));
                z = speed * Math.sin(Math.toRadians(d2));
            }

            if (!(x > 0.0F) && x != 0.0F && x < 0.0F && y > 0.0F) {
                double d3 = yaw - 45.0F;
                double d4 = Math.cos(Math.toRadians(d3));
                z = -Math.sin(Math.toRadians(d3)) * speed;
                x2 = -d4 * speed;
            }

            if (x > 0.0F && y < 0.0F) {
                double d5 = yaw + 135.0F;
                x2 = -Math.cos(Math.toRadians(d5)) * speed;
                z = -Math.sin(Math.toRadians(d5)) * speed;
            }

            if (x < 0.0F && y < 0.0F) {
                double d6 = yaw - 135.0F;
                x2 = speed * Math.cos(Math.toRadians(d6));
                z = speed * Math.sin(Math.toRadians(d6));
            }

            mc.player.setVelocity(x2, mc.player.getVelocity().y, z);
        }
    }

    public static PlayerInput getDirectionalInputForDegrees(PlayerInput playerInput, double d, float f) {
        boolean forward = playerInput.forward();
        boolean backward = playerInput.backward();
        boolean left = playerInput.left();
        boolean right = playerInput.right();
        if (d >= f - 90.0F && d <= 90.0F - f) {
            forward = true;
        } else if (d < -90.0F - f) {
            backward = true;
        } else if (d > f + 90.0F) {
            backward = true;
        }

        if (d >= f + 0.0F && d <= 180.0F - f) {
            right = true;
        } else if (d >= f - 180.0F) {
            double d2 = 0.0F - f;
            if (!(d > d2) && d <= d2) {
                left = true;
            }
        }

        return new PlayerInput(forward, backward, left, right, playerInput.jump(), playerInput.sneak(), playerInput.sprint());
    }

    public static void targetMovement() {
        float[] movement = getMovementFromKeys();
        float forward = movement[0];
        float strafe = movement[1];
        if (forward == 0.0F && strafe == 0.0F) {
            return;
        }

        Box boundingBox = AttackAura.target.getBoundingBox();
        double x = MathHelper.lerp(Math.random(), boundingBox.minX, boundingBox.maxX);
        double y = MathHelper.lerp(Math.random(), boundingBox.minY, boundingBox.maxY);
        double z = MathHelper.lerp(Math.random(), boundingBox.minZ, boundingBox.maxZ);
        Vec3d direction = new Vec3d(
            x,
            MathHelper.clamp(y, AttackAura.target.getY() + 0.2, AttackAura.target.getY() + AttackAura.target.getHeight() - 0.2),
            z
        ).subtract(mc.player.getEyePos()).normalize();
        double yaw = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0);
        double angle = MathHelper.wrapDegrees(
            Math.toDegrees(direction(mc.player.isFlyingVehicle() ? mc.player.getYaw() : (float)yaw, forward, strafe))
        );
        float closestForward = 0.0F;
        float closestStrafe = 0.0F;
        float closestDifference = Float.MAX_VALUE;

        for (float predictedForward = -1.0F; predictedForward <= 1.0F; predictedForward++) {
            for (float predictedStrafe = -1.0F; predictedStrafe <= 1.0F; predictedStrafe++) {
                if (predictedStrafe != 0.0F || predictedForward != 0.0F) {
                    double predictedAngle = MathHelper.wrapDegrees(
                        Math.toDegrees(direction(mc.player.getYaw(), predictedForward, predictedStrafe))
                    );
                    double difference = Math.abs(MathHelper.wrapDegrees(angle - predictedAngle));
                    if (difference < closestDifference) {
                        closestDifference = (float)difference;
                        closestForward = predictedForward;
                        closestStrafe = predictedStrafe;
                    }
                }
            }
        }

        mc.options.forwardKey.setPressed(closestForward > 0.0F);
        mc.options.backKey.setPressed(closestForward < 0.0F);
        mc.options.leftKey.setPressed(closestStrafe > 0.0F);
        mc.options.rightKey.setPressed(closestStrafe < 0.0F);
    }

    public static float[] getMovementFromKeys() {
        float f = InputUtil.isKeyPressed(mc.getWindow(), mc.options.forwardKey.getDefaultKey().getCode()) ? 1.0F : 0.0F;
        if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.backKey.getDefaultKey().getCode())) {
            f += -1.0F;
        }

        float f2 = InputUtil.isKeyPressed(mc.getWindow(), mc.options.leftKey.getDefaultKey().getCode()) ? 1.0F : 0.0F;
        if (InputUtil.isKeyPressed(mc.getWindow(), mc.options.rightKey.getDefaultKey().getCode())) {
            f2 += -1.0F;
        }

        return new float[]{f, f2};
    }

    public static double[] calculateDirection(double d) {
        float[] movementFromKeys = getMovementFromKeys();
        return calculateDirection(movementFromKeys[0], movementFromKeys[1], d);
    }

    public static double[] calculateDirection(float f, float f2, double d) {
        float yaw = mc.player.getYaw();
        float f3;
        float f4;
        if (f == 0.0F) {
            f3 = f;
            f4 = f2;
        } else {
            float f5 = 45.0F + yaw;
            float f6 = -45.0F + yaw;
            if (!(f2 > 0.0F)) {
                if (f2 < 0.0F) {
                    if (f > 0.0F) {
                        yaw = f5;
                        f3 = 1.0F;
                        f4 = 0.0F;
                    } else {
                        yaw = f6;
                        f3 = -1.0F;
                        f4 = 0.0F;
                    }
                } else if (f > 0.0F) {
                    f3 = 1.0F;
                    f4 = 0.0F;
                } else {
                    f3 = -1.0F;
                    f4 = 0.0F;
                }
            } else if (f > 0.0F) {
                yaw = f6;
                f3 = 1.0F;
                f4 = 0.0F;
            } else {
                yaw = f5;
                f3 = -1.0F;
                f4 = 0.0F;
            }
        }

        double d2 = yaw + 90.0F;
        double d3 = Math.sin(Math.toRadians(d2));
        double d4 = Math.cos(Math.toRadians(d2));
        double[] doubles = new double[2];
        double d5 = f4 * d;
        double d6 = f3 * d;
        doubles[0] = d3 * d5 + d4 * d6;
        doubles[1] = d3 * d6 - d4 * d5;
        return doubles;
    }

    public static void fixMovement(EventMoveInput event, float f, float f2) {
        MoveFix.get().apply(event, f, f2);
    }

    public static void remapMovement(EventMoveInput event, float f, float f2) {
        if (event.getForward() != 0.0F || event.getStrafe() != 0.0F) {
            setMovementYaw(event, f, calcMoveYaw(f2, event.getForward(), event.getStrafe()));
        }

        event.setFixed(true);
    }

    public static void setMovementYaw(EventMoveInput event, float f, float f2) {
        double d = Math.round(MathHelper.wrapDegrees(f2 - f) / 45.0F) * Math.PI * 0.25;
        event.setForward((float)Math.round(Math.cos(d)));
        event.setStrafe((float)(0L - Math.round(Math.sin(d))));
    }

    public static double direction(float f, float f2, float f3) {
        if (f2 < 0.0F) {
            f += 180.0F;
        }

        float forward = 1.0F;
        if (f2 < 0.0F) {
            forward = -0.5F;
        }

        if (f2 > 0.0F) {
            forward = 0.5F;
        }

        if (f3 > 0.0F) {
            f -= 90.0F * forward;
        }

        if (f3 < 0.0F) {
            f += 90.0F * forward;
        }

        return Math.toRadians(f);
    }

    public static float calcMoveYaw(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(39681, f, f2, f3);
    }

    public static float calcStrafeMultiplier(float f, float f2) {
        return PreLaunch.invokeNativeF2(39682, f, f2);
    }

    public static float calcForwardMultiplier(float f, float f2) {
        return PreLaunch.invokeNativeF2(39683, f, f2);
    }

    public static float calcFriction(float f, float f2, float f3) {
        return PreLaunch.invokeNativeF3(39684, f, f2, f3);
    }

    public static float calcJumpMotion(float f, float f2) {
        return PreLaunch.invokeNativeF2(39685, f, f2);
    }

    public static float calcAirResistance(float f, float f2) {
        return PreLaunch.invokeNativeF2(39686, f, f2);
    }
}
