package zelesta.topka.other.boot;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Overlay;

@Environment(EnvType.CLIENT)
public class BootOverlay extends Overlay {
    private final MinecraftClient minecraftClient;
    private boolean screenInitialized;
    private float introMillis = -1.0F;

    public BootOverlay(MinecraftClient minecraftClient) {
        this.minecraftClient = minecraftClient;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (!this.minecraftClient.getWindow().isMinimized()) {
            if (this.introMillis < 650.0F) {
                BootState.playWelcome(this.minecraftClient);
            }

            this.introMillis = BootScreen.introFrame();
            if ((!this.screenInitialized || this.revealing()) && this.minecraftClient.currentScreen != null) {
                this.screenInitialized = true;
                this.minecraftClient.currentScreen.renderWithTooltip(context, mouseX, mouseY, deltaTicks);
                context.createNewRootLayer();
            }

            BootScreen.background(context, 1.0F - BootScreen.smooth((this.introMillis - 1050.0F) / 500.0F));
            BootScreen.intro(context, this.introMillis);
            if (this.introMillis >= 1550.0F && this.minecraftClient.getOverlay() == this) {
                BootState.finishWelcome(this.minecraftClient);
                this.minecraftClient.setOverlay(null);
            }
        }
    }

    public boolean revealing() {
        return this.introMillis >= 1050.0F;
    }

    @Override
    public boolean pausesGame() {
        return false;
    }
}
