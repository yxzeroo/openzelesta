package zelesta.topka.other.boot;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Overlay;

@Environment(EnvType.CLIENT)
public class FarewellOverlay extends Overlay {
    private static final float VOICE_DELAY_MILLIS = 150.0F;
    private final MinecraftClient minecraftClient;
    private final BootScreen.BootClock bootClock = new BootScreen.BootClock(2000000000L);
    private boolean voicePlayed;

    public FarewellOverlay(MinecraftClient minecraftClient) {
        this.minecraftClient = minecraftClient;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (this.minecraftClient.isPaused()) {
            this.minecraftClient.getSoundManager().resumeAll();
        }

        float advance = this.bootClock.advance();
        if (!this.voicePlayed && advance >= VOICE_DELAY_MILLIS) {
            this.voicePlayed = true;
            BootState.playIntro("boot_farewell");
        }

        BootScreen.background(context, BootScreen.smooth(advance / 260.0F));
        BootScreen.farewell(context, advance);
        if (advance >= 2450.0F || BootState.shouldSkipFarewell()) {
            BootState.finishFarewell();
            if (this.minecraftClient.getOverlay() == this) {
                this.minecraftClient.setOverlay(null);
            }

            this.minecraftClient.scheduleStop();
        }
    }

    @Override
    public boolean pausesGame() {
        return false;
    }
}
