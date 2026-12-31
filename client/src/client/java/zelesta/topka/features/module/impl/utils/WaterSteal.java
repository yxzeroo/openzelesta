package zelesta.topka.features.module.impl.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.LookAndOnGround;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Water Steal",
    category = Category.OTHER,
    desc = "Collects nearby water"
)
@Environment(EnvType.CLIENT)
public class WaterSteal extends Module {
    private final SliderSetting range = new SliderSetting(this, "Range", 5.0F, 1.0F, 6.0F, 0.5F);
    private final SliderSetting delay = new SliderSetting(this, "Delay", 200.0F, 50.0F, 1000.0F, 25.0F);
    private final BooleanSetting retrieve = new BooleanSetting(this, "Retrieve", true);
    private final SliderSetting retrieveDelay = new SliderSetting(this, "Retrieve delay", 400.0F, 100.0F, 2000.0F, 50.0F)
        .setVisible(this.retrieve::getValue);
    private boolean awaitingRetrieve;
    private long placedMillis;
    private long lastPlaceMillis;
    private BlockPos placedWaterPos;
    private int previousSlot = -1;
    private long restoreSlotMillis = 0L;

    public static WaterSteal get() {
        return Instance.get(WaterSteal.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (this.previousSlot != -1 && mc.player != null && mc.player.networkHandler != null) {
            mc.player.getInventory().setSelectedSlot(this.previousSlot);
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.previousSlot));
        }

        this.resetState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.resetState();
    }

    private void resetState() {
        this.awaitingRetrieve = false;
        this.placedWaterPos = null;
        this.previousSlot = -1;
        this.placedMillis = 0L;
        this.lastPlaceMillis = 0L;
        this.restoreSlotMillis = 0L;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null && mc.interactionManager != null && mc.player.networkHandler != null) {
            long currentTimeMillis = System.currentTimeMillis();
            if (this.previousSlot == -1) {
                if (this.awaitingRetrieve && this.retrieve.getValue() && this.placedWaterPos != null) {
                    if (currentTimeMillis - this.placedMillis >= this.retrieveDelay.getValue().longValue()) {
                        this.awaitingRetrieve = false;
                        this.placeWater(this.placedWaterPos);
                        this.placedWaterPos = null;
                    }
                } else if (currentTimeMillis - this.lastPlaceMillis >= this.delay.getValue().longValue()) {
                    int itemInHotBar = InvUtil.getItemInHotBar(Items.BUCKET);
                    if (itemInHotBar != -1) {
                        BlockPos blockPos = mc.player.getBlockPos();
                        int i = (int)Math.ceil(this.range.getValue().floatValue());
                        double d = (double)this.range.getValue().floatValue() * this.range.getValue().floatValue();
                        Vec3d eyePos = mc.player.getEyePos();

                        for (BlockPos vec : BlockPos.iterate(blockPos.add(-i, -i, -i), blockPos.add(i, i, i))) {
                            if (!(eyePos.squaredDistanceTo(Vec3d.ofCenter(vec)) > d)) {
                                FluidState fluidState = mc.world.getFluidState(vec);
                                if (fluidState.isStill() && fluidState.isIn(FluidTags.WATER) && this.retrieveWater(vec, itemInHotBar)) {
                                    this.lastPlaceMillis = currentTimeMillis;
                                    if (this.retrieve.getValue()) {
                                        this.awaitingRetrieve = true;
                                        this.placedMillis = currentTimeMillis;
                                        this.placedWaterPos = vec.toImmutable();
                                    }

                                    return;
                                }
                            }
                        }
                    }
                }
            } else {
                if (currentTimeMillis >= this.restoreSlotMillis
                    || mc.player.getMainHandStack().isOf(Items.WATER_BUCKET)
                    || this.awaitingRetrieve && mc.player.getMainHandStack().isOf(Items.BUCKET)) {
                    mc.player.getInventory().setSelectedSlot(this.previousSlot);
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(this.previousSlot));
                    this.previousSlot = -1;
                }
            }
        }
    }

    private boolean retrieveWater(BlockPos vec, int slot) {
        if (mc.player.networkHandler == null) {
            return false;
        } else {
            Vec3d eyePos = mc.player.getEyePos();
            Vec3d ofCenter = Vec3d.ofCenter(vec);
            Vec3d vec3 = ofCenter.subtract(eyePos);
            float yaw = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(vec3.z, vec3.x)) - 90.0);
            float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec3.y, Math.hypot(vec3.x, vec3.z))), -89.5, 89.5);
            float yaw2 = mc.player.getYaw();
            float pitch2 = mc.player.getPitch();
            mc.player.networkHandler.sendPacket(new LookAndOnGround(yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision));
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            if (selectedSlot != slot) {
                this.previousSlot = selectedSlot;
                this.restoreSlotMillis = System.currentTimeMillis() + 100L;
                mc.player.getInventory().setSelectedSlot(slot);
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
            }

            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
            mc.player.setYaw(yaw2);
            mc.player.setPitch(pitch2);
            mc.player.networkHandler.sendPacket(new LookAndOnGround(yaw2, pitch2, mc.player.isOnGround(), mc.player.horizontalCollision));
            return true;
        }
    }

    private void placeWater(BlockPos vec) {
        if (mc.player.networkHandler != null) {
            int itemInHotBar = InvUtil.getItemInHotBar(Items.WATER_BUCKET);
            if (itemInHotBar != -1) {
                Vec3d eyePos = mc.player.getEyePos();
                Vec3d pos = Vec3d.ofCenter(vec);
                Vec3d vec2 = pos.subtract(eyePos);
                float yaw = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(vec2.z, vec2.x)) - 90.0);
                float pitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(vec2.y, Math.hypot(vec2.x, vec2.z))), -89.5, 89.5);
                float yaw2 = mc.player.getYaw();
                float pitch2 = mc.player.getPitch();
                mc.player.networkHandler.sendPacket(new LookAndOnGround(yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision));
                int selectedSlot = mc.player.getInventory().getSelectedSlot();
                if (selectedSlot != itemInHotBar) {
                    this.previousSlot = selectedSlot;
                    this.restoreSlotMillis = System.currentTimeMillis() + 100L;
                    mc.player.getInventory().setSelectedSlot(itemInHotBar);
                    mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(itemInHotBar));
                }

                mc.player.setYaw(yaw);
                mc.player.setPitch(pitch);
                BlockHitResult hitResult = new BlockHitResult(pos, Direction.UP, vec, false);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hitResult);
                mc.player.swingHand(Hand.MAIN_HAND);
                mc.player.setYaw(yaw2);
                mc.player.setPitch(pitch2);
                mc.player.networkHandler.sendPacket(new LookAndOnGround(yaw2, pitch2, mc.player.isOnGround(), mc.player.horizontalCollision));
            }
        }
    }
}
