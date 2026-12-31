package zelesta.topka.features.module.impl.player.basefinder;

import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;
import zelesta.topka.other.utils.roles.CommandBudget;

@Environment(EnvType.CLIENT)
public final class BaseRtp {
    private static final int REPLY_TIMEOUT_TICKS = 280;
    private static final int MAX_UNANSWERED = 8;
    private static final int RETRY_DELAY_TICKS = 70;
    private static final int MAX_REFUSALS = 85;
    private static final double TELEPORT_DISTANCE = 60.0;
    public static final Pattern NOT_NOW = Pattern.compile(
        "^\\W*(you (cannot|can't|can not) (do this|teleport|use|/?rtp)|you (need|have) to wait|you must wait|please wait|you moved|you are (still )?(in combat|on cooldown)|(your )?teleport(ation)? (has been |was |is )?cancell?ed|cancell?ed)"
    );
    private State state = State.IDLE;
    private String why = "";
    private int ticks;
    private int sentTick;
    private int dueTick;
    private int unanswered;
    private int refusals;
    private boolean refused;
    private String sentCommand = "";
    @Nullable
    private Vec3d lastPos;
    @Nullable
    private World world;
    public int jumps;

    public State state() {
        return this.state;
    }

    public String why() {
        return this.why;
    }

    public boolean working() {
        return this.state == State.DUE || this.state == State.WAITING;
    }

    public boolean due() {
        return this.state == State.DUE && this.ticks >= this.dueTick;
    }

    public boolean refused() {
        return this.refused;
    }

    public void notYet() {
        if (this.due()) {
            this.dueTick = this.ticks + 1;
        }
    }

    public void begin() {
        this.state = State.DUE;
        this.why = "";
        this.unanswered = this.refusals = 0;
        this.refused = false;
        this.dueTick = this.ticks;
    }

    public void stop() {
        this.state = State.IDLE;
    }

    public boolean tick(MinecraftClient client, ClientPlayerEntity player) {
        this.ticks++;
        Vec3d entityPos = player.getEntityPos();
        boolean flag = this.lastPos != null && (client.world != this.world || entityPos.squaredDistanceTo(this.lastPos) > 3600.0);
        this.lastPos = entityPos;
        this.world = client.world;
        if (flag && this.working()) {
            this.state = State.LANDED;
            this.jumps++;
        } else if (this.state == State.WAITING && this.ticks - this.sentTick > REPLY_TIMEOUT_TICKS) {
            if (++this.unanswered >= MAX_UNANSWERED) {
                this.state = State.FAILED;
                this.why = "/rtp is not answering";
            } else {
                this.state = State.DUE;
            }
        }

        return flag;
    }

    public void send(MinecraftClient client, CommandBudget commandBudget, String text2, String text3) {
        if (this.state == State.DUE && this.ticks >= this.dueTick && client.currentScreen == null && client.player != null) {
            if (commandBudget.status(client) == CommandBudget.Status.CHAT_HIDDEN) {
                this.state = State.FAILED;
                this.why = "your chat is hidden";
            } else {
                String sentCommand = text2.strip();
                if (sentCommand.startsWith("/")) {
                    sentCommand = sentCommand.substring(1);
                }

                if (sentCommand.isEmpty()) {
                    this.state = State.FAILED;
                    this.why = "no command to go somewhere new";
                } else {
                    if (!text3.isBlank()) {
                        sentCommand = sentCommand + " " + text3.strip();
                    }

                    if (commandBudget.send(client, sentCommand)) {
                        this.sentCommand = sentCommand;
                        this.state = State.WAITING;
                        this.sentTick = this.ticks;
                    }
                }
            }
        }
    }

    public void heard(String text2) {
        if (this.state == State.WAITING) {
            if (!text2.startsWith("unknown command") && !text2.startsWith("unknown or incomplete command")) {
                if (NOT_NOW.matcher(text2).find()) {
                    this.refused = true;
                    if (++this.refusals >= MAX_REFUSALS) {
                        this.state = State.FAILED;
                        this.why = "the server does not let you /rtp";
                        return;
                    }

                    this.state = State.DUE;
                    this.dueTick = this.ticks + RETRY_DELAY_TICKS;
                }
            } else {
                this.state = State.FAILED;
                this.why = "this server has no /" + this.sentCommand.split(" ")[0];
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum State {
        IDLE,
        DUE,
        WAITING,
        LANDED,
        FAILED;
    }
}
