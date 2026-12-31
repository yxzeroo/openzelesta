package zelesta.topka.other.utils.other;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.FloatControl.Type;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GuiMusic {
    private static final int FADE_IN_MILLIS = 500;
    private static final int FADE_STEPS = 60;
    private static volatile Clip clip = null;
    private static volatile float volume = 0.0F;
    private static volatile int generation = 0;

    private GuiMusic() {
    }

    public static void start(float volume2) {
        synchronized (GuiMusic.class) {
            if (clip != null && clip.isRunning()) {
                return;
            }

            generation++;
        }

        int generation2 = generation;
        volume = volume2;
        CompletableFuture.runAsync(() -> {
            AudioInputStream audioInputStream = null;

            try {
                try {
                    InputStream resourceAsStream = GuiMusic.class.getResourceAsStream("/assets/client/sound/gui/gui_bg.wav");
                    if (resourceAsStream == null) {
                        return;
                    }

                    audioInputStream = AudioSystem.getAudioInputStream(new BufferedInputStream(resourceAsStream));
                    Clip clip2 = AudioSystem.getClip();
                    clip2.open(audioInputStream);
                    synchronized (GuiMusic.class) {
                        if (generation2 != generation) {
                            clip2.close();
                            return;
                        }

                        clip = clip2;
                    }

                    applyGain(clip2, 0.0F);
                    clip2.loop(-1);
                    clip2.start();
                    fadeIn(clip2, volume2);
                } catch (Exception exception) {
                    exception.printStackTrace();
                }
            } finally {
                if (audioInputStream != null) {
                    try {
                        audioInputStream.close();
                    } catch (Exception ignored) {
                    }
                }
            }
        });
    }

    public static void stop() {
        synchronized (GuiMusic.class) {
            generation++;
            Clip clip2 = clip;
            if (clip2 != null) {
                clip2.stop();
                clip2.close();
                clip = null;
            }
        }
    }

    public static void setVolume(float volume2) {
        volume = volume2;
        Clip clip2 = clip;
        if (clip2 != null && clip2.isOpen()) {
            applyGain(clip2, volume2);
        }
    }

    private static void fadeIn(Clip clip, float f) throws InterruptedException {
        long l = 8L;

        for (int i = 1; i <= FADE_STEPS && clip.isOpen(); i++) {
            float f2 = i / 60.0F;
            float f3 = 1.0F - (1.0F - f2) * (1.0F - f2);
            applyGain(clip, f3 * f);
            Thread.sleep(l);
        }

        if (clip.isOpen()) {
            applyGain(clip, f);
        }
    }

    private static void applyGain(Clip clip, float f) {
        if (clip.isControlSupported(Type.MASTER_GAIN)) {
            FloatControl control = (FloatControl)clip.getControl(Type.MASTER_GAIN);
            float f2 = (float)(Math.log10(f <= 1.0E-4F ? 1.0E-4F : f) * 20.0);
            control.setValue(Math.max(control.getMinimum(), Math.min(control.getMaximum(), f2)));
        }
    }
}
