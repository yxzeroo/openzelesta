package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public record NeuroFrame(
    int tick,
    int targetId,
    double playerX,
    double playerY,
    double playerZ,
    float eyeHeight,
    float yaw,
    float pitch,
    float velocityX,
    float velocityY,
    float velocityZ,
    float fallDistance,
    float cooldown,
    int hurt,
    int flags,
    double targetX,
    double targetY,
    double targetZ,
    float targetWidth,
    float targetHeight,
    int targetHurt,
    float targetYaw
) {
    public static final int ON_GROUND = 1;
    public static final int SPRINTING = 2;
    public static final int FORWARD = 4;
    public static final int BACK = 8;
    public static final int LEFT = 16;
    public static final int RIGHT = 32;
    public static final int JUMP = 64;
    public static final int SNEAK = 128;
    public static final int ATTACKED = 256;
    public static final int TARGET_ON_GROUND = 512;
    public static final int TARGET_BLOCKING = 1024;
    public static final int HOLDING_MACE = 2048;
    public static final int HOLDING_AXE = 4096;
    public static final int TARGET_SNEAKING = 8192;
    public static final int USING_ITEM = 16384;
    public static final int TARGET_GLIDING = 32768;
    public static final int TARGET_YAW_KNOWN = 65536;

    public boolean has(int i) {
        return (this.flags & i) != 0;
    }

    public NeuroFrame withRotation(float yaw, float pitch) {
        return new NeuroFrame(
            this.tick,
            this.targetId,
            this.playerX,
            this.playerY,
            this.playerZ,
            this.eyeHeight,
            yaw,
            pitch,
            this.velocityX,
            this.velocityY,
            this.velocityZ,
            this.fallDistance,
            this.cooldown,
            this.hurt,
            this.flags,
            this.targetX,
            this.targetY,
            this.targetZ,
            this.targetWidth,
            this.targetHeight,
            this.targetHurt,
            this.targetYaw
        );
    }

    public NeuroFrame mirrored() {
        int flags2 = this.flags & -49 | (this.has(16) ? 32 : 0) | (this.has(32) ? 16 : 0);
        return new NeuroFrame(
            this.tick,
            this.targetId,
            -this.playerX,
            this.playerY,
            this.playerZ,
            this.eyeHeight,
            -this.yaw,
            this.pitch,
            -this.velocityX,
            this.velocityY,
            this.velocityZ,
            this.fallDistance,
            this.cooldown,
            this.hurt,
            flags2,
            -this.targetX,
            this.targetY,
            this.targetZ,
            this.targetWidth,
            this.targetHeight,
            this.targetHurt,
            -this.targetYaw
        );
    }

    void write(DataOutputStream dataOutputStream) throws IOException {
        dataOutputStream.writeInt(this.tick);
        dataOutputStream.writeInt(this.targetId);
        dataOutputStream.writeDouble(this.playerX);
        dataOutputStream.writeDouble(this.playerY);
        dataOutputStream.writeDouble(this.playerZ);
        dataOutputStream.writeFloat(this.eyeHeight);
        dataOutputStream.writeFloat(this.yaw);
        dataOutputStream.writeFloat(this.pitch);
        dataOutputStream.writeFloat(this.velocityX);
        dataOutputStream.writeFloat(this.velocityY);
        dataOutputStream.writeFloat(this.velocityZ);
        dataOutputStream.writeFloat(this.fallDistance);
        dataOutputStream.writeFloat(this.cooldown);
        dataOutputStream.writeInt(this.hurt);
        dataOutputStream.writeInt(this.flags);
        dataOutputStream.writeDouble(this.targetX);
        dataOutputStream.writeDouble(this.targetY);
        dataOutputStream.writeDouble(this.targetZ);
        dataOutputStream.writeFloat(this.targetWidth);
        dataOutputStream.writeFloat(this.targetHeight);
        dataOutputStream.writeInt(this.targetHurt);
        dataOutputStream.writeFloat(this.targetYaw);
    }

    static NeuroFrame read(DataInputStream dataInputStream, boolean flag) throws IOException {
        return new NeuroFrame(
            dataInputStream.readInt(),
            dataInputStream.readInt(),
            dataInputStream.readDouble(),
            dataInputStream.readDouble(),
            dataInputStream.readDouble(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readInt(),
            dataInputStream.readInt(),
            dataInputStream.readDouble(),
            dataInputStream.readDouble(),
            dataInputStream.readDouble(),
            dataInputStream.readFloat(),
            dataInputStream.readFloat(),
            dataInputStream.readInt(),
            flag ? dataInputStream.readFloat() : 0.0F
        );
    }
}
