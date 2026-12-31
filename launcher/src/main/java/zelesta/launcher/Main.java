package zelesta.launcher;

import java.awt.DisplayMode;
import java.awt.GraphicsEnvironment;
import javafx.application.Application;
import zelesta.launcher.core.AntiDebug;
import zelesta.launcher.core.SingleInstance;
import zelesta.launcher.ui.App;

public final class Main {
    private Main() {
    }

    public static void main(String[] strings) {
        if (SingleInstance.acquire()) {
            applyDisplayPulse();
            // Vendor AntiDebug / AntiVm / telemetry checks disabled (classes kept).
            Application.launch(App.class, strings);
        }
    }

    private static void applyDisplayPulse() {
        if (System.getProperty("quantum.pulse") == null && System.getProperty("javafx.animation.pulse") == null) {
            int refreshRate = 0;
            String zelestaPulseHz = System.getenv("ZELESTA_PULSE_HZ");
            if (zelestaPulseHz != null && zelestaPulseHz.matches("\\d{2,3}")) {
                refreshRate = Integer.parseInt(zelestaPulseHz);
            }

            if (refreshRate == 0) {
                try {
                    DisplayMode displayMode = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDisplayMode();
                    refreshRate = displayMode.getRefreshRate();
                } catch (Throwable throwable) {
                    refreshRate = 0;
                }
            }

            if (refreshRate < 48 || refreshRate > 480) {
                refreshRate = 60;
            }

            String text2 = Integer.toString(refreshRate);
            System.setProperty("quantum.pulse", text2);
            System.setProperty("javafx.animation.pulse", text2);
        }
    }
}
