package zelesta.hud.module.impl.hud;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;

@Environment(EnvType.CLIENT)
public final class PotionsModule extends HudElement {
    private static final float MIN_WIDTH = 90.0F;
    private final PieceLayout pieceLayout;
    private final Map<RegistryEntry<StatusEffect>, Integer> maxDurations = new HashMap<>();
    private static final Map<String, String> SHORT_NAMES = Map.ofEntries(
        Map.entry("regeneration", "Regen"),
        Map.entry("fire_resistance", "Fire Res"),
        Map.entry("absorption", "Absorb"),
        Map.entry("resistance", "Resist"),
        Map.entry("invisibility", "Invis"),
        Map.entry("water_breathing", "Water Breath"),
        Map.entry("night_vision", "Night Vis"),
        Map.entry("health_boost", "HP Boost"),
        Map.entry("instant_health", "Heal"),
        Map.entry("instant_damage", "Harm"),
        Map.entry("mining_fatigue", "Fatigue"),
        Map.entry("slow_falling", "Slow Fall"),
        Map.entry("dolphins_grace", "Dolphin"),
        Map.entry("conduit_power", "Conduit"),
        Map.entry("hero_of_the_village", "Hero"),
        Map.entry("wind_charged", "Wind"),
        Map.entry("saturation", "Satur")
    );
    private List<Entry> cachedEntries = List.of();
    private long lastScanMillis = 0L;
    private final Map<String, Float> displayedProgress = new HashMap<>();
    private long lastFrameNanos = System.nanoTime();

    public PotionsModule() {
        super("potions", false, Anchor.TOP_RIGHT, -8.0F, 114.0F);
        this.pieceLayout = this.pieces()
            .header(PieceLayout.HeaderSide.TOP)
            .icon(PieceLayout.Side.LEFT)
            .swap()
            .merge(PieceLayout.Separator.NONE)
            .mergeRow()
            .mergeHeader()
            .readout(PieceLayout.Readout.RING)
            .reorderRows()
            .build();
    }

    @Override
    public int icon() {
        return 57557;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private static String formatDuration(int i) {
        int i2 = Math.max(0, i);
        return String.format(Locale.ROOT, "%d:%02d", i2 / 60, i2 % 60);
    }

    private static Entry potionEntry(RegistryEntry<StatusEffect> effect, int i, float progress, int seconds) {
        String text = effect.getKey().map(registryKey -> registryKey.getValue().getPath()).orElse("");
        String string = effect.value().getName().getString();
        String text2 = i > 0 ? " " + (i + 1) : "";
        String rowId = SHORT_NAMES.getOrDefault(text, ZelestaHud.clip(string, 10)) + text2;
        return new Entry(ZelestaHud.clipRowName(string) + text2, rowId, effect, progress, seconds);
    }

    private Entry toEntry(StatusEffectInstance statusEffectInstance) {
        RegistryEntry<StatusEffect> effectType = statusEffectInstance.getEffectType();
        int duration = statusEffectInstance.getDuration();
        int i = this.maxDurations.getOrDefault(effectType, 0);
        if (duration > i) {
            i = duration;
            this.maxDurations.put(effectType, duration);
        }

        float progress = i > 0 ? Math.clamp((float)duration / i, 0.0F, 1.0F) : 0.0F;
        return potionEntry(effectType, statusEffectInstance.getAmplifier(), progress, duration / 20);
    }

    private List<Entry> getPotions(HudContext hudContext) {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastScanMillis < 100L) {
            return this.cachedEntries;
        } else {
            this.lastScanMillis = currentTimeMillis;
            MinecraftClient client = MinecraftClient.getInstance();
            List<Entry> entries = new ArrayList<>();
            if (client.player != null) {
                Collection<StatusEffectInstance> statusEffects = client.player.getStatusEffects();
                this.maxDurations.keySet().removeIf(registryEntry -> client.player.getStatusEffect(registryEntry) == null);

                for (StatusEffectInstance statusEffectInstance : statusEffects) {
                    entries.add(this.toEntry(statusEffectInstance));
                }
            }

            if (entries.isEmpty() && hudContext != null && hudContext.preview) {
                entries.add(potionEntry(StatusEffects.SPEED, 1, 0.75F, 143));
                entries.add(potionEntry(StatusEffects.STRENGTH, 0, 0.45F, 62));
            }

            this.cachedEntries = entries;
            return entries;
        }
    }

    private List<List<ZelestaHud.Cell>> buildRows(List<Entry> entries) {
        long nanoTime = System.nanoTime();
        float f = Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.001F, 0.1F);
        this.lastFrameNanos = nanoTime;
        long currentTimeMillis = System.currentTimeMillis();
        List<List<ZelestaHud.Cell>> helper5s = new ArrayList<>();
        int chipFill = ZelestaHud.chipFill();

        for (Entry entry : this.sortByRowOrder(entries)) {
            float progress = entry.progress();
            float progress2 = this.displayedProgress.getOrDefault(entry.rowId(), progress);
            progress2 += (progress - progress2) * Math.min(1.0F, f * 10.0F);
            this.displayedProgress.put(entry.rowId(), progress2);
            ZelestaHud.Cell helper = new ZelestaHud.Cell();
            helper.fill = chipFill;
            helper.text = entry.name();
            helper.fontSize = 15.0F;
            helper.fit = true;
            if (this.pieceLayout.joinedLeft(1, 3)) {
                helper.padL = 1.0F;
            }

            if (this.pieceLayout.joinedRight(1, 3)) {
                helper.padR = 1.0F;
            }

            ZelestaHud.Cell helper52 = new ZelestaHud.Cell();
            helper52.fill = chipFill;
            helper52.align = 2;
            helper52.pinRight = true;
            switch (this.pieceLayout.readout(PieceLayout.Readout.RING)) {
                case TIMER:
                    helper52.text = formatDuration(entry.seconds());
                    helper52.fontSize = 13.0F;
                    helper52.pad = 5.0F;
                    helper52.color = ZelestaHud.A();
                    helper52.minW = 20.0F;
                    break;
                case BAR:
                    helper52.width = 40.0F;
                    helper52.pad = 4.0F;
                    helper52.progress = progress2;
                    helper52.progressColor = ZelestaHud.A();
                    break;
                default:
                    helper52.width = 20.0F;
                    helper52.pad = 0.0F;
                    helper52.icon = ZelestaHud.Icon.ring(progress2, ZelestaHud.A());
                    helper52.iconWidth = 12.0F;
            }

            helper5s.add(List.of(ZelestaHud.iconCell(ZelestaHud.Icon.effect(entry.effect())), helper, helper52));
        }

        return helper5s;
    }

    private List<Entry> sortByRowOrder(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : entries) {
            texts.add(entry.rowId());
        }

        List<Entry> entries2 = new ArrayList<>(entries.size());

        for (String text : this.pieceLayout.rowOrder(texts)) {
            for (Entry entry2 : entries) {
                if (entry2.rowId().equals(text)) {
                    entries2.add(entry2);
                    break;
                }
            }
        }

        return entries2;
    }

    private List<String> orderedRowIds(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : this.sortByRowOrder(entries)) {
            texts.add(entry.rowId());
        }

        return texts;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return hudContext != null && hudContext.preview || !this.getPotions(hudContext).isEmpty();
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        List<Entry> potions = this.getPotions(hudContext);
        return !potions.isEmpty() || hudContext != null && hudContext.preview
            ? ZelestaHud.panel(
                null, hudContext, 0.0F, 0.0F, "Potions", 57557, this.buildRows(potions), this.orderedRowIds(potions), 90.0F, this.pieceLayout
            )
            : new PieceSize(0.0F, 0.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        List<Entry> potions = this.getPotions(hudContext);
        if (!potions.isEmpty() || hudContext != null && hudContext.preview) {
            ZelestaHud.panel(
                hudContext.penalizedPathLength,
                hudContext,
                0.0F,
                0.0F,
                "Potions",
                57557,
                this.buildRows(potions),
                this.orderedRowIds(potions),
                90.0F,
                this.pieceLayout
            );
        }
    }

    public boolean hidesVanilla() {
        return this.isEnabled();
    }

    @Environment(EnvType.CLIENT)
    private record Entry(String name, String rowId, RegistryEntry<StatusEffect> effect, float progress, int seconds) {
    }
}
