package zelesta.topka.other.utils.math;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.win32.StdCallLibrary;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.glfw.GLFWNativeWin32;

@Environment(EnvType.CLIENT)
public class DarkUtils {
    public static void enableImmersiveDarkMode(long l) {
        if (Platform.isWindows() && l != 0L) {
            try {
                long l2 = GLFWNativeWin32.glfwGetWin32Window(l);
                if (l2 == 0L) {
                    return;
                }

                HWND hwnd = new HWND(new Pointer(l2));
                int b = 20;
                Memory memory = new Memory(4L);
                memory.setInt(0L, 1);
                int i = DwmApi.INSTANCE.DwmSetWindowAttribute(hwnd, b, memory, 4);
                if (i != 0) {
                    int b2 = 19;
                    DwmApi.INSTANCE.DwmSetWindowAttribute(hwnd, b2, memory, 4);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public interface DwmApi extends StdCallLibrary {
        DwmApi INSTANCE = Native.loadLibrary("dwmapi", DwmApi.class);

        int DwmSetWindowAttribute(HWND hwnd, int i, Pointer pointer, int i2);
    }
}
