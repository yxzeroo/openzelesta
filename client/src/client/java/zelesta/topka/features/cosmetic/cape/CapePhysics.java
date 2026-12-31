package zelesta.topka.features.cosmetic.cape;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerLikeState;

@Environment(EnvType.CLIENT)
public final class CapePhysics {
    private static final float GRAVITY = 25.0F;
    private static final int SETTLE_STEPS = 8;
    private ClothSimulation simulation = new ClothSimulation();
    private boolean initialized;
    private double lastX;
    private double lastY;
    private double lastZ;

    public ClothSimulation simulation() {
        return this.simulation;
    }

    public void reset() {
        this.simulation = new ClothSimulation();
        this.initialized = false;
    }

    public void tick(AbstractClientPlayerEntity player, float f) {
        double getX = player.getX();
        double getY = player.getY();
        double getZ = player.getZ();
        if (!this.simulation.init() && this.initialized) {
            ClientPlayerLikeState state = player.getState();
            double lerpX = state.lerpX(1.0F);
            double lerpZ = state.lerpZ(1.0F);
            float bodyYaw = player.getBodyYaw();
            double d6 = Math.sin(Math.toRadians(bodyYaw));
            double d7 = -Math.cos(Math.toRadians(bodyYaw));
            boolean submergedInWater = player.isSubmergedInWater();
            float f2 = submergedInWater ? 12.0F : 6.0F;
            double d8 = Math.clamp((this.lastY - getY) * 10.0, 0.0, 1.0);
            this.simulation.setGravity(submergedInWater ? 2.5F : 25.0F);
            double radians = Math.toRadians(-player.getYaw());
            double d9 = getX - this.lastX;
            double d10 = getZ - this.lastZ;
            double d11 = Math.cos(radians) * d9 - Math.sin(radians) * d10;
            boolean inSneakingPose = player.isInSneakingPose();
            boolean flag2 = inSneakingPose && !this.simulation.isSneaking();
            float f3 = (float)((lerpX - getX) * d6 + (lerpZ - getZ) * d7 + d8 + (flag2 ? 3.0 : 0.0));
            float f4 = (float)((getY - this.lastY) * f2 + (flag2 ? 1.0 : 0.0));
            float f5 = (float)(-d11 * 2.0);
            f3 /= f;
            f4 /= f;
            f5 /= f;
            this.simulation.setSneaking(inSneakingPose);
            float f6 = 0.0F;
            float f7 = -1.0F;
            if (player.isInSwimmingPose()) {
                float radians2 = (float)Math.toRadians(player.getPitch() + 90.0F);
                float f8 = (float)Math.cos(radians2);
                float f9 = (float)Math.sin(radians2);
                f6 = -f9 * f7;
                f7 = f8 * f7;
                float f10 = f8 * f3 - f9 * f4;
                f4 = f9 * f3 + f8 * f4;
                f3 = f10;
            }

            this.simulation.setGravityDirection(f6, f7, 0.0F);
            this.simulation.applyMovement(f3, f4, f5);
            this.simulation.simulate();
            this.lastX = getX;
            this.lastY = getY;
            this.lastZ = getZ;
        } else {
            this.lastX = getX;
            this.lastY = getY;
            this.lastZ = getZ;
            this.initialized = true;

            for (int i = 0; i < SETTLE_STEPS; i++) {
                this.simulation.setGravity(25.0F);
                this.simulation.setGravityDirection(0.0F, -1.0F, 0.0F);
                this.simulation.simulate();
            }
        }
    }
}
