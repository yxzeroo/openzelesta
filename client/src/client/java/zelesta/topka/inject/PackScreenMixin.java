package zelesta.topka.inject;

import java.io.File;
import java.nio.file.Path;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ButtonWidget.Builder;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Environment(EnvType.CLIENT)
@Mixin({PackScreen.class})
public abstract class PackScreenMixin {
    @Unique
    private static final Logger LOGGER = LoggerFactory.getLogger(PackScreenMixin.class);
    @Unique
    private static final Text OPEN_FOLDER = Text.translatable("pack.openFolder");
    @Unique
    private static final Text FOLDER_INFO = Text.translatable("pack.folderInfo");
    @Shadow
    private Path file;

    @Redirect(
        method = {"init()V"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/widget/ButtonWidget$Builder;build()Lnet/minecraft/client/gui/widget/ButtonWidget;"
        )
    )
    private ButtonWidget redirectOpenFolderButton(Builder builder) {
        Text message = ((MessageButtonAccessor)builder).getMessage();
        return message.equals(OPEN_FOLDER) ? ButtonWidget.builder(OPEN_FOLDER, buttonWidget -> {
            File file = this.file.toFile();
            if (!file.exists()) {
                file.mkdirs();
            }

            LOGGER.info("Opening folder: {}", file.getPath());
            Util.getOperatingSystem().open(file);
        }).tooltip(Tooltip.of(FOLDER_INFO)).build() : builder.build();
    }
}
