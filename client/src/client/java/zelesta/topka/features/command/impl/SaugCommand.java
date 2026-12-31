package zelesta.topka.features.command.impl;

import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.command.Command;
import zelesta.topka.features.module.impl.render.AnimatedPet;
import zelesta.topka.features.module.impl.render.piesek.PiesekBrain;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class SaugCommand extends Command {
    private static final List<String> ACTIONS = List.of("aport", "bark", "lay", "dig", "sniff", "bow", "shake", "come");

    public SaugCommand() {
        super("saug", ".saug <aport|bark|lay|dig|sniff|bow|shake|come>", "AnimatedPet dog control");
    }

    @Override
    public void execute(String[] strings) {
        AnimatedPet animatedPet = AnimatedPet.get();
        if (animatedPet == null || !animatedPet.dog()) {
            ChatUtil.addChatMessage("§cSwitch AnimatedPet to Dog first");
        } else if (strings.length == 0) {
            this.printUsage();
        } else {
            switch (strings[0].toLowerCase()) {
                case "bow" -> {
                    this.performAction(animatedPet, PiesekBrain.PiesekState.BOW, "§7Piesek wants to play");
                    return;
                }
                case "dig" -> {
                    this.performAction(animatedPet, PiesekBrain.PiesekState.DIG, "§7Piesek digs the ground");
                    return;
                }
                case "lay" -> {
                    this.performAction(animatedPet, PiesekBrain.PiesekState.LAY, "§7Piesek lies down");
                    return;
                }
                case "bark" -> {
                    this.performAction(animatedPet, PiesekBrain.PiesekState.BARK, "§7Piesek barks");
                    return;
                }
                case "come" -> {
                    this.performAction(animatedPet, PiesekBrain.PiesekState.FOLLOW, "§7Piesek comes back to you");
                    return;
                }
                case "aport" -> {
                    ChatUtil.addChatMessage(
                        animatedPet.startFetch() ? "§7Piesek runs for the bone §8(§faport§8)" : "§cPiesek is busy right now"
                    );
                    return;
                }
                case "shake" -> {
                    this.performAction(animatedPet, PiesekBrain.PiesekState.SHAKE, "§7Piesek shakes itself off");
                    return;
                }
                case "sniff" -> {
                    this.performAction(animatedPet, PiesekBrain.PiesekState.SNIFF, "§7Piesek sniffs around");
                    return;
                }
            }

            this.printUsage();
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        return ACTIONS.stream().filter(text2 -> text2.startsWith(text.toLowerCase())).collect(Collectors.toList());
    }

    private void performAction(AnimatedPet animatedPet, PiesekBrain.PiesekState piesekState, String text) {
        animatedPet.triggerDog(piesekState);
        ChatUtil.addChatMessage(text);
    }

    private void printUsage() {
        ChatUtil.addChatMessage("§7.saug aport §8| §7bark §8| §7lay §8| §7dig §8| §7sniff §8| §7bow §8| §7shake §8| §7come");
    }
}
