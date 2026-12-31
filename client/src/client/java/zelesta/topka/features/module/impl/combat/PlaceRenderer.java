package zelesta.topka.features.module.impl.combat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.utils.render.BoxRenderer;

@Environment(EnvType.CLIENT)
final class PlaceRenderer {
    private static final long FADE_MS = 300L;
    private final Map<BlockPos, Long> placedAt = new LinkedHashMap<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(16384);

    void add(BlockPos pos) {
        this.placedAt.put(pos.toImmutable(), System.currentTimeMillis());
    }

    void clear() {
        this.placedAt.clear();
    }

    void render(EventRender3D event, String text, String text2, int i, int i2) {
        long currentTimeMillis = System.currentTimeMillis();
        this.placedAt.values().removeIf(l -> currentTimeMillis - l > FADE_MS);

        for (Entry<BlockPos, Long> entry : this.placedAt.entrySet()) {
            long l2 = currentTimeMillis - entry.getValue();
            float f = Math.clamp((float)l2 / 300.0F, 0.0F, 1.0F);
            float f3 = switch (text2) {
                case "TNT" -> 1.0F + (float)Math.max(0L, l2 - 200L) / 400.0F;
                case "Fill" -> f;
                case "Pull" -> Math.max(1.0F, 1.5F - (float)l2 / 400.0F);
                case "Flash" -> l2 < 100L ? (float)l2 / 100.0F : 1.0F - (float)(l2 - 100L) / 400.0F;
                case "Hover" -> 1.0F + (float)l2 / 1500.0F;
                case "Decrease" -> 1.0F - f;
                default -> 1.0F;
            };
            float f4 = switch (text2) {
                case "Fade" -> 1.0F - f;
                case "Grow" -> f;
                default -> Math.min(1.0F, f3);
            };
            Box expand = new Box(entry.getKey());
            if (text2.equals("Grow")) {
                expand = new Box(expand.minX, expand.minY, expand.minZ, expand.maxX, expand.minY + f, expand.maxZ);
            } else if (f3 != 1.0F) {
                expand = expand.expand((f3 - 1.0F) / 2.0F);
            }

            int i3 = Math.round((i >>> 24) * f4);
            int i4 = Math.round((i2 >>> 24) * f4);
            if (text.equals("Fill") || text.equals("Both") || text.equals("Shader")) {
                BoxRenderer.draw(event, this.bufferAllocator, expand, i | 0xFF000000, true, false, false, 0.0F, 0.0F, i3, 0);
            }

            if (text.equals("Line") || text.equals("Both") || text.equals("Shader")) {
                boolean flag = text.equals("Shader");
                BoxRenderer.draw(event, this.bufferAllocator, expand, i2 | 0xFF000000, false, true, flag, 3.0F, 0.8F, 0, i4);
            }
        }
    }
}
