package zelesta.topka.features.module.impl.player.basefinder;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.border.WorldBorder;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public record BaseExtent(int minX, int minZ, int maxX, int maxZ) {
    public static final double NEAR = 64.0;
    private static final double SHUT_MARGIN = 2.0;
    private static final double UNBOUNDED_BORDER_SIZE = 2.9E7;

    @Nullable
    public static BaseExtent here(MinecraftClient client) {
        if (client.world == null) {
            return null;
        } else {
            WorldBorder worldBorder = client.world.getWorldBorder();
            double size = worldBorder.getSize();
            return size >= UNBOUNDED_BORDER_SIZE
                ? null
                : new BaseExtent(
                    (int)Math.floor(worldBorder.getBoundWest()),
                    (int)Math.floor(worldBorder.getBoundNorth()),
                    (int)Math.ceil(worldBorder.getBoundEast()),
                    (int)Math.ceil(worldBorder.getBoundSouth())
                );
        }
    }

    public double away(double d, double d2) {
        return Math.min(Math.min(d - this.minX, this.maxX - d), Math.min(d2 - this.minZ, this.maxZ - d2));
    }

    public boolean near(double d, double d2) {
        return this.away(d, d2) < NEAR;
    }

    public boolean shut(int i, int i2) {
        return this.away(i + 0.5, i2 + 0.5) < 2.0;
    }

    public BasePlan.@Nullable Bounds clip(BasePlan.Bounds bounds) {
        int i = 2;
        int minX = Math.max(bounds.minX(), this.minX + i);
        int minZ = Math.max(bounds.minZ(), this.minZ + i);
        int maxX = Math.min(bounds.maxX(), this.maxX - 1 - i);
        int maxZ = Math.min(bounds.maxZ(), this.maxZ - 1 - i);
        return minX <= maxX && minZ <= maxZ ? new BasePlan.Bounds(minX, minZ, maxX, maxZ) : null;
    }
}
