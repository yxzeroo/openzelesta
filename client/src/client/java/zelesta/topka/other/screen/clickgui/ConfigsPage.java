package zelesta.topka.other.screen.clickgui;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Util;
import zelesta.engine.Client;
import zelesta.hud.config.HudConfig;
import zelesta.topka.other.config.ConfigManager;
import zelesta.topka.other.utils.dialog.PopupManager;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class ConfigsPage extends FramePage {
    private static final Pattern CONFIG_NAME = Pattern.compile("[\\p{L}\\p{N} _-]{1,40}");
    private static final ConfigManager.Part[] CONFIG_PARTS = ConfigManager.Part.values();
    private final Field field = new Field(40);
    private final Map<String, Long> modifiedTimes = new HashMap<>();
    private final EnumSet<ConfigManager.Part> enumSet = EnumSet.allOf(ConfigManager.Part.class);
    private List<String> entries = List.of();
    private long nextRefreshMillis;
    private String selected;
    private String loaded;
    private String summaryName;
    private ConfigManager.LoadSummary data;
    private long summarySize = -1L;

    @Override
    String title() {
        return "Configs";
    }

    @Override
    String icon() {
        return "#5";
    }

    private static ConfigManager configManagerInternal() {
        return Client.get().configManager();
    }

    int count() {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis >= this.nextRefreshMillis) {
            this.refreshConfigs();
        }

        return this.entries.size();
    }

    @Override
    void opened() {
        super.opened();
        this.field.set("");
        this.refreshConfigs();
    }

    private void refreshConfigs() {
        this.nextRefreshMillis = System.currentTimeMillis() + 2500L;
        this.entries = configManagerInternal().listConfigs();
        this.modifiedTimes.clear();

        for (String text3 : this.entries) {
            try {
                this.modifiedTimes.put(text3, Files.getLastModifiedTime(configManagerInternal().configFile(text3)).toMillis());
            } catch (IOException exception) {
                System.err.println("[zelesta] Could not read config time " + text3 + ": " + exception);
                this.modifiedTimes.put(text3, 0L);
            }
        }

        if (this.selected == null || !this.entries.contains(this.selected)) {
            this.selected = this.loaded != null && this.entries.contains(this.loaded)
                ? this.loaded
                : (this.entries.isEmpty() ? null : this.entries.getFirst());
        }

        this.summaryName = null;
    }

    private void loadSummary() {
        if (this.selected != null && !this.selected.equals(this.summaryName)) {
            this.summaryName = this.selected;
            this.data = configManagerInternal().summary(this.selected);

            try {
                this.summarySize = Files.size(configManagerInternal().configFile(this.selected));
            } catch (IOException exception) {
                System.err.println("[zelesta] Could not read config size " + this.selected + ": " + exception);
                this.summarySize = -1L;
            }
        }
    }

    @Override
    protected void draw() {
        if (System.currentTimeMillis() >= this.nextRefreshMillis) {
            this.refreshConfigs();
        }

        this.drawHead();
        List<String> texts = new ArrayList<>();
        List<String> texts2 = new ArrayList<>();

        for (String text3 : this.entries) {
            (configManagerInternal().isProtected(text3) ? texts : texts2).add(text3);
        }

        float beginMain = this.beginMain();
        ColumnFlow helper = new ColumnFlow(this.main, beginMain);
        this.group(helper.next(this.groupHeight(Math.max(1, texts.size()))), "#14", "Built-in", texts);
        this.group(helper.next(this.groupHeight(texts2.isEmpty() ? 3 : texts2.size())), "#5", "Your configs", texts2);
        this.endMain(helper.height());
        this.drawSide();
    }

    private void drawHead() {
        float w = 15.0F * this.scale;
        Box box = new Box(this.head.right() - w, this.head.cy() - w / 2.0F, w, w);
        Box box2 = new Box(box.x() - 4.0F * this.scale - w, box.y(), w, w);
        Box box3 = new Box(box2.x() - 4.0F * this.scale - 104.0F * this.scale, box.y(), 104.0F * this.scale, w);
        this.field(box3, this.field, "New config name", "#36", this::createConfig);
        this.iconButton("create", box2, "#35", this::createConfig);
        this.iconButton("folder", box, "#40", () -> Util.getOperatingSystem().open(configManagerInternal().getConfigDir()));
        this.showStatus(
            new Box(this.side.x() + 10.0F * this.scale, this.side.bottom() - 49.0F * this.scale, this.side.w() - 20.0F * this.scale, 12.0F * this.scale)
        );
    }

    private void group(Box box, String text3, String text4, List<String> texts) {
        Box group = this.openGroup(box, text3, text4, Integer.toString(texts.size()));
        if (texts.isEmpty()) {
            this.emptyCard(group, "#35", "No saved configs", "Name one above and save.");
        }

        for (int i = 0; i < texts.size(); i++) {
            String selected = texts.get(i);
            Box box3 = this.groupRow(group, i);
            boolean flag = selected.equals(this.loaded);
            this.rowFill(selected, box3, selected.equals(this.selected));
            Box box4 = new Box(box3.x() + 3.5F * this.scale, box3.cy() - 6.0F * this.scale, 12.0F * this.scale, 12.0F * this.scale);
            FramePalette.card(box4, flag ? -15583194 : 285212671, flag ? 1079692166 : 352321535, this.scale, this.alpha);
            IconGlyphs.draw(
                flag ? "#52" : "#15", box4.cx(), box4.cy(), 7.0F * this.scale, FramePalette.tint(flag ? -10826874 : -1962934273, this.alpha)
            );
            String text6 = flag ? "Active" : this.age(selected);
            float width = Fonts.sf_regular.getWidth(text6, 7.8F * this.scale);
            FramePalette.label(
                Fonts.sf_regular,
                selected,
                box4.right() + 5.5F * this.scale,
                box3.cy(),
                8.6F * this.scale,
                box3.right() - width - box4.right() - 14.0F * this.scale,
                FramePalette.tint(!flag && !selected.equals(this.selected) ? -1107296257 : -1, this.alpha)
            );
            FramePalette.right(
                Fonts.sf_regular,
                text6,
                box3.right() - 5.0F * this.scale,
                box3.cy(),
                7.8F * this.scale,
                FramePalette.tint(flag ? -10826874 : -1962934273, this.alpha)
            );
            this.action(box3, () -> {
                if (!selected.equals(this.selected)) {
                    this.selected = selected;
                    GuiSounds.button();
                }
            });
        }

        this.closeGroup();
    }

    private void drawSide() {
        if (this.selected == null) {
            IconGlyphs.draw("#5", this.side.cx(), this.side.cy() - 9.0F * this.scale, 12.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
            FramePalette.center(
                Fonts.sf_medium,
                "No config selected",
                this.side.cx(),
                this.side.cy() + 7.0F * this.scale,
                8.4F * this.scale,
                FramePalette.tint(-1962934273, this.alpha)
            );
        } else {
            this.loadSummary();
            String selected = this.selected;
            boolean protectedValue = configManagerInternal().isProtected(selected);
            boolean flag = selected.equals(this.loaded);
            Box box = new Box(this.side.right() - 25.0F * this.scale, this.side.y() + 10.0F * this.scale, 15.0F * this.scale, 15.0F * this.scale);
            float x = this.side.x() + 10.0F * this.scale;
            float w = this.side.w() - 20.0F * this.scale;
            FramePalette.label(
                Fonts.sf_bold,
                selected,
                x,
                this.side.y() + 13.0F * this.scale,
                9.0F * this.scale,
                protectedValue ? w : box.x() - x - 4.0F * this.scale,
                FramePalette.tint(-1, this.alpha)
            );
            FramePalette.label(
                Fonts.sf_regular,
                flag ? "Active config" : (protectedValue ? "Built-in config" : "Saved config"),
                x,
                this.side.y() + 24.0F * this.scale,
                7.8F * this.scale,
                w - 18.0F * this.scale,
                FramePalette.tint(flag ? -10826874 : -1962934273, this.alpha)
            );
            if (!protectedValue) {
                this.iconButton(
                    "delete",
                    box,
                    "#34",
                    () -> PopupManager.show("Delete config", "Delete " + selected + " for good?", () -> this.deleteConfig(selected))
                );
            }

            Box box2 = new Box(x, this.side.y() + 38.0F * this.scale, w, 57.0F * this.scale);
            FramePalette.card(box2, 1241513984, 352321535, this.scale, this.alpha);
            Box box3 = new Box(box2.x() + 7.0F * this.scale, box2.y() + 3.0F * this.scale, box2.w() - 14.0F * this.scale, 17.0F * this.scale);
            this.infoRow("Last saved", this.age(selected), box3);
            String text4;
            if (this.data == null) {
                text4 = "-";
            } else {
                                text4 = this.data.enabled() + " of " + this.data.total();
            }

            this.infoRow("Enabled modules", text4, new Box(box3.x(), box3.y() + 17.0F * this.scale, box3.w(), box3.h()));
            this.infoRow(
                "File size",
                this.summarySize < 0L ? "-" : formatSize(this.summarySize),
                new Box(box3.x(), box3.y() + 34.0F * this.scale, box3.w(), box3.h())
            );
            float y = box2.bottom() + 12.0F * this.scale;
            this.sectionLabel("LOAD WITH", x, y, w);
            y += 5.0F * this.scale;

            for (ConfigManager.Part part : CONFIG_PARTS) {
                Box box4 = new Box(x - 4.0F * this.scale, y, w + 8.0F * this.scale, 19.5F * this.scale);
                this.toggleRow(box4, partName(part), this.enumSet.contains(part), () -> {
                    if (!this.enumSet.remove(part)) {
                        this.enumSet.add(part);
                    }
                });
                y += 19.5F * this.scale;
            }

            this.footerLine();
            this.button(
                "load",
                this.footer(0, 2),
                "#52",
                flag ? "Reload" : "Load",
                Type.PRIMARY,
                this.enumSet.isEmpty() ? null : () -> this.load(selected)
            );
            this.button(
                "save",
                this.footer(1, 2),
                "#35",
                "Save changes",
                Type.NORMAL,
                protectedValue
                    ? null
                    : () -> PopupManager.show("Save changes", "Write the current setup into " + selected + "?", () -> this.saveConfig(selected, false))
            );
        }
    }

    private static String partName(ConfigManager.Part part) {
        return switch (part) {
            case MODULES -> "Module options";
            case KEYBINDS -> "Keybinds";
            case HUD -> "HUD layout";
            case THEME -> "Theme";
            case COSMETICS -> "Cosmetics";
        };
    }

    private static String formatSize(long l) {
        return l < 1024L ? l + " B" : String.format(Locale.ROOT, "%.1f KB", l / 1024.0);
    }

    List<String> entries() {
        return this.entries;
    }

    String loaded() {
        return this.loaded;
    }

    String age(String text3) {
        long l = this.modifiedTimes.getOrDefault(text3, 0L);
        if (l <= 0L) {
            return "-";
        } else {
            long l2 = Math.max(0L, (System.currentTimeMillis() - l) / 1000L);
            if (l2 < 60L) {
                return "Just now";
            } else if (l2 < 3600L) {
                return (l2 / 60L) + " min ago";
            } else if (l2 < 86400L) {
                return (l2 / 3600L) + " h ago";
            } else {
                return (l2 / 86400L) + " d ago";
            }
        }
    }

    private void createConfig() {
        String selected = this.field.text.strip();
        if (!CONFIG_NAME.matcher(selected).matches()) {
            this.setStatus("Letters, digits, - or _ only.", true);
        } else {
            this.refreshConfigs();
            if (!configManagerInternal().isProtected(selected) && !this.entries.stream().anyMatch(selected::equalsIgnoreCase)) {
                this.saveConfig(selected, true);
            } else {
                this.setStatus("Name already used.", true);
            }
        }
    }

    private void saveConfig(String selected, boolean flag) {
        if (!configManagerInternal().saveChecked(selected)) {
            this.setStatus("Could not save.", true);
        } else {
            HudConfig.save();
            this.selected = selected;
            this.loaded = selected;
            if (flag) {
                this.field.set("");
            }

            this.refreshConfigs();
            this.setStatus(flag ? "Config saved." : "Changes saved.", false);
        }
    }

    void load(String loaded) {
        if (!configManagerInternal().load(loaded, EnumSet.copyOf(this.enumSet))) {
            this.setStatus("Could not load.", true);
        } else {
            configManagerInternal().autoSave();
            HudConfig.save();
            StandardLayout.get().onConfigLoaded();
            this.loaded = loaded;
            this.summaryName = null;
            this.setStatus("Config loaded.", false);
        }
    }

    private void deleteConfig(String text3) {
        try {
            Files.deleteIfExists(configManagerInternal().configFile(text3));
            if (text3.equals(this.loaded)) {
                this.loaded = null;
            }

            this.selected = null;
            this.refreshConfigs();
            this.setStatus("Config deleted.", false);
        } catch (IOException exception) {
            System.err.println("[zelesta] Could not delete config " + text3 + ": " + exception);
            this.setStatus("Could not delete.", true);
        }
    }
}
