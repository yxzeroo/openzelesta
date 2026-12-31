package zelesta.topka.features.module.impl.combat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.Blocks;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.notification.NotificationManager;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Arrow Cart",
    desc = "TNT cart on arrow hit",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class ArrowCart extends Module {
    private final SliderSetting range = new SliderSetting(this, "Range", 6.0F, 2.0F, 6.0F, 0.5F);
    private final SliderSetting placeDelay = new SliderSetting(this, "Place delay", 1.0F, 0.0F, 10.0F, 1.0F);
    private static final int MAX_PREDICTION_TICKS = 80;
    private static final double ARROW_GRAVITY = 0.05;
    private static final double SCAN_RANGE = 128.0;
    private final Set<Integer> handledArrows = new HashSet<>();
    private final Map<Integer, BlockPos> plannedRails = new HashMap<>();
    private int cooldownTicks;

    public static ArrowCart get() {
        return Instance.get(ArrowCart.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (mc.player != null
            && (this.findHotbarSlot(ArrowCart::isRailItem) == -1 || this.findHotbarSlot(ArrowCart::isTntMinecart) == -1)) {
            NotificationManager.send("Arrow Cart: keep rails and a TNT minecart in the hotbar", NotificationManager.Type.WARNING);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            this.reset();
        } else if (mc.currentScreen == null) {
            if (this.cooldownTicks > 0) {
                this.cooldownTicks--;
            }

            this.handleArrows();
        }
    }

    private void handleArrows() {
        Set<Integer> set2 = new HashSet<>();

        for (PersistentProjectileEntity persistentProjectileEntity : mc.world
            .getEntitiesByClass(
                PersistentProjectileEntity.class,
                mc.player.getBoundingBox().expand(SCAN_RANGE),
                persistentProjectileEntity2 -> persistentProjectileEntity2.getOwner() == mc.player && !(persistentProjectileEntity2 instanceof TridentEntity)
            )) {
            int getId = persistentProjectileEntity.getId();
            set2.add(getId);
            if (!this.handledArrows.contains(getId) && this.cooldownTicks <= 0) {
                BlockPos plannedRail = this.plannedRails.get(getId);
                if (plannedRail == null) {
                    if (persistentProjectileEntity.getVelocity().lengthSquared() <= 1.0E-4) {
                        continue;
                    }

                    BlockPos blockPos = this.predictRailPos(persistentProjectileEntity);
                    if (blockPos == null || !this.inReach(blockPos)) {
                        continue;
                    }

                    int hotbarSlot = this.findHotbarSlot(ArrowCart::isTntMinecart);
                    if (hotbarSlot == -1 || !this.isRail(blockPos) && !this.placeRail(blockPos)) {
                        continue;
                    }

                    this.plannedRails.put(getId, blockPos);
                    this.cooldownTicks = this.placeDelay.getValue().intValue();
                    if (this.cooldownTicks > 0) {
                        continue;
                    }

                    plannedRail = blockPos;
                }

                if (this.isRail(plannedRail) && !this.hasTntMinecart(plannedRail)) {
                    this.placeCart(plannedRail);
                    this.cooldownTicks = this.placeDelay.getValue().intValue();
                }

                this.handledArrows.add(getId);
                this.plannedRails.remove(getId);
            }
        }

        this.handledArrows.retainAll(set2);
        this.plannedRails.keySet().retainAll(set2);
    }

    private boolean inReach(BlockPos pos) {
        double d = Math.min((double)this.range.getValue().floatValue(), mc.player.getBlockInteractionRange());
        return new Box(pos).squaredMagnitude(mc.player.getEyePos()) <= d * d;
    }

    private BlockPos predictRailPos(PersistentProjectileEntity entity) {
        Vec3d entityPos = entity.getEntityPos();
        Vec3d velocity = entity.getVelocity();

        for (int i = 1; i <= MAX_PREDICTION_TICKS; i++) {
            Vec3d start = entityPos;
            entityPos = entityPos.add(velocity);
            velocity = this.nextVelocity(entityPos, velocity);
            BlockHitResult blockHitResult = mc.world.raycast(new RaycastContext(start, entityPos, ShapeType.COLLIDER, FluidHandling.NONE, entity));
            if (blockHitResult.getType() != Type.MISS) {
                return this.railPosForHit(blockHitResult);
            }

            if (entityPos.y < mc.world.getBottomY() - 2) {
                break;
            }
        }

        return null;
    }

    private Vec3d nextVelocity(Vec3d vec, Vec3d vec2) {
        BlockPos pos = BlockPos.ofFloored(vec.x, vec.y, vec.z);
        double d = mc.world.getFluidState(pos).isEmpty() ? 0.99 : 0.6;
        return new Vec3d(vec2.x * d, vec2.y * d - ARROW_GRAVITY, vec2.z * d);
    }

    private BlockPos railPosForHit(BlockHitResult blockHitResult) {
        BlockPos blockPos = blockHitResult.getBlockPos();
        if (this.isRail(blockPos)) {
            return blockPos;
        } else {
            BlockPos offset = blockPos.offset(blockHitResult.getSide());
            if (this.canHoldRail(offset)) {
                return offset;
            } else if (blockHitResult.getSide().getAxis() != Axis.Y && this.canHoldRail(offset.down())) {
                return offset.down();
            } else {
                return this.canHoldRail(blockPos.up()) ? blockPos.up() : null;
            }
        }
    }

    private boolean isRail(BlockPos pos) {
        return mc.world.getBlockState(pos).getBlock() instanceof AbstractRailBlock;
    }

    private boolean canHoldRail(BlockPos pos) {
        return this.isRail(pos)
            || mc.world.getBlockState(pos).isReplaceable() && Blocks.RAIL.getDefaultState().canPlaceAt(mc.world, pos);
    }

    private boolean placeRail(BlockPos vec) {
        int hotbarSlot = this.findHotbarSlot(ArrowCart::isRailItem);
        if (hotbarSlot == -1) {
            return false;
        } else {
            BlockHitResult blockHitResult = new BlockHitResult(Vec3d.ofBottomCenter(vec), Direction.UP, vec.down(), false);
            ActionResult actionResult = this.interactWithSlot(hotbarSlot, blockHitResult);
            return actionResult.isAccepted() || this.isRail(vec);
        }
    }

    private void placeCart(BlockPos blockPos) {
        int hotbarSlot = this.findHotbarSlot(ArrowCart::isTntMinecart);
        if (hotbarSlot != -1) {
            BlockHitResult blockHitResult = new BlockHitResult(Vec3d.ofBottomCenter(blockPos).add(0.0, 0.0625, 0.0), Direction.UP, blockPos, false);
            this.interactWithSlot(hotbarSlot, blockHitResult);
        }
    }

    private ActionResult interactWithSlot(int slot, BlockHitResult hitResult) {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
        ActionResult actionResult = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
        if (actionResult.isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }

        if (selectedSlot != slot) {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
            mc.interactionManager.syncSelectedSlot();
        }

        return actionResult;
    }

    private boolean hasTntMinecart(BlockPos pos) {
        return !mc.world.getEntitiesByClass(TntMinecartEntity.class, new Box(pos).expand(0.1), tntMinecartEntity -> true).isEmpty();
    }

    private int findHotbarSlot(Predicate<ItemStack> predicate) {
        for (int i = 0; i < 9; i++) {
            if (predicate.test(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }

        return -1;
    }

    private static boolean isRailItem(ItemStack stack) {
        return stack.isIn(ItemTags.RAILS);
    }

    private static boolean isTntMinecart(ItemStack stack) {
        return stack.isOf(Items.TNT_MINECART);
    }

    private void reset() {
        this.handledArrows.clear();
        this.plannedRails.clear();
        this.cooldownTicks = 0;
    }
}
