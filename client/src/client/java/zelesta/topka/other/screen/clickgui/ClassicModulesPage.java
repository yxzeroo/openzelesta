package zelesta.topka.other.screen.clickgui;

import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.CharInput;
import zelesta.engine.Client;
import zelesta.hud.animation.Spring;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.impl.render.EntityEsp;
import zelesta.topka.other.config.ConfigManager;
import zelesta.topka.other.screen.clickgui.component.BindComponent;
import zelesta.topka.other.utils.dialog.PopupManager;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class ClassicModulesPage extends FramePage {
    private static final ClassicModuleGrid.Type[] FILTER_TYPES = ClassicModuleGrid.Type.values();
    private static final List<String> FILTER_LABELS = Arrays.stream(FILTER_TYPES).map(type -> type.label).toList();
    private final ClassicModuleGrid grid = new ClassicModuleGrid();
    private final SettingsPanel settingsPanel = new SettingsPanel();
    private final Spring toggleSpring = FramePalette.switchSpring(false);
    private Category category = Category.RENDER;
    private ClassicModuleGrid.Type type = ClassicModuleGrid.Type.ALL;
    private String query = "";
    private boolean reselectPending;
    private Module module;
    private float selectionFade = 1.0F;

    @Override
    String title() {
        return "Modules";
    }

    Category category() {
        return this.category;
    }

    ClassicModuleGrid grid() {
        return this.grid;
    }

    void scope(Category category, String query) {
        if (!query.equals(this.query)) {
            this.reselectPending = true;
        }

        this.category = category;
        this.query = query;
    }

    @Override
    void opened() {
        super.opened();
        this.module = null;
        this.settingsPanel.reset();
        this.grid.reset();
        this.selectionFade = 0.0F;
    }

    void configLoaded() {
        this.grid.reset();
        this.settingsPanel.reset();
        this.module = null;
    }

    @Override
    protected void draw() {
        this.grid.update(this.category, this.query, this.type);
        Module module = this.settingsPanel.getModule();
        if (module == null || this.reselectPending && (!this.query.isBlank() || !this.grid.contains(module))) {
            Module defaultSelection = this.defaultSelection();
            if (defaultSelection == null) {
                if (module != null) {
                    this.settingsPanel.reset();
                }
            } else {
                this.selectModule(defaultSelection);
            }
        }

        this.reselectPending = false;
        this.selectionFade = this.selectionFade + (1.0F - this.selectionFade) * this.step;
        Box box = new Box(this.head.right() - 78.0F * this.scale, this.head.cy() - 7.5F * this.scale, 78.0F * this.scale, 15.0F * this.scale);
        this.segmented("filter", box, FILTER_LABELS, this.type.ordinal(), i -> {
            this.type = FILTER_TYPES[i];
            this.reselectPending = !this.query.isBlank();
        });
        this.grid.render(this.window, this.main, this.mouseX, this.mouseY, this.scale, this.alpha, this.step, this.settingsPanel.getModule(), this.module);
        this.drawInspector();
    }

    void activateSearchResult() {
        if (!this.query.isBlank()) {
            this.grid.update(this.category, this.query, this.type);
            Module module = this.grid.first();
            if (module != null) {
                this.selectModule(module);
                toggleModule(module);
            }
        }
    }

    private Module defaultSelection() {
        if (this.category == Category.RENDER && this.query.isBlank()) {
            Module module = Client.get().moduleManager().get(EntityEsp.class);
            if (module != null && this.grid.contains(module)) {
                return module;
            }
        }

        return this.grid.first();
    }

    private void drawInspector() {
        Module module = this.settingsPanel.getModule();
        if (module == null) {
            IconGlyphs.draw("#43", this.side.cx(), this.side.cy() - 9.0F * this.scale, 12.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
            FramePalette.center(
                Fonts.sf_medium,
                "Select a module",
                this.side.cx(),
                this.side.cy() + 7.0F * this.scale,
                8.4F * this.scale,
                FramePalette.tint(-1962934273, this.alpha)
            );
        } else {
            float f = this.alpha * (0.4F + 0.6F * this.selectionFade);
            float f2 = this.side.x() + 10.0F * this.scale;
            float w = this.side.w() - 20.0F * this.scale;
            float f3 = this.side.y() + 13.0F * this.scale;
            float f4 = this.side.y() + 24.0F * this.scale;
            float w2 = 19.0F * this.scale;
            float h = 10.5F * this.scale;
            Box box = new Box(this.side.right() - 10.0F * this.scale - w2, (f3 + f4 - h) / 2.0F, w2, h);
            float f5 = box.x() - f2 - 6.0F * this.scale;
            FramePalette.toggle(
                box.x(),
                box.y(),
                box.w(),
                box.h(),
                this.toggleSpring.setOwner(module.isToggled() ? 1.0 : 0.0).getFloat(),
                this.hover("inspector toggle", box),
                this.scale,
                f
            );
            this.action(
                new Box(box.x() - 3.0F * this.scale, box.y() - 3.0F * this.scale, box.w() + 6.0F * this.scale, box.h() + 6.0F * this.scale),
                () -> toggleModule(module)
            );
            FramePalette.label(Fonts.sf_bold, module.getBigName(), f2, f3, 9.0F * this.scale, f5, FramePalette.tint(-1, f));
            String desc = module.getDesc();
            String name;
            if (desc != null && !desc.isBlank()) {
                name = desc;
            } else {
                name = module.getCategory().getName();
                name = name + " / " + ModuleGroups.group(module);
            }

            String text5 = name;
            FramePalette.label(Fonts.sf_regular, text5, f2, f4, 7.8F * this.scale, f5, FramePalette.tint(-1962934273, f));
            float f6 = 1.0F - this.selectionFade;
            float y = this.side.y() + 38.0F * this.scale;
            float f7 = this.side.bottom() - 38.0F * this.scale;
            this.settingsPanel
                .render(
                    new Box(f2 + f6 * f6 * 7.0F * this.scale, y, w, f7 - y), this.mouseX, this.mouseY, f, this.scale, this.step
                );
            Draw2D.rect(
                this.side.x() + 8.0F * this.scale,
                this.side.bottom() - 34.0F * this.scale,
                this.side.w() - 16.0F * this.scale,
                0.55F * this.scale,
                FramePalette.tint(234881023, this.alpha)
            );
            ConfigManager configManager = Client.get().configManager();
            boolean hasModuleDefaults = configManager.hasModuleDefaults(module);
            float w3 = 17.0F * this.scale;
            Box box2 = new Box(this.side.x() + 12.0F * this.scale + w3, this.side.bottom() - 25.4F * this.scale, w3, w3);
            this.iconButton(
                "reset",
                new Box(this.side.x() + 8.0F * this.scale, box2.y(), w3, w3),
                "#2",
                hasModuleDefaults
                    ? () -> PopupManager.show(
                        "Reset module settings", "Restore the default settings for " + module.getBigName() + "?", "Reset", () -> {
                            configManager.resetModuleSettings(module);
                            this.settingsPanel.open(module);
                        }
                    )
                    : null
            );
            this.drawBind(module, box2, f);
        }
    }

    private void drawBind(Module module, Box box, float f) {
        boolean listening = this.module == module;
        String shortKey = BindComponent.shortKey(module.getKey());
        float f2 = this.hover("bind box", box);
        FramePalette.keycap(module, box.x(), box.y(), box.w(), box.h(), shortKey, f2, listening, this.scale, f);
        this.action(box, () -> this.toggleBinding(module));
    }

    private void selectModule(Module module) {
        if (module != null && this.settingsPanel.getModule() != module) {
            this.module = null;
            this.settingsPanel.open(module);
            this.toggleSpring.snap(module.isToggled() ? 1.0 : 0.0);
            this.selectionFade = 0.0F;
        }
    }

    private void toggleBinding(Module module) {
        this.module = this.module == module ? null : module;
        if (this.module != null) {
            GuiSounds.bindStart();
        }
    }

    private void finishBinding(int i) {
        this.module.setKey(i);
        this.module = null;
        if (i == -1) {
            GuiSounds.bindReset();
        } else {
            GuiSounds.bindSet();
        }
    }

    private static void toggleModule(Module module) {
        boolean toggled = module.isToggled();
        module.toggle();
        if (toggled != module.isToggled() && MinecraftClient.getInstance().player == null) {
            GuiSounds.toggle(module.isToggled());
        }
    }

    @Override
    boolean mouseClicked(float mouseX, float mouseY, int i) {
        if (this.module != null && i >= 2) {
            this.finishBinding(i);
            return true;
        } else if (this.settingsPanel.mouseClicked(mouseX, mouseY, i)) {
            return true;
        } else if (super.mouseClicked(mouseX, mouseY, i)) {
            return true;
        } else if (this.main != null && i <= 2) {
            ClassicModuleGrid.Row row = this.grid.hit(this.main, mouseX, mouseY, this.scale, this.module);
            if (row == null) {
                return false;
            } else {
                if (i != 2 && (i != 0 || !row.bind())) {
                    if (i == 0) {
                        toggleModule(row.module());
                    } else {
                        if (this.settingsPanel.getModule() != row.module()) {
                            GuiSounds.button();
                        }

                        this.selectModule(row.module());
                    }
                } else {
                    this.selectModule(row.module());
                    this.toggleBinding(row.module());
                }

                return true;
            }
        } else {
            return false;
        }
    }

    @Override
    boolean mouseDragged(float f, float f2) {
        return super.mouseDragged(f, f2) || this.settingsPanel.mouseDragged(f, f2);
    }

    @Override
    void mouseReleased(int i) {
        super.mouseReleased(i);
        this.settingsPanel.mouseReleased(i);
    }

    @Override
    boolean scroll(float f, float f2, float f3) {
        if (this.main != null && this.main.contains(f, f2)) {
            this.grid.scroll(f3, this.scale);
            return true;
        } else {
            return this.settingsPanel.scroll(f, f2, f3);
        }
    }

    @Override
    void blur() {
        super.blur();
        this.settingsPanel.clearFocus();
    }

    boolean binding() {
        return this.module != null;
    }

    void cancelBinding() {
        this.module = null;
    }

    @Override
    boolean wantsKeyboard() {
        return this.module != null || this.settingsPanel.wantsKeyboard() || super.wantsKeyboard();
    }

    @Override
    boolean keyPressed(int i) {
        if (this.module == null) {
            return this.settingsPanel.wantsKeyboard() ? this.settingsPanel.keyPressed(i) : super.keyPressed(i);
        } else {
            this.finishBinding(i != 256 && i != 259 && i != 261 ? i : -1);
            return true;
        }
    }

    @Override
    boolean charTyped(CharInput charInput) {
        if (this.module != null) {
            return true;
        } else {
            return !this.settingsPanel.wantsKeyboard()
                ? super.charTyped(charInput)
                : charInput.isValidChar() && this.settingsPanel.charTyped(charInput.asString().charAt(0));
        }
    }
}
