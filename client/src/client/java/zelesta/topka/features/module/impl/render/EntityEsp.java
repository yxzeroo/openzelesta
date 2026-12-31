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
import net.minecraft.client.network.AbstractClientPlayerEntity;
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
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.movement.Speed;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.RenderUtil;

@ModuleInfo(
    name = "Entity Esp",
    category = Category.RENDER,
    desc = "Entity boxes through walls"
)
@Environment(EnvType.CLIENT)
public class EntityEsp extends Module {
    public BooleanSetting player = new BooleanSetting(this, "Display players", true);
    public BooleanSetting ignoreNaked = new BooleanSetting(this, "Ignore unarmored players", false)
        .setVisible(() -> this.player.getValue());
    public BooleanSetting mobs = new BooleanSetting(this, "Display mobs", true);
    public BooleanSetting items = new BooleanSetting(this, "Display items", true);
    public ModeSetting box = new ModeSetting(this, "Box style", "2D", "3D");
    public ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.colorMode.is("Custom"));
    public BooleanSetting skeleton = new BooleanSetting(this, "Skeleton", false);
    public MultiBooleanSetting skeletonTargets = new MultiBooleanSetting(
        this,
        "Skeleton targets",
        BooleanSetting.of("Players", true),
        BooleanSetting.of("Self", false),
        BooleanSetting.of("Naked only", false)
    );
    public SliderSetting boneThickness = new SliderSetting(this, "Bone thickness", 1.8F, 0.5F, 5.0F, 0.1F)
        .setVisible(() -> this.skeleton.getValue());
    public SliderSetting boneOpacity = new SliderSetting(this, "Bone opacity", 0.9F, 0.1F, 1.0F, 0.05F)
        .setVisible(() -> this.skeleton.getValue());
    public BooleanSetting skeletonGlow = new BooleanSetting(this, "Skeleton glow", true).setVisible(() -> this.skeleton.getValue());
    public SliderSetting glowWidth = new SliderSetting(this, "Glow width", 3.5F, 1.0F, 8.0F, 0.5F)
        .setVisible(() -> this.skeleton.getValue() && this.skeletonGlow.getValue());
    public SliderSetting glowAlpha = new SliderSetting(this, "Glow opacity", 0.35F, 0.05F, 0.8F, 0.05F)
        .setVisible(() -> this.skeleton.getValue() && this.skeletonGlow.getValue());
    public SliderSetting scaleXZ = new SliderSetting(this, "Skeleton scale XZ", 1.0F, 0.5F, 1.5F, 0.05F)
        .setVisible(() -> this.skeleton.getValue());
    public SliderSetting scaleY = new SliderSetting(this, "Skeleton scale Y", 1.0F, 0.5F, 1.5F, 0.05F)
        .setVisible(() -> this.skeleton.getValue());
    public SliderSetting lift = new SliderSetting(this, "Skeleton lift", 0.0F, -0.5F, 0.5F, 0.05F)
        .setVisible(() -> this.skeleton.getValue());
    public BooleanSetting skeletonThroughWalls = new BooleanSetting(this, "Skeleton through walls", true)
        .setVisible(() -> this.skeleton.getValue());
    private final List<Entity> targets = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);
    private final BufferAllocator lineAllocator = new BufferAllocator(262144);
    private static final RenderPipeline BOX_FILL_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("minecraft", "rendertype_lequal_depth_test"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline BOX_LINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("minecraft", "rendertype_lines"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.DEBUG_LINES)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final int BOX_BUFFER_SIZE = 4096;
    public static final RenderLayer BOX_FILL_LAYER = RenderLayer.of(
        "night_esp_box_fill", RenderSetup.builder(BOX_FILL_PIPELINE).expectedBufferSize(BOX_BUFFER_SIZE).build()
    );
    public static final RenderLayer BOX_LINE_LAYER = RenderLayer.of(
        "night_esp_box_line", RenderSetup.builder(BOX_LINE_PIPELINE).expectedBufferSize(BOX_BUFFER_SIZE).build()
    );
    private static final RenderPipeline SKELETON_PIPELINE_NO_DEPTH = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/vision_skeleton_no_depth"))
            .withVertexShader(Identifier.of("client", "core/vision_skeleton"))
            .withFragmentShader(Identifier.of("client", "core/vision_skeleton"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline SKELETON_PIPELINE_DEPTH = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/vision_skeleton_depth"))
            .withVertexShader(Identifier.of("client", "core/vision_skeleton"))
            .withFragmentShader(Identifier.of("client", "core/vision_skeleton"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderPipeline SKELETON_GLOW_PIPELINE_NO_DEPTH = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/vision_skeleton_glow_no_depth"))
            .withVertexShader(Identifier.of("client", "core/vision_skeleton_glow"))
            .withFragmentShader(Identifier.of("client", "core/vision_skeleton_glow"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderPipeline SKELETON_GLOW_PIPELINE_DEPTH = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
            .withLocation(Identifier.of("client", "pipeline/vision_skeleton_glow_depth"))
            .withVertexShader(Identifier.of("client", "core/vision_skeleton_glow"))
            .withFragmentShader(Identifier.of("client", "core/vision_skeleton_glow"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.LIGHTNING)
            .build()
    );
    private static final RenderLayer SKELETON_LAYER_NO_DEPTH = RenderLayer.of(
        "vision_skeleton_no_depth", RenderSetup.builder(SKELETON_PIPELINE_NO_DEPTH).expectedBufferSize(16384).build()
    );
    private static final RenderLayer SKELETON_LAYER_DEPTH = RenderLayer.of(
        "vision_skeleton_depth", RenderSetup.builder(SKELETON_PIPELINE_DEPTH).expectedBufferSize(16384).build()
    );
    private static final RenderLayer SKELETON_GLOW_LAYER_NO_DEPTH = RenderLayer.of(
        "vision_skeleton_glow_no_depth", RenderSetup.builder(SKELETON_GLOW_PIPELINE_NO_DEPTH).expectedBufferSize(16384).build()
    );
    private static final RenderLayer SKELETON_GLOW_LAYER_DEPTH = RenderLayer.of(
        "vision_skeleton_glow_depth", RenderSetup.builder(SKELETON_GLOW_PIPELINE_DEPTH).expectedBufferSize(16384).build()
    );

    public static EntityEsp get() {
        return Instance.get(EntityEsp.class);
    }

    public int resolveColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.targets.clear();
        this.bufferAllocator.clear();
        this.lineAllocator.clear();
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.targets.clear();
        if (mc.world != null) {
            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof PlayerEntity player) {
                    if (this.player.getValue()
                        && (player.getCustomName() == null || !player.getCustomName().getString().startsWith("Ghost_"))
                        && (!this.ignoreNaked.getValue() || hasArmor(player))) {
                        this.targets.add(entity);
                    }
                } else if (entity instanceof LivingEntity) {
                    if (this.mobs.getValue()) {
                        this.targets.add(entity);
                    }
                } else if (entity instanceof ItemEntity && this.items.getValue()) {
                    this.targets.add(entity);
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventRender3D event) {
        float tickDelta = event.getTickDelta();
        if (mc.world != null && mc.player != null) {
            boolean flag = this.box.is("3D") && !this.targets.isEmpty();
            boolean skeleton = this.skeleton.getValue();
            if (flag || skeleton) {
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                Immediate immediate2 = VertexConsumerProvider.immediate(this.lineAllocator);
                MatrixStack matrixStack = event.getMatrixStack();
                Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                if (flag) {
                    for (Entity entity : this.targets) {
                        if ((entity != mc.player || !mc.options.getPerspective().isFirstPerson())
                            && ProjectionUtil.isInFrontOfCamera(entity.getBoundingBox().getCenter())) {
                            this.drawEntityBox(matrixStack, immediate, immediate2, entity, tickDelta);
                        }
                    }

                    immediate.draw();
                    immediate2.draw();
                }

                if (skeleton) {
                    for (PlayerEntity player : mc.world.getPlayers()) {
                        if (this.shouldDrawSkeleton(player) && ProjectionUtil.isInFrontOfCamera(player.getBoundingBox().getCenter())) {
                            this.drawSkeleton(matrixStack, immediate, immediate2, player, tickDelta, cameraPos, positionMatrix);
                        }
                    }
                }

                immediate.draw();
                immediate2.draw();
            }
        }
    }

    @EventHandler
    public void onTick(EventDisplay event) {
        float partialTicks = event.getPartialTicks();
        if (mc.world != null && mc.player != null) {
            if (this.box.is("2D")) {
                for (Entity entity : this.targets) {
                    Vector4d vector4D = ProjectionUtil.getVector4D(entity, partialTicks);
                    float distanceTo = (float)mc.gameRenderer.getCamera().getCameraPos().distanceTo(entity.getBoundingBox().getCenter());
                    if (!ProjectionUtil.cantSee(vector4D) && !(distanceTo < 1.0F)) {
                        boolean flag = entity instanceof PlayerEntity player
                            && Client.get().friendManager().isFriend(player.getName().getString());
                        this.draw2dCorners(flag, vector4D, entity);
                    }
                }
            }
        }
    }

    private void draw2dCorners(boolean flag, Vector4d vector4d, Entity entity) {
        int i = flag ? ColorUtil.getColor(100, 200, 100) : ColorUtil.fade(1);
        float x = (float)vector4d.x;
        float y = (float)vector4d.y;
        float z = (float)vector4d.z;
        float w = (float)vector4d.w;
        float f = (z - x) / 3.0F;
        RenderUtil.Shapes.rect(x - 0.5F, y - 0.5F, f, 0.5F, i);
        RenderUtil.Shapes.rect(x - 0.5F, y, 0.5F, f + 0.5F, i);
        RenderUtil.Shapes.rect(x - 0.5F, w - f - 0.5F, 0.5F, f, i);
        RenderUtil.Shapes.rect(x - 0.5F, w - 0.5F, f, 0.5F, i);
        RenderUtil.Shapes.rect(z - f + 1.0F, y - 0.5F, f, 0.5F, i);
        RenderUtil.Shapes.rect(z + 0.5F, y, 0.5F, f + 0.5F, i);
        RenderUtil.Shapes.rect(z + 0.5F, w - f - 0.5F, 0.5F, f, i);
        RenderUtil.Shapes.rect(z - f + 1.0F, w - 0.5F, f, 0.5F, i);
    }

    public static boolean hasArmor(PlayerEntity player) {
        return !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
    }

    private void drawEntityBox(MatrixStack matrices, Immediate immediate, Immediate immediate2, Entity entity, float f) {
        if (entity != null) {
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            double d = entity.lastRenderX + (entity.getX() - entity.lastRenderX) * f;
            double d2 = Speed.tpAuraRenderY(entity, MathHelper.lerp((double)f, entity.lastRenderY, entity.getY()));
            double d3 = entity.lastRenderZ + (entity.getZ() - entity.lastRenderZ) * f;
            Box boundingBox = entity.getBoundingBox();
            double d4 = 0.0;
            double d5 = boundingBox.minX - entity.getX() + d - d4 - cameraPos.x;
            double d6 = boundingBox.minY - entity.getY() + d2 - d4 - cameraPos.y;
            double d7 = boundingBox.minZ - entity.getZ() + d3 - d4 - cameraPos.z;
            double d8 = boundingBox.maxX - entity.getX() + d + d4 - cameraPos.x;
            double d9 = boundingBox.maxY - entity.getY() + d2 + d4 - cameraPos.y;
            double d10 = boundingBox.maxZ - entity.getZ() + d3 + d4 - cameraPos.z;
            int i = entity instanceof AbstractClientPlayerEntity player
                    && Client.get().friendManager().isFriend(player.getNameForScoreboard())
                ? ColorUtil.GREEN
                : this.resolveColor();
            int[] ints = new int[]{
                ColorUtil.gradient(i, i, 0, 7),
                ColorUtil.gradient(i, i, 90, 7),
                ColorUtil.gradient(i, i, 180, 7),
                ColorUtil.gradient(i, i, 270, 7)
            };
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            VertexConsumer buffer = immediate.getBuffer(BOX_FILL_LAYER);
            drawBoxFill(buffer, positionMatrix, d5, d6, d7, d8, d9, d10, ints, 10);
            VertexConsumer vertexConsumer = immediate2.getBuffer(BOX_LINE_LAYER);
            drawBoxOutline(vertexConsumer, positionMatrix, d5, d6, d7, d8, d9, d10, ints, 255, 0.12, 0.08);
        }
    }

    public static void drawBoxFill(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        double d,
        double d2,
        double d3,
        double d4,
        double d5,
        double d6,
        int[] ints,
        int i
    ) {
        int argb = ColorUtil.replAlpha(ints[0], i);
        int argb2 = ColorUtil.replAlpha(ints[1], i);
        int argb3 = ColorUtil.replAlpha(ints[2], i);
        int argb4 = ColorUtil.replAlpha(ints[3], i);
        float x = (float)d;
        float x2 = (float)d4;
        float y = (float)d2;
        float y2 = (float)d5;
        float z = (float)d3;
        float z2 = (float)d6;
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
        vertexConsumer.vertex(matrix, x2, y, z).color(argb2);
        vertexConsumer.vertex(matrix, x2, y, z2).color(argb3);
        vertexConsumer.vertex(matrix, x, y, z2).color(argb4);
        vertexConsumer.vertex(matrix, x, y2, z).color(argb);
        vertexConsumer.vertex(matrix, x, y2, z2).color(argb4);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(argb3);
        vertexConsumer.vertex(matrix, x2, y2, z).color(argb2);
        vertexConsumer.vertex(matrix, x, y, z2).color(argb4);
        vertexConsumer.vertex(matrix, x2, y, z2).color(argb3);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(argb3);
        vertexConsumer.vertex(matrix, x, y2, z2).color(argb4);
        vertexConsumer.vertex(matrix, x2, y, z).color(argb2);
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
        vertexConsumer.vertex(matrix, x, y2, z).color(argb);
        vertexConsumer.vertex(matrix, x2, y2, z).color(argb2);
        vertexConsumer.vertex(matrix, x, y, z).color(argb);
        vertexConsumer.vertex(matrix, x, y, z2).color(argb4);
        vertexConsumer.vertex(matrix, x, y2, z2).color(argb4);
        vertexConsumer.vertex(matrix, x, y2, z).color(argb);
        vertexConsumer.vertex(matrix, x2, y, z2).color(argb3);
        vertexConsumer.vertex(matrix, x2, y, z).color(argb2);
        vertexConsumer.vertex(matrix, x2, y2, z).color(argb2);
        vertexConsumer.vertex(matrix, x2, y2, z2).color(argb3);
    }

    public static void drawBoxOutline(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        double d,
        double d2,
        double d3,
        double d4,
        double d5,
        double d6,
        int[] ints,
        int i,
        double d7,
        double d8
    ) {
        int[] ints2 = new int[4];

        for (int j = 0; j < 4; j++) {
            ints2[j] = ColorUtil.replAlpha(ints[j], i);
        }

        drawDashedLineSegment(vertexConsumer, matrix4f, d, d2, d3, d4, d2, d3, ints2[0], ints2[1], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d4, d2, d3, d4, d2, d6, ints2[1], ints2[2], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d4, d2, d6, d, d2, d6, ints2[2], ints2[3], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d, d2, d6, d, d2, d3, ints2[3], ints2[0], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d, d5, d3, d4, d5, d3, ints2[0], ints2[1], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d4, d5, d3, d4, d5, d6, ints2[1], ints2[2], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d4, d5, d6, d, d5, d6, ints2[2], ints2[3], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d, d5, d6, d, d5, d3, ints2[3], ints2[0], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d, d2, d3, d, d5, d3, ints2[0], ints2[0], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d4, d2, d3, d4, d5, d3, ints2[1], ints2[1], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d4, d2, d6, d4, d5, d6, ints2[2], ints2[2], d7, d8);
        drawDashedLineSegment(vertexConsumer, matrix4f, d, d2, d6, d, d5, d6, ints2[3], ints2[3], d7, d8);
    }

    public static void drawDashedLineSegment(
        VertexConsumer vertexConsumer,
        Matrix4f matrix,
        double d,
        double d2,
        double d3,
        double d4,
        double d5,
        double d6,
        int i,
        int i2,
        double d7,
        double d8
    ) {
        double d9 = d4 - d;
        double d10 = d5 - d2;
        double d11 = d6 - d3;
        double d12 = Math.sqrt(d9 * d9 + d10 * d10 + d11 * d11);
        if (!(d12 < 0.001)) {
            double d13 = d9 / d12;
            double d14 = d10 / d12;
            double d15 = d11 / d12;
            int i3 = i >> 16 & 0xFF;
            int i4 = i >> 8 & 0xFF;
            int i5 = i & 0xFF;
            int i6 = i >> 24 & 0xFF;
            int i7 = i2 >> 16 & 0xFF;
            int i8 = i2 >> 8 & 0xFF;
            int i9 = i2 & 0xFF;
            int i10 = i2 >> 24 & 0xFF;
            double d16 = d7 + d8;

            for (double d17 = 0.0; d17 < d12; d17 += d16) {
                double d18 = Math.min(d17 + d7, d12);
                if (d18 > d17) {
                    double d19 = d + d13 * d17;
                    double d20 = d2 + d14 * d17;
                    double d21 = d3 + d15 * d17;
                    double d22 = d + d13 * d18;
                    double d23 = d2 + d14 * d18;
                    double d24 = d3 + d15 * d18;
                    double d25 = d17 / d12;
                    int red = (int)(i3 + (i7 - i3) * d25);
                    int green = (int)(i4 + (i8 - i4) * d25);
                    int blue = (int)(i5 + (i9 - i5) * d25);
                    int alpha = (int)(i6 + (i10 - i6) * d25);
                    vertexConsumer.vertex(matrix, (float)d19, (float)d20, (float)d21).color(red, green, blue, alpha);
                    d25 = d18 / d12;
                    red = (int)(i3 + (i7 - i3) * d25);
                    green = (int)(i4 + (i8 - i4) * d25);
                    blue = (int)(i5 + (i9 - i5) * d25);
                    alpha = (int)(i6 + (i10 - i6) * d25);
                    vertexConsumer.vertex(matrix, (float)d22, (float)d23, (float)d24).color(red, green, blue, alpha);
                }
            }
        }
    }

    private boolean shouldDrawSkeleton(PlayerEntity player) {
        if (player != mc.player) {
            return !this.skeletonTargets.get("Players").getValue()
                ? false
                : !this.skeletonTargets.get("Naked only").getValue() || !hasArmor(player);
        } else {
            return this.skeletonTargets.get("Self").getValue() && !mc.options.getPerspective().isFirstPerson();
        }
    }

    private void drawSkeleton(MatrixStack matrices, Immediate immediate, Immediate immediate2, PlayerEntity entity, float delta, Vec3d vec, Matrix4f matrix4f) {
        double x = MathHelper.lerp((double)delta, entity.lastRenderX, entity.getX());
        double y = Speed.tpAuraRenderY(entity, MathHelper.lerp((double)delta, entity.lastRenderY, entity.getY()));
        double z = MathHelper.lerp((double)delta, entity.lastRenderZ, entity.getZ());
        Vec3d vec2 = new Vec3d(x, y, z);
        float f = MathHelper.lerpAngleDegrees(delta, entity.lastBodyYaw, entity.bodyYaw);
        double radians = Math.toRadians(f);
        Vec3d vec3 = new Vec3d(-Math.cos(radians), 0.0, -Math.sin(radians));
        Vec3d vec4 = new Vec3d(-Math.sin(radians), 0.0, Math.cos(radians));
        float scaleXZ = this.scaleXZ.getValue();
        float scaleY = this.scaleY.getValue();
        float lift = this.lift.getValue();
        float animationProgress = entity.limbAnimator.getAnimationProgress();
        float f5 = MathHelper.clamp(entity.limbAnimator.getSpeed(), 0.0F, 1.0F);
        float f6 = MathHelper.sin(animationProgress * 0.6662F + (float) Math.PI) * f5 * 0.75F;
        float f7 = MathHelper.sin(animationProgress * 0.6662F) * f5 * 0.72F;
        Vec3d vec5 = offsetPoint(vec2, vec3, vec4, 0.0, 1.78 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec6 = offsetPoint(vec2, vec3, vec4, 0.0, 1.48 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec7 = offsetPoint(vec2, vec3, vec4, 0.0, 1.35 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec8 = offsetPoint(vec2, vec3, vec4, 0.0, 0.78 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec9 = offsetPoint(vec2, vec3, vec4, -0.32, 1.38 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec10 = offsetPoint(vec2, vec3, vec4, 0.32, 1.38 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec11 = offsetPoint(vec2, vec3, vec4, -0.12, 0.76 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec12 = offsetPoint(vec2, vec3, vec4, 0.12, 0.76 + lift, 0.0, scaleXZ, scaleY);
        Vec3d vec13 = vec4.multiply(Math.sin(f6) * 0.58).add(0.0, -Math.cos(f6) * 0.58 * scaleY, 0.0);
        Vec3d vec14 = vec9.add(vec13.multiply(0.5));
        Vec3d vec15 = vec9.add(vec13);
        Vec3d vec16 = vec4.multiply(Math.sin(-f6) * 0.58).add(0.0, -Math.cos(-f6) * 0.58 * scaleY, 0.0);
        Vec3d vec17 = vec10.add(vec16.multiply(0.5));
        Vec3d vec18 = vec10.add(vec16);
        Vec3d vec19 = vec4.multiply(Math.sin(f7) * 0.68).add(0.0, -Math.cos(f7) * 0.68 * scaleY, 0.0);
        Vec3d vec20 = vec11.add(vec19.multiply(0.5));
        Vec3d vec21 = vec11.add(vec19);
        Vec3d vec22 = vec4.multiply(Math.sin(-f7) * 0.68).add(0.0, -Math.cos(-f7) * 0.68 * scaleY, 0.0);
        Vec3d vec23 = vec12.add(vec22.multiply(0.5));
        Vec3d vec24 = vec12.add(vec22);
        boolean friend = Client.get().friendManager().isFriend(entity.getNameForScoreboard());
        int i = friend ? ColorUtil.GREEN : this.resolveColor();
        int i2 = (int)(this.boneOpacity.getValue() * 255.0F);
        int i3 = ColorUtil.replAlpha(i, i2);
        boolean skeletonThroughWalls = this.skeletonThroughWalls.getValue();
        RenderLayer renderLayer = skeletonThroughWalls ? SKELETON_GLOW_LAYER_NO_DEPTH : SKELETON_GLOW_LAYER_DEPTH;
        RenderLayer renderLayer2 = skeletonThroughWalls ? SKELETON_LAYER_NO_DEPTH : SKELETON_LAYER_DEPTH;
        if (this.skeletonGlow.getValue()) {
            VertexConsumer buffer = immediate.getBuffer(renderLayer);
            float f8 = this.glowWidth.getValue() * 0.008F;
            int i4 = (int)(this.glowAlpha.getValue() * 255.0F);
            int i5 = ColorUtil.replAlpha(i, i4);
            this.drawBones(
                buffer,
                matrix4f,
                vec,
                f8,
                i5,
                vec5,
                vec6,
                vec7,
                vec8,
                vec9,
                vec10,
                vec14,
                vec15,
                vec17,
                vec18,
                vec11,
                vec12,
                vec20,
                vec21,
                vec23,
                vec24
            );
        }

        VertexConsumer vertexConsumer = immediate2.getBuffer(renderLayer2);
        float f9 = this.boneThickness.getValue() * 0.004F;
        this.drawBones(
            vertexConsumer,
            matrix4f,
            vec,
            f9,
            i3,
            vec5,
            vec6,
            vec7,
            vec8,
            vec9,
            vec10,
            vec14,
            vec15,
            vec17,
            vec18,
            vec11,
            vec12,
            vec20,
            vec21,
            vec23,
            vec24
        );
    }

    private static Vec3d offsetPoint(
        Vec3d vec, Vec3d vec2, Vec3d vec3, double d, double d2, double d3, float f, float f2
    ) {
        return vec.add(vec2.multiply(d * f)).add(0.0, d2 * f2, 0.0).add(vec3.multiply(d3 * f));
    }

    private void drawBones(
        VertexConsumer vertexConsumer,
        Matrix4f matrix4f,
        Vec3d vec,
        float f,
        int i,
        Vec3d vec2,
        Vec3d vec3,
        Vec3d vec4,
        Vec3d vec5,
        Vec3d vec6,
        Vec3d vec7,
        Vec3d vec8,
        Vec3d vec9,
        Vec3d vec10,
        Vec3d vec11,
        Vec3d vec12,
        Vec3d vec13,
        Vec3d vec14,
        Vec3d vec15,
        Vec3d vec16,
        Vec3d vec17
    ) {
        this.drawBone(vertexConsumer, matrix4f, vec3, vec2, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec3, vec4, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec4, vec5, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec6, vec7, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec6, vec8, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec8, vec9, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec7, vec10, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec10, vec11, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec12, vec13, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec12, vec14, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec14, vec15, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec13, vec16, vec, f, i);
        this.drawBone(vertexConsumer, matrix4f, vec16, vec17, vec, f, i);
    }

    private void drawBone(VertexConsumer vertexConsumer, Matrix4f matrix, Vec3d vec, Vec3d vec2, Vec3d vec3, float value, int i) {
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
            vertexConsumer.vertex(matrix, (float)vec10.x, (float)vec10.y, (float)vec10.z).texture(-1.0F, 0.0F).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, (float)vec11.x, (float)vec11.y, (float)vec11.z).texture(1.0F, 0.0F).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, (float)vec12.x, (float)vec12.y, (float)vec12.z).texture(1.0F, 0.0F).color(red, green, blue, alpha);
            vertexConsumer.vertex(matrix, (float)vec13.x, (float)vec13.y, (float)vec13.z).texture(-1.0F, 0.0F).color(red, green, blue, alpha);
        }
    }
}
