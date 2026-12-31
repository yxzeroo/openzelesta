package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.BillboardEffects;
import zelesta.topka.other.utils.render.ItemRender;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Trajectories",
    desc = "Projectile arcs",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Trajectories extends Module {
    private static final int MAX_SIMULATION_STEPS = 200;
    private static final long PREDICTION_INTERVAL_NANOS = 20000000L;
    public final MultiBooleanSetting items = new MultiBooleanSetting(
        this, "Items", BooleanSetting.of("Ender Pearl", true), BooleanSetting.of("Arrows", true), BooleanSetting.of("Trident", true)
    );
    public final BooleanSetting fromHand = new BooleanSetting(this, "From hand", true);
    public final BooleanSetting flying = new BooleanSetting(this, "Flying projectiles", true);
    public final BooleanSetting showLine = new BooleanSetting(this, "Trajectory line", true);
    public final BooleanSetting glow = new BooleanSetting(this, "Line glow", false).setVisible(() -> this.showLine.getValue());
    public final BooleanSetting showIcon = new BooleanSetting(this, "Item icon", true);
    public final BooleanSetting showTime = new BooleanSetting(this, "Time to landing", true);
    public final BooleanSetting particles = new BooleanSetting(this, "Particles", false);
    public final ModeSetting particleTexture = new ModeSetting(
            this,
            "Particle texture",
            "Glow",
            "Star",
            "Heart",
            "Lightning",
            "Triangle",
            "Cross",
            "Crown",
            "Dollar",
            "Rhombus",
            "Snowflake",
            "Skull",
            "Cube",
            "Square",
            "Random"
        )
        .setVisible(() -> this.particles.getValue());
    public final SliderSetting particleSize = new SliderSetting(this, "Particle size", 0.25F, 0.05F, 0.75F, 0.01F)
        .setVisible(() -> this.particles.getValue());
    public final SliderSetting lineWidth = new SliderSetting(this, "Line thickness", 2.0F, 1.0F, 5.0F, 0.5F)
        .setVisible(() -> this.showLine.getValue());
    public final SliderSetting indicatorSize = new SliderSetting(this, "Marker size", 0.5F, 0.1F, 2.0F, 0.1F);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.colorMode.is("Custom"));
    private static final int MAIN_HAND_KEY = 0;
    private final BufferAllocator bufferAllocator = new BufferAllocator(131072);
    private final Map<Integer, SmoothedPrediction> heldPredictions = new LinkedHashMap<>();
    private final List<SmoothedPrediction> visiblePredictions = new ArrayList<>();
    private final List<Spot> impactParticles = new ArrayList<>();
    private long lastParticleSpawnMs;
    private long lastFrameNanos = 0L;
    private long lastPredictionNanos;
    private float pendingBlendSeconds;
    private static final long PARTICLE_LIFETIME_MS = 900L;
    private static final int MAX_PARTICLES = 300;
    private static final Map<String, String> PARTICLE_TEXTURE_NAMES = Map.ofEntries(
        Map.entry("Glow", "glow"),
        Map.entry("Star", "star"),
        Map.entry("Heart", "heart"),
        Map.entry("Lightning", "lightning"),
        Map.entry("Triangle", "triangle"),
        Map.entry("Cross", "cross"),
        Map.entry("Crown", "crown"),
        Map.entry("Dollar", "dollar"),
        Map.entry("Rhombus", "square"),
        Map.entry("Snowflake", "snowflake"),
        Map.entry("Skull", "skull"),
        Map.entry("Cube", "cube"),
        Map.entry("Square", "square")
    );
    private static final List<Identifier> RANDOM_PARTICLE_TEXTURES = List.of(
        Identifier.of("client", "textures/predictions/glow.png"),
        Identifier.of("client", "textures/predictions/star.png"),
        Identifier.of("client", "textures/predictions/heart.png"),
        Identifier.of("client", "textures/predictions/lightning.png"),
        Identifier.of("client", "textures/predictions/triangle.png"),
        Identifier.of("client", "textures/predictions/cross.png"),
        Identifier.of("client", "textures/predictions/crown.png"),
        Identifier.of("client", "textures/predictions/dollar.png"),
        Identifier.of("client", "textures/predictions/square.png"),
        Identifier.of("client", "textures/predictions/snowflake.png"),
        Identifier.of("client", "textures/predictions/skull.png"),
        Identifier.of("client", "textures/predictions/cube.png")
    );
    private static final RenderPipeline LINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "trajectories_line"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "trajectories_fill"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer LINE_LAYER = RenderLayer.of(
        "trajectories_line", RenderSetup.builder(LINE_PIPELINE).expectedBufferSize(16384).build()
    );
    private static final RenderLayer FILL_LAYER = RenderLayer.of(
        "trajectories_fill", RenderSetup.builder(FILL_PIPELINE).expectedBufferSize(4096).build()
    );
    private static final RenderPipeline RIBBON_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "trajectories_ribbon"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer RIBBON_LAYER = RenderLayer.of(
        "trajectories_ribbon", RenderSetup.builder(RIBBON_PIPELINE).expectedBufferSize(32768).build()
    );
    private static final RenderPipeline GLOW_RIBBON_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "trajectories_glow_ribbon"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer GLOW_RIBBON_LAYER = RenderLayer.of(
        "trajectories_glow_ribbon", RenderSetup.builder(GLOW_RIBBON_PIPELINE).expectedBufferSize(32768).build()
    );

    private int trajectoryColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.fade(1);
        };
    }

    @Override
    protected void onDisable() {
        this.heldPredictions.clear();
        this.visiblePredictions.clear();
        this.impactParticles.clear();
        this.lastFrameNanos = 0L;
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            float tickDelta = event.getTickDelta();
            long nanoTime = System.nanoTime();
            float f = this.lastFrameNanos == 0L ? 0.05F : Math.min(0.1F, (float)(nanoTime - this.lastFrameNanos) / 1.0E9F);
            this.lastFrameNanos = nanoTime;
            this.pendingBlendSeconds += f;
            if (nanoTime - this.lastPredictionNanos >= PREDICTION_INTERVAL_NANOS) {
                this.updateSmoothedPredictions(tickDelta, this.pendingBlendSeconds);
                this.lastPredictionNanos = nanoTime;
                this.pendingBlendSeconds = 0.0F;
            }

            if (!this.visiblePredictions.isEmpty()) {
                MatrixStack matrixStack = event.getMatrixStack();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                if (this.showLine.getValue()) {
                    List<Ribbon> helpers = new ArrayList<>(this.visiblePredictions.size());

                    for (SmoothedPrediction visiblePrediction : this.visiblePredictions) {
                        Ribbon helper = this.buildRibbon(visiblePrediction, cameraPos);
                        if (helper != null) {
                            helpers.add(helper);
                        }
                    }

                    if (this.glow.getValue()) {
                        VertexConsumer buffer = immediate.getBuffer(GLOW_RIBBON_LAYER);

                        for (Ribbon helper3 : helpers) {
                            addGlowRibbonQuads(buffer, positionMatrix, helper3);
                        }
                    }

                    VertexConsumer vertexConsumer = immediate.getBuffer(RIBBON_LAYER);

                    for (Ribbon helper4 : helpers) {
                        addRibbonQuads(vertexConsumer, positionMatrix, helper4);
                    }
                }

                VertexConsumer buffer3 = immediate.getBuffer(FILL_LAYER);

                for (SmoothedPrediction helper22 : this.visiblePredictions) {
                    this.addLandingFill(buffer3, positionMatrix, cameraPos, helper22);
                }

                VertexConsumer buffer4 = immediate.getBuffer(LINE_LAYER);

                for (SmoothedPrediction helper23 : this.visiblePredictions) {
                    this.addLandingOutline(buffer4, positionMatrix, cameraPos, helper23);
                }

                if (this.particles.getValue()) {
                    long currentTimeMillis = System.currentTimeMillis();
                    this.updateParticles(currentTimeMillis, cameraPos);
                    this.renderParticles(immediate, positionMatrix, cameraPos, currentTimeMillis);
                }

                immediate.draw();
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && !this.visiblePredictions.isEmpty()) {
            if (this.showIcon.getValue() || this.showTime.getValue()) {
                for (SmoothedPrediction visiblePrediction : this.visiblePredictions) {
                    Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(visiblePrediction.impact.add(0.0, 0.25, 0.0));
                    if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                        float x = (float)worldSpaceToScreenSpace.x;
                        float y = (float)worldSpaceToScreenSpace.y;
                        float f = 10.0F;
                        float f2 = f + 4.0F;
                        if (this.showIcon.getValue() && !visiblePrediction.icon.isEmpty()) {
                            RenderUtil.Shapes.rect(
                                x - f2 / 2.0F, y - f2 / 2.0F, f2, f2, ColorUtil.getColor(11, 11, 11, 140), 4.0F
                            );
                            ItemRender.drawItemWithContext(
                                event.getDrawContext(), visiblePrediction.icon, x - f / 2.0F, y - f / 2.0F, f / 16.0F, 1.0F
                            );
                        }

                        if (this.showTime.getValue()) {
                            String text = String.format(Locale.ROOT, "%.1fs", visiblePrediction.ticks / 20.0F);
                            float f3 = 6.0F;
                            float f4 = Fonts.sf_regular.getWidth(text, f3) + 6.0F;
                            float f5 = x - f4 / 2.0F;
                            float f6 = y + f2 / 2.0F + 2.0F;
                            RenderUtil.Shapes.rect(f5, f6, f4, f3 + 3.0F, ColorUtil.getColor(0, 0, 0, 128), 3.0F);
                            Fonts.sf_regular.draw(text, f5 + 3.0F, f6 + 1.5F, f3, ColorUtil.getColor(255));
                        }
                    }
                }
            }
        }
    }

    private void updateSmoothedPredictions(float deltaTicks, float f2) {
        for (SmoothedPrediction helper : this.heldPredictions.values()) {
            helper.active = false;
        }

        if (this.fromHand.getValue()) {
            this.predictHeldItems(deltaTicks, f2);
        }

        if (this.flying.getValue()) {
            this.predictFlyingProjectiles(deltaTicks, f2);
        }

        this.heldPredictions.entrySet().removeIf(entry -> !entry.getValue().active);
        this.visiblePredictions.clear();
        this.visiblePredictions.addAll(this.heldPredictions.values());
    }

    private void updatePrediction(int i, Prediction data, float f) {
        if (data != null) {
            SmoothedPrediction heldPrediction = this.heldPredictions.get(i);
            if (heldPrediction == null) {
                heldPrediction = SmoothedPrediction.from(data);
                this.heldPredictions.put(i, heldPrediction);
            } else {
                heldPrediction.blendToward(data, f, 100.0F);
            }

            heldPrediction.active = true;
        }
    }

    private void predictHeldItems(float deltaTicks, float f2) {
        ItemStack mainHandStack = mc.player.getMainHandStack();
        ItemStack offHandStack = mc.player.getOffHandStack();
        if (this.items.getValue("Ender Pearl")) {
            if (mainHandStack.isOf(Items.ENDER_PEARL)) {
                this.updatePrediction(0, this.simulateThrow(mainHandStack, deltaTicks, 1.5, 0.03, false), f2);
            } else if (offHandStack.isOf(Items.ENDER_PEARL)) {
                this.updatePrediction(0, this.simulateThrow(offHandStack, deltaTicks, 1.5, 0.03, true), f2);
            }
        }

        if (this.items.getValue("Arrows")) {
            if (mc.player.isUsingItem() && mc.player.getActiveItem().getItem() == Items.BOW) {
                float pullProgress = BowItem.getPullProgress(mc.player.getItemUseTime());
                if (pullProgress >= 0.1F) {
                    boolean flag = mc.player.getActiveHand() == Hand.OFF_HAND;
                    this.updatePrediction(0, this.simulateThrow(new ItemStack(Items.ARROW), deltaTicks, pullProgress * 3.0, 0.05, flag), f2);
                }
            } else {
                ItemStack stack = null;
                boolean flag2 = false;
                if (mainHandStack.isOf(Items.CROSSBOW)) {
                    stack = mainHandStack;
                } else if (offHandStack.isOf(Items.CROSSBOW)) {
                    stack = offHandStack;
                    flag2 = true;
                }

                if (stack != null && isCrossbowLoaded(stack)) {
                    this.updatePrediction(0, this.simulateThrow(this.loadedProjectile(stack), deltaTicks, 3.15, 0.05, flag2), f2);
                }
            }
        }

        if (this.items.getValue("Trident") && mc.player.isUsingItem() && mc.player.getActiveItem().getItem() == Items.TRIDENT) {
            int itemUseTime = mc.player.getItemUseTime();
            if (itemUseTime > 0) {
                float f3 = Math.min(itemUseTime / 10.0F, 1.0F);
                if (f3 < 0.1F) {
                    f3 = 0.1F;
                }

                boolean flag3 = mc.player.getActiveHand() == Hand.OFF_HAND;
                this.updatePrediction(0, this.simulateThrow(new ItemStack(Items.TRIDENT), deltaTicks, 2.5 * f3, 0.05, flag3), f2);
            }
        }
    }

    private ItemStack loadedProjectile(ItemStack stack) {
        ChargedProjectilesComponent chargedProjectilesComponent = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
        return chargedProjectilesComponent != null && !chargedProjectilesComponent.getProjectiles().isEmpty() ? chargedProjectilesComponent.getProjectiles().getFirst() : new ItemStack(Items.ARROW);
    }

    private void predictFlyingProjectiles(float deltaTicks, float f) {
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity.getVelocity().lengthSquared() < 4.0E-4)) {
                double d;
                ItemStack stack;
                if (entity instanceof EnderPearlEntity) {
                    if (!this.items.getValue("Ender Pearl")) {
                        continue;
                    }

                    d = 0.03;
                    stack = new ItemStack(Items.ENDER_PEARL);
                } else if (entity instanceof TridentEntity tridentEntity) {
                    if (!this.items.getValue("Trident") || tridentEntity.isOnGround() || tridentEntity.isNoClip()) {
                        continue;
                    }

                    d = 0.05;
                    stack = new ItemStack(Items.TRIDENT);
                } else {
                    if (!(entity instanceof ArrowEntity) && !(entity instanceof PersistentProjectileEntity)
                        || !this.items.getValue("Arrows")
                        || entity instanceof ArrowEntity arrowEntity && arrowEntity.isOnGround()) {
                        continue;
                    }

                    d = 0.05;
                    stack = new ItemStack(Items.ARROW);
                }

                Vec3d lerpedPos = entity.getLerpedPos(deltaTicks);
                Vec3d velocity = entity.getVelocity();
                Entity entity2 = entity instanceof ProjectileEntity projectileEntity ? projectileEntity.getOwner() : null;
                this.updatePrediction(entity.getId(), this.simulate(lerpedPos, velocity, d, entity, entity2, stack), f);
            }
        }
    }

    private Prediction simulateThrow(ItemStack stack, float deltaTicks, double value, double d, boolean flag) {
        float yaw = mc.player.getYaw(deltaTicks);
        float pitch = mc.player.getPitch(deltaTicks);
        double x = -MathHelper.sin(yaw * (float) (Math.PI / 180.0)) * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
        double y = -MathHelper.sin(pitch * (float) (Math.PI / 180.0));
        double z = MathHelper.cos(yaw * (float) (Math.PI / 180.0)) * MathHelper.cos(pitch * (float) (Math.PI / 180.0));
        Vec3d vec = new Vec3d(x, y, z).normalize().multiply(value);
        Vec3d velocity = mc.player.getVelocity();
        vec = vec.add(velocity.x, mc.player.isOnGround() ? 0.0 : velocity.y, velocity.z);
        Vec3d lerpedPos = mc.player.getLerpedPos(deltaTicks);
        double y2 = lerpedPos.y + mc.player.getStandingEyeHeight();
        Vec3d start = new Vec3d(lerpedPos.x, y2, lerpedPos.z).add(new Vec3d(x, y, z).normalize().multiply(0.2));
        Prediction data = this.simulate(start, vec, d, mc.player, mc.player, stack);
        if (data == null) {
            return null;
        } else {
            Vec3d vec3 = new Vec3d(x, y, z).normalize();
            Vec3d vec4 = Vec3d.fromPolar(0.0F, yaw + 90.0F);
            if (flag) {
                vec4 = vec4.multiply(-1.0);
            }

            Vec3d vec5 = vec4.multiply(0.32).add(0.0, -0.18, 0.0).add(vec3.multiply(0.25));
            List<Vec3d> points = data.points;
            int i = Math.min(10, points.size());

            for (int j = 0; j < i; j++) {
                float value2 = 1.0F - (float)j / i;
                value2 *= value2;
                points.set(j, points.get(j).add(vec5.multiply(value2)));
            }

            return data;
        }
    }

    private Prediction simulate(Vec3d start, Vec3d vec, double d, Entity entity, Entity entity2, ItemStack icon) {
        List<Vec3d> vecs = new ArrayList<>(128);
        vecs.add(start);
        double value = 0.25;
        double value2 = Math.pow(0.99, value);
        double y = d * value;

        for (int i = 0; i < 200; i++) {
            for (int j = 0; j < 4; j++) {
                Vec3d end = start.add(vec.multiply(value));
                HitResult hitResult = mc.world.raycast(new RaycastContext(start, end, ShapeType.COLLIDER, FluidHandling.NONE, entity));
                Vec3d pos = hitResult.getType() == Type.BLOCK ? hitResult.getPos() : end;
                Entity hitEntity = null;
                Vec3d impact = null;
                double maxValue = Double.MAX_VALUE;
                Box expand = new Box(start, pos).expand(0.25);

                for (Entity otherEntity : mc.world
                    .getOtherEntities(
                        entity, expand, entity3 -> entity3 instanceof LivingEntity && entity3.isAlive() && entity3 != entity2 && !entity3.isSpectator()
                    )) {
                    Vec3d vec2 = otherEntity.getBoundingBox().expand(0.25).raycast(start, pos).orElse(null);
                    if (vec2 != null) {
                        double squaredDistanceTo = vec2.squaredDistanceTo(start);
                        if (squaredDistanceTo < maxValue) {
                            maxValue = squaredDistanceTo;
                            hitEntity = otherEntity;
                            impact = vec2;
                        }
                    }
                }

                if (hitEntity != null) {
                    vecs.add(impact);
                    return new Prediction(subdivide(vecs), impact, i + 1, hitEntity, icon);
                }

                if (hitResult.getType() == Type.BLOCK) {
                    vecs.add(pos);
                    return new Prediction(subdivide(vecs), pos, i + 1, null, icon);
                }

                vecs.add(end);
                start = end;
                vec = vec.multiply(value2).subtract(0.0, y, 0.0);
                if (end.y < mc.world.getBottomY() - 16) {
                    return null;
                }
            }
        }

        return null;
    }

    private void updateParticles(long spawn, Vec3d vec) {
        Iterator<Spot> iterator = this.impactParticles.iterator();

        while (iterator.hasNext()) {
            if (spawn - iterator.next().spawn() >= PARTICLE_LIFETIME_MS) {
                iterator.remove();
            }
        }

        if (!this.visiblePredictions.isEmpty() && spawn - this.lastParticleSpawnMs >= 55L) {
            this.lastParticleSpawnMs = spawn;
            ThreadLocalRandom current = ThreadLocalRandom.current();

            for (SmoothedPrediction visiblePrediction : this.visiblePredictions) {
                if (visiblePrediction.points.size() >= 4) {
                    for (int i = 0; i < 3; i++) {
                        if (this.impactParticles.size() >= MAX_PARTICLES) {
                            return;
                        }

                        Vec3d point = visiblePrediction.points.get(current.nextInt(visiblePrediction.points.size()));
                        Identifier texture = this.particleTexture.is("Random")
                            ? RANDOM_PARTICLE_TEXTURES.get(current.nextInt(RANDOM_PARTICLE_TEXTURES.size()))
                            : Identifier.of("client", "textures/predictions/" + PARTICLE_TEXTURE_NAMES.get(this.particleTexture.getValue()) + ".png");
                        this.impactParticles
                            .add(
                                new Spot(
                                    point.add(current.nextDouble(-0.08, 0.08), current.nextDouble(0.0, 0.12), current.nextDouble(-0.08, 0.08)),
                                    spawn,
                                    current.nextFloat() * 360.0F,
                                    texture
                                )
                            );
                    }
                }
            }
        }
    }

    private void renderParticles(Immediate immediate, Matrix4f matrix4f, Vec3d vec, long l) {
        if (!this.impactParticles.isEmpty()) {
            Camera camera = mc.gameRenderer.getCamera();
            int i = this.trajectoryColor() & 16777215;
            float particleSize = this.particleSize.getValue();

            for (Spot spot : this.impactParticles) {
                float f2 = (float)(l - spot.spawn()) / 900.0F;
                float f3 = MathHelper.clamp(f2 * 6.0F, 0.0F, 1.0F);
                float f4 = f3 * (1.0F - f2);
                if (!(f4 <= 0.02F)) {
                    int argb = (int)(f4 * 255.0F) << 24 | i;
                    BillboardEffects.draw(
                        immediate,
                        matrix4f,
                        spot.texture(),
                        camera,
                        vec,
                        spot.pos(),
                        particleSize * (0.85F + 0.15F * f3),
                        spot.rot() + f2 * 90.0F,
                        argb
                    );
                }
            }
        }
    }

    private static List<Vec3d> subdivide(List<Vec3d> vecs) {
        if (vecs.size() < 2) {
            return vecs;
        } else {
            List<Vec3d> vecs2 = new ArrayList<>(vecs.size() * 2);
            vecs2.add(vecs.getFirst());

            for (int i = 0; i + 1 < vecs.size(); i++) {
                Vec3d vec = vecs.get(i);
                Vec3d to = vecs.get(i + 1);
                vecs2.add(vec.lerp(to, 0.33));
                vecs2.add(vec.lerp(to, 0.66));
                vecs2.add(to);
            }

            return vecs2;
        }
    }

    private Ribbon buildRibbon(SmoothedPrediction helper2, Vec3d vec) {
        List<Vec3d> points = helper2.points;
        int i = 0;

        while (points.size() - i > 2 && points.get(i).squaredDistanceTo(vec) < 0.16) {
            i++;
        }

        int i2 = points.size() - i;
        if (i2 < 2) {
            return null;
        } else {
            boolean flag = helper2.hitEntity instanceof LivingEntity;
            int i3 = flag ? ColorUtil.getColor(64, 255, 64, 255) : this.trajectoryColor();
            Ribbon helper = new Ribbon();
            helper.red = colorChannel(i3, 16);
            helper.green = colorChannel(i3, 8);
            helper.blue = colorChannel(i3, 0);
            helper.rel = new Vec3d[i2];
            helper.side = new Vec3d[i2];
            helper.alpha = new float[i2];
            helper.halfW = new float[i2];
            double d = Math.tan(Math.toRadians(mc.options.getFov().getValue().floatValue()) / 2.0);
            double d2 = 2.0 * d / Math.max(1, mc.getWindow().getFramebufferHeight());
            float lineWidth = this.lineWidth.getValue();

            for (int j = 0; j < i2; j++) {
                helper.rel[j] = points.get(i + j).subtract(vec);
            }

            double d3 = 0.0;
            Vec3d vec2 = new Vec3d(0.0, 1.0, 0.0);

            for (int k = 0; k < i2; k++) {
                Vec3d vec3 = helper.rel[Math.min(k + 1, i2 - 1)].subtract(helper.rel[Math.max(k - 1, 0)]);
                Vec3d crossProduct = vec3.crossProduct(helper.rel[k]);
                if (crossProduct.lengthSquared() < 1.0E-8) {
                    crossProduct = vec2;
                } else {
                    crossProduct = crossProduct.normalize();
                }

                vec2 = crossProduct;
                helper.side[k] = crossProduct;
                helper.halfW[k] = (float)(0.5 * lineWidth * helper.rel[k].length() * d2);
                if (k > 0) {
                    d3 += points.get(i + k).distanceTo(points.get(i + k - 1));
                }

                helper.alpha[k] = (float)MathHelper.clamp((d3 - 0.1) / 0.55, 0.0, 1.0);
            }

            return helper;
        }
    }

    private static void addRibbonQuads(VertexConsumer vertexConsumer, Matrix4f matrix4f, Ribbon helper) {
        int length = helper.rel.length;

        for (int i = 0; i < length - 1; i++) {
            int alpha = (int)(helper.alpha[i] * 255.0F);
            int alpha2 = (int)(helper.alpha[i + 1] * 255.0F);
            if (alpha > 0 || alpha2 > 0) {
                float f = (float)i / (length - 1);
                float f2 = (float)(i + 1) / (length - 1);
                int red = brightenChannel(helper.red, f);
                int green = brightenChannel(helper.green, f);
                int blue = brightenChannel(helper.blue, f);
                int red2 = brightenChannel(helper.red, f2);
                int green2 = brightenChannel(helper.green, f2);
                int blue2 = brightenChannel(helper.blue, f2);
                Vec3d vec = helper.rel[i];
                Vec3d vec2 = helper.rel[i + 1];
                Vec3d vec3 = helper.side[i].multiply(helper.halfW[i]);
                Vec3d vec4 = helper.side[i + 1].multiply(helper.halfW[i + 1]);
                Vec3d vec5 = vec3.multiply(0.7);
                Vec3d vec6 = vec4.multiply(0.7);
                addColorVertex(vertexConsumer, matrix4f, vec.subtract(vec5), red, green, blue, alpha);
                addColorVertex(vertexConsumer, matrix4f, vec2.subtract(vec6), red2, green2, blue2, alpha2);
                addColorVertex(vertexConsumer, matrix4f, vec2.add(vec6), red2, green2, blue2, alpha2);
                addColorVertex(vertexConsumer, matrix4f, vec.add(vec5), red, green, blue, alpha);
                addColorVertex(vertexConsumer, matrix4f, vec.add(vec5), red, green, blue, alpha);
                addColorVertex(vertexConsumer, matrix4f, vec2.add(vec6), red2, green2, blue2, alpha2);
                addColorVertex(vertexConsumer, matrix4f, vec2.add(vec4), red2, green2, blue2, 0);
                addColorVertex(vertexConsumer, matrix4f, vec.add(vec3), red, green, blue, 0);
                addColorVertex(vertexConsumer, matrix4f, vec.subtract(vec5), red, green, blue, alpha);
                addColorVertex(vertexConsumer, matrix4f, vec2.subtract(vec6), red2, green2, blue2, alpha2);
                addColorVertex(vertexConsumer, matrix4f, vec2.subtract(vec4), red2, green2, blue2, 0);
                addColorVertex(vertexConsumer, matrix4f, vec.subtract(vec3), red, green, blue, 0);
            }
        }
    }

    private static void addGlowRibbonQuads(VertexConsumer vertexConsumer, Matrix4f matrix4f, Ribbon helper) {
        int length = helper.rel.length;

        for (int i = 0; i < length - 1; i++) {
            int alpha = (int)(helper.alpha[i] * 0.3F * 255.0F);
            int alpha2 = (int)(helper.alpha[i + 1] * 0.3F * 255.0F);
            if (alpha > 0 || alpha2 > 0) {
                Vec3d vec = helper.rel[i];
                Vec3d vec2 = helper.rel[i + 1];
                Vec3d vec3 = helper.side[i].multiply(helper.halfW[i] * 3.0F);
                Vec3d vec4 = helper.side[i + 1].multiply(helper.halfW[i + 1] * 3.0F);
                addColorVertex(vertexConsumer, matrix4f, vec, helper.red, helper.green, helper.blue, alpha);
                addColorVertex(vertexConsumer, matrix4f, vec2, helper.red, helper.green, helper.blue, alpha2);
                addColorVertex(vertexConsumer, matrix4f, vec2.add(vec4), helper.red, helper.green, helper.blue, 0);
                addColorVertex(vertexConsumer, matrix4f, vec.add(vec3), helper.red, helper.green, helper.blue, 0);
                addColorVertex(vertexConsumer, matrix4f, vec, helper.red, helper.green, helper.blue, alpha);
                addColorVertex(vertexConsumer, matrix4f, vec2, helper.red, helper.green, helper.blue, alpha2);
                addColorVertex(vertexConsumer, matrix4f, vec2.subtract(vec4), helper.red, helper.green, helper.blue, 0);
                addColorVertex(vertexConsumer, matrix4f, vec.subtract(vec3), helper.red, helper.green, helper.blue, 0);
            }
        }
    }

    private static int brightenChannel(int i, float f) {
        return i + (int)((255 - i) * 0.45F * f);
    }

    private static void addColorVertex(VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, int red, int green, int blue, int alpha) {
        vertexConsumer.vertex(matrix, (float)vec.x, (float)vec.y, (float)vec.z).color(red, green, blue, alpha);
    }

    private void addLandingFill(VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, SmoothedPrediction helper) {
        float indicatorSize = this.indicatorSize.getValue();
        if (!(indicatorSize <= 0.01F)) {
            Vec3d impact = helper.impact;
            boolean flag = helper.hitEntity instanceof LivingEntity;
            int i = flag ? ColorUtil.getColor(64, 255, 64, 160) : ColorUtil.multAlpha(this.trajectoryColor(), 0.6F);
            int i2 = flag ? ColorUtil.getColor(64, 255, 64, 40) : ColorUtil.multAlpha(this.trajectoryColor(), 0.15F);
            float x = (float)(impact.x - vec.x);
            float y = (float)(impact.y - vec.y) + 0.02F;
            float z = (float)(impact.z - vec.z);
            int red = colorChannel(i, 16);
            int green = colorChannel(i, 8);
            int blue = colorChannel(i, 0);
            int alpha = alphaOrOpaque(i);
            int red2 = colorChannel(i2, 16);
            int green2 = colorChannel(i2, 8);
            int blue2 = colorChannel(i2, 0);
            int alpha2 = alphaOrOpaque(i2);

            for (int j = 0; j < 24; j++) {
                double d = (Math.PI * 2) * j / 24.0;
                double d2 = (Math.PI * 2) * (j + 1) / 24.0;
                float x2 = x + (float)(Math.cos(d) * indicatorSize);
                float z2 = z + (float)(Math.sin(d) * indicatorSize);
                float x3 = x + (float)(Math.cos(d2) * indicatorSize);
                float z3 = z + (float)(Math.sin(d2) * indicatorSize);
                vertexConsumer.vertex(matrix, x, y, z).color(red, green, blue, alpha);
                vertexConsumer.vertex(matrix, x2, y, z2).color(red2, green2, blue2, alpha2);
                vertexConsumer.vertex(matrix, x3, y, z3).color(red2, green2, blue2, alpha2);
                vertexConsumer.vertex(matrix, x, y, z).color(red, green, blue, alpha);
            }
        }
    }

    private void addLandingOutline(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, SmoothedPrediction helper) {
        float indicatorSize = this.indicatorSize.getValue();
        if (!(indicatorSize <= 0.01F)) {
            Vec3d impact = helper.impact;
            boolean flag = helper.hitEntity instanceof LivingEntity;
            int i = flag ? ColorUtil.getColor(64, 255, 64, 160) : ColorUtil.multAlpha(this.trajectoryColor(), 0.6F);
            int i2 = flag ? ColorUtil.getColor(64, 255, 64, 200) : ColorUtil.multAlpha(i, 1.0F);
            float f2 = (float)(impact.x - vec.x);
            float f3 = (float)(impact.y - vec.y) + 0.02F;
            float f4 = (float)(impact.z - vec.z);
            int red = colorChannel(i2, 16);
            int green = colorChannel(i2, 8);
            int blue = colorChannel(i2, 0);
            int alpha = alphaOrOpaque(i2);
            float f5 = Math.max(0.15F, indicatorSize * 0.35F);
            addLine(vertexConsumer, matrix4f, f2 - f5, f3, f4, f2 + f5, f3, f4, red, green, blue, alpha);
            addLine(vertexConsumer, matrix4f, f2, f3, f4 - f5, f2, f3, f4 + f5, red, green, blue, alpha);
        }
    }

    private static void addLine(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        float x,
        float y,
        float z,
        float x2,
        float y2,
        float z2,
        int red,
        int green,
        int blue,
        int alpha
    ) {
        vertexConsumer.vertex(matrix, x, y, z).color(red, green, blue, alpha);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(red, green, blue, alpha);
    }

    private static int colorChannel(int i, int i2) {
        return i >> i2 & 0xFF;
    }

    private static int alphaOrOpaque(int i) {
        int i2 = i >> 24 & 0xFF;
        return i2 == 0 ? 255 : i2;
    }

    private static boolean isCrossbowLoaded(ItemStack stack) {
        ChargedProjectilesComponent chargedProjectilesComponent = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
        return chargedProjectilesComponent != null && !chargedProjectilesComponent.isEmpty();
    }

    @Environment(EnvType.CLIENT)
    private record Prediction(List<Vec3d> points, Vec3d impact, int ticks, Entity hitEntity, ItemStack icon) {
    }

    @Environment(EnvType.CLIENT)
    private static final class Ribbon {
        Vec3d[] rel;
        Vec3d[] side;
        float[] alpha;
        float[] halfW;
        int red;
        int green;
        int blue;
    }

    @Environment(EnvType.CLIENT)
    private static final class SmoothedPrediction {
        List<Vec3d> points = new ArrayList<>();
        Vec3d impact = Vec3d.ZERO;
        int ticks;
        Entity hitEntity;
        ItemStack icon = ItemStack.EMPTY;
        boolean active;

        static SmoothedPrediction from(Prediction data) {
            SmoothedPrediction helper = new SmoothedPrediction();
            helper.points = new ArrayList<>(data.points());
            helper.impact = data.impact();
            helper.ticks = data.ticks();
            helper.hitEntity = data.hitEntity();
            helper.icon = data.icon().copy();
            return helper;
        }

        void blendToward(Prediction data, float f, float f2) {
            float delta = 1.0F - (float)Math.exp(-f * f2);
            if (this.impact.squaredDistanceTo(data.impact()) > 4096.0) {
                this.points = new ArrayList<>(data.points());
                this.impact = data.impact();
            } else {
                this.impact = this.impact.lerp(data.impact(), delta);
                this.blendPoints(data.points(), delta);
            }

            this.ticks = data.ticks();
            this.hitEntity = data.hitEntity();
            this.icon = data.icon().copy();
        }

        private void blendPoints(List<Vec3d> vecs, float f) {
            if (vecs.isEmpty()) {
                this.points.clear();
            } else {
                int i = Math.max(this.points.size(), vecs.size());
                if (i <= 1) {
                    this.points = new ArrayList<>(vecs);
                } else {
                    List<Vec3d> vecs2 = resample(this.points, i);
                    List<Vec3d> vecs3 = resample(vecs, i);
                    this.points = new ArrayList<>(i);

                    for (int j = 0; j < i; j++) {
                        float delta = f * (0.15F + 0.85F * j / (i - 1));
                        this.points.add(vecs2.get(j).lerp(vecs3.get(j), delta));
                    }
                }
            }
        }

        private static List<Vec3d> resample(List<Vec3d> vecs, int i) {
            if (vecs.isEmpty()) {
                return new ArrayList<>();
            } else if (vecs.size() != 1 && i > 1) {
                double d = 0.0;

                for (int j = 0; j + 1 < vecs.size(); j++) {
                    d += vecs.get(j).distanceTo(vecs.get(j + 1));
                }

                List<Vec3d> vecs2 = new ArrayList<>(i);
                vecs2.add(vecs.getFirst());

                for (int k = 1; k < i - 1; k++) {
                    vecs2.add(pointAtDistance(vecs, d * k / (i - 1)));
                }

                vecs2.add(vecs.getLast());
                return vecs2;
            } else {
                List<Vec3d> vecs3 = new ArrayList<>(i);
                Vec3d first = vecs.getFirst();

                for (int l = 0; l < i; l++) {
                    vecs3.add(first);
                }

                return vecs3;
            }
        }

        private static Vec3d pointAtDistance(List<Vec3d> vecs, double d) {
            double d2 = 0.0;

            for (int i = 0; i + 1 < vecs.size(); i++) {
                Vec3d vec = vecs.get(i);
                Vec3d vec2 = vecs.get(i + 1);
                double distanceTo = vec.distanceTo(vec2);
                if (d2 + distanceTo >= d) {
                    double delta = distanceTo <= 1.0E-8 ? 0.0 : (d - d2) / distanceTo;
                    return vec.lerp(vec2, delta);
                }

                d2 += distanceTo;
            }

            return vecs.getLast();
        }
    }

    @Environment(EnvType.CLIENT)
    private record Spot(Vec3d pos, long spawn, float rot, Identifier texture) {
    }
}
