package zelesta.topka.other.utils.notification;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import zelesta.topka.other.utils.animation.Animation;

@Environment(EnvType.CLIENT)
public class NotificationManager {
    private static final List<Entry> entries = new ArrayList<>();

    public static void send(String text) {
        push(text, Type.INFO, null, null, null, 3000L);
    }

    public static void send(String text, Type type) {
        push(text, type, null, null, null, 3000L);
    }

    public static void send(String text, Type type, long l) {
        push(text, type, null, null, null, l);
    }

    public static void send(String text, Type type, String text2) {
        push(text, type, text2, null, null, 3000L);
    }

    public static void send(String text, Type type, String text2, long l) {
        push(text, type, text2, null, null, l);
    }

    public static void send(String text, Type type, Identifier identifier) {
        push(text, type, null, identifier, null, 3000L);
    }

    public static void send(String text, Type type, Identifier identifier, long l) {
        push(text, type, null, identifier, null, l);
    }

    public static void send(String text, Type type, ItemStack stack) {
        push(text, type, null, null, stack, 3000L);
    }

    public static void send(String text, Type type, ItemStack stack, long l) {
        push(text, type, null, null, stack, l);
    }

    private static void push(String text, Type type, String iconGlyph, Identifier identifier, ItemStack stack, long durationMillis) {
        synchronized (entries) {
            entries.add(new Entry(text, type, iconGlyph, identifier, stack, durationMillis));
        }
    }

    public static List<Entry> entries() {
        return entries;
    }

    @Environment(EnvType.CLIENT)
    public static class Entry {
        public final String text;
        public final Type type;
        public final Animation anim = new Animation();
        public boolean removing = false;
        private final long createdMillis = System.currentTimeMillis();
        private final long durationMillis;
        public final String iconGlyph;
        public final Identifier effectTexture;
        public final ItemStack itemStack;

        Entry(String text2, Type type, String iconGlyph, Identifier effectTexture, ItemStack itemStack, long durationMillis) {
            this.text = text2;
            this.type = type;
            this.iconGlyph = iconGlyph;
            this.effectTexture = effectTexture;
            this.itemStack = itemStack;
            this.durationMillis = durationMillis;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() - this.createdMillis >= this.durationMillis;
        }

        public float getTimeFraction() {
            if (this.durationMillis <= 0L) {
                return 0.0F;
            } else {
                float f = 1.0F - (float)(System.currentTimeMillis() - this.createdMillis) / (float)this.durationMillis;
                return Math.max(0.0F, Math.min(1.0F, f));
            }
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        MODULE,
        CONFIG,
        EFFECT,
        INFO,
        WARNING;
    }
}
