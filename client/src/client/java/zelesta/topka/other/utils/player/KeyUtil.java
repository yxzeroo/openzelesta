package zelesta.topka.other.utils.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import org.lwjgl.glfw.GLFW;
import zelesta.topka.other.utils.annotation.IMinecraft;

@Environment(EnvType.CLIENT)
public final class KeyUtil implements IMinecraft {
    private KeyUtil() {
    }

    public static boolean isDown(KeyBinding keyBinding) {
        try {
            Key fromTranslationKey = InputUtil.fromTranslationKey(keyBinding.getBoundKeyTranslationKey());
            int code = fromTranslationKey.getCode();
            if (code > 0) {
                if (fromTranslationKey.getCategory() == Type.MOUSE) {
                    return GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), code) == 1;
                }

                return InputUtil.isKeyPressed(mc.getWindow(), code);
            }
        } catch (Exception ignored) {
        }

        int code2 = keyBinding.getDefaultKey().getCode();
        return code2 > 0 && InputUtil.isKeyPressed(mc.getWindow(), code2);
    }

    public static void restore(KeyBinding keyBinding) {
        keyBinding.setPressed(mc.currentScreen == null && isDown(keyBinding));
    }
}
