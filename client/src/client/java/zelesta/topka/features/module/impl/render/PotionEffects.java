package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Potion Effects",
    desc = "Fancy potion trails",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public final class PotionEffects extends Module {
    private static final int MAX_TRACKED_POTIONS = 32;
    public final BooleanSetting inFlight = new BooleanSetting(this, "In flight", true);
    public final BooleanSetting onSplash = new BooleanSetting(this, "On splash", true);
    public final SliderSetting range = new SliderSetting(this, "Range", 64.0F, 8.0F, 128.0F, 1.0F);
    private final PotionBurst potionBurst = new PotionBurst();
    private final BufferAllocator bufferAllocator = new BufferAllocator(65536);
    private final Immediate immediate = VertexConsumerProvider.immediate(this.bufferAllocator);

    public static PotionEffects get() {
        return Instance.get(PotionEffects.class);
    }

    @Override
    protected void onDisable() {
        this.potionBurst.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.potionBurst.clear();
    }

    public void onPotionSplash(BlockPos vec, int i) {
        if (this.isEnabled() && this.onSplash.getValue() && mc.player != null && mc.world != null) {
            Vec3d center = Vec3d.ofBottomCenter(vec).add(0.0, 0.1, 0.0);
            if (center.squaredDistanceTo(mc.player.getEntityPos()) <= this.rangeSquared()) {
                this.potionBurst.add(center, i & 16777215);
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (mc.player != null && mc.world != null) {
            long currentTimeMillis = System.currentTimeMillis();
            boolean flag = this.potionBurst.active(currentTimeMillis) && this.onSplash.getValue();
            boolean inFlight = this.inFlight.getValue();
            if (flag || inFlight) {
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                Matrix4f positionMatrix = event.getMatrixStack().peek().getPositionMatrix();
                if (flag) {
                    this.potionBurst.render(this.immediate, positionMatrix, cameraPos, currentTimeMillis);
                }

                if (inFlight) {
                    Vec3d entityPos = mc.player.getEntityPos();
                    double rangeSquared = this.rangeSquared();
                    int i = 0;

                    for (Entity entity : mc.world.getEntities()) {
                        if (entity instanceof PotionEntity potionEntity
                            && !potionEntity.isRemoved()
                            && !(potionEntity.getEntityPos().squaredDistanceTo(entityPos) > rangeSquared)) {
                            PotionBurst.flight(this.immediate, positionMatrix, cameraPos, potionEntity, event.getTickDelta(), currentTimeMillis);
                            if (++i >= MAX_TRACKED_POTIONS) {
                                break;
                            }
                        }
                    }
                }

                this.immediate.draw();
            }
        }
    }

    private double rangeSquared() {
        double floatValue = this.range.getValue().floatValue();
        return floatValue * floatValue;
    }
}
