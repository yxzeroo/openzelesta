package zelesta.topka.features.module.impl.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.InteractionRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.math.ServerUtil;
import zelesta.topka.other.utils.other.TimerUtil;

@ModuleInfo(
    name = "Auto Potion",
    desc = "Auto splash potions",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class AutoPotion extends Module {
    private static final long EFFECT_TIMEOUT_MS = 3000L;
    private static final double GROUND_REACH = 3.5;
    private static final double STANDING_SPEED = 0.03;
    private static final double THROW_SPEED = 0.5;
    private static final double THROW_PITCH_OFFSET = 20.0;
    public final MultiBooleanSetting potions = new MultiBooleanSetting(
        this,
        "Potions",
        new BooleanSetting("Strength", true),
        new BooleanSetting("Speed", true),
        new BooleanSetting("Fire Resistance", true),
        new BooleanSetting("Regeneration", true)
    );
    public final SliderSetting delay = new SliderSetting(this, "Delay", 500.0F, 100.0F, 2000.0F, 50.0F);
    public final BooleanSetting onlyPvp = new BooleanSetting(this, "Only in PvP", false);
    public final BooleanSetting searchInventory = new BooleanSetting(this, "Search inventory", true);
    public final BooleanSetting healthPotion = new BooleanSetting(this, "Health potion", true);
    public final BooleanSetting autoDisable = new BooleanSetting(this, "Auto disable", false);
    public final SliderSetting healthThreshold = new SliderSetting(this, "Health threshold", 8.0F, 1.0F, 19.0F, 0.5F)
        .setVisible(this.healthPotion::getValue);
    public final BooleanSetting wallsAndCeiling = new BooleanSetting(this, "Walls and ceiling", true);
    public final BooleanSetting sulfuricAcid = new BooleanSetting(this, "Sulfuric Acid", false);
    public final SliderSetting sulfuricHealth = new SliderSetting(this, "Sulfuric health", 6.0F, 1.0F, 19.0F, 0.5F)
        .setVisible(this.sulfuricAcid::getValue);
    private final TimerUtil timerUtil = new TimerUtil();
    private final TimerUtil wallTimer = new TimerUtil();
    private final TimerUtil ceilingTimer = new TimerUtil();
    private int selectedSlot = -1;
    private BooleanSupplier effectCheck;

    @Override
    protected void onDisable() {
        this.restoreSlot();
        this.effectCheck = null;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.effectCheck = null;
        this.selectedSlot = -1;
        this.timerUtil.reset();
        this.wallTimer.reset();
        this.ceilingTimer.reset();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.player.networkHandler != null) {
            if (!this.onlyPvp.getValue() || ServerUtil.isPvp()) {
                if (mc.currentScreen == null && !mc.player.isUsingItem()) {
                    if (this.effectCheck != null) {
                        if (!this.effectCheck.getAsBoolean() && !this.timerUtil.isReached(EFFECT_TIMEOUT_MS)) {
                            return;
                        }

                        this.effectCheck = null;
                    }

                    float health = mc.player.getHealth();
                    float f = health + mc.player.getAbsorptionAmount();
                    if (this.sulfuricAcid.getValue() && f <= this.sulfuricHealth.getValue()) {
                        PlayerEntity playerEntity = this.nearbyEnemy();
                        Integer integer = this.potionSlot(StatusEffects.WEAKNESS);
                        if (playerEntity != null && integer != null && this.potionSlot(StatusEffects.INSTANT_HEALTH) == null && !this.hasEnchantedApple()) {
                            boolean hasStatusEffect = playerEntity.hasStatusEffect(StatusEffects.WEAKNESS);
                            this.throwPotion(
                                integer,
                                this.rotationTo(playerEntity.getEntityPos()),
                                () -> !hasStatusEffect && playerEntity.hasStatusEffect(StatusEffects.WEAKNESS)
                            );
                            return;
                        }
                    }

                    if (this.healthPotion.getValue() && f <= this.healthThreshold.getValue()) {
                        Integer potionSlot = this.potionSlot(StatusEffects.INSTANT_HEALTH);
                        if (potionSlot != null) {
                            this.throwPotion(potionSlot, this.chooseThrowRotation(), () -> mc.player.getHealth() > health);
                            return;
                        }
                    }

                    Rotation rotation = this.chooseThrowRotation();
                    if (rotation != null) {
                        int i = this.searchInventory.getValue() ? 36 : 9;

                        for (int j = 0; j < i; j++) {
                            ItemStack stack = mc.player.getInventory().getStack(j);
                            if (this.isReadySplash(stack)) {
                                List<RegistryEntry<StatusEffect>> missingBuffs = this.missingBuffs(stack);
                                if (!missingBuffs.isEmpty()) {
                                    if (this.throwPotion(j, rotation, () -> missingBuffs.stream().allMatch(mc.player::hasStatusEffect))
                                        && this.autoDisable.getValue()) {
                                        this.setEnabled(false);
                                    }

                                    return;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean throwPotion(int slot, Rotation rotation, BooleanSupplier booleanSupplier) {
        if (rotation != null && this.timerUtil.isReached((long)this.delay.getValue().floatValue())) {
            this.selectedSlot = mc.player.getInventory().getSelectedSlot();

            boolean flag;
            try {
                flag = slot < 9 ? this.throwFromHotbar(slot, rotation) : this.throwFromInventory(slot, rotation);
            } finally {
                this.restoreSlot();
            }

            this.timerUtil.reset();
            if (flag) {
                this.effectCheck = booleanSupplier;
            }

            return flag;
        } else {
            return false;
        }
    }

    private boolean throwFromHotbar(int slot, Rotation rotation) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        return this.useWithRotation(rotation);
    }

    private boolean throwFromInventory(int slotId, Rotation rotation) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);

        boolean flag;
        try {
            flag = this.useWithRotation(rotation);
        } finally {
            mc.interactionManager.clickSlot(syncId, slotId, selectedSlot, SlotActionType.SWAP, mc.player);
        }

        return flag;
    }

    private boolean useWithRotation(Rotation rotation) {
        boolean accepted = ((InteractionRotation)mc.interactionManager)
            .zelesta$interactItemWithRotation(mc.player, Hand.MAIN_HAND, rotation)
            .isAccepted();
        if (accepted) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }

        return accepted;
    }

    private void restoreSlot() {
        if (this.selectedSlot != -1 && mc.player != null) {
            mc.player.getInventory().setSelectedSlot(this.selectedSlot);
            if (mc.player.networkHandler != null) {
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.selectedSlot));
            }

            this.selectedSlot = -1;
        }
    }

    private boolean isReadySplash(ItemStack stack) {
        return stack.isOf(Items.SPLASH_POTION) && !mc.player.getItemCooldownManager().isCoolingDown(stack);
    }

    private Integer potionSlot(RegistryEntry<StatusEffect> registryEntry) {
        int i = this.searchInventory.getValue() ? 36 : 9;

        for (int j = 0; j < i; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (this.isReadySplash(stack)) {
                PotionContentsComponent potionContentsComponent = stack.get(DataComponentTypes.POTION_CONTENTS);
                if (potionContentsComponent != null) {
                    for (StatusEffectInstance effect : potionContentsComponent.getEffects()) {
                        if (effect.getEffectType().value() == registryEntry.value()) {
                            return j;
                        }
                    }
                }
            }
        }

        return null;
    }

    private boolean hasEnchantedApple() {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE) && !mc.player.getItemCooldownManager().isCoolingDown(stack)) {
                return true;
            }
        }

        return false;
    }

    private PlayerEntity nearbyEnemy() {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player
                && player.isAlive()
                && !(mc.player.distanceTo(player) >= 5.0F)
                && !Client.get().friendManager().isFriend(player.getName().getString())) {
                return player;
            }
        }

        return null;
    }

    private Rotation rotationTo(Vec3d vec) {
        Vec3d eyePos = mc.player.getEyePos();
        double d = vec.x - eyePos.x;
        double d2 = vec.y - eyePos.y;
        double d3 = vec.z - eyePos.z;
        float yaw = (float)Math.toDegrees(Math.atan2(d3, d)) - 90.0F;
        float pitch = (float)(-Math.toDegrees(Math.atan2(d2, Math.hypot(d, d3))));
        return new Rotation(yaw, pitch);
    }

    private Rotation movingThrowRotation() {
        float yaw = mc.player.getYaw();
        double d = mc.player.getX() - mc.player.lastX;
        double d2 = mc.player.getZ() - mc.player.lastZ;
        double d3 = Math.hypot(d, d2);
        if (d3 < STANDING_SPEED) {
            return new Rotation(yaw, 90.0F);
        } else {
            float degrees = (float)Math.toDegrees(Math.atan2(d, -d2));
            float pitch = 90.0F;
            double maxValue = Double.MAX_VALUE;

            for (int i = 90; i >= 0; i--) {
                double d4 = Math.sin(Math.toRadians(i - THROW_PITCH_OFFSET));
                double d5 = Math.cos(Math.toRadians(i));
                double d6 = Math.abs(0.5 * d5 / Math.hypot(d5, d4) - d3);
                if (d6 < maxValue) {
                    maxValue = d6;
                    pitch = i;
                }
            }

            return new Rotation(degrees, pitch);
        }
    }

    private Rotation chooseThrowRotation() {
        float yaw = mc.player.getYaw();
        if (this.isBlockInDirection(90.0F, yaw, GROUND_REACH)) {
            return this.movingThrowRotation();
        } else if (!this.wallsAndCeiling.getValue()) {
            return null;
        } else {
            Float yaw3 = null;

            for (int b = 0; b < 360; b += 45) {
                float yaw2 = yaw + MathHelper.wrapDegrees(b - yaw);
                if (this.isBlockInDirection(5.0F, yaw2, 0.5)) {
                    yaw3 = yaw2;
                }
            }

            if (yaw3 == null) {
                this.wallTimer.reset();
            } else if (this.wallTimer.isReached(300L)) {
                return new Rotation(yaw3, 5.0F);
            }

            if (!this.isBlockInDirection(-90.0F, yaw, 0.5)) {
                this.ceilingTimer.reset();
            } else if (this.ceilingTimer.isReached(300L)) {
                return new Rotation(yaw, -90.0F);
            }

            return null;
        }
    }

    private boolean isBlockInDirection(float pitch, float yaw, double value) {
        Vec3d eyePos = mc.player.getEyePos();
        return mc.world
                .raycast(
                    new RaycastContext(
                        eyePos, eyePos.add(Vec3d.fromPolar(pitch, yaw).multiply(value)), ShapeType.COLLIDER, FluidHandling.NONE, mc.player
                    )
                )
                .getType()
            == Type.BLOCK;
    }

    private List<RegistryEntry<StatusEffect>> missingBuffs(ItemStack stack) {
        List<RegistryEntry<StatusEffect>> registryEntries = new ArrayList<>();
        PotionContentsComponent potionContentsComponent = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (potionContentsComponent == null) {
            return registryEntries;
        } else {
            for (StatusEffectInstance effect : potionContentsComponent.getEffects()) {
                RegistryEntry<StatusEffect> effectType = effect.getEffectType();
                String string = this.effectName(effectType);
                if (string != null && this.potions.getValue(string) && !mc.player.hasStatusEffect(effectType)) {
                    registryEntries.add(effectType);
                }
            }

            return registryEntries;
        }
    }

    private String effectName(RegistryEntry<StatusEffect> registryEntry) {
        if (registryEntry.value() == StatusEffects.STRENGTH.value()) {
            return "Strength";
        } else if (registryEntry.value() == StatusEffects.SPEED.value()) {
            return "Speed";
        } else if (registryEntry.value() == StatusEffects.FIRE_RESISTANCE.value()) {
            return "Fire Resistance";
        } else {
            return registryEntry.value() == StatusEffects.REGENERATION.value() ? "Regeneration" : null;
        }
    }
}
