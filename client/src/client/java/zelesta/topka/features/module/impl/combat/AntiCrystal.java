package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.player.ExplosionUtil;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Anti Crystal",
    desc = "Shields you from dangerous crystals with obsidian",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AntiCrystal extends Module {
    private final BlastProfile blastProfile = new BlastProfile(this);
    private final SliderSetting scanRange = new SliderSetting(this, "Scan range", 6.0F, 2.0F, 12.0F, 0.5F);
    private final SliderSetting minDamage = new SliderSetting(this, "Min damage", 6.0F, 0.0F, 36.0F, 0.5F);
    private final BooleanSetting lethalOnly = new BooleanSetting(this, "Lethal only", false);
    private final SliderSetting shieldDelayMs = new SliderSetting(this, "Shield delay (ms)", 100.0F, 0.0F, 1000.0F, 25.0F);
    private final BooleanSetting rotate = new BooleanSetting(this, "Rotate", true);
    private final BooleanSetting swing = new BooleanSetting(this, "Swing", true);
    private long lastPlaceTime;

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null
            && mc.world != null
            && mc.interactionManager != null
            && mc.currentScreen == null
            && mc.player.isAlive()
            && !mc.player.isSpectator()
            && !AutoTotem.get().isSwapping()
            && !AntiAnchor.get().isShielding()
            && !mc.player.isUsingItem()
            && !AnchorMacro.get().busy()) {
            if (System.currentTimeMillis() - this.lastPlaceTime >= this.blastProfile.delay(this.shieldDelayMs.getValue().longValue())) {
                int hotbarSlot = TargetPlaceUtil.findHotbarSlot(Items.OBSIDIAN, Items.CRYING_OBSIDIAN);
                if (hotbarSlot >= 0) {
                    double floatValue = this.scanRange.getValue().floatValue();
                    float f = this.lethalOnly.getValue() ? BlastSafety.health(mc.player) : this.minDamage.getValue();
                    BlockHitResult blockHitResult = null;

                    for (EndCrystalEntity entity : mc.world
                        .getEntitiesByClass(EndCrystalEntity.class, mc.player.getBoundingBox().expand(floatValue), Entity::isAlive)) {
                        if (!(mc.player.squaredDistanceTo(entity) > floatValue * floatValue)) {
                            float f2 = ExplosionUtil.damage(entity.getEntityPos(), 6.0F, mc.player, null);
                            if (!(f2 <= 0.0F) && !(f2 < f)) {
                                BlockPos blockPos = entity.getBlockPos();
                                BlockHitResult blockHitResult2 = TargetPlaceUtil.blastShieldHit(
                                    blockPos,
                                    entity.getEntityPos(),
                                    pos -> !this.blastProfile.legit() || this.blastProfile.placement(pos) != null
                                );
                                if (this.blastProfile.reachable(blockHitResult2, mc.player.getBlockInteractionRange())) {
                                    blockHitResult = blockHitResult2;
                                    f = f2;
                                }
                            }
                        }
                    }

                    if (blockHitResult != null
                        && this.blastProfile.aim(blockHitResult, this.rotate.getValue())
                        && TargetPlaceUtil.place(blockHitResult, hotbarSlot, this.swing.getValue())) {
                        this.lastPlaceTime = System.currentTimeMillis();
                    }
                }
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.lastPlaceTime = 0L;
    }

    @Override
    protected void onDisable() {
        this.lastPlaceTime = 0L;
        super.onDisable();
    }
}
