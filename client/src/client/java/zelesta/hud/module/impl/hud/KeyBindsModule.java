package zelesta.hud.module.impl.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.engine.Client;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.impl.display.ClickGui;
import zelesta.topka.features.module.impl.display.HUD;
import zelesta.topka.other.utils.math.KeyName;

@Environment(EnvType.CLIENT)
public final class KeyBindsModule extends HudElement {
    private static final float MIN_WIDTH = 106.0F;
    private final BooleanSetting onlyEnabled = this.add(new BooleanSetting("only_enabled", false));
    private final PieceLayout pieceLayout;
    private List<Entry> cachedEntries = List.of();
    private long lastScanMillis = 0L;
    private final Map<String, Float> toggleProgress = new HashMap<>();
    private long lastFrameNanos = System.nanoTime();

    public KeyBindsModule() {
        super("keybinds", false, Anchor.TOP_LEFT, 8.0F, 80.0F);
        this.pieceLayout = this.pieces()
            .header(PieceLayout.HeaderSide.TOP)
            .icon(PieceLayout.Side.LEFT)
            .swap()
            .merge(PieceLayout.Separator.NONE)
            .mergeRow()
            .mergeHeader()
            .reorderRows()
            .build();
    }

    @Override
    public int icon() {
        return 57988;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private List<Entry> collectEntries(HudContext hudContext) {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastScanMillis < 150L) {
            return this.cachedEntries;
        } else {
            this.lastScanMillis = currentTimeMillis;
            List<Entry> entries = new ArrayList<>();
            if (Client.get() != null && Client.get().moduleManager() != null) {
                for (Module module : Client.get().moduleManager().values()) {
                    if (module.getKey() > 0
                        && !module.isHidden()
                        && (module.isEnabled() || !this.onlyEnabled.isOn())
                        && !(module instanceof HUD)
                        && !(module instanceof ClickGui)
                        && module.getKey() != 346
                        && !"HUD".equalsIgnoreCase(module.getName())
                        && !"HUD Editor".equalsIgnoreCase(module.getName())) {
                        entries.add(new Entry(module.getName(), shortKeyName(module.getKey()), module.isEnabled()));
                    }
                }
            }

            if (entries.isEmpty() && hudContext != null && hudContext.preview) {
                entries.add(new Entry("Attack Aura", "R", true));
                entries.add(new Entry("Auto Totem", "Z", false));
                entries.add(new Entry("Smooth Camera", "MS5", true));
                entries.add(new Entry("Bhop", "SPACE", false));
                entries.add(new Entry("Speed", "G", false));
            }

            this.cachedEntries = entries;
            return entries;
        }
    }

    private static String shortKeyName(int i) {
        String keyName = KeyName.keyName(i);
        if ("NONE".equals(keyName)) {
            return "#" + i;
        } else if (keyName.length() <= 1) {
            return keyName;
        } else if (keyName.matches("MOUSE\\d")) {
            return "MS" + keyName.charAt(5);
        } else {
            boolean flag = keyName.length() > 2
                && (keyName.charAt(0) == 'L' || keyName.charAt(0) == 'R')
                && (keyName.endsWith("SHIFT") || keyName.endsWith("CONTROL") || keyName.endsWith("ALT") || keyName.endsWith("SUPER"));
            return flag ? keyName.substring(0, 2) + keyName.substring(2).toLowerCase() : keyName.charAt(0) + keyName.substring(1).toLowerCase();
        }
    }

    private List<List<ZelestaHud.Cell>> buildRows(List<Entry> entries) {
        long nanoTime = System.nanoTime();
        float f = Math.clamp((float)(nanoTime - this.lastFrameNanos) / 1.0E9F, 0.001F, 0.1F);
        this.lastFrameNanos = nanoTime;
        long currentTimeMillis = System.currentTimeMillis();
        List<List<ZelestaHud.Cell>> helper5s = new ArrayList<>();
        int offColor = ZelestaHud.offColor();
        int i = ArgbUtil.withAlpha(ZelestaHud.A(), 255);
        int chipFill = ZelestaHud.chipFill();

        for (Entry entry : this.sortByRowOrder(entries)) {
            float f2 = this.toggleProgress.getOrDefault(entry.name(), entry.enabled() ? 1.0F : 0.0F);
            float f3 = entry.enabled() ? 1.0F : 0.0F;
            f2 += (f3 - f2) * Math.min(1.0F, f * 14.0F);
            this.toggleProgress.put(entry.name(), f2);
            int color = ArgbUtil.lerp(offColor, i, f2);
            ZelestaHud.Cell helper = new ZelestaHud.Cell();
            helper.fill = chipFill;
            helper.text = entry.name();
            helper.fontSize = 15.0F;
            helper.fit = true;
            helper.color = color;
            helper.snapTextX = true;
            ZelestaHud.Cell helper52 = new ZelestaHud.Cell();
            helper52.fill = chipFill;
            helper52.text = entry.key();
            helper52.fontSize = 15.0F;
            helper52.align = 2;
            helper52.minW = 20.0F;
            helper52.pad = 5.0F;
            helper52.pinRight = true;
            helper52.color = color;
            helper5s.add(List.of(helper, helper52));
        }

        return helper5s;
    }

    private List<Entry> sortByRowOrder(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : entries) {
            texts.add(entry.name());
        }

        List<String> rowOrder = this.pieceLayout.rowOrder(texts);
        List<Entry> entries2 = new ArrayList<>(entries.size());

        for (String text : rowOrder) {
            for (Entry entry2 : entries) {
                if (entry2.name().equals(text)) {
                    entries2.add(entry2);
                    break;
                }
            }
        }

        return entries2;
    }

    private List<String> orderedNames(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : this.sortByRowOrder(entries)) {
            texts.add(entry.name());
        }

        return texts;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return hudContext != null && hudContext.preview || !this.collectEntries(hudContext).isEmpty();
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        List<Entry> entries = this.collectEntries(hudContext);
        return !entries.isEmpty() || hudContext != null && hudContext.preview
            ? ZelestaHud.panel(
                null, hudContext, 0.0F, 0.0F, "Keybinds", 57988, this.buildRows(entries), this.orderedNames(entries), MIN_WIDTH, this.pieceLayout
            )
            : new PieceSize(0.0F, 0.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        List<Entry> entries = this.collectEntries(hudContext);
        if (!entries.isEmpty() || hudContext != null && hudContext.preview) {
            ZelestaHud.panel(
                hudContext.penalizedPathLength,
                hudContext,
                0.0F,
                0.0F,
                "Keybinds",
                57988,
                this.buildRows(entries),
                this.orderedNames(entries),
                MIN_WIDTH,
                this.pieceLayout
            );
        }
    }

    @Environment(EnvType.CLIENT)
    private record Entry(String name, String key, boolean enabled) {
    }
}
