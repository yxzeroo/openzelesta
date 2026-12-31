package zelesta.topka.features.module.impl.combat;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "AutoWeb",
    desc = "Places webs on targets",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoWeb extends CombatPlacer {
    private static final double BOX_EPSILON = 1.0E-7;
    public final ModeSetting targetMode = new ModeSetting(this, "Target mode", "Auto", "All");
    public final ModeSetting face = new ModeSetting(this, "Face", "Off", "On", "Only", "Custom").set("On");
    public final BooleanSetting prioritizeAuraTarget = new BooleanSetting(this, "Prioritize aura target", true)
        .setVisible(() -> this.targetMode.is("Auto"));
    public final ModeSetting handToUse = new ModeSetting(this, "Hand to use", "Main hand", "Off hand");
    public final BooleanSetting predictPosition = new BooleanSetting(this, "Predict position", true);
    public final SliderSetting predictionTicks = new SliderSetting(this, "Prediction ticks", 0.0F, 0.0F, 10.0F, 1.0F)
        .setVisible(this.predictPosition::getValue);
    public final BooleanSetting antiDig = new BooleanSetting(this, "Anti dig", true);
    public final MultiBooleanSetting placementOptions = new MultiBooleanSetting(
            this,
            "Placement options",
            new BooleanSetting("Legs", true),
            new BooleanSetting("Head", true),
            new BooleanSetting("Surround", false),
            new BooleanSetting("Upper surround", false)
        )
        .setVisible(() -> this.face.is("Custom"));
    public final BooleanSetting placeUpperWeb = new BooleanSetting(this, "Place upper web", true).setVisible(() -> this.face.is("Custom"));

    public static AutoWeb get() {
        return Instance.get(AutoWeb.class);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetPlacement();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        this.trackPacket(event);
    }

    @EventHandler(
        priority = -250
    )
    public void onUpdate(EventUpdate event) {
        this.updatePlacement(AutoTrap.get().busy());
    }

    @EventHandler(
        priority = -250
    )
    public void onMotion(MotionEvent event) {
        if (this.consumeUrgentChange()) {
            this.updatePlacement(AutoTrap.get().busy());
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        this.renderPlacement(event);
    }

    @Override
    Hand placementHand() {
        return this.handToUse.is("Off hand") ? Hand.OFF_HAND : Hand.MAIN_HAND;
    }

    @Override
    boolean usable(ItemStack stack) {
        return stack.isOf(Items.COBWEB);
    }

    @Override
    boolean showRange() {
        return false;
    }

    @Override
    List<BlockPos> plannedCells() {
        Set<BlockPos> set = new LinkedHashSet<>();
        if (this.targetMode.is("All")) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (this.validTarget(player)) {
                    this.collectWebPositions(set, player);
                }
            }
        } else {
            PlayerEntity playerEntity = this.pickTarget();
            if (playerEntity != null) {
                this.collectWebPositions(set, playerEntity);
            }
        }

        return List.copyOf(set);
    }

    private PlayerEntity pickTarget() {
        if (this.prioritizeAuraTarget.getValue()) {
            PlayerEntity currentTarget = CrystalAura.get().currentTarget();
            if (currentTarget != null && this.validTarget(currentTarget)) {
                return currentTarget;
            }

            if (AttackAura.get().isEnabled() && AttackAura.target instanceof PlayerEntity player && this.validTarget(player)) {
                return player;
            }
        }

        return mc.world.getPlayers().stream().filter(this::validTarget).min(this.byView()).orElse(null);
    }

    private void collectWebPositions(Set<BlockPos> set, PlayerEntity player) {
        Box boundingBox = player.getBoundingBox();
        BlockPos pos = new BlockPos(MathHelper.floor(player.getX()), MathHelper.floor(boundingBox.minY + BOX_EPSILON), MathHelper.floor(player.getZ()));
        BlockPos down = pos.down();
        double d = player.getY() - player.lastY;
        boolean flag = !player.isOnGround() && d < -0.05;
        boolean flag2 = player.handSwinging && player.getPitch() > 60.0F;
        boolean flag3 = this.antiDig.getValue()
            && (flag || flag2 || this.isBeingMinedByOther(down) || mc.world.getBlockState(down).isReplaceable());
        if (flag3) {
            if (mc.world.getBlockState(down).isReplaceable()) {
                this.addIfWebbable(set, down);
            }

            if ((flag2 || this.isBeingMinedByOther(down)) && mc.world.getBlockState(down.down()).isReplaceable()) {
                this.addIfWebbable(set, down.down());
            }
        }

        BlockPos blockPos = this.predictTargetPos(player);
        BlockPos pos2 = blockPos.up();
        if (this.face.is("Custom")) {
            if (this.placementOptions.getValue("Legs")) {
                this.addIfWebbable(set, blockPos);
            }

            if (this.placementOptions.getValue("Head") || this.placeUpperWeb.getValue()) {
                this.addIfWebbable(set, pos2);
            }

            for (Direction direction : Type.HORIZONTAL) {
                if (this.placementOptions.getValue("Surround")) {
                    this.addIfWebbable(set, blockPos.offset(direction));
                }

                if (this.placementOptions.getValue("Upper surround")) {
                    this.addIfWebbable(set, pos2.offset(direction));
                }
            }
        } else {
            boolean isOf = mc.world.getBlockState(pos).isOf(Blocks.COBWEB);
            boolean isOf2 = mc.world.getBlockState(pos.up()).isOf(Blocks.COBWEB);
            if (!isOf || !this.face.is("Off") && !isOf2 || flag3) {
                if (!this.face.is("Only")) {
                    this.addIfWebbable(set, blockPos);
                }

                if (!this.face.is("Off")) {
                    this.addIfWebbable(set, pos2);
                }
            }
        }
    }

    private void addIfWebbable(Set<BlockPos> set, BlockPos pos) {
        BlockState blockState = mc.world.getBlockState(pos);
        if (!blockState.isOf(Blocks.COBWEB)
            && blockState.getFluidState().isEmpty()
            && blockState.isReplaceable()
            && !new Box(pos).intersects(mc.player.getBoundingBox())) {
            set.add(pos.toImmutable());
        }
    }

    private BlockPos predictTargetPos(PlayerEntity player) {
        if (!this.predictPosition.getValue()) {
            return player.getBlockPos();
        } else {
            int intValue = this.predictionTicks.getValue().intValue();
            if (intValue == 0) {
                intValue = Math.clamp((long)Math.round(0.12857F * (this.latency(mc.player) + this.latency(player)) - 7.0F), 0, 100);
            }

            Vec3d entityPos = player.getEntityPos();
            double d = player.getX() - player.lastX;
            double y = player.getY() - player.lastY;
            double d2 = player.getZ() - player.lastZ;
            double x = d + Math.copySign(0.3, d == 0.0 ? -1.0 : d);
            double z = d2 + Math.copySign(0.3, d2 == 0.0 ? -1.0 : d2);
            boolean flag = !player.isOnGround() && y < -0.05;

            for (int i = 0; i < intValue && (d != 0.0 || d2 != 0.0 || flag); i++) {
                double x2 = d;
                double z2 = d2;
                if ((d != 0.0 || d2 != 0.0)
                    && (
                        !mc.world.getBlockState(BlockPos.ofFloored(entityPos.add(x, 0.25, z))).isReplaceable()
                            || !mc.world.getBlockState(BlockPos.ofFloored(entityPos.add(x, 1.0, z))).isReplaceable()
                    )) {
                    x2 = 0.0;
                    z2 = 0.0;
                }

                double y2 = 0.0;
                if (flag && mc.world.getBlockState(BlockPos.ofFloored(entityPos.add(x2, y, z2))).isReplaceable()) {
                    y2 = y;
                } else {
                    flag = false;
                }

                if (x2 == 0.0 && y2 == 0.0 && z2 == 0.0) {
                    break;
                }

                entityPos = entityPos.add(x2, y2, z2);
            }

            return BlockPos.ofFloored(entityPos);
        }
    }
}
