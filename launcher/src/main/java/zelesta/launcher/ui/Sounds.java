package zelesta.launcher.ui;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;
import zelesta.launcher.core.Dirs;

final class Sounds {
    private static final int SAMPLE_RATE = 44100;
    private static final int BLOCK_FRAMES = 128;
    private static final int LINE_BUFFER_BYTES = 4096;
    private static final int FADE_SAMPLES = 96;
    private static final int MAX_VOICES = 14;
    private static final long TICK_INTERVAL_NANOS = 16000000L;
    private static final long REPEAT_INTERVAL_NANOS = 36000000L;
    private static final Path PREFS_PATH = Dirs.ROOT.resolve("launcher-audio.properties");
    private static final int MAX_VARIANTS = 8;
    private static final double PITCH_JITTER = 0.035;
    private static final long KEY_INTERVAL_NANOS = 25000000L;
    private static long lastKeyNanos;
    private static final Map<Sound, float[][]> SAMPLES = new EnumMap<>(Sound.class);
    private static final Map<Sound, Integer> LAST_VARIANT = new EnumMap<>(Sound.class);
    private static final Map<Sound, Long> LAST_PLAYED_NANOS = new EnumMap<>(Sound.class);
    private static final LinkedBlockingQueue<Voice> VOICE_QUEUE = new LinkedBlockingQueue<>(14);
    private static volatile boolean effectsOn = true;
    private static volatile double volume = 0.7;
    private static volatile boolean audioAvailable;
    private static long lastTickNanos;

    private Sounds() {
    }

    static void start() {
        loadPreferences();
        Thread thread = new Thread(Sounds::runMixer, "zelesta-audio");
        thread.setDaemon(true);
        thread.start();
    }

    static void play(Sound sound) {
        if (audioAvailable && effectsOn) {
            long nanoTime = System.nanoTime();
            Long l = LAST_PLAYED_NANOS.get(sound);
            if (l == null || nanoTime - l >= REPEAT_INTERVAL_NANOS) {
                LAST_PLAYED_NANOS.put(sound, nanoTime);
                enqueue(sound, 1.0, 0);
            }
        }
    }

    private static void enqueue(Sound sound, double d, int group) {
        float[][] floats = SAMPLES.get(sound);
        if (floats != null && floats.length != 0) {
            ThreadLocalRandom current = ThreadLocalRandom.current();
            int i2 = 0;
            if (floats.length > 1) {
                int i3 = LAST_VARIANT.getOrDefault(sound, -1);
                i2 = current.nextInt(floats.length - (i3 >= 0 ? 1 : 0));
                if (i3 >= 0 && i2 >= i3) {
                    i2++;
                }
            }

            LAST_VARIANT.put(sound, i2);
            VOICE_QUEUE.offer(new Voice(resample(floats[i2], d * (1.0 + current.nextDouble(-0.035, PITCH_JITTER))), group));
        }
    }

    static void key(Key key) {
        if (audioAvailable && effectsOn) {
            long nanoTime = System.nanoTime();
            if (nanoTime - lastKeyNanos >= KEY_INTERVAL_NANOS) {
                lastKeyNanos = nanoTime;
                switch (key) {
                    case CHAR:
                        enqueue(Sound.TYPE, 1.0, 1);
                        break;
                    case SPACE:
                        enqueue(Sound.TYPE, 0.9, 1);
                        break;
                    case ERASE:
                        enqueue(Sound.TYPE, 0.86, 1);
                }
            }
        }
    }

    static void ownSound(Node node) {
        node.getProperties().put("zelesta.sound.own", Boolean.TRUE);
    }

    static void wire(Scene scene) {
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, mouseEvent -> {
            if (mouseEvent.getButton() == MouseButton.PRIMARY) {
                Node node = clickTargetOf(mouseEvent.getPickResult().getIntersectedNode());
                if (node != null && !node.isDisabled() && !node.getProperties().containsKey("zelesta.sound.own")) {
                    if (!(node instanceof CheckBox)) {
                        if (node instanceof ToggleButton toggleButton) {
                            if (!toggleButton.isSelected()) {
                                play(Sound.NAV);
                            }
                        } else if (node instanceof ButtonBase) {
                            play(Sound.TAP);
                        }
                    }
                }
            }
        });
        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, mouseEvent2 -> {
            Node node2 = clickTargetOf(mouseEvent2.getPickResult().getIntersectedNode());
            if (node2 instanceof CheckBox checkBox && !node2.getProperties().containsKey("zelesta.sound.own")) {
                boolean selected = checkBox.isSelected();
                Platform.runLater(() -> {
                    if (checkBox.isSelected() != selected) {
                        play(checkBox.isSelected() ? Sound.TOGGLE_ON : Sound.TOGGLE_OFF);
                    }
                });
            }
        });
        scene.addEventFilter(KeyEvent.KEY_PRESSED, keyEvent -> {
            if (keyEvent.getTarget() instanceof TextInputControl textInputControl && textInputControl.isEditable() && !textInputControl.isDisabled()) {
                if (scene.getWindow() == null || scene.getWindow().isFocused()) {
                    if (keyEvent.getCode() == KeyCode.ENTER && !(textInputControl instanceof TextArea)) {
                        play(Sound.TAP);
                    }
                }
            }
        });
        scene.addEventFilter(
            KeyEvent.KEY_PRESSED,
            keyEvent2 -> {
                if (keyEvent2.getCode() == KeyCode.SPACE) {
                    if (scene.getWindow() == null || scene.getWindow().isFocused()) {
                        if (keyEvent2.getTarget() instanceof CheckBox checkBox2
                            && !checkBox2.isDisabled()
                            && !checkBox2.getProperties().containsKey("zelesta.sound.own")) {
                            boolean isSelected = checkBox2.isSelected();
                            Platform.runLater(() -> {
                                if (checkBox2.isSelected() != isSelected) {
                                    play(checkBox2.isSelected() ? Sound.TOGGLE_ON : Sound.TOGGLE_OFF);
                                }
                            });
                        }
                    }
                }
            }
        );
    }

    private static Node clickTargetOf(Node node) {
        for (Node parent = node; parent != null; parent = parent.getParent()) {
            if (parent instanceof ButtonBase || parent.getProperties().containsKey("zelesta.sound.own")) {
                return parent;
            }

            if (parent instanceof TextInputControl) {
                return null;
            }
        }

        return null;
    }

    static void tick(double d) {
        if (audioAvailable && effectsOn) {
            long nanoTime = System.nanoTime();
            if (nanoTime - lastTickNanos >= TICK_INTERVAL_NANOS) {
                lastTickNanos = nanoTime;
                enqueue(Sound.SLIDE_TICK, 0.9 + 0.2 * Math.clamp(d, 0.0, 1.0), 2);
            }
        }
    }

    private static float[] resample(float[] floats, double d) {
        if (d == 1.0) {
            return floats;
        }

        int i = (int)(floats.length / d);
        float[] floats2 = new float[i];

        for (int j = 0; j < i; j++) {
            double d2 = j * d;
            int i2 = (int)d2;
            double d3 = d2 - i2;
            float f = i2 + 1 < floats.length ? floats[i2 + 1] : 0.0F;
            floats2[j] = (float)(floats[i2] * (1.0 - d3) + f * d3);
        }

        return floats2;
    }

    static boolean effectsOn() {
        return effectsOn;
    }

    static double volume() {
        return volume;
    }

    static void setEffects(boolean effects) {
        effectsOn = effects;
        if (!effects) {
            VOICE_QUEUE.clear();
        }

        savePreferences();
    }

    static void setVolume(double d, boolean flag2) {
        volume = Math.clamp(d, 0.0, 1.0);
        if (flag2) {
            savePreferences();
        }
    }

    private static void runMixer() {
        AudioFormat audioFormat = new AudioFormat(44100.0F, 16, 1, true, false);

        try (SourceDataLine sourceDataLine = AudioSystem.getSourceDataLine(audioFormat)) {
            sourceDataLine.open(audioFormat, LINE_BUFFER_BYTES);
            loadEffects(audioFormat);
            audioAvailable = true;
            mixLoop(sourceDataLine);
        } catch (Exception exception) {
            audioAvailable = false;
            System.err.println("[zelesta-audio] disabled: " + exception);
        }
    }

    private static void mixLoop(SourceDataLine sourceDataLine) {
        List<Voice> voices = new ArrayList<>();
        float[] floats = new float[128];
        byte[] bytes = new byte[256];
        byte[] bytes2 = new byte[256];
        boolean flag2 = false;

        while (!Thread.currentThread().isInterrupted()) {
            if (!effectsOn) {
                VOICE_QUEUE.clear();
                voices.clear();
                if (flag2) {
                    sourceDataLine.flush();
                    sourceDataLine.stop();
                    flag2 = false;
                }
            }

            if (voices.isEmpty() && VOICE_QUEUE.isEmpty()) {
                if (flag2) {
                    sourceDataLine.write(bytes2, 0, bytes2.length);
                    sourceDataLine.drain();
                    sourceDataLine.stop();
                    sourceDataLine.flush();
                    flag2 = false;
                }

                try {
                    Voice take = VOICE_QUEUE.take();
                    if (!effectsOn) {
                        continue;
                    }

                    voices.add(take);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }

            Voice voice;
            while ((voice = VOICE_QUEUE.poll()) != null) {
                if (voice.group != 0) {
                    for (Voice voice2 : voices) {
                        if (voice2.group == voice.group && voice2.fade < 0) {
                            voice2.fade = FADE_SAMPLES;
                        }
                    }
                }

                voices.add(voice);
            }

            if (!effectsOn) {
                voices.clear();
            } else {
                while (voices.size() > 14) {
                    voices.remove(0);
                }

                if (!flag2) {
                    sourceDataLine.start();
                    flag2 = true;
                }

                Arrays.fill(floats, 0.0F);

                for (int i = voices.size() - 1; i >= 0; i--) {
                    Voice voice3 = voices.get(i);
                    int i2 = Math.min(128, voice3.data.length - voice3.cursor);

                    for (int j = 0; j < i2; j++) {
                        float f = 1.0F;
                        if (voice3.fade >= 0) {
                            if (voice3.fade == 0) {
                                i2 = j;
                                break;
                            }

                            f = voice3.fade-- / 96.0F;
                        }

                        floats[j] += voice3.data[voice3.cursor + j] * f;
                    }

                    voice3.cursor += i2;
                    if (voice3.cursor >= voice3.data.length || voice3.fade == 0) {
                        voices.remove(i);
                    }
                }

                double volume2 = volume;

                for (int k = 0; k < 128; k++) {
                    int i3 = (int)(Math.tanh(floats[k] * volume2) * 30000.0);
                    bytes[k * 2] = (byte)i3;
                    bytes[k * 2 + 1] = (byte)(i3 >> 8);
                }

                sourceDataLine.write(bytes, 0, bytes.length);
            }
        }

        if (flag2) {
            sourceDataLine.flush();
            sourceDataLine.stop();
        }
    }

    private static void loadEffects(AudioFormat audioFormat) {
        for (Sound sound : Sound.values()) {
            String text = sound.name().toLowerCase(Locale.ROOT);
            List<float[]> floats = new ArrayList<>();

            for (int i = 1; i <= 8; i++) {
                String text2 = "/zelesta/launcher/sounds/" + text + (i == 1 ? "" : "_" + i) + ".wav";

                try (InputStream resourceAsStream = Sounds.class.getResourceAsStream(text2)) {
                    if (resourceAsStream == null) {
                        if (i == 1) {
                            System.err.println("[zelesta-audio] " + text + ": missing audio resource");
                        }
                        break;
                    }

                    floats.add(readSamples(resourceAsStream, audioFormat));
                } catch (IOException | UnsupportedAudioFileException exception) {
                    System.err.println("[zelesta-audio] " + text2 + ": " + exception);
                }
            }

            if (!floats.isEmpty()) {
                SAMPLES.put(sound, floats.toArray(float[][]::new));
            }
        }
    }

    private static float[] readSamples(InputStream inputStream, AudioFormat audioFormat) throws IOException, UnsupportedAudioFileException {
        try (AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(new BufferedInputStream(inputStream))) {
            if (!audioInputStream.getFormat().matches(audioFormat)) {
                throw new IOException("Unexpected format: " + audioInputStream.getFormat());
            }

            byte[] allBytes = audioInputStream.readAllBytes();
            float[] floats = new float[allBytes.length / 2];

            for (int i = 0; i < floats.length; i++) {
                int i2 = i * 2;
                floats[i] = (short)(allBytes[i2] & 0xFF | allBytes[i2 + 1] << 8) / 32768.0F;
            }

            return floats;
        }
    }

    private static void loadPreferences() {
        if (Files.exists(PREFS_PATH)) {
            Properties properties = new Properties();

            try (BufferedReader bufferedReader = Files.newBufferedReader(PREFS_PATH, StandardCharsets.UTF_8)) {
                properties.load(bufferedReader);
                effectsOn = Boolean.parseBoolean(properties.getProperty("effects", "true"));
                volume = Math.clamp(Double.parseDouble(properties.getProperty("volume", "0.7")), 0.0, 1.0);
            } catch (IOException | NumberFormatException exception) {
                System.err.println("[zelesta-audio] prefs reset: " + exception);
            }
        }
    }

    private static void savePreferences() {
        Properties properties = new Properties();
        properties.setProperty("effects", Boolean.toString(effectsOn));
        properties.setProperty("volume", Double.toString(volume));

        try (BufferedWriter bufferedWriter = Files.newBufferedWriter(PREFS_PATH, StandardCharsets.UTF_8)) {
            properties.store(bufferedWriter, null);
        } catch (IOException exception) {
            System.err.println("[zelesta-audio] prefs not saved: " + exception);
        }
    }

    enum Key {
        CHAR,
        SPACE,
        ERASE;
    }

    enum Sound {
        TAP,
        TYPE,
        TOGGLE_ON,
        TOGGLE_OFF,
        NAV,
        SLIDE_GRAB,
        SLIDE_DROP,
        SLIDE_TICK,
        NOTIFY,
        SUCCESS,
        ERROR,
        LAUNCH;
    }

    private static final class Voice {
        final float[] data;
        final int group;
        int cursor;
        int fade = -1;

        Voice(float[] data, int group) {
            this.data = data;
            this.group = group;
        }
    }
}
