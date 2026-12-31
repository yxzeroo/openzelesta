package zelesta.topka.features.module.impl.combat.aura.neuro;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.link.LauncherLink;
import zelesta.hud.module.impl.hud.NotificationsHudModule;
import zelesta.hud.module.impl.hud.NotificationsHudModule.Progress;
import zelesta.hud.notify.Notifications;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroBrain.Meta;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroBrain.Style;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroNetwork.Shape;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroTrainer.Mode;
import zelesta.topka.other.config.ConfigManager;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public final class NeuroStore implements IMinecraft {
    public static final int TICKS_PER_MINUTE = 1200;
    private static final Path DIRECTORY = ZelestaPaths.NEURO;
    private static final Path RECORDS_DIRECTORY = DIRECTORY.resolve("records");
    private static final Path BRAIN_FILE = DIRECTORY.resolve("brain.bin");
    private static final String RECORD_EXTENSION = ".nrec";
    private static final int RECORD_MAGIC = 1314014531;
    private static final int LEGACY_RECORD_VERSION = 2;
    private static final int RECORD_VERSION = 3;
    private static final int BRAIN_MAGIC = 1312969294;
    private static final String NEURO_TRAINING = "Neuro training";
    private static final long PROGRESS_INTERVAL_MILLIS = 120L;
    private static volatile NeuroBrain neuroBrain;
    private static volatile boolean brainLoaded;
    private static volatile boolean training;
    private static volatile int cachedFrameCount = -1;
    private static volatile boolean cancelRequested;
    private static long lastProgressMillis;

    private NeuroStore() {
    }

    public static Path saveRecord(List<NeuroFrame> neuroFrames) throws IOException {
        Files.createDirectories(RECORDS_DIRECTORY);
        Path path = RECORDS_DIRECTORY.resolve("record-" + System.currentTimeMillis() + RECORD_EXTENSION);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeInt(RECORD_MAGIC);
            output.writeInt(3);
            output.writeFloat(NeuroCapture.sensitivity());
            output.writeInt(neuroFrames.size());

            for (NeuroFrame frame : neuroFrames) {
                frame.write(output);
            }
        }

        writeEncrypted(path, bytes.toByteArray());
        if (cachedFrameCount >= 0) {
            cachedFrameCount += neuroFrames.size();
        }

        return path;
    }

    private static DataInputStream openEncrypted(Path path, int i) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        if (bytes.length >= 4 && ByteBuffer.wrap(bytes).getInt() == i) {
            return new DataInputStream(new ByteArrayInputStream(bytes));
        }

        try {
            return new DataInputStream(new ByteArrayInputStream(ConfigManager.decrypt(bytes)));
        } catch (GeneralSecurityException exception) {
            throw new IOException(path.getFileName() + " is damaged", exception);
        }
    }

    private static void writeEncrypted(Path path, byte[] bytes) throws IOException {
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        Files.write(temporary, bytes);
        Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    @SuppressWarnings("unused")
    private static void writeEncryptedVendor(Path path, byte[] bytes) throws IOException {
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");

        try {
            Files.write(temporary, ConfigManager.encrypt(bytes));
        } catch (GeneralSecurityException exception) {
            throw new IOException(path.getFileName() + " could not be written", exception);
        }

        Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static List<Path> listRecordFiles() throws IOException {
        if (!Files.isDirectory(RECORDS_DIRECTORY)) {
            return List.of();
        }

        try (Stream<Path> files = Files.list(RECORDS_DIRECTORY)) {
            return files.filter(path -> path.toString().endsWith(RECORD_EXTENSION)).sorted().toList();
        }
    }

    private static int readRecordVersion(DataInputStream dataInputStream, Path path) throws IOException {
        if (dataInputStream.readInt() == RECORD_MAGIC) {
            int version = dataInputStream.readInt();
            if (version == 2 || version == 3) {
                return version;
            }
        }

        throw new IOException(path.getFileName() + " is not a supported neuro record");
    }

    public static int recordedFrames() {
        if (cachedFrameCount < 0) {
            try {
                cachedFrameCount = datasetInfo().frames();
            } catch (IOException exception) {
                cachedFrameCount = 0;
                ChatUtil.addChatMessage("§cNeuro records could not be read: " + exception.getMessage());
            }
        }

        return cachedFrameCount;
    }

    public static DatasetInfo datasetInfo() throws IOException {
        int records = 0;
        int frames = 0;

        for (Path recordFile : listRecordFiles()) {
            try (DataInputStream input = openEncrypted(recordFile, RECORD_MAGIC)) {
                readRecordVersion(input, recordFile);
                input.readFloat();
                frames += input.readInt();
                records++;
            }
        }

        return new DatasetInfo(records, frames);
    }

    private static List<NeuroRecord> loadRecords() throws IOException {
        List<NeuroRecord> records = new ArrayList<>();

        for (Path recordFile : listRecordFiles()) {
            try (DataInputStream input = openEncrypted(recordFile, RECORD_MAGIC)) {
                boolean flag3 = readRecordVersion(input, recordFile) >= 3;
                float sensitivity = input.readFloat();
                int size = input.readInt();
                if (size < 0 || size > input.available()) {
                    throw new IOException(recordFile.getFileName() + " is damaged");
                }

                List<NeuroFrame> frames = new ArrayList<>(size);

                for (int i = 0; i < size; i++) {
                    frames.add(NeuroFrame.read(input, flag3));
                }

                records.add(new NeuroRecord(recordFile.getFileName().toString(), sensitivity, frames));
            }
        }

        return records;
    }

    public static NeuroBrain brain() {
        if (!brainLoaded) {
            brainLoaded = true;
            if (NeuroNative.LOADED && NeuroNative.isBrainAttached()) {
                neuroBrain = NeuroNative.getEmbeddedBrain();
            } else {
                neuroBrain = loadSavedBrain();
                if (NeuroNative.LOADED) {
                    attachNativeBrain(neuroBrain);
                }
            }
        }

        return neuroBrain;
    }

    private static void attachNativeBrain(NeuroBrain neuroBrain) {
        if (neuroBrain != null) {
            Shape shape = neuroBrain.shape();
            NeuroNative.attachBrain(
                new int[]{shape.features(), shape.embed(), shape.hidden(), shape.heads(), shape.window()}, neuroBrain.parameters()
            );
        }
    }

    private static NeuroBrain loadSavedBrain() {
        if (!Files.isRegularFile(BRAIN_FILE)) {
            return null;
        }

        try {
            NeuroBrain brain = readBrain(BRAIN_FILE);
            if (brain == null) {
                ChatUtil.addChatMessage("§cNeuro: saved brain is from an older version and was ignored, run §f.neuro train§c to build a new one");
            }

            return brain;
        } catch (IOException exception) {
            ChatUtil.addChatMessage("§cNeuro brain could not be read: " + exception.getMessage());
            return null;
        }
    }

    private static NeuroBrain readBrain(Path path) throws IOException {
        try (DataInputStream input = openEncrypted(path, BRAIN_MAGIC)) {
            if (input.readInt() != BRAIN_MAGIC || input.readInt() != 6) {
                return null;
            }

            Shape shape = new Shape(input.readInt(), input.readInt(), input.readInt(), input.readInt(), input.readInt());
            if (!Arrays.stream(Mode.values()).anyMatch(mode -> mode.shape().equals(shape))) {
                throw new IOException(path.getFileName() + " is damaged");
            }

            NeuroScaler scaler = new NeuroScaler(readFloatArray(input, shape.features()), readFloatArray(input, shape.features()));
            int[][] dimensions = shape.dimensions();
            int size = input.readInt();
            if (size != dimensions.length) {
                return null;
            }

            float[][] parameters = new float[size][];

            for (int i = 0; i < parameters.length; i++) {
                parameters[i] = readFloatArray(input, dimensions[i][0] * dimensions[i][1]);
            }

            Style style = new Style(
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readInt()
            );
            Meta meta = new Meta(
                input.readInt(),
                input.readLong(),
                input.readLong(),
                input.readInt(),
                input.readInt(),
                input.readLong(),
                input.readLong(),
                input.readInt(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat(),
                input.readFloat()
            );
            return new NeuroBrain(6, shape, scaler, parameters, style, meta);
        }
    }

    private static void writeBrain(NeuroBrain neuroBrain) throws IOException {
        Files.createDirectories(DIRECTORY);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeInt(BRAIN_MAGIC);
            output.writeInt(neuroBrain.version());
            Shape shape = neuroBrain.shape();
            output.writeInt(shape.features());
            output.writeInt(shape.embed());
            output.writeInt(shape.hidden());
            output.writeInt(shape.heads());
            output.writeInt(shape.window());
            writeFloatArray(output, neuroBrain.scaler().mean());
            writeFloatArray(output, neuroBrain.scaler().std());
            output.writeInt(neuroBrain.parameters().length);

            for (float[] parameter : neuroBrain.parameters()) {
                writeFloatArray(output, parameter);
            }

            Style style = neuroBrain.style();
            output.writeFloat(style.yawPeak());
            output.writeFloat(style.pitchPeak());
            output.writeFloat(style.yawAccel());
            output.writeFloat(style.pitchAccel());
            output.writeFloat(style.yawGain());
            output.writeFloat(style.pitchGain());
            output.writeFloat(style.noiseCorrelation());
            output.writeInt(style.maxAttackDelay());
            Meta meta = neuroBrain.meta();
            output.writeInt(meta.generation());
            output.writeLong(meta.epochs());
            output.writeLong(meta.steps());
            output.writeInt(meta.frames());
            output.writeInt(meta.records());
            output.writeLong(meta.trainedAt());
            output.writeLong(meta.trainMillis());
            output.writeInt(meta.parameterCount());
            output.writeFloat(meta.fit());
            output.writeFloat(meta.error());
            output.writeFloat(meta.aimError());
            output.writeFloat(meta.timingAccuracy());
            output.writeFloat(meta.onTarget());
            output.writeFloat(meta.humanOnTarget());
        }

        writeEncrypted(BRAIN_FILE, bytes.toByteArray());
    }

    private static float[] readFloatArray(DataInputStream dataInputStream, int i) throws IOException {
        int length = dataInputStream.readInt();
        if (length != i || length > dataInputStream.available() / 4) {
            throw new IOException("neuro data is damaged");
        }

        float[] values = new float[length];

        for (int index = 0; index < values.length; index++) {
            values[index] = dataInputStream.readFloat();
        }

        return values;
    }

    private static void writeFloatArray(DataOutputStream dataOutputStream, float[] floats) throws IOException {
        dataOutputStream.writeInt(floats.length);

        for (float value : floats) {
            dataOutputStream.writeFloat(value);
        }
    }

    public static boolean isTraining() {
        return training;
    }

    public static void cancelTraining() {
        cancelRequested = true;
    }

    public static void trainAsync(NeuroTrainer.Request data) {
        training = true;
        cancelRequested = false;
        publishProgress("starting", "loading records", "", 0.0F);
        Thread thread = new Thread(null, () -> runTraining(data), "zelesta-neuro-train", 16777216L);
        thread.setDaemon(true);
        thread.setPriority(1);
        thread.start();
    }

    private static void runTraining(NeuroTrainer.Request data) {
        try {
            List<NeuroRecord> records = loadRecords();
            if (records.isEmpty()) {
                notifyDone(false, "§cNeuro: no records yet. Use §f.neuro record§c, fight, §f.neuro stop");
                return;
            }

            NeuroBrain brain = NeuroTrainer.train(records, brain(), data, NeuroStore::publishProgress, () -> cancelRequested);
            publishProgress("saving", "writing brain", "", 1.0F);
            writeBrain(brain);
            neuroBrain = brain;
            brainLoaded = true;
            if (NeuroNative.LOADED) {
                attachNativeBrain(brain);
            }
            Meta meta = brain.meta();
            notifyDone(
                true,
                String.format(
                    Locale.ROOT,
                    "§aNeuro trained§7: gen %d, %d records, %.1f min, fit %.0f%%, step error %.2f°, hit timing %.0f%%, on target %.0f%% (you %.0f%%), %s",
                    meta.generation(),
                    meta.records(),
                    meta.frames() / 1200.0F,
                    meta.fit() * 100.0F,
                    meta.error(),
                    meta.timingAccuracy() * 100.0F,
                    meta.onTarget() * 100.0F,
                    meta.humanOnTarget() * 100.0F,
                    NeuroTrainer.formatDuration(meta.trainMillis())
                )
            );
        } catch (IOException exception) {
            notifyDone(false, "§cNeuro training failed: " + exception.getMessage());
        } catch (IllegalArgumentException exception) {
            notifyDone(false, "§cNeuro: " + exception.getMessage());
        } catch (CancellationException exception) {
            notifyDone(false, "§eNeuro: training cancelled, the saved brain is unchanged");
        } catch (RuntimeException exception) {
            exception.printStackTrace();
            notifyDone(false, "§cNeuro training crashed: " + exception);
        } finally {
            training = false;
            NotificationsHudModule.setProgress(null);
        }
    }

    private static void publishProgress(String text, String detail, String text3, float fraction) {
        long now = System.currentTimeMillis();
        if (!(fraction < 1.0F) || now - lastProgressMillis >= PROGRESS_INTERVAL_MILLIS) {
            lastProgressMillis = now;
            NotificationsHudModule.setProgress(new Progress("Neuro training | " + text, detail, fraction, text3.isEmpty() ? null : text3));
        }
    }

    private static void notifyDone(boolean flag3, String text) {
        mc.execute(() -> {
            ChatUtil.addChatMessage(text);
            Notifications.show(flag3 ? Notifications.Kind.SUCCESS : Notifications.Kind.ERROR, text.replaceAll("§.", ""), null);
        });
    }

    @Environment(EnvType.CLIENT)
    public record DatasetInfo(int records, int frames) {
    }
}
