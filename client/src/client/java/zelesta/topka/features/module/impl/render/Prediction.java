package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.EggEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.entity.projectile.thrown.ExperienceBottleEntity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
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
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.ItemRender;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Prediction",
    desc = "Projectile landing spot",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Prediction extends Module {
    private static final int MAX_SIMULATION_TICKS = 300;
    private static final double LABEL_HEIGHT = 3.0;
    private final MultiBooleanSetting thrownItems = new MultiBooleanSetting(
        this,
        "Projectiles",
        new BooleanSetting("Ender pearl", true),
        new BooleanSetting("Arrow", true),
        new BooleanSetting("Trident", true),
        new BooleanSetting("Splash potion", true),
        new BooleanSetting("XP bottle", true),
        new BooleanSetting("Snowball", true),
        new BooleanSetting("Egg", true),
        new BooleanSetting("Thrown items", false)
    );
    public final ModeSetting owner = new ModeSetting(this, "Owner", "All", "Only mine", "Only others");
    public final SliderSetting range = new SliderSetting(this, "Range", 128.0F, 16.0F, 256.0F, 1.0F);
    public final BooleanSetting visibleOnly = new BooleanSetting(this, "Visible only", false);
    public final ModeSetting lineStyle = new ModeSetting(this, "Line style", "Ribbon", "Line");
    public final SliderSetting ribbonWidth = new SliderSetting(this, "Ribbon width", 1.0F, 0.3F, 3.0F, 0.05F)
        .setVisible(() -> this.lineStyle.is("Ribbon"));
    public final BooleanSetting landingRing = new BooleanSetting(this, "Landing ring", true);
    public final BooleanSetting landingMarker = new BooleanSetting(this, "Landing marker", true);
    public final ModeSetting teleportEffect = new ModeSetting(this, "Teleport effect", "Portal", "Rings", "Vortex", "Off");
    public final BooleanSetting splashRadius = new BooleanSetting(this, "Splash effect radius", true);
    public final SliderSetting effectRadius = new SliderSetting(this, "Effect radius", 4.0F, 1.0F, 8.0F, 0.5F)
        .setVisible(this.splashRadius::getValue);
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -10040065).setVisible(() -> this.colorMode.is("Custom"));
    private static final RenderPipeline MARKER_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "prediction"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer MARKER_LAYER = RenderLayer.of(
        "prediction", RenderSetup.builder(MARKER_PIPELINE).expectedBufferSize(16384).build()
    );
    private static final RenderPipeline RIBBON_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "prediction_ribbon"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer RIBBON_LAYER = RenderLayer.of(
        "prediction_ribbon", RenderSetup.builder(RIBBON_PIPELINE).expectedBufferSize(65536).build()
    );
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private final List<Trajectory> trajectories = new ArrayList<>();
    private final Map<Integer, Vec3d> smoothedLandings = new HashMap<>();
    private final Map<Integer, Spot> playerPositions = new HashMap<>();
    private final Map<Integer, PearlSighting> pearlPositions = new HashMap<>();
    private final PredictionEffects predictionEffects = new PredictionEffects();
    private final ItemStack pearlStack = new ItemStack(Items.ENDER_PEARL);
    private final ItemStack arrowIcon = new ItemStack(Items.ARROW);
    private final ItemStack tridentIcon = new ItemStack(Items.TRIDENT);
    private final ItemStack potionIcon = new ItemStack(Items.SPLASH_POTION);
    private final ItemStack experienceBottleIcon = new ItemStack(Items.EXPERIENCE_BOTTLE);
    private final ItemStack snowballIcon = new ItemStack(Items.SNOWBALL);
    private final ItemStack eggIcon = new ItemStack(Items.EGG);

    public static Prediction get() {
        return Instance.get(Prediction.class);
    }

    @Override
    protected void onDisable() {
        this.reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.reset();
    }

    private void reset() {
        this.trajectories.clear();
        this.smoothedLandings.clear();
        this.playerPositions.clear();
        this.pearlPositions.clear();
        this.predictionEffects.clear();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null && mc.player != null && !this.teleportEffect.is("Off")) {
            long currentTimeMillis = System.currentTimeMillis();
            this.pearlPositions.values().removeIf(spot2 -> spot2.expires() <= currentTimeMillis);
            if (this.thrownItems.getValue("Ender pearl")) {
                for (Entity entity : mc.world.getEntities()) {
                    if (entity instanceof EnderPearlEntity enderPearlEntity && enderPearlEntity.getOwner() != null && this.shouldPredict(enderPearlEntity)) {
                        this.pearlPositions.put(enderPearlEntity.getOwner().getId(), new PearlSighting(enderPearlEntity.getEntityPos(), currentTimeMillis + 450L));
                    }
                }
            }

            Set<Integer> set = new HashSet<>();
            Vec3d entityPos = mc.player.getEntityPos();
            double d = (double)this.range.getValue().floatValue() * this.range.getValue().floatValue();

            for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
                boolean flag = player == mc.player;
                if ((flag || !this.owner.is("Only mine")) && (!flag || !this.owner.is("Only others"))) {
                    Vec3d pos = player.getEntityPos();
                    if (!(pos.squaredDistanceTo(entityPos) > d)) {
                        int getId = player.getId();
                        set.add(getId);
                        Spot spot = this.playerPositions.put(getId, new Spot(player, pos));
                        if (spot != null && spot.player() == player && !player.isSpectator() && player.isAlive()) {
                            double squaredDistanceTo = spot.pos().squaredDistanceTo(pos);
                            PearlSighting pearlPosition = this.pearlPositions.get(getId);
                            boolean flag2 = pearlPosition != null && squaredDistanceTo > 2.25 && pearlPosition.pos().squaredDistanceTo(pos) < 16.0;
                            if (squaredDistanceTo >= 64.0 || flag2) {
                                this.predictionEffects.teleport(spot.pos(), pos);
                                this.pearlPositions.remove(getId);
                            }
                        }
                    }
                }
            }

            this.playerPositions.keySet().retainAll(set);
        } else {
            this.playerPositions.clear();
            this.pearlPositions.clear();
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        this.trajectories.clear();
        if (mc.player != null && mc.world != null) {
            Set<Integer> set = new HashSet<>();

            for (Entity entity : mc.world.getEntities()) {
                if (this.shouldPredict(entity)) {
                    List<Vec3d> simulatePath = this.simulatePath(entity);
                    Vec3d vec = simulatePath.isEmpty() ? entity.getEntityPos() : simulatePath.get(simulatePath.size() - 1);
                    Vec3d smoothedLanding = this.smoothedLandings.get(entity.getId());
                    Vec3d landing = smoothedLanding != null && !(smoothedLanding.squaredDistanceTo(vec) > 64.0) ? smoothedLanding.lerp(vec, 0.35) : vec;
                    this.smoothedLandings.put(entity.getId(), landing);
                    set.add(entity.getId());
                    this.trajectories.add(new Trajectory(entity, simulatePath, landing));
                }
            }

            this.smoothedLandings.keySet().retainAll(set);
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            int color = this.resolveColor();
            int red = color >> 16 & 0xFF;
            int green = color >> 8 & 0xFF;
            int blue = color & 0xFF;
            this.drawLandingMarkers(immediate, positionMatrix, cameraPos, color);
            if (!this.trajectories.isEmpty()) {
                if (this.lineStyle.is("Ribbon")) {
                    VertexConsumer buffer = immediate.getBuffer(RIBBON_LAYER);

                    for (Trajectory data : this.trajectories) {
                        this.drawRibbon(
                            buffer, positionMatrix, cameraPos, data.entity().getLerpedPos(event.getTickDelta()), data.path(), red, green, blue
                        );
                    }

                    immediate.draw();
                }

                VertexConsumer vertexConsumer = immediate.getBuffer(MARKER_LAYER);

                for (Trajectory trajectory : this.trajectories) {
                    if (this.lineStyle.is("Line")) {
                        Vec3d vec3 = null;

                        for (Vec3d vec4 : trajectory.path()) {
                            if (vec3 != null) {
                                addVertexPair(vertexConsumer, positionMatrix, cameraPos, vec3, vec4, red, green, blue, 255);
                            }

                            vec3 = vec4;
                        }
                    }

                    if (this.landingRing.getValue()) {
                        this.drawCircle(vertexConsumer, positionMatrix, cameraPos, trajectory.landing(), 0.45, red, green, blue, 220);
                    }

                    if (trajectory.entity() instanceof PotionEntity && this.splashRadius.getValue()) {
                        this.drawCircle(
                            vertexConsumer, positionMatrix, cameraPos, trajectory.landing(), this.effectRadius.getValue().floatValue(), red, green, blue, 140
                        );
                    }
                }

                immediate.draw();
            }
        }
    }

    private void drawLandingMarkers(Immediate immediate, Matrix4f matrix4f, Vec3d vec, int i) {
        if (!this.teleportEffect.is("Off")) {
            long currentTimeMillis = System.currentTimeMillis();
            boolean active = this.predictionEffects.active(currentTimeMillis);
            if (active || !this.trajectories.isEmpty()) {
                if (active) {
                    this.predictionEffects.render(immediate, matrix4f, vec, currentTimeMillis, this.teleportEffect.getValue(), i);
                }

                int i2 = 0;

                for (Trajectory data : this.trajectories) {
                    if (i2 >= 32) {
                        break;
                    }

                    if (data.entity() instanceof EnderPearlEntity && data.landing().y > mc.world.getBottomY()) {
                        PredictionEffects.preview(immediate, matrix4f, vec, data.landing(), currentTimeMillis % 6000L / 1000.0, i);
                        i2++;
                    }
                }

                immediate.draw();
            }
        }
    }

    private void drawRibbon(VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Vec3d vec2, List<Vec3d> vecs, int red, int green, int blue) {
        int i4 = vecs.size();
        if (i4 != 0) {
            float f = 0.045F * this.ribbonWidth.getValue();
            Vec3d vec3 = vec2;

            for (int j = 0; j < i4; j++) {
                Vec3d vec4 = vecs.get(j);
                Vec3d vec5 = vec4.subtract(vec3);
                if (vec5.lengthSquared() < 1.0E-6) {
                    vec3 = vec4;
                } else {
                    Vec3d vec6 = vec3.add(vec4).multiply(0.5);
                    Vec3d crossProduct = vec5.crossProduct(vec6.subtract(vec));
                    double d = crossProduct.length();
                    if (d < 1.0E-6) {
                        vec3 = vec4;
                    } else {
                        crossProduct = crossProduct.multiply(f / d);
                        float f2 = (float)j / i4;
                        float f3 = (float)(j + 1) / i4;
                        int alpha = Math.round(230.0F * (1.0F - 0.65F * f2));
                        int alpha2 = Math.round(230.0F * (1.0F - 0.65F * f3));
                        addVertex(vertexConsumer, matrix4f, vec, vec3.add(crossProduct), red, green, blue, alpha);
                        addVertex(vertexConsumer, matrix4f, vec, vec4.add(crossProduct), red, green, blue, alpha2);
                        addVertex(vertexConsumer, matrix4f, vec, vec4.subtract(crossProduct), red, green, blue, alpha2);
                        addVertex(vertexConsumer, matrix4f, vec, vec3.subtract(crossProduct), red, green, blue, alpha);
                        vec3 = vec4;
                    }
                }
            }
        }
    }

    private static void addVertex(VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, Vec3d vec2, int red, int green, int blue, int alpha) {
        vertexConsumer.vertex(matrix, (float)(vec2.x - vec.x), (float)(vec2.y - vec.y), (float)(vec2.z - vec.z)).color(red, green, blue, alpha);
    }

    private static void addVertexPair(
        VertexConsumer vertexConsumer, Matrix4f matrix4f, Vec3d vec, Vec3d vec2, Vec3d vec3, int red, int green, int blue, int alpha
    ) {
        addVertex(vertexConsumer, matrix4f, vec, vec2, red, green, blue, alpha);
        addVertex(vertexConsumer, matrix4f, vec, vec3, red, green, blue, alpha);
    }

    private int resolveColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private void drawCircle(VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, Vec3d vec2, double d, int red, int green, int blue, int alpha) {
        int b = 32;
        double d2 = vec2.x + d;
        double z = vec2.z;
        float y = (float)(vec2.y + 0.05 - vec.y);

        for (int i = 1; i <= b; i++) {
            double d3 = (Math.PI * 2) * i / b;
            double d4 = vec2.x + Math.cos(d3) * d;
            double d5 = vec2.z + Math.sin(d3) * d;
            vertexConsumer.vertex(matrix, (float)(d2 - vec.x), y, (float)(z - vec.z)).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, (float)(d4 - vec.x), y, (float)(d5 - vec.z)).color(red, green, blue, alpha);
            d2 = d4;
            z = d5;
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && mc.world != null && this.landingMarker.getValue()) {
            for (Trajectory data : this.trajectories) {
                Entity entity = data.entity();
                float f = data.path().size() * 0.05F;
                Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(data.landing().add(0.0, LABEL_HEIGHT, 0.0));
                if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                    ItemStack stack = entity instanceof ItemEntity itemEntity
                        ? itemEntity.getStack()
                        : (
                            entity instanceof EnderPearlEntity
                                ? this.pearlStack
                                : (
                                    entity instanceof ArrowEntity
                                        ? this.arrowIcon
                                        : (
                                            entity instanceof TridentEntity
                                                ? this.tridentIcon
                                                : (
                                                    entity instanceof PotionEntity
                                                        ? this.potionIcon
                                                        : (
                                                            entity instanceof ExperienceBottleEntity
                                                                ? this.experienceBottleIcon
                                                                : (entity instanceof SnowballEntity ? this.snowballIcon : this.eggIcon)
                                                        )
                                                )
                                        )
                                )
                        );
                    String text = String.format("%.1fs", f);
                    float width = Fonts.sf_regular.getWidth(text, 6.0F);
                    float f2 = 9.0F + width + 8.0F;
                    float f3 = (float)worldSpaceToScreenSpace.x - f2 / 2.0F;
                    float y = (float)worldSpaceToScreenSpace.y;
                    RenderUtil.Shapes.rect(f3, y, f2, 12.0F, ColorUtil.getColor(0, 120), 3.0F);
                    RenderUtil.Shapes.rect((float)worldSpaceToScreenSpace.x - 0.75F, y + 12.0F, 1.5F, 5.0F, ColorUtil.replAlpha(this.resolveColor(), 200));
                    RenderUtil.Shapes.rect((float)worldSpaceToScreenSpace.x - 1.5F, y + 16.5F, 3.0F, 3.0F, ColorUtil.replAlpha(this.resolveColor(), 230), 1.5F);
                    ItemRender.drawItemWithContext(event.getDrawContext(), stack, f3 + 3.0F, y + 1.5F, 0.4F, 1.0F);
                    Fonts.sf_regular.draw(text, f3 + 12.0F, y + 3.0F, 6.0F, ColorUtil.getColor(255, 255));
                }
            }
        }
    }

    private boolean shouldPredict(Entity entity) {
        if (entity == null || !entity.isAlive()) {
            return false;
        } else if (!this.isEnabledProjectile(entity)) {
            return false;
        } else {
            double floatValue = this.range.getValue().floatValue();
            if (mc.player.squaredDistanceTo(entity) > floatValue * floatValue) {
                return false;
            } else if (this.visibleOnly.getValue() && !mc.player.canSee(entity)) {
                return false;
            } else {
                if (!this.owner.is("All")) {
                    boolean isOwnProjectile = this.isOwnProjectile(entity);
                    if (this.owner.is("Only mine") != isOwnProjectile) {
                        return false;
                    }
                }

                return true;
            }
        }
    }

    private boolean isEnabledProjectile(Entity entity) {
        if (entity instanceof EnderPearlEntity) {
            return this.thrownItems.getValue("Ender pearl");
        } else if (entity instanceof ArrowEntity arrowEntity) {
            return this.thrownItems.getValue("Arrow") && !arrowEntity.isOnGround();
        } else if (entity instanceof TridentEntity tridentEntity) {
            return this.thrownItems.getValue("Trident") && !tridentEntity.isOnGround();
        } else if (entity instanceof PotionEntity) {
            return this.thrownItems.getValue("Splash potion");
        } else if (entity instanceof ExperienceBottleEntity) {
            return this.thrownItems.getValue("XP bottle");
        } else if (entity instanceof SnowballEntity) {
            return this.thrownItems.getValue("Snowball");
        } else if (entity instanceof EggEntity) {
            return this.thrownItems.getValue("Egg");
        } else {
            return !(entity instanceof ItemEntity itemEntity)
                ? false
                : this.thrownItems.getValue("Thrown items") && !itemEntity.isOnGround() && itemEntity.getVelocity().lengthSquared() > 0.01;
        }
    }

    private boolean isOwnProjectile(Entity entity) {
        if (entity instanceof ProjectileEntity projectileEntity) {
            return projectileEntity.getOwner() == mc.player;
        } else {
            return entity instanceof ItemEntity itemEntity ? itemEntity.getOwner() == mc.player : false;
        }
    }

    private List<Vec3d> simulatePath(Entity entity) {
        List<Vec3d> vecs = new ArrayList<>();
        Vec3d entityPos = entity.getEntityPos();
        Vec3d velocity = entity.getVelocity();
        boolean flag = entity instanceof EnderPearlEntity;
        boolean flag2 = entity instanceof TridentEntity;
        boolean flag3 = entity instanceof ExperienceBottleEntity;
        boolean flag4 = entity instanceof ItemEntity;
        boolean flag5 = entity instanceof SnowballEntity || entity instanceof EggEntity;
        double y = !flag && !flag5 ? (flag3 ? -0.07 : (flag4 ? -0.04 : -0.05)) : -0.03;
        double value = flag4 ? 0.98 : 0.99;

        for (int i = 0; i < MAX_SIMULATION_TICKS; i++) {
            Vec3d pos = entityPos.add(velocity);
            if (this.isInWater(pos) && !flag2) {
                velocity = velocity.multiply(flag ? 0.8 : 0.6);
            } else {
                velocity = velocity.multiply(value);
            }

            if (!entity.hasNoGravity()) {
                velocity = velocity.add(0.0, y, 0.0);
            }

            BlockHitResult blockHitResult = this.raycast(entityPos, pos);
            boolean flag6 = blockHitResult.getType() == Type.BLOCK;
            if (flag6 || pos.y <= mc.world.getBottomY()) {
                vecs.add(flag6 ? blockHitResult.getPos() : pos);
                break;
            }

            vecs.add(pos);
            entityPos = pos;
        }

        return vecs;
    }

    private boolean isInWater(Vec3d pos) {
        return mc.world.getBlockState(BlockPos.ofFloored(pos)).isOf(Blocks.WATER);
    }

    private BlockHitResult raycast(Vec3d start, Vec3d end) {
        RaycastContext context = new RaycastContext(start, end, ShapeType.COLLIDER, FluidHandling.NONE, mc.player);
        return mc.world.raycast(context);
    }

    @Environment(EnvType.CLIENT)
    private record Trajectory(Entity entity, List<Vec3d> path, Vec3d landing) {
    }

    @Environment(EnvType.CLIENT)
    private record Spot(Entity player, Vec3d pos) {
    }

    @Environment(EnvType.CLIENT)
    private record PearlSighting(Vec3d pos, long expires) {
    }
}
