package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.CameraPositionEvent;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventRotation;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.ShockwavePipeline;
import zelesta.topka.other.utils.render.shader.ScanWorldRenderer;

@ModuleInfo(
    name = "Kill Effect",
    desc = "Custom kill effects",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class KillEffect extends Module {
    public ModeSetting trigger = new ModeSetting(this, "Trigger", "My kills", "All deaths");
    private final BooleanSetting players = new BooleanSetting("Players", true);
    private final BooleanSetting mobs = new BooleanSetting("Mobs", true);
    private final BooleanSetting self = new BooleanSetting("Self", false);
    public MultiBooleanSetting showOn = new MultiBooleanSetting(this, "Show on", this.players, this.mobs, this.self)
        .setVisible(() -> this.trigger.is("All deaths"));
    public ModeSetting effect = new ModeSetting(
            this, "Effect", "Ashes", "Soul", "Collapse", "Coins", "Black Hole", "Lightning", "Sky Beam", "Shockwave", "Scan", "Assassin"
        )
        .alias("Disintegrate", "Ashes")
        .alias("Soul Burst", "Soul")
        .alias("Ghost", "Soul")
        .alias("Singularity", "Black Hole")
        .alias("Execution", "Sky Beam")
        .alias("Distortion", "Shockwave")
        .alias("Frag", "Shockwave");
    public ModeSetting typeColor = new ModeSetting(this, "Color mode", "Theme", "Rainbow", "Custom", "Gradient");
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.typeColor.is("Rainbow"));
    public ColorSetting tintColor = new ColorSetting(this, "Color", -16711681)
        .setVisible(() -> this.typeColor.is("Custom") || this.typeColor.is("Gradient"));
    public ColorSetting tintColor2 = new ColorSetting(this, "Color 2", -8758017).setVisible(() -> this.typeColor.is("Gradient"));
    public SliderSetting duration = new SliderSetting(this, "Duration", 2.2F, 0.5F, 6.0F, 0.1F)
        .setVisible(() -> this.particles() && !this.effect.is("Coins") || this.effect.is("Sky Beam") || this.effect.is("Shockwave"));
    public SliderSetting density = new SliderSetting(this, "Density", 1.0F, 0.3F, 3.0F, 0.05F)
        .setVisible(() -> this.dotted() || this.effect.is("Coins"));
    public SliderSetting power = new SliderSetting(this, "Power", 1.0F, 0.2F, 3.0F, 0.05F)
        .setVisible(() -> this.particles() || this.effect.is("Sky Beam") || this.effect.is("Shockwave"));
    public SliderSetting particleSize = new SliderSetting(this, "Particle size", 1.0F, 0.4F, 3.0F, 0.05F).setVisible(this::dotted);
    public SliderSetting hold = new SliderSetting(this, "Silhouette hold", 0.15F, 0.0F, 0.6F, 0.01F).setVisible(this::dotted);
    public ModeSetting collapseWave = new ModeSetting(this, "Collapse wave", "Bottom up", "Top down", "All at once")
        .setVisible(() -> this.effect.is("Collapse"));
    public SliderSetting cubeSize = new SliderSetting(this, "Cube size", 1.0F, 0.5F, 2.0F, 0.05F)
        .setVisible(() -> this.effect.is("Collapse"));
    public BooleanSetting distortionChroma = new BooleanSetting(this, "Chromatic edge", true).setVisible(() -> this.effect.is("Shockwave"));
    public BooleanSetting glow = new BooleanSetting(this, "Glow", true).setVisible(() -> this.dotted() || this.effect.is("Soul"));
    public BooleanSetting hideBody = new BooleanSetting(this, "Hide body", true).setVisible(this::particles);
    public BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", false)
        .setVisible(() -> this.dotted() || this.effect.is("Soul") || this.effect.is("Lightning") || this.effect.is("Sky Beam"));
    public BooleanSetting cinematicCamera = new BooleanSetting(this, "Cinematic camera", true).setVisible(() -> this.effect.is("Assassin"));
    public BooleanSetting assassinBlood = new BooleanSetting(this, "Show blood", true).setVisible(() -> this.effect.is("Assassin"));
    public SliderSetting boltSize = new SliderSetting(this, "Bolt size", 1.0F, 0.5F, 2.5F, 0.1F)
        .setVisible(() -> this.effect.is("Lightning"));
    public ColorSetting bloodColor = new ColorSetting(this, "Blood color", -7732477).setVisible(() -> this.effect.is("Assassin"));
    public BooleanSetting bloodEffectColor = new BooleanSetting(this, "Use effect color", false)
        .setVisible(() -> this.effect.is("Assassin"));
    public SliderSetting bloodFade = new SliderSetting(this, "Blood fade", 6.0F, 1.0F, 30.0F, 0.5F)
        .setVisible(() -> this.effect.is("Assassin"));
    public ModeSetting killSound = new ModeSetting(
        this,
        "Kill sound",
        "None",
        "Explosion",
        "Crit",
        "Totem",
        "Level Up",
        "Pling",
        "Amethyst",
        "Wool",
        "Challenge",
        "Beacon",
        "Bell",
        "Sculk",
        "Lightning",
        "Toast"
    );
    public SliderSetting soundVolume = new SliderSetting(this, "Sound volume", 1.0F, 0.1F, 2.0F, 0.05F)
        .setVisible(() -> !this.killSound.is("None"));
    public SliderSetting soundPitch = new SliderSetting(this, "Sound pitch", 1.0F, 0.5F, 2.0F, 0.05F)
        .setVisible(() -> !this.killSound.is("None"));
    public BooleanSetting spikes = new BooleanSetting(this, "Spikes", false);
    public BooleanSetting killZoom = new BooleanSetting(this, "Zoom", false);
    public BooleanSetting killShake = new BooleanSetting(this, "Camera shake", false);
    private static final Identifier KILL_SPIKES_TEXTURE = Identifier.of("client", "textures/effects/killspikes.png");
    private static final byte DEATH_STATUS = 3;
    private static final long ATTACK_CREDIT_MS = 6500L;
    private static final long REPEAT_KILL_COOLDOWN_MS = 750L;
    private static final int MAX_BLOOD_DROPS = 900;
    private static final int MAX_BLOOD_SPLATS = 700;
    private static final int DROP_SIDES = 6;
    private static final int SPLAT_SEGMENTS = 14;
    private static final int MAX_DROP_AGE_TICKS = 120;
    private static final double SPLAT_CULL_DISTANCE_SQ = 9216.0;
    private static final double BLOOD_GRAVITY = 0.045;
    private static final double BLOOD_DRAG = 0.985;
    private final List<BloodStain> shockwaves = new ArrayList<>();
    private final LightBeam lightBeam = new LightBeam(this);
    private final ShockwavePipeline shockwavePipeline = new ShockwavePipeline();
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);
    private final BufferAllocator bloodBufferAllocator = new BufferAllocator(65536);
    private final List<BloodDrop> bloodDrops = new ArrayList<>();
    private final List<KillWave> bloodSplats = new ArrayList<>();
    private int splatLayerCounter;
    private final Queue<EntityStatusS2CPacket> statusPackets = new ConcurrentLinkedQueue<>();
    private LivingEntity attackedEntity;
    private KillPoint killPoint;
    private int attackedEntityId = -1;
    private long lastAttackTime;
    private int lastKilledEntityId = -1;
    private long lastKillTime;
    private long lastEffectTime;
    private AssassinCinematic assassinCinematic;
    private final DeathParticles deathParticles = new DeathParticles(this);
    private static final RenderPipeline FX_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/kill_effect_fx"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    static final RenderLayer FX_LAYER = RenderLayer.of(
        "kill_effect_fx", RenderSetup.builder(FX_PIPELINE).expectedBufferSize(32768).build()
    );
    private static final RenderPipeline BLOOD_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/kill_effect_blood"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer BLOOD_LAYER = RenderLayer.of(
        "kill_effect_blood", RenderSetup.builder(BLOOD_PIPELINE).expectedBufferSize(65536).build()
    );

    public static KillEffect get() {
        return Instance.get(KillEffect.class);
    }

    public int getColor() {
        return switch (this.typeColor.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Gradient", "Custom" -> this.tintColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    int particleColor(float f, int i) {
        return switch (this.typeColor.getValue()) {
            case "Rainbow" -> Color.HSBtoRGB(
                (f * 0.5F + i * 0.13F + (float)(System.currentTimeMillis() % 20000L) / 5000.0F * this.rainbowSpeed.getValue())
                    % 1.0F,
                0.7F,
                1.0F
            );
            case "Gradient" -> ColorUtil.interpolateColor(this.tintColor.getValue(), this.tintColor2.getValue(), Math.min(1.0F, f));
            default -> this.getColor();
        };
    }

    boolean particles() {
        switch (this.effect.getValue()) {
            case "Collapse":
            case "Soul":
            case "Ashes":
            case "Coins":
            case "Black Hole":
                return true;
        }

        return false;
    }

    boolean dotted() {
        return this.effect.is("Ashes") || this.effect.is("Black Hole");
    }

    private boolean isAllowedTarget(LivingEntity entity) {
        if (entity instanceof ArmorStandEntity) {
            return false;
        } else if (entity == mc.player) {
            return this.showOn.getValue("Self");
        } else {
            return entity instanceof PlayerEntity ? this.showOn.getValue("Players") : this.showOn.getValue("Mobs");
        }
    }

    @Override
    protected void onDisable() {
        this.reset();
        this.shockwavePipeline.close();
    }

    private void playKillSound(KillPoint spot) {
        if (!this.killSound.is("None") && mc.player != null && mc.world != null) {
            SoundEvent soundEvent = switch (this.killSound.getValue()) {
                case "Level Up", "Levelup" -> SoundEvents.ENTITY_PLAYER_LEVELUP;
                case "Crit" -> SoundEvents.ENTITY_PLAYER_ATTACK_CRIT;
                case "Amethyst", "Crystal" -> SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK;
                case "Lightning", "Boom" -> SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT;
                case "Explosion", "Deep" -> SoundEvents.ENTITY_GENERIC_EXPLODE.value();
                case "Bell", "Gong" -> SoundEvents.BLOCK_BELL_USE;
                case "Soft", "Wool" -> SoundEvents.BLOCK_WOOL_FALL;
                case "Pling", "Pulse" -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
                case "Echo", "Sculk" -> SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK;
                case "Magic", "Totem" -> SoundEvents.ITEM_TOTEM_USE;
                case "Challenge", "Fanfare" -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
                case "Toast", "Arcade" -> SoundEvents.UI_TOAST_IN;
                case "Zap", "Beacon" -> SoundEvents.BLOCK_BEACON_POWER_SELECT;
                default -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            };
            mc.world
                .playSound(
                    mc.player, mc.player.getBlockPos(), soundEvent, SoundCategory.MASTER, this.soundVolume.getValue(), this.soundPitch.getValue()
                );
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        Entity target = event.getTarget();
        LivingEntity livingEntity;
        if (target instanceof LivingEntity && (livingEntity = (LivingEntity)target) != mc.player) {
            this.attackedEntity = livingEntity;
            this.attackedEntityId = livingEntity.getId();
            this.lastAttackTime = System.currentTimeMillis();
            this.killPoint = this.captureKillPoint(livingEntity);
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (event.getPacket() instanceof EntityStatusS2CPacket entityStatusS2CPacket && entityStatusS2CPacket.getStatus() == 3) {
            this.statusPackets.add(entityStatusS2CPacket);
        }
    }

    private void processDeathPackets() {
        EntityStatusS2CPacket entityStatusS2CPacket;
        while ((entityStatusS2CPacket = this.statusPackets.poll()) != null) {
            if (entityStatusS2CPacket.getEntity(mc.world) instanceof LivingEntity entity) {
                if (this.trigger.is("All deaths")) {
                    if (this.isAllowedTarget(entity)) {
                        this.onDeath(entity);
                    }
                } else if (entity != mc.player) {
                    this.confirmKill(entity, false);
                }
            }
        }
    }

    private void onDeath(LivingEntity entity) {
        if (!this.particles() || !this.deathParticles.isCaptured(entity)) {
            if (!this.effect.is("Assassin") || entity.getId() == this.attackedEntityId) {
                KillPoint captureKillPoint = this.captureKillPoint(entity);
                this.spawnEffect(captureKillPoint, entity);
                this.playKillSound(captureKillPoint);
                this.lastEffectTime = System.currentTimeMillis();
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.processDeathPackets();
        this.tickBlood();
        if (this.assassinCinematic != null) {
            this.assassinCinematic.tick();
            if (this.assassinCinematic.isFinished()) {
                this.stopAssassinCinematic();
            }
        }

        if (this.attackedEntity != null) {
            if (System.currentTimeMillis() - this.lastAttackTime > 6500L) {
                this.attackedEntity = null;
                this.killPoint = null;
            } else {
                if (!this.attackedEntity.isAlive() || this.attackedEntity.isRemoved() || this.attackedEntity.getHealth() <= 0.0F) {
                    this.confirmKill(this.attackedEntity, true);
                }
            }
        }
    }

    private void confirmKill(LivingEntity entity, boolean flag) {
        long currentTimeMillis = System.currentTimeMillis();
        if (entity.getId() == this.attackedEntityId && currentTimeMillis - this.lastAttackTime <= 6500L) {
            if (this.lastKilledEntityId != entity.getId() || currentTimeMillis - this.lastKillTime >= REPEAT_KILL_COOLDOWN_MS) {
                KillPoint spot = flag && this.killPoint != null ? this.killPoint : this.captureKillPoint(entity);
                this.spawnEffect(spot, entity);
                this.playKillSound(spot);
                this.lastKilledEntityId = entity.getId();
                this.lastKillTime = currentTimeMillis;
                this.lastEffectTime = currentTimeMillis;
                this.attackedEntity = null;
                this.killPoint = null;
            }
        }
    }

    private void spawnEffect(KillPoint spot, LivingEntity entity) {
        switch (this.effect.getValue()) {
            case "Sky Beam", "Lightning" -> {
            }
            case "Shockwave" -> {
                this.shockwaves.add(new BloodStain(spot.pos().add(0.0, spot.height() * 0.5, 0.0), System.currentTimeMillis()));

                while (this.shockwaves.size() > 8) {
                    this.shockwaves.remove(0);
                }

                return;
            }
            case "Assassin" -> {
                this.startAssassinCinematic(entity);
                return;
            }
            case "Scan" -> {
                this.startScan(spot);
                return;
            }
            default -> {
                if (entity != null) {
                    this.deathParticles.spawn(entity, 1.0F);
                }

                return;
            }
        }

        this.lightBeam.add(this.effect.is("Sky Beam"), spot.pos(), spot.height());
    }

    private void startAssassinCinematic(LivingEntity entity) {
        if (entity != null && mc.player != null && mc.world != null) {
            this.stopAssassinCinematic();
            this.assassinCinematic = new AssassinCinematic(this, entity, this.cinematicCamera.getValue(), this.assassinBlood.getValue());
        }
    }

    private void stopAssassinCinematic() {
        if (this.assassinCinematic != null) {
            this.assassinCinematic.close();
            this.assassinCinematic = null;
        }
    }

    public static boolean hidesEntity(Entity entity) {
        KillEffect killEffect = get();
        return killEffect != null && killEffect.isEnabled() && killEffect.assassinCinematic != null && killEffect.assassinCinematic.hides(entity);
    }

    public static boolean holdsCamera() {
        KillEffect killEffect = get();
        return killEffect != null && killEffect.isEnabled() && killEffect.assassinCinematic != null && killEffect.assassinCinematic.holdsCamera();
    }

    @EventHandler
    public void onCameraPosition(CameraPositionEvent event) {
        if (this.assassinCinematic != null) {
            this.assassinCinematic.applyCamera(event);
        }
    }

    @EventHandler
    public void onRotation(EventRotation event) {
        if (this.assassinCinematic != null) {
            this.assassinCinematic.applyRotation(event);
        }
    }

    private void startScan(KillPoint spot) {
        int color = this.getColor();
        int i = color >> 16 & 0xFF;
        int i2 = color >> 8 & 0xFF;
        int i3 = color & 0xFF;
        ScanWorldRenderer scanWorldRenderer = ScanWorldRenderer.getInstance();
        scanWorldRenderer.setDuration(1.6F);
        scanWorldRenderer.setWidth(0.35F);
        scanWorldRenderer.setMaxRadius(12.0F);
        scanWorldRenderer.setOuterColor(new Color(i, i2, i3, 90));
        scanWorldRenderer.setMidColor(new Color(i, i2, i3, 90));
        scanWorldRenderer.setInnerColor(new Color(i, i2, i3, 180));
        scanWorldRenderer.setScanlineColor(new Color(i, i2, i3, 90));
        scanWorldRenderer.startScan(spot.pos());
    }

    private KillPoint captureKillPoint(LivingEntity entity) {
        return new KillPoint(entity.getEntityPos(), entity.getHeight());
    }

    int bloodTint() {
        return (this.bloodEffectColor.getValue() ? this.getColor() : this.bloodColor.getValue()) | 0xFF000000;
    }

    BloodDrop addBloodDrop(Vec3d pos, Vec3d vel, float f, int i) {
        BloodDrop particle = new BloodDrop(pos, vel, f, i);
        if (mc.world != null) {
            particle.light = this.brightnessAt(pos);
        }

        this.bloodDrops.add(particle);

        while (this.bloodDrops.size() > MAX_BLOOD_DROPS) {
            this.bloodDrops.remove(0);
        }

        return particle;
    }

    void burstBlood(Vec3d vec, float f, float f2, int i, float f3, float scaleRef, int i2) {
        ThreadLocalRandom current = ThreadLocalRandom.current();

        for (int j = 0; j < i; j++) {
            double d = current.nextDouble() * Math.PI * 2.0;
            double d2 = (0.05 + current.nextDouble() * 0.24) * f3;
            double y = (0.06 + current.nextDouble() * 0.34) * f3;
            Vec3d pos = vec.add(
                (current.nextDouble() - 0.5) * f * 0.6, (current.nextDouble() - 0.5) * f2 * 0.5, (current.nextDouble() - 0.5) * f * 0.6
            );
            Vec3d vec3 = new Vec3d(Math.cos(d) * d2, y, Math.sin(d) * d2);
            float f4 = (float)(0.025 + Math.pow(current.nextDouble(), 2.2) * 0.075) * scaleRef;
            this.addBloodDrop(pos, vec3, f4, scaleRgb(i2, 0.82F + current.nextFloat() * 0.3F)).scaleRef = scaleRef;
        }
    }

    private float brightnessAt(Vec3d pos) {
        int baseLightLevel = mc.world.getBaseLightLevel(BlockPos.ofFloored(pos), mc.world.getAmbientDarkness());
        return 0.3F + 0.7F * (baseLightLevel / 15.0F);
    }

    private void tickBlood() {
        if (mc.world != null && mc.player != null) {
            if (!this.bloodDrops.isEmpty() || !this.bloodSplats.isEmpty()) {
                long currentTimeMillis = System.currentTimeMillis();
                long l = (long)(this.bloodFade.getValue() * 1000.0F);
                this.bloodSplats.removeIf(helper -> currentTimeMillis - helper.start > l);
                ArrayList<BloodDrop> particle2s = null;
                Iterator<BloodDrop> iterator = this.bloodDrops.iterator();

                while (iterator.hasNext()) {
                    BloodDrop particle = iterator.next();
                    particle.prev = particle.pos;
                    particle.age++;
                    if (particle.age > MAX_DROP_AGE_TICKS) {
                        iterator.remove();
                    } else {
                        Vec3d vel = new Vec3d(particle.vel.x * BLOOD_DRAG, (particle.vel.y - BLOOD_GRAVITY) * BLOOD_DRAG, particle.vel.z * BLOOD_DRAG);
                        Vec3d end = particle.pos.add(vel);
                        BlockHitResult blockHitResult = mc.world
                            .raycast(new RaycastContext(particle.pos, end, ShapeType.COLLIDER, FluidHandling.ANY, mc.player));
                        if (blockHitResult != null && blockHitResult.getType() == Type.BLOCK) {
                            Direction side = blockHitResult.getSide();
                            Vec3d pos = blockHitResult.getPos();
                            if (side != Direction.UP) {
                                if (side == Direction.DOWN) {
                                    vel = new Vec3d(vel.x * 0.4, -Math.abs(vel.y) * 0.1, vel.z * 0.4);
                                } else {
                                    double x = side.getAxis() == Axis.X ? -vel.x * 0.12 : vel.x * 0.3;
                                    double z = side.getAxis() == Axis.Z ? -vel.z * 0.12 : vel.z * 0.3;
                                    vel = new Vec3d(x, Math.min(vel.y, 0.0) * 0.5, z);
                                }

                                particle.pos = pos.add(new Vec3d(side.getOffsetX(), side.getOffsetY(), side.getOffsetZ()).multiply(0.01));
                                particle.vel = vel;
                            } else {
                                float f = (float)vel.length();
                                float radius = particle.size * (2.2F + Math.min(f, 0.8F) * 4.0F);
                                this.bloodSplats
                                    .add(
                                        new KillWave(
                                            pos,
                                            radius,
                                            particle.color,
                                            currentTimeMillis,
                                            ThreadLocalRandom.current().nextLong(),
                                            this.brightnessAt(pos),
                                            this.splatLayerCounter++ % 40
                                        )
                                    );

                                while (this.bloodSplats.size() > MAX_BLOOD_SPLATS) {
                                    this.bloodSplats.remove(0);
                                }

                                if (particle.size > 0.055F * particle.scaleRef && f > 0.25F && !particle.child) {
                                    if (particle2s == null) {
                                        particle2s = new ArrayList();
                                    }

                                    ThreadLocalRandom current = ThreadLocalRandom.current();
                                    int i = 2 + current.nextInt(3);

                                    for (int j = 0; j < i; j++) {
                                        double d = current.nextDouble() * Math.PI * 2.0;
                                        double d2 = 0.03 + current.nextDouble() * 0.07;
                                        BloodDrop particle22 = new BloodDrop(
                                            pos.add(0.0, 0.02, 0.0),
                                            new Vec3d(
                                                Math.cos(d) * d2 + vel.x * 0.25,
                                                0.05 + current.nextDouble() * 0.08,
                                                Math.sin(d) * d2 + vel.z * 0.25
                                            ),
                                            particle.size * 0.35F,
                                            particle.color
                                        );
                                        particle22.child = true;
                                        particle2s.add(particle22);
                                    }
                                }

                                iterator.remove();
                            }
                        } else {
                            particle.pos = end;
                            particle.vel = vel;
                            if ((particle.age & 3) == 0) {
                                particle.light = this.brightnessAt(end);
                            }
                        }
                    }
                }

                if (particle2s != null) {
                    for (BloodDrop particle23 : particle2s) {
                        this.addBloodDrop(particle23.pos, particle23.vel, particle23.size, particle23.color);
                    }
                }
            }
        } else {
            this.bloodDrops.clear();
            this.bloodSplats.clear();
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            this.deathParticles.scan(event.getTickDelta(), this.trigger.is("All deaths") && this.particles() ? this::isAllowedTarget : null);
            this.deathParticles.render(event);
            this.lightBeam.render(event);
            if (!this.shockwaves.isEmpty()) {
                this.renderWaves(event, currentTimeMillis);
            }

            if (!this.bloodDrops.isEmpty() || !this.bloodSplats.isEmpty()) {
                this.renderBlood(event, currentTimeMillis);
            }

            if (this.effect.is("Scan")) {
                ScanWorldRenderer.getInstance().render(event.getMatrixStack().peek().getPositionMatrix(), event.getProjectionMatrix());
            }

            if (this.assassinCinematic != null) {
                this.assassinCinematic.render(event, this.getColor());
            }
        }
    }

    private void renderWaves(EventRender3D event, long l) {
        long l2 = (long)(this.duration.getValue() * 1000.0F);
        this.shockwaves.removeIf(particle -> l - particle.start() > l2);
        if (!this.shockwaves.isEmpty() && mc.getFramebuffer() != null) {
            int textureWidth = mc.getFramebuffer().textureWidth;
            int textureHeight = mc.getFramebuffer().textureHeight;
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Matrix4f matrix4f = new Matrix4f(event.getProjectionMatrix()).mul(event.getMatrixStack().peek().getPositionMatrix());
            List<ShockwavePipeline.Shockwave> datas = new ArrayList<>();

            for (BloodStain shockwave : this.shockwaves) {
                float f = (float)(l - shockwave.start()) / (float)l2;
                Vector4f vector4f = new Vector4f(
                    (float)(shockwave.pos().x - cameraPos.x), (float)(shockwave.pos().y - cameraPos.y), (float)(shockwave.pos().z - cameraPos.z), 1.0F
                );
                matrix4f.transform(vector4f);
                if (!(vector4f.w <= 0.05F)) {
                    float originX = (vector4f.x / vector4f.w * 0.5F + 0.5F) * textureWidth;
                    float originY = (vector4f.y / vector4f.w * 0.5F + 0.5F) * textureHeight;
                    float f2 = 1.0F - (1.0F - f) * (1.0F - f);
                    float f3 = (1.0F - f) * (1.0F - f);
                    float f4 = MathHelper.clamp(6.0F / vector4f.w, 0.25F, 1.5F);
                    float radius = f2 * Math.max(textureWidth, textureHeight) * 0.45F * f4;
                    float thickness = (40.0F + 60.0F * (1.0F - f)) * f4 * (textureHeight / 1080.0F + 0.25F);
                    float strength = 18.0F * this.power.getValue() * f3;
                    float chroma = this.distortionChroma.getValue() ? 1.6F * f3 : 0.0F;
                    datas.add(new ShockwavePipeline.Shockwave(originX, originY, radius, thickness, strength, chroma));
                }
            }

            if (!datas.isEmpty()) {
                this.shockwavePipeline.draw(datas);
            }
        }
    }

    private void renderBlood(EventRender3D event, long l) {
        long l2 = (long)(this.bloodFade.getValue() * 1000.0F);
        if (l2 > 0L) {
            float f = MathHelper.clamp(event.getTickDelta(), 0.0F, 1.0F);
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Immediate immediate = VertexConsumerProvider.immediate(this.bloodBufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(BLOOD_LAYER);

            for (KillWave helper : this.bloodSplats) {
                this.drawBloodSplat(buffer, positionMatrix, cameraPos, helper, (float)(l - helper.start) / (float)l2, l - helper.start);
            }

            for (BloodDrop bloodDrop : this.bloodDrops) {
                this.drawBloodDrop(buffer, positionMatrix, cameraPos, bloodDrop, f);
            }

            immediate.draw();
        }
    }

    private void drawBloodDrop(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, BloodDrop particle, float f) {
        Vec3d vec2 = new Vec3d(
            MathHelper.lerp((double)f, particle.prev.x, particle.pos.x),
            MathHelper.lerp((double)f, particle.prev.y, particle.pos.y),
            MathHelper.lerp((double)f, particle.prev.z, particle.pos.z)
        );
        if (!(vec2.squaredDistanceTo(vec) > SPLAT_CULL_DISTANCE_SQ)) {
            double d = particle.vel.length();
            Vec3d vec3 = d > 1.0E-4 ? particle.vel.multiply(1.0 / d) : new Vec3d(0.0, -1.0, 0.0);
            float value = particle.size * 0.5F;
            float value2 = value * 0.9F;
            float value3 = value * (1.6F + (float)Math.min(d, 0.9) * 5.5F);
            Vec3d vec4 = Math.abs(vec3.y) > 0.95 ? new Vec3d(1.0, 0.0, 0.0) : new Vec3d(0.0, 1.0, 0.0);
            Vec3d crossProduct = vec3.crossProduct(vec4).normalize();
            Vec3d vec6 = vec3.crossProduct(crossProduct).normalize();
            Vec3d vec7 = vec2.add(vec3.multiply(value2));
            Vec3d vec8 = vec2.subtract(vec3.multiply(value3));
            Vec3d vec9 = vec2.add(vec3.multiply(value2 * 0.15F));
            Vec3d[] vecs = new Vec3d[6];
            Vec3d[] vecs2 = new Vec3d[6];

            for (int i = 0; i < 6; i++) {
                double d2 = i * Math.PI * 2.0 / 6.0;
                Vec3d vec10 = crossProduct.multiply(Math.cos(d2)).add(vec6.multiply(Math.sin(d2)));
                vecs2[i] = vec10;
                vecs[i] = vec9.add(vec10.multiply(value));
            }

            for (int j = 0; j < 6; j++) {
                int i2 = (j + 1) % 6;
                Vec3d vec11 = vecs2[j].add(vecs2[i2]).normalize();
                int i3 = shadeBloodColor(particle.color, vec11.add(vec3.multiply(0.6)).normalize(), particle.light, true);
                int i4 = shadeBloodColor(particle.color, vec11.add(vec3.multiply(-0.3)).normalize(), particle.light, false);
                int i5 = ColorUtil.reAlphaInt(scaleRgb(i4, 0.8F), 150);
                addVertex(vertexConsumer, matrix4f, vec, vec7, i3);
                addVertex(vertexConsumer, matrix4f, vec, vecs[j], i3);
                addVertex(vertexConsumer, matrix4f, vec, vecs[i2], i3);
                addVertex(vertexConsumer, matrix4f, vec, vecs[i2], i3);
                addVertex(vertexConsumer, matrix4f, vec, vecs[j], i4);
                addVertex(vertexConsumer, matrix4f, vec, vec8, i5);
                addVertex(vertexConsumer, matrix4f, vec, vecs[i2], i4);
                addVertex(vertexConsumer, matrix4f, vec, vecs[i2], i4);
            }
        }
    }

    private void drawBloodSplat(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, KillWave helper, float f, long l) {
        if (!(helper.pos.squaredDistanceTo(vec) > SPLAT_CULL_DISTANCE_SQ) && !(f >= 1.0F)) {
            float f2 = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, (float)l / 260.0F), 3.0);
            float f3 = 1.0F - smoothstep((f - 0.7F) / 0.3F);
            float f4 = smoothstep(f / 0.8F);
            if (!(f3 <= 0.01F)) {
                float f5 = helper.radius * (0.35F + 0.65F * f2);
                int i = scaleRgb(helper.color, helper.light * (1.0F - 0.45F * f4));
                int i2 = ColorUtil.reAlphaInt(scaleRgb(i, 0.72F), Math.round(235.0F * f3));
                int i3 = ColorUtil.reAlphaInt(i, Math.round(205.0F * f3));
                int i4 = ColorUtil.reAlphaInt(i, 0);
                Vec3d vec2 = new Vec3d(helper.pos.x, helper.pos.y + 0.006 + helper.layer * 4.0E-4F, helper.pos.z);
                float[] floats = new float[14];

                for (int j = 0; j < 14; j++) {
                    floats[j] = f5 * (0.72F + hashUnit(helper.seed, j) * 0.5F);
                }

                for (int k = 0; k < 14; k++) {
                    int i5 = (k + 1) % 14;
                    double d = k * Math.PI * 2.0 / 14.0;
                    double d2 = i5 * Math.PI * 2.0 / 14.0;
                    Vec3d vec3 = vec2.add(Math.cos(d) * floats[k], 0.0, Math.sin(d) * floats[k]);
                    Vec3d vec4 = vec2.add(Math.cos(d2) * floats[i5], 0.0, Math.sin(d2) * floats[i5]);
                    Vec3d vec5 = vec2.add(Math.cos(d) * floats[k] * 1.18, 0.0, Math.sin(d) * floats[k] * 1.18);
                    Vec3d vec6 = vec2.add(Math.cos(d2) * floats[i5] * 1.18, 0.0, Math.sin(d2) * floats[i5] * 1.18);
                    addVertex(vertexConsumer, matrix4f, vec, vec2, i2);
                    addVertex(vertexConsumer, matrix4f, vec, vec3, i3);
                    addVertex(vertexConsumer, matrix4f, vec, vec4, i3);
                    addVertex(vertexConsumer, matrix4f, vec, vec4, i3);
                    addVertex(vertexConsumer, matrix4f, vec, vec3, i3);
                    addVertex(vertexConsumer, matrix4f, vec, vec5, i4);
                    addVertex(vertexConsumer, matrix4f, vec, vec6, i4);
                    addVertex(vertexConsumer, matrix4f, vec, vec4, i3);
                }
            }
        }
    }

    private static void addVertex(VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, Vec3d vec2, int i) {
        vertexConsumer.vertex(matrix, (float)(vec2.x - vec.x), (float)(vec2.y - vec.y), (float)(vec2.z - vec.z))
            .color(i >> 16 & 0xFF, i >> 8 & 0xFF, i & 0xFF, i >>> 24 & 0xFF);
    }

    private static int shadeBloodColor(int i, Vec3d vec, float f, boolean flag) {
        double d = Math.max(0.0, vec.x * 0.35 + vec.y * 0.85 + vec.z * 0.25);
        float f2 = (float)(0.45 + 0.75 * d) * f;
        int i2 = scaleRgb(i, f2);
        if (flag && d > 0.8) {
            i2 = ColorUtil.interpolateColor(i2, i2 & 0xFF000000 | 16751258, (float)((d - 0.8) / 0.2) * 0.45F * f);
        }

        return i2;
    }

    private static int scaleRgb(int i, float f) {
        int i2 = Math.min(255, Math.round((i >> 16 & 0xFF) * f));
        int i3 = Math.min(255, Math.round((i >> 8 & 0xFF) * f));
        int i4 = Math.min(255, Math.round((i & 0xFF) * f));
        return i & 0xFF000000 | i2 << 16 | i3 << 8 | i4;
    }

    private static float hashUnit(long l, int i) {
        long l2 = l + -7046029254386353131L * (i + 1);
        l2 = (l2 ^ l2 >>> 30) * -4658895280553007687L;
        l2 = (l2 ^ l2 >>> 27) * -7723592293110705685L;
        return (float)((l2 ^ l2 >>> 31) >>> 40) / 1.6777215E7F;
    }

    private void reset() {
        this.lightBeam.clear();
        this.shockwaves.clear();
        this.bloodDrops.clear();
        this.bloodSplats.clear();
        this.attackedEntity = null;
        this.killPoint = null;
        this.attackedEntityId = -1;
        this.lastKilledEntityId = -1;
        this.lastEffectTime = 0L;
        this.stopAssassinCinematic();
        this.deathParticles.clear();
    }

    public float zoomFactor() {
        if (this.killZoom.getValue() && this.lastEffectTime != 0L) {
            float f = (float)(System.currentTimeMillis() - this.lastEffectTime) / 650.0F;
            return !(f <= 0.0F) && !(f >= 1.0F)
                ? MathHelper.clamp(1.0F - 15.0F * MathHelper.sin((float) Math.PI * f) / 70.0F, 0.5F, 1.0F)
                : 1.0F;
        } else {
            return 1.0F;
        }
    }

    public float shakeDegrees() {
        if (this.killShake.getValue() && this.lastEffectTime != 0L) {
            float f = (float)(System.currentTimeMillis() - this.lastEffectTime);
            float f2 = f / 800.0F;
            if (!(f2 <= 0.0F) && !(f2 >= 1.0F)) {
                double d = f / 1000.0F;
                return (float)((Math.sin(26.0 * d) * 0.65 + Math.sin(16.5 * d) * 0.35) * Math.pow(1.0F - f2, 2.0));
            } else {
                return 0.0F;
            }
        } else {
            return 0.0F;
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (this.lastEffectTime != 0L) {
            float scaledWidth = mc.getWindow().getScaledWidth();
            float scaledHeight = mc.getWindow().getScaledHeight();
            if (this.spikes.getValue()) {
                float f = (float)(System.currentTimeMillis() - this.lastEffectTime) / 600.0F;
                if (f > 0.0F && f < 1.0F) {
                    float f2 = MathHelper.sin((float) Math.PI * f);
                    float f3 = 1.0F - (float)Math.pow(1.0F - f2, 5.0);
                    int i = this.getColor() & 16777215;
                    int i2 = (int)(f3 * 255.0F) << 24 | i;
                    Draw2D.texture(KILL_SPIKES_TEXTURE, -scaledWidth * 0.375F, -scaledHeight * 0.375F, scaledWidth * 1.75F, scaledHeight * 1.75F, i2);
                }
            }

            if (this.spikes.getValue()) {
                Draw2D.flush();
            }
        }
    }

    private static float smoothstep(float value) {
        value = MathHelper.clamp(value, 0.0F, 1.0F);
        return value * value * (3.0F - 2.0F * value);
    }

    @Environment(EnvType.CLIENT)
    private static class KillWave {
        final Vec3d pos;
        final float radius;
        final int color;
        final long start;
        final long seed;
        final float light;
        final int layer;

        KillWave(Vec3d pos, float radius, int color, long start, long seed, float light, int layer) {
            this.pos = pos;
            this.radius = radius;
            this.color = color;
            this.start = start;
            this.seed = seed;
            this.light = light;
            this.layer = layer;
        }
    }

    @Environment(EnvType.CLIENT)
    private record BloodStain(Vec3d pos, long start) {
    }

    @Environment(EnvType.CLIENT)
    private static class BloodDrop {
        Vec3d pos;
        Vec3d prev;
        Vec3d vel;
        final float size;
        final int color;
        float light = 1.0F;
        int age;
        boolean child;
        float scaleRef = 1.0F;

        BloodDrop(Vec3d pos, Vec3d vel, float size2, int i) {
            this.pos = pos;
            this.prev = pos;
            this.vel = vel;
            this.size = size2;
            this.color = i | 0xFF000000;
        }
    }

    @Environment(EnvType.CLIENT)
    private record KillPoint(Vec3d pos, float height) {
    }
}
