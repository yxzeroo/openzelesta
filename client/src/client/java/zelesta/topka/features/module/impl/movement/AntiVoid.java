package zelesta.topka.features.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.MoveEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Anti Void",
    category = Category.MOVEMENT,
    desc = "Stops you from falling into the void"
)
@Environment(EnvType.CLIENT)
public class AntiVoid extends Module {
    private static final double DOUBLE_NEG_0_06 = -0.06;
    private static final double DOUBLE_NEG_0_04 = -0.04;
    private static final double SETBACK_OFFSET_Y = 5.0;
    private static final int SETBACK_INTERVAL_TICKS = 20;
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Freeze", "Setback", "Glide");
    private final SliderSetting fallDistance = new SliderSetting(this, "Fall distance", 5.0F, 2.0F, 20.0F, 1.0F);
    private boolean catching;
    private int catchTicks;
    private double highestY = Double.NEGATIVE_INFINITY;

    public static AntiVoid get() {
        return Instance.get(AntiVoid.class);
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player != null && mc.world != null) {
            if (!this.canCatch()) {
                this.resetState();
            } else {
                this.highestY = Math.max(this.highestY, mc.player.getY());
                boolean flag2 = this.highestY - mc.player.getY() >= this.fallDistance.getValue().floatValue();
                if ((this.catching || flag2) && this.isOverVoid()) {
                    if (!this.catching) {
                        if (event.getMovement().y >= 0.0) {
                            return;
                        }

                        this.catching = true;
                        this.catchTicks = 0;
                    }

                    Vec3d movement = event.getMovement();
                    if (this.mode.is("Glide")) {
                        this.applyMovement(event, new Vec3d(movement.x, Math.max(movement.y, -0.06), movement.z));
                    } else {
                        if (this.mode.is("Setback") && this.catchTicks % 20 == 0) {
                            mc.player
                                .networkHandler
                                .sendPacket(
                                    new PositionAndOnGround(
                                        mc.player.getX(), mc.player.getY() + SETBACK_OFFSET_Y, mc.player.getZ(), false, mc.player.horizontalCollision
                                    )
                                );
                        }

                        this.catchTicks++;
                        this.applyMovement(event, new Vec3d(0.0, this.catchTicks % 20 == 0 ? -0.04 : 0.0, 0.0));
                    }
                } else {
                    this.catching = false;
                }
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    @Override
    public void onDisable() {
        this.resetState();
    }

    private void applyMovement(MoveEvent event, Vec3d velocity) {
        event.setMovement(velocity);
        mc.player.setVelocity(velocity);
    }

    private boolean canCatch() {
        return !mc.player.isOnGround()
            && !mc.player.getAbilities().flying
            && !mc.player.isGliding()
            && !mc.player.hasVehicle()
            && !mc.player.isTouchingWater()
            && !mc.player.isClimbing()
            && !mc.player.isCreative()
            && !mc.player.isSpectator();
    }

    private boolean isOverVoid() {
        Box boundingBox = mc.player.getBoundingBox();
        return mc.world.isSpaceEmpty(mc.player, boundingBox.withMinY(Math.min(boundingBox.minY, (double)mc.world.getBottomY())));
    }

    private void resetState() {
        this.catching = false;
        this.catchTicks = 0;
        this.highestY = Double.NEGATIVE_INFINITY;
    }
}
