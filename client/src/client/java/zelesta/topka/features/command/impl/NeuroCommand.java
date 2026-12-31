package zelesta.topka.features.command.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroBrain;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroDummy;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroRecorder;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroStore;
import zelesta.topka.features.module.impl.combat.aura.neuro.NeuroTrainer;
import zelesta.topka.other.utils.math.ChatUtil;

@Environment(EnvType.CLIENT)
public class NeuroCommand extends Command {
    private static final List<String> SUBCOMMANDS = List.of("dummy", "record", "stop", "train", "cancel", "status");

    public NeuroCommand() {
        super("neuro", "/neuro <dummy|record|stop|train|cancel|status>", "Records your fights and trains the Neuro aura rotation on them");
        ClientCommandRegistrationCallback.EVENT
            .register(
                (commandDispatcher, commandRegistryAccess) -> {
                    LiteralArgumentBuilder<FabricClientCommandSource> literalArgumentBuilder = ClientCommandManager.literal("neuro")
                        .requires(fabricClientCommandSource -> Client.get().commandManager().isCommandsEnabled())
                        .executes(commandContext -> this.runSubcommand(""));

                    for (String text : SUBCOMMANDS) {
                        literalArgumentBuilder.then(ClientCommandManager.literal(text).executes(commandContext2 -> this.runSubcommand(text)));
                    }

                    commandDispatcher.register(literalArgumentBuilder);
                }
            );
    }

    @Override
    public void execute(String[] strings) {
        this.runSubcommand(strings.length == 0 ? "" : strings[0].toLowerCase(Locale.ROOT));
    }

    private int runSubcommand(String text) {
        switch (text) {
            case "cancel" -> {
                this.cancelTraining();
                return 1;
            }
            case "record" -> {
                this.startRecording();
                return 1;
            }
            case "status" -> {
                this.printStatus();
                return 1;
            }
            case "stop" -> {
                this.stopRecording();
                return 1;
            }
            case "dummy" -> {
                this.toggleDummy();
                return 1;
            }
            case "train" -> {
                this.requestTraining();
                return 1;
            }
        }

        ChatUtil.addChatMessage("§7Usage: §f" + this.getUsage());
        return 1;
    }

    private void toggleDummy() {
        if (NeuroDummy.get() != null) {
            if (NeuroRecorder.isPracticing()) {
                this.stopRecording();
            }

            NeuroDummy.remove();
            ChatUtil.addChatMessage("§7Neuro: practice dummy removed");
        } else if (NeuroDummy.spawn()) {
            ChatUtil.addChatMessage("§aNeuro: practice dummy spawned§7. Use §f/neuro train§7 to record your practice");
        } else {
            ChatUtil.addChatMessage("§cNeuro: stand in a clear spot in the world to spawn the dummy");
        }
    }

    private void startRecording() {
        if (NeuroRecorder.isRecording()) {
            ChatUtil.addChatMessage("§cNeuro: already recording (" + NeuroRecorder.frameCount() + " frames)");
        } else {
            ChatUtil.addChatMessage(
                "§aNeuro: recording§7. "
                    + NeuroRecorder.start()
                    + " combat modules are paused until §f.neuro stop§7. Fight real players yourself: jump, strafe, crit, use mace and axe vs shields the way you want the rotation to play"
            );
        }
    }

    private void stopRecording() {
        if (!NeuroRecorder.isRecording()) {
            ChatUtil.addChatMessage("§cNeuro: not recording");
        } else {
            boolean practicing = NeuroRecorder.isPracticing();

            try {
                int frameCount = NeuroRecorder.frameCount();
                int stop = NeuroRecorder.stop();
                if (stop < 600) {
                    ChatUtil.addChatMessage(
                        String.format(
                            Locale.ROOT,
                            "§cNeuro: recording not saved, only %.0f s of combat. Fight for at least 30 s (%s)",
                            frameCount / 20.0F,
                            practicing ? "stay near the dummy" : "stay in combat with a player"
                        )
                    );
                    return;
                }

                NeuroStore.DatasetInfo datasetInfo = NeuroStore.datasetInfo();
                boolean flag = practicing && datasetInfo.frames() >= 1200;
                ChatUtil.addChatMessage(
                    String.format(
                        Locale.ROOT,
                        "§aNeuro: saved %d frames (%.1f min, %d hits, %d fights) §7(%d records, %.1f min total).%s",
                        stop,
                        framesToMinutes(stop),
                        NeuroRecorder.attackCount(),
                        NeuroRecorder.fightCount(),
                        datasetInfo.records(),
                        framesToMinutes(datasetInfo.frames()),
                        flag ? "" : " " + unlockHint(datasetInfo.frames(), practicing)
                    )
                );
                if (flag) {
                    this.startTraining(datasetInfo);
                }
            } catch (IOException exception) {
                ChatUtil.addChatMessage("§cNeuro: could not save record: " + exception.getMessage());
            }
        }
    }

    private void requestTraining() {
        if (NeuroStore.isTraining()) {
            ChatUtil.addChatMessage("§cNeuro: training already running");
        } else {
            NeuroDummy neuroDummy = NeuroDummy.get();
            if (neuroDummy != null) {
                if (NeuroRecorder.isRecording()) {
                    ChatUtil.addChatMessage("§cNeuro: recording is already running. Use §f/neuro stop§c first");
                } else {
                    NeuroRecorder.start(neuroDummy);
                    ChatUtil.addChatMessage(
                        "§aNeuro: recording dummy practice§7. Chase and hit the dummy. Use §f/neuro stop§7 to save and begin training"
                    );
                }
            } else {
                NeuroStore.DatasetInfo datasetInfo;
                try {
                    datasetInfo = NeuroStore.datasetInfo();
                } catch (IOException exception) {
                    ChatUtil.addChatMessage("§cNeuro: could not read records: " + exception.getMessage());
                    return;
                }

                this.startTraining(datasetInfo);
            }
        }
    }

    private void startTraining(NeuroStore.DatasetInfo datasetInfo) {
        if (NeuroStore.isTraining()) {
            ChatUtil.addChatMessage("§cNeuro: training already running");
        } else if (datasetInfo.frames() < 1200) {
            ChatUtil.addChatMessage(
                String.format(
                    "§cNeuro: training is locked until %d min of combat are recorded, you have %.1f min. Record %.1f more min (each §f.neuro stop§c saves a part, §f.neuro record§c continues)",
                    1,
                    framesToMinutes(datasetInfo.frames()),
                    framesToMinutes(1200 - datasetInfo.frames())
                )
            );
        } else {
            NeuroTrainer.Mode mode = NeuroTrainer.Mode.forFrames(datasetInfo.frames());
            NeuroStore.trainAsync(new NeuroTrainer.Request(mode));
            ChatUtil.addChatMessage(
                String.format(
                    Locale.ROOT,
                    "§aNeuro: training started§7 on all %d records (%.1f min), up to %d min, stops early once it stops improving. Progress is in the notifications HUD, §f.neuro cancel§7 aborts",
                    datasetInfo.records(),
                    framesToMinutes(datasetInfo.frames()),
                    mode.minutes
                )
            );
        }
    }

    private void cancelTraining() {
        if (!NeuroStore.isTraining()) {
            ChatUtil.addChatMessage("§cNeuro: no training is running");
        } else {
            NeuroStore.cancelTraining();
            ChatUtil.addChatMessage("§eNeuro: cancelling training after the current epoch");
        }
    }

    private void printStatus() {
        NeuroStore.DatasetInfo datasetInfo;
        try {
            datasetInfo = NeuroStore.datasetInfo();
        } catch (IOException exception) {
            ChatUtil.addChatMessage("§cNeuro: could not read records: " + exception.getMessage());
            return;
        }

        NeuroBrain brain = NeuroStore.brain();
        if (brain == null) {
            ChatUtil.addChatMessage(
                String.format(
                    Locale.ROOT,
                    "§fNeuro: §a%d§7 recorded fights (%.1f min), recording: %s.",
                    datasetInfo.records(),
                    framesToMinutes(datasetInfo.frames()),
                    NeuroRecorder.isRecording() ? "§ain progress" : "§coff"
                )
            );
            ChatUtil.addChatMessage("§cBrain is not trained yet. Type §f.neuro train§c to start.");
        } else {
            NeuroBrain.Meta meta = brain.meta();
            ChatUtil.addChatMessage(
                String.format(
                    Locale.ROOT,
                    "§fNeuro: §a%d§7 recorded fights (%.1f min), recording: %s.",
                    datasetInfo.records(),
                    framesToMinutes(datasetInfo.frames()),
                    NeuroRecorder.isRecording() ? "§ain progress" : "§coff"
                )
            );
            ChatUtil.addChatMessage(
                String.format(
                    Locale.ROOT,
                    "§7Generation §f#%d§7, fit §a%.1f%%§7, step error §a%.2f°§7, hit timing §a%.0f%%§7, on target §a%.0f%%§7 (you %.0f%%).",
                    meta.generation(),
                    meta.fit() * 100.0F,
                    meta.error(),
                    meta.timingAccuracy() * 100.0F,
                    meta.onTarget() * 100.0F,
                    meta.humanOnTarget() * 100.0F
                )
            );
        }
    }

    private static float framesToMinutes(int i) {
        return i / 1200.0F;
    }

    private static String unlockHint(int i, boolean flag) {
        return i >= 1200
            ? "Training is unlocked, run §f/neuro train"
            : String.format(
                Locale.ROOT,
                "Training unlocks after %.1f more min, §f%s§7 continues",
                framesToMinutes(1200 - i),
                flag ? "/neuro train" : ".neuro record"
            );
    }

    @Override
    public List<String> getSuggestions(String text) {
        return SUBCOMMANDS.stream().filter(text2 -> text2.startsWith(text.toLowerCase(Locale.ROOT))).toList();
    }
}
