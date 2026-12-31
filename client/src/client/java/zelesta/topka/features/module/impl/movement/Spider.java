package zelesta.topka.features.module.impl.movement;

import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.notification.NotificationManager;
import zelesta.topka.other.utils.other.TimerUtil;

@ModuleInfo(
    name = "Spider",
    desc = "Lets you climb walls",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Spider extends Module {
    public ModeSetting modeSpider = new ModeSetting(
            this, "Mode", "Default", "Matrix", "Ground Pulse", "FunTime", "Blocks", "Slime", "Water Bucket", "Phantom Water"
        )
        .alias("FT - 2", "Blocks")
        .alias("FT - 2 2", "Blocks")
        .alias("SpookyTime", "Water Bucket")
        .alias("Water", "Phantom Water");
    private final SliderSetting speed = new SliderSetting(this, "Speed", 1.0F, 0.5F, 4.0F, 0.05F)
        .setVisible(() -> this.modeSpider.is("Default") || this.modeSpider.is("FunTime"));
    private final SliderSetting delayMs = new SliderSetting(this, "Delay ms", 90.0F, 40.0F, 400.0F, 10.0F)
        .setVisible(() -> this.modeSpider.is("Matrix") || this.modeSpider.is("Blocks"));
    private final SliderSetting radius = new SliderSetting(this, "Radius", 5.0F, 1.0F, 10.0F, 0.5F)
        .setVisible(() -> this.modeSpider.is("Phantom Water"));
    private final BooleanSetting autoBucket = new BooleanSetting(this, "Auto bucket", true)
        .setVisible(() -> this.modeSpider.is("Phantom Water"));
    private final BindSetting placeKey = new BindSetting(this, "Place key").setVisible(() -> this.modeSpider.is("Phantom Water"));
    private static final int OFFHAND_SLOT = 45;
    private static final int INT_NEG_16728065 = -16728065;
    private static final int[] HIGHLIGHT_COLORS = new int[]{-16728065, -16728065, -16728065, -16728065};
    private static final int ALL_FACES = 63;
    private final CopyOnWriteArrayList<BlockPos> copyOnWriteArrayList = new CopyOnWriteArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private boolean placeKeyWasDown = false;
    private final TimerUtil timerUtil = new TimerUtil();
    private final TimerUtil slimeTimer = new TimerUtil();
    private final TimerUtil waterBucketTimer = new TimerUtil();
    private int slimeTicks;
    private boolean pitchDownPending;

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (mc.player != null && mc.world != null) {
            if (this.hozColl()) {
                switch (this.modeSpider.getValue()) {
                    case "Matrix" -> {
                        long longValue = this.delayMs.getValue().longValue();
                        if (this.timerUtil.finished(longValue)) {
                            event.ground(true);
                            mc.player.setOnGround(true);
                            mc.player.jump();
                            mc.player.fallDistance = 0.0;
                            this.timerUtil.reset();
                        }
                    }
                    case "Water Bucket" -> {
                        if (mc.player.getMainHandStack().isOf(Items.WATER_BUCKET) && this.waterBucketTimer.finished(310L)) {
                            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                            mc.player.swingHand(Hand.MAIN_HAND);
                            mc.player.setVelocity(mc.player.getVelocity().x, 0.35, mc.player.getVelocity().z);
                            mc.player.fallDistance = 0.0;
                            this.waterBucketTimer.reset();
                        }
                    }
                    case "Ground Pulse" -> {
                        mc.player.setOnGround(mc.player.age % 3 == 0);
                        if (mc.player.isOnGround()) {
                            mc.player.setVelocity(mc.player.getVelocity().x, 0.42, mc.player.getVelocity().z);
                            mc.player.fallDistance = 0.0;
                        }
                    }
                    case "Default" -> {
                        if (!mc.player.isOnGround()) {
                            mc.player
                                .setVelocity(
                                    mc.player.getVelocity().x, 0.21 * this.speed.getValue().floatValue(), mc.player.getVelocity().z
                                );
                            mc.player.fallDistance = 0.0;
                        }
                    }
                    case "Slime" -> {
                        this.tickSlime();
                    }
                    case "FunTime" -> {
                        long l = (long)MathHelper.clamp(
                            320.0 / Math.max(0.5, (double)this.speed.getValue().floatValue()), 60.0, 480.0
                        );
                        if (this.timerUtil.finished(l)) {
                            event.ground(true);
                            mc.player.setOnGround(true);
                            mc.player.verticalCollision = true;
                            mc.player.horizontalCollision = true;
                            mc.player.jump();
                            mc.player.fallDistance = 0.0;
                            this.timerUtil.reset();
                        }
                    }
                    case "Blocks" -> {
                        this.climbByPlacing(event);
                    }
                }
            }
        }
    }

    private void climbByPlacing(MotionEvent event) {
        if (!mc.player.isOnGround()) {
            int slot = this.climbBlockSlot();
            if (slot != -1) {
                RotationComponent.update(new Rotation(mc.gameRenderer.getCamera().getYaw(), 62.0F), 255.0F, 255.0F, 0, 50);
                if (mc.crosshairTarget instanceof BlockHitResult hitResult && hitResult.getType() == Type.BLOCK) {
                    if (!mc.world.getBlockState(hitResult.getBlockPos()).isReplaceable()) {
                        long longValue = this.delayMs.getValue().longValue();
                        if (this.slimeTimer.hasTimeElapsed(longValue)) {
                            int selectedSlot = mc.player.getInventory().getSelectedSlot();
                            mc.player.getInventory().setSelectedSlot(slot);
                            mc.interactionManager.syncSelectedSlot();
                            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
                            mc.player.swingHand(Hand.MAIN_HAND);
                            mc.player.getInventory().setSelectedSlot(selectedSlot);
                            mc.interactionManager.syncSelectedSlot();
                            this.slimeTimer.reset();
                        }

                        if (this.timerUtil.finished(Math.max(80L, longValue + 20L))) {
                            event.ground(true);
                            mc.player.setOnGround(true);
                            mc.player.jump();
                            mc.player.fallDistance = 0.0;
                            this.timerUtil.reset();
                        }
                    }
                }
            }
        }
    }

    private void tickSlime() {
        BlockPos ofFloored = BlockPos.ofFloored(mc.player.getEntityPos());
        boolean flag3 = mc.world.getBlockState(ofFloored.offset(Direction.EAST)).isOf(Blocks.SLIME_BLOCK)
            || mc.world.getBlockState(ofFloored.offset(Direction.WEST)).isOf(Blocks.SLIME_BLOCK)
            || mc.world.getBlockState(ofFloored.offset(Direction.SOUTH)).isOf(Blocks.SLIME_BLOCK)
            || mc.world.getBlockState(ofFloored.offset(Direction.NORTH)).isOf(Blocks.SLIME_BLOCK);
        if (flag3 && !(mc.player.getVelocity().y <= -1.0)) {
            if (mc.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK) {
                if (!mc.world.getBlockState(blockHitResult.getBlockPos()).isAir()) {
                    int itemInHotBar = InvUtil.getItemInHotBar(Items.SLIME_BLOCK);
                    if (itemInHotBar != -1) {
                        BlockHitResult hitResult = new BlockHitResult(blockHitResult.getPos(), blockHitResult.getSide(), blockHitResult.getBlockPos(), true);
                        int selectedSlot = mc.player.getInventory().getSelectedSlot();
                        mc.player.getInventory().setSelectedSlot(itemInHotBar);
                        mc.interactionManager.syncSelectedSlot();
                        this.pitchDownPending = true;
                        if (this.slimeTicks >= 1) {
                            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
                            mc.player.setVelocity(mc.player.getVelocity().x, 0.62, mc.player.getVelocity().z);
                            mc.player.swingHand(Hand.MAIN_HAND);
                            this.slimeTicks = 0;
                        } else {
                            this.slimeTicks++;
                        }

                        mc.player.getInventory().setSelectedSlot(selectedSlot);
                        mc.interactionManager.syncSelectedSlot();
                    }
                }
            }
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (this.pitchDownPending) {
                mc.player.setPitch(60.0F);
                this.pitchDownPending = false;
            }

            if (!this.modeSpider.is("Phantom Water")) {
                this.removePhantomWater();
                this.placeKeyWasDown = false;
            } else {
                int placeKey = this.placeKey.get();
                boolean placeKeyWasDown = placeKey > 0 && GLFW.glfwGetKey(mc.getWindow().getHandle(), placeKey) == 1;
                if (placeKeyWasDown && !this.placeKeyWasDown) {
                    this.placePhantomWater();
                }

                this.placeKeyWasDown = placeKeyWasDown;

                for (BlockPos pos : this.copyOnWriteArrayList) {
                    mc.world.setBlockState(pos, Blocks.WATER.getDefaultState(), 3);
                }
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null && !this.copyOnWriteArrayList.isEmpty()) {
            if (this.modeSpider.is("Phantom Water")) {
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

                for (BlockPos pos : this.copyOnWriteArrayList) {
                    EntityEsp.drawBoxOutline(
                        immediate.getBuffer(EntityEsp.BOX_LINE_LAYER),
                        positionMatrix,
                        pos.getX() - cameraPos.getX(),
                        pos.getY() - cameraPos.getY(),
                        pos.getZ() - cameraPos.getZ(),
                        pos.getX() + 1 - cameraPos.getX(),
                        pos.getY() + 1 - cameraPos.getY(),
                        pos.getZ() + 1 - cameraPos.getZ(),
                        HIGHLIGHT_COLORS,
                        ALL_FACES,
                        1.0,
                        0.0
                    );
                }

                immediate.draw();
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.copyOnWriteArrayList.clear();
        this.placeKeyWasDown = false;
        this.pitchDownPending = false;
        this.slimeTicks = 0;
        this.bufferAllocator.clear();
    }

    @Override
    protected void onDisable() {
        this.removePhantomWater();
        this.placeKeyWasDown = false;
        this.pitchDownPending = false;
        this.slimeTicks = 0;
        super.onDisable();
    }

    private void placePhantomWater() {
        if (mc.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK) {
            float radius = this.radius.getValue();
            if (!(mc.player.squaredDistanceTo(blockHitResult.getBlockPos().toCenterPos()) > radius * radius)) {
                BlockPos offset = blockHitResult.getBlockPos().offset(blockHitResult.getSide());
                if (mc.world.getBlockState(offset).isAir() && !this.copyOnWriteArrayList.contains(offset)) {
                    if (mc.player.getMainHandStack().isOf(Items.WATER_BUCKET)) {
                        mc.world.setBlockState(offset, Blocks.WATER.getDefaultState(), 3);
                        this.copyOnWriteArrayList.add(offset);
                        NotificationManager.send("Water placed", NotificationManager.Type.INFO, mc.player.getMainHandStack().copy(), 2000L);
                        if (this.autoBucket.getValue()
                            && !mc.player.getOffHandStack().isOf(Items.WATER_BUCKET)
                            && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
                            mc.interactionManager
                                .clickSlot(
                                    mc.player.playerScreenHandler.syncId,
                                    OFFHAND_SLOT,
                                    mc.player.getInventory().getSelectedSlot(),
                                    SlotActionType.SWAP,
                                    mc.player
                                );
                        }
                    }
                }
            }
        }
    }

    private void removePhantomWater() {
        if (mc.world != null) {
            for (BlockPos pos : this.copyOnWriteArrayList) {
                if (mc.world.getBlockState(pos).isOf(Blocks.WATER)) {
                    mc.world.setBlockState(pos, Blocks.AIR.getDefaultState());
                }
            }
        }

        this.copyOnWriteArrayList.clear();
    }

    private int climbBlockSlot() {
        if (mc.player == null) {
            return -1;
        } else {
            int i = -1;

            for (int j = 0; j < 9; j++) {
                ItemStack stack = mc.player.getInventory().getStack(j);
                if (stack.isOf(Items.COPPER_TRAPDOOR) || stack.isOf(Items.LIGHTNING_ROD)) {
                    return j;
                }

                if (i == -1 && stack.getItem() instanceof BlockItem) {
                    i = j;
                }
            }

            return i;
        }
    }

    public boolean hozColl() {
        return mc.player.horizontalCollision;
    }
}
