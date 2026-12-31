package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.render.entity.model.EndCrystalEntityModel;
import net.minecraft.client.render.entity.state.EndCrystalEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "End Crystals",
    desc = "Custom end crystals",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class EndCrystals extends Module {
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.colorMode.is("Rainbow"));
    public final ColorSetting crystalColor = new ColorSetting(this, "Crystal color", -6565633)
        .setVisible(() -> this.colorMode.is("Custom"));
    public final BooleanSetting customGlassColor = new BooleanSetting(this, "Separate glass color", false);
    public final ColorSetting glassColor = new ColorSetting(this, "Glass color", -1).setVisible(this.customGlassColor::getValue);
    public final BooleanSetting outerGlass = new BooleanSetting(this, "Outer glass", true);
    public final BooleanSetting innerGlass = new BooleanSetting(this, "Inner glass", true);
    public final BooleanSetting cube = new BooleanSetting(this, "Cube", true);
    public final MultiBooleanSetting parts = new MultiBooleanSetting(this, "Parts", this.outerGlass, this.innerGlass, this.cube);
    public final SliderSetting yOffset = new SliderSetting(this, "Y offset", 0.0F, -2.0F, 2.0F, 0.05F);
    public final SliderSetting size = new SliderSetting(this, "Size", 2.0F, 0.5F, 3.0F, 0.05F);
    public final SliderSetting spinSpeed = new SliderSetting(this, "Spin speed", 1.0F, 0.1F, 3.0F, 0.05F);
    public final BooleanSetting breakGhosts = new BooleanSetting(this, "Break ghosts", true);
    public final SliderSetting breakDuration = new SliderSetting(this, "Break duration", 1.0F, 0.1F, 3.0F, 0.05F)
        .setVisible(this.breakGhosts::getValue);
    public final SliderSetting breakScale = new SliderSetting(this, "Break scale", 0.5F, 0.0F, 2.0F, 0.05F)
        .setVisible(this.breakGhosts::getValue);
    private static final Identifier CRYSTAL_TEXTURE = Identifier.ofVanilla("textures/entity/end_crystal/end_crystal.png");
    private static final RenderLayer CRYSTAL_LAYER = RenderLayers.entityTranslucent(CRYSTAL_TEXTURE);
    private final Map<Vec3d, Pose> poses = new HashMap<>();
    private final List<BreakGhost> ghosts = new ArrayList<>();
    private EndCrystalEntityModel endCrystalEntityModel;

    public static EndCrystals get() {
        return Instance.get(EndCrystals.class);
    }

    public int resolveColor() {
        int i2 = switch (this.colorMode.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.crystalColor.getValue();
            default -> ColorUtil.getClientColor1(1);
        };
        return 0xFF000000 | i2 & 16777215;
    }

    public int resolveGlassColor() {
        return this.customGlassColor.getValue() ? 0xFF000000 | this.glassColor.getValue() & 16777215 : this.resolveColor();
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        this.poses.clear();
        this.ghosts.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.poses.clear();
        this.ghosts.clear();
    }

    public void renderCrystal(EndCrystalEntityRenderState endCrystalEntityRenderState, MatrixStack matrices, EndCrystalEntityModel endCrystalEntityModel) {
        this.endCrystalEntityModel = endCrystalEntityModel;
        matrices.push();
        matrices.translate(0.0F, -0.5F + this.yOffset.getValue(), 0.0F);
        matrices.translate(0.0F, 0.5F, 0.0F);
        float x = this.size.getValue();
        matrices.scale(x, x, x);
        matrices.translate(0.0F, -0.5F, 0.0F);
        float age = endCrystalEntityRenderState.age;
        endCrystalEntityRenderState.age = endCrystalEntityRenderState.age * this.spinSpeed.getValue();
        endCrystalEntityModel.setAngles(endCrystalEntityRenderState);
        endCrystalEntityRenderState.age = age;
        this.poses.put(new Vec3d(endCrystalEntityRenderState.x, endCrystalEntityRenderState.y, endCrystalEntityRenderState.z), new Pose(endCrystalEntityModel.outerGlass.yaw, endCrystalEntityModel.outerGlass.originY));
        Immediate entityVertexConsumers = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer buffer = entityVertexConsumers.getBuffer(CRYSTAL_LAYER);
        int resolveColor = this.resolveColor();
        int resolveGlassColor = this.resolveGlassColor();
        endCrystalEntityModel.base.visible = true;
        endCrystalEntityModel.outerGlass.visible = false;
        endCrystalEntityModel.innerGlass.visible = false;
        endCrystalEntityModel.cube.visible = this.parts.getValue("Cube");
        endCrystalEntityModel.render(matrices, buffer, 15728880, OverlayTexture.DEFAULT_UV, resolveColor);
        endCrystalEntityModel.cube.visible = false;
        endCrystalEntityModel.base.visible = false;
        endCrystalEntityModel.outerGlass.visible = this.parts.getValue("Outer glass");
        endCrystalEntityModel.innerGlass.visible = this.parts.getValue("Inner glass");
        endCrystalEntityModel.render(matrices, buffer, 15728880, OverlayTexture.DEFAULT_UV, resolveGlassColor);
        this.showAllParts(endCrystalEntityModel);
        entityVertexConsumers.draw();
        matrices.pop();
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (this.breakGhosts.getValue() && !this.ghosts.isEmpty() && this.endCrystalEntityModel != null) {
            if (mc.player != null && mc.world != null) {
                long currentTimeMillis = System.currentTimeMillis();
                this.ghosts.removeIf(helper -> helper.isFinished(currentTimeMillis));
                if (!this.ghosts.isEmpty()) {
                    Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                    MatrixStack matrixStack = event.getMatrixStack();
                    Immediate entityVertexConsumers = mc.getBufferBuilders().getEntityVertexConsumers();
                    VertexConsumer buffer = entityVertexConsumers.getBuffer(CRYSTAL_LAYER);
                    EndCrystalEntityModel endCrystalEntityModel = this.endCrystalEntityModel;
                    int resolveColor = this.resolveColor();

                    for (BreakGhost ghost : this.ghosts) {
                        float progress = ghost.progress(currentTimeMillis);
                        float f2 = 1.0F - progress;
                        float x = this.size.getValue() * (1.0F + this.breakScale.getValue() * progress);
                        matrixStack.push();
                        Vec3d vec = ghost.pos.subtract(cameraPos);
                        matrixStack.translate(vec.x, vec.y, vec.z);
                        matrixStack.translate(0.0F, -0.5F + this.yOffset.getValue(), 0.0F);
                        matrixStack.translate(0.0F, 0.5F, 0.0F);
                        matrixStack.scale(x, x, x);
                        matrixStack.translate(0.0F, -0.5F, 0.0F);
                        endCrystalEntityModel.outerGlass.yaw = ghost.yaw;
                        endCrystalEntityModel.outerGlass.originY = ghost.originY;
                        this.applyPartVisibility(endCrystalEntityModel);
                        endCrystalEntityModel.render(matrixStack, buffer, 15728880, OverlayTexture.DEFAULT_UV, ColorUtil.replAlpha(resolveColor, f2));
                        this.showAllParts(endCrystalEntityModel);
                        matrixStack.pop();
                    }

                    entityVertexConsumers.draw();
                }
            } else {
                this.ghosts.clear();
            }
        }
    }

    public void checkRemovedEntity(int i) {
        if (mc.world != null) {
            if (mc.world.getEntityById(i) instanceof EndCrystalEntity endCrystalEntity) {
                Vec3d entityPos = endCrystalEntity.getEntityPos();
                Vec3d pos = null;
                Pose pose = null;
                double d = 0.1;

                for (Entry<Vec3d, Pose> entry : this.poses.entrySet()) {
                    double squaredDistanceTo = entry.getKey().squaredDistanceTo(entityPos);
                    if (squaredDistanceTo < d) {
                        d = squaredDistanceTo;
                        pos = entry.getKey();
                        pose = entry.getValue();
                    }
                }

                if (pos != null && pose != null) {
                    int i2 = (int)(600.0F / this.breakDuration.getValue());
                    this.ghosts.add(new BreakGhost(pos, pose.yaw(), pose.originY(), i2));
                    this.poses.remove(pos);
                }
            }
        }
    }

    public void clearTracking() {
        this.poses.clear();
        this.ghosts.clear();
    }

    private void applyPartVisibility(EndCrystalEntityModel endCrystalEntityModel) {
        endCrystalEntityModel.base.visible = true;
        endCrystalEntityModel.outerGlass.visible = this.parts.getValue("Outer glass");
        endCrystalEntityModel.innerGlass.visible = this.parts.getValue("Inner glass");
        endCrystalEntityModel.cube.visible = this.parts.getValue("Cube");
    }

    private void showAllParts(EndCrystalEntityModel endCrystalEntityModel) {
        endCrystalEntityModel.base.visible = true;
        endCrystalEntityModel.outerGlass.visible = true;
        endCrystalEntityModel.innerGlass.visible = true;
        endCrystalEntityModel.cube.visible = true;
    }

    @Environment(EnvType.CLIENT)
    private static final class BreakGhost {
        final Vec3d pos;
        final float yaw;
        final float originY;
        final long start;
        final int durationMs;

        BreakGhost(Vec3d pos, float yaw, float originY, int i) {
            this.pos = pos;
            this.yaw = yaw;
            this.originY = originY;
            this.start = System.currentTimeMillis();
            this.durationMs = Math.max(50, i);
        }

        float progress(long l) {
            return MathHelper.clamp((float)(l - this.start) / this.durationMs, 0.0F, 1.0F);
        }

        boolean isFinished(long l) {
            return this.progress(l) >= 1.0F;
        }
    }

    @Environment(EnvType.CLIENT)
    private record Pose(float yaw, float originY) {
    }
}
