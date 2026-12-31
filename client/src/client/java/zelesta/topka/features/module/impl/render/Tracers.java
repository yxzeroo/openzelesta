package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.AmbientEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zelesta.engine.Client;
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
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.player.TeamUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Tracers",
    category = Category.RENDER,
    desc = "Entity tracer lines"
)
@Environment(EnvType.CLIENT)
public class Tracers extends Module {
    public final MultiBooleanSetting targets = new MultiBooleanSetting(
        this,
        "Targets",
        BooleanSetting.of("Players", true),
        BooleanSetting.of("Friends", true),
        BooleanSetting.of("Monsters", false),
        BooleanSetting.of("Animals", false)
    );
    public final ModeSetting stemAnchor = new ModeSetting(this, "Start point", "Crosshair", "Screen center", "Feet");
    public final ModeSetting targetAnchor = new ModeSetting(this, "Target point", "Feet", "Center", "Head");
    public final BooleanSetting onlyNotVisible = new BooleanSetting(this, "Only offscreen", false);
    public final BooleanSetting onlyNetherite = new BooleanSetting(this, "Only netherite", false);
    public final BooleanSetting pinkElytra = new BooleanSetting(this, "Pink elytra", false);
    public final BooleanSetting throughWalls = new BooleanSetting(this, "Through walls", true);
    public final BooleanSetting lineGlow = new BooleanSetting(this, "Line glow", true);
    public final SliderSetting lineWidth = new SliderSetting(this, "Line width", 1.5F, 0.5F, 5.0F, 0.1F);
    public final SliderSetting glowWidth = new SliderSetting(this, "Glow width", 3.5F, 1.0F, 8.0F, 0.5F);
    public final SliderSetting maxDistance = new SliderSetting(this, "Max distance", 150.0F, 20.0F, 300.0F, 5.0F);
    public final ModeSetting colorMode = new ModeSetting(this, "Color mode", "Theme", "Entity type", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting playersColor = new ColorSetting(this, "Players color", -48060)
        .setVisible(() -> this.colorMode.is("Entity type"));
    public final ColorSetting friendsColor = new ColorSetting(this, "Friends color", -12255420)
        .setVisible(() -> this.colorMode.is("Entity type"));
    public final ColorSetting mobsColor = new ColorSetting(this, "Mobs color", -22016).setVisible(() -> this.colorMode.is("Entity type"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.colorMode.is("Custom"));
    public final ModeSetting teammates = new ModeSetting(this, "Teammates", "Normal", "Team color", "Hide");
    public final ColorSetting teammateColor = new ColorSetting(this, "Teammate color", -13395457)
        .setVisible(() -> this.teammates.is("Team color"));
    public final BooleanSetting offscreenArrows = new BooleanSetting(this, "Offscreen arrows", true);
    public final SliderSetting arrowRadius = new SliderSetting(this, "Arrow radius", 120.0F, 50.0F, 250.0F, 5.0F)
        .setVisible(() -> this.offscreenArrows.getValue());
    public final SliderSetting arrowSize = new SliderSetting(this, "Arrow size", 12.0F, 6.0F, 24.0F, 1.0F)
        .setVisible(() -> this.offscreenArrows.getValue());
    public final BooleanSetting showDistance = new BooleanSetting(this, "Show distance", true)
        .setVisible(() -> this.offscreenArrows.getValue());
    public final BooleanSetting showNames = new BooleanSetting(this, "Show names", false).setVisible(() -> this.offscreenArrows.getValue());
    private final BufferAllocator bufferAllocator = new BufferAllocator(131072);
    private final List<Entry> tracerEntries = new ArrayList<>();
    private static final Identifier ARROW_TEXTURE = Identifier.of("client", "textures/arrow.png");
    private static final RenderPipeline RIBBON_NO_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "tracers_ribbon_no_depth"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline RIBBON_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "tracers_ribbon_depth"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline GLOW_NO_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "tracers_glow_no_depth"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderPipeline GLOW_DEPTH_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "tracers_glow_depth"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer RIBBON_NO_DEPTH_LAYER = RenderLayer.of(
        "tracers_ribbon_no_depth", RenderSetup.builder(RIBBON_NO_DEPTH_PIPELINE).expectedBufferSize(16384).build()
    );
    private static final RenderLayer RIBBON_DEPTH_LAYER = RenderLayer.of(
        "tracers_ribbon_depth", RenderSetup.builder(RIBBON_DEPTH_PIPELINE).expectedBufferSize(16384).build()
    );
    private static final RenderLayer GLOW_NO_DEPTH_LAYER = RenderLayer.of(
        "tracers_glow_no_depth", RenderSetup.builder(GLOW_NO_DEPTH_PIPELINE).expectedBufferSize(16384).build()
    );
    private static final RenderLayer GLOW_DEPTH_LAYER = RenderLayer.of(
        "tracers_glow_depth", RenderSetup.builder(GLOW_DEPTH_PIPELINE).expectedBufferSize(16384).build()
    );

    public static Tracers get() {
        return Instance.get(Tracers.class);
    }

    @Override
    public void onDisable() {
        this.tracerEntries.clear();
        this.bufferAllocator.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.tracerEntries.clear();
        this.bufferAllocator.clear();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            this.collectTargets(event.getTickDelta());
            if (!this.tracerEntries.isEmpty()) {
                MatrixStack matrixStack = event.getMatrixStack();
                Camera camera = mc.gameRenderer.getCamera();
                Vec3d cameraPos = camera.getCameraPos();
                Vec3d vec3d = this.stemOrigin(camera);
                Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                RenderLayer renderLayer = this.throughWalls.getValue() ? RIBBON_NO_DEPTH_LAYER : RIBBON_DEPTH_LAYER;
                RenderLayer renderLayer2 = this.throughWalls.getValue() ? GLOW_NO_DEPTH_LAYER : GLOW_DEPTH_LAYER;
                if (this.lineGlow.getValue()) {
                    VertexConsumer buffer = immediate.getBuffer(renderLayer2);
                    float f = this.glowWidth.getValue() * 0.008F;

                    for (Entry entry : this.tracerEntries) {
                        int i = ColorUtil.multAlpha(entry.color, 0.35F);
                        this.addRibbonSegment(buffer, positionMatrix, vec3d, entry.pos, cameraPos, f, i);
                    }
                }

                VertexConsumer vertexConsumer = immediate.getBuffer(renderLayer);
                float f2 = this.lineWidth.getValue() * 0.004F;

                for (Entry entry2 : this.tracerEntries) {
                    this.addRibbonSegment(vertexConsumer, positionMatrix, vec3d, entry2.pos, cameraPos, f2, entry2.color);
                }

                immediate.draw();
            }
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && mc.world != null && this.offscreenArrows.getValue() && !this.tracerEntries.isEmpty()) {
            float scaledWidth = mc.getWindow().getScaledWidth();
            float scaledHeight = mc.getWindow().getScaledHeight();
            float f = scaledWidth * 0.5F;
            float f2 = scaledHeight * 0.5F;
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            float yaw = camera.getYaw();
            float arrowRadius = this.arrowRadius.getValue();
            float arrowSize = this.arrowSize.getValue();

            for (Entry entry : this.tracerEntries) {
                Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(entry.pos);
                boolean flag = worldSpaceToScreenSpace.z <= 0.0 || worldSpaceToScreenSpace.x < 0.0 || worldSpaceToScreenSpace.x > scaledWidth || worldSpaceToScreenSpace.y < 0.0 || worldSpaceToScreenSpace.y > scaledHeight;
                if (flag) {
                    double d = entry.pos.x - cameraPos.x;
                    double d2 = entry.pos.z - cameraPos.z;
                    float f5 = (float)Math.toDegrees(Math.atan2(d2, d)) - 90.0F;
                    float f6 = MathHelper.wrapDegrees(f5 - yaw);
                    float radians = (float)Math.toRadians(f6);
                    float f7 = f + (float)Math.cos(radians - (Math.PI / 2)) * arrowRadius;
                    float f8 = f2 + (float)Math.sin(radians - (Math.PI / 2)) * arrowRadius;
                    this.drawArrow(event.getDrawContext(), f7, f8, f6, arrowSize, entry.color);
                    double distanceTo = cameraPos.distanceTo(entry.pos);
                    if (this.showDistance.getValue() || this.showNames.getValue()) {
                        String name = "";
                        if (this.showNames.getValue()) {
                            name = entry.name;
                        }

                        if (this.showDistance.getValue()) {
                            String text2 = String.format("%.0fm", distanceTo);
                            name = name.isEmpty() ? text2 : name + " " + text2;
                        }

                        Fonts.sf_medium.drawCentered(name, f7, f8 + arrowSize * 0.8F, 6.5F, -1);
                    }
                }
            }
        }
    }

    private void collectTargets(float f) {
        this.tracerEntries.clear();
        if (mc.world != null && mc.player != null) {
            float f2 = this.maxDistance.getValue() * this.maxDistance.getValue();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            for (Entity entity : mc.world.getEntities()) {
                if (entity != mc.player && entity instanceof LivingEntity entity2 && entity2.isAlive() && !(entity.squaredDistanceTo(cameraPos) > f2)) {
                    boolean flag = entity2 instanceof PlayerEntity;
                    boolean flag2 = flag && Client.get().friendManager().isFriend(entity2.getNameForScoreboard());
                    boolean flag3 = entity2 instanceof Monster;
                    boolean flag4 = entity2 instanceof AnimalEntity || entity2 instanceof AmbientEntity;
                    boolean flag5 = !flag2
                        && !this.teammates.is("Normal")
                        && entity2 instanceof PlayerEntity player
                        && TeamUtil.isTeammate(mc.player, player);
                    if ((!flag5 || !this.teammates.is("Hide"))
                        && (
                            flag
                                ? (!flag2 || this.targets.get("Friends").getValue())
                                    && (flag2 || this.targets.get("Players").getValue())
                                    && (!this.onlyNetherite.getValue() || wearsNetherite((PlayerEntity)entity2))
                                : (flag3 ? this.targets.get("Monsters").getValue() : flag4 && this.targets.get("Animals").getValue())
                        )
                        && (!this.onlyNotVisible.getValue() || !ProjectionUtil.isInFrontOfCamera(entity2.getBoundingBox().getCenter()))) {
                        double x = entity2.lastRenderX + (entity2.getX() - entity2.lastRenderX) * f;
                        double d = entity2.lastRenderY + (entity2.getY() - entity2.lastRenderY) * f;
                        double z = entity2.lastRenderZ + (entity2.getZ() - entity2.lastRenderZ) * f;
                        float f4 = switch (this.targetAnchor.getValue()) {
                            case "Head" -> entity2.getStandingEyeHeight();
                            case "Center" -> entity2.getHeight() * 0.5F;
                            default -> 0.05F;
                        };
                        Vec3d pos = new Vec3d(x, d + f4, z);
                        int color = flag5 ? this.teammateColor.getValue() : this.targetColor(entity2, flag2, flag3);
                        this.tracerEntries.add(new Entry(pos, entity2.getNameForScoreboard(), color));
                    }
                }
            }
        }
    }

    private Vec3d stemOrigin(Camera camera) {
        Vec3d cameraPos = camera.getCameraPos();
        Vector3f vec = new Vector3f(camera.getHorizontalPlane());
        return switch (this.stemAnchor.getValue()) {
            case "Feet" -> cameraPos.add(0.0, -mc.player.getStandingEyeHeight() * 0.9, 0.0);
            case "Screen center" -> cameraPos.add(
                camera.getRotation().transform(new Vector3f(0.0F, 0.0F, 1.0F)).x,
                camera.getRotation().transform(new Vector3f(0.0F, 0.0F, 1.0F)).y,
                camera.getRotation().transform(new Vector3f(0.0F, 0.0F, 1.0F)).z
            );
            default -> cameraPos.add(new Vec3d(vec).multiply(2.0));
        };
    }

    private int targetColor(LivingEntity entity, boolean flag, boolean flag2) {
        if (this.pinkElytra.getValue() && wearsElytra(entity)) {
            return -38476;
        } else {
            return switch (this.colorMode.getValue()) {
                case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                case "Theme" -> ColorUtil.getClientColor1(1);
                case "Custom" -> this.customColor.getValue();
                default -> flag ? this.friendsColor.getValue() : (flag2 ? this.mobsColor.getValue() : this.playersColor.getValue());
            };
        }
    }

    private static boolean wearsNetherite(PlayerEntity player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack equippedStack = player.getEquippedStack(slot);
            if (equippedStack.isOf(Items.NETHERITE_HELMET)
                || equippedStack.isOf(Items.NETHERITE_CHESTPLATE)
                || equippedStack.isOf(Items.NETHERITE_LEGGINGS)
                || equippedStack.isOf(Items.NETHERITE_BOOTS)) {
                return true;
            }
        }

        return false;
    }

    private static boolean wearsElytra(LivingEntity entity) {
        return entity.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
    }

    private void addRibbonSegment(VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, Vec3d vec2, Vec3d vec3, float value, int i) {
        Vec3d vec4 = vec.subtract(vec3);
        Vec3d vec5 = vec2.subtract(vec3);
        Vec3d vec6 = vec5.subtract(vec4);
        if (!(vec6.lengthSquared() < 1.0E-5)) {
            Vec3d vec7 = vec4.multiply(-1.0);
            Vec3d crossProduct = vec6.crossProduct(vec7);
            if (crossProduct.lengthSquared() < 1.0E-6) {
                crossProduct = new Vec3d(0.0, 1.0, 0.0);
            } else {
                crossProduct = crossProduct.normalize();
            }

            Vec3d vec9 = crossProduct.multiply(value);
            int red = i >> 16 & 0xFF;
            int green = i >> 8 & 0xFF;
            int blue = i & 0xFF;
            int alpha = i >> 24 & 0xFF;
            if (alpha == 0) {
                alpha = 255;
            }

            Vec3d vec10 = vec4.subtract(vec9);
            Vec3d vec11 = vec4.add(vec9);
            Vec3d vec12 = vec5.add(vec9);
            Vec3d vec13 = vec5.subtract(vec9);
            vertexConsumer.vertex(matrix, (float)vec10.x, (float)vec10.y, (float)vec10.z).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, (float)vec11.x, (float)vec11.y, (float)vec11.z).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, (float)vec12.x, (float)vec12.y, (float)vec12.z).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, (float)vec13.x, (float)vec13.y, (float)vec13.z).color(red, green, blue, alpha);
        }
    }

    private void drawArrow(DrawContext context, float f, float f2, float f3, float f4, int color) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(f, f2);
        matrices.rotate((float)Math.toRadians(f3));
        int width = Math.round(f4);
        int i = width / 2;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, ARROW_TEXTURE, -i, -i, 0.0F, 0.0F, width, width, width, width, color);
        matrices.popMatrix();
    }

    @Environment(EnvType.CLIENT)
    private record Entry(Vec3d pos, String name, int color) {
    }
}
