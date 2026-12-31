package zelesta.topka.other.utils.render;

import com.mojang.blaze3d.systems.RenderPass;
import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;

@Environment(EnvType.CLIENT)
public class ScissorUtil {
    private static final MinecraftClient MINECRAFT_CLIENT = MinecraftClient.getInstance();
    private static final Deque<int[]> SCISSOR_STACK = new ArrayDeque<>();

    public static void enable(float f, float f2, float f3, float f4, float f5) {
        DrawBatcher.barrier();
        int height = MINECRAFT_CLIENT.getWindow().getHeight();
        int i = Math.round(f * f5);
        int i2 = height - Math.round((f2 + f4) * f5);
        int i3 = Math.round((f + f3) * f5) - i;
        int i4 = height - Math.round(f2 * f5) - i2;
        if (!SCISSOR_STACK.isEmpty()) {
            int[] ints = SCISSOR_STACK.peek();
            int i5 = ints[0];
            int i6 = ints[1];
            int i7 = i5 + ints[2];
            int i8 = i6 + ints[3];
            int i9 = i + i3;
            int i10 = i2 + i4;
            i = Math.max(i, i5);
            i2 = Math.max(i2, i6);
            i9 = Math.min(i9, i7);
            i10 = Math.min(i10, i8);
            i3 = Math.max(0, i9 - i);
            i4 = Math.max(0, i10 - i2);
        }

        SCISSOR_STACK.push(new int[]{i, i2, i3, i4});
    }

    public static void enable(float f, float f2, float f3, float f4) {
        float f5 = Render2D.inOverlayMode
            ? 2.0F
            : MINECRAFT_CLIENT.getWindow()
                .calculateScaleFactor(MINECRAFT_CLIENT.options.getGuiScale().getValue(), MINECRAFT_CLIENT.forcesUnicodeFont());
        float f6 = ViewportScale.get();
        enable(f * f6, f2 * f6, f3 * f6, f4 * f6, f5);
    }

    public static void disable() {
        DrawBatcher.barrier();
        if (!SCISSOR_STACK.isEmpty()) {
            SCISSOR_STACK.pop();
        }
    }

    public static void reset() {
        DrawBatcher.barrier();
        SCISSOR_STACK.clear();
    }

    static int[] current() {
        return SCISSOR_STACK.peek();
    }

    public static void apply(RenderPass renderPass) {
        int[] ints = SCISSOR_STACK.peek();
        if (ints != null) {
            apply(renderPass, ints);
        }
    }

    static void apply(RenderPass renderPass, int[] ints) {
        if (ints == null) {
            renderPass.disableScissor();
        } else {
            renderPass.enableScissor(ints[0], ints[1], Math.max(0, ints[2]), Math.max(0, ints[3]));
        }
    }
}
