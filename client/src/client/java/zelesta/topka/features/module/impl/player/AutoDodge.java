package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.TimerUtil;
import zelesta.topka.other.utils.player.MoveUtil;

@ModuleInfo(
    name = "Auto Dodge",
    desc = "Dodges splash potions",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoDodge extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Auto", "Move", "Kelp");
    private final TimerUtil timerUtil = new TimerUtil();
    private Vec3d dodgeTarget;
    private Vec3d entityPos;
    private boolean useKelp;

    public static AutoDodge get() {
        return Instance.get(AutoDodge.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.dodgeTarget = null;
        this.entityPos = null;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            this.dodgeTarget = null;
            this.entityPos = null;

            for (PotionEntity potionEntity : mc.world
                .getEntitiesByClass(PotionEntity.class, mc.player.getBoundingBox().expand(40.0), potionEntity2 -> potionEntity2.isAlive())) {
                if (potionEntity.getOwner() != mc.player && this.isHarmfulPotion(potionEntity.getStack())) {
                    Vec3d predictLanding = this.predictLanding(potionEntity);
                    if (predictLanding != null
                        && !(predictLanding.distanceTo(mc.player.getEntityPos()) > 8.0)
                        && (
                            this.dodgeTarget == null
                                || predictLanding.distanceTo(mc.player.getEntityPos()) < this.dodgeTarget.distanceTo(mc.player.getEntityPos())
                        )) {
                        this.dodgeTarget = predictLanding;
                        this.entityPos = potionEntity.getEntityPos();
                    }
                }
            }

            if (this.dodgeTarget != null) {
                this.useKelp = this.mode.is("Kelp") || this.mode.is("Auto");
                if (this.useKelp) {
                    if (this.timerUtil.isReached(2000L)) {
                        int kelpSlot = this.kelpSlot();
                        if (kelpSlot != -1) {
                            if (this.entityPos != null && !(mc.player.getEyePos().distanceTo(this.entityPos) <= 3.0)) {
                                Rotation rotation = this.rotationTo(this.entityPos);
                                RotationComponent.update(rotation, 180.0F, 180.0F, 2, 90);
                                if (!(Math.abs(MathHelper.wrapDegrees(rotation.yaw - mc.player.getYaw())) > 20.0F)) {
                                    this.useKelp(kelpSlot);
                                    this.timerUtil.reset();
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (mc.player != null && this.dodgeTarget != null) {
            if (!this.mode.is("Kelp")) {
                if (!this.mode.is("Auto") || !this.shouldEatKelp()) {
                    double d = mc.player.getX() - this.dodgeTarget.x;
                    double d2 = mc.player.getZ() - this.dodgeTarget.z;
                    float f = (float)Math.toDegrees(Math.atan2(d2, d)) - 90.0F;
                    MoveUtil.fixMovement(event, mc.player.getYaw(), f);
                    boolean flag2 = !mc.player.hasStatusEffect(StatusEffects.SPEED) || mc.player.horizontalCollision;
                    if (flag2) {
                        PlayerInput input = event.getInput();
                        event.setInput(
                            new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), true, input.sneak(), input.sprint())
                        );
                    }
                }
            }
        }
    }

    private boolean shouldEatKelp() {
        return this.timerUtil.isReached(2000L)
            && this.kelpSlot() != -1
            && this.entityPos != null
            && mc.player.getEyePos().distanceTo(this.entityPos) > 3.0;
    }

    private Vec3d predictLanding(PotionEntity entity) {
        Vec3d velocity = entity.getVelocity();
        Vec3d entityPos = entity.getEntityPos();
        double d = 0.05;

        for (int i = 0; i < 150; i++) {
            Vec3d start = entityPos;
            entityPos = entityPos.add(velocity);
            BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, entityPos, ShapeType.COLLIDER, FluidHandling.NONE, entity));
            if (blockHitResult.getType() == Type.BLOCK) {
                return blockHitResult.getPos();
            }

            velocity = velocity.multiply(0.99).add(0.0, -d, 0.0);
            if (entityPos.y < mc.world.getBottomY()) {
                break;
            }
        }

        return null;
    }

    private boolean isHarmfulPotion(ItemStack stack) {
        PotionContentsComponent potionContentsComponent = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (potionContentsComponent == null) {
            return false;
        } else {
            for (StatusEffectInstance effect : potionContentsComponent.getEffects()) {
                if (effect.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL) {
                    return true;
                }
            }

            return false;
        }
    }

    private int kelpSlot() {
        if (mc.player.getOffHandStack().isOf(Items.DRIED_KELP)) {
            return 45;
        } else {
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getStack(i).isOf(Items.DRIED_KELP)) {
                    return i;
                }
            }

            return -1;
        }
    }

    private void useKelp(int selectedSlot) {
        if (mc.interactionManager != null && mc.player.networkHandler != null) {
            if (selectedSlot == 45) {
                mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
                mc.player.swingHand(Hand.OFF_HAND);
            } else {
                int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                InvUtil.sendSequencedPacket(
                    sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, mc.player.getYaw(), mc.player.getPitch())
                );
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot2));
                mc.player.getInventory().setSelectedSlot(selectedSlot2);
            }
        }
    }

    private Rotation rotationTo(Vec3d vec) {
        Vec3d eyePos = mc.player.getEyePos();
        double d = vec.x - eyePos.x;
        double d2 = vec.y - eyePos.y;
        double d3 = vec.z - eyePos.z;
        double d4 = Math.sqrt(d * d + d3 * d3);
        float yaw = (float)Math.toDegrees(Math.atan2(d3, d)) - 90.0F;
        float pitch = (float)(-Math.toDegrees(Math.atan2(d2, d4)));
        return new Rotation(yaw, pitch);
    }
}
