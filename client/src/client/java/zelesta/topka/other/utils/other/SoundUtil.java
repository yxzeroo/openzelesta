package zelesta.topka.other.utils.other;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioFormat.Encoding;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.FloatControl.Type;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

@Environment(EnvType.CLIENT)
public class SoundUtil {
    private static final CopyOnWriteArrayList<Clip> ACTIVE_CLIPS = new CopyOnWriteArrayList<>();

    public static void playHitSound(String text, float f, float f2) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null) {
            client.world.playSound(client.player, client.player.getBlockPos(), SoundEvent.of(Identifier.of("client", "hits/" + text)), SoundCategory.MASTER, f, f2);
        }
    }

    public static String hitFile(String text) {
        switch (text) {
            case "Oplata":
                return "oplata";
            case "Signal":
                return "signal";
            case "Screenshot 2":
                return "screenshot2";
            case "Uwu":
                return "uwu";
            case "Bonk":
                return "bonk";
            case "Screenshot":
                return "screenshot";
            case "Bonk 2":
                return "bonk2";
        }

        return "aura";
    }

    public static void playSound_wav(String text, float f) {
        playSound_wav(text, f, 1.0F);
    }

    public static long durationMs(String text) {
        try (InputStream input = SoundUtil.class.getResourceAsStream("/assets/client/sound/" + text + ".wav")) {
            if (input == null) {
                return 0L;
            }

            try (AudioInputStream audio = AudioSystem.getAudioInputStream(new BufferedInputStream(input))) {
                AudioFormat format = audio.getFormat();
                long frames = audio.getFrameLength();
                return frames <= 0L || format.getFrameRate() <= 0.0F ? 0L : (long)(frames * 1000.0 / format.getFrameRate());
            }
        } catch (Exception exception) {
            return 0L;
        }
    }

    public static void playSound_wav(String text, float f, float f2) {
        CompletableFuture.runAsync(() -> {
            try {
                cleanUpClips();
                String text2 = "/assets/client/sound/" + text + ".wav";
                InputStream resourceAsStream = SoundUtil.class.getResourceAsStream(text2);
                if (resourceAsStream == null) {
                    return;
                }

                try (AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(new BufferedInputStream(resourceAsStream))) {
                    Clip clip = AudioSystem.getClip();
                    if (Math.abs(f2 - 1.0F) < 0.001F) {
                        clip.open(audioInputStream);
                    } else {
                        openAtSpeed(clip, audioInputStream, f2);
                    }

                    if (clip.isControlSupported(Type.MASTER_GAIN)) {
                        FloatControl control = (FloatControl)clip.getControl(Type.MASTER_GAIN);
                        float f3 = Math.max(0.0F, Math.min(1.0F, f));
                        float f4 = (float)(Math.log10(f3 <= 0.0F ? 1.0E-4 : f3) * 20.0);
                        control.setValue(f4);
                    }

                    clip.addLineListener(lineEvent -> {
                        if (lineEvent.getType() == javax.sound.sampled.LineEvent.Type.STOP) {
                            clip.close();
                            ACTIVE_CLIPS.remove(clip);
                        }
                    });
                    ACTIVE_CLIPS.add(clip);
                    clip.start();
                }
            } catch (Exception exception) {
                exception.printStackTrace();
            }
        });
    }

    private static void openAtSpeed(Clip clip, AudioInputStream audioInputStream, float f) throws Exception {
        float f2 = Math.max(0.5F, Math.min(2.0F, f));
        AudioInputStream audioInputStream2 = audioInputStream;
        AudioFormat format = audioInputStream.getFormat();
        if (format.getEncoding() != Encoding.PCM_SIGNED) {
            audioInputStream2 = AudioSystem.getAudioInputStream(Encoding.PCM_SIGNED, audioInputStream);
            format = audioInputStream2.getFormat();
        }

        byte[] allBytes = audioInputStream2.readAllBytes();
        if (audioInputStream2 != audioInputStream) {
            audioInputStream2.close();
        }

        int frameSize = format.getFrameSize();
        if (frameSize <= 0) {
            clip.open(format, allBytes, 0, allBytes.length);
        } else {
            int i = allBytes.length / frameSize;
            int i2 = (int)(i / f2);
            if (i2 <= 0) {
                clip.open(format, allBytes, 0, allBytes.length);
            } else {
                byte[] bytes = new byte[i2 * frameSize];

                for (int j = 0; j < i2; j++) {
                    int i3 = Math.min(i - 1, (int)(j * f2));
                    System.arraycopy(allBytes, i3 * frameSize, bytes, j * frameSize, frameSize);
                }

                clip.open(format, bytes, 0, bytes.length);
            }
        }
    }

    private static void cleanUpClips() {
        ACTIVE_CLIPS.removeIf(clip -> !clip.isOpen());
    }
}
