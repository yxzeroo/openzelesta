package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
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
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Jump Effect",
    desc = "Jump block wave",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class JumpEffect extends Module {
    private final BooleanSetting fill = new BooleanSetting(this, "Fill", true);
    private final BooleanSetting outline = new BooleanSetting(this, "Outline", true);
    private final ModeSetting shape = new ModeSetting(this, "Shape", "Block", "Top face");
    private final SliderSetting fillOpacity = new SliderSetting(this, "Fill opacity", 0.15F, 0.01F, 1.0F, 0.01F)
        .setVisible(this.fill::getValue);
    private final SliderSetting duration = new SliderSetting(this, "Duration", 1.5F, 0.5F, 3.0F, 0.1F);
    private final SliderSetting maxRadius = new SliderSetting(this, "Max radius", 12.0F, 5.0F, 20.0F, 1.0F);
    private final SliderSetting waveWidth = new SliderSetting(this, "Wave width", 2.5F, 1.0F, 5.0F, 0.5F);
    private final ModeSetting color = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    private final ColorSetting customColor = new ColorSetting(this, "Custom color", -6862849).setVisible(() -> this.color.is("Custom"));
    private final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.color.is("Rainbow"));
    private static final int MAX_OUTLINED_BLOCKS = 400;
    private static final float BOX_EXPANSION = 0.001F;
    private final List<BlockWave> waves = new ArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private boolean wasOnGround = true;

    public static JumpEffect get() {
        return Instance.get(JumpEffect.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player != null && mc.world != null) {
            boolean onGround = mc.player.isOnGround();
            if (this.wasOnGround && !onGround && mc.player.getVelocity().y > 0.0) {
                Vec3d entityPos = mc.player.getEntityPos();
                BlockPos pos = BlockPos.ofFloored(entityPos.x, entityPos.y - 0.1, entityPos.z);
                this.waves.add(new BlockWave(pos, System.currentTimeMillis()));
            }

            this.wasOnGround = onGround;
        } else {
            this.wasOnGround = true;
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (!this.waves.isEmpty() && mc.world != null) {
            MatrixStack matrixStack = event.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);
            Iterator<BlockWave> iterator = this.waves.iterator();

            while (iterator.hasNext()) {
                if (iterator.next().isFinished()) {
                    iterator.remove();
                }
            }

            if (this.fill.getValue()) {
                VertexConsumer buffer = immediate.getBuffer(EntityEsp.BOX_FILL_LAYER);

                for (BlockWave helper : this.waves) {
                    helper.renderFill(positionMatrix, cameraPos, buffer);
                }
            }

            if (this.outline.getValue()) {
                VertexConsumer vertexConsumer = immediate.getBuffer(EntityEsp.BOX_LINE_LAYER);

                for (BlockWave wave : this.waves) {
                    wave.renderOutline(positionMatrix, cameraPos, vertexConsumer);
                }
            }

            immediate.draw();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.waves.clear();
        this.wasOnGround = true;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.waves.clear();
        this.wasOnGround = true;
    }

    private int resolveColor() {
        return switch (this.color.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.customColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    private interface AcceptFunction {
        void accept(Box box, float f);
    }

    @Environment(EnvType.CLIENT)
    private final class BlockWave {
        private final long startTime;
        private final List<Spot> blocks = new ArrayList<>();

        private BlockWave(BlockPos pos, long startTime) {
            this.startTime = startTime;
            int intValue = JumpEffect.this.maxRadius.getValue().intValue();

            for (int i = -intValue; i <= intValue; i++) {
                for (int j = -intValue; j <= intValue; j++) {
                    float f = i * i + j * j;
                    if (!(f > (float)intValue * intValue)) {
                        BlockPos blockPos = this.surfaceBlockAt(pos.add(i, 0, j));
                        if (blockPos != null) {
                            BlockState blockState = IMinecraft.mc.world.getBlockState(blockPos);
                            VoxelShape outlineShape = blockState.getOutlineShape(IMinecraft.mc.world, blockPos);
                            if (!outlineShape.isEmpty()) {
                                this.blocks.add(new Spot(blockPos, outlineShape.getBoundingBox(), (float)Math.sqrt(f)));
                            }
                        }
                    }
                }
            }
        }

        private void renderFill(Matrix4f matrix, Vec3d vec, VertexConsumer vertexConsumer) {
            int color = JumpEffect.this.resolveColor();
            boolean flag2 = JumpEffect.this.shape.is("Top face");
            this.forEachBlock(
                vec,
                flag2,
                (box, f) -> {
                    int i2 = (int)(JumpEffect.this.fillOpacity.getValue() * f * 255.0F);
                    if (flag2) {
                        int argb = ColorUtil.replAlpha(color, i2);
                        float maxY = (float)box.maxY;
                        vertexConsumer.vertex(matrix, (float)box.minX, maxY, (float)box.minZ).color(argb);
                        vertexConsumer.vertex(matrix, (float)box.minX, maxY, (float)box.maxZ).color(argb);
                        vertexConsumer.vertex(matrix, (float)box.maxX, maxY, (float)box.maxZ).color(argb);
                        vertexConsumer.vertex(matrix, (float)box.maxX, maxY, (float)box.minZ).color(argb);
                    } else {
                        EntityEsp.drawBoxFill(
                            vertexConsumer,
                            matrix,
                            box.minX,
                            box.minY,
                            box.minZ,
                            box.maxX,
                            box.maxY,
                            box.maxZ,
                            new int[]{color, color, color, color},
                            i2
                        );
                    }
                }
            );
        }

        private void renderOutline(Matrix4f matrix4f, Vec3d vec, VertexConsumer vertexConsumer) {
            int color = JumpEffect.this.resolveColor();
            this.forEachBlock(
                vec,
                JumpEffect.this.shape.is("Top face"),
                (box, f) -> EntityEsp.drawBoxOutline(
                    vertexConsumer,
                    matrix4f,
                    box.minX,
                    box.minY,
                    box.minZ,
                    box.maxX,
                    box.maxY,
                    box.maxZ,
                    new int[]{color, color, color, color},
                    (int)(f * 255.0F),
                    1000000.0,
                    0.0
                )
            );
        }

        private void forEachBlock(Vec3d vec, boolean flag2, AcceptFunction acceptFunction) {
            float f = Math.min(1.0F, (float)(System.currentTimeMillis() - this.startTime) / (JumpEffect.this.duration.getValue() * 1000.0F));
            float f2 = 1.0F - (1.0F - f) * (1.0F - f) * (1.0F - f);
            float f3 = f2 * JumpEffect.this.maxRadius.getValue();
            float waveWidth = JumpEffect.this.waveWidth.getValue();
            float f5 = Math.max(0.8F, waveWidth * 0.45F);
            float f6 = (float)Math.pow(1.0F - f, 0.6);
            int i = 0;

            for (Spot spot : this.blocks) {
                if (i >= MAX_OUTLINED_BLOCKS) {
                    break;
                }

                float f7 = spot.distance - f3;
                if (!(f7 < -waveWidth) && !(f7 > f5)) {
                    i++;
                    float f8 = Math.clamp(f7 >= 0.0F ? 1.0F - f7 / f5 : 1.0F + f7 / waveWidth, 0.0F, 1.0F);
                    f8 = f8 * f8 * (3.0F - 2.0F * f8);
                    float f9 = f8 * f6;
                    if (!(f9 <= 0.02F)) {
                        Box expand = spot.box
                            .offset(spot.pos.getX() - vec.x, spot.pos.getY() - vec.y, spot.pos.getZ() - vec.z)
                            .expand(BOX_EXPANSION);
                        acceptFunction.accept(flag2 ? expand.withMinY(expand.maxY) : expand, f9);
                    }
                }
            }
        }

        private boolean isFinished() {
            return System.currentTimeMillis() - this.startTime > (long)(JumpEffect.this.duration.getValue().floatValue() * 1000.0);
        }

        private BlockPos surfaceBlockAt(BlockPos pos) {
            for (int i = 2; i >= -4; i--) {
                BlockPos pos2 = pos.up(i);
                BlockState blockState = IMinecraft.mc.world.getBlockState(pos2);
                BlockState blockState2 = IMinecraft.mc.world.getBlockState(pos2.up());
                boolean flag2 = !blockState.getCollisionShape(IMinecraft.mc.world, pos2).isEmpty();
                boolean flag3 = !blockState2.getCollisionShape(IMinecraft.mc.world, pos2.up()).isEmpty();
                if (flag2 && !flag3) {
                    return pos2;
                }
            }

            return null;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Spot(BlockPos pos, Box box, float distance) {
    }
}
