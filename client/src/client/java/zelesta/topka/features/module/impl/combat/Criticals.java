package zelesta.topka.features.module.impl.combat;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.Full;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.impl.movement.Jesus;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.TimerUtil;

@ModuleInfo(
    name = "Criticals",
    desc = "Forces critical hits",
    category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class Criticals extends Module {
    private final ModeSetting mode = new ModeSetting(
            this,
            "Mode",
            "Jump",
            "Packet",
            "NCP",
            "Updated NCP",
            "Grim V3",
            "SpookyTime",
            "FunSky",
            "Vulcan",
            "AnarchiaGG",
            "RWCollision",
            "Air packet"
        )
        .alias("Vanilla", "Packet")
        .alias("Packet strict", "Updated NCP")
        .alias("MatrixNCP", "Updated NCP")
        .alias("Strict", "NCP")
        .alias("Grim", "Grim V3")
        .alias("Low hop", "Jump")
        .alias("MetaHvH", "Jump");
    private final BooleanSetting stopSprint = new BooleanSetting(this, "Stop sprint", false);
    private final BooleanSetting moveFix = new BooleanSetting(this, "Move fix", false).setVisible(() -> this.mode.is("Grim V3"));
    private final BooleanSetting syncJesus = new BooleanSetting(this, "Sync Jesus", true).setVisible(() -> this.mode.is("FunSky"));
    private final BooleanSetting onlyOnDamage = new BooleanSetting(this, "Only on damage", false).setVisible(() -> this.mode.is("Vulcan"));
    private final Queue<Packet<?>> heldPackets = new ConcurrentLinkedQueue<>();
    private ClientPlayNetworkHandler clientPlayNetworkHandler;
    private final TimerUtil timerUtil = new TimerUtil();
    private boolean attackPending;
    private boolean flushingPackets;

    public static Criticals get() {
        return Instance.get(Criticals.class);
    }

    @EventHandler
    public void onEvent(EventUpdate event) {
        if (this.mode.is("FunSky")
            && this.syncJesus.getValue()
            && mc.player != null
            && mc.player.isTouchingWater()
            && Jesus.get().isEnabled()
            && AttackAura.target != null) {
            mc.player.addVelocity(0.0, 0.04, 0.0);
        } else if (this.mode.is("Jump") && !AttackAura.get().usesStrafeCriticals()) {
            if (mc.player != null
                && mc.player.getAttackCooldownProgress(2.0F) >= 1.0F
                && mc.player.isOnGround()
                && AttackAura.target != null) {
                mc.player.setVelocity(mc.player.getVelocity().x, 0.04, mc.player.getVelocity().z);
                mc.player.velocityDirty = true;
            }
        }
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null) {
            if (event.getTarget() != AttackAura.target || !AttackAura.get().usesStrafeCriticals()) {
                if (this.mode.is("Air packet")) {
                    if (!mc.player.isOnGround() && mc.player.hurtTime <= 0) {
                        this.spoofCritPositions();
                    }
                } else if (this.mode.is("AnarchiaGG")) {
                    if (this.canCrit()) {
                        this.flushQueuedPackets();
                    }
                } else {
                    boolean flag3 = this.mode.is("Grim V3");
                    boolean flag4 = this.mode.is("Packet");
                    boolean flag5 = this.mode.is("NCP");
                    boolean flag6 = this.mode.is("Updated NCP");
                    boolean flag7 = this.mode.is("Vulcan");
                    boolean flag8 = this.mode.is("RWCollision");
                    boolean flag9 = this.mode.is("SpookyTime");
                    boolean flag10 = this.mode.is("FunSky");
                    if (flag3 || flag4 || flag5 || flag6 || flag7 || flag8 || flag9 || flag10) {
                        if (!this.moveFix.getValue() || !flag3 || !(mc.player.input.getMovementInput().length() > 0.01F)) {
                            if (!flag10 || !mc.options.jumpKey.isPressed()) {
                                if (flag9 || mc.player.isOnGround()) {
                                    if (!flag5 && !flag7 || this.canCrit()) {
                                        double getX = mc.player.getX();
                                        double getY = mc.player.getY();
                                        double getZ = mc.player.getZ();
                                        if (this.stopSprint.getValue() && mc.player.isSprinting()) {
                                            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.STOP_SPRINTING));
                                            this.attackPending = true;
                                        }

                                        if (flag4) {
                                            double d4 = getY + 0.003 + Math.random() * 0.001;
                                            double d5 = getY - 0.001 - Math.random() * 0.001;
                                            this.sendFullPacket(getX, d4, getZ, false);
                                            this.sendFullPacket(getX, d5, getZ, false);
                                            mc.player.fallDistance = 1.0E-4F;
                                        } else if (flag9) {
                                            if (mc.player.isOnGround()) {
                                                this.sendPositionPacket(getX, getY - 1.0E-6, getZ, true);
                                            } else {
                                                this.sendPositionPacket(getX, getY + 1.0E-6, getZ, true);
                                                this.sendPositionPacket(getX, getY, getZ, true);
                                            }
                                        } else if (flag3) {
                                            if (mc.player.isCrawling()) {
                                                return;
                                            }

                                            this.sendFullPacket(getX, getY, getZ, true);
                                            this.sendFullPacket(getX, getY + 0.0625, getZ, false);
                                            this.sendFullPacket(getX, getY + 0.04535F, getZ, false);
                                        } else if (flag5) {
                                            this.sendFullPacket(getX, getY + 0.05, getZ, false);
                                            this.sendFullPacket(getX, getY, getZ, false);
                                            this.sendFullPacket(getX, getY + 0.012511, getZ, false);
                                            this.sendFullPacket(getX, getY, getZ, true);
                                        } else if (flag7) {
                                            if (this.onlyOnDamage.getValue() && mc.player.hurtTime <= 0) {
                                                return;
                                            }

                                            boolean flag11 = mc.player.hasStatusEffect(StatusEffects.SPEED)
                                                && mc.player.getStatusEffect(StatusEffects.SPEED).getAmplifier() >= 1;
                                            double d6 = flag11 ? 0.0391 : 0.0282;
                                            this.sendFullPacket(getX, getY + d6, getZ, false);
                                            this.sendFullPacket(getX, getY, getZ, false);
                                            this.sendFullPacket(getX, getY, getZ, true);
                                        } else if (flag6 || flag10) {
                                            this.sendFullPacket(getX, getY + 2.71875E-7, getZ, false);
                                            this.sendFullPacket(getX, getY, getZ, false);
                                        } else if (flag8 && mc.player.hurtTime == 0) {
                                            mc.player.networkHandler.sendPacket(this.createFullPacket(getX, getY + 1.0E-6, getZ, true));
                                            mc.player.networkHandler.sendPacket(this.createFullPacket(getX, getY, getZ, false));
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (this.mode.is("AnarchiaGG") && !this.heldPackets.isEmpty()) {
            if (mc.player != null && mc.world != null) {
                if (!mc.isInSingleplayer()) {
                    if (!this.isInCobweb() || this.timerUtil.isReached(1000L)) {
                        this.flushQueuedPackets();
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (mc.player != null) {
            if (event.isSend()) {
                if (this.mode.is("AnarchiaGG") && !mc.isInSingleplayer() && !this.flushingPackets && this.isInCobweb()) {
                    if (!this.isActionPacket(event.getPacket()) && !(event.getPacket() instanceof CommonPongC2SPacket)) {
                        if (this.clientPlayNetworkHandler != mc.player.networkHandler) {
                            this.clientPlayNetworkHandler = mc.player.networkHandler;
                            this.heldPackets.clear();
                        }

                        this.heldPackets.add(event.getPacket());
                        event.cancel();
                        return;
                    }

                    this.flushQueuedPackets();
                }

                if (event.getPacket() instanceof PlayerInteractEntityC2SPacket && this.attackPending) {
                    mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, Mode.START_SPRINTING));
                    this.attackPending = false;
                }
            } else {
                if (this.mode.is("AnarchiaGG")
                    && !mc.isInSingleplayer()
                    && (
                        event.getPacket() instanceof ExplosionS2CPacket
                            || event.getPacket() instanceof EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacket && entityVelocityUpdateS2CPacket.getEntityId() == mc.player.getId()
                    )) {
                    this.flushQueuedPackets();
                }
            }
        }
    }

    private boolean canCrit() {
        if (mc.player.isTouchingWater()) {
            return false;
        } else if (mc.player.isInLava()) {
            return false;
        } else if (mc.player.isClimbing()) {
            return false;
        } else {
            return mc.player.isGliding() ? false : !mc.player.hasStatusEffect(StatusEffects.BLINDNESS);
        }
    }

    private boolean isActionPacket(Packet<?> packet) {
        return packet instanceof PlayerInteractEntityC2SPacket
            || packet instanceof UpdateSelectedSlotC2SPacket
            || packet instanceof HandSwingC2SPacket
            || packet instanceof PlayerInteractBlockC2SPacket
            || packet instanceof PlayerInteractItemC2SPacket
            || packet instanceof ClickSlotC2SPacket;
    }

    private boolean isInCobweb() {
        return mc.player != null && mc.world != null && mc.world.getBlockState(mc.player.getBlockPos()).isOf(Blocks.COBWEB);
    }

    private void flushQueuedPackets() {
        this.timerUtil.reset();
        if (mc.player != null && mc.player.networkHandler == this.clientPlayNetworkHandler) {
            this.flushingPackets = true;

            Packet<?> packet;
            try {
                while ((packet = this.heldPackets.poll()) != null) {
                    mc.player.networkHandler.sendPacket(packet);
                }
            } finally {
                this.flushingPackets = false;
            }
        } else {
            this.heldPackets.clear();
        }
    }

    private void spoofCritPositions() {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        double x = mc.player.getX();
        double getY = mc.player.getY();
        double z = mc.player.getZ();
        switch (current.nextInt(7)) {
            case 0:
                this.sendPositionPacket(x, getY + 0.001 + current.nextDouble() * 0.005, z, false);
                this.sendPositionPacket(x, getY, z, false);
                break;
            case 1:
                this.sendPositionPacket(x, getY + 0.0025 + current.nextDouble() * 0.003, z, false);
                this.sendPositionPacket(x, getY - 0.001, z, false);
                this.sendPositionPacket(x, getY, z, false);
                break;
            case 2:
                float yaw = mc.player.getYaw();
                float pitch = mc.player.getPitch();
                float f = (float)(-0.1 + current.nextDouble() * 0.2);
                mc.player
                    .networkHandler
                    .sendPacket(new Full(x, getY + 0.002, z, yaw + 1.0F, pitch + f, false, mc.player.horizontalCollision));
                mc.player
                    .networkHandler
                    .sendPacket(new Full(x, getY - 0.001, z, yaw - 1.0F, pitch - f, false, mc.player.horizontalCollision));
                mc.player.networkHandler.sendPacket(this.createFullPacket(x, getY, z, false));
                break;
            case 3:
                for (int i = 1; i <= 3; i++) {
                    this.sendPositionPacket(x, getY + (0.001 + current.nextDouble() * 0.002) * i, z, false);
                }

                this.sendPositionPacket(x, getY, z, false);
                break;
            case 4:
                for (int j = 0; j < 6; j++) {
                    this.sendPositionPacket(x, getY + 7.0E-4 * j, z, false);
                }

                this.sendPositionPacket(x, getY, z, false);
                break;
            case 5:
                this.sendPositionPacket(x, getY + 0.001, z, true);
                this.sendPositionPacket(x, getY + 0.0015, z, false);
                this.sendPositionPacket(x, getY, z, true);
                this.sendPositionPacket(x, getY, z, false);
                break;
            default:
                double d2 = (current.nextDouble() - 0.5) * 1.0E-4;
                double d3 = (current.nextDouble() - 0.5) * 1.0E-4;
                this.sendPositionPacket(x + d2, getY + 0.0015, z + d3, false);
                this.sendPositionPacket(x - d2, getY + 5.0E-4, z - d3, false);
                this.sendPositionPacket(x, getY, z, false);
        }
    }

    private void sendFullPacket(double d, double d2, double d3, boolean onGround) {
        mc.player.networkHandler.sendPacket(this.createFullPacket(d, d2, d3, onGround));
    }

    private void sendPositionPacket(double x, double y, double z, boolean onGround) {
        mc.player.networkHandler.sendPacket(new PositionAndOnGround(x, y, z, onGround, mc.player.horizontalCollision));
    }

    private Full createFullPacket(double x, double y, double z, boolean onGround) {
        return new Full(x, y, z, mc.player.getYaw(), mc.player.getPitch(), onGround, mc.player.horizontalCollision);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (this.mode.is("AnarchiaGG")) {
            this.flushQueuedPackets();
        }
    }

    public boolean canCritical() {
        return this.isEnabled() && mc.player.fallDistance <= 0.0 && !mc.player.isOnGround();
    }
}
