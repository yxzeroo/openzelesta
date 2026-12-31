package zelesta.topka.features.module.impl.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.EggItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SnowballItem;
import net.minecraft.item.TridentItem;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.aura.GcdUtil;
import zelesta.topka.other.utils.player.BallisticUtil;

@ModuleInfo(
    name = "Bow Aimbot",
    desc = "Aims bows & tridents",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class BowAimbot extends Module {
    public BooleanSetting onlyWhenUsing = new BooleanSetting(this, "Only while charging", true);
    public BooleanSetting playersSet = new BooleanSetting(this, "Attack players", true);
    public BooleanSetting mobsSet = new BooleanSetting(this, "Attack mobs", false);
    public BooleanSetting friendsSet = new BooleanSetting(this, "Attack friends", false);
    public SliderSetting range = new SliderSetting(this, "Range", 30.0F, 5.0F, 80.0F, 1.0F);
    public SliderSetting smoothH = new SliderSetting(this, "Horizontal smoothness", 0.15F, 0.01F, 1.0F, 0.01F);
    public SliderSetting smoothV = new SliderSetting(this, "Vertical smoothness", 0.15F, 0.01F, 1.0F, 0.01F);
    public SliderSetting predictMult = new SliderSetting(this, "Prediction strength", 1.0F, 0.0F, 2.0F, 0.05F);
    public BooleanSetting wallCheck = new BooleanSetting(this, "Wall check", true);
    private final Map<UUID, Vec3d[]> positionHistory = new HashMap<>();
    private LivingEntity target;

    @Override
    public void onDisable() {
        this.target = null;
        this.positionHistory.clear();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (mc.player.age % 200 == 0) {
                this.positionHistory.keySet().removeIf(uuid -> mc.world.getEntity(uuid) == null);
            }

            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof LivingEntity && !(entity instanceof ClientPlayerEntity)) {
                    UUID uuid2 = entity.getUuid();
                    Vec3d entityPos = entity.getEntityPos();
                    Vec3d[] ifAbsent = this.positionHistory.computeIfAbsent(uuid2, uuid3 -> new Vec3d[]{entityPos, entityPos, entityPos});
                    ifAbsent[2] = ifAbsent[1];
                    ifAbsent[1] = ifAbsent[0];
                    ifAbsent[0] = entityPos;
                }
            }

            if (this.onlyWhenUsing.getValue() && this.getShotParameters() == null) {
                this.target = null;
            } else {
                if (this.target == null || !this.isValidTarget(this.target)) {
                    this.updateTarget();
                }
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && mc.world != null && this.target != null && mc.currentScreen == null) {
            if (!this.isValidTarget(this.target)) {
                this.target = null;
            } else {
                ShotParameters data = this.getShotParameters();
                if (data != null) {
                    Vec3d vec3d = this.computeAimPoint(data);
                    if (vec3d != null) {
                        BallisticUtil.Solution data2 = BallisticUtil.solve(
                            Math.sqrt(vec3d.x * vec3d.x + vec3d.z * vec3d.z), vec3d.y, data.speed(), data.gravity(), data.gravityFirst()
                        );
                        if (data2 != null) {
                            float yaw = mc.player.getYaw();
                            float pitch = mc.player.getPitch();
                            float f = MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z)) - yaw);
                            float f2 = data2.pitch() - pitch;
                            Rotation rotation = new Rotation(
                                yaw + GcdUtil.quantizeStep(f * this.smoothH.getValue(), f),
                                MathHelper.clamp(pitch + GcdUtil.quantizeStep(f2 * this.smoothV.getValue(), f2), -90.0F, 90.0F)
                            );
                            RotationComponent.update(rotation, 500.0F, 500.0F, 2, 20);
                        }
                    }
                }
            }
        }
    }

    private Vec3d computeAimPoint(ShotParameters data) {
        Vec3d vec = mc.player.getEyePos().add(0.0, -0.1, 0.0);
        Vec3d vec2 = this.target.getEntityPos().add(0.0, this.target.getHeight() * 0.5, 0.0);
        Vec3d targetVelocity = this.getTargetVelocity(this.target);
        if (this.target.isOnGround() || Math.abs(targetVelocity.y) < 0.5) {
            targetVelocity = new Vec3d(targetVelocity.x, 0.0, targetVelocity.z);
        }

        Vec3d vec4 = new Vec3d(
            mc.player.getX() - mc.player.lastX,
            mc.player.isOnGround() ? 0.0 : mc.player.getY() - mc.player.lastY,
            mc.player.getZ() - mc.player.lastZ
        );
        int i = 0;
        Vec3d vec5 = vec2.subtract(vec);

        for (int j = 0; j < 8; j++) {
            vec5 = vec2.add(targetVelocity.multiply(i * this.predictMult.getValue()))
                .subtract(vec4.multiply(BallisticUtil.dragSum(i)))
                .subtract(vec);
            BallisticUtil.Solution data2 = BallisticUtil.solve(
                Math.sqrt(vec5.x * vec5.x + vec5.z * vec5.z), vec5.y, data.speed(), data.gravity(), data.gravityFirst()
            );
            if (data2 == null) {
                return null;
            }

            if (data2.ticks() == i) {
                break;
            }

            i = data2.ticks();
        }

        return vec5;
    }

    private Vec3d getTargetVelocity(LivingEntity entity) {
        Vec3d[] vecs = this.positionHistory.get(entity.getUuid());
        return vecs == null ? entity.getVelocity() : vecs[0].subtract(vecs[2]).multiply(0.5);
    }

    private ShotParameters getShotParameters() {
        if (mc.player.isUsingItem()) {
            Item item = mc.player.getActiveItem().getItem();
            if (item instanceof BowItem) {
                float f = mc.player.getItemUseTime() / 20.0F;
                f = Math.min((f * f + f * 2.0F) / 3.0F, 1.0F);
                return new ShotParameters(Math.max(f, 0.2F) * 3.0F, 0.05, false);
            } else if (item instanceof CrossbowItem) {
                return new ShotParameters(3.15F, 0.05, false);
            } else {
                return item instanceof TridentItem ? new ShotParameters(2.5F, 0.05, false) : null;
            }
        } else {
            Item item2 = mc.player.getMainHandStack().getItem();
            if (item2 instanceof SnowballItem || item2 instanceof EggItem) {
                return new ShotParameters(1.5F, 0.03, true);
            } else if (isChargedCrossbow(mc.player.getMainHandStack()) || isChargedCrossbow(mc.player.getOffHandStack())) {
                return new ShotParameters(3.15F, 0.05, false);
            } else {
                return !this.onlyWhenUsing.getValue() && item2 instanceof BowItem ? new ShotParameters(3.0F, 0.05, false) : null;
            }
        }
    }

    private static boolean isChargedCrossbow(ItemStack stack) {
        return stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack);
    }

    private void updateTarget() {
        LivingEntity livingEntity = null;
        double maxValue = Double.MAX_VALUE;
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d rotationVec = mc.player.getRotationVec(1.0F).normalize();

        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof LivingEntity entity2 && this.isValidTarget(entity2)) {
                Vec3d vec = entity2.getEntityPos().add(0.0, entity2.getHeight() * 0.2, 0.0);
                double d = Math.acos(MathHelper.clamp(rotationVec.dotProduct(vec.subtract(eyePos).normalize()), -1.0, 1.0));
                if (d < maxValue) {
                    maxValue = d;
                    livingEntity = entity2;
                }
            }
        }

        this.target = livingEntity;
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof ClientPlayerEntity) {
            return false;
        } else if (!entity.isAlive() || entity.isInvulnerable()) {
            return false;
        } else if (entity instanceof ArmorStandEntity) {
            return false;
        } else if (entity.squaredDistanceTo(mc.player) > this.range.getValue() * this.range.getValue()) {
            return false;
        } else if (this.wallCheck.getValue() && !mc.player.canSee(entity)) {
            return false;
        } else {
            if (entity instanceof PlayerEntity player) {
                if (!this.playersSet.getValue()) {
                    return false;
                }

                if (player.isCreative() || player.isSpectator()) {
                    return false;
                }

                if (!this.friendsSet.getValue() && Client.get().friendManager().isFriend(player.getName().getString())) {
                    return false;
                }
            } else {
                if (!(entity instanceof Monster) && !(entity instanceof SlimeEntity) && !(entity instanceof AnimalEntity)) {
                    return false;
                }

                if (!this.mobsSet.getValue()) {
                    return false;
                }
            }

            return true;
        }
    }

    @Environment(EnvType.CLIENT)
    private record ShotParameters(float speed, double gravity, boolean gravityFirst) {
    }
}
