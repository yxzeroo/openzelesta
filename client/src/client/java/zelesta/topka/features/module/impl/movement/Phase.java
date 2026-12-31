package zelesta.topka.features.module.impl.movement;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.Full;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.inject.PlayerListEntryAccessor;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.MotionEvent;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.manager.rotation.Rotation;
import zelesta.topka.other.manager.rotation.RotationComponent;
import zelesta.topka.other.utils.math.InvUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Phase",
    desc = "Phase through blocks",
    category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Phase extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Clip", "Sand", "Pearl", "Force mine", "Spectator", "TP", "Packet");
    public final SliderSetting pitch = new SliderSetting(this, "Pitch", 80.0F, 70.0F, 90.0F, 1.0F).setVisible(() -> this.mode.is("Pearl"));
    public final SliderSetting distance = new SliderSetting(this, "Distance", 0.2F, 0.05F, 0.5F, 0.01F)
        .setVisible(() -> !this.mode.is("Pearl") && !this.mode.is("TP"));
    public final BooleanSetting swing = new BooleanSetting(this, "Swing", true).setVisible(() -> this.mode.is("Pearl"));
    public final SliderSetting depth = new SliderSetting(this, "Depth", 5.0F, 1.0F, 50.0F, 0.5F).setVisible(() -> this.mode.is("TP"));
    public final SliderSetting step = new SliderSetting(this, "Step", 0.3F, 0.1F, 2.0F, 0.05F).setVisible(() -> this.mode.is("TP"));
    public final SliderSetting delay = new SliderSetting(this, "Delay (ticks)", 1.0F, 0.0F, 10.0F, 1.0F)
        .setVisible(() -> this.mode.is("TP"));
    public final BooleanSetting autoDisable = new BooleanSetting(this, "Auto disable", true).setVisible(() -> this.mode.is("TP"));
    private static final long SPECTATOR_DURATION_MILLIS = 150L;
    // Surely meant to be 0.01: these are the lower 32 bits of that number. The shipped class has it like this, so the
    // offset has no effect.
    private static final double DESYNC_OFFSET_Y = 5.941588215E-315;
    private GameMode gameMode;
    private Vec3d entityPos = Vec3d.ZERO;
    private long spectatorStartMillis;
    private boolean spectating;
    private Vec3d entityPos2 = Vec3d.ZERO;
    private double targetY;
    private double currentY;
    private boolean descending;
    private int delayTicks;
    private final List<Packet<?>> heldMovePackets = new ArrayList<>();
    private boolean insidePacketsSent;
    private boolean clearedBlocks;

    public static Phase get() {
        return Instance.get(Phase.class);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Packet")) {
                this.heldMovePackets.clear();
                this.insidePacketsSent = false;
                this.clearedBlocks = false;
            }

            if (this.mode.is("Pearl")) {
                this.pearlPhase();
            }

            if (this.mode.is("Spectator")) {
                PlayerListEntry playerListEntry = mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid());
                if (playerListEntry == null) {
                    this.setEnabled(false);
                    return;
                }

                this.gameMode = playerListEntry.getGameMode();
                if (this.gameMode == GameMode.SPECTATOR) {
                    this.setEnabled(false);
                    return;
                }

                ((PlayerListEntryAccessor)playerListEntry).setGameModeRaw(GameMode.SPECTATOR);
                this.entityPos = mc.player.getEntityPos();
                this.spectatorStartMillis = System.currentTimeMillis();
                this.spectating = true;
            }

            if (this.mode.is("TP")) {
                this.entityPos2 = mc.player.getEntityPos();
                this.currentY = this.entityPos2.y;
                this.targetY = this.entityPos2.y - this.depth.getValue().floatValue();
                this.descending = true;
                this.delayTicks = 0;
            }
        } else {
            this.setEnabled(false);
        }
    }

    private void pearlPhase() {
        int slot = -1;

        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.ENDER_PEARL)) {
                slot = i;
                break;
            }
        }

        if (slot != -1 && !mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack())) {
            Vec3d vec = new Vec3d(Math.floor(mc.player.getX()) + 0.5, 0.0, Math.floor(mc.player.getZ()) + 0.5);
            double d = vec.x - mc.player.getX();
            double d2 = vec.z - mc.player.getZ();
            float degrees = (float)Math.toDegrees(Math.atan2(d2, d)) - 90.0F + 180.0F;
            float pitch = this.pitch.getValue();
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            boolean flag5 = selectedSlot != slot;
            if (flag5) {
                mc.player.getInventory().setSelectedSlot(slot);
                mc.interactionManager.syncSelectedSlot();
            }

            RotationComponent.update(new Rotation(MathHelper.wrapDegrees(degrees), pitch), 180.0F, 180.0F, 0, 12);
            InvUtil.sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, degrees, pitch));
            if (this.swing.getValue()) {
                mc.player.swingHand(Hand.MAIN_HAND);
            }

            if (flag5) {
                mc.player.getInventory().setSelectedSlot(selectedSlot);
                mc.interactionManager.syncSelectedSlot();
            }

            this.setEnabled(false);
        } else {
            this.setEnabled(false);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            if (this.mode.is("Sand")) {
                mc.player.noClip = true;
                mc.player.fallDistance = 0.0;
                double y = mc.player.getVelocity().y;
                if (mc.options.jumpKey.isPressed()) {
                    y = 0.3;
                } else if (mc.options.sneakKey.isPressed()) {
                    y = -0.3;
                } else {
                    y = 0.0;
                }

                mc.player.setVelocity(mc.player.getVelocity().x, y, mc.player.getVelocity().z);
            } else if (this.mode.is("Force mine")) {
                this.tickForceMine();
            } else if (this.mode.is("Packet")) {
                this.tickPacket();
            } else if (this.mode.is("TP") && this.descending) {
                this.tickTeleport();
            } else {
                if (this.mode.is("Clip") && mc.player.isOnGround() && !mc.player.hasVehicle()) {
                    Vec3d centerPos = mc.player.getBlockPos().toCenterPos();
                    boolean flag5 = centerPos.x - mc.player.getX() > 0.0;
                    boolean flag6 = centerPos.z - mc.player.getZ() > 0.0;
                    double x = centerPos.x + this.distance.getValue() * (flag5 ? -1 : 1);
                    double z = centerPos.z + this.distance.getValue() * (flag6 ? -1 : 1);
                    mc.player.setPosition(x, mc.player.getY(), z);
                    this.setEnabled(false);
                }
            }
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (this.spectating && mc.player != null) {
            mc.player.noClip = true;
            mc.player.setVelocity(mc.player.getVelocity().x, 0.0, mc.player.getVelocity().z);
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null) {
            if (this.spectating) {
                if (event.isSend() && event.getPacket() instanceof PlayerMoveC2SPacket) {
                    event.cancel();
                }

                if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                    event.cancel();
                }
            } else {
                if (this.mode.is("Packet") && event.isSend() && event.getPacket() instanceof PlayerMoveC2SPacket playerMoveC2SPacket) {
                    this.heldMovePackets.add(playerMoveC2SPacket);
                    event.cancel();
                }
            }
        }
    }

    private void tickPacket() {
        mc.player.setVelocity(mc.player.getVelocity().x, 0.0, mc.player.getVelocity().z);
        Box expand = mc.player.getBoundingBox().expand(0.001);
        long l = 0L;
        long l2 = 0L;

        for (BlockPos pos : BlockPos.iterate(
            MathHelper.floor(expand.minX),
            MathHelper.floor(expand.minY),
            MathHelper.floor(expand.minZ),
            MathHelper.floor(expand.maxX),
            MathHelper.floor(expand.maxY),
            MathHelper.floor(expand.maxZ)
        )) {
            l++;
            BlockState blockState = mc.world.getBlockState(pos);
            if (blockState.isSolidBlock(mc.world, pos)) {
                l2++;
            }
        }

        boolean flag5 = l2 == 0L;
        boolean flag6 = l2 > 0L && l2 < l;
        if (!this.insidePacketsSent && flag6) {
            mc.player
                .networkHandler
                .sendPacket(
                    new Full(
                        mc.player.getX(),
                        mc.player.getY(),
                        mc.player.getZ(),
                        mc.player.getYaw(),
                        mc.player.getPitch(),
                        mc.player.isOnGround(),
                        mc.player.horizontalCollision
                    )
                );
            mc.player
                .networkHandler
                .sendPacket(
                    new Full(
                        mc.player.getX(),
                        mc.player.getY(),
                        mc.player.getZ(),
                        mc.player.getYaw(),
                        mc.player.getPitch(),
                        mc.player.isOnGround(),
                        mc.player.horizontalCollision
                    )
                );
            this.insidePacketsSent = true;
        } else {
            if (this.insidePacketsSent && flag5) {
                this.clearedBlocks = true;
                this.setEnabled(false);
            }
        }
    }

    @EventHandler
    public void onSpectatorTick(EventTick event) {
        if (this.spectating && mc.player != null) {
            if (System.currentTimeMillis() - this.spectatorStartMillis >= SPECTATOR_DURATION_MILLIS) {
                this.setEnabled(false);
            }
        }
    }

    private void tickForceMine() {
        if (mc.player.horizontalCollision || !mc.world.getBlockState(mc.player.getBlockPos()).isReplaceable()) {
            BlockPos blockPos = mc.player.getBlockPos();

            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    for (int k = -1; k <= 1; k++) {
                        BlockPos pos = blockPos.add(i, j, k);
                        if (mc.player.getBoundingBox().intersects(new Box(pos)) && !mc.world.getBlockState(pos).isReplaceable()) {
                            mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, pos, Direction.UP));
                        }
                    }
                }
            }
        }
    }

    private void tickTeleport() {
        if (this.delay.getValue() > 0.0F) {
            this.delayTicks++;
            if (this.delayTicks < this.delay.getValue()) {
                return;
            }

            this.delayTicks = 0;
        }

        if (this.currentY <= this.targetY) {
            this.descending = false;
            if (this.autoDisable.getValue()) {
                this.setEnabled(false);
            }
        } else {
            double y = Math.max(this.targetY, this.currentY - this.step.getValue().floatValue());
            mc.player.setPosition(this.entityPos2.x, y, this.entityPos2.z);
            mc.player
                .networkHandler
                .sendPacket(new PositionAndOnGround(this.entityPos2.x, y, this.entityPos2.z, false, mc.player.horizontalCollision));
            this.currentY = y;
        }
    }

    @Override
    public void onDisable() {
        if (mc.player != null) {
            mc.player.noClip = false;
            if (this.descending) {
                this.descending = false;
                mc.player
                    .networkHandler
                    .sendPacket(
                        new PositionAndOnGround(this.entityPos2.x, this.currentY, this.entityPos2.z, false, mc.player.horizontalCollision)
                    );
            }

            if (this.spectating) {
                this.spectating = false;
                if (mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid()) instanceof PlayerListEntryAccessor playerListEntryAccessor) {
                    playerListEntryAccessor.setGameModeRaw(this.gameMode);
                }

                mc.player.setVelocity(Vec3d.ZERO);
                mc.player.setPosition(this.entityPos.x, this.entityPos.y, this.entityPos.z);

                for (int i = 0; i < 4; i++) {
                    mc.player
                        .networkHandler
                        .sendPacket(
                            new PositionAndOnGround(
                                mc.player.getX(),
                                mc.player.getY() + DESYNC_OFFSET_Y,
                                mc.player.getZ(),
                                mc.player.isOnGround(),
                                mc.player.horizontalCollision
                            )
                        );
                }
            }

            if (this.mode.is("Packet")) {
                if (this.insidePacketsSent && !this.clearedBlocks) {
                    mc.player
                        .networkHandler
                        .sendPacket(
                            new Full(
                                mc.player.getX() - 5000.0,
                                mc.player.getY(),
                                mc.player.getZ() - 5000.0,
                                mc.player.getYaw(),
                                mc.player.getPitch(),
                                false,
                                false
                            )
                        );
                    mc.player
                        .networkHandler
                        .sendPacket(
                            new Full(
                                mc.player.getX(),
                                mc.player.getY(),
                                mc.player.getZ(),
                                mc.player.getYaw(),
                                mc.player.getPitch(),
                                mc.player.isOnGround(),
                                false
                            )
                        );
                }

                for (Packet packet : this.heldMovePackets) {
                    mc.player.networkHandler.sendPacket(packet);
                }

                this.heldMovePackets.clear();
            }
        }

        this.insidePacketsSent = false;
        this.clearedBlocks = false;
        this.delayTicks = 0;
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.descending = false;
        this.delayTicks = 0;
    }
}
