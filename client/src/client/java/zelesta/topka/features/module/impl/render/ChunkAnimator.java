package zelesta.topka.features.module.impl.render;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import zelesta.hud.compat.ModCompat;
import zelesta.hud.render.gpu.FrameEnd;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.animation.Easings;
import zelesta.topka.other.utils.math.ChatUtil;

@ModuleInfo(
    name = "Chunk Animator",
    desc = "Animated chunk loading",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ChunkAnimator extends Module {
    private static final int CLOCK_REFRESH_TICKS = 20;
    private static ChunkAnimator chunkAnimator;
    public final ModeSetting mode = new ModeSetting(this, "Mode", "Below", "Above", "Hybrid", "Side");
    public final ModeSetting easing = new ModeSetting(this, "Easing", "Smooth", "Back", "Bounce", "Linear");
    public final SliderSetting duration = new SliderSetting(this, "Duration", 1.0F, 0.2F, 3.0F, 0.1F);
    public final SliderSetting distance = new SliderSetting(this, "Distance", 48.0F, 8.0F, 128.0F, 1.0F);
    private final Map<Object, Particle> animations = new WeakHashMap<>();

    public ChunkAnimator() {
        chunkAnimator = this;
    }

    @Override
    protected void onEnable() {
        if (ModCompat.sodium()) {
            ChatUtil.addChatMessage("§cChunk Animator does not work with Sodium (it replaces chunk rendering).");
            this.setEnabled(false, false);
        }
    }

    public static void animate(Object object, BlockPos pos, Matrix4f matrix4f) {
        ChunkAnimator chunkAnimator2 = chunkAnimator;
        if (chunkAnimator2 != null) {
            boolean enabled = chunkAnimator2.isEnabled();
            if (enabled || FrameEnd.ticksSinceOpened() % 20L == 0L) {
                long measuringTimeMs = Util.getMeasuringTimeMs();
                long longValue = pos.asLong();
                Particle particle = chunkAnimator2.animations.get(object);
                if (particle == null || particle.origin() != longValue) {
                    particle = new Particle(longValue, enabled ? measuringTimeMs : 0L);
                    chunkAnimator2.animations.put(object, particle);
                }

                if (enabled) {
                    float value = (float)(measuringTimeMs - particle.start()) / (chunkAnimator2.duration.getValue() * 1000.0F);
                    if (!(value >= 1.0F)) {
                        float f = chunkAnimator2.distance.getValue() * (1.0F - chunkAnimator2.ease(MathHelper.clamp(value, 0.0F, 1.0F)));
                        if (chunkAnimator2.mode.is("Side")) {
                            if (mc.player != null) {
                                double d = pos.getX() + 8 - mc.player.getX();
                                double d2 = pos.getZ() + 8 - mc.player.getZ();
                                double d3 = Math.sqrt(d * d + d2 * d2);
                                if (d3 > 0.001) {
                                    matrix4f.translate((float)(d / d3 * f), 0.0F, (float)(d2 / d3 * f));
                                }
                            }
                        } else {
                            float f3 = switch (chunkAnimator2.mode.getValue()) {
                                case "Hybrid" -> mc.player != null && pos.getY() + 8 > mc.player.getY() ? 1.0F : -1.0F;
                                case "Above" -> 1.0F;
                                default -> -1.0F;
                            };
                            matrix4f.translate(0.0F, f3 * f, 0.0F);
                        }
                    }
                }
            }
        }
    }

    private float ease(float f) {
        return switch (this.easing.getValue()) {
            case "Linear" -> f;
            case "Back" -> (float)Easings.BACK_OUT.ease(f);
            case "Bounce" -> (float)Easings.BOUNCE_OUT.ease(f);
            default -> (float)Easings.QUART_OUT.ease(f);
        };
    }

    @Environment(EnvType.CLIENT)
    private record Particle(long origin, long start) {
    }
}
