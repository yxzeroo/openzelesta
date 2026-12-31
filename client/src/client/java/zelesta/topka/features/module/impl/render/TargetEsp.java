package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.combat.AttackAura;
import zelesta.topka.features.module.impl.combat.TriggerBot;
import zelesta.topka.features.module.impl.render.targetesp.AuraGlowRenderer;
import zelesta.topka.features.module.impl.render.targetesp.CrystalsRenderer;
import zelesta.topka.features.module.impl.render.targetesp.GhostRenderer;
import zelesta.topka.features.module.impl.render.targetesp.WarheadsRenderer;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTridentHit;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.animation.Animation;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.GlowSceneRenderer;
import zelesta.topka.other.utils.render.LightningRenderer;

@ModuleInfo(
    name = "Target Esp",
    desc = "Combat target marker",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class TargetEsp extends Module {
    public ModeSetting type = new ModeSetting(
            this,
            "Mode",
            "Ghosts",
            "Ghost Ring",
            "Emblem",
            "Halo",
            "Cubes",
            "Swords",
            "Pentagram",
            "Spotlight",
            "Chains",
            "Crossed Blades",
            "Lightning",
            "Missiles",
            "Orbit Ring",
            "Crystals"
        )
        .alias("Soul Ring", "Ghost Ring")
        .multiPick(() -> this.multiCtrlPick.getValue());
    public BooleanSetting multiCtrlPick = new BooleanSetting(this, "Multiple ctrl pick", false);
    public ModeSetting typeColor = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.typeColor.is("Rainbow"));
    public ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.typeColor.is("Custom"));
    public BooleanSetting colorOnHit = new BooleanSetting(this, "Color on hit", true);
    public ColorSetting hitColor = new ColorSetting(this, "Hit color", -50373).setVisible(() -> this.colorOnHit.getValue());
    public SliderSetting espSize = new SliderSetting(this, "Size", 1.0F, 0.3F, 3.0F, 0.05F);
    public ModeSetting ghostType = new ModeSetting(this, "Ghost style", "Orbit", "Spiral", "Weave", "Fireflies", "Scanner", "Wings")
        .setVisible(() -> this.type.is("Ghosts"));
    public SliderSetting orbitSpeed = new SliderSetting(this, "Ghost speed", 1.0F, 0.2F, 3.0F, 0.1F)
        .setVisible(() -> this.type.is("Ghosts"));
    public SliderSetting ghostCount = new SliderSetting(this, "Ghost count", 3.0F, 2.0F, 6.0F, 1.0F)
        .setVisible(() -> this.isTrailGhostStyle() && !this.ghostType.is("Weave"));
    public SliderSetting ghostTrail = new SliderSetting(this, "Ghost trail", 1.0F, 0.3F, 2.5F, 0.05F).setVisible(this::isTrailGhostStyle);
    public SliderSetting fireflyCount = new SliderSetting(this, "Fireflies", 12.0F, 3.0F, 40.0F, 1.0F).setVisible(this::isFireflyStyle);
    public SliderSetting fireflyRadius = new SliderSetting(this, "Firefly radius", 0.8F, 0.2F, 2.5F, 0.05F).setVisible(this::isFireflyStyle);
    public SliderSetting fireflySize = new SliderSetting(this, "Firefly size", 0.08F, 0.02F, 0.3F, 0.01F).setVisible(this::isFireflyStyle);
    public SliderSetting fireflyTrail = new SliderSetting(this, "Firefly trail", 18.0F, 0.0F, 40.0F, 1.0F).setVisible(this::isFireflyStyle);
    public SliderSetting fireflySpeed = new SliderSetting(this, "Firefly speed", 1.0F, 0.1F, 3.0F, 0.1F).setVisible(this::isFireflyStyle);
    public ModeSetting typeImages = new ModeSetting(this, "Emblem type", "Crosshair", "Brackets", "Corners")
        .setVisible(() -> this.type.is("Emblem"));
    public SliderSetting sizeGlow = new SliderSetting(this, "Ghost glow", 1.0F, 0.0F, 2.0F, 0.05F).setVisible(this::isTrailGhostStyle);
    public SliderSetting sizeGlowOFF = new SliderSetting(this, "Ghost size", 1.0F, 0.4F, 2.5F, 0.05F).setVisible(this::isTrailGhostStyle);
    public BooleanSetting glowThroughWalls = new BooleanSetting(this, "Glow through walls", false)
        .setVisible(() -> this.isTrailGhostStyle() || this.type.is("Orbit Ring") || this.type.is("Ghost Ring"));
    public BooleanSetting trackAttacked = new BooleanSetting(this, "Track attacked", true);
    private float smoothedDistance;
    private long lastDistanceUpdateMs;
    public ModeSetting emblemMotion = new ModeSetting(this, "Emblem motion", "Steady", "Spin").setVisible(() -> this.type.is("Emblem"));
    public SliderSetting speed_2 = new SliderSetting(this, "Emblem speed", 1000.0F, 500.0F, 3000.0F, 100.0F)
        .setVisible(() -> this.type.is("Emblem") && this.emblemMotion.is("Spin"));
    public SliderSetting size_2 = new SliderSetting(this, "Emblem size", 1.0F, 0.25F, 3.0F, 0.05F).setVisible(() -> this.type.is("Emblem"));
    public SliderSetting ringSpeed = new SliderSetting(this, "Halo speed", 1800.0F, 600.0F, 4000.0F, 100.0F)
        .setVisible(() -> this.type.is("Halo"));
    public SliderSetting swordSpeed = new SliderSetting(this, "Sword speed", 2600.0F, 1000.0F, 6000.0F, 100.0F)
        .setVisible(() -> this.type.is("Swords"));
    public SliderSetting swordRadius = new SliderSetting(this, "Sword radius", 1.0F, 0.5F, 2.0F, 0.05F)
        .setVisible(() -> this.type.is("Swords"));
    public SliderSetting swordSize = new SliderSetting(this, "Sword size", 1.0F, 0.4F, 2.0F, 0.05F)
        .setVisible(() -> this.type.is("Swords"));
    public SliderSetting swordBobbing = new SliderSetting(this, "Sword bobbing", 0.12F, 0.0F, 0.4F, 0.01F)
        .setVisible(() -> this.type.is("Swords"));
    public BooleanSetting swordGlow = new BooleanSetting(this, "Sword glow", true).setVisible(() -> this.type.is("Swords"));
    public BooleanSetting swordPhysics = new BooleanSetting(this, "Sword physics", true).setVisible(() -> this.type.is("Swords"));
    public SliderSetting pentagramSpeed = new SliderSetting(this, "Pentagram speed", 1.0F, 0.1F, 5.0F, 0.1F)
        .setVisible(() -> this.type.is("Pentagram"));
    public BooleanSetting pentagramThroughWalls = new BooleanSetting(this, "Through walls", false)
        .setVisible(() -> this.type.is("Pentagram"));
    public BooleanSetting lightningThroughWalls = new BooleanSetting(this, "Lightning through walls", true)
        .setVisible(() -> this.type.is("Lightning"));
    public SliderSetting newSpeed = new SliderSetting(this, "Speed", 1.0F, 0.2F, 4.0F, 0.1F).setVisible(this::isNewMode);
    public BooleanSetting attachToProjectiles = new BooleanSetting(this, "Attach to projectiles", true);
    public BooleanSetting chainsTrident = this.attachToProjectiles;
    public SliderSetting waterNoise = new SliderSetting(this, "Noise", 5.0F, 1.0F, 10.0F, 1.0F)
        .setVisible(() -> this.type.is("Water Ring"));
    public SliderSetting waterReflect = new SliderSetting(this, "Reflect", 100.0F, 50.0F, 100.0F, 5.0F)
        .setVisible(() -> this.type.is("Water Ring"));
    public SliderSetting classicSpeed = new SliderSetting(this, "Spin speed", 10.0F, 1.0F, 20.0F, 1.0F).setVisible(this::isClassicMode);
    public BooleanSetting classicThroughWalls = new BooleanSetting(this, "Render through walls", false).setVisible(this::isClassic3DMode);
    public ModeSetting classicDisc = new ModeSetting(this, "Disc texture", "Bubble", "Bubble 2").setVisible(() -> this.type.is("Discs"));
    public BooleanSetting classicDiscGlow = new BooleanSetting(this, "Center glow", true).setVisible(() -> this.type.is("Discs"));
    public SliderSetting warheadCount = new SliderSetting(this, "Missile count", 4.0F, 1.0F, 8.0F, 1.0F)
        .setVisible(() -> this.type.is("Missiles"));
    public SliderSetting warheadDistance = new SliderSetting(this, "Missile distance", 1.3F, 0.5F, 3.0F, 0.05F)
        .setVisible(() -> this.type.is("Missiles"));
    public SliderSetting warheadSize = new SliderSetting(this, "Missile size", 1.0F, 0.4F, 2.5F, 0.05F)
        .setVisible(() -> this.type.is("Missiles"));
    public SliderSetting warheadSpin = new SliderSetting(this, "Missile spin", 1.0F, 0.2F, 4.0F, 0.1F)
        .setVisible(() -> this.type.is("Missiles"));
    public SliderSetting warheadSpeed = new SliderSetting(this, "Missile speed", 1.0F, 0.2F, 3.0F, 0.1F)
        .setVisible(() -> this.type.is("Missiles"));
    public SliderSetting warheadShards = new SliderSetting(this, "Missile shards", 18.0F, 4.0F, 40.0F, 1.0F)
        .setVisible(() -> this.type.is("Missiles"));
    public SliderSetting warheadTint = new SliderSetting(this, "Missile tint", 0.85F, 0.1F, 1.0F, 0.05F)
        .setVisible(() -> this.type.is("Missiles"));
    public SliderSetting crystalCount = new SliderSetting(this, "Crystal count", 18.0F, 6.0F, 40.0F, 1.0F)
        .setVisible(() -> this.type.is("Crystals"));
    public SliderSetting crystalSize = new SliderSetting(this, "Crystal size", 1.0F, 0.4F, 2.5F, 0.05F)
        .setVisible(() -> this.type.is("Crystals"));
    public SliderSetting crystalSpeed = new SliderSetting(this, "Crystal speed", 1.0F, 0.1F, 3.0F, 0.1F)
        .setVisible(() -> this.type.is("Crystals"));
    public SliderSetting crystalSpread = new SliderSetting(this, "Crystal spread", 1.0F, 0.3F, 2.5F, 0.05F)
        .setVisible(() -> this.type.is("Crystals"));
    public BooleanSetting crystalThroughWalls = new BooleanSetting(this, "Crystals through walls", false)
        .setVisible(() -> this.type.is("Crystals"));
    public SliderSetting donutRadius = new SliderSetting(this, "Orbit radius", 1.0F, 0.4F, 2.5F, 0.05F)
        .setVisible(() -> this.type.is("Orbit Ring"));
    public SliderSetting donutSpeed = new SliderSetting(this, "Orbit speed", 1.0F, 0.2F, 4.0F, 0.1F)
        .setVisible(() -> this.type.is("Orbit Ring"));
    public SliderSetting donutThickness = new SliderSetting(this, "Orbit thickness", 1.0F, 0.3F, 3.0F, 0.05F)
        .setVisible(() -> this.type.is("Orbit Ring"));
    public SliderSetting donutTilt = new SliderSetting(this, "Orbit tilt", 18.0F, 0.0F, 40.0F, 1.0F)
        .setVisible(() -> this.type.is("Orbit Ring"));
    public SliderSetting ghostRingCount = new SliderSetting(this, "Ring ghosts", 3.0F, 1.0F, 6.0F, 1.0F)
        .setVisible(() -> this.type.is("Ghost Ring"));
    public SliderSetting ghostRingRadius = new SliderSetting(this, "Ghost ring radius", 1.0F, 0.5F, 2.0F, 0.05F)
        .setVisible(() -> this.type.is("Ghost Ring"));
    public SliderSetting ghostRingSpeed = new SliderSetting(this, "Ghost ring speed", 1.0F, 0.2F, 3.0F, 0.1F)
        .setVisible(() -> this.type.is("Ghost Ring"));
    public SliderSetting ghostRingThickness = new SliderSetting(this, "Ghost ring thickness", 1.0F, 0.4F, 2.0F, 0.05F)
        .setVisible(() -> this.type.is("Ghost Ring"));
    public SliderSetting ghostRingGlow = new SliderSetting(this, "Ghost ring glow", 1.0F, 0.0F, 2.0F, 0.05F)
        .setVisible(() -> this.type.is("Ghost Ring"));
    public BooleanSetting onlyOnAim = new BooleanSetting(this, "Show on aim", false);
    public BooleanSetting shaderGlow = new BooleanSetting(this, "Shader glow", false);
    public SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.5F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    public SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.8F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.shaderGlow.getValue());
    private static final Identifier PARTICLES_TEXTURE_1 = Identifier.of("client", "textures/visuals/particles_1.png");
    private static final Identifier PARTICLES_TEXTURE_2 = Identifier.of("client", "textures/visuals/particles_2.png");
    private static final Identifier EMBLEM_CROSSHAIR = Identifier.of("client", "textures/visuals/target.png");
    private static final Identifier EMBLEM_BRACKETS = Identifier.of("client", "textures/visuals/marker.png");
    private static final Identifier EMBLEM_RINGS = Identifier.of("client", "textures/visuals/targets.png");
    private static final Identifier EMBLEM_CORNERS = Identifier.of("client", "textures/visuals/target1.png");
    private static final Identifier SWORD_TEXTURE = Identifier.of("client", "textures/visuals/sword.png");
    private static final Identifier SWORD_GLOW_TEXTURE = Identifier.of("client", "textures/visuals/sword_glow.png");
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private static final Identifier CHAIN_TEXTURE = Identifier.of("client", "textures/visuals/masks/chain.png");
    private static final Identifier BUBBLE_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/bubble.png");
    private static final Identifier BUBBLE2_TEXTURE = Identifier.of("client", "textures/visuals/jumpcircle/bubble2.png");
    private static final Identifier BLADE_TEXTURE = Identifier.of("client", "textures/visuals/masks/freetargetesp/sword.png");
    private static final Identifier SHIELD_RIGHT_TEXTURE = Identifier.of("client", "textures/visuals/masks/freetargetesp/shieldright.png");
    private static final Identifier SHIELD_DOWN_TEXTURE = Identifier.of("client", "textures/visuals/masks/freetargetesp/shielddown.png");
    private static final Identifier SHIELD_LEFT_TEXTURE = Identifier.of("client", "textures/visuals/masks/freetargetesp/shieldleft.png");
    private static final Identifier PENTAGRAM_OUTER_TEXTURE = Identifier.of("client", "textures/visuals/pentagram_circle1.png");
    private static final Identifier PENTAGRAM_INNER_TEXTURE = Identifier.of("client", "textures/visuals/pentagram_circle2.png");
    private static final Identifier EMBLEM_RING_ARROWS = Identifier.of("client", "textures/visuals/targetesps/targetesp1.jpg");
    private static final Identifier EMBLEM_FRAME = Identifier.of("client", "textures/visuals/targetesps/targetesp2.jpg");
    private static final Identifier EMBLEM_CHEVRON_RING = Identifier.of("client", "textures/visuals/targetesps/targetesp3.png");
    private static final Identifier EMBLEM_STAR = Identifier.of("client", "textures/visuals/targetesps/davidstar.png");
    private static final Identifier EMBLEM_FLAG = Identifier.of("client", "textures/visuals/targetesps/israel.png");
    private static final float[] COS_TABLE = new float[361];
    private static final float[] SIN_TABLE = new float[361];
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
    private static final long START_TIME_MS;
    private static final long ATTACK_MEMORY_MS = 1200L;
    private static final long SWITCH_RING_MS = 160L;
    private static final long LIGHTNING_XRAY_FADE_MS = 350L;
    private static final long SHIELD_BREAK_WINDOW_MS = 600L;
    private static final int MAX_FIREFLIES = 40;
    private static final int MAX_TRAIL_POINTS = 40;
    private static final int LIGHTNING_ARC_POINTS = 4;
    private static final int LIGHTNING_ARC_COUNT = 3;
    private static final int BOLT_SUBDIVISIONS = 4;
    private static final float LIGHTNING_FLICKER_RATE = 6.0F;
    private static final int INT_NEG_7713281 = -7713281;
    private float hitTintStrength;
    private float partialTick;
    private LivingEntity attackedTarget = null;
    private long lastAttackMs = 0L;
    private final Firefly[] fireflies = new Firefly[40];
    private Vec3d ringPos;
    private Vec3d switchRingPos;
    private float switchRingRadius;
    private float switchRingAlpha;
    private long switchRingStartMs;
    private static final int SWORD_COUNT = 8;
    private static final int SWORD_MESH_COLUMNS = 3;
    private static final int SWORD_MESH_ROWS = 8;
    private final Matrix4f swordPose = new Matrix4f();
    private final Matrix4f swordPoseMatrix = new Matrix4f();
    private static final int CHAIN_SEGMENTS = 64;
    private static final float CHAIN_WIDTH = 0.16F;
    private static final float CHAIN_TEXTURE_ASPECT = 4.6F;
    private static final float CHAIN_V_TOP = 0.39F;
    private static final float CHAIN_V_BOTTOM = 0.61F;
    private final Quaternionf ringRotation = new Quaternionf();
    private final Vector3f rotatedVertex = new Vector3f();
    private final Fragment[] fragments = new Fragment[8];
    private LivingEntity swordTarget = null;
    private int lastSwordHurtTime = 0;
    private long lastSwordUpdateMs = 0L;
    private final SwordSet swordSet;
    private float lightningTime;
    private long lastLightningNanos;
    private static final DoubleUnaryOperator STRONG_BACK_OUT;
    private static final DoubleUnaryOperator BACK_OUT;
    private static final DoubleUnaryOperator SINE_IN_OUT;
    private static final DoubleUnaryOperator CUBIC_IN_OUT;
    private final SwordSet firstChainAnimation;
    private final SwordSet secondChainAnimation;
    private final SwordSet discsAnimation;
    private final SwordSet waterRingAnimation;
    private final SwordSet bladesAppearAnimation;
    private final SwordSet bladesCrossAnimation;
    private final SwordSet shieldHalvesAnimation;
    private final SwordSet shieldBreakFirstAnimation;
    private final SwordSet shieldBreakSecondAnimation;
    private final SwordSet shieldBreakAnimation;
    private final SwordSet bladeSwayAnimation;
    private final SwordSet bladeSwayFollowAnimation;
    private final SwordSet bladeHitAnimation;
    private float classicSpinAngle;
    private LivingEntity renderedTarget;
    private boolean hasTarget;
    private TridentEntity tridentEntity;
    private LivingEntity projectileTarget;
    private long projectileHitMs;
    private float bladesScreenX;
    private float bladesScreenY;
    private final WarheadsRenderer warheadsRenderer;
    private final AuraGlowRenderer auraGlowRenderer;
    private final GhostRenderer ghostRenderer;
    private final GhostRenderer orbitGhostRenderer;
    private final CrystalsRenderer crystalsRenderer;
    public LivingEntity target;
    public Animation alpha;
    public Animation alpha_2;
    private final Animation fadeAnimation;
    private final long measuringTimeMs;
    private final Quaternionf cubeRotation;
    private final Vector3f cubeDirection;
    private float[] chainXs;
    private float[] chainYs;
    private float[] chainZs;
    private static final Vector3f UP;
    private static final RenderPipeline RING_FILL_PIPELINE;
    private static final RenderPipeline RING_LINE_PIPELINE;
    private static final RenderLayer RING_FILL_LAYER;
    private static final RenderLayer RING_LINE_LAYER;
    public static final RenderPipeline ROMB_ESP_PIPELINE;
    public static final Function<Identifier, RenderLayer> ROMB_ESP;
    private static final RenderPipeline SWORD_PIPELINE;
    private static final RenderPipeline SWORD_GLOW_PIPELINE;
    private static final Function<Identifier, RenderLayer> SWORD_LAYER;
    private static final Function<Identifier, RenderLayer> SWORD_GLOW_LAYER;
    private static final RenderPipeline PENTAGRAM_PIPELINE;
    private static final RenderPipeline PENTAGRAM_THROUGH_PIPELINE;
    private static final Function<Identifier, RenderLayer> PENTAGRAM_LAYER;
    private static final Function<Identifier, RenderLayer> PENTAGRAM_THROUGH_LAYER;
    private static final RenderPipeline TORUS_OCCLUDED_PIPELINE;
    private static final RenderPipeline TORUS_THROUGH_PIPELINE;
    private static final RenderLayer TORUS_OCCLUDED_LAYER;
    private static final RenderLayer TORUS_THROUGH_LAYER;

    public TargetEsp() {
        this.swordSet = new SwordSet(350, CUBIC_IN_OUT);
        this.lightningTime = 0.0F;
        this.lastLightningNanos = 0L;
        this.firstChainAnimation = new SwordSet(400, STRONG_BACK_OUT);
        this.secondChainAnimation = new SwordSet(400, STRONG_BACK_OUT);
        this.discsAnimation = new SwordSet(300, STRONG_BACK_OUT);
        this.waterRingAnimation = new SwordSet(300, STRONG_BACK_OUT);
        this.bladesAppearAnimation = new SwordSet(150, CUBIC_IN_OUT);
        this.bladesCrossAnimation = new SwordSet(150, CUBIC_IN_OUT);
        this.shieldHalvesAnimation = new SwordSet(250, CUBIC_IN_OUT);
        this.shieldBreakFirstAnimation = new SwordSet(250, CUBIC_IN_OUT);
        this.shieldBreakSecondAnimation = new SwordSet(250, CUBIC_IN_OUT);
        this.shieldBreakAnimation = new SwordSet(250, CUBIC_IN_OUT);
        this.bladeSwayAnimation = new SwordSet(350, CUBIC_IN_OUT);
        this.bladeSwayFollowAnimation = new SwordSet(350, CUBIC_IN_OUT);
        this.bladeHitAnimation = new SwordSet(250, BACK_OUT);
        this.classicSpinAngle = 0.0F;
        this.renderedTarget = null;
        this.hasTarget = false;
        this.tridentEntity = null;
        this.projectileTarget = null;
        this.projectileHitMs = 0L;
        this.bladesScreenX = 0.0F;
        this.bladesScreenY = 0.0F;
        this.warheadsRenderer = new WarheadsRenderer();
        this.auraGlowRenderer = new AuraGlowRenderer();
        this.ghostRenderer = new GhostRenderer();
        this.orbitGhostRenderer = new GhostRenderer();
        this.crystalsRenderer = new CrystalsRenderer();

        for (int i = 0; i < 8; i++) {
            this.fragments[i] = new Fragment();
        }

        for (int j = 0; j < 40; j++) {
            this.fireflies[j] = new Firefly(j);
        }

        this.target = null;
        this.alpha = new Animation();
        this.alpha_2 = new Animation();
        this.fadeAnimation = new Animation();
        this.measuringTimeMs = Util.getMeasuringTimeMs();
        this.cubeRotation = new Quaternionf();
        this.cubeDirection = new Vector3f();
        this.chainXs = new float[30];
        this.chainYs = new float[30];
        this.chainZs = new float[30];
    }

    public boolean isNewMode() {
        return this.type.is("Spotlight");
    }

    public boolean isClassicMode() {
        switch (this.type.getValue()) {
            case "Water Ring":
            case "Discs":
            case "Crossed Blades":
            case "Chains":
                return true;
        }

        return false;
    }

    public boolean isClassic3DMode() {
        return this.isClassicMode() && !this.type.is("Crossed Blades");
    }

    private int themeColor() {
        return this.tintedColor(0);
    }

    private int paletteColor(int i) {
        return switch (this.typeColor.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue(), i * 4L);
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.fade(i);
        };
    }

    private int tintedColor(int i) {
        return this.applyHitTint(this.paletteColor(i));
    }

    private int applyHitTint(int i) {
        return this.hitTintStrength > 0.0F
            ? ColorUtil.replAlpha(ColorUtil.overCol(i, this.hitColor.getValue(), this.hitTintStrength), ColorUtil.alpha(i))
            : i;
    }

    private int hitColorWithAlpha(int i) {
        return ColorUtil.replAlpha(this.hitColor.getValue(), i);
    }

    private float remainingHurtTicks(LivingEntity entity) {
        return this.colorOnHit.getValue() ? Math.max(0.0F, entity.hurtTime - this.partialTick) : 0.0F;
    }

    private boolean hasOwnHitColoring() {
        return this.isNewMode() || switch (this.type.getValue()) {
            case "Swords", "Lightning", "Halo", "Cubes", "Emblem", "Ghosts" -> true;
            default -> false;
        };
    }

    private float computeHitTint(LivingEntity entity) {
        return entity != null && !this.hasOwnHitColoring() ? (float)Math.sin(this.remainingHurtTicks(entity) * (Math.PI / 10)) : 0.0F;
    }

    private void resetSwords() {
        this.swordTarget = null;
        this.lastSwordHurtTime = 0;
        this.lastSwordUpdateMs = 0L;

        for (Fragment particle : this.fragments) {
            particle.initialized = false;
            particle.vx = particle.vy = particle.vz = 0.0;
            particle.roll = 0.0F;
            particle.pitch = 0.0F;
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.bufferAllocator.clear();
        this.resetState();
        this.attackedTarget = null;
        this.tridentEntity = null;
        this.projectileTarget = null;
        this.projectileHitMs = 0L;
        this.swordSet.setForward(false);
        this.lastLightningNanos = 0L;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        GlowSceneRenderer.getInstance().invalidate();
        this.resetState();
        this.attackedTarget = null;
        this.tridentEntity = null;
        this.projectileTarget = null;
        this.swordSet.setForward(false);
        this.lastLightningNanos = 0L;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.getTarget() instanceof LivingEntity livingEntity) {
            if (this.trackAttacked.getValue()) {
                this.attackedTarget = livingEntity;
                this.lastAttackMs = System.currentTimeMillis();
            }

            if (this.type.is("Missiles")) {
                this.warheadsRenderer.requestLaunch(livingEntity);
            }
        }
    }

    @EventHandler
    public void onTridentHit(EventTridentHit event) {
        if (this.attachToProjectiles.getValue()) {
            LivingEntity target = event.getTarget();
            if (target instanceof LivingEntity) {
                this.projectileTarget = target;
                this.projectileHitMs = System.currentTimeMillis();
                this.tridentEntity = null;
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (this.type.is("Crossed Blades")) {
            LivingEntity renderedTarget = this.renderedTarget;
            if (renderedTarget != null && mc.world != null && mc.player != null) {
                Vec3d vec = renderedTarget.getLerpedPos(event.getPartialTicks()).add(0.0, renderedTarget.getHeight() / 2.0 + 0.2, 0.0);
                boolean recentlyBrokeShield = this.recentlyBrokeShield(renderedTarget);
                this.bladesAppearAnimation.setForward(this.hasTarget);
                if (!this.bladesAppearAnimation.finished(false)) {
                    this.bladesCrossAnimation.setForward(this.bladesAppearAnimation.finished() && this.bladesAppearAnimation.isForward() && this.hasTarget);
                    if (this.bladeSwayAnimation.finished()) {
                        this.bladeSwayAnimation.setForward(!this.bladeSwayAnimation.isForward());
                    }

                    this.bladeSwayFollowAnimation.setForward(this.bladeSwayAnimation.isForward());
                    this.bladeHitAnimation.setForward(this.hasTarget && renderedTarget.hurtTime >= 5);
                    this.shieldBreakAnimation.setForward(this.hasTarget && recentlyBrokeShield);
                    this.shieldBreakFirstAnimation.setForward(this.shieldBreakAnimation.finished() && this.shieldBreakAnimation.isForward());
                    this.shieldBreakSecondAnimation.setForward(this.shieldBreakFirstAnimation.finished() && this.shieldBreakFirstAnimation.isForward());
                    this.shieldHalvesAnimation.setForward(this.shieldBreakSecondAnimation.finished() && this.shieldBreakSecondAnimation.isForward() || this.hasTarget && !recentlyBrokeShield);
                    if (ProjectionUtil.isInFrontOfCamera(vec)) {
                        Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(vec);
                        if (worldSpaceToScreenSpace.z > 0.0 && worldSpaceToScreenSpace.z < 1.0 && Double.isFinite(worldSpaceToScreenSpace.x) && Double.isFinite(worldSpaceToScreenSpace.y)) {
                            this.bladesScreenX = (float)worldSpaceToScreenSpace.x;
                            this.bladesScreenY = (float)worldSpaceToScreenSpace.y;
                            float bladesAppearAnimation = this.bladesAppearAnimation.get();
                            float bladesCrossAnimation = this.bladesCrossAnimation.get();
                            float bladeHitAnimation = this.bladeHitAnimation.get();
                            float shieldBreakAnimation = this.shieldBreakAnimation.get();
                            float f5 = this.shieldBreakSecondAnimation.get();
                            float bladeSwayAnimation = this.bladeSwayAnimation.get();
                            float shieldHalvesAnimation = this.shieldHalvesAnimation.get();
                            float f8 = (float)Math.sin(this.remainingHurtTicks(renderedTarget) * (Math.PI / 10));
                            int i = ColorUtil.overCol(this.paletteColor(0), this.hitColor.getValue(), f8);
                            int i2 = ColorUtil.overCol(this.paletteColor(180), this.hitColor.getValue(), f8);
                            int i3 = ColorUtil.replAlpha(i, bladesAppearAnimation);
                            int i4 = ColorUtil.replAlpha(i2, bladesAppearAnimation);
                            float f9 = 50.0F;
                            float f10 = -45.0F + 45.0F * bladesCrossAnimation - 2.5F + 5.0F * bladeSwayAnimation + 15.0F * bladeHitAnimation - 25.0F * shieldBreakAnimation;
                            float f11 = -f9 + f9 / 2.0F * bladesCrossAnimation + 5.0F * bladeHitAnimation - 35.0F * shieldBreakAnimation + 35.0F * f5;
                            this.drawScreenSprite(BLADE_TEXTURE, f11, f11, f9, f10, i3);
                            float f12 = 315.0F - 45.0F * bladesCrossAnimation + 2.5F - 5.0F * bladeSwayAnimation - 15.0F * bladeHitAnimation + 25.0F * shieldBreakAnimation;
                            float f13 = -f9 / 2.0F * bladesCrossAnimation - 5.0F * bladeHitAnimation + 35.0F * shieldBreakAnimation - 35.0F * f5;
                            this.drawScreenSprite(BLADE_TEXTURE, f13, f13, f9, f12, i4);
                            if (this.shieldBreakAnimation.isForward()) {
                                int i5 = ColorUtil.replAlpha(i2, bladesAppearAnimation * (1.0F - shieldHalvesAnimation));
                                float f14 = -f9 / 2.0F + f9 / 2.0F * shieldHalvesAnimation;
                                this.drawScreenSprite(SHIELD_RIGHT_TEXTURE, f14, -f9 / 2.0F, f9, 0.0F, i5);
                                float f15 = -f9 / 2.0F + f9 / 2.0F * shieldHalvesAnimation;
                                this.drawScreenSprite(SHIELD_DOWN_TEXTURE, -f9 / 2.0F, f15, f9, 0.0F, i5);
                                float f16 = -f9 / 2.0F - f9 / 2.0F * shieldHalvesAnimation;
                                this.drawScreenSprite(SHIELD_LEFT_TEXTURE, f16, -f9 / 2.0F, f9, 0.0F, i5);
                            }

                            int i6 = ColorUtil.replAlpha(i, bladesCrossAnimation * bladesAppearAnimation * 0.5F);
                            this.drawScreenSprite(GLOW_TEXTURE, -f9 * 1.5F, -f9 * 1.5F, f9 * 3.0F, 0.0F, i6);
                        }
                    }
                }
            }
        }
    }

    private LivingEntity selectTarget() {
        if (AttackAura.target != null && AttackAura.target.isAlive() && !AttackAura.target.isRemoved()) {
            return AttackAura.target;
        } else if (this.trackAttacked.getValue()
            && this.attackedTarget != null
            && this.attackedTarget.isAlive()
            && !this.attackedTarget.isRemoved()
            && System.currentTimeMillis() - this.lastAttackMs < ATTACK_MEMORY_MS) {
            return this.attackedTarget;
        } else {
            return this.attachToProjectiles.getValue()
                    && this.projectileTarget != null
                    && this.projectileTarget.isAlive()
                    && !this.projectileTarget.isRemoved()
                    && System.currentTimeMillis() - this.projectileHitMs < 1500L
                ? this.projectileTarget
                : null;
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.world != null && mc.player != null) {
            this.alpha.update();
            LivingEntity target = this.selectTarget();
            if (target != null && this.onlyOnAim.getValue() && !this.isAimedAt(target)) {
                target = null;
            }

            long measuringTimeMs = Util.getMeasuringTimeMs();
            float tickDelta = event.getTickDelta();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            List<String> pickedValues = this.type.pickedValues();
            if (target != null) {
                if (target != this.target) {
                    if (this.target != null
                        && this.ringPos != null
                        && this.alpha.get() > 0.01F
                        && !this.onlyOnAim.getValue()
                        && (pickedValues.size() != 1 || !this.type.is("Crossed Blades"))) {
                        this.switchRingPos = this.ringPos;
                        this.switchRingRadius = (this.target.getWidth() * 0.5F + 0.2F) * this.espSize.getValue();
                        this.switchRingAlpha = this.alpha.get();
                        this.switchRingStartMs = measuringTimeMs;
                    }

                    this.alpha.set(Math.min(this.alpha.get(), 0.45F));
                    this.resetTargetEffects();
                    this.target = target;
                }

                this.ringPos = this.target.getLerpedPos(tickDelta).add(0.0, this.target.getHeight() * 0.5, 0.0);
            }

            this.hasTarget = target != null;
            if (target != null) {
                this.renderedTarget = target;
            }

            int i = this.hasTarget ? 1 : 0;
            if (this.alpha.getToValue() != i) {
                this.alpha.animate(i, 0.15F, Easings.SINE_OUT);
            }

            float alpha = this.alpha.get();
            if (i == 0 && alpha <= 0.001F && this.target != null) {
                this.target = null;
                this.ringPos = null;
                this.resetTargetEffects();
                this.warheadsRenderer.clear();
            }

            GlowSceneRenderer glowSceneRenderer = null;
            if (this.shaderGlow.getValue() && alpha > 0.001F && this.target != null) {
                glowSceneRenderer = GlowSceneRenderer.getInstance();
                glowSceneRenderer.captureBefore();
            }

            this.partialTick = tickDelta;
            Immediate immediate = this.immediate;
            float f2 = this.updateDistanceScale(measuringTimeMs, tickDelta) * this.espSize.getValue();
            if (!pickedValues.contains("Ghosts") && !pickedValues.contains("Ghost Ring")) {
                this.renderSwitchRing(event.getMatrixStack(), immediate, cameraPos, measuringTimeMs);
            } else {
                this.switchRingPos = null;
            }

            try {
                for (String text : pickedValues) {
                    if (pickedValues.size() > 1) {
                        this.type.pretend(text);
                    }

                    this.hitTintStrength = this.computeHitTint(this.target);
                    this.renderEffect(event, immediate, alpha, f2, cameraPos);
                }
            } finally {
                this.hitTintStrength = 0.0F;
                this.type.pretend(null);
            }

            immediate.draw();
            if (glowSceneRenderer != null) {
                glowSceneRenderer.finish(this.themeColor(), this.glowRadius.getValue(), this.glowStrength.getValue(), 1.2F, 1.0F);
            }
        }
    }

    private void resetState() {
        this.target = null;
        this.renderedTarget = null;
        this.hasTarget = false;
        this.ringPos = null;
        this.switchRingPos = null;
        this.alpha.set(0.0);
        this.bladesAppearAnimation.reset();
        this.bladesCrossAnimation.reset();
        this.firstChainAnimation.reset();
        this.secondChainAnimation.reset();
        this.discsAnimation.reset();
        this.waterRingAnimation.reset();
        this.resetTargetEffects();
        this.warheadsRenderer.clear();
        this.crystalsRenderer.clear();
    }

    private void resetTargetEffects() {
        this.lastDistanceUpdateMs = 0L;
        this.hitTintStrength = 0.0F;
        this.alpha_2.set(0.0);
        this.fadeAnimation.set(0.0);
        this.bladeHitAnimation.reset();
        this.shieldBreakAnimation.reset();
        this.shieldBreakFirstAnimation.reset();
        this.shieldBreakSecondAnimation.reset();
        this.shieldHalvesAnimation.reset();
        this.resetSwords();
        this.ghostRenderer.reset();
        this.orbitGhostRenderer.reset();

        for (Firefly helper : this.fireflies) {
            helper.trailCount = 0;
        }
    }

    private float updateDistanceScale(long lastDistanceUpdateMs, float deltaTicks) {
        if (this.target == null) {
            return 1.0F;
        } else {
            float distanceTo = (float)mc.player.getLerpedPos(deltaTicks).distanceTo(this.target.getLerpedPos(deltaTicks));
            if (this.lastDistanceUpdateMs == 0L) {
                this.smoothedDistance = distanceTo;
            }

            float f2 = Math.clamp((float)(lastDistanceUpdateMs - this.lastDistanceUpdateMs) / 1000.0F, 0.0F, 0.1F);
            this.lastDistanceUpdateMs = lastDistanceUpdateMs;
            this.smoothedDistance = this.smoothedDistance + (distanceTo - this.smoothedDistance) * (1.0F - (float)Math.exp(-5.0F * f2));
            return 1.0F + Math.clamp((distanceTo - this.smoothedDistance) * 0.08F, -0.25F, 0.25F);
        }
    }

    private void renderSwitchRing(MatrixStack matrices, Immediate immediate, Vec3d vec, long l) {
        if (this.switchRingPos != null) {
            float f = (float)(l - this.switchRingStartMs) / 160.0F;
            if (!(f >= 1.0F) && !this.onlyOnAim.getValue()) {
                Vec3d vec2 = this.switchRingPos.subtract(vec);
                float f2 = this.switchRingRadius * (1.0F + 0.15F * f);
                float f3 = f2 * 0.92F;
                float f4 = 1.0F - f;
                int argb = ColorUtil.multAlpha(this.paletteColor(0), 0.55F * this.switchRingAlpha * f4 * f4);
                VertexConsumer buffer = immediate.getBuffer(TORUS_OCCLUDED_LAYER);
                Matrix4f positionMatrix = matrices.peek().getPositionMatrix();

                for (int b = 0; b < 360; b += 10) {
                    int i = b + 10;
                    buffer.vertex(positionMatrix, (float)vec2.x + COS_TABLE[b] * f3, (float)vec2.y, (float)vec2.z + SIN_TABLE[b] * f3)
                        .color(argb);
                    buffer.vertex(positionMatrix, (float)vec2.x + COS_TABLE[b] * f2, (float)vec2.y, (float)vec2.z + SIN_TABLE[b] * f2)
                        .color(argb);
                    buffer.vertex(positionMatrix, (float)vec2.x + COS_TABLE[i] * f2, (float)vec2.y, (float)vec2.z + SIN_TABLE[i] * f2)
                        .color(argb);
                    buffer.vertex(positionMatrix, (float)vec2.x + COS_TABLE[i] * f3, (float)vec2.y, (float)vec2.z + SIN_TABLE[i] * f3)
                        .color(argb);
                }
            } else {
                this.switchRingPos = null;
            }
        }
    }

    private void renderEffect(EventRender3D event, Immediate immediate, float f, float x, Vec3d vec) {
        if (this.isClassicMode()) {
            this.renderClassic(event, immediate, x, vec);
        } else if (f > 0.001F && this.target != null) {
            Vec3d lerpedPos = this.target.getLerpedPos(event.getTickDelta());
            double x2 = lerpedPos.x - vec.x;
            double y = lerpedPos.y - vec.y + this.target.getHeight() / 2.0;
            double z = lerpedPos.z - vec.z;
            MatrixStack matrixStack = event.getMatrixStack();
            matrixStack.push();
            matrixStack.translate(x2, y, z);
            matrixStack.scale(x, x, x);
            matrixStack.translate(-x2, -y, -z);
            switch (this.type.getValue()) {
                case "Ghost Ring" -> {
                    this.ghostRenderer
                        .render(
                            matrixStack,
                            immediate,
                            this.target,
                            true,
                            GhostRenderer.Type.LOOP,
                            Math.round(this.ghostRingCount.getValue()),
                            this.ghostRingRadius.getValue(),
                            this.ghostRingSpeed.getValue(),
                            1.0F,
                            this.ghostRingThickness.getValue(),
                            this.ghostRingGlow.getValue(),
                            this.ghostColor(0),
                            this.ghostColor(180),
                            f,
                            event.getTickDelta(),
                            this.glowThroughWalls.getValue()
                        );
                }
                case "Crystals" -> {
                    this.crystalsRenderer
                        .render(
                            matrixStack,
                            immediate,
                            this.target,
                            Math.round(this.crystalCount.getValue()),
                            this.crystalSize.getValue(),
                            this.crystalSpeed.getValue(),
                            this.crystalSpread.getValue(),
                            this.crystalThroughWalls.getValue(),
                            this.themeColor(),
                            this.tintedColor(180),
                            f,
                            event.getTickDelta()
                        );
                }
                case "Swords" -> this.renderSwords(event, immediate, this.target, f);
                case "Lightning" -> this.renderLightning(event, this.target, f);
                case "Orbit Ring" -> {
                    this.auraGlowRenderer
                        .renderOrbitRing(
                            matrixStack,
                            immediate,
                            this.target,
                            this.donutRadius.getValue(),
                            this.donutSpeed.getValue(),
                            this.donutThickness.getValue(),
                            this.donutTilt.getValue(),
                            this.themeColor(),
                            this.tintedColor(180),
                            f,
                            event.getTickDelta(),
                            this.glowThroughWalls.getValue()
                        );
                }
                case "Missiles" -> {
                    this.warheadsRenderer
                        .render(
                            matrixStack,
                            immediate,
                            this.target,
                            this.warheadCount.getValue(),
                            this.warheadDistance.getValue(),
                            this.warheadSize.getValue(),
                            this.warheadSpin.getValue(),
                            this.warheadSpeed.getValue(),
                            this.warheadShards.getValue(),
                            this.warheadTint.getValue(),
                            this.themeColor(),
                            this.tintedColor(180),
                            f,
                            event.getTickDelta()
                        );
                }
                case "Pentagram" -> this.renderPentagram(event, immediate, this.target, f);
                case "Halo" -> this.renderHalo(event, immediate, f);
                case "Cubes" -> this.renderCubes(event, immediate, f);
                case "Spotlight" -> this.renderSpotlight(event, immediate, this.target, f);
                case "Emblem" -> this.renderEmblem(event, immediate, f);
                case "Ghosts" -> this.renderGhosts(event, immediate, f);
            }

            matrixStack.pop();
        }
    }

    private void renderGhosts(EventRender3D event, Immediate immediate, float f) {
        switch (this.ghostType.getValue()) {
            case "Scanner" -> {
                this.renderScanner(event, immediate, f);
                return;
            }
            case "Wings" -> {
                this.renderWings(event, immediate, f);
                return;
            }
            case "Fireflies" -> {
                this.renderFireflies(event, immediate, f);
                return;
            }
        }

        this.renderOrbitGhosts(event, immediate, f, this.ghostType.getValue());
    }

    private boolean isFireflyStyle() {
        return this.type.is("Ghosts") && this.ghostType.is("Fireflies");
    }

    private boolean isTrailGhostStyle() {
        return this.type.is("Ghosts") && (this.ghostType.is("Orbit") || this.ghostType.is("Spiral") || this.ghostType.is("Weave"));
    }

    private int ghostColor(int i) {
        int paletteColor = this.paletteColor(i);
        if (this.typeColor.is("Theme") && isNearlyGray(paletteColor)) {
            paletteColor = -7713281;
        }

        float f = (float)Math.sin(this.remainingHurtTicks(this.target) * (Math.PI / 10));
        return f > 0.0F ? ColorUtil.overCol(paletteColor, this.hitColor.getValue(), f) : paletteColor;
    }

    private static boolean isNearlyGray(int i) {
        int i2 = i >> 16 & 0xFF;
        int i3 = i >> 8 & 0xFF;
        int i4 = i & 0xFF;
        int i5 = Math.max(i2, Math.max(i3, i4));
        return i5 - Math.min(i2, Math.min(i3, i4)) <= i5 * 0.12F;
    }

    private void renderOrbitGhosts(EventRender3D event, Immediate immediate, float f, String text) {
        GhostRenderer.Type type = switch (text) {
            case "Spiral" -> GhostRenderer.Type.SPIRAL;
            case "Weave" -> GhostRenderer.Type.WEAVE;
            default -> GhostRenderer.Type.LOOP;
        };
        this.orbitGhostRenderer
            .render(
                event.getMatrixStack(),
                immediate,
                this.target,
                false,
                type,
                Math.round(this.ghostCount.getValue()),
                1.0F,
                this.orbitSpeed.getValue(),
                this.ghostTrail.getValue(),
                this.sizeGlowOFF.getValue(),
                this.sizeGlow.getValue(),
                this.ghostColor(0),
                this.ghostColor(180),
                f,
                event.getTickDelta(),
                this.glowThroughWalls.getValue()
            );
    }

    private void renderFireflies(EventRender3D event, Immediate immediate, float f) {
        int intValue = this.fireflyCount.getValue().intValue();
        if (intValue > 0) {
            double d = (System.currentTimeMillis() - START_TIME_MS) / 1000.0 * this.fireflySpeed.getValue().floatValue();
            Vec3d lerpedPos = this.target.getLerpedPos(event.getTickDelta());
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            float height = this.target.getHeight();
            double d2 = lerpedPos.y + height * 0.5;
            double d3 = this.fireflyRadius.getValue().floatValue() + this.target.getWidth() * 0.5;
            float fireflySize = this.fireflySize.getValue();
            int fireflyTrail = this.fireflyTrail.getValue().intValue();
            long currentTimeMillis = System.currentTimeMillis();
            Camera camera = mc.gameRenderer.getCamera();
            Quaternionf rotationDegrees = RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw());
            Quaternionf quaternionf = RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch());
            VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(PARTICLES_TEXTURE_2));
            MatrixStack matrixStack = event.getMatrixStack();
            float f3 = (float)Math.sin(this.remainingHurtTicks(this.target) * (Math.PI / 10));
            int hitColorWithAlpha = this.hitColorWithAlpha((int)(255.0F * f));

            for (int j = 0; j < intValue; j++) {
                Firefly helper = this.fireflies[j];
                double d4 = d * helper.speedMultiplier + helper.phase;
                double d5 = d3 * (0.7 + 0.3 * Math.sin(d4 * 0.55 + helper.radiusPhase));
                double d6 = lerpedPos.x + Math.cos(d4) * d5;
                double d7 = lerpedPos.z + Math.sin(d4) * d5;
                double d8 = d2 + Math.sin(d4 * 0.8 + helper.heightPhase) * height * 0.45 + Math.cos(d4) * d5 * helper.tilt;
                this.recordTrailPoint(helper, d6, d8, d7, currentTimeMillis, fireflyTrail);
                float f4 = 0.7F + 0.3F * (float)Math.sin(d * 5.0 + helper.phase * 4.0);
                int tintedColor = this.tintedColor(j * 360 / intValue);
                int i3 = ColorUtil.overCol(ColorUtil.multAlpha(tintedColor, f), hitColorWithAlpha, f3);
                if (fireflyTrail > 1 && helper.trailCount > 1) {
                    for (int k = 0; k < helper.trailCount; k++) {
                        float f5 = (float)(k + 1) / helper.trailCount;
                        int i4 = ColorUtil.replAlpha(i3, (int)(140.0F * f5 * f5 * f));
                        this.addFireflySprite(
                            matrixStack,
                            buffer,
                            rotationDegrees,
                            quaternionf,
                            helper.trailX[k] - cameraPos.x,
                            helper.trailY[k] - cameraPos.y,
                            helper.trailZ[k] - cameraPos.z,
                            fireflySize * 1.6F * (0.35F + 0.65F * f5),
                            i4
                        );
                    }
                }

                this.addFireflySprite(
                    matrixStack,
                    buffer,
                    rotationDegrees,
                    quaternionf,
                    d6 - cameraPos.x,
                    d8 - cameraPos.y,
                    d7 - cameraPos.z,
                    fireflySize * 2.2F,
                    ColorUtil.replAlpha(i3, (int)(255.0F * f * f4))
                );
            }
        }
    }

    private void recordTrailPoint(Firefly helper, double d, double d2, double d3, long lastSample, int i) {
        if (i <= 1) {
            helper.trailCount = 0;
        } else if (helper.trailCount > 0 && lastSample - helper.lastSample < 14L) {
            int i2 = helper.trailCount - 1;
            helper.trailX[i2] = d;
            helper.trailY[i2] = d2;
            helper.trailZ[i2] = d3;
        } else {
            helper.lastSample = lastSample;
            if (helper.trailCount < i) {
                helper.trailX[helper.trailCount] = d;
                helper.trailY[helper.trailCount] = d2;
                helper.trailZ[helper.trailCount] = d3;
                helper.trailCount++;
            } else {
                int i3 = helper.trailCount - 1;
                System.arraycopy(helper.trailX, 1, helper.trailX, 0, i3);
                System.arraycopy(helper.trailY, 1, helper.trailY, 0, i3);
                System.arraycopy(helper.trailZ, 1, helper.trailZ, 0, i3);
                helper.trailX[i3] = d;
                helper.trailY[i3] = d2;
                helper.trailZ[i3] = d3;
            }
        }
    }

    private void addFireflySprite(
        MatrixStack matrices,
        VertexConsumer vertexConsumer,
        Quaternionf quaternion,
        Quaternionf quaternion2,
        double x,
        double y,
        double z,
        float x2,
        int i
    ) {
        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(quaternion);
        matrices.multiply(quaternion2);
        matrices.scale(x2, x2, x2);
        int i2 = i >>> 24 & 0xFF;
        addLitQuad(vertexConsumer, matrices.peek().getPositionMatrix(), i, i, i, i, i2);
        matrices.pop();
    }

    private void renderScanner(EventRender3D event, Immediate immediate, float f) {
        Vec3d lerpedPos = this.target.getLerpedPos(event.getTickDelta());
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        float height = this.target.getHeight();
        float f2 = this.target.getWidth() * 0.95F + 0.55F;
        long currentTimeMillis = System.currentTimeMillis();
        float f3 = (float)Math.sin(this.remainingHurtTicks(this.target) * (Math.PI / 10));
        int hitColorWithAlpha = this.hitColorWithAlpha((int)(255.0F * f));
        int themeColor = this.themeColor();
        float orbitSpeed = this.orbitSpeed.getValue();
        MatrixStack matrixStack = event.getMatrixStack();
        matrixStack.push();
        matrixStack.translate(lerpedPos.x - cameraPos.x, lerpedPos.y - cameraPos.y, lerpedPos.z - cameraPos.z);
        Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
        VertexConsumer buffer = immediate.getBuffer(RING_FILL_LAYER);
        int b = 64;
        double d = (currentTimeMillis - START_TIME_MS) / 1000.0 * orbitSpeed * 2.5;

        for (int j = 0; j < b; j++) {
            double d2 = (Math.PI * 2) * j / b;
            double d3 = (Math.PI * 2) * (j + 1) / b;
            float x = (float)(Math.cos(d2) * f2);
            float z = (float)(Math.sin(d2) * f2);
            float x2 = (float)(Math.cos(d3) * f2);
            float z2 = (float)(Math.sin(d3) * f2);
            double d4 = Math.max(0.0, Math.cos(d2 - d));
            float f5 = (0.2F + 0.8F * (float)(d4 * d4 * d4)) * f;
            int argb = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.multBright(themeColor, 1.0F + (float)d4 * 1.5F), f5), hitColorWithAlpha, f3);
            buffer.vertex(positionMatrix, x, 0.02F, z).color(argb);
            buffer.vertex(positionMatrix, x2, 0.02F, z2).color(argb);
            buffer.vertex(positionMatrix, x2, 0.075F, z2).color(ColorUtil.replAlpha(argb, 0.35F));
            buffer.vertex(positionMatrix, x, 0.075F, z).color(ColorUtil.replAlpha(argb, 0.35F));
        }

        int b2 = 48;
        double d5 = (Math.sin((currentTimeMillis - START_TIME_MS) / 1000.0 * orbitSpeed * 1.6) * 0.5 + 0.5) * height;
        float f6 = f2 * 0.85F;

        for (int k = 0; k < b2; k++) {
            double d6 = (Math.PI * 2) * k / b2;
            double d7 = (Math.PI * 2) * (k + 1) / b2;
            float x3 = (float)(Math.cos(d6) * f6);
            float z3 = (float)(Math.sin(d6) * f6);
            float x4 = (float)(Math.cos(d7) * f6);
            float z4 = (float)(Math.sin(d7) * f6);
            int argb2 = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.multBright(themeColor, 0.8F), (int)(112.0F * f)), hitColorWithAlpha, f3);
            buffer.vertex(positionMatrix, x3, (float)d5, z3).color(argb2);
            buffer.vertex(positionMatrix, x4, (float)d5, z4).color(argb2);
            buffer.vertex(positionMatrix, x4, (float)d5 + 0.045F, z4).color(ColorUtil.replAlpha(argb2, 0.3F));
            buffer.vertex(positionMatrix, x3, (float)d5 + 0.045F, z3).color(ColorUtil.replAlpha(argb2, 0.3F));
        }

        matrixStack.pop();
    }

    private void renderWings(EventRender3D event, Immediate immediate, float f) {
        Vec3d lerpedPos = this.target.getLerpedPos(event.getTickDelta());
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        float height = this.target.getHeight();
        long currentTimeMillis = System.currentTimeMillis();
        float f2 = (float)Math.sin(this.remainingHurtTicks(this.target) * (Math.PI / 10));
        int hitColorWithAlpha = this.hitColorWithAlpha((int)(255.0F * f));
        double radians = Math.toRadians(this.target.getBodyYaw());
        double d = Math.sin((currentTimeMillis - START_TIME_MS) / 1000.0 * this.orbitSpeed.getValue().floatValue() * 3.0);
        Camera camera = mc.gameRenderer.getCamera();
        Quaternionf quaternion = RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw());
        Quaternionf rotationDegrees = RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch());
        VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(PARTICLES_TEXTURE_1));
        MatrixStack matrixStack = event.getMatrixStack();
        int b = 8;

        for (int b2 = -1; b2 <= 1; b2 += 2) {
            for (int j = 0; j < b; j++) {
                float f3 = 0.3F + j * 0.15F;
                double d2 = radians + b2 * (0.45F + j * 0.2F);
                double x = lerpedPos.x - cameraPos.x + Math.sin(d2) * f3;
                double z = lerpedPos.z - cameraPos.z - Math.cos(d2) * f3;
                double y = lerpedPos.y
                    - cameraPos.y
                    + height * 0.8F
                    + j * 0.035F
                    + d * 0.1F * ((float)j / b)
                    - j * j * 0.004F;
                float x2 = 0.09F * (1.0F - j / 10.0F);
                int tintedColor = this.tintedColor(b2 > 0 ? j * 24 : 180 + j * 24);
                int i3 = ColorUtil.overCol(ColorUtil.multAlpha(tintedColor, f * (1.0F - j / 11.0F)), hitColorWithAlpha, f2);
                matrixStack.push();
                matrixStack.translate(x, y, z);
                matrixStack.multiply(quaternion);
                matrixStack.multiply(rotationDegrees);
                matrixStack.scale(x2, x2, x2);
                addLitQuad(buffer, matrixStack.peek().getPositionMatrix(), i3, i3, i3, i3, i3 >>> 24 & 0xFF);
                matrixStack.pop();
            }
        }
    }

    private void renderEmblem(EventRender3D event, Immediate immediate, float f) {
        float remainingHurtTicks = this.remainingHurtTicks(this.target);
        float f3 = (float)Math.sin(remainingHurtTicks * (Math.PI / 10));
        this.fadeAnimation.update();
        if (f3 != this.fadeAnimation.getToValue()) {
            this.fadeAnimation.animate(f3, 0.09F, Easings.SINE_OUT);
        }

        float animation = this.fadeAnimation.get();
        int hitColorWithAlpha = this.hitColorWithAlpha((int)(255.0F * f));
        int i = ColorUtil.overCol(ColorUtil.multAlpha(this.tintedColor(0), f), hitColorWithAlpha, animation);
        int i2 = ColorUtil.overCol(ColorUtil.multAlpha(this.tintedColor(90), f), hitColorWithAlpha, animation);
        int i3 = ColorUtil.overCol(ColorUtil.multAlpha(this.tintedColor(180), f), hitColorWithAlpha, animation);
        int i4 = ColorUtil.overCol(ColorUtil.multAlpha(this.tintedColor(360), f), hitColorWithAlpha, animation);
        MatrixStack matrices = event.getMatrixStack();
        Identifier identifier = switch (this.typeImages.getValue()) {
            case "Corners" -> EMBLEM_CORNERS;
            case "Flag" -> EMBLEM_FLAG;
            case "Star" -> EMBLEM_STAR;
            case "Brackets" -> EMBLEM_BRACKETS;
            case "Frame" -> EMBLEM_FRAME;
            case "Rings" -> EMBLEM_RINGS;
            case "Chevron Ring" -> EMBLEM_CHEVRON_RING;
            case "Ring Arrows" -> EMBLEM_RING_ARROWS;
            default -> EMBLEM_CROSSHAIR;
        };
        VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(identifier));
        Vec3d lerpedPos = this.target.getLerpedPos(event.getTickDelta());
        double x = lerpedPos.x;
        double y = lerpedPos.y;
        double z = lerpedPos.z;
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        matrices.push();
        matrices.translate(x - cameraPos.x, y - cameraPos.y + this.target.getHeight() / 1.75F, z - cameraPos.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
        if (this.emblemMotion.is("Spin")) {
            float deg = (float)(
                (Util.getMeasuringTimeMs() - this.measuringTimeMs) / this.speed_2.getValue().doubleValue() * 180.0 % 360.0
            );
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(deg));
        }

        float x2 = this.size_2.getValue() * (0.92F + 0.08F * f + 0.12F * animation);
        matrices.scale(x2, x2, 1.0F);
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        addLitQuad(buffer, positionMatrix, i, i2, i3, i4, (int)(255.0F * f));
        matrices.pop();
    }

    private void renderHalo(EventRender3D event, Immediate immediate, float f) {
        float remainingHurtTicks = this.remainingHurtTicks(this.target);
        float f3 = (float)Math.sin(remainingHurtTicks * (Math.PI / 10));
        int hitColorWithAlpha = this.hitColorWithAlpha((int)(255.0F * f));
        double doubleValue = this.ringSpeed.getValue().doubleValue();
        double d = System.currentTimeMillis() % doubleValue;
        boolean flag2 = d > doubleValue / 2.0;
        double d2 = d / (doubleValue / 2.0);
        d2 = flag2 ? d2 - 1.0 : 1.0 - d2;
        double d3 = d2 < 0.5 ? 2.0 * d2 * d2 : 1.0 - Math.pow(-2.0 * d2 + 2.0, 2.0) / 2.0;
        float height = this.target.getHeight();
        double d4 = height / 1.7 * (d3 > 0.5 ? 1.0 - d3 : d3) * (flag2 ? -1 : 1) / 0.7;
        MatrixStack matrixStack = event.getMatrixStack();
        Vec3d lerpedPos = this.target.getLerpedPos(event.getTickDelta());
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        matrixStack.push();
        matrixStack.translate(lerpedPos.x - cameraPos.x, lerpedPos.y - cameraPos.y, lerpedPos.z - cameraPos.z);
        Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
        float f4 = this.target.getWidth() - 0.1F + 0.35F - 0.35F * f;
        float y = (float)(height * d3);
        float y2 = (float)(height * d3 + d4);
        VertexConsumer buffer = immediate.getBuffer(RING_FILL_LAYER);
        int i2 = (int)(120.0F * f);

        for (int j = 0; j < 360; j++) {
            int i3 = ColorUtil.overCol(ColorUtil.multAlpha(this.tintedColor(j), f), hitColorWithAlpha, f3);
            float x = COS_TABLE[j] * f4;
            float z = SIN_TABLE[j] * f4;
            float x2 = COS_TABLE[j + 1] * f4;
            float z2 = SIN_TABLE[j + 1] * f4;
            int argb = ColorUtil.replAlpha(i3, i2);
            int argb2 = ColorUtil.replAlpha(i3, i2);
            buffer.vertex(positionMatrix, x, y, z).color(argb);
            buffer.vertex(positionMatrix, x2, y, z2).color(argb2);
            buffer.vertex(positionMatrix, x2, y2, z2).color(ColorUtil.replAlpha(i3, 0));
            buffer.vertex(positionMatrix, x, y2, z).color(ColorUtil.replAlpha(i3, 0));
        }

        VertexConsumer buffer2 = immediate.getBuffer(RING_LINE_LAYER);
        int argb3 = ColorUtil.replAlpha(ColorUtil.overCol(ColorUtil.multBright(this.themeColor(), 0.7F), hitColorWithAlpha, f3), (int)(150.0F * f));

        for (int k = 0; k < 360; k++) {
            float x3 = COS_TABLE[k] * f4;
            float z3 = SIN_TABLE[k] * f4;
            float x4 = COS_TABLE[k + 1] * f4;
            float z4 = SIN_TABLE[k + 1] * f4;
            buffer2.vertex(positionMatrix, x3, y, z3).color(argb3);
            buffer2.vertex(positionMatrix, x4, y, z4).color(argb3);
        }

        matrixStack.pop();
    }

    private void renderCubes(EventRender3D event, Immediate immediate, float f) {
        float remainingHurtTicks = this.remainingHurtTicks(this.target);
        float f3 = (float)Math.sin(remainingHurtTicks * (Math.PI / 10));
        this.alpha_2.update();
        this.alpha_2.animate(f3, 0.1F, Easings.SINE_OUT);
        int hitColorWithAlpha = this.hitColorWithAlpha((int)(255.0F * f));
        int i2 = ColorUtil.overCol(ColorUtil.multAlpha(this.themeColor(), f), hitColorWithAlpha, this.alpha_2.get());
        MatrixStack matrixStack = event.getMatrixStack();
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d lerpedPos = this.target.getLerpedPos(event.getTickDelta());
        float f4 = (float)Math.cos(System.currentTimeMillis() / 2000.0) * 360.0F + this.alpha_2.get() * 20.0F;
        int b = 12;
        float f5 = this.target.getWidth() * 1.5F;
        float f6 = (1.0F - 0.3F * this.alpha_2.get()) * f;
        int i3 = 360 / b;
        if (this.chainXs.length < i3) {
            this.chainXs = new float[i3];
            this.chainYs = new float[i3];
            this.chainZs = new float[i3];
        }

        float f7 = 0.70000005F;

        for (int j = 0; j < i3; j++) {
            int i4 = j * b;
            float f8 = (float)(Math.sin((float)Math.toRadians(i4 + f4)) * f5 * f7);
            float f9 = (float)(Math.cos((float)Math.toRadians(i4 + f4)) * f5 * f7);
            this.chainXs[j] = (float)(lerpedPos.x + f8);
            this.chainYs[j] = (float)(lerpedPos.y + this.target.getHeight() * Math.abs(MathUtil.sin(i4)));
            this.chainZs[j] = (float)(lerpedPos.z + f9);
        }

        Camera camera = mc.gameRenderer.getCamera();
        Quaternionf rotation = camera.getRotation();
        int i5 = ColorUtil.multAlpha(i2, 0.3F);
        int i6 = (int)(f * 0.35F * 255.0F);
        VertexConsumer buffer = immediate.getBuffer(ROMB_ESP.apply(PARTICLES_TEXTURE_1));

        for (int k = 0; k < i3; k++) {
            matrixStack.push();
            matrixStack.translate(this.chainXs[k] - cameraPos.x, this.chainYs[k] - cameraPos.y, this.chainZs[k] - cameraPos.z);
            matrixStack.multiply(rotation);
            float x = 0.6F * f6;
            matrixStack.scale(x, x, x);
            addLitQuad(buffer, matrixStack.peek().getPositionMatrix(), i5, i5, i5, i5, i6);
            matrixStack.pop();
        }

        int argb = ColorUtil.replAlpha(i2, (int)(f * 0.2F * 255.0F));
        float f10 = 0.06F * f6;
        VertexConsumer vertexConsumer = immediate.getBuffer(RING_FILL_LAYER);

        for (int l = 0; l < i3; l++) {
            this.cubeDirection
                .set(
                    (float)(lerpedPos.x - this.chainXs[l]),
                    (float)(lerpedPos.y - this.chainYs[l]),
                    (float)(lerpedPos.z - this.chainZs[l])
                )
                .normalize();
            matrixStack.push();
            matrixStack.translate(this.chainXs[l] - cameraPos.x, this.chainYs[l] - cameraPos.y, this.chainZs[l] - cameraPos.z);
            matrixStack.multiply(this.cubeRotation.rotationTo(UP, this.cubeDirection));
            addCubeFaces(vertexConsumer, matrixStack.peek().getPositionMatrix(), f10, argb);
            matrixStack.pop();
        }

        int argb2 = ColorUtil.replAlpha(i2, (int)(f * 255.0F));
        VertexConsumer buffer3 = immediate.getBuffer(RING_LINE_LAYER);

        for (int m = 0; m < i3; m++) {
            this.cubeDirection
                .set(
                    (float)(lerpedPos.x - this.chainXs[m]),
                    (float)(lerpedPos.y - this.chainYs[m]),
                    (float)(lerpedPos.z - this.chainZs[m])
                )
                .normalize();
            matrixStack.push();
            matrixStack.translate(this.chainXs[m] - cameraPos.x, this.chainYs[m] - cameraPos.y, this.chainZs[m] - cameraPos.z);
            matrixStack.multiply(this.cubeRotation.rotationTo(UP, this.cubeDirection));
            addCubeEdges(buffer3, matrixStack.peek().getPositionMatrix(), f10, argb2);
            matrixStack.pop();
        }
    }

    private static void addRadialGlow(VertexConsumer vertexConsumer, Matrix4f matrix, float f, int i, int i2) {
        if (i2 > 0) {
            int b = 48;

            for (int j = 0; j < b; j++) {
                int i3 = (int)((float)j / b * 360.0F) % 360;
                int i4 = (int)((float)(j + 1) / b * 360.0F) % 360;
                vertexConsumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(ColorUtil.replAlpha(i, i2));
                vertexConsumer.vertex(matrix, COS_TABLE[i3] * f, 0.0F, SIN_TABLE[i3] * f).color(ColorUtil.replAlpha(i, 0));
                vertexConsumer.vertex(matrix, COS_TABLE[i4] * f, 0.0F, SIN_TABLE[i4] * f).color(ColorUtil.replAlpha(i, 0));
                vertexConsumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(ColorUtil.replAlpha(i, i2));
            }
        }
    }

    private void renderLightning(EventRender3D event, LivingEntity entity, float f) {
        long nanoTime = System.nanoTime();
        float f2 = this.lastLightningNanos == 0L ? 0.016666668F : Math.min((float)(nanoTime - this.lastLightningNanos) / 1.0E9F, 0.05F);
        this.lastLightningNanos = nanoTime;
        this.lightningTime += f2;
        this.swordSet.setForward(this.isOccluded(entity));
        float f3 = this.lightningThroughWalls.getValue() ? this.swordSet.get() : 0.0F;
        float remainingHurtTicks = this.remainingHurtTicks(entity);
        float f5 = (float)Math.sin(remainingHurtTicks * (float) (Math.PI / 10));
        this.drawLightningPass(event, entity, f, f5, 1.0F, false);
        if (f3 > 0.01F) {
            this.drawLightningPass(event, entity, f, f5, f3, true);
        }
    }

    private void drawLightningPass(EventRender3D event, LivingEntity entity, float f, float f2, float f3, boolean flag2) {
        BufferBuilder beginLines = LightningRenderer.beginLines();
        this.addLightningArcs(event, beginLines, entity, f, f2, f3);
        BuiltBuffer endNullable = beginLines.endNullable();
        if (endNullable != null) {
            if (flag2) {
                LightningRenderer.drawXrayLines(endNullable);
            } else {
                LightningRenderer.drawLines(endNullable);
            }
        }
    }

    private boolean isOccluded(LivingEntity entity) {
        if (entity.isTouchingWater()) {
            return true;
        } else {
            Camera camera = mc.gameRenderer.getCamera();
            return mc.world
                    .raycast(new RaycastContext(camera.getCameraPos(), entity.getEyePos(), ShapeType.COLLIDER, FluidHandling.NONE, mc.player))
                    .getType()
                != Type.MISS;
        }
    }

    private void addLightningArcs(EventRender3D event, BufferBuilder bufferBuilder, LivingEntity entity, float f, float f2, float f3) {
        int themeColor = this.themeColor();
        float f4 = themeColor >>> 24 & 0xFF;
        int i2 = ColorUtil.overCol(themeColor, this.hitColor.getValue(), f2) & 16777215;
        float f5 = f4 * f * f3;
        float f6 = entity.getWidth() * 0.75F + 0.16F;
        float height = entity.getHeight();
        Vec3d vec = entity.getLerpedPos(event.getTickDelta()).subtract(mc.gameRenderer.getCamera().getCameraPos());
        MatrixStack matrixStack = event.getMatrixStack();
        matrixStack.push();
        matrixStack.translate(vec.x, vec.y, vec.z);
        Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
        float lightningTime = this.lightningTime;
        int i3 = (int)(lightningTime * 6.0F);
        float f8 = lightningTime * 6.0F - i3;

        for (int j = 0; j < 3; j++) {
            float f9 = lightningTime * 1.3F + j / 3.0F;
            int i4 = (int)Math.floor(f9);
            float f10 = f9 - i4;
            float f11 = MathHelper.clamp(f10 / 0.08F, 0.0F, 1.0F);
            float f12 = 1.0F - MathHelper.clamp((f10 - 0.42F) / 0.3F, 0.0F, 1.0F);
            float f13 = f11 * f12 * MathHelper.clamp(0.55F + 0.45F * lightningNoise(j, 900, i3 * 4), 0.0F, 1.0F);
            if (!(f13 <= 0.01F)) {
                float f14 = height * 0.16F * (float)Math.sin(lightningTime * 1.7F + j * 2.1F);
                float f15 = lightningNoise(j, 11, i4) * (float) Math.PI;
                float f16 = 0.6F + 0.5F * Math.abs(lightningNoise(j, 12, i4));
                float f17 = lightningNoise(j, 13, i4) >= 0.0F ? 1.0F : -1.0F;
                float f18 = height * (0.85F + 0.05F * lightningNoise(j, 14, i4));
                float f19 = height * 0.67F;
                float f20 = f6 * (1.0F + 0.12F * lightningNoise(j, 15, i4));
                float f21 = lightningTime * 0.9F;
                float f22 = 0.0F;
                float f23 = 0.0F;
                float f24 = 0.0F;

                for (int k = 0; k < 4; k++) {
                    float f25 = k / 3.0F;
                    float f26 = f15 + f21 + f17 * f16 * (float) (Math.PI * 2) * f25;
                    float f27 = (float)(Math.cos(f26) * f20);
                    float f28 = (float)(Math.sin(f26) * f20);
                    float f29 = f18 - f19 * f25 + f14;
                    if (k > 0) {
                        int i5 = (j * 131 + k) * 17 + i4 * 101 | 1;
                        addBoltSegment(
                            positionMatrix,
                            bufferBuilder,
                            f22,
                            f23,
                            f24,
                            f27,
                            f29,
                            f28,
                            22.0F,
                            0.4F,
                            i2,
                            f5,
                            i5,
                            i3,
                            f8,
                            f13,
                            f
                        );
                        addBoltSegment(
                            positionMatrix,
                            bufferBuilder,
                            f22,
                            f23,
                            f24,
                            f27,
                            f29,
                            f28,
                            10.0F,
                            1.0F,
                            i2,
                            f5,
                            i5,
                            i3,
                            f8,
                            f13,
                            f
                        );
                        addBoltSegment(
                            positionMatrix,
                            bufferBuilder,
                            f22,
                            f23,
                            f24,
                            f27,
                            f29,
                            f28,
                            9.0F,
                            1.0F,
                            i2,
                            f5,
                            i5,
                            i3,
                            f8,
                            f13,
                            f
                        );
                    }

                    f22 = f27;
                    f23 = f29;
                    f24 = f28;
                }
            }
        }

        matrixStack.pop();
    }

    private static void addBoltSegment(
        Matrix4f matrix4f,
        BufferBuilder bufferBuilder,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float f7,
        float f8,
        int i,
        float f9,
        int i2,
        int i3,
        float f10,
        float f11,
        float f12
    ) {
        float width = f7 * f11 * f12;
        float f14 = Math.min(1.0F, f11 * f8) * f9;
        addJaggedSegment(matrix4f, bufferBuilder, f, f2, f3, f4, f5, f6, 4, width, i, f14, f14, i2, 0, i3, f10);
    }

    private static void addJaggedSegment(
        Matrix4f matrix,
        BufferBuilder bufferBuilder,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        int i,
        float width,
        int i2,
        float f8,
        float f9,
        int i3,
        int i4,
        int i5,
        float f10
    ) {
        float f11 = f4 - f;
        float f12 = f5 - f2;
        float f13 = f6 - f3;
        float f14 = (float)Math.sqrt(f11 * f11 + f12 * f12 + f13 * f13);
        if (i > 0 && !(f14 < 1.0E-4F)) {
            float f15 = f11 / f14;
            float f16 = f12 / f14;
            float f17 = f13 / f14;
            boolean flag2 = Math.abs(f16) >= 0.9F;
            float f18 = flag2 ? 1.0F : 0.0F;
            float f19 = flag2 ? 0.0F : 1.0F;
            float f20 = -f17 * f19;
            float f21 = f17 * f18;
            float f22 = f15 * f19 - f16 * f18;
            float f23 = (float)Math.sqrt(f20 * f20 + f21 * f21 + f22 * f22);
            if (f23 < 1.0E-5F) {
                f23 = 1.0F;
            }

            f20 /= f23;
            f21 /= f23;
            f22 /= f23;
            float f24 = f16 * f22 - f17 * f21;
            float f25 = f17 * f20 - f15 * f22;
            float f26 = f15 * f21 - f16 * f20;
            float f27 = smoothLightningNoise(i3, 0, i5, f10);
            float f28 = smoothLightningNoise(i3, 1, i5, f10);
            float f29 = f14 * 0.3F;
            float f30 = (f + f4) * 0.5F + (f20 * f27 + f24 * f28) * f29;
            float f31 = (f2 + f5) * 0.5F + (f21 * f27 + f25 * f28) * f29;
            float f32 = (f3 + f6) * 0.5F + (f22 * f27 + f26 * f28) * f29;
            float f33 = (f8 + f9) * 0.5F;
            addJaggedSegment(
                matrix, bufferBuilder, f, f2, f3, f30, f31, f32, i - 1, width, i2, f8, f33, i3 * 2 + 7, i4, i5, f10
            );
            addJaggedSegment(
                matrix, bufferBuilder, f30, f31, f32, f4, f5, f6, i - 1, width, i2, f33, f9, i3 * 2 + 9, i4, i5, f10
            );
            if (i4 < 2 && i >= 2 && smoothLightningNoise(i3, 2, i5, f10) > 0.45F) {
                float f34 = smoothLightningNoise(i3, 3, i5, f10);
                float f35 = smoothLightningNoise(i3, 4, i5, f10);
                float f36 = f15 * 0.4F + f20 * f34 + f24 * f35;
                float f37 = f16 * 0.4F + f21 * f34 + f25 * f35;
                float f38 = f17 * 0.4F + f22 * f34 + f26 * f35;
                float f39 = (float)Math.sqrt(f36 * f36 + f37 * f37 + f38 * f38);
                if (f39 < 1.0E-5F) {
                    f39 = 1.0F;
                }

                float f40 = f14 * 0.75F;
                float f41 = f30 + f36 / f39 * f40;
                float f42 = f31 + f37 / f39 * f40;
                float f43 = f32 + f38 / f39 * f40;
                addJaggedSegment(
                    matrix,
                    bufferBuilder,
                    f30,
                    f31,
                    f32,
                    f41,
                    f42,
                    f43,
                    Math.min(i - 1, 3),
                    width * 0.55F,
                    i2,
                    f33 * 0.7F,
                    0.0F,
                    i3 * 3 + 13,
                    i4 + 1,
                    i5,
                    f10
                );
            }
        } else {
            addLineSegment(matrix, bufferBuilder, f, f2, f3, f4, f5, f6, width, i2, f8, f9);
        }
    }

    private static void addLineSegment(
        Matrix4f matrix,
        BufferBuilder bufferBuilder,
        float x,
        float y,
        float z,
        float x2,
        float y2,
        float z2,
        float width,
        int i,
        float f,
        float f2
    ) {
        float f3 = x2 - x;
        float f4 = y2 - y;
        float f5 = z2 - z;
        float f6 = (float)Math.sqrt(f3 * f3 + f4 * f4 + f5 * f5);
        if (!(f6 < 1.0E-5F)) {
            float x3 = f3 / f6;
            float y3 = f4 / f6;
            float z3 = f5 / f6;
            bufferBuilder.vertex(matrix, x, y, z).color(withAlpha(i, f)).normal(x3, y3, z3).lineWidth(width);
            bufferBuilder.vertex(matrix, x2, y2, z2).color(withAlpha(i, f2)).normal(x3, y3, z3).lineWidth(width);
        }
    }

    private static int withAlpha(int i, float value) {
        int i2 = Math.round(MathHelper.clamp(value, 0.0F, 255.0F));
        return i2 << 24 | i & 16777215;
    }

    static float lightningNoise(int i, int i2, int i3) {
        int i4 = i * 374761393 + i2 * 668265263 + i3 * 1274126177;
        i4 = (i4 ^ i4 >>> 13) * 1274126177;
        i4 ^= i4 >>> 16;
        return (i4 & 65535) / 32768.0F - 1.0F;
    }

    private static float smoothLightningNoise(int i, int i2, int i3, float f) {
        float f2 = lightningNoise(i, i2, i3 * 4);
        float f3 = lightningNoise(i, i2, (i3 + 1) * 4);
        float f4 = f * f * (3.0F - 2.0F * f);
        return f2 + (f3 - f2) * f4;
    }

    private void renderSpotlight(EventRender3D event, Immediate immediate, LivingEntity entity, float f) {
        long currentTimeMillis = System.currentTimeMillis();
        float newSpeed = this.newSpeed.getValue();
        float f3 = (float)Math.sin(this.remainingHurtTicks(entity) * (Math.PI / 10));
        int i = ColorUtil.multAlpha(this.themeColor(), f);
        int hitColorWithAlpha = this.hitColorWithAlpha((int)(255.0F * f));
        int i3 = ColorUtil.overCol(i, hitColorWithAlpha, f3);
        MatrixStack matrixStack = event.getMatrixStack();
        Vec3d lerpedPos = entity.getLerpedPos(event.getTickDelta());
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        float width = entity.getWidth();
        float height = entity.getHeight();
        this.renderSpotlightBeam(event, immediate, matrixStack, lerpedPos, cameraPos, i3, width, height, f, newSpeed, currentTimeMillis);
    }

    private boolean isAimedAt(LivingEntity entity) {
        return mc.crosshairTarget instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() == entity;
    }

    private void renderSpotlightBeam(
        EventRender3D event,
        Immediate immediate,
        MatrixStack matrices,
        Vec3d vec,
        Vec3d vec2,
        int i,
        float f,
        float f2,
        float f3,
        float f4,
        long l
    ) {
        matrices.push();
        matrices.translate(vec.x - vec2.x, vec.y - vec2.y, vec.z - vec2.z);
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        float y = f2 + 1.6F;
        float f5 = f * 0.85F + 0.3F;
        float f6 = 0.85F + 0.15F * MathHelper.sin((float)l / 700.0F * f4);
        VertexConsumer buffer = immediate.getBuffer(RING_FILL_LAYER);
        int i2 = (int)(70.0F * f3 * f6);
        int b = 48;

        for (int j = 0; j < b; j++) {
            float f7 = (float)j / b * 360.0F;
            float f8 = (float)(j + 1) / b * 360.0F;
            int i3 = (int)f7 % 360;
            int i4 = (int)f8 % 360;
            int argb = ColorUtil.replAlpha(i, i2);
            buffer.vertex(positionMatrix, 0.0F, y, 0.0F).color(argb);
            buffer.vertex(positionMatrix, COS_TABLE[i3] * f5, 0.0F, SIN_TABLE[i3] * f5).color(ColorUtil.replAlpha(i, 0));
            buffer.vertex(positionMatrix, COS_TABLE[i4] * f5, 0.0F, SIN_TABLE[i4] * f5).color(ColorUtil.replAlpha(i, 0));
            buffer.vertex(positionMatrix, 0.0F, y, 0.0F).color(argb);
        }

        addRadialGlow(buffer, positionMatrix, f5, i, (int)(60.0F * f3 * f6));
        matrices.pop();
    }

    private void renderSwords(EventRender3D event, Immediate immediate, LivingEntity swordTarget, float f) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d lerpedPos = swordTarget.getLerpedPos(event.getTickDelta());
        double y = lerpedPos.y + swordTarget.getHeight() * 0.45;
        double d = (swordTarget.getWidth() + 0.35) * this.swordRadius.getValue().floatValue();
        long currentTimeMillis = System.currentTimeMillis();
        if (this.lastSwordUpdateMs == 0L) {
            this.lastSwordUpdateMs = currentTimeMillis;
        }

        float f2 = (float)(currentTimeMillis - this.lastSwordUpdateMs) / 1000.0F;
        this.lastSwordUpdateMs = currentTimeMillis;
        if (f2 > 0.1F) {
            f2 = 0.1F;
        }

        float f3 = Math.min(2.0F, Math.max(0.2F, f2 * 60.0F));
        long l = Math.max(200L, this.swordSpeed.getValue().longValue());
        if (this.swordTarget != swordTarget) {
            this.swordTarget = swordTarget;
            this.lastSwordHurtTime = swordTarget.hurtTime;
            double d2 = (double)(currentTimeMillis % l) / l * (float) (Math.PI * 2);

            for (int i = 0; i < 8; i++) {
                Fragment particle = this.fragments[i];
                double d3 = d2 + i * (float) (Math.PI / 4);
                particle.x = lerpedPos.x + Math.cos(d3) * d;
                particle.y = y;
                particle.z = lerpedPos.z + Math.sin(d3) * d;
                particle.vx = particle.vy = particle.vz = 0.0;
                particle.roll = 0.0F;
                particle.pitch = 0.0F;
                particle.initialized = true;
            }
        }

        double d4 = (double)(currentTimeMillis % l) / l * (float) (Math.PI * 2);
        int hurtTime = swordTarget.hurtTime;
        boolean flag2 = hurtTime > this.lastSwordHurtTime && hurtTime >= 9;
        this.lastSwordHurtTime = hurtTime;
        float f4 = (float)Math.sin(this.remainingHurtTicks(swordTarget) * (Math.PI / 10));
        float swordBobbing = this.swordBobbing.getValue();
        boolean swordPhysics = this.swordPhysics.getValue();

        for (int j = 0; j < 8; j++) {
            Fragment particle2 = this.fragments[j];
            double d5 = d4 + j * (float) (Math.PI / 4);
            double d6 = Math.sin(currentTimeMillis * 0.0035 + j * (Math.PI / 4)) * swordBobbing;
            double x = lerpedPos.x + Math.cos(d5) * d;
            double y2 = y + d6;
            double z = lerpedPos.z + Math.sin(d5) * d;
            if (flag2) {
                double d7 = particle2.x - lerpedPos.x;
                double d8 = particle2.z - lerpedPos.z;
                double d9 = Math.hypot(d7, d8);
                if (d9 > 0.001) {
                    double d10 = 0.16 + Math.random() * 0.06;
                    particle2.vx += d7 / d9 * d10;
                    particle2.vz += d8 / d9 * d10;
                    particle2.vy += 0.07;
                }

                particle2.roll = particle2.roll + (float)((Math.random() - 0.5) * 28.0);
            }

            if (swordPhysics) {
                double d11 = 0.22 * f3;
                double d12 = Math.pow(0.78, f3);
                particle2.vx = (particle2.vx + (x - particle2.x) * d11) * d12;
                particle2.vy = (particle2.vy + (y2 - particle2.y) * d11) * d12;
                particle2.vz = (particle2.vz + (z - particle2.z) * d11) * d12;
                particle2.x = particle2.x + particle2.vx * f3;
                particle2.y = particle2.y + particle2.vy * f3;
                particle2.z = particle2.z + particle2.vz * f3;
                float radians = (float)Math.toRadians(camera.getYaw());
                double d13 = -particle2.vx * Math.cos(radians) - particle2.vz * Math.sin(radians);
                float end = (float)MathHelper.clamp(d13 * 130.0, -42.0, 42.0);
                float end2 = (float)MathHelper.clamp(-particle2.vy * 85.0, -32.0, 32.0);
                particle2.roll = MathHelper.lerp(0.25F * f3, particle2.roll, end);
                particle2.pitch = MathHelper.lerp(0.25F * f3, particle2.pitch, end2);
            } else {
                particle2.x = x;
                particle2.y = y2;
                particle2.z = z;
                particle2.vx = particle2.vy = particle2.vz = 0.0;
                particle2.roll = 0.0F;
                particle2.pitch = 0.0F;
            }
        }

        MatrixStack matrixStack = event.getMatrixStack();
        int hitColorWithAlpha = this.hitColorWithAlpha(255);
        float f6 = 0.2F * this.swordSize.getValue();
        float f7 = 0.4F * this.swordSize.getValue();
        int i3 = ColorUtil.overCol(ColorUtil.multAlpha(this.themeColor(), f), hitColorWithAlpha, f4);
        if (this.swordGlow.getValue()) {
            VertexConsumer buffer = immediate.getBuffer(SWORD_GLOW_LAYER.apply(SWORD_GLOW_TEXTURE));
            int argb = ColorUtil.replAlpha(i3, (int)(115.0F * f * (1.0F + f4 * 0.65F)));

            for (Fragment fragment : this.fragments) {
                this.addSwordMesh(buffer, matrixStack, camera, cameraPos, fragment, f6 * 1.35F, f7 * 1.35F, argb);
            }

            immediate.draw(SWORD_GLOW_LAYER.apply(SWORD_GLOW_TEXTURE));
        }

        VertexConsumer vertexConsumer = immediate.getBuffer(SWORD_LAYER.apply(SWORD_TEXTURE));
        int argb2 = ColorUtil.replAlpha(i3, (int)(255.0F * f));

        for (Fragment particle4 : this.fragments) {
            this.addSwordMesh(vertexConsumer, matrixStack, camera, cameraPos, particle4, f6, f7, argb2);
        }

        immediate.draw(SWORD_LAYER.apply(SWORD_TEXTURE));
    }

    private void addSwordMesh(
        VertexConsumer vertexConsumer, MatrixStack matrices, Camera camera, Vec3d vec, Fragment particle, float f, float f2, int argb
    ) {
        this.swordPose
            .translation((float)(particle.x - vec.x), (float)(particle.y - vec.y), (float)(particle.z - vec.z))
            .rotateY(-camera.getYaw() * (float) (Math.PI / 180.0))
            .rotateX(camera.getPitch() * (float) (Math.PI / 180.0))
            .rotateZ(particle.roll * (float) (Math.PI / 180.0))
            .rotateX(particle.pitch * (float) (Math.PI / 180.0));
        Matrix4f matrix = this.swordPoseMatrix.set(matrices.peek().getPositionMatrix()).mul(this.swordPose);

        for (int j = 0; j < 3; j++) {
            float f3 = j / 3.0F;
            float f4 = (j + 1) / 3.0F;

            for (int k = 0; k < 8; k++) {
                float f5 = k / 8.0F;
                float f6 = (k + 1) / 8.0F;
                this.addSwordVertex(vertexConsumer, matrix, f, f2, f3, f6, argb);
                this.addSwordVertex(vertexConsumer, matrix, f, f2, f4, f6, argb);
                this.addSwordVertex(vertexConsumer, matrix, f, f2, f4, f5, argb);
                this.addSwordVertex(vertexConsumer, matrix, f, f2, f3, f5, argb);
            }
        }
    }

    private void addSwordVertex(VertexConsumer vertexConsumer, Matrix4f matrix, float f, float f2, float u, float v, int argb) {
        float x = (u * 2.0F - 1.0F) * f;
        float y = (1.0F - v * 2.0F) * f2;
        vertexConsumer.vertex(matrix, x, y, 0.0F).color(argb).texture(u, v);
    }

    private void renderPentagram(EventRender3D event, Immediate immediate, LivingEntity entity, float f) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d lerpedPos = entity.getLerpedPos(event.getTickDelta());
        double d = lerpedPos.x - cameraPos.x;
        double d2 = lerpedPos.y - cameraPos.y + 0.01;
        double d3 = lerpedPos.z - cameraPos.z;
        float f2 = Math.max(0.1F, this.pentagramSpeed.getValue());
        float f3 = mc.player != null ? mc.player.age + event.getTickDelta() : event.getTickDelta();
        float deg = f3 * 18.0F * f2;
        float deg2 = -f3 * 18.0F * f2;
        float f6 = 1.0F + 0.06F * MathHelper.sin(f3 * 0.12F);
        float f7 = (0.82F + entity.getWidth() * 0.55F) * f * f6;
        Identifier identifier = PENTAGRAM_OUTER_TEXTURE;
        Identifier identifier18 = PENTAGRAM_INNER_TEXTURE;
        Function<Identifier, RenderLayer> function = this.pentagramThroughWalls.getValue() ? PENTAGRAM_THROUGH_LAYER : PENTAGRAM_LAYER;
        MatrixStack matrixStack = event.getMatrixStack();
        this.drawPentagramGlow(matrixStack, immediate, function.apply(identifier), d, d2, d3, deg, f7 * 1.6F, f * 1.05F);
        this.drawPentagramGlow(matrixStack, immediate, function.apply(identifier18), d, d2, d3, deg2, f7 * 1.98F, f * 0.95F);
        this.drawPentagramCircle(matrixStack, immediate, function.apply(identifier), d, d2, d3, deg, f7 * 0.8F, f);
        this.drawPentagramCircle(matrixStack, immediate, function.apply(identifier18), d, d2, d3, deg2, f7 * 0.99F, f);
    }

    private void drawPentagramCircle(
        MatrixStack matrices, Immediate immediate, RenderLayer renderLayer, double x, double y, double z, float deg, float x2, float f
    ) {
        if (!(x2 <= 0.01F) && !(f <= 0.01F)) {
            matrices.push();
            matrices.translate(x, y, z);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(deg));
            matrices.scale(x2, x2, x2);
            VertexConsumer buffer = immediate.getBuffer(renderLayer);
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            this.addTexturedVertex(buffer, positionMatrix, -1.0F, 1.0F, 0.0F, 0.0F, 1.0F, this.paletteColorWithOpacity(270, f));
            this.addTexturedVertex(buffer, positionMatrix, 1.0F, 1.0F, 0.0F, 1.0F, 1.0F, this.paletteColorWithOpacity(0, f));
            this.addTexturedVertex(buffer, positionMatrix, 1.0F, -1.0F, 0.0F, 1.0F, 0.0F, this.paletteColorWithOpacity(180, f));
            this.addTexturedVertex(buffer, positionMatrix, -1.0F, -1.0F, 0.0F, 0.0F, 0.0F, this.paletteColorWithOpacity(90, f));
            matrices.pop();
        }
    }

    private void drawPentagramGlow(
        MatrixStack matrices, Immediate immediate, RenderLayer renderLayer, double x, double y, double z, float deg, float f, float f2
    ) {
        if (!(f2 <= 0.01F) && !(f <= 0.01F)) {
            matrices.push();
            matrices.translate(x, y, z);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(deg));
            VertexConsumer buffer = immediate.getBuffer(renderLayer);
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            int b = 70;
            float f3 = f * 0.1F;
            float f4 = f * 0.28F;

            for (int i = 0; i < b; i++) {
                float f5 = (float)i / b;
                float f6 = f2 * (1.0F - f5) * (1.0F - f5) * 0.14F;
                if (!(f6 <= 0.01F)) {
                    float f7 = f + f4 * f5;
                    float f8 = f7 / 2.0F;
                    float f9 = -f3 * f5;
                    int i2 = (int)(f5 * 180.0F);
                    this.addTexturedVertex(buffer, positionMatrix, -f8, f8, f9, 0.0F, 1.0F, this.paletteColorWithOpacity(270 + i2, f6));
                    this.addTexturedVertex(buffer, positionMatrix, f8, f8, f9, 1.0F, 1.0F, this.paletteColorWithOpacity(i2, f6));
                    this.addTexturedVertex(buffer, positionMatrix, f8, -f8, f9, 1.0F, 0.0F, this.paletteColorWithOpacity(180 + i2, f6));
                    this.addTexturedVertex(buffer, positionMatrix, -f8, -f8, f9, 0.0F, 0.0F, this.paletteColorWithOpacity(90 + i2, f6));
                }
            }

            matrices.pop();
        }
    }

    private void addTexturedVertex(VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z, float u, float v, int argb) {
        vertexConsumer.vertex(matrix, x, y, z).color(argb).texture(u, v);
    }

    private int paletteColorWithOpacity(int i, float value) {
        int i2 = switch (this.typeColor.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.fade(i);
        };

        int applyHitTint = this.applyHitTint(i2);
        return ColorUtil.replAlpha(applyHitTint, (int)(MathHelper.clamp(value, 0.0F, 1.0F) * 255.0F));
    }

    private void renderClassic(EventRender3D event, Immediate immediate, float x, Vec3d vec) {
        float classicSpeed = this.classicSpeed.getValue();
        this.classicSpinAngle = (float)((System.currentTimeMillis() - START_TIME_MS) / 1000.0 * 80.0 * (classicSpeed / 10.0F));
        LivingEntity renderedTarget = this.renderedTarget;
        MatrixStack matrixStack = event.getMatrixStack();
        matrixStack.push();
        if (renderedTarget != null) {
            Vec3d lerpedPos = renderedTarget.getLerpedPos(event.getTickDelta());
            double x2 = lerpedPos.x - vec.x;
            double y = lerpedPos.y - vec.y + renderedTarget.getHeight() / 2.0;
            double z = lerpedPos.z - vec.z;
            matrixStack.translate(x2, y, z);
            matrixStack.scale(x, x, x);
            matrixStack.translate(-x2, -y, -z);
        }

        switch (this.type.getValue()) {
            case "Water Ring" -> this.renderWaterRing(event, immediate);
            case "Discs" -> this.renderDiscs(event, immediate);
            case "Chains" -> this.renderChains(event, immediate);
        }

        matrixStack.pop();
    }

    private Function<Identifier, RenderLayer> classicTextureLayer() {
        return this.classicThroughWalls.getValue() ? ROMB_ESP : PENTAGRAM_LAYER;
    }

    private void renderChains(EventRender3D event, Immediate immediate) {
        LivingEntity renderedTarget = this.renderedTarget;
        if (renderedTarget != null) {
            this.firstChainAnimation.setForward(this.hasTarget);
            this.secondChainAnimation.setForward(this.firstChainAnimation.get() >= 0.6F);
            if (!this.firstChainAnimation.finished(false)) {
                Vec3d lerpedPos = renderedTarget.getLerpedPos(event.getTickDelta());
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                float f = (float)(lerpedPos.x - cameraPos.x);
                float f2 = (float)(lerpedPos.y - cameraPos.y + renderedTarget.getHeight() * 0.5F);
                float f3 = (float)(lerpedPos.z - cameraPos.z);
                float f4 = Math.max(0.55F, renderedTarget.getWidth() * 1.1F);
                float f5 = (float)Math.sin(Math.toRadians(this.classicSpinAngle * 0.7F)) * 8.0F;
                VertexConsumer buffer = immediate.getBuffer(this.classicTextureLayer().apply(CHAIN_TEXTURE));
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();

                for (int i = 0; i < 2; i++) {
                    float f6 = i == 0 ? this.firstChainAnimation.get() : this.secondChainAnimation.get();
                    if (!(f6 <= 0.004F)) {
                        float f7 = f4 * (1.35F - 0.35F * f6);
                        float f8 = (i == 0 ? 26.0F : -26.0F) + f5;
                        this.ringRotation
                            .rotationY((float)Math.toRadians(this.classicSpinAngle * 0.5F + i * 90.0F))
                            .rotateX((float)Math.toRadians(f8));
                        int i2 = Math.max(4, Math.round((float) (Math.PI * 2) * f7 / 0.73599994F));
                        float f9 = this.classicSpinAngle * 0.004F * (i == 0 ? 1.0F : -1.0F);

                        for (int j = 0; j < 64; j++) {
                            float f10 = j / 64.0F;
                            float f11 = (j + 1) / 64.0F;
                            int argb = ColorUtil.multAlpha(this.tintedColor(j * 360 / 64), f6);
                            float f12 = f10 * i2 + f9;
                            float f13 = f11 * i2 + f9;
                            this.addChainVertex(buffer, positionMatrix, f, f2, f3, f7, f10, -0.08F, f12, 0.61F, argb);
                            this.addChainVertex(buffer, positionMatrix, f, f2, f3, f7, f11, -0.08F, f13, 0.61F, argb);
                            this.addChainVertex(buffer, positionMatrix, f, f2, f3, f7, f11, 0.08F, f13, 0.39F, argb);
                            this.addChainVertex(buffer, positionMatrix, f, f2, f3, f7, f10, 0.08F, f12, 0.39F, argb);
                        }
                    }
                }

                if (this.chainsTrident.getValue()) {
                    this.renderTridentChain(event, immediate, positionMatrix);
                }
            }
        }
    }

    private void addChainVertex(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float f,
        float f2,
        float f3,
        float f4,
        float f5,
        float f6,
        float u,
        float v,
        int argb
    ) {
        float value = f5 * (float) (Math.PI * 2);
        this.ringRotation.transform(MathHelper.cos(value) * f4, f6, MathHelper.sin(value) * f4, this.rotatedVertex);
        float x = f + this.rotatedVertex.x;
        float y = f2 + this.rotatedVertex.y;
        float z = f3 + this.rotatedVertex.z;
        vertexConsumer.vertex(matrix, x, y, z).color(argb).texture(u, v);
    }

    private void renderTridentChain(EventRender3D event, Immediate immediate, Matrix4f matrix) {
        if (this.tridentEntity != null && (this.tridentEntity.isRemoved() || this.tridentEntity.isInGround())) {
            this.tridentEntity = null;
        }

        if (this.tridentEntity == null) {
            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof TridentEntity tridentEntity && mc.player.distanceTo(tridentEntity) <= 2.0F) {
                    this.tridentEntity = tridentEntity;
                    break;
                }
            }
        }

        if (this.projectileTarget != null) {
            this.addChainTether(
                event, immediate, matrix, this.projectileTarget.getLerpedPos(event.getTickDelta()).add(0.0, this.projectileTarget.getHeight() / 2.0, 0.0)
            );
            if (System.currentTimeMillis() - this.projectileHitMs > 1000L) {
                this.projectileTarget = null;
            }
        }

        if (this.tridentEntity != null) {
            this.addChainTether(event, immediate, matrix, this.tridentEntity.getLerpedPos(event.getTickDelta()));
        }
    }

    private void addChainTether(EventRender3D event, Immediate immediate, Matrix4f matrix, Vec3d vec) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d lerpedPos = mc.player.getLerpedPos(event.getTickDelta());
        Vec3d vec2 = lerpedPos.subtract(cameraPos);
        Vec3d vec3 = vec.subtract(cameraPos);
        Vec3d vec4 = vec3.subtract(vec2);
        double distanceTo = lerpedPos.distanceTo(vec);
        Vec3d vec5 = vec4.lengthSquared() < 1.0E-6 ? Vec3d.ZERO : new Vec3d(-vec4.z, 0.0, vec4.x).normalize();
        int themeColor = this.themeColor();
        int red = themeColor >> 16 & 0xFF;
        int green = themeColor >> 8 & 0xFF;
        int blue = themeColor & 0xFF;
        VertexConsumer buffer = immediate.getBuffer(PENTAGRAM_LAYER.apply(CHAIN_TEXTURE));

        for (int j = 0; j < 2; j++) {
            buffer.vertex(matrix, (float)(vec3.x - vec5.x), (float)vec3.y, (float)(vec3.z - vec5.z))
                .color(red, green, blue, 255)
                .texture(0.0F, 0.99F);
            buffer.vertex(matrix, (float)(vec2.x - vec5.x), (float)vec2.y, (float)(vec2.z - vec5.z))
                .color(red, green, blue, 255)
                .texture((float)(distanceTo / 2.0), 0.99F);
            buffer.vertex(matrix, (float)(vec2.x + vec5.x), (float)vec2.y, (float)(vec2.z + vec5.z))
                .color(red, green, blue, 255)
                .texture((float)(distanceTo / 2.0), 0.0F);
            buffer.vertex(matrix, (float)(vec3.x + vec5.x), (float)vec3.y, (float)(vec3.z + vec5.z))
                .color(red, green, blue, 255)
                .texture(0.0F, 0.0F);
        }
    }

    private void renderDiscs(EventRender3D event, Immediate immediate) {
        LivingEntity renderedTarget = this.renderedTarget;
        if (renderedTarget != null) {
            this.discsAnimation.setForward(this.hasTarget);
            if (!this.discsAnimation.finished(false)) {
                MatrixStack matrixStack = event.getMatrixStack();
                Vec3d lerpedPos = renderedTarget.getLerpedPos(event.getTickDelta());
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                float discsAnimation = this.discsAnimation.get();
                Identifier identifier = this.classicDisc.is("Bubble 2") ? BUBBLE2_TEXTURE : BUBBLE_TEXTURE;
                VertexConsumer buffer = immediate.getBuffer(this.classicTextureLayer().apply(identifier));
                int tintedColor = this.tintedColor(90);
                int tintedColor2 = this.tintedColor(180);
                int tintedColor3 = this.tintedColor(240);
                int tintedColor4 = this.tintedColor(360);
                int i5 = (int)(255.0F * discsAnimation);
                int i6 = ColorUtil.replAlpha(this.themeColor(), discsAnimation);

                for (int j = 0; j < 2; j++) {
                    matrixStack.push();
                    this.applyBladeTransform(matrixStack, renderedTarget, lerpedPos, cameraPos, j, this.classicSpinAngle * 2.0F);
                    matrixStack.scale(1.5F, 1.5F, 1.5F);

                    for (int k = 0; k < 4; k++) {
                        addLitQuad(buffer, matrixStack.peek().getPositionMatrix(), tintedColor, tintedColor2, tintedColor3, tintedColor4, i5);
                    }

                    matrixStack.pop();
                }

                if (this.classicDiscGlow.getValue()) {
                    VertexConsumer vertexConsumer = immediate.getBuffer(this.classicTextureLayer().apply(GLOW_TEXTURE));

                    for (int l = 0; l < 2; l++) {
                        matrixStack.push();
                        this.applyBladeTransform(matrixStack, renderedTarget, lerpedPos, cameraPos, l, this.classicSpinAngle * 2.0F);
                        matrixStack.scale(0.9F, 0.9F, 0.9F);
                        addLitQuad(vertexConsumer, matrixStack.peek().getPositionMatrix(), i6, i6, i6, i6, i5);
                        matrixStack.pop();
                    }
                }
            }
        }
    }

    private void applyBladeTransform(MatrixStack matrices, LivingEntity entity, Vec3d vec, Vec3d vec2, int i, float f) {
        matrices.translate(vec.x - vec2.x, vec.y - vec2.y + entity.getHeight() / 2.0F, vec.z - vec2.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-mc.gameRenderer.getCamera().getYaw()));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(mc.gameRenderer.getCamera().getPitch()));
        matrices.translate(0.0F, 0.0F, -entity.getWidth());
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f + 180.0F * i));
    }

    private void renderWaterRing(EventRender3D event, Immediate immediate) {
        LivingEntity renderedTarget = this.renderedTarget;
        if (renderedTarget != null) {
            this.waterRingAnimation.setForward(this.hasTarget);
            if (!this.waterRingAnimation.finished(false)) {
                MatrixStack matrixStack = event.getMatrixStack();
                Vec3d lerpedPos = renderedTarget.getLerpedPos(event.getTickDelta());
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                float waterRingAnimation = this.waterRingAnimation.get();
                float width = renderedTarget.getWidth();
                float f2 = Math.max(0.0F, 0.1F * waterRingAnimation);
                float waterNoise = this.waterNoise.getValue();
                float f4 = this.waterReflect.getValue() / 100.0F;
                double d = (System.currentTimeMillis() - START_TIME_MS) / 1000.0;
                int i = 2 + (int)waterNoise;
                RenderLayer renderLayer = this.classicThroughWalls.getValue() ? TORUS_THROUGH_LAYER : TORUS_OCCLUDED_LAYER;
                VertexConsumer buffer = immediate.getBuffer(renderLayer);
                matrixStack.push();
                double y = lerpedPos.y - cameraPos.y + renderedTarget.getHeight() / 2.0F + renderedTarget.getHeight() / 2.0F * Math.sin(Math.toRadians(this.classicSpinAngle));
                matrixStack.translate(lerpedPos.x - cameraPos.x, y, lerpedPos.z - cameraPos.z);
                Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                int b = 30;

                for (int j = 0; j < b; j++) {
                    double d2 = (Math.PI * 2) * j / b;
                    double d3 = (Math.PI * 2) * (j + 1) / b;

                    for (int k = 0; k < b; k++) {
                        double d4 = (Math.PI * 2) * k / b;
                        double d5 = (Math.PI * 2) * (k + 1) / b;
                        this.addTorusQuad(buffer, positionMatrix, d2, d3, d4, d5, width, f2, waterNoise, f4, i, d, waterRingAnimation);
                    }
                }

                matrixStack.pop();
            }
        }
    }

    private void addTorusQuad(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        double d,
        double d2,
        double d3,
        double d4,
        float f,
        float f2,
        float f3,
        float f4,
        int i,
        double d5,
        float f5
    ) {
        int argb = this.waterRingColor(d, f4, d5, f5);
        int argb2 = this.waterRingColor(d2, f4, d5, f5);
        this.addColorVertex(
            vertexConsumer,
            matrix,
            this.torusX(d, d3, f, f2, f3, i, d5),
            this.torusY(d3, f2, f3, d5),
            this.torusZ(d, d3, f, f2, f3, i, d5),
            argb
        );
        this.addColorVertex(
            vertexConsumer,
            matrix,
            this.torusX(d, d4, f, f2, f3, i, d5),
            this.torusY(d4, f2, f3, d5),
            this.torusZ(d, d4, f, f2, f3, i, d5),
            argb
        );
        this.addColorVertex(
            vertexConsumer,
            matrix,
            this.torusX(d2, d4, f, f2, f3, i, d5),
            this.torusY(d4, f2, f3, d5),
            this.torusZ(d2, d4, f, f2, f3, i, d5),
            argb2
        );
        this.addColorVertex(
            vertexConsumer,
            matrix,
            this.torusX(d2, d3, f, f2, f3, i, d5),
            this.torusY(d3, f2, f3, d5),
            this.torusZ(d2, d3, f, f2, f3, i, d5),
            argb2
        );
    }

    private void addColorVertex(VertexConsumer vertexConsumer, Matrix4f matrix, float x, float y, float z, int argb) {
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
    }

    private float torusX(double d, double d2, float f, float f2, float f3, int i, double d3) {
        double d4 = f + f2 * Math.cos(d2) + Math.sin(d * i + d3 * 3.0) * 0.03 * f3;
        return (float)(Math.cos(d) * d4);
    }

    private float torusZ(double d, double d2, float f, float f2, float f3, int i, double d3) {
        double d4 = f + f2 * Math.cos(d2) + Math.sin(d * i + d3 * 3.0) * 0.03 * f3;
        return (float)(Math.sin(d) * d4);
    }

    private float torusY(double d, float f, float f2, double d2) {
        return (float)(f * Math.sin(d) + Math.sin(d * 2.0 + d2 * 2.0) * 0.02 * f2);
    }

    private int waterRingColor(double d, float f, double d2, float f2) {
        double d3 = 0.55 + 0.45 * f * (0.5 + 0.5 * Math.sin(d * 3.0 + d2 * 4.0));
        int i = (int)(255.0F * f2 * (float)(0.35 * d3));
        return ColorUtil.replAlpha(ColorUtil.overCol(-1, this.tintedColor((int)Math.toDegrees(d)), 0.55F), i);
    }

    private boolean recentlyBrokeShield(LivingEntity entity) {
        long currentTimeMillis = System.currentTimeMillis();
        return AttackAura.lastShieldBreakTarget == entity && currentTimeMillis - AttackAura.lastShieldBreakTime <= 600L
            || TriggerBot.lastShieldBreakTarget == entity && currentTimeMillis - TriggerBot.lastShieldBreakTime <= 600L;
    }

    private void drawScreenSprite(Identifier identifier, float f, float f2, float f3, float f4, int i) {
        double radians = Math.toRadians(f4);
        double d = Math.cos(radians);
        double d2 = Math.sin(radians);
        float espSize = this.espSize.getValue();
        double d3 = (f + f3 / 2.0) * espSize;
        double d4 = (f2 + f3 / 2.0) * espSize;
        f3 *= espSize;
        float f6 = this.bladesScreenX + (float)(d3 * d - d4 * d2);
        float f7 = this.bladesScreenY + (float)(d3 * d2 + d4 * d);
        Client.get()
            .render2D()
            .getTexturePipeline()
            .drawTexture(
                identifier,
                f6 - f3 / 2.0F,
                f7 - f3 / 2.0F,
                f3,
                f3,
                0.0F,
                0.0F,
                1.0F,
                1.0F,
                new int[]{i, i, i, i},
                new float[]{0.0F, 0.0F, 0.0F, 0.0F},
                1.0F,
                f4
            );
    }

    private static void addLitQuad(VertexConsumer vertexConsumer, Matrix4f matrix, int i, int i2, int i3, int i4, int i5) {
        vertexConsumer.vertex(matrix, -0.5F, -0.5F, 0.0F)
            .color(ColorUtil.replAlpha(i, i5))
            .texture(0.0F, 1.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
        vertexConsumer.vertex(matrix, 0.5F, -0.5F, 0.0F)
            .color(ColorUtil.replAlpha(i2, i5))
            .texture(1.0F, 1.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
        vertexConsumer.vertex(matrix, 0.5F, 0.5F, 0.0F)
            .color(ColorUtil.replAlpha(i3, i5))
            .texture(1.0F, 0.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
        vertexConsumer.vertex(matrix, -0.5F, 0.5F, 0.0F)
            .color(ColorUtil.replAlpha(i4, i5))
            .texture(0.0F, 0.0F)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(15728880)
            .normal(0.0F, 0.0F, 1.0F);
    }

    private static void addCubeFaces(VertexConsumer vertexConsumer, Matrix4f matrix, float y, int argb) {
        vertexConsumer.vertex(matrix, -y, y, -y).color(argb);
        vertexConsumer.vertex(matrix, y, y, -y).color(argb);
        vertexConsumer.vertex(matrix, y, y, y).color(argb);
        vertexConsumer.vertex(matrix, -y, y, y).color(argb);
        vertexConsumer.vertex(matrix, -y, -y, y).color(argb);
        vertexConsumer.vertex(matrix, y, -y, y).color(argb);
        vertexConsumer.vertex(matrix, y, -y, -y).color(argb);
        vertexConsumer.vertex(matrix, -y, -y, -y).color(argb);
        vertexConsumer.vertex(matrix, -y, -y, y).color(argb);
        vertexConsumer.vertex(matrix, y, -y, y).color(argb);
        vertexConsumer.vertex(matrix, y, y, y).color(argb);
        vertexConsumer.vertex(matrix, y, y, -y).color(argb);
        vertexConsumer.vertex(matrix, -y, -y, y).color(argb);
        vertexConsumer.vertex(matrix, -y, -y, -y).color(argb);
        vertexConsumer.vertex(matrix, -y, y, -y).color(argb);
        vertexConsumer.vertex(matrix, -y, y, y).color(argb);
        vertexConsumer.vertex(matrix, -y, -y, y).color(argb);
        vertexConsumer.vertex(matrix, y, -y, y).color(argb);
        vertexConsumer.vertex(matrix, y, y, y).color(argb);
        vertexConsumer.vertex(matrix, -y, y, y).color(argb);
        vertexConsumer.vertex(matrix, y, -y, -y).color(argb);
        vertexConsumer.vertex(matrix, -y, -y, -y).color(argb);
        vertexConsumer.vertex(matrix, -y, y, -y).color(argb);
        vertexConsumer.vertex(matrix, y, y, -y).color(argb);
    }

    private static void addCubeEdges(VertexConsumer vertexConsumer, Matrix4f matrix, float x, int argb) {
        vertexConsumer.vertex(matrix, -x, -x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, -x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, -x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, -x, x).color(argb);
        vertexConsumer.vertex(matrix, x, -x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, -x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, -x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, -x, -x).color(argb);
        vertexConsumer.vertex(matrix, -x, x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, x, x).color(argb);
        vertexConsumer.vertex(matrix, x, x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, x, -x).color(argb);
        vertexConsumer.vertex(matrix, -x, -x, -x).color(argb);
        vertexConsumer.vertex(matrix, -x, x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, -x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, x, -x).color(argb);
        vertexConsumer.vertex(matrix, x, -x, x).color(argb);
        vertexConsumer.vertex(matrix, x, x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, -x, x).color(argb);
        vertexConsumer.vertex(matrix, -x, x, x).color(argb);
    }

    static {
        for (int i = 0; i <= 360; i++) {
            double radians = Math.toRadians(i);
            COS_TABLE[i] = (float)Math.cos(radians);
            SIN_TABLE[i] = (float)Math.sin(radians);
        }

        START_TIME_MS = System.currentTimeMillis();
        STRONG_BACK_OUT = d -> 1.0 + 3.70158 * Math.pow(d - 1.0, 3.0) + 2.70158 * Math.pow(d - 1.0, 2.0);
        BACK_OUT = d2 -> 1.0 + 2.70158 * Math.pow(d2 - 1.0, 3.0) + 1.70158 * Math.pow(d2 - 1.0, 2.0);
        SINE_IN_OUT = d3 -> -(Math.cos(Math.PI * d3) - 1.0) / 2.0;
        CUBIC_IN_OUT = d4 -> d4 < 0.5 ? 4.0 * d4 * d4 * d4 : 1.0 - Math.pow(-2.0 * d4 + 2.0, 3.0) / 2.0;
        UP = new Vector3f(0.0F, 1.0F, 0.0F);
        RING_FILL_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET).withLocation(Identifier.of("client", "ring_esp_fill")).withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS).withCull(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withBlend(BlendFunction.LIGHTNING).build());
        RING_LINE_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET).withLocation(Identifier.of("client", "ring_esp_line")).withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES).withCull(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withBlend(BlendFunction.LIGHTNING).build());
        RING_FILL_LAYER = RenderLayer.of("ring_esp_fill", RenderSetup.builder(RING_FILL_PIPELINE).expectedBufferSize(65536).build());
        RING_LINE_LAYER = RenderLayer.of("ring_esp_line", RenderSetup.builder(RING_LINE_PIPELINE).expectedBufferSize(16384).build());
        ROMB_ESP_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET).withLocation("pipeline/wtex").withVertexShader("core/position_tex_color").withFragmentShader("core/position_tex_color").withSampler("Sampler0").withBlend(BlendFunction.LIGHTNING).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withCull(false).withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS).build());
        ROMB_ESP = Util.memoize(id -> {
            RenderSetup renderSetup = RenderSetup.builder(ROMB_ESP_PIPELINE).texture("Sampler0", id).translucent().expectedBufferSize(1536).build();
            return RenderLayer.of("wtex", renderSetup);
        });
        SWORD_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET).withLocation("pipeline/sword_esp").withVertexShader("core/position_tex_color").withFragmentShader("core/position_tex_color").withSampler("Sampler0").withBlend(BlendFunction.TRANSLUCENT).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS).build());
        SWORD_GLOW_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET).withLocation("pipeline/sword_esp_glow").withVertexShader("core/position_tex_color").withFragmentShader("core/position_tex_color").withSampler("Sampler0").withBlend(BlendFunction.LIGHTNING).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS).build());
        SWORD_LAYER = Util.memoize(id2 -> RenderLayer.of("sword_esp_translucent", RenderSetup.builder(SWORD_PIPELINE).texture("Sampler0", id2).translucent().expectedBufferSize(2048).build()));
        SWORD_GLOW_LAYER = Util.memoize(id3 -> RenderLayer.of("sword_esp_glow", RenderSetup.builder(SWORD_GLOW_PIPELINE).texture("Sampler0", id3).translucent().expectedBufferSize(2048).build()));
        PENTAGRAM_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET).withLocation("pipeline/pentagram_esp").withVertexShader("core/position_tex_color").withFragmentShader("core/position_tex_color").withSampler("Sampler0").withBlend(BlendFunction.LIGHTNING).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(false).withCull(false).withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS).build());
        PENTAGRAM_THROUGH_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET).withLocation("pipeline/pentagram_esp_through").withVertexShader("core/position_tex_color").withFragmentShader("core/position_tex_color").withSampler("Sampler0").withBlend(BlendFunction.LIGHTNING).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS).build());
        PENTAGRAM_LAYER = Util.memoize(id4 -> RenderLayer.of("pentagram_esp", RenderSetup.builder(PENTAGRAM_PIPELINE).texture("Sampler0", id4).expectedBufferSize(32768).build()));
        PENTAGRAM_THROUGH_LAYER = Util.memoize(id5 -> RenderLayer.of("pentagram_esp_through", RenderSetup.builder(PENTAGRAM_THROUGH_PIPELINE).texture("Sampler0", id5).expectedBufferSize(32768).build()));
        TORUS_OCCLUDED_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET).withLocation(Identifier.of("client", "classic_torus_occluded")).withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS).withCull(false).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(false).withBlend(BlendFunction.TRANSLUCENT).build());
        TORUS_THROUGH_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET).withLocation(Identifier.of("client", "classic_torus_through")).withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS).withCull(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withBlend(BlendFunction.TRANSLUCENT).build());
        TORUS_OCCLUDED_LAYER = RenderLayer.of("classic_torus_occluded", RenderSetup.builder(TORUS_OCCLUDED_PIPELINE).expectedBufferSize(65536).build());
        TORUS_THROUGH_LAYER = RenderLayer.of("classic_torus_through", RenderSetup.builder(TORUS_THROUGH_PIPELINE).expectedBufferSize(65536).build());
    }

    @Environment(EnvType.CLIENT)
    private static class Firefly {
        final double phase;
        final double radiusPhase;
        final double heightPhase;
        final double speedMultiplier;
        final double tilt;
        final double[] trailX = new double[40];
        final double[] trailY = new double[40];
        final double[] trailZ = new double[40];
        int trailCount;
        long lastSample;

        Firefly(int i) {
            Random random = new Random(i * 7919L + 17L);
            this.phase = random.nextDouble() * Math.PI * 2.0;
            this.radiusPhase = random.nextDouble() * Math.PI * 2.0;
            this.heightPhase = random.nextDouble() * Math.PI * 2.0;
            double d = random.nextBoolean() ? 1.0 : -1.0;
            this.speedMultiplier = d * (0.75 + random.nextDouble() * 0.5);
            this.tilt = (random.nextDouble() - 0.5) * 0.7;
        }
    }

    @Environment(EnvType.CLIENT)
    private static class SwordSet {
        private final int durationMs;
        private final DoubleUnaryOperator doubleUnaryOperator;
        private boolean forward;
        private long startMs;

        SwordSet(int durationMs, DoubleUnaryOperator doubleUnaryOperator) {
            this.durationMs = durationMs;
            this.doubleUnaryOperator = doubleUnaryOperator;
            this.reset();
        }

        void reset() {
            this.forward = false;
            this.startMs = System.currentTimeMillis() - this.durationMs;
        }

        void setForward(boolean forward) {
            if (forward != this.forward) {
                long currentTimeMillis = System.currentTimeMillis();
                long l = currentTimeMillis - this.startMs;
                this.startMs = currentTimeMillis - (this.durationMs - Math.min((long)this.durationMs, l));
                this.forward = forward;
            }
        }

        float get() {
            long l = System.currentTimeMillis() - this.startMs;
            double d = Math.min(1.0, Math.max(0.0, (double)l / this.durationMs));
            double d2 = this.doubleUnaryOperator.applyAsDouble(d);
            return (float)(this.forward ? d2 : 1.0 - d2);
        }

        boolean finished(boolean flag2) {
            return System.currentTimeMillis() - this.startMs >= this.durationMs && this.forward == flag2;
        }

        boolean finished() {
            return this.finished(this.forward);
        }

        boolean isForward() {
            return this.forward;
        }
    }

    @Environment(EnvType.CLIENT)
    private static class Fragment {
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        float roll;
        float pitch;
        boolean initialized;
    }
}
