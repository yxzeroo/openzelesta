package zelesta.topka.features.command.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.command.Command;
import zelesta.topka.features.module.impl.render.AnimatedPet;
import zelesta.topka.features.module.impl.render.pet.CatBrain;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class KotCommand extends Command {
    private static final Map<String, CatBrain.State> STATES = new LinkedHashMap<>();

    public KotCommand() {
        super("kot", ".kot <" + String.join("|", STATES.keySet()) + ">", "AnimatedPet cat control");
    }

    @Override
    public void execute(String[] strings) {
        AnimatedPet animatedPet = AnimatedPet.get();
        if (animatedPet != null && animatedPet.cat()) {
            CatBrain.State state = strings.length == 0 ? null : STATES.get(strings[0].toLowerCase());
            if (state == null) {
                ChatUtil.addChatMessage("§7.kot " + String.join(" §8| §7", STATES.keySet()));
            } else {
                animatedPet.triggerCat(state);
                ChatUtil.addChatMessage("§7Cat: §f" + strings[0].toLowerCase());
            }
        } else {
            ChatUtil.addChatMessage("§cSwitch AnimatedPet to Cat first");
        }
    }

    @Override
    public List<String> getSuggestions(String text) {
        return STATES.keySet().stream().filter(text2 -> text2.startsWith(text.toLowerCase())).collect(Collectors.toList());
    }

    static {
        STATES.put("stretch", CatBrain.State.STRETCH);
        STATES.put("sit", CatBrain.State.SIT);
        STATES.put("groom", CatBrain.State.GROOM);
        STATES.put("sleep", CatBrain.State.SLEEP);
        STATES.put("tail", CatBrain.State.CHASE_TAIL);
        STATES.put("pounce", CatBrain.State.POUNCE);
        STATES.put("meow", CatBrain.State.MEOW);
        STATES.put("zoom", CatBrain.State.ZOOM);
        STATES.put("come", CatBrain.State.FOLLOW);
    }
}
