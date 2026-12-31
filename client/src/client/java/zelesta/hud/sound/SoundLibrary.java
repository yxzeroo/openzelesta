package zelesta.hud.sound;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.OggAudioStream;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.Sound.RegistrationType;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundInstance.AttenuationType;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.SoundSystem.PlayResult;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.floatprovider.ConstantFloatProvider;
import net.minecraft.util.math.random.Random;
import org.lwjgl.BufferUtils;
import zelesta.hud.Minee;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public final class SoundLibrary {
    public static final String NONE = "none";
    public static final Path FOLDER = ZelestaPaths.HUD.resolve("sounds");
    private static final Identifier SYNTH_ID = Identifier.of("zelesta", "synth");
    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(44100.0F, 16, 1, true, false);
    private static final Map<EnableSound, ByteBuffer> SYNTH_CACHE = new HashMap<>();
    private static final Map<HitSoundPreset, List<PcmSound>> PACK_CACHE = new HashMap<>();
    private static final Map<HitSoundPreset, Integer> LAST_PLAYED_INDEX = new HashMap<>();
    private static final int INT_8 = 8;
    private static List<String> cachedFiles = List.of();
    private static long lastScanTime;

    private SoundLibrary() {
    }

    public static List<String> friendlyFlags() {
        List<String> texts = new ArrayList<>();
        texts.add(NONE);

        for (HitSoundPreset hitSoundPreset : HitSoundPreset.choosable()) {
            texts.add(hitSoundPreset.id());
        }

        for (EnableSound enableSound : EnableSound.values()) {
            texts.add(enableSound.id());
        }

        for (String log : logs()) {
            texts.add("file:" + log);
        }

        return texts;
    }

    public static List<String> logs() {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - lastScanTime < 2000L) {
            return cachedFiles;
        } else {
            lastScanTime = currentTimeMillis;

            try {
                Files.createDirectories(FOLDER);

                try (Stream<Path> stream = Files.list(FOLDER)) {
                    cachedFiles = stream.<String>map(path -> path.getFileName().toString())
                        .filter(text -> text.toLowerCase(Locale.ROOT).endsWith(".ogg") || text.toLowerCase(Locale.ROOT).endsWith(".wav"))
                        .sorted(Comparator.reverseOrder())
                        .toList();
                }
            } catch (IOException exception) {
                cachedFiles = List.of();
            }

            return cachedFiles;
        }
    }

    public static void prerender(EnableSound... enableSounds) {
        CompletableFuture.runAsync(() -> {
            for (EnableSound enableSound : enableSounds) {
                synchronized (SYNTH_CACHE) {
                    SYNTH_CACHE.computeIfAbsent(enableSound, enableSound2 -> SoundSynth.toPcm(enableSound2.render()));
                }
            }
        }, Util.getMainWorkerExecutor());
    }

    public static void prerender(HitSoundPreset... hitSoundPresets) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getResourceManager() != null) {
            CompletableFuture.runAsync(() -> {
                for (HitSoundPreset hitSoundPreset : hitSoundPresets) {
                    try {
                        cachedPack(client, hitSoundPreset);
                    } catch (IOException exception) {
                        Minee.LOGGER.warn("[zelesta] cannot prerender sound {}: {}", hitSoundPreset.id(), exception.getMessage());
                    }
                }
            }, Util.getMainWorkerExecutor());
        }
    }

    private static PcmSound cachedPack(MinecraftClient client, HitSoundPreset hitSoundPreset) throws IOException {
        List<PcmSound> datas;
        synchronized (PACK_CACHE) {
            datas = PACK_CACHE.get(hitSoundPreset);
        }

        if (datas == null) {
            List<PcmSound> datas2 = new ArrayList<>();

            for (int i = 1; i <= 8; i++) {
                Identifier id = i == 1 ? hitSoundPreset.file() : Identifier.of("zelesta", "sounds/" + hitSoundPreset.id() + "_" + i + ".ogg");
                if (client.getResourceManager().getResource(id).isEmpty()) {
                    break;
                }

                try (OggAudioStream oggAudioStream = new OggAudioStream(new BufferedInputStream(client.getResourceManager().open(id)))) {
                    datas2.add(new PcmSound(oggAudioStream.readAll(), oggAudioStream.getFormat()));
                }
            }

            if (datas2.isEmpty()) {
                throw new IOException("Missing sound " + hitSoundPreset.file());
            }

            synchronized (PACK_CACHE) {
                datas = PACK_CACHE.computeIfAbsent(hitSoundPreset, hitSoundPreset2 -> List.copyOf(datas2));
            }
        }

        if (datas.size() == 1) {
            return datas.get(0);
        } else {
            synchronized (PACK_CACHE) {
                int i2 = LAST_PLAYED_INDEX.getOrDefault(hitSoundPreset, -1);
                int i3 = ThreadLocalRandom.current().nextInt(datas.size() - (i2 >= 0 ? 1 : 0));
                if (i2 >= 0 && i3 >= i2) {
                    i3++;
                }

                LAST_PLAYED_INDEX.put(hitSoundPreset, i3);
                return datas.get(i3);
            }
        }
    }

    public static void play(String text, float f, float f2) {
        if (text != null && !text.equals(NONE) && !(f <= 0.001F)) {
            MinecraftClient client = MinecraftClient.getInstance();
            OpenFunction openFunction;
            if (text.startsWith("file:")) {
                Path path = FOLDER.resolve(text.substring(5)).normalize();
                if (!path.startsWith(FOLDER) || !Files.isRegularFile(path)) {
                    return;
                }

                openFunction = () -> openStream(path);
            } else {
                HitSoundPreset hitSoundPreset = HitSoundPreset.get(text);
                if (hitSoundPreset != null) {
                    if (hitSoundPreset.name().startsWith("UI_")) {
                        openFunction = () -> {
                            PcmSound data = cachedPack(client, hitSoundPreset);
                            return new PcmStream(data.data().duplicate(), data.format());
                        };
                    } else {
                        openFunction = () -> new OggAudioStream(new BufferedInputStream(client.getResourceManager().open(hitSoundPreset.file())));
                    }
                } else {
                    EnableSound enableSound = EnableSound.get(text);
                    if (enableSound == null) {
                        return;
                    }

                    ByteBuffer byteBuffer;
                    synchronized (SYNTH_CACHE) {
                        byteBuffer = SYNTH_CACHE.computeIfAbsent(enableSound, enableSound2 -> SoundSynth.toPcm(enableSound2.render()));
                    }

                    openFunction = () -> new PcmStream(byteBuffer.duplicate(), AUDIO_FORMAT);
                }
            }

            client.getSoundManager()
                .play(new CustomAbstractSoundInstance(openFunction, Math.min(f, 2.0F), Math.clamp(f2, 0.5F, 2.0F)));
        }
    }

    public static SoundInstance playResource(Identifier id, float f) {
        if (f <= 0.001F) {
            return null;
        } else {
            MinecraftClient client = MinecraftClient.getInstance();
            CustomAbstractSoundInstance sound = new CustomAbstractSoundInstance(
                () -> new OggAudioStream(new BufferedInputStream(client.getResourceManager().open(id))), Math.min(f, 2.0F), 1.0F
            );
            return client.getSoundManager().play(sound) != PlayResult.NOT_STARTED ? sound : null;
        }
    }

    private static AudioStream openStream(Path path) throws IOException {
        String text = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return (text.endsWith(".ogg")
            ? new OggAudioStream(new BufferedInputStream(Files.newInputStream(path)))
            : openWav(path));
    }

    private static AudioStream openWav(Path path) throws IOException {
        ByteBuffer byteBuffer = ByteBuffer.wrap(Files.readAllBytes(path)).order(ByteOrder.LITTLE_ENDIAN);
        if (byteBuffer.remaining() >= 12 && byteBuffer.getInt(0) == 1179011410 && byteBuffer.getInt(8) == 1163280727) {
            int i = 12;
            short s = 1;
            int i2 = 44100;
            short s2 = 16;
            ByteBuffer byteBuffer2 = null;

            while (i + 8 <= byteBuffer.limit()) {
                int intValue = byteBuffer.getInt(i);
                int intValue2 = byteBuffer.getInt(i + 4);
                int i3 = i + 8;
                if (intValue == 544501094) {
                    if (byteBuffer.getShort(i3) != 1) {
                        throw new IOException("compressed WAV is not supported");
                    }

                    s = byteBuffer.getShort(i3 + 2);
                    i2 = byteBuffer.getInt(i3 + 4);
                    s2 = byteBuffer.getShort(i3 + 14);
                } else if (intValue == 1635017060) {
                    int i4 = Math.min(intValue2, byteBuffer.limit() - i3);
                    byteBuffer2 = BufferUtils.createByteBuffer(i4);
                    byteBuffer2.put(byteBuffer.array(), i3, i4).flip();
                }

                i = i3 + intValue2 + (intValue2 & 1);
            }

            if (byteBuffer2 != null && (s2 == 8 || s2 == 16) && s >= 1 && s <= 2) {
                return new PcmStream(byteBuffer2, new AudioFormat(i2, s2, s, s2 == 16, false));
            } else {
                throw new IOException("unsupported WAV format");
            }
        } else {
            throw new IOException("not a WAV file");
        }
    }

    @Environment(EnvType.CLIENT)
    private static final class CustomAbstractSoundInstance extends AbstractSoundInstance implements FabricSoundInstance {
        private static final WeightedSoundSet SOUND_SET = new WeightedSoundSet(SoundLibrary.SYNTH_ID, null);
        private final OpenFunction openFunction;

        CustomAbstractSoundInstance(OpenFunction openFunction, float volume, float pitch) {
            super(SoundLibrary.SYNTH_ID, SoundCategory.MASTER, Random.create());
            this.openFunction = openFunction;
            this.volume = volume;
            this.pitch = pitch;
            this.relative = true;
            this.attenuationType = AttenuationType.NONE;
        }

        @Override
        public WeightedSoundSet getSoundSet(SoundManager soundManager) {
            this.sound = new Sound(
                SoundLibrary.SYNTH_ID,
                ConstantFloatProvider.create(1.0F),
                ConstantFloatProvider.create(1.0F),
                1,
                RegistrationType.FILE,
                true,
                false,
                16
            );
            return SOUND_SET;
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundLoader soundLoader, Identifier identifier, boolean flag) {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return this.openFunction.open();
                } catch (IOException exception) {
                    Minee.LOGGER.warn("[zelesta] cannot play sound: {}", exception.getMessage());
                    return new PcmStream(BufferUtils.createByteBuffer(0), SoundLibrary.AUDIO_FORMAT);
                }
            }, Util.getMainWorkerExecutor());
        }
    }

    @Environment(EnvType.CLIENT)
    private record PcmSound(ByteBuffer data, AudioFormat format) {
    }

    @Environment(EnvType.CLIENT)
    private static final class PcmStream implements AudioStream {
        private final ByteBuffer pcm;
        private final AudioFormat format;

        PcmStream(ByteBuffer byteBuffer, AudioFormat format) {
            this.pcm = byteBuffer;
            this.format = format;
        }

        @Override
        public AudioFormat getFormat() {
            return this.format;
        }

        @Override
        public ByteBuffer read(int size) {
            if (!this.pcm.hasRemaining()) {
                return null;
            } else {
                int frameSize = this.format.getFrameSize();
                int i = Math.min(this.pcm.remaining(), Math.max(frameSize, size - size % frameSize));
                ByteBuffer byteBuffer = BufferUtils.createByteBuffer(i);
                ByteBuffer slice = this.pcm.slice();
                slice.limit(i);
                byteBuffer.put(slice).flip();
                this.pcm.position(this.pcm.position() + i);
                return byteBuffer;
            }
        }

        @Override
        public void close() {
        }
    }

    @FunctionalInterface
    @Environment(EnvType.CLIENT)
    private interface OpenFunction {
        AudioStream open() throws IOException;
    }
}
