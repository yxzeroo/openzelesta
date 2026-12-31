package zelesta.topka.features.module.impl.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.math.StopWatch;
import zelesta.topka.other.utils.player.TargetPlaceUtil;

@ModuleInfo(
    name = "Chest Stealer",
    desc = "Steals items from containers",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class ChestStealer extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Normal", "Warden", "Danj", "FunTime", "WhiteList");
    public final SliderSetting delay = new SliderSetting(this, "Delay", 100.0F, 0.0F, 1000.0F, 10.0F);
    public final MultiBooleanSetting whitelist = new MultiBooleanSetting(
        this,
        "Whitelist",
        new BooleanSetting("Player Head", true),
        new BooleanSetting("Totem", true),
        new BooleanSetting("Elytra", true),
        new BooleanSetting("Netherite Sword", true),
        new BooleanSetting("Netherite Armor", true),
        new BooleanSetting("Netherite Materials", true)
    );
    public final BooleanSetting autoEc = new BooleanSetting(this, "Auto /ec", false);
    public final BooleanSetting closeEmpty = new BooleanSetting(this, "Close when empty", true);
    public final BooleanSetting autoOpen = new BooleanSetting(this, "AutoOpen", true);
    public final BooleanSetting randomDelay = new BooleanSetting(this, "Random delay", false);
    public final ModeSetting lootOrder = new ModeSetting(this, "Loot order", "Top", "Bottom", "Center", "Random");
    public final BooleanSetting disableWhenEmpty = new BooleanSetting(this, "Disable when empty", false);
    public final BooleanSetting openEnderChests = new BooleanSetting(this, "Open ender chests", false);
    private final Set<BlockPos> lootedEnderChests = new HashSet<>();
    private BlockPos enderChestPos = null;
    private final Set<BlockPos> openedContainers = new HashSet<>();
    private final StopWatch stopWatch = new StopWatch();
    private final StopWatch enderChestOpenTimer = new StopWatch();
    private final StopWatch stateTimer = new StopWatch();
    private final StopWatch autoCloseTimer = new StopWatch();
    private long lootDelayMillis = 0L;
    private BlockPos targetPos = null;
    private boolean closedEmptyContainer = false;
    private State state = State.IDLE;

    @Override
    public void onEnable() {
        super.onEnable();
        this.openedContainers.clear();
        this.stopWatch.reset();
        this.enderChestOpenTimer.reset();
        this.state = State.IDLE;
        this.autoCloseTimer.reset();
        this.targetPos = null;
        this.closedEmptyContainer = false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.openedContainers.clear();
        this.state = State.IDLE;
        this.targetPos = null;
        this.closedEmptyContainer = false;
        this.lootedEnderChests.clear();
        this.enderChestPos = null;
    }

    @EventHandler
    public void onLoadWorld(WorldLoadEvent event) {
        this.lootedEnderChests.clear();
        this.enderChestPos = null;
        this.openedContainers.clear();
        this.state = State.IDLE;
        this.stateTimer.reset();
        this.enderChestOpenTimer.reset();
        this.stopWatch.reset();
        this.closedEmptyContainer = false;
    }

    private String getContainerTitle() {
        return mc.currentScreen instanceof GenericContainerScreen genericContainerScreen ? genericContainerScreen.getTitle().getString() : "";
    }

    private boolean isLootableTitle() {
        String containerTitle = this.getContainerTitle();
        if (this.mode.is("Warden")) {
            return containerTitle.contains("Сундук");
        } else {
            return this.mode.is("Danj") ? containerTitle.contains("Бочка") : true;
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player != null && mc.world != null) {
            if ((this.mode.is("Warden") || this.mode.is("Danj")) && !this.autoOpen.getValue()) {
                if (mc.currentScreen instanceof GenericContainerScreen genericContainerScreen) {
                    if (this.autoCloseTimer.hasTimePassed(500L)) {
                        String string = genericContainerScreen.getTitle().getString();
                        boolean flag2 = string.contains("0:00") || string.contains("0.00");
                        boolean isContainerEmpty = this.isContainerEmpty(genericContainerScreen);
                        if (flag2 || isContainerEmpty && this.closedEmptyContainer) {
                            mc.player.closeHandledScreen();
                            this.autoCloseTimer.reset();
                            this.closedEmptyContainer = true;
                            return;
                        }

                        if (!isContainerEmpty) {
                            this.closedEmptyContainer = false;
                        }
                    }
                }
            }

            if (this.state != State.IDLE) {
                this.tickEnderChestState();
            } else {
                Screen currentScreen = mc.currentScreen;
                if (!(currentScreen instanceof GenericContainerScreen genericContainerScreen2)) {
                    this.lootDelayMillis = 0L;
                    if (currentScreen == null) {
                        this.openNearbyEnderChest();
                    }
                } else {
                    if (this.mode.is("Warden") || this.mode.is("Danj")) {
                        double getX = mc.player.getX();
                        double getY = mc.player.getY();
                        double getZ = mc.player.getZ();
                        boolean flag4 = Math.abs(Math.abs(getX) - 2000.0) <= 150.0 && Math.abs(Math.abs(getZ) - 2000.0) <= 150.0;
                        if (!flag4) {
                            return;
                        }

                        if (!this.isLootableTitle()) {
                            return;
                        }

                        if (genericContainerScreen2.getScreenHandler().getRows() == 6) {
                            return;
                        }
                    }

                    if (this.stopWatch.hasTimePassed(this.lootDelayMillis)) {
                        this.lootContainer(genericContainerScreen2);
                    }
                }
            }
        }
    }

    private void lootContainer(GenericContainerScreen genericContainerScreen) {
        int rows = genericContainerScreen.getScreenHandler().getRows();
        int i = rows * 9;
        boolean flag2 = false;
        boolean flag3 = true;
        if (!this.mode.is("FunTime") || !mc.player.getItemCooldownManager().isCoolingDown(Items.GUNPOWDER.getDefaultStack())) {
            for (int index : this.getSlotOrder(i)) {
                Slot slot = genericContainerScreen.getScreenHandler().getSlot(index);
                if (slot.hasStack()) {
                    flag3 = false;
                    boolean isValuableItem = true;
                    if (this.mode.is("Warden") || this.mode.is("Danj")) {
                        isValuableItem = this.isValuableItem(slot.getStack());
                    } else if (this.mode.is("WhiteList")) {
                        isValuableItem = this.isWhitelisted(slot.getStack());
                    }

                    if (isValuableItem) {
                        mc.interactionManager.clickSlot(genericContainerScreen.getScreenHandler().syncId, index, 0, SlotActionType.QUICK_MOVE, mc.player);
                        this.stopWatch.reset();
                        this.lootDelayMillis = this.randomDelay.getValue()
                            ? (long)MathUtil.random(0.0, 100.0)
                            : (long)this.delay.getValue().floatValue();
                        return;
                    }
                }
            }

            if (flag3) {
                if (this.enderChestPos != null) {
                    this.lootedEnderChests.add(this.enderChestPos);
                    this.enderChestPos = null;
                }

                if (this.disableWhenEmpty.getValue()) {
                    mc.player.closeHandledScreen();
                    this.setEnabled(false);
                    return;
                }
            }

            if (!flag2 && flag3 && this.closeEmpty.getValue()) {
                mc.player.closeHandledScreen();
                if (this.autoEc.getValue() && mc.player.networkHandler != null) {
                    this.state = State.WAITING_EC;
                    this.stateTimer.reset();
                    mc.player.networkHandler.sendChatCommand("ec");
                }
            }
        }
    }

    private List<Integer> getSlotOrder(int i) {
        List<Integer> list = new ArrayList<>(i);
        switch (this.lootOrder.getValue()) {
            case "Bottom" -> {
                for (int j = i - 1; j >= 0; j--) {
                    list.add(j);
                }

                return list;
            }
            case "Center" -> {
                int i2 = i / 2;

                for (int k = 0; k <= i2; k++) {
                    if (i2 - k >= 0) {
                        list.add(i2 - k);
                    }

                    if (k > 0 && i2 + k < i) {
                        list.add(i2 + k);
                    }
                }

                return list;
            }
        }

        for (int l = 0; l < i; l++) {
            list.add(l);
        }

        if (this.lootOrder.is("Random")) {
            Collections.shuffle(list);
        }

        return list;
    }

    private void openNearbyEnderChest() {
        if (this.openEnderChests.getValue() && this.enderChestOpenTimer.hasTimePassed(200L)) {
            if (this.enderChestPos == null || !this.isUsableEnderChest(this.enderChestPos)) {
                this.enderChestPos = null;
                BlockPos blockPos = mc.player.getBlockPos();

                for (BlockPos pos : BlockPos.iterate(blockPos.add(-4, -4, -4), blockPos.add(4, 4, 4))) {
                    if (this.isUsableEnderChest(pos)) {
                        this.enderChestPos = pos.toImmutable();
                        break;
                    }
                }
            }

            if (this.enderChestPos != null) {
                Vec3d ofCenter = Vec3d.ofCenter(this.enderChestPos);
                TargetPlaceUtil.aimAt(ofCenter);
                mc.interactionManager
                    .interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(ofCenter, Direction.UP, this.enderChestPos, false));
                mc.player.swingHand(Hand.MAIN_HAND);
                this.enderChestOpenTimer.reset();
            }
        }
    }

    private boolean isUsableEnderChest(BlockPos pos) {
        return mc.world.getBlockState(pos).isOf(Blocks.ENDER_CHEST)
            && mc.player.squaredDistanceTo(pos.toCenterPos()) < 16.0
            && !this.lootedEnderChests.contains(pos);
    }

    private void tickEnderChestState() {
        switch (this.state) {
            case WAITING_EC:
                if (mc.currentScreen instanceof GenericContainerScreen) {
                    this.state = State.MOVING_TO_EC;
                    this.stateTimer.reset();
                    this.lootDelayMillis = (long)MathUtil.random(120.0, 150.0);
                } else if (this.stateTimer.hasTimePassed(5000L)) {
                    this.state = State.IDLE;
                }
                break;
            case MOVING_TO_EC:
                if (!(mc.currentScreen instanceof GenericContainerScreen genericContainerScreen)) {
                    this.state = State.IDLE;
                    return;
                }

                if (!this.stateTimer.hasTimePassed(this.lootDelayMillis)) {
                    return;
                }

                int rows = genericContainerScreen.getScreenHandler().getRows();
                int i = rows * 9;
                int i2 = genericContainerScreen.getScreenHandler().slots.size();
                boolean flag2 = false;

                for (int j = i; j < i2; j++) {
                    Slot slot = genericContainerScreen.getScreenHandler().getSlot(j);
                    if (slot.hasStack() && this.isValuableItem(slot.getStack())) {
                        mc.interactionManager.clickSlot(genericContainerScreen.getScreenHandler().syncId, j, 0, SlotActionType.QUICK_MOVE, mc.player);
                        this.lootDelayMillis = (long)MathUtil.random(120.0, 150.0);
                        this.stateTimer.reset();
                        return;
                    }
                }

                if (!flag2) {
                    this.state = State.CLOSING_EC;
                }
                break;
            case CLOSING_EC:
                if (mc.currentScreen != null) {
                    mc.player.closeHandledScreen();
                }

                this.state = State.IDLE;
        }
    }

    public boolean isValuableItem(ItemStack stack) {
        Item item = stack.getItem();
        String string = stack.getName().getString();
        if (item == Items.ARROW || string.contains("Стрела")) {
            return false;
        } else if (string.contains("Хлопушка")) {
            return false;
        } else {
            return string.contains("★")
                ? true
                : item == Items.SPLASH_POTION
                    || item == Items.DRAGON_HEAD
                    || item == Items.VILLAGER_SPAWN_EGG
                    || item == Items.ZOMBIE_VILLAGER_SPAWN_EGG
                    || item == Items.DIAMOND
                    || item == Items.NETHERITE_SCRAP
                    || item == Items.NETHERITE_INGOT
                    || item == Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE
                    || item == Items.ENCHANTED_GOLDEN_APPLE
                    || item == Items.EMERALD_ORE
                    || item == Items.ENDER_EYE
                    || item == Items.TNT
                    || item == Items.NETHER_STAR
                    || item == Items.GOLDEN_APPLE
                    || item == Items.WITHER_SKELETON_SKULL
                    || item == Items.DIAMOND_BLOCK
                    || item == Items.NETHERITE_SWORD
                    || item == Items.NETHERITE_HELMET
                    || item == Items.NETHERITE_LEGGINGS
                    || item == Items.NETHERITE_CHESTPLATE
                    || item == Items.NETHERITE_BOOTS
                    || item == Items.TRIPWIRE_HOOK
                    || item == Items.BEACON
                    || item == Items.SNOWBALL
                    || item == Items.IRON_NUGGET
                    || item == Items.TOTEM_OF_UNDYING
                    || item == Items.ELYTRA
                    || item == Items.REINFORCED_DEEPSLATE;
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            boolean flag2 = this.mode.is("Warden") || this.mode.is("Danj");
            if (flag2 || this.autoOpen.getValue()) {
                if (this.autoOpen.getValue()) {
                    if (!(mc.currentScreen instanceof GenericContainerScreen)) {
                        double getX = mc.player.getX();
                        double getZ = mc.player.getZ();
                        boolean flag3 = Math.abs(Math.abs(getX) - 2000.0) <= 150.0 && Math.abs(Math.abs(getZ) - 2000.0) <= 150.0;
                        if (!flag2 || flag3) {
                            BlockPos nearestContainer = this.locateNearestContainer();
                            if (nearestContainer != null) {
                                float[] rotationTo = this.getRotationTo(nearestContainer);
                                float yaw = this.stepAngle(mc.player.getYaw(), rotationTo[0], 15.0F);
                                float pitch = this.stepAngle(mc.player.getPitch(), rotationTo[1], 15.0F);
                                RotationComponent.update(new Rotation(yaw, pitch), 400.0F, 400.0F, 1, 1);
                                if (this.enderChestOpenTimer.hasTimePassed(200L)) {
                                    double d3 = 16.0;
                                    if (mc.player.squaredDistanceTo(nearestContainer.toCenterPos()) < d3) {
                                        BlockHitResult hitResult = new BlockHitResult(nearestContainer.toCenterPos(), Direction.UP, nearestContainer, false);
                                        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
                                        mc.player.swingHand(Hand.MAIN_HAND);
                                        this.openedContainers.add(nearestContainer);
                                        this.enderChestOpenTimer.reset();
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private BlockPos locateNearestContainer() {
        BlockPos blockPos = mc.player.getBlockPos();
        BlockPos pos = null;
        double d = 16.0;

        for (int i = -4; i <= 4; i++) {
            for (int j = -4; j <= 4; j++) {
                for (int k = -4; k <= 4; k++) {
                    BlockPos pos2 = blockPos.add(i, j, k);
                    boolean flag2;
                    if (this.mode.is("Warden")) {
                        flag2 = mc.world.getBlockState(pos2).getBlock() == Blocks.CHEST
                            || mc.world.getBlockState(pos2).getBlock() == Blocks.TRAPPED_CHEST;
                    } else if (this.mode.is("Danj")) {
                        flag2 = mc.world.getBlockState(pos2).getBlock() == Blocks.BARREL;
                    } else {
                        flag2 = mc.world.getBlockState(pos2).getBlock() == Blocks.CHEST
                            || mc.world.getBlockState(pos2).getBlock() == Blocks.TRAPPED_CHEST
                            || mc.world.getBlockState(pos2).getBlock() == Blocks.BARREL;
                    }

                    double squaredDistanceTo;
                    if (flag2
                        && !((squaredDistanceTo = pos2.toCenterPos().squaredDistanceTo(mc.player.getEntityPos())) >= 16.0)
                        && !this.openedContainers.contains(pos2)
                        && !this.hasTimerHologram(pos2)
                        && squaredDistanceTo < d) {
                        d = squaredDistanceTo;
                        pos = pos2;
                    }
                }
            }
        }

        return pos;
    }

    private boolean isContainerEmpty(GenericContainerScreen genericContainerScreen) {
        int rows = genericContainerScreen.getScreenHandler().getRows();
        int i = rows * 9;

        for (int j = 0; j < i; j++) {
            if (genericContainerScreen.getScreenHandler().getSlot(j).hasStack()) {
                return false;
            }
        }

        return true;
    }

    private boolean hasTimerHologram(BlockPos pos) {
        Box box = new Box(pos).expand(0.0, 2.0, 0.0);

        for (ArmorStandEntity armorStandEntity : mc.world.getEntitiesByClass(ArmorStandEntity.class, box, armorStandEntity2 -> true)) {
            String text;
            if (armorStandEntity.hasCustomName() && ((text = armorStandEntity.getCustomName().getString()).matches(".*\\d.*") || text.contains(":"))) {
                return true;
            }
        }

        return false;
    }

    private float[] getRotationTo(BlockPos pos) {
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d centerPos = pos.toCenterPos();
        double d = centerPos.x - eyePos.x;
        double d2 = centerPos.y - eyePos.y;
        double d3 = centerPos.z - eyePos.z;
        double d4 = Math.sqrt(d * d + d3 * d3);
        float f = (float)(Math.atan2(d3, d) * 180.0 / Math.PI) - 90.0F;
        float f2 = (float)(-(Math.atan2(d2, d4) * 180.0 / Math.PI));
        return new float[]{f, f2};
    }

    private float stepAngle(float f, float f2, float f3) {
        float f4 = MathHelper.wrapDegrees(f2 - f);
        if (f4 > f3) {
            f4 = f3;
        }

        if (f4 < -f3) {
            f4 = -f3;
        }

        return f + f4;
    }

    private boolean isWhitelisted(ItemStack stack) {
        Item item = stack.getItem();
        if (this.whitelist.getValue("Player Head") && item == Items.PLAYER_HEAD) {
            return true;
        } else if (this.whitelist.getValue("Totem") && item == Items.TOTEM_OF_UNDYING) {
            return true;
        } else if (this.whitelist.getValue("Elytra") && item == Items.ELYTRA) {
            return true;
        } else if (this.whitelist.getValue("Netherite Sword") && item == Items.NETHERITE_SWORD) {
            return true;
        } else {
            return !this.whitelist.getValue("Netherite Armor")
                    || item != Items.NETHERITE_HELMET
                        && item != Items.NETHERITE_CHESTPLATE
                        && item != Items.NETHERITE_LEGGINGS
                        && item != Items.NETHERITE_BOOTS
                ? this.whitelist.getValue("Netherite Materials")
                    && (item == Items.NETHERITE_INGOT || item == Items.NETHERITE_SCRAP || item == Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)
                : true;
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        WAITING_EC,
        MOVING_TO_EC,
        CLOSING_EC;
    }
}
