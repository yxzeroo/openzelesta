package zelesta.topka.other.utils.player;

import java.util.List;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Style;

@Environment(EnvType.CLIENT)
public final class TeamUtil {
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private TeamUtil() {
    }

    public static boolean isTeammate(PlayerEntity player, PlayerEntity player2) {
        Integer armorDyeColor2 = armorDyeColor(player);
        Integer armorDyeColor3 = armorDyeColor(player2);
        if (armorDyeColor2 != null && armorDyeColor3 != null) {
            return armorDyeColor2.equals(armorDyeColor3);
        } else {
            Team scoreboardTeam = player.getScoreboardTeam();
            if (scoreboardTeam != null && scoreboardTeam == player2.getScoreboardTeam()) {
                return true;
            } else {
                Integer nameColor2 = nameColor(player);
                return nameColor2 != null && nameColor2.equals(nameColor(player2));
            }
        }
    }

    private static Integer armorDyeColor(PlayerEntity player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            DyedColorComponent dyedColorComponent = player.getEquippedStack(slot).get(DataComponentTypes.DYED_COLOR);
            if (dyedColorComponent != null) {
                return dyedColorComponent.rgb();
            }
        }

        return null;
    }

    private static Integer nameColor(PlayerEntity player) {
        Team scoreboardTeam = player.getScoreboardTeam();
        if (scoreboardTeam != null && scoreboardTeam.getColor().getColorValue() != null) {
            return scoreboardTeam.getColor().getColorValue();
        } else {
            String string = player.getName().getString();
            return player.getDisplayName()
                .visit(
                    (style, text) -> text.contains(string) && style.getColor() != null
                        ? Optional.of(style.getColor().getRgb())
                        : Optional.empty(),
                    Style.EMPTY
                )
                .orElse(null);
        }
    }
}
