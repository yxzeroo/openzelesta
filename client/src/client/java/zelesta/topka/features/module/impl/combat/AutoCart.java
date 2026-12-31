package zelesta.topka.features.module.impl.combat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.aura.GcdUtil;
import zelesta.topka.other.utils.notification.NotificationManager;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.BallisticUtil;

@ModuleInfo(
    name = "Auto Cart",
    desc = "Auto TNT minecart",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoCart extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Order", "Order 2");
    private final BindSetting activate = new BindSetting(this, "Activate", -1);
    private final SliderSetting chargeTicks = new SliderSetting(this, "Charge ticks", 7.0F, 5.0F, 20.0F, 1.0F);
    private final SliderSetting placeDelay = new SliderSetting(this, "Place delay", 1.0F, 1.0F, 10.0F, 1.0F);
    private final SliderSetting aimSpeed = new SliderSetting(this, "Aim speed", 1.0F, 0.5F, 10.0F, 0.5F);
    private final BooleanSetting autoDisable = new BooleanSetting(this, "Auto disable", false);
    private static final int TIMEOUT_TICKS = 200;
    private static final float MAX_AIM_STEP_DEGREES = 30.0F;
    private static final double AIM_TOLERANCE_DEGREES = 1.5;
    private static final double ARROW_GRAVITY = 0.05;
    private final Deque<InventorySwap> swapStack = new ArrayDeque<>();
    private State state = State.IDLE;
    private BlockPos railPos;
    private int elapsedTicks;
    private int waitTicks;
    private int stableAimTicks;
    private int selectedSlot = -1;
    private boolean startRequested;
    private boolean holdingUseKey;

    public static AutoCart get() {
        return Instance.get(AutoCart.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (this.activate.getValue() == -1) {
            warn("bind Activate in the settings to use it");
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.swapStack.clear();
        this.selectedSlot = -1;
        this.reset();
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (this.activate.getValue() != -1 && event.getKey() == this.activate.getValue()) {
            this.startRequested = true;
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null) {
            if (this.startRequested) {
                this.startRequested = false;
                if (this.state == State.IDLE && mc.currentScreen == null) {
                    this.start();
                }
            }

            if (this.state != State.IDLE) {
                if (++this.elapsedTicks >= TIMEOUT_TICKS) {
                    this.reset();
                } else {
                    if (this.state != State.RESTORE) {
                        this.rotateTowards(this.state == State.SHOOT ? this.computeShotPose() : this.computeRailPose());
                    }

                    if (this.waitTicks > 0) {
                        this.waitTicks--;
                    } else {
                        switch (this.state) {
                            case PLACE_RAIL:
                                this.placeRail();
                                break;
                            case PLACE_CART:
                                this.placeCart();
                                break;
                            case SHOOT:
                                this.shoot();
                                break;
                            case RESTORE:
                                this.finishSequence();
                        }
                    }
                }
            }
        }
    }

    private void start() {
        if (mc.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK) {
            BlockPos immutable = blockHitResult.getBlockPos().toImmutable();
            if (!this.isRail(immutable)) {
                immutable = immutable.offset(blockHitResult.getSide());
                if (!this.canHoldRail(immutable)) {
                    immutable = blockHitResult.getBlockPos().up();
                }

                if (!this.canHoldRail(immutable)) {
                    warn("no room for a rail there");
                    return;
                }
            }

            boolean flag3 = !this.isRail(immutable);
            if (flag3 && this.getInventorySlot(AutoCart::isRailItem) == -1) {
                warn("no rails in the inventory");
            } else if (this.getInventorySlot(stack -> stack.isOf(Items.TNT_MINECART)) == -1) {
                warn("no TNT minecart in the inventory");
            } else {
                int inventorySlot = this.getInventorySlot(stack2 -> stack2.isOf(Items.BOW));
                if (inventorySlot == -1) {
                    warn("no bow in the inventory");
                } else if (mc.player.getProjectileType(mc.player.getInventory().getStack(inventorySlot)).isEmpty()) {
                    warn("no arrows");
                } else {
                    this.railPos = immutable.toImmutable();
                    this.selectedSlot = mc.player.getInventory().getSelectedSlot();
                    this.swapStack.clear();
                    this.elapsedTicks = 0;
                    this.waitTicks = 0;
                    this.stableAimTicks = 0;
                    this.holdingUseKey = false;
                    this.moveToHotbar(flag3);
                    this.state = this.isSecondOrder() ? State.SHOOT : State.PLACE_RAIL;
                }
            }
        } else {
            warn("look at a block within reach");
        }
    }

    private void placeRail() {
        if (this.isRail(this.railPos)) {
            this.state = State.PLACE_CART;
        } else if (!this.selectHotbarItem(AutoCart::isRailItem)) {
            this.reset();
        } else if (this.stableAimTicks >= 1) {
            this.useOnBlock(new BlockHitResult(this.getTargetCenter(), Direction.UP, this.railPos.down(), false));
            this.state = State.PLACE_CART;
            this.waitTicks = this.placeDelay.getValue().intValue() - 1;
        }
    }

    private void placeCart() {
        if (!this.isRail(this.railPos)) {
            warn("the rail was not placed");
            this.reset();
        } else if (!this.selectHotbarItem(stack -> stack.isOf(Items.TNT_MINECART))) {
            this.reset();
        } else if (this.stableAimTicks >= 1) {
            this.useOnBlock(
                new BlockHitResult(this.getTargetCenter().add(0.0, 0.0625, 0.0), Direction.UP, this.railPos, false)
            );
            this.state = this.isSecondOrder() ? State.RESTORE : State.SHOOT;
            this.waitTicks = this.isSecondOrder() ? this.getLatencyDelayTicks() : this.placeDelay.getValue().intValue() - 1;
        }
    }

    private void shoot() {
        if (!this.holdingUseKey) {
            if (!this.selectHotbarItem(stack -> stack.isOf(Items.BOW))) {
                this.reset();
            } else {
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                if (!mc.player.isUsingItem()) {
                    warn("cannot draw the bow");
                    this.reset();
                } else {
                    this.holdingUseKey = true;
                    mc.options.useKey.setPressed(true);
                }
            }
        } else if (!mc.player.isUsingItem()) {
            this.reset();
        } else {
            mc.options.useKey.setPressed(true);
            if (mc.player.getItemUseTime() >= this.chargeTicks.getValue().intValue() && this.stableAimTicks >= 1) {
                this.releaseUseKey();
                mc.interactionManager.stopUsingItem(mc.player);
                this.stableAimTicks = 0;
                this.state = this.isSecondOrder() ? State.PLACE_RAIL : State.RESTORE;
                this.waitTicks = this.isSecondOrder() ? 0 : this.getLatencyDelayTicks();
            }
        }
    }

    private void finishSequence() {
        this.restoreInventory();
        this.state = State.IDLE;
        if (this.autoDisable.getValue()) {
            this.setEnabled(false);
        }
    }

    private Pose computeRailPose() {
        Vec3d vec = this.getTargetCenter().subtract(mc.player.getEyePos());
        double d = Math.sqrt(vec.x * vec.x + vec.z * vec.z);
        return new Pose(yawTo(vec), (float)(-Math.toDegrees(Math.atan2(vec.y, d))));
    }

    private Pose computeShotPose() {
        float f = this.chargeTicks.getValue() / 20.0F;
        double d = Math.min((f * f + f * 2.0F) / 3.0F, 1.0F) * 3.0;
        Vec3d vec = mc.player.getEyePos().add(0.0, -0.1, 0.0);
        Vec3d vec2 = Vec3d.ofBottomCenter(this.railPos).add(0.0, 0.4, 0.0).subtract(vec);
        double d2 = Math.sqrt(vec2.x * vec2.x + vec2.z * vec2.z);
        BallisticUtil.Solution data = BallisticUtil.solve(d2, vec2.y, d, ARROW_GRAVITY, false);
        return new Pose(yawTo(vec2), data == null ? -45.0F : data.pitch());
    }

    private void rotateTowards(Pose pose) {
        float f = MathHelper.wrapDegrees(pose.yaw() - mc.player.getYaw());
        float f2 = pose.pitch() - mc.player.getPitch();
        this.stableAimTicks = Math.sqrt(f * f + f2 * f2) < AIM_TOLERANCE_DEGREES ? this.stableAimTicks + 1 : 0;
        float f3 = this.aimSpeed.getValue() * MAX_AIM_STEP_DEGREES;
        float yaw = mc.player.getYaw() + GcdUtil.quantizeStep(Math.copySign(f3, f), f);
        float value = mc.player.getPitch() + GcdUtil.quantizeStep(Math.copySign(f3, f2), f2);
        mc.player.setYaw(yaw);
        mc.player.setPitch(MathHelper.clamp(value, -90.0F, 90.0F));
    }

    private Vec3d getTargetCenter() {
        return Vec3d.ofBottomCenter(this.railPos);
    }

    private void moveToHotbar(boolean flag3) {
        List<Predicate<ItemStack>> predicates = new ArrayList<>();
        predicates.add(stack -> stack.isOf(Items.BOW));
        predicates.add(stack2 -> stack2.isOf(Items.TNT_MINECART));
        if (flag3) {
            predicates.add(AutoCart::isRailItem);
        }

        Set<Integer> set = new HashSet<>();
        predicates.removeIf(predicate -> {
            int hotbarSlot = this.getHotbarSlot(predicate);
            if (hotbarSlot != -1) {
                set.add(hotbarSlot);
            }

            return hotbarSlot != -1;
        });

        for (Predicate<ItemStack> predicate2 : predicates) {
            int slot = this.getInventorySlot(predicate2);
            int hotbar = this.getFreeHotbarSlot(set);
            this.swapWithHotbar(slot, hotbar);
            this.swapStack.push(new InventorySwap(slot, hotbar));
            set.add(hotbar);
        }
    }

    private int getFreeHotbarSlot(Set<Integer> set) {
        for (int i = 0; i < 9; i++) {
            if (!set.contains(i) && mc.player.getInventory().getStack(i).isEmpty()) {
                return i;
            }
        }

        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (!set.contains(selectedSlot)) {
            return selectedSlot;
        } else {
            int i2 = 0;

            while (set.contains(i2)) {
                i2++;
            }

            return i2;
        }
    }

    private boolean selectHotbarItem(Predicate<ItemStack> predicate) {
        int hotbarSlot = this.getHotbarSlot(predicate);
        if (hotbarSlot == -1) {
            return false;
        } else {
            if (mc.player.getInventory().getSelectedSlot() != hotbarSlot) {
                this.selectSlot(hotbarSlot);
            }

            return true;
        }
    }

    private int getHotbarSlot(Predicate<ItemStack> predicate) {
        int inventorySlot = this.getInventorySlot(predicate);
        return inventorySlot < 9 ? inventorySlot : -1;
    }

    private int getLatencyDelayTicks() {
        PlayerListEntry playerListEntry = mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid());
        return 5 + (playerListEntry == null ? 0 : playerListEntry.getLatency() / 50);
    }

    private void swapWithHotbar(int slotId, int button) {
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, slotId, button, SlotActionType.SWAP, mc.player);
        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(syncId));
    }

    private void restoreInventory() {
        while (!this.swapStack.isEmpty()) {
            InventorySwap pop = this.swapStack.pop();
            this.swapWithHotbar(pop.slot(), pop.hotbar());
        }

        if (this.selectedSlot != -1 && mc.player.getInventory().getSelectedSlot() != this.selectedSlot) {
            this.selectSlot(this.selectedSlot);
        }

        this.selectedSlot = -1;
    }

    private void selectSlot(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
    }

    private void useOnBlock(BlockHitResult hitResult) {
        if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult).isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void releaseUseKey() {
        if (this.holdingUseKey) {
            mc.options.useKey.setPressed(false);
            this.holdingUseKey = false;
        }
    }

    private void reset() {
        if (mc.player != null && mc.interactionManager != null) {
            this.releaseUseKey();
            this.restoreInventory();
        }

        this.swapStack.clear();
        this.selectedSlot = -1;
        this.state = State.IDLE;
        this.startRequested = false;
        this.holdingUseKey = false;
    }

    private int getInventorySlot(Predicate<ItemStack> predicate) {
        for (int i = 0; i < 36; i++) {
            if (predicate.test(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }

        return -1;
    }

    private boolean isRail(BlockPos pos) {
        return mc.world.getBlockState(pos).getBlock() instanceof AbstractRailBlock;
    }

    private boolean canHoldRail(BlockPos pos) {
        return this.isRail(pos)
            || mc.world.getBlockState(pos).isReplaceable() && Blocks.RAIL.getDefaultState().canPlaceAt(mc.world, pos);
    }

    private boolean isSecondOrder() {
        return this.mode.is("Order 2");
    }

    private static boolean isRailItem(ItemStack stack) {
        return stack.isIn(ItemTags.RAILS);
    }

    private static float yawTo(Vec3d vec) {
        return (float)Math.toDegrees(Math.atan2(-vec.x, vec.z));
    }

    private static void warn(String text) {
        NotificationManager.send("Auto Cart: " + text, NotificationManager.Type.WARNING);
    }

    @Environment(EnvType.CLIENT)
    private record InventorySwap(int slot, int hotbar) {
    }

    @Environment(EnvType.CLIENT)
    private record Pose(float yaw, float pitch) {
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        PLACE_RAIL,
        PLACE_CART,
        SHOOT,
        RESTORE;
    }
}
