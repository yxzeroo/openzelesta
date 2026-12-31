package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.StopWatch;

@ModuleInfo(
    name = "Auto Tool",
    desc = "Picks best mining tool",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoTool extends Module {
    private static final long SWAP_DELAY_MILLIS = 60L;
    private State state = State.IDLE;
    private final StopWatch stopWatch = new StopWatch();
    private int toolSlot = -1;
    private int previousSlot = -1;

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            this.state = State.IDLE;
            this.toolSlot = -1;
            this.previousSlot = -1;
        } else if (mc.currentScreen == null) {
            switch (this.state) {
                case IDLE:
                    this.tickIdle();
                    break;
                case PREPARE_SWAP:
                    this.tickPrepareSwap();
                    break;
                case MINING:
                    this.tickMining();
                    break;
                case PREPARE_RESTORE:
                    this.tickPrepareRestore();
            }
        }
    }

    @Override
    public void onDisable() {
        this.restoreAndReset();
        super.onDisable();
    }

    private void tickIdle() {
        BlockState targetedBlockState = this.targetedBlockState();
        if (targetedBlockState != null && mc.options.attackKey.isPressed()) {
            int slot = this.bestToolSlot(targetedBlockState);
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            if (slot != -1 && slot != selectedSlot) {
                this.toolSlot = slot;
                this.previousSlot = selectedSlot;
                if (slot < 9) {
                    mc.player.getInventory().setSelectedSlot(slot);
                    mc.interactionManager.syncSelectedSlot();
                    this.state = State.MINING;
                } else {
                    this.stopWatch.reset();
                    this.state = State.PREPARE_SWAP;
                }
            }
        }
    }

    private void tickPrepareSwap() {
        if (mc.options.attackKey.isPressed() && this.targetedBlockState() != null) {
            this.setMovementKeys(false);
            if (this.stopWatch.hasTimePassed(60L)) {
                this.setMovementKeys(true);
                this.swapToolSlot();
                this.state = State.MINING;
            }
        } else {
            this.resetState();
        }
    }

    private void tickMining() {
        BlockState targetedBlockState = this.targetedBlockState();
        if (mc.options.attackKey.isPressed() && targetedBlockState != null) {
            if (this.toolSlot < 9) {
                int slot = this.bestToolSlot(targetedBlockState);
                if (slot != -1 && slot < 9 && slot != mc.player.getInventory().getSelectedSlot()) {
                    this.toolSlot = slot;
                    mc.player.getInventory().setSelectedSlot(slot);
                    mc.interactionManager.syncSelectedSlot();
                }
            }
        } else {
            if (this.toolSlot < 9) {
                this.restoreSelectedSlot();
                this.resetState();
            } else {
                this.stopWatch.reset();
                this.state = State.PREPARE_RESTORE;
            }
        }
    }

    private void tickPrepareRestore() {
        this.setMovementKeys(false);
        if (this.stopWatch.hasTimePassed(60L)) {
            this.swapToolSlot();
            this.closeInventory();
            this.resetState();
        }
    }

    private void swapToolSlot() {
        if (this.toolSlot >= 9 && this.previousSlot >= 0 && this.previousSlot <= 8) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, this.toolSlot, this.previousSlot, SlotActionType.SWAP, mc.player);
        }
    }

    private void closeInventory() {
        mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
        mc.player.closeHandledScreen();
    }

    private void restoreSelectedSlot() {
        if (this.previousSlot >= 0 && this.previousSlot <= 8) {
            mc.player.getInventory().setSelectedSlot(this.previousSlot);
            mc.interactionManager.syncSelectedSlot();
        }
    }

    private BlockState targetedBlockState() {
        return mc.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK
            ? mc.world.getBlockState(blockHitResult.getBlockPos())
            : null;
    }

    private int bestToolSlot(BlockState state) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int i = this.isUsableTool(mc.player.getInventory().getStack(selectedSlot)) ? selectedSlot : -1;
        float f = i == -1 ? 1.0F : mc.player.getInventory().getStack(i).getMiningSpeedMultiplier(state);
        boolean flag = i != -1 && (!state.isToolRequired() || mc.player.getInventory().getStack(i).isSuitableFor(state));

        for (int j = 0; j < 36; j++) {
            ItemStack stack = mc.player.getInventory().getStack(j);
            if (this.isUsableTool(stack)) {
                float miningSpeedMultiplier = stack.getMiningSpeedMultiplier(state);
                boolean flag2 = !state.isToolRequired() || stack.isSuitableFor(state);
                if (flag2 && !flag || flag2 == flag && miningSpeedMultiplier > f) {
                    i = j;
                    f = miningSpeedMultiplier;
                    flag = flag2;
                }
            }
        }

        return i;
    }

    private boolean isUsableTool(ItemStack stack) {
        return !stack.isEmpty() && (!stack.isDamageable() || stack.getMaxDamage() - stack.getDamage() > 1);
    }

    private void resetState() {
        this.setMovementKeys(true);
        this.state = State.IDLE;
        this.toolSlot = -1;
        this.previousSlot = -1;
    }

    private void restoreAndReset() {
        if (mc.player != null && mc.interactionManager != null) {
            if (this.state == State.MINING || this.state == State.PREPARE_RESTORE) {
                if (this.toolSlot >= 9) {
                    this.swapToolSlot();
                    this.closeInventory();
                } else {
                    this.restoreSelectedSlot();
                }
            }

            this.setMovementKeys(true);
        }

        this.state = State.IDLE;
        this.toolSlot = -1;
        this.previousSlot = -1;
    }

    private void setMovementKeys(boolean movementKeys) {
        KeyBinding[] keyBindings = new KeyBinding[]{
            mc.options.forwardKey, mc.options.backKey, mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey
        };

        for (KeyBinding keyBinding : keyBindings) {
            boolean pressed = false;
            if (movementKeys) {
                Key fromTranslationKey = InputUtil.fromTranslationKey(keyBinding.getBoundKeyTranslationKey());
                if (fromTranslationKey.getCategory() == net.minecraft.client.util.InputUtil.Type.MOUSE) {
                    pressed = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), fromTranslationKey.getCode()) == 1;
                } else if (fromTranslationKey.getCode() > 0) {
                    pressed = InputUtil.isKeyPressed(mc.getWindow(), fromTranslationKey.getCode());
                }
            }

            keyBinding.setPressed(pressed);
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        PREPARE_SWAP,
        MINING,
        PREPARE_RESTORE;
    }
}
