package zelesta.topka.features.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import zelesta.engine.PreLaunch;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.InteractionRotation;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "PearlFeint",
    desc = "Double pearl feint",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public final class PearlFeint extends Module {
    private static volatile boolean nativeModuleGate = false;

    static {
        PreLaunch.confirmNativeTrust(PearlFeint.class);
    }

    private static final int SPAWN_WAIT_TICKS = 20;
    private static final double MAX_HORIZONTAL_SPEED = 1.5;
    private int spawnDeadlineTick;
    private EnderPearlEntity enderPearlEntity;
    private boolean throwingPearl;
    private int tickCounter;

    public static PearlFeint get() {
        return Instance.get(PearlFeint.class);
    }

    public void observeItemUse(Hand hand) {
        ClientPlayerEntity player = mc.player;
        if (!this.throwingPearl && player != null && mc.world != null && !player.isSpectator() && this.isReadyPearl(player.getStackInHand(hand))) {
            this.spawnDeadlineTick = this.tickCounter + 20 + this.getLatencyTicks();
        }
    }

    public void observeSpawn(EnderPearlEntity enderPearlEntity) {
        if (this.spawnDeadlineTick > this.tickCounter && mc.player != null && enderPearlEntity.getOwner() == mc.player) {
            this.enderPearlEntity = enderPearlEntity;
            this.spawnDeadlineTick = 0;
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!nativeModuleGate) {
            return;
        }

        this.tickCounter++;
        if (mc.world != null && mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()) {
            EnderPearlEntity enderPearlEntity = this.enderPearlEntity;
            if (enderPearlEntity != null) {
                if (!enderPearlEntity.isAlive() || enderPearlEntity.getOwner() != mc.player) {
                    this.enderPearlEntity = null;
                } else if (this.spawnDeadlineTick <= this.tickCounter && mc.currentScreen == null && !mc.player.isUsingItem() && mc.interactionManager != null) {
                    int pearlFlightTicks = this.getPearlFlightTicks(enderPearlEntity, enderPearlEntity.getEntityPos(), enderPearlEntity.getVelocity());
                    int latencyTicks = this.getLatencyTicks();
                    if (pearlFlightTicks >= Math.max(1, latencyTicks)) {
                        Vec3d movement = mc.player.getMovement();
                        double horizontalLengthSquared = movement.horizontalLengthSquared();
                        if (!(horizontalLengthSquared >= 2.25)) {
                            double d = Math.sqrt(2.25 - horizontalLengthSquared);
                            Vec3d vec = new Vec3d(-movement.x, -d, -movement.z);
                            Vec3d vec2 = new Vec3d(0.0, -d + (mc.player.isOnGround() ? 0.0 : movement.y), 0.0);
                            int pearlFlightTicks2 = this.getPearlFlightTicks(null, mc.player.getEyePos().add(0.0, -0.1, 0.0), vec2);
                            if (pearlFlightTicks2 != 0 && pearlFlightTicks <= latencyTicks + Math.max(1, pearlFlightTicks2 - 1)) {
                                this.throwSecondPearl(horizontalLengthSquared == 0.0 ? new Rotation(mc.player.getYaw(), 90.0F) : Rotation.between(Vec3d.ZERO, vec));
                            }
                        }
                    }
                }
            }
        } else {
            this.reset();
        }
    }

    private int getPearlFlightTicks(EnderPearlEntity enderPearlEntity, Vec3d vec, Vec3d vec2) {
        Object object = enderPearlEntity == null ? mc.player : enderPearlEntity;
        boolean flag2 = enderPearlEntity != null && enderPearlEntity.hasNoGravity();
        Box box;
        int i;
        Box box2;
        Vec3d pos;
        Vec3d vec3;
        if (enderPearlEntity != null) {
            Box offset = enderPearlEntity.getBoundingBox().offset(vec.negate());
            box = offset;
            i = 1;
            box2 = offset;
            pos = vec;
            vec3 = vec2;
        } else {
            box = null;
            i = 1;
            box2 = null;
            pos = vec;
            vec3 = vec2;
        }

        while (i <= 20) {
            BlockPos ofFloored = BlockPos.ofFloored(pos);
            if (mc.world.getBlockState(ofFloored).isOf(Blocks.BUBBLE_COLUMN)) {
                return 0;
            }

            FluidState fluidState = mc.world.getFluidState(ofFloored);
            boolean isTouchingWater;
            if (i == 1 && enderPearlEntity != null) {
                isTouchingWater = enderPearlEntity.isTouchingWater();
            } else if (fluidState.isIn(FluidTags.WATER)) {
                double y = pos.y;
                int getY = ofFloored.getY();
                isTouchingWater = y < fluidState.getHeight(mc.world, ofFloored) + getY;
            } else {
                isTouchingWater = false;
            }

            Vec3d vec4 = vec3.add(0.0, flag2 ? 0.0 : -0.03, 0.0);
            Vec3d vec5 = vec4.multiply(isTouchingWater ? 0.8F : 0.99F);
            Vec3d pos3 = pos.add(vec5);
            BlockPos pos4 = BlockPos.ofFloored(pos3);
            if (!mc.world.isChunkLoaded(pos4.getX() >> 4, pos4.getZ() >> 4)) {
                return 0;
            }

            if (mc.world.raycast(new RaycastContext(pos, pos3, ShapeType.COLLIDER, FluidHandling.NONE, (Entity)object)).getType() != Type.MISS) {
                return i;
            }

            int i3 = i + 1;
            if (enderPearlEntity != null) {
                if (ProjectileUtil.getEntityCollision(mc.world, enderPearlEntity, pos, pos3, box2.offset(pos).stretch(vec5).expand(1.0), entity -> entity != mc.player
                    && entity.canBeHitByProjectile()) != null
                ) {
                    return i;
                }

                i = i3;
                box2 = box;
                pos = pos3;
                vec3 = vec5;
                continue;
            }

            i = i3;
            pos = pos3;
            vec3 = vec5;
        }

        return 0;
    }

    private int getLatencyTicks() {
        ClientPlayNetworkHandler networkHandler = mc.getNetworkHandler();
        if (networkHandler == null) {
            return 0;
        }

        PlayerListEntry playerListEntry = networkHandler.getPlayerListEntry(mc.player.getUuid());
        if (playerListEntry == null) {
            return 0;
        }

        int latency = playerListEntry.getLatency();
        int i = 50;
        int i2 = latency + 49;
        int i3 = i2 / i;
        if (i == -1 && i2 == Integer.MIN_VALUE) {
            i3 = i2;
        }

        return Math.clamp((long)i3, 0, 20);
    }

    private void throwSecondPearl(Rotation rotation) {
        Hand hand;
        if (this.isReadyPearl(mc.player.getMainHandStack())) {
            hand = Hand.MAIN_HAND;
        } else {
            if (!this.isReadyPearl(mc.player.getOffHandStack())) {
                PlayerInventory inventory = mc.player.getInventory();

                for (int i = 0; i < 36; i++) {
                    if (this.isReadyPearl(inventory.getStack(i))) {
                        int selectedSlot = inventory.getSelectedSlot();
                        if (i >= 9) {
                            if (mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
                                int syncId = mc.player.playerScreenHandler.syncId;
                                mc.interactionManager.clickSlot(syncId, i, selectedSlot, SlotActionType.SWAP, mc.player);
                                try {
                                    if (this.isReadyPearl(mc.player.getMainHandStack())) {
                                        this.throwPearl(Hand.MAIN_HAND, rotation);
                                    }

                                    return;
                                } finally {
                                    mc.interactionManager.clickSlot(syncId, i, selectedSlot, SlotActionType.SWAP, mc.player);
                                }
                            }
                        } else {
                            inventory.setSelectedSlot(i);
                            try {
                                this.throwPearl(Hand.MAIN_HAND, rotation);
                            } finally {
                                inventory.setSelectedSlot(selectedSlot);
                                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selectedSlot));
                            }
                        }

                        return;
                    }
                }

                return;
            }

            hand = Hand.OFF_HAND;
        }

        this.throwPearl(hand, rotation);
    }

    private boolean isReadyPearl(ItemStack stack) {
        return stack.isOf(Items.ENDER_PEARL) && !mc.player.getItemCooldownManager().isCoolingDown(stack);
    }

    private void throwPearl(Hand hand, Rotation rotation) {
        this.enderPearlEntity = null;
        this.throwingPearl = true;
        boolean flag2 = false;
        try {
            flag2 = true;
            InteractionRotation interactionRotation = (InteractionRotation)mc.interactionManager;
            ClientPlayerEntity player = mc.player;
            interactionRotation.zelesta$interactItemWithRotation(player, hand, rotation);
            flag2 = false;
        } finally {
            if (flag2) {
                this.throwingPearl = false;
            }
        }

        this.throwingPearl = false;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @Override
    protected void onDisable() {
        this.reset();
    }

    private void reset() {
        this.enderPearlEntity = null;
        this.spawnDeadlineTick = 0;
    }

}
