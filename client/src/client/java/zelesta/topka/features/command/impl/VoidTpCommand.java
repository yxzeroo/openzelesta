package zelesta.topka.features.command.impl;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityPose;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class VoidTpCommand extends Command implements IMinecraft {
    private static final double MAX_STEP = 9.5;
    private static final int INT_20 = 20;
    private static final double MAX_CLIP_HEIGHT = 190.0;
    private static final int PAUSE_TICKS = 3;
    private State state = State.IDLE;
    private boolean rolledBack;
    private boolean sendingOwnPacket;
    private Vec3d entityPos;
    private Vec3d targetPos;
    private double voidY;
    private int chargeTicks;
    private int pauseTicks;

    public VoidTpCommand() {
        super("voidtp", ".voidtp <x> <y> <z>", "Clips under the bedrock and travels to the target coordinates (requires /fly)");
        Client.eventHandler().subscribe(this);
    }

    @Override
    public void execute(String[] strings) {
        if (strings.length < 3) {
            ChatUtil.addChatMessage("§7Usage: §f.voidtp <x> <y> <z>");
        } else if (mc.player != null && mc.world != null) {
            double d;
            double d2;
            double d3;
            try {
                d = Double.parseDouble(strings[0]);
                d2 = Double.parseDouble(strings[1]);
                d3 = Double.parseDouble(strings[2]);
            } catch (NumberFormatException exception) {
                ChatUtil.addChatMessage("§cError: invalid coordinates");
                return;
            }

            this.startTeleport(d, d2, d3);
        } else {
            ChatUtil.addChatMessage("§cYou must be in a world");
        }
    }

    private void startTeleport(double x, double y, double z) {
        if (!mc.player.getAbilities().allowFlying) {
            ChatUtil.addChatMessage("§cYou need /fly for this teleport");
        } else {
            double voidY = mc.world.getBottomY() - mc.player.getDimensions(EntityPose.STANDING).height() - 0.05;
            if (!(mc.player.getY() - voidY > 190.0) && !(y - voidY > 190.0)) {
                if (!mc.player.getAbilities().flying) {
                    mc.player.getAbilities().flying = true;
                    mc.player.sendAbilitiesUpdate();
                }

                this.entityPos = mc.player.getEntityPos();
                this.targetPos = new Vec3d(x, y, z);
                this.voidY = voidY;
                this.rolledBack = false;
                this.chargeTicks = movePacketCount(this.entityPos.y - this.voidY) + 2;
                this.state = State.DESCEND;
            } else {
                ChatUtil.addChatMessage(
                    String.format(Locale.ROOT, "§cToo high: clipping under the bedrock works up to Y=%.0f", voidY + 190.0)
                );
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.rolledBack) {
            this.rolledBack = false;
            ChatUtil.addChatMessage("§cThe server rolled back the teleport");
        }

        if (this.state != State.IDLE) {
            if (mc.player == null || mc.world == null) {
                this.state = State.IDLE;
                this.pauseTicks = 0;
            } else if (this.pauseTicks > 0) {
                this.pauseTicks--;
                mc.player.setPosition(this.entityPos);
                mc.player.setVelocity(Vec3d.ZERO);
                mc.player.fallDistance = 0.0;
            } else {
                switch (this.state) {
                    case DESCEND:
                        this.jumpTo(new Vec3d(this.entityPos.x, this.voidY, this.entityPos.z), State.TRAVEL);
                        break;
                    case TRAVEL:
                        this.travelStep();
                        break;
                    case ASCEND:
                        this.ascend();
                }

                mc.player.setPosition(this.entityPos);
                mc.player.setVelocity(Vec3d.ZERO);
                mc.player.fallDistance = 0.0;
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (this.state != State.IDLE) {
            if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) {
                this.state = State.IDLE;
                this.pauseTicks = 0;
                this.rolledBack = true;
            } else {
                if (event.isSend()
                    && !this.sendingOwnPacket
                    && (event.getPacket() instanceof PlayerMoveC2SPacket || event.getPacket() instanceof ClientTickEndC2SPacket)) {
                    event.cancel();
                }
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.state = State.IDLE;
        this.rolledBack = false;
    }

    private void travelStep() {
        double d = this.targetPos.x - this.entityPos.x;
        double d2 = this.targetPos.z - this.entityPos.z;
        double d3 = Math.sqrt(d * d + d2 * d2);
        if (d3 < 0.001) {
            this.state = State.ASCEND;
            this.chargeTicks = -1;
            this.pauseTicks = 3;
        } else {
            double d4 = Math.min(9.5, d3) / d3;
            Vec3d entityPos = new Vec3d(this.entityPos.x + d * d4, this.voidY, this.entityPos.z + d2 * d4);
            if (mc.world.isChunkLoaded(ChunkSectionPos.getSectionCoord(entityPos.x), ChunkSectionPos.getSectionCoord(entityPos.z))) {
                this.sendPosition(entityPos);
                this.entityPos = entityPos;
            }
        }
    }

    private void ascend() {
        if (this.chargeTicks < 0) {
            Double y = this.findFreeY();
            if (y == null) {
                this.state = State.IDLE;
                ChatUtil.addChatMessage("§cNo free space above the target, specify a different Y");
                return;
            }

            this.targetPos = new Vec3d(this.targetPos.x, y, this.targetPos.z);
            this.chargeTicks = movePacketCount(y - this.voidY) + 2;
        }

        this.jumpTo(this.targetPos, State.IDLE);
        if (this.state == State.IDLE) {
            ChatUtil.addChatMessage(
                String.format(Locale.ROOT, "§aTeleported to X=%.2f, Y=%.2f, Z=%.2f", this.targetPos.x, this.targetPos.y, this.targetPos.z)
            );
        }
    }

    private void jumpTo(Vec3d entityPos, State state) {
        if (this.chargeTicks-- <= 0) {
            int i = movePacketCount(Math.abs(entityPos.y - this.entityPos.y));

            for (int j = 1; j < i; j++) {
                this.sendPosition(this.entityPos);
            }

            this.sendPosition(entityPos);
            this.entityPos = entityPos;
            this.state = state;
            if (state != State.IDLE) {
                this.pauseTicks = 3;
            }
        }
    }

    private Double findFreeY() {
        for (double y = this.targetPos.y; y <= this.voidY + 190.0; y = Math.floor(y) + 1.0) {
            Vec3d pos = new Vec3d(this.targetPos.x, y, this.targetPos.z);
            if (mc.world.isSpaceEmpty(mc.player, mc.player.getDimensions(EntityPose.STANDING).getBoxAt(pos))) {
                return y;
            }
        }

        return null;
    }

    private static int movePacketCount(double d) {
        return Math.max(1, (int)Math.ceil(d / 9.5));
    }

    private void sendPosition(Vec3d vec) {
        this.sendingOwnPacket = true;

        try {
            mc.player.networkHandler.sendPacket(new PositionAndOnGround(vec.x, vec.y, vec.z, false, false));
            mc.player.networkHandler.sendPacket(ClientTickEndC2SPacket.INSTANCE);
        } finally {
            this.sendingOwnPacket = false;
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum State {
        IDLE,
        DESCEND,
        TRAVEL,
        ASCEND;
    }
}
