package zelesta.topka.inject;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zelesta.topka.other.screen.MenuOptionHolder;
import zelesta.topka.other.screen.MenuOptionLayout;
import zelesta.topka.other.screen.MenuOverlay;

@Environment(EnvType.CLIENT)
@Mixin({GameOptionsScreen.class})
public abstract class GameOptionsScreenMixin extends Screen implements MenuOptionHolder {
    @Shadow
    protected OptionListWidget body;
    @Unique
    private MenuOptionLayout zelesta$layout;

    protected GameOptionsScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("TAIL"), require = 1)
    private void zelesta$takeOverLayout(CallbackInfo ci) {
        this.zelesta$layout = null;
        if (this.body != null && this.body.getClass() == OptionListWidget.class && MenuOverlay.styled()) {
            this.zelesta$layout = MenuOptionLayout.of(this.body);
            this.remove(this.body);

            for (ClickableWidget optionWidget : this.zelesta$layout.optionWidgets()) {
                this.addDrawableChild(optionWidget);
            }
        }
    }

    @Override
    public MenuOptionLayout zelesta$menuLayout() {
        return this.zelesta$layout;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return this.zelesta$layout != null && this.zelesta$layout.scroll(this, mouseX, mouseY, verticalAmount)
            ? true
            : super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }
}
