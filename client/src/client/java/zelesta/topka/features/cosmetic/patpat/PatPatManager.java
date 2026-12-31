package zelesta.topka.features.cosmetic.patpat;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

@Environment(EnvType.CLIENT)
public final class PatPatManager {
    public static final PatPatManager INSTANCE = new PatPatManager();
    public static final int FRAME_COUNT = 5;
    public static final float NO_SQUASH = 1.0F;
    private static final float MAX_SQUASH = 0.72F;
    private static final float MIN_HEIGHT = 0.05F;
    private final Int2ObjectOpenHashMap<Pat> int2ObjectOpenHashMap = new Int2ObjectOpenHashMap<>(8);
    private World world;

    private PatPatManager() {
    }

    public boolean isEmpty() {
        return this.int2ObjectOpenHashMap.isEmpty();
    }

    public Iterable<Pat> pats() {
        return this.int2ObjectOpenHashMap.values();
    }

    public void pat(LivingEntity entity) {
        long currentTimeMillis = System.currentTimeMillis();
        Pat helper = this.int2ObjectOpenHashMap.get(entity.getId());
        if (helper != null && helper.entity == entity) {
            helper.startTime = currentTimeMillis;
        } else {
            this.int2ObjectOpenHashMap.put(entity.getId(), new Pat(entity, Math.max(entity.getHeight(), MIN_HEIGHT), currentTimeMillis));
        }
    }

    public void prune(World world, long l, long l2) {
        if (this.world != world) {
            this.world = world;
            this.int2ObjectOpenHashMap.clear();
        } else {
            ObjectIterator<Entry<Pat>> fastIterator = this.int2ObjectOpenHashMap.int2ObjectEntrySet().fastIterator();

            while (fastIterator.hasNext()) {
                Pat helper = (Pat)((Entry)fastIterator.next()).getValue();
                LivingEntity entity = helper.entity;
                if (helper.isExpired(l, l2) || entity.isRemoved() || entity.getEntityWorld() != world) {
                    fastIterator.remove();
                }
            }
        }
    }

    public void clear() {
        this.int2ObjectOpenHashMap.clear();
        this.world = null;
    }

    public boolean isPatted(int i) {
        return this.activePat(i) != null;
    }

    public float squash(int i) {
        Pat helper = this.activePat(i);
        return helper == null ? 1.0F : squashOf(eased(helper.linear(System.currentTimeMillis(), 240L)), 0.425F, helper.height);
    }

    private Pat activePat(int i) {
        if (PatPatFeature.isEnabled() && !this.int2ObjectOpenHashMap.isEmpty()) {
            Pat helper = this.int2ObjectOpenHashMap.get(i);
            return helper != null && !helper.isExpired(System.currentTimeMillis(), 240L) ? helper : null;
        } else {
            return null;
        }
    }

    public static float eased(float f) {
        float f2 = 1.0F - f;
        return 1.0F - f2 * f2;
    }

    public static int frameOf(float f) {
        return MathHelper.clamp((int)(f * 5.0F), 0, 4);
    }

    public static float squashOf(float f, float f2, float f3) {
        float f4 = Math.min(f2 / f3, MAX_SQUASH);
        return 1.0F - f4 + f4 * (1.0F - (float)Math.sin(f * Math.PI));
    }

    @Environment(EnvType.CLIENT)
    public static final class Pat {
        private final LivingEntity entity;
        private final float height;
        private long startTime;

        private Pat(LivingEntity entity, float height, long startTime) {
            this.entity = entity;
            this.height = height;
            this.startTime = startTime;
        }

        public LivingEntity entity() {
            return this.entity;
        }

        public float height() {
            return this.height;
        }

        public float linear(long l, long l2) {
            if (l2 <= 0L) {
                return 1.0F;
            } else {
                float f = (float)(l - this.startTime) / (float)l2;
                return f < 0.0F ? 0.0F : Math.min(f, 1.0F);
            }
        }

        private boolean isExpired(long l, long l2) {
            return l - this.startTime >= l2;
        }
    }
}
