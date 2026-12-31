package zelesta.topka.other.utils.aura;

import java.security.SecureRandom;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
@UtilityClass
public class TriggerUtil implements IMinecraft {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    public static long hitCounterCPSBypass;
    public static boolean shieldBreakArmed = false;
    @Getter
    private static final ReloadTimer cooldownTimer = new ReloadTimer();
    private static boolean missHitsArmed;
    private static int missHitsLeft;

    public static void hitCounterCPSBypassNext() {
        hitCounterCPSBypass++;
    }

    public static void hitCounterCPSBypassReset() {
        hitCounterCPSBypass = 0L;
    }

    public static boolean cpsBypassTrigger() {
        return hitCounterCPSBypass % 7L == 3L;
    }

    public static PlayerEntity getSelf() {
        return MC.player;
    }

    public static World getWorld() {
        return MC.world;
    }

    public static float applyGaussianJitter(float f) {
        return (float)(f + (RANDOM.nextGaussian() * 0.2F * 2.0 - 0.2F));
    }

    public static boolean randomBoolean(int i) {
        return RANDOM.nextInt(i + 1) >= 1.0F * (1.0F / Math.max((float)i, 1.0F));
    }

    public static boolean randomBoolean() {
        return RANDOM.nextInt(2) == 1;
    }

    public static float randomFloat(float f, float f2) {
        return RANDOM.nextFloat(f, f2);
    }

    public static float randomFloat() {
        return randomFloat(0.0F, 1.0F);
    }

    public static int randomInt1PosibleOrNot() {
        return randomBoolean() ? 1 : -1;
    }

    public static int getAxeInventorySlot() {
        if (MC.player == null) {
            return -1;
        } else {
            for (int i = 9; i < 36; i++) {
                if (MC.player.getInventory().getStack(i).getItem() instanceof AxeItem) {
                    return i;
                }
            }

            return -1;
        }
    }

    public static int getAxeSlot() {
        if (MC.player == null) {
            return -1;
        } else {
            for (int i = 0; i < 9; i++) {
                if (MC.player.getInventory().getStack(i).getItem() instanceof AxeItem) {
                    return i;
                }
            }

            return -1;
        }
    }

    public static Runnable[] hitShieldBreakTaskForUse(LivingEntity entity, boolean flag2) {
        shieldBreakArmed = false;
        Runnable[] actions = new Runnable[]{() -> {}, () -> {}};
        if (flag2 && MC.player != null) {
            if (entity instanceof PlayerEntity player) {
                if (!player.isBlocking()) {
                    return actions;
                }

                ItemStack mainHandStack = player.getMainHandStack();
                ItemStack offHandStack = player.getOffHandStack();
                Item item = mainHandStack.isEmpty() ? null : mainHandStack.getItem();
                Item item2 = offHandStack.isEmpty() ? null : offHandStack.getItem();
                if (item == Items.SHIELD || item2 == Items.SHIELD) {
                    int selectedSlot = MC.player.getInventory().getSelectedSlot();
                    int axeSlot = getAxeSlot();
                    if (axeSlot != -1 && axeSlot != selectedSlot) {
                        shieldBreakArmed = true;
                        actions[0] = () -> {
                            if (MC.getNetworkHandler() != null) {
                                MC.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(axeSlot));
                            }
                        };
                        actions[1] = () -> {
                            if (MC.getNetworkHandler() != null) {
                                MC.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                            }
                        };
                    } else if (axeSlot == -1) {
                        int axeInventorySlot = getAxeInventorySlot();
                        if (axeInventorySlot != -1 && MC.player.currentScreenHandler.getCursorStack().isEmpty()) {
                            shieldBreakArmed = true;
                            ScreenHandler currentScreenHandler = MC.player.currentScreenHandler;
                            int slotId = 36 + selectedSlot;
                            actions[0] = () -> {
                                MC.interactionManager
                                    .clickSlot(currentScreenHandler.syncId, axeInventorySlot, 0, SlotActionType.PICKUP, MC.player);
                                MC.interactionManager
                                    .clickSlot(currentScreenHandler.syncId, slotId, 0, SlotActionType.PICKUP, MC.player);
                            };
                            actions[1] = () -> {
                                MC.interactionManager
                                    .clickSlot(currentScreenHandler.syncId, slotId, 0, SlotActionType.PICKUP, MC.player);
                                MC.interactionManager
                                    .clickSlot(currentScreenHandler.syncId, axeInventorySlot, 0, SlotActionType.PICKUP, MC.player);
                            };
                        }
                    } else {
                        shieldBreakArmed = true;
                    }
                }
            }

            return actions;
        } else {
            return actions;
        }
    }

    public static Runnable[] resetShieldSilentTaskForUse(boolean flag2) {
        Runnable[] actions = new Runnable[]{() -> {}, () -> {}};
        if (flag2 && MC.player != null) {
            if (MC.player.isBlocking()) {
                Hand activeHand = MC.player.getActiveHand();
                if (activeHand == null) {
                    return actions;
                }

                actions[0] = () -> MC.getNetworkHandler()
                    .sendPacket(new PlayerActionC2SPacket(Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
                actions[1] = () -> MC.getNetworkHandler()
                    .sendPacket(
                        new PlayerInteractItemC2SPacket(activeHand, 0, MC.player.getYaw(), MC.player.getPitch())
                    );
            }

            return actions;
        } else {
            return actions;
        }
    }

    public static Runnable[] skipSilentSprintingTaskForUse(boolean flag2) {
        Runnable[] actions = new Runnable[]{() -> {}, () -> {}};
        if (flag2 && MC.player != null) {
            if (MC.player.isSprinting() && !MC.player.isOnGround() && !AuraUtil.hasMovementRestrictions()) {
                actions[0] = () -> {
                    if (MC.getNetworkHandler() != null) {
                        MC.getNetworkHandler()
                            .sendPacket(new ClientCommandC2SPacket(MC.player, Mode.STOP_SPRINTING));
                    }

                    MC.player.setSprinting(false);
                };
                actions[1] = () -> {
                    MC.player.setSprinting(true);
                    if (MC.getNetworkHandler() != null) {
                        MC.getNetworkHandler()
                            .sendPacket(new ClientCommandC2SPacket(MC.player, Mode.START_SPRINTING));
                    }
                };
            }

            return actions;
        } else {
            return actions;
        }
    }

    public static boolean isBestMomentToHit(boolean flag2) {
        if (MC.player == null) {
            return true;
        } else if (MC.player.getMainHandStack().getItem() == Items.MACE) {
            return true;
        } else if (!flag2) {
            return true;
        } else if (AuraUtil.hasMovementRestrictions()) {
            return true;
        } else {
            String crits = AttackAura.get().crits.getValue();
            if (crits.equals("Off")) {
                return true;
            } else {
                boolean canCrit = CombatUtil.canCrit();
                boolean flag3 = !CombatUtil.canCritEnvironment();
                if (crits.equals("Always")) {
                    return canCrit || flag3;
                } else {
                    boolean flag4 = MC.options.jumpKey.isPressed() || !MC.player.isOnGround();
                    if (!flag4) {
                        return true;
                    } else {
                        return !canCrit && !flag3 ? msCooldownReached(300L) : true;
                    }
                }
            }
        }
    }

    public static boolean useEntity(LivingEntity target, Runnable action, Runnable action2, Hand hand, boolean flag2) {
        if (action != null) {
            action.run();
        }

        if (target != null && MC.interactionManager != null && MC.player != null) {
            MC.interactionManager.attackEntity(MC.player, target);
            if (hand != null) {
                MC.player.swingHand(hand);
            }

            if (flag2) {
                hitCounterCPSBypassNext();
            } else {
                hitCounterCPSBypassReset();
            }

            cooldownTimer.reset();
        }

        if (action2 != null) {
            action2.run();
        }

        return target != null;
    }

    public static long getMsCooldown() {
        if (MC.player == null) {
            return 500L;
        } else {
            double attributeValue = MC.player.getAttributeValue(EntityAttributes.ATTACK_SPEED);
            return attributeValue <= 0.0 ? 500L : (long)(1.0 / attributeValue * 1000.0) + 25L;
        }
    }

    public static boolean msCooldownReached(long l) {
        return cooldownTimer.finished(getMsCooldown() + l);
    }

    public static boolean msCooldownReached() {
        return msCooldownReached(0L);
    }

    public static boolean msCooldownHasMs(long l) {
        return cooldownTimer.finished(l);
    }

    public static float msCooldownPC01() {
        return Math.min((float)cooldownTimer.elapsedTime() / (float)getMsCooldown(), 1.0F);
    }

    public static float msCooldownReach() {
        return (float)cooldownTimer.elapsedTime();
    }

    public static boolean anyEntityOnRay(LivingEntity entity, double d) {
        return entity != null
            && RayTraceUtil.rayTraceEntity(
                MathHelper.wrapDegrees(MC.player.getYaw()), MC.player.getPitch(), (float)d, entity
            );
    }

    public static boolean shouldAttack(LivingEntity entity, boolean flag2, boolean flag3, boolean flag4, long l, float[] floats) {
        if (flag3 && entity != null && !CombatUtil.validDistance(entity, floats[0], true)) {
            return false;
        } else {
            if (l >= 0L) {
                if (MC.player.getAttackCooldownProgress(0.0F) < 1.0F) {
                    return false;
                }
            } else if (!msCooldownReached(l)) {
                return false;
            }

            boolean bestMomentToHit = isBestMomentToHit(flag4);
            if (bestMomentToHit && flag2 && !anyEntityOnRay(entity, floats[0])) {
                bestMomentToHit = false;
            }

            return bestMomentToHit;
        }
    }

    public static boolean shouldAttack(LivingEntity entity, boolean flag2, boolean flag3, long l, float[] floats) {
        return shouldAttack(entity, flag2, true, flag3, l, floats);
    }

    public static boolean resetSprintTickP(LivingEntity entity, float[] floats) {
        return entity != null
            && shouldAttack(entity, false, false, -20L, floats)
            && !MC.player.isOnGround()
            && !MC.player.isSubmergedIn(FluidTags.WATER)
            && MC.player.getVelocity().y <= 0.0030162615090425808;
    }

    public static boolean resetSprintTick(LivingEntity entity, float[] floats) {
        return entity != null
            && shouldAttack(entity, false, false, -50L, floats)
            && !MC.player.isOnGround()
            && !MC.player.isSubmergedIn(FluidTags.WATER)
            && MC.player.getVelocity().y <= 0.0030162615090425808;
    }

    private static int missHitCount() {
        return 3;
    }

    public static void antiMissesHittingReset() {
        missHitsArmed = false;
        missHitsLeft = 0;
    }

    public static void antiMissesHittingUpdate(LivingEntity entity, boolean flag2, boolean flag3, boolean flag4) {
        if (entity == null || missHitsLeft == 0 || !flag4 || entity.hurtTime != 0) {
            antiMissesHittingReset();
        }

        if (flag4 && entity != null && msCooldownHasMs(cpsBypassTrigger() ? 250L : 150L) && MC.player.handSwinging) {
            if (!missHitsArmed && missHitsLeft == 0 && entity.hurtTime == 0) {
                missHitsArmed = true;
                missHitsLeft = missHitCount();
            }

            if (missHitsArmed
                && missHitsLeft > 0
                && entity != null
                && (!flag3 || anyEntityOnRay(entity, 6.0))
                && useEntity(entity, () -> {}, () -> {}, Hand.MAIN_HAND, flag2)) {
                missHitsLeft--;
            }
        }
    }
}
