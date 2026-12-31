package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@Environment(EnvType.CLIENT)
final class CrystalActions implements IMinecraft {
    private final BlastProfile blastProfile;
    private final BooleanSetting autoPlace;
    private final BooleanSetting autoBreak;
    private final SliderSetting breakRange;
    private final SliderSetting crystalAge;
    private final BooleanSetting antiWeakness;
    private final BooleanSetting removeOnBreak;

    CrystalActions(Module module, BlastProfile blastProfile) {
        this.blastProfile = blastProfile;
        this.autoPlace = new BooleanSetting(module, "Auto place", true);
        this.autoBreak = new BooleanSetting(module, "Auto break", true);
        this.breakRange = new SliderSetting(module, "Break range", 5.0F, 1.0F, 10.0F, 0.1F).setVisible(this.autoBreak::getValue);
        this.crystalAge = new SliderSetting(module, "Crystal age", 0.0F, 0.0F, 10.0F, 1.0F).setVisible(this.autoBreak::getValue);
        this.antiWeakness = new BooleanSetting(module, "Anti weakness", true).setVisible(this.autoBreak::getValue);
        this.removeOnBreak = new BooleanSetting(module, "Remove on break", true)
            .setVisible(() -> this.autoBreak.getValue() && !blastProfile.singleAction());
    }

    boolean placing() {
        return this.autoPlace.getValue();
    }

    boolean breaking() {
        return this.autoBreak.getValue();
    }

    double range() {
        return this.blastProfile.singleAction()
            ? Math.min((double)this.breakRange.getValue().floatValue(), mc.player.getEntityInteractionRange())
            : this.breakRange.getValue().floatValue();
    }

    boolean eligible(EndCrystalEntity endCrystalEntity) {
        if (endCrystalEntity.isAlive() && !(endCrystalEntity.age < this.crystalAge.getValue())) {
            Vec3d eyePos = mc.player.getEyePos();
            Box boundingBox = endCrystalEntity.getBoundingBox();
            if (boundingBox.squaredMagnitude(eyePos) > this.range() * this.range()) {
                return false;
            } else if (this.blastProfile.legit()) {
                return this.lookingAt(endCrystalEntity);
            } else if (this.blastProfile.grim() && !boundingBox.contains(eyePos)) {
                Vec3d end = boundingBox.raycast(eyePos, boundingBox.getCenter()).orElse(boundingBox.getCenter());
                return mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.COLLIDER, FluidHandling.NONE, mc.player)).getType()
                    == Type.MISS;
            } else {
                return true;
            }
        } else {
            return false;
        }
    }

    boolean lookingAt(EndCrystalEntity endCrystalEntity) {
        return mc.crosshairTarget instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() == endCrystalEntity;
    }

    boolean attack(EndCrystalEntity target, boolean flag) {
        if (this.blastProfile.grim() || flag && !this.blastProfile.legit()) {
            Vec3d eyePos = mc.player.getEyePos();
            Vec3d vec = Vec3d.fromPolar(mc.player.lastPitchClient, mc.player.lastYawClient);
            Box boundingBox = target.getBoundingBox();
            if (!boundingBox.contains(eyePos) && boundingBox.raycast(eyePos, eyePos.add(vec.multiply(this.range()))).isEmpty()) {
                TargetPlaceUtil.aimAt(boundingBox.getCenter());
                if (this.blastProfile.grim() || this.blastProfile.custom() && !this.lookingAt(target)) {
                    return false;
                }
            }
        }

        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int slot = selectedSlot;
        if (this.antiWeakness.getValue() && mc.player.hasStatusEffect(StatusEffects.WEAKNESS) && !this.isWeaponSlot(selectedSlot)) {
            for (int j = 0; j < 9; j++) {
                if (this.isWeaponSlot(j)) {
                    slot = j;
                    break;
                }
            }
        }

        boolean flag2;
        try {
            if (slot != selectedSlot) {
                this.selectSlot(slot);
            }

            mc.interactionManager.attackEntity(mc.player, target);
            mc.player.swingHand(Hand.MAIN_HAND);
            if (this.removeOnBreak.getValue()) {
                mc.world.removeEntity(target.getId(), RemovalReason.KILLED);
            }

            flag2 = true;
        } finally {
            if (slot != selectedSlot) {
                this.selectSlot(selectedSlot);
            }
        }

        return flag2;
    }

    private boolean isWeaponSlot(int i) {
        ItemStack stack = mc.player.getInventory().getStack(i);
        return stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES);
    }

    private void selectSlot(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
    }

    static boolean fits(BlockPos pos) {
        if (!mc.world.getBlockState(pos.up()).isAir()) {
            return false;
        } else {
            Box box = new Box(pos.up()).stretch(0.0, 1.0, 0.0);
            return mc.world.getOtherEntities(null, box, entity -> !entity.isSpectator()).isEmpty();
        }
    }
}
