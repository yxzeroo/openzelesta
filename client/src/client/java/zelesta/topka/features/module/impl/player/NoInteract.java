package zelesta.topka.features.module.impl.player;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AbstractChestBlock;
import net.minecraft.block.AbstractFurnaceBlock;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.BeaconBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BrewingStandBlock;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.CartographyTableBlock;
import net.minecraft.block.ComparatorBlock;
import net.minecraft.block.CrafterBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.DaylightDetectorBlock;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.EnchantingTableBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.GrindstoneBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.LoomBlock;
import net.minecraft.block.NoteBlock;
import net.minecraft.block.RepeaterBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.StonecutterBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "No Interact",
    category = Category.PLAYER,
    desc = "Uses the held item instead of opening blocks"
)
@Environment(EnvType.CLIENT)
public class NoInteract extends Module {
    private final MultiBooleanSetting workstations = new MultiBooleanSetting(
        this,
        "Blocks",
        new BooleanSetting("Containers", true),
        new BooleanSetting("Doors", true),
        new BooleanSetting("Redstone", true),
        new BooleanSetting("Workstations", true)
    );
    private final ModeSetting when = new ModeSetting(this, "When", "Holding item", "Aura target", "Always");

    public static NoInteract get() {
        return Instance.get(NoInteract.class);
    }

    public ActionResult interact(ClientPlayerEntity player, Hand hand, BlockHitResult blockHitResult, Supplier<ActionResult> supplier) {
        if (mc.world != null && this.isIgnoredBlock(mc.world.getBlockState(blockHitResult.getBlockPos()).getBlock()) && this.shouldBypass(player)) {
            ItemStack stackInHand = player.getStackInHand(hand);
            if (!stackInHand.isEmpty() && !this.isUsableItem(stackInHand)) {
                return player.isSneaking() ? supplier.get() : this.interactAsSneaking(player, supplier);
            } else {
                return ActionResult.PASS;
            }
        } else {
            return supplier.get();
        }
    }

    private ActionResult interactAsSneaking(ClientPlayerEntity player, Supplier<ActionResult> supplier) {
        PlayerInput playerInput = player.input.playerInput;
        PlayerInput input = new PlayerInput(playerInput.forward(), playerInput.backward(), playerInput.left(), playerInput.right(), playerInput.jump(), true, playerInput.sprint());
        player.networkHandler.sendPacket(new PlayerInputC2SPacket(input));
        player.input.playerInput = input;

        ActionResult actionResult;
        try {
            actionResult = supplier.get();
        } finally {
            player.input.playerInput = playerInput;
            player.networkHandler.sendPacket(new PlayerInputC2SPacket(playerInput));
        }

        return actionResult;
    }

    private boolean shouldBypass(ClientPlayerEntity player) {
        if (this.when.is("Always")) {
            return true;
        } else {
            return this.when.is("Aura target")
                ? AttackAura.get().isEnabled() && AttackAura.target != null
                : this.isUsableItem(player.getMainHandStack()) || this.isUsableItem(player.getOffHandStack());
        }
    }

    private boolean isUsableItem(ItemStack stack) {
        return stack.contains(DataComponentTypes.CONSUMABLE)
            || stack.isOf(Items.ENDER_PEARL)
            || stack.isOf(Items.SPLASH_POTION)
            || stack.isOf(Items.LINGERING_POTION);
    }

    private boolean isIgnoredBlock(Block block) {
        if (block instanceof AbstractChestBlock
            || block instanceof BarrelBlock
            || block instanceof ShulkerBoxBlock
            || block instanceof HopperBlock
            || block instanceof DispenserBlock
            || block instanceof AbstractFurnaceBlock
            || block instanceof BrewingStandBlock
            || block instanceof CrafterBlock) {
            return this.workstations.getValue("Containers");
        } else if (block instanceof DoorBlock || block instanceof TrapdoorBlock || block instanceof FenceGateBlock) {
            return this.workstations.getValue("Doors");
        } else if (block instanceof ButtonBlock
            || block instanceof LeverBlock
            || block instanceof RepeaterBlock
            || block instanceof ComparatorBlock
            || block instanceof NoteBlock
            || block instanceof DaylightDetectorBlock) {
            return this.workstations.getValue("Redstone");
        } else {
            return !(block instanceof CraftingTableBlock)
                    && !(block instanceof AnvilBlock)
                    && !(block instanceof EnchantingTableBlock)
                    && !(block instanceof GrindstoneBlock)
                    && !(block instanceof LoomBlock)
                    && !(block instanceof CartographyTableBlock)
                    && !(block instanceof StonecutterBlock)
                    && !(block instanceof BeaconBlock)
                ? false
                : this.workstations.getValue("Workstations");
        }
    }
}
