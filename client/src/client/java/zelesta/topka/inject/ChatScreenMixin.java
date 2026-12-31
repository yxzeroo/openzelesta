package zelesta.topka.inject;

import java.util.Collections;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zelesta.engine.Client;
import zelesta.hud.gui.HudEditorScreen;
import zelesta.hud.module.impl.hud.MusicModule;
import zelesta.topka.other.screen.HandsEditor;
import zelesta.topka.other.utils.dialog.PopupManager;

@Environment(EnvType.CLIENT)
@Mixin({ChatScreen.class})
public abstract class ChatScreenMixin extends Screen {
    @Shadow
    protected TextFieldWidget chatField;
    @Unique
    private List<String> zelesta$suggestions = Collections.emptyList();
    @Unique
    private int zelesta$selected = 0;
    @Unique
    private int zelesta$boxX;
    @Unique
    private int zelesta$boxY;
    @Unique
    private int zelesta$boxW;
    @Unique
    private int zelesta$boxCount;
    @Unique
    private static final int ZELESTA_LINE_H = 12;

    protected ChatScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "sendMessage(Ljava/lang/String;Z)V", at = @At("HEAD"), cancellable = true)
    private void interceptMessage(String text, boolean flag, CallbackInfo ci) {
        if (!text.isEmpty()) {
            int prefix = Client.get().commandManager().getPrefix();
            if (text.charAt(0) == prefix) {
                ci.cancel();
                Client.get().commandManager().handleMessage(text);
            }
        }
    }

    @Inject(
        method = {"init()V"},
        at = {@At("TAIL")}
    )
    private void zelesta$attachHud(CallbackInfo ci) {
        HudEditorScreen.attachChat(this.width, this.height);
    }

    @Inject(
        method = {"removed()V"},
        at = {@At("TAIL")}
    )
    private void zelesta$detachHud(CallbackInfo ci) {
        HandsEditor.getInstance().finishDrag();
        HudEditorScreen.detachChat();
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$renderHud(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
        HudEditorScreen chat = HudEditorScreen.chat();
        if (chat != null) {
            chat.render(context, mouseX, mouseY, deltaTicks);
        }
    }

    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), cancellable = true)
    private void zelesta$hudScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount, CallbackInfoReturnable<Boolean> cir) {
        HudEditorScreen chat = HudEditorScreen.chat();
        if (chat != null && chat.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        HudEditorScreen chat = HudEditorScreen.chat();
        return chat != null && chat.mouseDragged(click, offsetX, offsetY) ? true : super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        HudEditorScreen chat = HudEditorScreen.chat();
        return chat != null && chat.mouseReleased(click) ? true : super.mouseReleased(click);
    }

    @Override
    public boolean charTyped(CharInput input) {
        HudEditorScreen chat = HudEditorScreen.chat();
        return chat != null && chat.charTyped(input) ? true : super.charTyped(input);
    }

    @Inject(
        method = {"render(Lnet/minecraft/client/gui/DrawContext;IIF)V"},
        at = {@At("TAIL")}
    )
    private void zelesta$renderSuggestions(DrawContext context, int i, int i2, float f, CallbackInfo ci) {
        this.zelesta$boxCount = 0;
        String text = this.chatField.getText();
        char prefix = Client.get().commandManager().getPrefix();
        if (!text.isEmpty() && text.charAt(0) == prefix) {
            this.zelesta$suggestions = Client.get().commandManager().getSuggestions(text);
            if (!this.zelesta$suggestions.isEmpty()) {
                if (this.zelesta$selected >= this.zelesta$suggestions.size()) {
                    this.zelesta$selected = 0;
                }

                TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
                int zelestaboxCount = Math.min(this.zelesta$suggestions.size(), 10);
                int zelestaboxW = 0;

                for (int j = 0; j < zelestaboxCount; j++) {
                    zelestaboxW = Math.max(zelestaboxW, textRenderer.getWidth(this.zelesta$suggestions.get(j)));
                }

                zelestaboxW += 6;
                int i3 = zelestaboxCount * 12;
                int zelestaboxX = this.chatField.getX() - 2;
                int zelestaboxY = this.chatField.getY() - i3 - 1;
                this.zelesta$boxX = zelestaboxX;
                this.zelesta$boxY = zelestaboxY;
                this.zelesta$boxW = zelestaboxW;
                this.zelesta$boxCount = zelestaboxCount;
                context.fill(zelestaboxX, zelestaboxY, zelestaboxX + zelestaboxW, zelestaboxY + i3, -436207616);
                context.fill(zelestaboxX, zelestaboxY, zelestaboxX + zelestaboxW, zelestaboxY + 1, 1090519039);

                for (int k = 0; k < zelestaboxCount; k++) {
                    int y1 = zelestaboxY + k * 12;
                    boolean flag = k == this.zelesta$selected;
                    if (flag) {
                        context.fill(zelestaboxX, y1, zelestaboxX + zelestaboxW, y1 + 12, 1442840575);
                    }

                    context.drawText(textRenderer, this.zelesta$suggestions.get(k), zelestaboxX + 3, y1 + 2, flag ? -171 : -4473925, false);
                }
            }
        } else {
            this.zelesta$suggestions = Collections.emptyList();
        }
    }

    @Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyInput;)Z", at = @At("HEAD"), cancellable = true)
    private void zelesta$keyPressed(KeyInput keyInput, CallbackInfoReturnable<Boolean> cir) {
        if (PopupManager.isActive()) {
            if (keyInput.getKeycode() == 256) {
                PopupManager.onEsc();
            }

            cir.setReturnValue(true);
        } else {
            HudEditorScreen chat = HudEditorScreen.chat();
            if (chat != null && chat.keyPressed(keyInput)) {
                cir.setReturnValue(true);
            } else if (!this.zelesta$suggestions.isEmpty()) {
                int i = this.zelesta$suggestions.size();
                switch (keyInput.getKeycode()) {
                    case 258:
                        this.zelesta$apply(this.zelesta$suggestions.get(Math.min(this.zelesta$selected, i - 1)));
                        cir.setReturnValue(true);
                        break;
                    case 264:
                        this.zelesta$selected = (this.zelesta$selected + 1) % i;
                        cir.setReturnValue(true);
                        break;
                    case 265:
                        this.zelesta$selected = (this.zelesta$selected - 1 + i) % i;
                        cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z", at = @At("HEAD"), cancellable = true)
    private void zelesta$mouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        int button = click.button();
        double d = click.x();
        double d2 = click.y();
        if (MusicModule.handleClick(d, d2, button)) {
            cir.setReturnValue(true);
        } else {
            if (!this.zelesta$suggestions.isEmpty()
                && this.zelesta$boxCount > 0
                && button == 0
                && d >= this.zelesta$boxX
                && d <= this.zelesta$boxX + this.zelesta$boxW
                && d2 >= this.zelesta$boxY
                && d2 <= this.zelesta$boxY + this.zelesta$boxCount * 12) {
                int i = (int)((d2 - this.zelesta$boxY) / 12.0);
                if (i >= 0 && i < this.zelesta$boxCount && i < this.zelesta$suggestions.size()) {
                    this.zelesta$apply(this.zelesta$suggestions.get(i));
                    cir.setReturnValue(true);
                    return;
                }
            }

            HudEditorScreen chat = HudEditorScreen.chat();
            if (chat != null && (button == 1 || chat.captures(d, d2)) && chat.mouseClicked(click, doubled)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Unique
    private void zelesta$apply(String text) {
        this.chatField.setText(text);
        this.chatField.setCursorToEnd(false);
        this.zelesta$selected = 0;
    }
}
