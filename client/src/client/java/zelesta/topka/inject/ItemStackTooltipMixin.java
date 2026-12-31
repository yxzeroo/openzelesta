package zelesta.topka.inject;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item.TooltipContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin({ItemStack.class})
public abstract class ItemStackTooltipMixin {
    @Unique
    private static final Pattern PRICE_PATTERN = Pattern.compile("Цен[аaAАыЫ]?:?\\s*([\\d,\\s\\.]+)", 2);

    @Inject(
        method = {"getTooltip(Lnet/minecraft/item/Item$TooltipContext;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/item/tooltip/TooltipType;)Ljava/util/List;"},
        at = {@At("RETURN")},
        cancellable = true
    )
    private void appendUnitPrice(TooltipContext tooltipContext, PlayerEntity player, TooltipType tooltipType, CallbackInfoReturnable<List<Text>> cir) {
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (!(client.currentScreen instanceof GenericContainerScreen)) {
                return;
            }

            ItemStack thisValue = (ItemStack)(Object)this;
            if (thisValue.isEmpty() || thisValue.getCount() <= 1) {
                return;
            }

            int priceFromLore = parsePriceFromLore(thisValue);
            if (priceFromLore <= 0) {
                return;
            }

            int i = priceFromLore / thisValue.getCount();
            if (i <= 0) {
                i = 1;
            }

            List<Text> returnValue = new ArrayList<>((Collection)cir.getReturnValue());
            int priceLineIndex = findPriceLineIndex(returnValue);
            MutableText mutableText = Text.literal("")
                .append(Text.literal("$ ").formatted(Formatting.DARK_GREEN))
                .append(Text.literal("Per 1 pc: ").formatted(Formatting.WHITE))
                .append(Text.literal(formatPrice(i)).formatted(Formatting.GREEN));
            if (priceLineIndex >= 0 && priceLineIndex + 1 <= returnValue.size()) {
                returnValue.add(priceLineIndex + 1, mutableText);
            } else {
                returnValue.add(mutableText);
            }

            cir.setReturnValue(returnValue);
        } catch (Exception ignored) {
        }
    }

    @Unique
    private static int parsePriceFromLore(ItemStack stack) {
        LoreComponent loreComponent = stack.get(DataComponentTypes.LORE);
        if (loreComponent == null) {
            return 0;
        } else {
            for (Text line : loreComponent.lines()) {
                String text = Formatting.strip(line.getString());
                if (text != null) {
                    Matcher matcher = PRICE_PATTERN.matcher(text);
                    if (matcher.find()) {
                        try {
                            String text2 = matcher.group(1).replaceAll("[,\\s\\.]", "");
                            return Integer.parseInt(text2);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }

            return 0;
        }
    }

    @Unique
    private static int findPriceLineIndex(List<Text> texts) {
        for (int i = 0; i < texts.size(); i++) {
            String text = Formatting.strip(texts.get(i).getString());
            if (text != null) {
                Matcher matcher = PRICE_PATTERN.matcher(text);
                if (matcher.find()) {
                    return i;
                }

                String toLowerCase = text.toLowerCase();
                if (toLowerCase.contains("цена") || toLowerCase.contains("price") || toLowerCase.contains("цен")) {
                    return i;
                }
            }
        }

        return -1;
    }

    @Unique
    private static String formatPrice(int i) {
        String text = String.valueOf(i);
        StringBuilder builder = new StringBuilder();

        for (int j = 0; j < text.length(); j++) {
            if (j > 0 && (text.length() - j) % 3 == 0) {
                builder.append('.');
            }

            builder.append(text.charAt(j));
        }

        return builder.toString();
    }
}
