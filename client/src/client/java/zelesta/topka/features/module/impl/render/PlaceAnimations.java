package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.ClientBlockChangeEvent;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.render.BoxRenderer;

@ModuleInfo(
    name = "Place Animations",
    desc = "Block place animations",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public final class PlaceAnimations extends Module {
    private static final int MAX_ANIMATIONS = 96;
    private static final Map<Long, BlockState> HIDDEN_BLOCKS = new ConcurrentHashMap<>();
    private static final boolean CAN_HIDE_BLOCKS = !FabricLoader.getInstance().isModLoaded("sodium");
    private final BooleanSetting placement = new BooleanSetting(this, "Placement", true);
    private final BooleanSetting breaking = new BooleanSetting(this, "Breaking", true);
    private final BooleanSetting reducedMotion = new BooleanSetting(this, "Reduced Motion", false);
    private final SliderSetting durationMs = new SliderSetting(this, "Duration (ms)", 200.0F, 100.0F, 400.0F, 10.0F);
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private final Map<BlockPos, Particle> animations = new LinkedHashMap<>();

    public static boolean hides(BlockPos pos, BlockState state) {
        return !HIDDEN_BLOCKS.isEmpty() && HIDDEN_BLOCKS.get(pos.asLong()) == state;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.clearAnimations(true);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.clearAnimations(false);
    }

    @EventHandler
    public void onBlockChange(ClientBlockChangeEvent event) {
        if (mc.world != null && mc.player != null && event.pos.isWithinDistance(mc.player.getBlockPos(), 24.0)) {
            this.removeAnimation(event.pos, true);
            boolean placing = event.before.isAir() && this.placement.getValue() && canAnimate(event.after);
            boolean flag = event.after.isAir() && this.breaking.getValue() && canAnimate(event.before);
            if (placing || flag) {
                BlockPos immutable = event.pos.toImmutable();
                boolean overlay = this.reducedMotion.getValue() || placing && !CAN_HIDE_BLOCKS;
                BlockState state = placing ? event.after : event.before;
                if (this.animations.size() >= MAX_ANIMATIONS) {
                    this.removeAnimation(this.animations.keySet().iterator().next(), true);
                }

                long nanoTime = System.nanoTime();
                this.animations.put(immutable, new Particle(state, placing, overlay, nanoTime, this.durationMs.getValue().longValue() * 1000000L));
                if (placing && !overlay) {
                    HIDDEN_BLOCKS.put(immutable.asLong(), state);
                    rerenderBlock(immutable);
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        this.removeFinished(System.nanoTime());
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (mc.world != null && !this.animations.isEmpty()) {
            long nanoTime = System.nanoTime();
            this.removeFinished(nanoTime);
            MatrixStack matrixStack = event.getMatrixStack();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Immediate vertexConsumers = VertexConsumerProvider.immediate(this.bufferAllocator);
            ArrayList<Box> boxs = new ArrayList<>();

            for (Entry<BlockPos, Particle> entry : this.animations.entrySet()) {
                BlockPos pos = entry.getKey();
                Particle particle = entry.getValue();
                float f = MathHelper.clamp((float)(nanoTime - particle.start) / (float)particle.duration, 0.0F, 1.0F);
                float delta = 1.0F - (1.0F - f) * (1.0F - f) * (1.0F - f);
                if (particle.overlay) {
                    float value = this.reducedMotion.getValue() ? 0.015F : 0.015F + (1.0F - delta) * 0.18F;
                    boxs.add(new Box(pos).expand(value));
                } else {
                    float x = particle.placing ? MathHelper.lerp(delta, 0.36F, 1.0F) : MathHelper.lerp(delta, 1.0F, 0.05F);
                    matrixStack.push();
                    matrixStack.translate(pos.getX() + 0.5 - cameraPos.x, pos.getY() + 0.5 - cameraPos.y, pos.getZ() + 0.5 - cameraPos.z);
                    matrixStack.scale(x, x, x);
                    matrixStack.translate(-0.5, -0.5, -0.5);
                    int lightmapCoordinates = WorldRenderer.getLightmapCoordinates(mc.world, pos);
                    mc.getBlockRenderManager().renderBlockAsEntity(particle.state, matrixStack, vertexConsumers, lightmapCoordinates, OverlayTexture.DEFAULT_UV);
                    matrixStack.pop();
                }
            }

            vertexConsumers.draw();
            BoxRenderer.draw(event, this.bufferAllocator, boxs, ThemeProvider.getVisualColor(), false, true, false, 0.0F, 0.0F, 0, 155);
        }
    }

    private static boolean canAnimate(BlockState state) {
        return state.getRenderType() == BlockRenderType.MODEL && !state.hasBlockEntity() && state.getFluidState().isEmpty();
    }

    private void removeFinished(long l) {
        Iterator<Entry<BlockPos, Particle>> iterator = this.animations.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry<BlockPos, Particle> entry = (Entry)iterator.next();
            Particle particle = entry.getValue();
            if (l - particle.start >= particle.duration) {
                iterator.remove();
                if (HIDDEN_BLOCKS.remove(entry.getKey().asLong()) != null) {
                    rerenderBlock(entry.getKey());
                }
            }
        }
    }

    private void removeAnimation(BlockPos pos, boolean flag) {
        this.animations.remove(pos);
        if (HIDDEN_BLOCKS.remove(pos.asLong()) != null && flag) {
            rerenderBlock(pos);
        }
    }

    private void clearAnimations(boolean flag) {
        if (flag) {
            for (BlockPos pos : this.animations.keySet()) {
                if (HIDDEN_BLOCKS.remove(pos.asLong()) != null) {
                    rerenderBlock(pos);
                }
            }
        }

        HIDDEN_BLOCKS.clear();
        this.animations.clear();
    }

    private static void rerenderBlock(BlockPos pos) {
        if (mc.world != null) {
            int minX = pos.getX();
            int minY = pos.getY();
            int minZ = pos.getZ();
            mc.worldRenderer.scheduleBlockRenders(minX, minY, minZ, minX, minY, minZ);
        }
    }

    @Environment(EnvType.CLIENT)
    private record Particle(BlockState state, boolean placing, boolean overlay, long start, long duration) {
    }
}
