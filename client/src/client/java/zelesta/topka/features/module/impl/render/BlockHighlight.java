package zelesta.topka.features.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Blocks;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.BoxRenderer;
import zelesta.topka.other.utils.render.GlassBlockRenderer;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Block Highlight",
    desc = "Crosshair block label",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class BlockHighlight extends Module {
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Both", "Highlight", "Name");
    public final ModeSetting style = new ModeSetting(this, "Style", "Classic", "Smoke", "Glass").setVisible(() -> !this.mode.is("Name"));
    public final BooleanSetting entityHitbox = new BooleanSetting(this, "Entity Hitbox", false).setVisible(() -> !this.mode.is("Name"));
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom")
        .setVisible(() -> !this.mode.is("Name"));
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> !this.mode.is("Name") && this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -10040065)
        .setVisible(() -> !this.mode.is("Name") && this.colorMode.is("Custom"));
    public final BooleanSetting fill = new BooleanSetting(this, "Fill", true)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Classic"));
    public final SliderSetting fillOpacity = new SliderSetting(this, "Fill opacity", 0.2F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Classic") && this.fill.getValue());
    public final ModeSetting fillStyle = new ModeSetting(this, "Fill style", "Solid", "Pulse", "Rainbow")
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Classic") && this.fill.getValue());
    public final SliderSetting waveSpeed = new SliderSetting(this, "Wave speed", 1.5F, 0.2F, 5.0F, 0.1F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Classic") && this.fill.getValue() && !this.fillStyle.is("Solid"));
    public final BooleanSetting smoothTransition = new BooleanSetting(this, "Smooth transition", true)
        .setVisible(() -> !this.mode.is("Name"));
    public final SliderSetting transitionSpeed = new SliderSetting(this, "Transition speed", 16.0F, 1.0F, 30.0F, 1.0F)
        .setVisible(() -> !this.mode.is("Name") && this.smoothTransition.getValue());
    public final SliderSetting smokeAlpha = new SliderSetting(this, "Smoke Alpha", 175.0F, 15.0F, 255.0F, 5.0F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Smoke"));
    public final SliderSetting smokeSpeed = new SliderSetting(this, "Smoke Speed", 0.45F, 0.05F, 2.0F, 0.05F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Smoke"));
    public final SliderSetting smokeScale = new SliderSetting(this, "Smoke Scale", 0.55F, 0.2F, 1.5F, 0.05F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Smoke"));
    public final SliderSetting glassBlur = new SliderSetting(this, "Blur strength", 2.5F, 0.0F, 5.0F, 0.1F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Glass"));
    public final SliderSetting glassTint = new SliderSetting(this, "Tint strength", 0.2F, 0.0F, 0.5F, 0.01F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Glass"));
    public final SliderSetting glassGlow = new SliderSetting(this, "Glow strength", 0.2F, 0.0F, 1.0F, 0.01F)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Glass"));
    public final BooleanSetting glassShimmer = new BooleanSetting(this, "Shimmer", true)
        .setVisible(() -> !this.mode.is("Name") && this.style.is("Glass") && this.glassGlow.getValue() > 0.0F);
    private final List<Box> shapeBoxes = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);
    private BlockPos targetPos;
    private Box currentBox;
    private Box startBox;
    private Box targetBox;
    private long transitionStart;
    private static final RenderPipeline MASK_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("client", "glass_block_mask"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, DrawMode.QUADS)
            .withCull(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withBlend(BlendFunction.TRANSLUCENT)
            .build()
    );
    private static final RenderLayer MASK_LAYER = RenderLayer.of(
        "glass_block_mask", RenderSetup.builder(MASK_PIPELINE).expectedBufferSize(4096).build()
    );

    public static BlockHighlight get() {
        return Instance.get(BlockHighlight.class);
    }

    @Override
    protected void onEnable() {
        GlassBlockRenderer.getInstance().invalidate();
    }

    @Override
    protected void onDisable() {
        GlassBlockRenderer.getInstance().setEnabled(false);
        this.targetPos = null;
        this.currentBox = null;
        this.transitionStart = 0L;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        GlassBlockRenderer.getInstance().invalidate();
        this.targetPos = null;
        this.currentBox = null;
        this.transitionStart = 0L;
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (!this.mode.is("Name") && mc.player != null && mc.world != null) {
            if (this.entityHitbox.getValue() && mc.crosshairTarget instanceof EntityHitResult entityHitResult) {
                Box boundingBox = entityHitResult.getEntity().getBoundingBox();
                this.shapeBoxes.clear();
                this.shapeBoxes.add(boundingBox);
                this.renderStyled(event, boundingBox);
            } else if (mc.crosshairTarget instanceof BlockHitResult blockHitResult) {
                if (blockHitResult.getType() == Type.BLOCK) {
                    BlockPos blockPos = blockHitResult.getBlockPos();
                    VoxelShape outlineShape = mc.world.getBlockState(blockPos).getOutlineShape(mc.world, blockPos);
                    if (!outlineShape.isEmpty()) {
                        Box offset = outlineShape.getBoundingBox().offset(blockPos);
                        if (!(offset.maxX < offset.minX) && !(offset.maxY < offset.minY) && !(offset.maxZ < offset.minZ)) {
                            if (!blockPos.equals(this.targetPos)) {
                                this.targetPos = blockPos;
                                if (this.smoothTransition.getValue() && this.currentBox != null) {
                                    this.startBox = this.currentBox;
                                    this.targetBox = offset;
                                    this.transitionStart = System.currentTimeMillis();
                                } else {
                                    this.currentBox = offset;
                                    this.transitionStart = 0L;
                                }
                            }

                            if (this.transitionStart > 0L) {
                                float f = 1500.0F / this.transitionSpeed.getValue();
                                float f2 = MathHelper.clamp((float)(System.currentTimeMillis() - this.transitionStart) / f, 0.0F, 1.0F);
                                if (f2 >= 1.0F) {
                                    this.currentBox = this.targetBox;
                                    this.transitionStart = 0L;
                                } else {
                                    float f3 = 1.0F - (1.0F - f2) * (1.0F - f2);
                                    this.currentBox = lerpBox(this.startBox, this.targetBox, f3);
                                }
                            } else {
                                this.currentBox = offset;
                            }

                            this.shapeBoxes.clear();
                            if (this.transitionStart > 0L) {
                                this.shapeBoxes.add(this.currentBox);
                            } else {
                                for (Box boundingBox2 : outlineShape.getBoundingBoxes()) {
                                    this.shapeBoxes.add(boundingBox2.offset(blockPos));
                                }
                            }

                            this.renderStyled(event, this.currentBox);
                        }
                    }
                }
            }
        }
    }

    private void renderStyled(EventRender3D event, Box box) {
        int color = this.getColor();
        if (this.style.is("Glass")) {
            this.renderGlass(event, color);
        } else {
            GlassBlockRenderer.getInstance().setEnabled(false);
            if (this.style.is("Smoke")) {
                float f = (float)System.currentTimeMillis() / 1000.0F * this.smokeSpeed.getValue();
                float smokeScale = this.smokeScale.getValue();
                int intValue = this.smokeAlpha.getValue().intValue();
                float f3 = 0.04F * smokeScale * (float)Math.sin(f * 3.5);
                Box expand = box.expand(0.02 * smokeScale + f3);
                BoxRenderer.draw(event, this.bufferAllocator, expand, color, true, true, true, 0.6F * smokeScale, 2.2F, intValue / 3, intValue);
                float f4 = 0.02F * smokeScale * (float)Math.cos(f * 2.8);
                Box box6 = box.expand(-0.01 * smokeScale + f4);
                BoxRenderer.draw(event, this.bufferAllocator, box6, color, true, false, false, 0.3F, 1.0F, intValue / 4, 0);
            } else {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                MatrixStack matrixStack = event.getMatrixStack();
                Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
                Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
                float fillOpacity = this.fillOpacity.getValue();
                if (this.fill.getValue() && !this.fillStyle.is("Solid")) {
                    float f6 = (float)System.currentTimeMillis() / 1000.0F * this.waveSpeed.getValue();
                    float f7 = 0.5F + 0.5F * (float)Math.sin(f6 * Math.PI * 2.0);
                    fillOpacity *= 0.35F + 0.65F * f7;
                    if (this.fillStyle.is("Rainbow") && !this.colorMode.is("Rainbow")) {
                        color = Color.getHSBColor(f6 * 0.35F % 1.0F, 0.75F, 1.0F).getRGB();
                    }
                }

                int[] ints = new int[]{color, color, color, color};
                if (this.fill.getValue()) {
                    EntityEsp.drawBoxFill(
                        immediate.getBuffer(EntityEsp.BOX_FILL_LAYER),
                        positionMatrix,
                        box.minX - cameraPos.x,
                        box.minY - cameraPos.y,
                        box.minZ - cameraPos.z,
                        box.maxX - cameraPos.x,
                        box.maxY - cameraPos.y,
                        box.maxZ - cameraPos.z,
                        ints,
                        (int)(fillOpacity * 255.0F)
                    );
                }

                EntityEsp.drawBoxOutline(
                    immediate.getBuffer(EntityEsp.BOX_LINE_LAYER),
                    positionMatrix,
                    box.minX - cameraPos.x,
                    box.minY - cameraPos.y,
                    box.minZ - cameraPos.z,
                    box.maxX - cameraPos.x,
                    box.maxY - cameraPos.y,
                    box.maxZ - cameraPos.z,
                    ints,
                    220,
                    1000000.0,
                    0.0
                );
                immediate.draw();
            }
        }
    }

    private void renderGlass(EventRender3D event, int tintColor) {
        GlassBlockRenderer glassBlockRenderer = GlassBlockRenderer.getInstance();
        glassBlockRenderer.setEnabled(true);
        float glassBlur = this.glassBlur.getValue();
        glassBlockRenderer.setBlurEnabled(glassBlur > 0.0F);
        glassBlockRenderer.setBlurRadius(Math.max(1.0F, glassBlur));
        glassBlockRenderer.setBlurIterations(3);
        glassBlockRenderer.setSaturation(0.0F);
        glassBlockRenderer.setReflect(true);
        glassBlockRenderer.setTintColor(tintColor);
        glassBlockRenderer.setTintIntensity(this.glassTint.getValue());
        float glassGlow = this.glassGlow.getValue();
        glassBlockRenderer.setOutlineEnabled(glassGlow > 0.0F);
        if (glassGlow > 0.0F) {
            glassBlockRenderer.setOutlineGlowStrength(glassGlow * 20.0F);
            glassBlockRenderer.setOutlineColor(tintColor);
            glassBlockRenderer.setShimmerEnabled(this.glassShimmer.getValue());
            glassBlockRenderer.setShimmerWidth(0.04F);
            glassBlockRenderer.setShimmerPeriodSec(5.0F);
        }

        if (!this.shapeBoxes.isEmpty() && glassBlockRenderer.captureSceneBeforeBlock()) {
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            VertexConsumer buffer = immediate.getBuffer(MASK_LAYER);
            Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

            for (Box shapeBox : this.shapeBoxes) {
                addBoxVertices(buffer, positionMatrix, shapeBox.offset(-cameraPos.x, -cameraPos.y, -cameraPos.z));
            }

            immediate.draw();
            glassBlockRenderer.captureSceneAfterBlock();
            glassBlockRenderer.renderGlassEffect();
        }
    }

    private static void addBoxVertices(VertexConsumer vertexConsumer, Matrix4f matrix, Box box) {
        float minX = (float)box.minX;
        float maxX = (float)box.maxX;
        float minY = (float)box.minY;
        float maxY = (float)box.maxY;
        float minZ = (float)box.minZ;
        float maxZ = (float)box.maxZ;
        float[][] floats = new float[][]{
            {minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ},
            {minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ},
            {minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ},
            {maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ},
            {minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ},
            {maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ}
        };

        for (float[] floats2 : floats) {
            for (int b = 0; b < 12; b += 3) {
                vertexConsumer.vertex(matrix, floats2[b], floats2[b + 1], floats2[b + 2]).color(-1);
            }
        }
    }

    private int getColor() {
        return switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private static Box lerpBox(Box box, Box box5, float f) {
        return new Box(
            MathHelper.lerp((double)f, box.minX, box5.minX),
            MathHelper.lerp((double)f, box.minY, box5.minY),
            MathHelper.lerp((double)f, box.minZ, box5.minZ),
            MathHelper.lerp((double)f, box.maxX, box5.maxX),
            MathHelper.lerp((double)f, box.maxY, box5.maxY),
            MathHelper.lerp((double)f, box.maxZ, box5.maxZ)
        );
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (!this.mode.is("Highlight")) {
            if (mc.player != null && mc.world != null) {
                if (mc.crosshairTarget instanceof BlockHitResult blockHitResult) {
                    if (blockHitResult.getType() == Type.BLOCK) {
                        BlockPos blockPos = blockHitResult.getBlockPos();
                        double d = blockPos.getX() + 0.5 - mc.player.getX();
                        double d2 = blockPos.getY() + 0.5 - mc.player.getY();
                        double d3 = blockPos.getZ() + 0.5 - mc.player.getZ();
                        if (!(d * d + d2 * d2 + d3 * d3 > 36.0)) {
                            if (mc.world.getBlockState(blockPos).getBlock() != Blocks.WATER) {
                                Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(
                                    new Vec3d(blockPos.getX() + 0.5, blockPos.getY() + 0.7, blockPos.getZ() + 0.5)
                                );
                                if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                                    String string = mc.world.getBlockState(blockPos).getBlock().getName().getString();
                                    float f = 12.0F;
                                    float width = Fonts.sf_medium.getWidth(string, f);
                                    float f2 = (float)worldSpaceToScreenSpace.x - width / 2.0F;
                                    float y = (float)worldSpaceToScreenSpace.y;
                                    Fonts.sf_medium.draw(string, f2, y, f, -1);
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
