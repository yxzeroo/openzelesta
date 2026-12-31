package zelesta.topka.features.cosmetic;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public final class CosmeticSounds {
    private CosmeticSounds() {
    }

    public static SoundInstance play(String text, float volume, float pitch) {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player == null ? null : play(text, volume, pitch, client.player.getX(), client.player.getY(), client.player.getZ());
    }

    public static SoundInstance play(String text, float volume, float pitch, double x, double y, double z) {
        MinecraftClient client = MinecraftClient.getInstance();
        Identifier id = CosmeticResources.id(text);
        if (client.player != null && client.getSoundManager().get(id) != null) {
            PositionedSoundInstance sound = new PositionedSoundInstance(
                SoundEvent.of(id), SoundCategory.PLAYERS, volume, pitch, client.player.getRandom(), x, y, z
            );
            client.getSoundManager().play(sound);
            return sound;
        } else {
            return null;
        }
    }

    public static void stop(SoundInstance sound) {
        if (sound != null) {
            MinecraftClient.getInstance().getSoundManager().stop(sound);
        }
    }

    public static boolean isPlaying(SoundInstance sound) {
        return MinecraftClient.getInstance().getSoundManager().isPlaying(sound);
    }
}
