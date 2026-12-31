package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.caffeinemc.mods.sodium.api.config.option.SteppedValidator;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
import net.caffeinemc.mods.sodium.client.config.structure.Config;
import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalPage;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.caffeinemc.mods.sodium.client.config.structure.ModOptions;
import net.caffeinemc.mods.sodium.client.config.structure.Option;
import net.caffeinemc.mods.sodium.client.config.structure.OptionGroup;
import net.caffeinemc.mods.sodium.client.config.structure.Page;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public final class SodiumOptionsScreen extends GameOptionsScreen {
    private final Config config = ConfigManager.CONFIG;
    private final Map<ClickableWidget, Option> widgetOptions = new IdentityHashMap<>();

    public SodiumOptionsScreen(Screen parent) {
        super(parent, MinecraftClient.getInstance().options, Text.translatable("options.videoTitle"));
    }

    @Override
    protected void addOptions() {
        this.widgetOptions.clear();
        boolean flag = this.config.getModOptions().size() > 1;

        for (ModOptions modOption : this.config.getModOptions()) {
            for (Page page : modOption.pages()) {
                this.body.addHeader(flag ? Text.literal(modOption.name() + " · ").append(page.name()) : page.name());
                List<ClickableWidget> widgets = new ArrayList<>();
                if (page instanceof ExternalPage externalPage) {
                    widgets.add(ButtonWidget.builder(page.name(), buttonWidget -> externalPage.currentScreenConsumer().accept(this)).build());
                }

                for (OptionGroup optionGroup : page.groups()) {

                    for (Option option : optionGroup.options()) {
                        ClickableWidget clickableWidget = this.widget(option);
                        if (clickableWidget != null) {
                            clickableWidget.setTooltip(Tooltip.of(option.getTooltip()));
                            this.widgetOptions.put(clickableWidget, option);
                            widgets.add(clickableWidget);
                        }
                    }
                }

                this.body.addAll(widgets);
            }
        }

        this.refreshStates();
    }

    private ClickableWidget widget(Option option) {
        return (switch (option) {
            case BooleanOption booleanOption -> CyclingButtonWidget.onOffBuilder(booleanOption.getValidatedValue())
                .build(booleanOption.getName(), (cyclingButtonWidget, flag) -> this.applyChange(() -> booleanOption.modifyValue(flag)));
            case EnumOption enumOption -> this.enumWidget(enumOption);
            case IntegerOption integerOption -> new IntegerSlider(integerOption);
            case ExternalButtonOption externalButtonOption -> ButtonWidget.builder(externalButtonOption.getName(), buttonWidget -> externalButtonOption.getCurrentScreenConsumer().accept(this))
                .build();
            default -> null;
        });
    }

    private <E extends Enum<E>> ClickableWidget enumWidget(EnumOption<E> enumOption) {
        List<E> values = Arrays.stream(enumOption.getEnumClass().getEnumConstants()).filter(enumOption::isValueAllowed).toList();
        return CyclingButtonWidget.builder(enumOption::getElementName, enumOption.getValidatedValue())
            .values(values)
            .build(enumOption.getName(), (cyclingButtonWidget, value) -> this.applyChange(() -> enumOption.modifyValue(value)));
    }

    private void applyChange(Runnable action) {
        action.run();
        this.refreshStates();
    }

    private void refreshStates() {
        this.widgetOptions.forEach((clickableWidget, option) -> clickableWidget.active = option.isEnabled());
    }

    @Override
    public void removed() {
        super.removed();
        if (this.config.anyOptionChanged()) {
            this.config.applyAllOptions();
        }
    }

    @Environment(EnvType.CLIENT)
    private final class IntegerSlider extends SliderWidget {
        private final IntegerOption integerOption;
        private final SteppedValidator steppedValidator;

        private IntegerSlider(IntegerOption integerOption) {
            super(0, 0, 150, 20, Text.empty(), 0.0);
            this.integerOption = integerOption;
            this.steppedValidator = integerOption.getSteppedValidator();
            this.value = this.toSliderPosition(integerOption.getValidatedValue());
            this.updateMessage();
        }

        private double toSliderPosition(int i) {
            return this.steppedValidator.max() == this.steppedValidator.min()
                ? 0.0
                : (double)(i - this.steppedValidator.min()) / (this.steppedValidator.max() - this.steppedValidator.min());
        }

        private int selectedValue() {
            int value = this.steppedValidator.min()
                + (int)Math.round(this.value * (this.steppedValidator.max() - this.steppedValidator.min()) / this.steppedValidator.step())
                    * this.steppedValidator.step();
            return MathHelper.clamp(value, this.steppedValidator.min(), this.steppedValidator.max());
        }

        @Override
        protected void updateMessage() {
            this.setMessage(
                Text.empty().append(this.integerOption.getName()).append(": ").append(this.integerOption.formatValue(this.selectedValue()))
            );
        }

        @Override
        protected void applyValue() {
            int selectedValue = this.selectedValue();
            if (selectedValue != this.integerOption.getValidatedValue()) {
                SodiumOptionsScreen.this.applyChange(() -> this.integerOption.modifyValue(selectedValue));
            }
        }
    }
}
