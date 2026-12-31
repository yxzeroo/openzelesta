package zelesta.topka.features.module.impl.combat.aura.neuro;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.aura.AuraRotation;
import zelesta.topka.features.module.impl.combat.aura.rotation.GrimRotation;
import zelesta.topka.other.utils.aura.CombatUtil;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class NeuroRotation implements AuraRotation {
    private final NeuroController neuroController = new NeuroController();
    private final GrimRotation grimRotation = new GrimRotation();
    private boolean missingBrainReported;

    @Override
    public void onRotation(AttackAura attackAura, LivingEntity entity, Vec3d vec, boolean flag2) {
        if (!this.missingBrainReported && NeuroStore.brain() == null) {
            this.missingBrainReported = true;
            ChatUtil.addChatMessage("§cNeuro: no trained brain yet. Use §f.neuro record§c, fight, §f.neuro stop§c, then §f.neuro train§c. A plain tracker is used until then.");
        }

        if (isJumpingForward()) {
            attackAura.aimPitch = pitchToUpperBody(entity.getBoundingBox());
            this.grimRotation.onRotation(attackAura, entity, vec, flag2);
        } else {
            this.neuroController.rotate(attackAura, entity, flag2);
        }
    }

    private static boolean isJumpingForward() {
        PlayerInput playerInput = mc.player.input.playerInput;
        return playerInput.forward() && playerInput.jump();
    }

    private static float pitchToUpperBody(Box box) {
        Vec3d eyePos = mc.player.getEyePos();
        return (float)-Math.toDegrees(Math.atan2(
            box.minY + box.getLengthY() * 0.85F - eyePos.y,
            Math.hypot(box.getCenter().x - eyePos.x, box.getCenter().z - eyePos.z)
        ));
    }

    @Override
    public boolean allowsAttack(AttackAura attackAura, LivingEntity entity) {
        return this.neuroController.allowsAttack();
    }

    @Override
    public boolean canHit(AttackAura attackAura) {
        return (!isJumpingForward() || mc.player.isOnGround() || !CombatUtil.canCritEnvironment() || CombatUtil.canCrit())
            && attackAura.cursorOnTarget(mc.player.getYaw(), mc.player.getPitch());
    }

    @Override
    public void onAttack() {
        this.neuroController.onAttack();
        this.grimRotation.onAttack();
    }

    @Override
    public void reset() {
        this.neuroController.reset();
        this.grimRotation.reset();
        this.missingBrainReported = false;
    }
}
