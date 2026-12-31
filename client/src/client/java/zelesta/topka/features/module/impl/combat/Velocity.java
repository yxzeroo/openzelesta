package zelesta.topka.features.module.impl.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventMoveInput;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.player.KeyUtil;

@ModuleInfo(
    name = "Velocity",
    category = Category.COMBAT,
    desc = "Modifies incoming knockback"
)
@Environment(EnvType.CLIENT)
public class Velocity extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Mode", "Packet", "Scale", "Legit", "Grim", "Intave", "Matrix")
        .alias("Jump Reset", "Legit")
        .alias("Grim Confirm", "Grim")
        .alias("NewGrim", "Grim")
        .alias("Grim Skip", "Grim");
    private final SliderSetting horizontal = new SliderSetting(this, "Horizontal", 0.0F, 0.0F, 100.0F, 1.0F)
        .setVisible(() -> this.mode.is("Scale"));
    private final SliderSetting vertical = new SliderSetting(this, "Vertical", 100.0F, 0.0F, 100.0F, 1.0F)
        .setVisible(() -> this.mode.is("Scale"));
    private final BooleanSetting explosions = new BooleanSetting(this, "Explosions", true);
    private final BooleanSetting windCharges = new BooleanSetting(this, "Wind charges", true);
    private final BooleanSetting legitJump = new BooleanSetting(this, "Legit jump", true).setVisible(() -> this.mode.is("Legit"));
    private final SliderSetting slowCount = new SliderSetting(this, "Slow count", 4.0F, 1.0F, 6.0F, 1.0F)
        .setVisible(() -> this.mode.is("Intave"));
    private final SliderSetting skipCount = new SliderSetting(this, "Skip count", 4.0F, 2.0F, 10.0F, 1.0F)
        .setVisible(() -> this.mode.is("Intave"));
    private final BooleanSetting slowMotion = new BooleanSetting(this, "Slow motion", true).setVisible(() -> this.mode.is("Intave"));
    private final SliderSetting slowdownPower = new SliderSetting(this, "Slowdown power", 0.03F, 0.01F, 0.1F, 0.001F)
        .setVisible(() -> this.mode.is("Intave") && this.slowMotion.getValue());
    private Vec3d velocity = Vec3d.ZERO;
    private int hurtCounter;
    private boolean jumpPressed;

    public static Velocity get() {
        return Instance.get(Velocity.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.velocity = Vec3d.ZERO;
        this.hurtCounter = 0;
        this.releaseJump();
    }

    public boolean isPacketMode() {
        return this.isEnabled()
            && (this.mode.is("Packet") || this.mode.is("Scale") && this.horizontal.getValue() <= 0.0F && this.vertical.getValue() <= 0.0F);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null && !event.isSend()) {
            Packet<?> packet = event.getPacket();
            if (packet instanceof BundleS2CPacket bundleS2CPacket) {
                this.handleBundle(event, bundleS2CPacket);
            } else if (packet instanceof EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket && entityVelocityUpdateS2CPacket.getEntityId() == mc.player.getId()) {
                this.applyVelocityMode(event, entityVelocityUpdateS2CPacket, null);
            } else {
                if (packet instanceof ExplosionS2CPacket explosionS2CPacket
                    && explosionS2CPacket.playerKnockback().isPresent()
                    && (this.isWindBurst(explosionS2CPacket) ? this.windCharges.getValue() : this.explosions.getValue())) {
                    this.applyVelocityMode(event, null, explosionS2CPacket);
                }
            }
        }
    }

    private void handleBundle(EventPacket event, BundleS2CPacket bundleS2CPacket) {
        List<Packet<? super ClientPlayPacketListener>> packets = new ArrayList<>();
        boolean flag2 = false;

        for (Packet<? super ClientPlayPacketListener> packet : bundleS2CPacket.getPackets()) {
            if (packet instanceof EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket && entityVelocityUpdateS2CPacket.getEntityId() == mc.player.getId()) {
                EventPacket event2 = new EventPacket(packet, EventPacket.Type.RECEIVE);
                this.applyVelocityMode(event2, entityVelocityUpdateS2CPacket, null);
                if (event2.isCancelled()) {
                    flag2 = true;
                    continue;
                }

                if (event2.getPacket() != packet) {
                    packets.add((Packet<? super ClientPlayPacketListener>)event2.getPacket());
                    flag2 = true;
                    continue;
                }
            } else if (packet instanceof ExplosionS2CPacket explosionS2CPacket
                && explosionS2CPacket.playerKnockback().isPresent()
                && (this.isWindBurst(explosionS2CPacket) ? this.windCharges.getValue() : this.explosions.getValue())) {
                EventPacket event3 = new EventPacket(packet, EventPacket.Type.RECEIVE);
                this.applyVelocityMode(event3, null, explosionS2CPacket);
                if (event3.isCancelled()) {
                    flag2 = true;
                    continue;
                }

                if (event3.getPacket() != packet) {
                    packets.add((Packet<? super ClientPlayPacketListener>)event3.getPacket());
                    flag2 = true;
                    continue;
                }
            }

            packets.add(packet);
        }

        if (flag2) {
            if (packets.isEmpty()) {
                event.cancel();
            } else {
                event.setPacket(new BundleS2CPacket(packets));
            }
        }
    }

    private void applyVelocityMode(EventPacket event, EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket, ExplosionS2CPacket explosionS2CPacket) {
        switch (this.mode.getValue()) {
            case "Intave" -> {
                this.velocity = entityVelocityUpdateS2CPacket != null ? entityVelocityUpdateS2CPacket.getVelocity() : Vec3d.ZERO;
            }
            case "Packet" -> {
                event.cancel();
            }
            case "Grim" -> {
                if (entityVelocityUpdateS2CPacket != null) {
                    this.velocity = entityVelocityUpdateS2CPacket.getVelocity();
                } else if (explosionS2CPacket != null && explosionS2CPacket.playerKnockback().isPresent()) {
                    this.velocity = explosionS2CPacket.playerKnockback().get();
                }
            }
            case "Legit" -> {
                if (entityVelocityUpdateS2CPacket != null) {
                    this.velocity = entityVelocityUpdateS2CPacket.getVelocity();
                }
            }
            case "Scale" -> {
                this.scaleKnockback(event, entityVelocityUpdateS2CPacket, explosionS2CPacket);
            }
        }
    }

    private boolean isWindBurst(ExplosionS2CPacket explosionS2CPacket) {
        return explosionS2CPacket.explosionSound().value().id().equals(SoundEvents.ENTITY_WIND_CHARGE_WIND_BURST.value().id());
    }

    private void scaleKnockback(EventPacket event, EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket, ExplosionS2CPacket explosionS2CPacket) {
        if (entityVelocityUpdateS2CPacket != null) {
            Vec3d velocity = entityVelocityUpdateS2CPacket.getVelocity();
            event.setPacket(
                new EntityVelocityUpdateS2CPacket(
                    entityVelocityUpdateS2CPacket.getEntityId(),
                    new Vec3d(
                        velocity.x * this.horizontal.getValue().floatValue() / 100.0,
                        velocity.y * this.vertical.getValue().floatValue() / 100.0,
                        velocity.z * this.horizontal.getValue().floatValue() / 100.0
                    )
                )
            );
        } else if (explosionS2CPacket != null) {
            Vec3d playerKnockback = explosionS2CPacket.playerKnockback().get();
            event.setPacket(
                new ExplosionS2CPacket(
                    explosionS2CPacket.center(),
                    explosionS2CPacket.radius(),
                    explosionS2CPacket.blockCount(),
                    Optional.of(
                        new Vec3d(
                            playerKnockback.x * this.horizontal.getValue().floatValue() / 100.0,
                            playerKnockback.y * this.vertical.getValue().floatValue() / 100.0,
                            playerKnockback.z * this.horizontal.getValue().floatValue() / 100.0
                        )
                    ),
                    explosionS2CPacket.explosionParticle(),
                    explosionS2CPacket.explosionSound(),
                    explosionS2CPacket.blockParticles()
                )
            );
        }
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if ((this.mode.is("Legit") || this.mode.is("Grim")) && mc.player != null && mc.currentScreen == null) {
            if (mc.player.hurtTime > 0 && !(this.velocity.lengthSquared() <= 0.0)) {
                float forward = 0.0F;
                float strafe = 0.0F;
                double knockbackAngle = this.getKnockbackAngle();
                if (knockbackAngle > -45.0 && knockbackAngle < 45.0) {
                    forward = 1.0F;
                } else if (knockbackAngle >= 45.0 && knockbackAngle <= 135.0) {
                    strafe = -1.0F;
                } else if (knockbackAngle <= -45.0 && knockbackAngle >= -135.0) {
                    strafe = 1.0F;
                } else {
                    forward = -1.0F;
                }

                event.setForward(forward);
                event.setStrafe(strafe);
                if ((this.mode.is("Grim") || this.legitJump.getValue()) && mc.player.isOnGround()) {
                    this.forceJump(event);
                }
            } else {
                if (mc.player.hurtTime <= 0) {
                    this.velocity = Vec3d.ZERO;
                }
            }
        }
    }

    private void forceJump(EventMoveInput event) {
        PlayerInput input = event.getInput();
        event.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), true, input.sneak(), input.sprint()));
    }

    private double getKnockbackAngle() {
        double yaw = mc.player.getYaw();
        double d = Math.toDegrees(Math.atan2(-this.velocity.z, -this.velocity.x)) - 90.0;
        return MathHelper.wrapDegrees(d - yaw);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null) {
            this.releaseJump();
        }

        if (mc.player != null && mc.player.isAlive()) {
            if (this.mode.is("Matrix") && mc.player.hurtTime > 0 && mc.player.isOnGround()) {
                ClientPlayerEntity player = mc.player;
                double radians = Math.toRadians(player.getYaw());
                double horizontalLength = player.getVelocity().horizontalLength();
                player.setVelocity(-Math.sin(radians) * horizontalLength, player.getVelocity().y, Math.cos(radians) * horizontalLength);
                player.setSprinting(player.age % 2 == 0);
            }

            if (this.mode.is("Intave")) {
                this.tickIntave();
            }
        }
    }

    private void releaseJump() {
        if (this.jumpPressed) {
            this.jumpPressed = false;
            KeyUtil.restore(mc.options.jumpKey);
        }
    }

    private void tickIntave() {
        ClientPlayerEntity player = mc.player;
        if (player.hurtTime == 9) {
            this.hurtCounter++;
        }

        if (this.hurtCounter > this.slowCount.getValue() + this.skipCount.getValue()) {
            this.hurtCounter = 0;
        }

        if (this.shouldSlowDown()) {
            if (this.slowMotion.getValue()) {
                double d = 1.0F - this.slowdownPower.getValue();
                player.setVelocity(player.getVelocity().x * d, player.getVelocity().y, player.getVelocity().z * d);
            }

            if (player.getVelocity().y > 0.0 && player.getVelocity().y < 0.1F || player.fallDistance > 0.3F && player.fallDistance < 0.4F) {
                player.setVelocity(player.getVelocity().x * 0.83F, player.getVelocity().y, player.getVelocity().z * 0.83F);
            }

            if (player.isOnGround()) {
                mc.options.jumpKey.setPressed(true);
                this.jumpPressed = true;
            }
        }
    }

    private boolean shouldSlowDown() {
        ClientPlayerEntity player = mc.player;
        return player.hurtTime > 0
            && !player.isTouchingWater()
            && !player.isInLava()
            && !player.isGliding()
            && this.hurtCounter <= this.slowCount.getValue();
    }

    @EventHandler
    public void onIntaveInput(EventMoveInput event) {
        if (this.mode.is("Intave") && mc.player != null && this.shouldSlowDown()) {
            ClientPlayerEntity player = mc.player;
            boolean solidBlock = mc.world.getBlockState(player.getBlockPos().down()).isSolidBlock(mc.world, player.getBlockPos().down());
            if (!player.isOnGround() || solidBlock) {
                event.setForward(1.0F);
            }

            if (player.isOnGround() && player.hurtTime >= 9 && !mc.options.jumpKey.isPressed()) {
                this.forceJump(event);
            }
        }
    }
}
