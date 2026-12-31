package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.ReloadTimer;
import zelesta.topka.other.utils.notification.NotificationManager;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ExplosionUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Anchor Macro",
    desc = "Auto anchor combo",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AnchorMacro extends Module {
    private final BlastProfile blastProfile = new BlastProfile(this);
    private final BlastSafety blastSafety = new BlastSafety(this, 12.0F);
    private final BooleanSetting holdRmb = new BooleanSetting(this, "Hold RMB", false);
    private final BooleanSetting autoDetonate = new BooleanSetting(this, "Auto detonate", true);
    private final SliderSetting extraDetonateDelayMs = new SliderSetting(this, "Extra detonate delay (ms)", 0.0F, 0.0F, 500.0F, 25.0F)
        .setVisible(this.autoDetonate::getValue);
    public final SliderSetting switchDelay = new SliderSetting(this, "Switch delay", 2.0F, 0.0F, 10.0F, 1.0F);
    public final SliderSetting detonateAt = new SliderSetting(this, "Detonate at charges", 4.0F, 1.0F, 4.0F, 1.0F);
    public final BooleanSetting shield = new BooleanSetting(this, "Glowstone shield", true);
    public final SliderSetting shieldBlocks = new SliderSetting(this, "Shield blocks", 1.0F, 1.0F, 4.0F, 1.0F)
        .setVisible(this.shield::getValue);
    public final BooleanSetting rotate = new BooleanSetting(this, "Rotate", true);
    public final BooleanSetting swing = new BooleanSetting(this, "Swing", true);
    public final BooleanSetting silent = new BooleanSetting(this, "Silent swap", true);
    private static final float MAX_REACH = 4.5F;
    private static final float MIN_SELF_DAMAGE = 1.0F;
    private static final long SEQUENCE_TIMEOUT_MILLIS = 2000L;
    private Type type;
    private BlockPos anchorPos;
    private BlockHitResult blockHitResult;
    private int shieldsPlaced;
    private boolean aimedThisTick;
    private boolean awaitingShieldAim;
    private final ReloadTimer reloadTimer = new ReloadTimer();
    private final ReloadTimer sequenceTimer = new ReloadTimer();
    private final ReloadTimer warningTimer = new ReloadTimer();

    public static AnchorMacro get() {
        return Instance.get(AnchorMacro.class);
    }

    boolean busy() {
        return this.isEnabled() && this.type != null;
    }

    public boolean isShieldingAnchor(BlockPos pos) {
        return this.isEnabled() && this.shield.getValue() && pos.equals(this.anchorPos);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.resetSequence();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetSequence();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetSequence();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        this.aimedThisTick = false;
        if (!this.blastSafety.paused()
            && ExplosionUtil.anchorsExplode(mc.player.getBlockPos())
            && (!this.holdRmb.getValue() || mc.options.useKey.isPressed())) {
            if (this.type != null || this.beginSequence()) {
                if (mc.world.getBlockState(this.anchorPos).getBlock() instanceof RespawnAnchorBlock
                    && !this.sequenceTimer.finished(2000.0)
                    && !(mc.player.getEyePos().distanceTo(this.blockHitResult.getPos()) > 4.5)) {
                    if (this.blastProfile.legit()) {
                        this.blockHitResult = this.blastProfile.interact(this.anchorPos);
                        if (this.blockHitResult == null) {
                            this.resetSequence();
                            return;
                        }
                    }

                    for (int i = 0; i < 10 && this.type != null; i++) {
                        long l = this.switchDelay.getValue().longValue() * 50L;
                        if (this.type == Type.DETONATE) {
                            l += this.extraDetonateDelayMs.getValue().longValue();
                        }

                        if (!this.reloadTimer.finished(this.blastProfile.delay(l))) {
                            return;
                        }

                        if (!this.advanceSequence() || this.blastProfile.singleAction()) {
                            return;
                        }
                    }

                    return;
                } else {
                    this.resetSequence();
                }
            }
        } else {
            this.resetSequence();
        }
    }

    private boolean beginSequence() {
        if (!this.blastProfile.legit() && TargetPlaceUtil.placementRotating()) {
            return false;
        } else if (!(mc.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == HitResult.Type.BLOCK)) {
            return false;
        } else if (!(mc.world.getBlockState(blockHitResult.getBlockPos()).getBlock() instanceof RespawnAnchorBlock)) {
            return false;
        } else if (!this.autoDetonate.getValue()
            && !BlastReadiness.canCharge(
                mc.world.getBlockState(blockHitResult.getBlockPos()).get(RespawnAnchorBlock.CHARGES), this.detonateAt.getValue().intValue()
            )) {
            return false;
        } else {
            this.anchorPos = blockHitResult.getBlockPos().toImmutable();
            this.blockHitResult = blockHitResult;
            this.type = this.shield.getValue() && !this.blastProfile.legit() ? Type.SHIELD : Type.CHARGE;
            this.shieldsPlaced = 0;
            this.reloadTimer.setMs(4611686018427387903L);
            this.sequenceTimer.reset();
            return true;
        }
    }

    private boolean advanceSequence() {
        if (this.type == Type.SHIELD) {
            this.awaitingShieldAim = false;
            boolean placeShield = this.placeShield();
            if (this.awaitingShieldAim) {
                return false;
            } else {
                if (placeShield && this.shieldsPlaced < this.shieldBlocks.getValue().intValue()) {
                    this.enterStage(Type.SHIELD);
                } else {
                    this.enterStage(Type.CHARGE);
                }

                return true;
            }
        } else {
            BlockState blockState = mc.world.getBlockState(this.anchorPos);
            if (blockState.getBlock() instanceof RespawnAnchorBlock && this.blastSafety.anchor(this.anchorPos)) {
                int i = blockState.get(RespawnAnchorBlock.CHARGES);
                int intValue = this.detonateAt.getValue().intValue();
                boolean canCharge = BlastReadiness.canCharge(i, intValue);
                if (canCharge && this.type == Type.DETONATE) {
                    this.resetSequence();
                    return false;
                } else if (!canCharge && !this.autoDetonate.getValue()) {
                    this.resetSequence();
                    return false;
                } else if (!canCharge && this.type == Type.CHARGE) {
                    this.enterStage(Type.DETONATE);
                    return true;
                } else {
                    int slot = canCharge ? this.findGlowstoneSlot() : TargetPlaceUtil.detonateSlot();
                    if (slot == -1) {
                        this.warnThrottled(canCharge ? "No glowstone in hotbar" : "No free hotbar slot to detonate with");
                        this.resetSequence();
                        return false;
                    } else if (!this.useSlotOnAnchor(slot)) {
                        return false;
                    } else if (!canCharge) {
                        this.resetSequence();
                        return false;
                    } else {
                        this.enterStage(BlastReadiness.canCharge(i + 1, intValue) ? Type.CHARGE : Type.DETONATE);
                        return true;
                    }
                }
            } else {
                this.resetSequence();
                return false;
            }
        }
    }

    private void enterStage(Type type) {
        this.type = type;
        this.reloadTimer.reset();
        this.sequenceTimer.reset();
    }

    private boolean placeShield() {
        float f = ExplosionUtil.damage(this.anchorPos.toCenterPos(), 5.0F, mc.player, this.anchorPos);
        if (f < 1.0F) {
            return false;
        } else {
            int glowstoneSlot = this.findGlowstoneSlot();
            if (glowstoneSlot == -1) {
                return false;
            } else {
                Vec3d eyePos = mc.player.getEyePos();
                Vec3d pos = this.blockHitResult.getPos();
                BlockHitResult blockHitResult = TargetPlaceUtil.blastShieldHit(this.anchorPos, pos2 -> new Box(pos2).raycast(eyePos, pos).isEmpty());
                if (blockHitResult == null) {
                    return false;
                } else {
                    if (this.blastProfile.grim()) {
                        if (!this.blastProfile.reachable(blockHitResult, 4.5)) {
                            return false;
                        }

                        if (!this.blastProfile.aim(blockHitResult, true)) {
                            this.awaitingShieldAim = true;
                            return false;
                        }
                    } else if (this.rotate.getValue() && !this.blastProfile.instant()) {
                        if (this.aimedThisTick) {
                            return false;
                        }

                        this.aimedThisTick = true;
                        if (!TargetPlaceUtil.aimInTick(blockHitResult)) {
                            return false;
                        }
                    }

                    if (!TargetPlaceUtil.place(blockHitResult, glowstoneSlot, this.swing.getValue())) {
                        return false;
                    } else {
                        this.shieldsPlaced++;
                        return true;
                    }
                }
            }
        }
    }

    private int findGlowstoneSlot() {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        return mc.player.getInventory().getStack(selectedSlot).isOf(Items.GLOWSTONE) ? selectedSlot : TargetPlaceUtil.findHotbarSlot(Items.GLOWSTONE);
    }

    private boolean aimOnceAtAnchor() {
        if (TargetPlaceUtil.sentLookHits(this.anchorPos)) {
            return true;
        } else if (this.aimedThisTick) {
            return false;
        } else {
            this.aimedThisTick = true;
            return TargetPlaceUtil.aimInTick(this.blockHitResult);
        }
    }

    private boolean useSlotOnAnchor(int slot) {
        BlockHitResult hitResult = this.blastProfile.grim() ? this.blastProfile.interact(this.anchorPos) : this.blockHitResult;
        if (!this.blastProfile.reachable(hitResult, 4.5)) {
            return false;
        } else {
            if (this.blastProfile.custom()) {
                if (this.rotate.getValue() && !this.aimOnceAtAnchor()) {
                    return false;
                }
            } else if (!this.blastProfile.aim(hitResult, this.rotate.getValue())) {
                return false;
            }

            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            boolean flag3 = slot != selectedSlot;

            boolean flag4;
            try {
                if (flag3) {
                    mc.player.getInventory().setSelectedSlot(slot);
                    mc.interactionManager.syncSelectedSlot();
                }

                boolean accepted = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult).isAccepted();
                if (accepted && this.swing.getValue()) {
                    mc.player.swingHand(Hand.MAIN_HAND);
                }

                flag4 = accepted;
            } finally {
                if (flag3 && this.silent.getValue()) {
                    mc.player.getInventory().setSelectedSlot(selectedSlot);
                    mc.interactionManager.syncSelectedSlot();
                }
            }

            return flag4;
        }
    }

    private void resetSequence() {
        this.type = null;
        this.anchorPos = null;
        this.blockHitResult = null;
        this.shieldsPlaced = 0;
    }

    private void warnThrottled(String text) {
        if (this.warningTimer.every(5000.0)) {
            NotificationManager.send(text, NotificationManager.Type.WARNING, 3000L);
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Type {
        SHIELD,
        CHARGE,
        DETONATE;
    }
}
