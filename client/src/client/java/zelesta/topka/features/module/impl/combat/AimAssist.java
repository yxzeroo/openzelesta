package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.events.orbit.EventHandler;

@ModuleInfo(
    name = "Aim Assist",
    desc = "Smooth aim assist",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AimAssist extends Module {
    private final MultiBooleanSetting invisible = new MultiBooleanSetting(
        this,
        "Targets",
        new BooleanSetting("Players", true),
        new BooleanSetting("Animals", false),
        new BooleanSetting("Mobs", false),
        new BooleanSetting("Friends", false),
        new BooleanSetting("Invisible", true)
    );
    private final SliderSetting range = new SliderSetting(this, "Range", 4.5F, 2.0F, 8.0F, 0.1F);
    private final SliderSetting fov = new SliderSetting(this, "FOV", 60.0F, 5.0F, 180.0F, 5.0F);
    private final SliderSetting speed = new SliderSetting(this, "Speed", 6.0F, 1.0F, 20.0F, 0.5F);
    private final BooleanSetting vertical = new BooleanSetting(this, "Vertical", true);
    private final BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", false);
    private final BooleanSetting onlyWithWeapon = new BooleanSetting(this, "Only with weapon", true);
    private final BooleanSetting onlyWhileClicking = new BooleanSetting(this, "Only while clicking", false);
    private long lastFrameNanos;

    @Override
    protected void onDisable() {
        this.lastFrameNanos = 0L;
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        long nanoTime = System.nanoTime();
        float f = this.lastFrameNanos == 0L ? 0.0F : Math.min(0.5F, (float)(nanoTime - this.lastFrameNanos) / 1.0E9F);
        this.lastFrameNanos = nanoTime;
        if (mc.player != null && mc.world != null && mc.currentScreen == null && !(f <= 0.0F)) {
            if (!this.onlyWhileClicking.getValue() || mc.options.attackKey.isPressed()) {
                if (!this.onlyWithWeapon.getValue() || this.isHoldingWeapon()) {
                    Vec3d cameraPosVec = mc.player.getCameraPosVec(event.getTickDelta());
                    Vec3d rotationVec = mc.player.getRotationVec(event.getTickDelta());
                    Vec3d vec = null;
                    double d = this.fov.getValue().floatValue() / 2.0;

                    for (Entity entity : mc.world.getEntities()) {
                        if (entity instanceof LivingEntity entity2 && this.isValidTarget(entity2)) {
                            Box boundingBox = entity2.getBoundingBox();
                            double distanceTo = cameraPosVec.distanceTo(boundingBox.getCenter());
                            if (!(distanceTo > this.range.getValue().floatValue() + 1.5)) {
                                Vec3d vec2 = closestPointInBox(boundingBox, cameraPosVec.add(rotationVec.multiply(distanceTo)));
                                if (!(cameraPosVec.distanceTo(vec2) > this.range.getValue().floatValue())
                                    && (this.throughWalls.getValue() || mc.player.canSee(entity2))) {
                                    double degrees = Math.toDegrees(
                                        Math.acos(MathHelper.clamp(rotationVec.dotProduct(vec2.subtract(cameraPosVec).normalize()), -1.0, 1.0))
                                    );
                                    if (degrees < d) {
                                        d = degrees;
                                        vec = vec2;
                                    }
                                }
                            }
                        }
                    }

                    if (vec != null) {
                        Vec3d vec3 = vec.subtract(cameraPosVec);
                        float f2 = (float)Math.toDegrees(Math.atan2(vec3.z, vec3.x)) - 90.0F;
                        float f3 = (float)(-Math.toDegrees(Math.atan2(vec3.y, Math.hypot(vec3.x, vec3.z))));
                        float f4 = 1.0F - (float)Math.exp(-this.speed.getValue() * f);
                        float yaw = mc.player.getYaw();
                        mc.player.setYaw(yaw + MathHelper.wrapDegrees(f2 - yaw) * f4);
                        if (this.vertical.getValue()) {
                            float pitch = mc.player.getPitch();
                            mc.player.setPitch(MathHelper.clamp(pitch + (f3 - pitch) * f4, -90.0F, 90.0F));
                        }
                    }
                }
            }
        }
    }

    private static Vec3d closestPointInBox(Box box, Vec3d vec) {
        return new Vec3d(
            MathHelper.clamp(vec.x, box.minX, box.maxX),
            MathHelper.clamp(vec.y, box.minY, box.maxY),
            MathHelper.clamp(vec.z, box.minZ, box.maxZ)
        );
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity == mc.player || !entity.isAlive() || entity.isSpectator() || entity instanceof ArmorStandEntity) {
            return false;
        } else if (entity.isInvisible() && !this.invisible.getValue("Invisible")) {
            return false;
        } else if (entity instanceof PlayerEntity player) {
            if (player.isCreative()) {
                return false;
            } else {
                return Client.get().friendManager().isFriend(player.getName().getString())
                    ? this.invisible.getValue("Friends")
                    : this.invisible.getValue("Players");
            }
        } else if (entity instanceof AnimalEntity) {
            return this.invisible.getValue("Animals");
        } else {
            return entity instanceof MobEntity ? this.invisible.getValue("Mobs") : false;
        }
    }

    private boolean isHoldingWeapon() {
        return mc.player.getMainHandStack().contains(DataComponentTypes.WEAPON)
            || mc.player.getMainHandStack().getItem() instanceof AxeItem;
    }
}
