package zelesta.topka.other.utils.roles;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.message.ChatVisibility;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ChatCommandSignedC2SPacket;
import net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.util.PlayerInput;

@Environment(EnvType.CLIENT)
public final class CommandBudget {
    private static final int COMMAND_COST = 20;
    private static final int MAX_SPENT = 120;
    private static final int MAX_TICKS_SINCE_SYNC = 40;
    private static final int SYNC_TIMEOUT_TICKS = 600;
    private static final int MAX_SYNC_GAP_TICKS = 400;
    private int spent;
    private long lastWorldTime = -1L;
    private int ticksSinceSync;

    public Status status(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player != null && client.world != null && client.getNetworkHandler() != null) {
            if (client.options.getChatVisibility().getValue() == ChatVisibility.HIDDEN) {
                return Status.CHAT_HIDDEN;
            } else if (this.spent + 20 <= MAX_SPENT && (this.lastWorldTime < 0L || this.ticksSinceSync <= MAX_TICKS_SINCE_SYNC)) {
                return isStandingStill(player) ? Status.READY : Status.MOVING;
            } else {
                return Status.BUSY;
            }
        } else {
            return Status.OFFLINE;
        }
    }

    public boolean send(MinecraftClient client, String text) {
        String command = text.strip();
        if (!command.isEmpty() && this.status(client) == Status.READY) {
            client.player.networkHandler.sendChatCommand(command);
            return true;
        } else {
            return false;
        }
    }

    public void packetSent(Packet<?> packet) {
        if (packet instanceof ChatMessageC2SPacket || packet instanceof CommandExecutionC2SPacket || packet instanceof ChatCommandSignedC2SPacket
            )
         {
            this.spent += 20;
        }
    }

    public void packetReceived(Packet<?> packet) {
        if (packet instanceof WorldTimeUpdateS2CPacket worldTimeUpdateS2CPacket) {
            long time = worldTimeUpdateS2CPacket.time();
            if (this.lastWorldTime >= 0L) {
                long l = time - this.lastWorldTime;
                int i = l > 0L && l <= 400L ? (int)l : this.ticksSinceSync;
                this.spent = Math.max(0, this.spent - i);
            }

            this.lastWorldTime = time;
            this.ticksSinceSync = 0;
        }
    }

    public void tick() {
        if (this.lastWorldTime < 0L) {
            this.spent = Math.max(0, this.spent - 1);
        } else if (++this.ticksSinceSync > SYNC_TIMEOUT_TICKS) {
            this.lastWorldTime = -1L;
        }
    }

    public void reset() {
        this.spent = 0;
        this.lastWorldTime = -1L;
        this.ticksSinceSync = 0;
    }

    private static boolean isStandingStill(ClientPlayerEntity player) {
        PlayerInput playerInput = player.input.playerInput;
        boolean flag = playerInput.forward() || playerInput.backward() || playerInput.left() || playerInput.right() || playerInput.jump();
        return !flag && player.getVelocity().horizontalLengthSquared() < 1.0E-4;
    }

    @Environment(EnvType.CLIENT)
    public static enum Status {
        READY,
        OFFLINE,
        MOVING,
        CHAT_HIDDEN,
        BUSY;
    }
}
