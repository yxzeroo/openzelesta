package zelesta.topka.features.module.impl.render;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.AttackEvent;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.BillboardEffects;

@ModuleInfo(
    name = "Critical Hit Effect",
    desc = "Crit hit flash effect",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class CriticalHitEffect extends Module {
    private static final Identifier GLOW_TEXTURE = Identifier.of("client", "textures/particles/glow.png");
    private final SliderSetting duration = new SliderSetting(this, "Duration", 500.0F, 200.0F, 1500.0F, 50.0F);
    private final SliderSetting size = new SliderSetting(this, "Size", 2.5F, 0.5F, 5.0F, 0.1F);
    private final SliderSetting intensity = new SliderSetting(this, "Intensity", 1.0F, 0.2F, 1.0F, 0.05F);
    private final ModeSetting color = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom");
    private final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.color.is("Rainbow"));
    private final ColorSetting color2 = new ColorSetting(this, "Color", ColorUtil.getColor(255, 215, 0))
        .setVisible(() -> this.color.is("Custom"));
    private final List<Burst> bursts = new CopyOnWriteArrayList<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(4096);

    @Override
    public void onDisable() {
        this.bursts.clear();
        super.onDisable();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.bursts.clear();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player != null && mc.world != null) {
            if (event.getTarget() instanceof LivingEntity entity && this.isCriticalHit()) {
                this.bursts.add(new Burst(entity));
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            long longValue = this.duration.getValue().longValue();
            this.bursts.removeIf(helper -> currentTimeMillis - helper.start > longValue || mc.world.getEntityById(helper.entityId) == null);
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (!this.bursts.isEmpty()) {
            long currentTimeMillis = System.currentTimeMillis();
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);

            for (Burst helper : this.bursts) {
                float f = Math.min(1.0F, (float)((currentTimeMillis - helper.start) / this.duration.getValue().longValue()));
                if (!(f >= 1.0F)) {
                    float f2 = 1.0F - (1.0F - f) * (1.0F - f);
                    float f3 = (1.0F - f) * this.intensity.getValue();
                    int color = this.getColor();
                    int argb = ColorUtil.replAlpha(color, (int)(f3 * 255.0F));
                    int argb2 = ColorUtil.replAlpha(color, (int)(f3 * 0.45F * 255.0F));
                    float f4 = this.size.getValue() * (0.15F + 1.85F * f2);
                    float f5 = f * 120.0F;
                    BillboardEffects.draw(
                        immediate,
                        event.getMatrixStack().peek().getPositionMatrix(),
                        GLOW_TEXTURE,
                        camera,
                        cameraPos,
                        helper.center,
                        f4 * 5.2F,
                        f5,
                        argb2
                    );
                    BillboardEffects.draw(
                        immediate,
                        event.getMatrixStack().peek().getPositionMatrix(),
                        GLOW_TEXTURE,
                        camera,
                        cameraPos,
                        helper.center,
                        f4 * 2.0F,
                        f5,
                        argb
                    );
                    BillboardEffects.draw(
                        immediate,
                        event.getMatrixStack().peek().getPositionMatrix(),
                        GLOW_TEXTURE,
                        camera,
                        cameraPos,
                        helper.center,
                        f4 * 2.0F,
                        f5 + 45.0F,
                        argb
                    );
                }
            }

            immediate.draw();
        }
    }

    private int getColor() {
        return switch (this.color.getValue()) {
            case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
            case "Custom" -> this.color2.getValue();
            default -> ThemeProvider.getVisualColor();
        };
    }

    private boolean isCriticalHit() {
        return mc.player.fallDistance > 0.0
            && !mc.player.isOnGround()
            && !mc.player.isTouchingWater()
            && !mc.player.isClimbing()
            && !mc.player.hasVehicle();
    }

    @Environment(EnvType.CLIENT)
    private static class Burst {
        final int entityId;
        final Vec3d center;
        final long start;

        Burst(Entity entity) {
            this.entityId = entity.getId();
            this.center = entity.getEntityPos().add(0.0, entity.getHeight() * 0.75, 0.0);
            this.start = System.currentTimeMillis();
        }
    }
}
