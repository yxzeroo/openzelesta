package zelesta.topka.other.utils.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix3x2fStack;

@Environment(EnvType.CLIENT)
public class ItemRender {
    private static final MinecraftClient MINECRAFT_CLIENT = MinecraftClient.getInstance();
    private static final Map<String, CachedSprite> SPRITE_CACHE = new ConcurrentHashMap<>();
    private static final Random RANDOM = Random.create();
    private static final int DESIGN_GUI_SCALE = 2;

    private static int guiScale() {
        int guiScale = MINECRAFT_CLIENT.options.getGuiScale().getValue();
        if (guiScale == 0) {
            guiScale = MINECRAFT_CLIENT.getWindow().calculateScaleFactor(0, MINECRAFT_CLIENT.forcesUnicodeFont());
        }

        return guiScale;
    }

    private static float guiScaleCorrection() {
        return 2.0F / guiScale();
    }

    public static boolean isBlockItem(ItemStack stack) {
        return stack.getItem() instanceof BlockItem;
    }

    public static boolean isPotionItem(ItemStack stack) {
        return stack.getItem() == Items.POTION
            || stack.getItem() == Items.SPLASH_POTION
            || stack.getItem() == Items.LINGERING_POTION
            || stack.getItem() == Items.TIPPED_ARROW;
    }

    public static boolean hasGlint(ItemStack stack) {
        return stack.hasGlint();
    }

    public static boolean needsContextRender(ItemStack stack) {
        return isBlockItem(stack) || isPotionItem(stack) || hasGlint(stack);
    }

    public static void drawItem(ItemStack stack, float f, float f2, float f3, float f4) {
        drawItem(stack, f, f2, f3, f4, -1);
    }

    public static void drawItem(ItemStack stack, float f, float f2, float f3, float f4, int i) {
        if (!stack.isEmpty() && !(f4 <= 0.01F)) {
            if (!needsContextRender(stack)) {
                Sprite spriteForStack = getSpriteForStack(stack);
                if (spriteForStack != null) {
                    int i2 = scaleAlpha(i, f4);
                    float f5 = 16.0F * f3;
                    Render2D.drawSprite(spriteForStack, f, f2, f5, f5, i2, true);
                }
            }
        }
    }

    public static void drawSpriteIcon(ItemStack stack, float f, float f2, float f3, float f4) {
        if (!stack.isEmpty() && !(f4 <= 0.01F)) {
            Sprite spriteForStack = getSpriteForStack(stack);
            if (spriteForStack != null) {
                Render2D.drawSprite(spriteForStack, f, f2, f3, f3, scaleAlpha(-1, f4), true);
            }
        }
    }

    public static void drawBlockItem(DrawContext context, ItemStack item, float f, float f2, float f3, float f4) {
        if (!item.isEmpty() && !(f4 <= 0.01F)) {
            float guiScaleCorrection2 = guiScaleCorrection();
            float f6 = f3 * guiScaleCorrection2;
            float f7 = 16.0F * f3;
            float f8 = f + f7 / 2.0F;
            float f9 = f2 + f7 / 2.0F;
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(f8, f9);
            matrices.scale(f6, f6);
            matrices.translate(-8.0F, -8.0F);
            context.drawItem(item, 0, 0);
            matrices.popMatrix();
        }
    }

    public static void drawItemWithContext(DrawContext context, ItemStack item, float f, float f2, float f3, float f4) {
        if (!item.isEmpty() && !(f4 <= 0.01F)) {
            float guiScaleCorrection2 = guiScaleCorrection();
            float f6 = f3 * guiScaleCorrection2;
            float f7 = 16.0F * f3;
            float f8 = f + f7 / 2.0F;
            float f9 = f2 + f7 / 2.0F;
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(f8, f9);
            matrices.scale(f6, f6);
            matrices.translate(-8.0F, -8.0F);
            context.drawItem(item, 0, 0);
            matrices.popMatrix();
        }
    }

    public static void drawItemCentered(ItemStack stack, float f, float f2, float f3, float f4) {
        float f5 = 16.0F * f3;
        float f6 = f - f5 / 2.0F;
        float f7 = f2 - f5 / 2.0F;
        drawItem(stack, f6, f7, f3, f4);
    }

    public static void drawItemCenteredWithContext(DrawContext context, ItemStack stack, float f, float f2, float f3, float f4) {
        float f5 = 16.0F * f3;
        float f6 = f - f5 / 2.0F;
        float f7 = f2 - f5 / 2.0F;
        drawItemWithContext(context, stack, f6, f7, f3, f4);
    }

    public static Sprite getSpriteForStack(ItemStack stack) {
        String string = cacheKey(stack);
        CachedSprite data = SPRITE_CACHE.get(string);
        if (data != null) {
            return data.sprite;
        } else {
            try {
                ItemRenderState renderState = new ItemRenderState();
                MINECRAFT_CLIENT.getItemModelManager().clearAndUpdate(renderState, stack, ItemDisplayContext.GUI, MINECRAFT_CLIENT.world, null, 0);
                Sprite particleSprite = renderState.getParticleSprite(RANDOM);
                if (particleSprite != null) {
                    SPRITE_CACHE.put(string, new CachedSprite(particleSprite));
                    return particleSprite;
                }
            } catch (Exception ignored) {
            }

            return null;
        }
    }

    private static String cacheKey(ItemStack stack) {
        return stack.getItem().toString() + "_" + stack.getComponents().hashCode();
    }

    private static int scaleAlpha(int i, float f) {
        int i2 = (int)((i >> 24 & 0xFF) * f);
        return i2 << 24 | i & 16777215;
    }

    public static void clearCache() {
        SPRITE_CACHE.clear();
    }

    @Environment(EnvType.CLIENT)
    private record CachedSprite(Sprite sprite) {
    }
}
