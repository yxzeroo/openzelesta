package zelesta.topka.features.module.impl.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.util.math.MathHelper;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BlockListSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.ExplosionUtil;

@ModuleInfo(
    name = "AutoTrap",
    desc = "Traps targets in blocks",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoTrap extends CombatPlacer {
    private static final double BOX_EPSILON = 1.0E-7;
    public final BlockListSetting blocks = new BlockListSetting(this, "Blocks");
    public final ModeSetting trapMode = new ModeSetting(this, "Trap mode", "Cage", "Box", "Head", "Legs");
    public final ModeSetting placeOrder = new ModeSetting(this, "Place order", "Furthest", "Closest");
    public final BooleanSetting antiDig = new BooleanSetting(this, "Anti dig", true);

    public AutoTrap() {
        this.blocks.addId("minecraft:obsidian");
    }

    public static AutoTrap get() {
        return Instance.get(AutoTrap.class);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetPlacement();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        this.trackPacket(event);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        this.updatePlacement(false);
        if (this.antiDig.getValue()) {
            this.tryPrePlaceFloor(this.collectTrapPositions());
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (this.consumeUrgentChange()) {
            this.updatePlacement(false);
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        this.renderPlacement(event);
    }

    @Override
    boolean usable(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem && this.blocks.resolveBlocks().contains(blockItem.getBlock());
    }

    @Override
    boolean canBreakCrystal(EndCrystalEntity endCrystalEntity) {
        double d = ExplosionUtil.damage(endCrystalEntity.getEntityPos(), 6.0F, mc.player, null);
        return d + 4.0 < mc.player.getHealth() + mc.player.getAbsorptionAmount();
    }

    private List<BlockPos> collectTrapPositions() {
        if (mc.player != null && mc.world != null) {
            PlayerEntity player = mc.world.getPlayers().stream().filter(this::validTarget).min(this.byView()).orElse(null);
            if (player == null) {
                return List.of();
            } else {
                Box boundingBox = player.getBoundingBox();
                int i = MathHelper.floor(boundingBox.minY + 1.0E-7);
                int i2 = MathHelper.floor(boundingBox.minX + 1.0E-7);
                int i3 = MathHelper.floor(boundingBox.maxX - 1.0E-7);
                int i4 = MathHelper.floor(boundingBox.minZ + 1.0E-7);
                int i5 = MathHelper.floor(boundingBox.maxZ - 1.0E-7);
                List<BlockPos> pos = new ArrayList<>();

                for (int j = i2; j <= i3; j++) {
                    for (int k = i4; k <= i5; k++) {
                        BlockPos pos2 = new BlockPos(j, i - 1, k);
                        if (this.miningProgressByOther(pos2) >= 7) {
                            pos.add(pos2);
                        }
                    }
                }

                return pos;
            }
        } else {
            return List.of();
        }
    }

    @Override
    List<BlockPos> plannedCells() {
        PlayerEntity player = mc.world.getPlayers().stream().filter(this::validTarget).min(this.byView()).orElse(null);
        if (player == null) {
            return List.of();
        } else {
            Box boundingBox = player.getBoundingBox();
            double d = player.isOnGround() ? boundingBox.maxY : Math.max(boundingBox.minY + 1.0E-7, boundingBox.maxY - 0.5);
            int i = MathHelper.floor(boundingBox.minY + 1.0E-7);
            int i2 = MathHelper.floor(d - 1.0E-7);
            double d2 = player.getY() - player.lastY;
            int i3 = !player.isOnGround() && d2 < -0.05 ? Math.min(i, MathHelper.floor(boundingBox.minY + d2 + 1.0E-7)) : i;
            boolean flag = this.trapMode.is("Cage");
            boolean antiDig = this.antiDig.getValue();
            boolean flag3 = player.handSwinging && player.getPitch() > 45.0F;
            Set<BlockPos> set = new LinkedHashSet<>();
            Set<BlockPos> set2 = new LinkedHashSet<>();
            Set<BlockPos> set3 = new LinkedHashSet<>();
            int i4 = MathHelper.floor(boundingBox.minX + 1.0E-7);
            int i5 = MathHelper.floor(boundingBox.maxX - 1.0E-7);
            int i6 = MathHelper.floor(boundingBox.minZ + 1.0E-7);
            int i7 = MathHelper.floor(boundingBox.maxZ - 1.0E-7);

            for (int j = i4; j <= i5; j++) {
                for (int k = i6; k <= i7; k++) {
                    for (int l = i; l <= i2; l++) {
                        set.add(new BlockPos(j, l, k));
                    }

                    if (flag || antiDig) {
                        BlockPos pos = new BlockPos(j, i - 1, k);
                        set2.add(pos);
                        if (i3 < i) {
                            set2.add(new BlockPos(j, i3 - 1, k));
                        }

                        if (antiDig && (flag3 || this.isBeingMinedByOther(pos))) {
                            set3.add(pos.down());
                        }
                    }
                }
            }

            Set<BlockPos> set4 = new LinkedHashSet<>();

            for (BlockPos pos2 : set) {
                if (pos2.getY() == i2 && !this.trapMode.is("Legs")) {
                    set4.add(pos2.up());
                }

                if ((!this.trapMode.is("Head") || pos2.getY() >= i2) && (!this.trapMode.is("Legs") || pos2.getY() <= i)) {
                    for (Direction direction : Type.HORIZONTAL) {
                        BlockPos offset = pos2.offset(direction);
                        if (!set.contains(offset)) {
                            set4.add(offset);
                        }
                    }
                }
            }

            Comparator<BlockPos> comparator = Comparator.comparingDouble(pos4 -> mc.player.getEyePos().squaredDistanceTo(pos4.toCenterPos()));
            if (this.placeOrder.is("Furthest")) {
                comparator = comparator.reversed();
            }

            Set<BlockPos> set5 = new LinkedHashSet<>(this.recentPlacedPositions());
            Set<BlockPos> set6 = new LinkedHashSet<>();

            for (BlockPos pos5 : set2.stream().sorted(comparator).toList()) {
                this.addWithSupport(pos5, set, set6, set5);
            }

            for (BlockPos pos6 : set3.stream().sorted(comparator).toList()) {
                this.addWithSupport(pos6, set, set6, set5);
            }

            for (BlockPos pos7 : set4.stream().sorted(comparator).toList()) {
                this.addWithSupport(pos7, set, set6, set5);
            }

            return new ArrayList<>(set6);
        }
    }

    private void addWithSupport(BlockPos blockPos, Set<BlockPos> set, Set<BlockPos> set2, Set<BlockPos> set3) {
        if (!set2.contains(blockPos) && mc.world.getBlockState(blockPos).isReplaceable()) {
            if (!this.hasSupport(blockPos, set3)) {
                for (Direction direction : Direction.values()) {
                    if (direction != Direction.UP) {
                        BlockPos offset = blockPos.offset(direction);
                        if (!set.contains(offset) && mc.world.getBlockState(offset).isReplaceable() && this.hasSupport(offset, set3)) {
                            BlockPos immutable = offset.toImmutable();
                            if (set2.add(immutable)) {
                                set3.add(immutable);
                            }
                            break;
                        }
                    }
                }
            }

            BlockPos immutable2 = blockPos.toImmutable();
            if (set2.add(immutable2)) {
                set3.add(immutable2);
            }
        }
    }
}
