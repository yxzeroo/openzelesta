package zelesta.topka.features.command.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import zelesta.engine.Client;
import zelesta.topka.features.command.Command;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.annotation.IMinecraft;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.player.RegionLoader;

@Environment(EnvType.CLIENT)
public class SpecCommand extends Command implements IMinecraft {
    private static final List<String> SUBCOMMANDS = List.of("off", "next", "prev", "info");
    private static final int CHUNK_RADIUS = 2;
    private boolean terrainWasLoaded = true;

    public SpecCommand() {
        super("spec", ".spec [nick|id|off|next|prev|info]", "Possess an entity (client side only)");
        Client.eventHandler().subscribe(this);
    }

    @Override
    public void execute(String[] strings) {
        if (mc.player != null && mc.world != null) {
            if (strings.length != 0) {
                switch (strings[0].toLowerCase(Locale.ROOT)) {
                    case "info" -> {
                        this.printInfo();
                        return;
                    }
                    case "next" -> {
                        this.cycle(1);
                        return;
                    }
                    case "prev" -> {
                        this.cycle(-1);
                        return;
                    }
                    case "off", "exit", "stop" -> {
                        if (!RegionLoader.isActive()) {
                            ChatUtil.addChatMessage("§7You are not spectating anyone");
                            return;
                        }

                        this.stopSpectating();
                        return;
                    }
                }

                Entity entity = this.findTarget(strings[0]);
                if (entity == null) {
                    ChatUtil.addChatMessage("§cNot found: §r" + strings[0]);
                } else {
                    this.startSpectating(entity);
                }
            } else if (RegionLoader.isActive()) {
                this.stopSpectating();
            } else {
                Entity targetedEntity = mc.targetedEntity;
                if (targetedEntity != null && targetedEntity != mc.player) {
                    this.startSpectating(targetedEntity);
                } else {
                    ChatUtil.addChatMessage("§7Look at an entity or specify a nick: §f.spec <nick>");
                }
            }
        }
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (RegionLoader.validate()) {
            ChatUtil.addChatMessage("§7Target lost, camera returned");
            this.terrainWasLoaded = true;
        } else if (RegionLoader.isActive()) {
            boolean terrainLoaded = RegionLoader.isTerrainLoaded(RegionLoader.getTarget());
            if (terrainLoaded != this.terrainWasLoaded) {
                ChatUtil.addChatMessage(
                    terrainLoaded
                        ? "§aTerrain around the target has loaded"
                        : "§eTerrain around the target is not loaded, the server does not send those chunks"
                );
                this.terrainWasLoaded = terrainLoaded;
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        RegionLoader.reset();
        this.terrainWasLoaded = true;
    }

    @Override
    public List<String> getSuggestions(String text) {
        String text2 = text.toLowerCase(Locale.ROOT);
        Stream<String> stream = mc.world == null
            ? Stream.<String>empty()
            : mc.world.getPlayers().stream().filter(player -> player != mc.player).map(player2 -> player2.getName().getString());
        return Stream.concat(stream, SUBCOMMANDS.stream())
            .filter(text3 -> text3.toLowerCase(Locale.ROOT).startsWith(text2))
            .distinct()
            .collect(Collectors.toList());
    }

    private void startSpectating(Entity entity) {
        if (entity == mc.player) {
            ChatUtil.addChatMessage("§7No point in possessing yourself");
        } else if (!RegionLoader.start(entity)) {
            ChatUtil.addChatMessage("§cFailed to possess");
        } else {
            this.terrainWasLoaded = RegionLoader.isTerrainLoaded(entity);
            ChatUtil.addChatMessage("§7Possessed §f" + entity.getName().getString() + " §8[" + entity.getId() + "]§7, §f" + (int)Math.sqrt(mc.player.squaredDistanceTo(entity)) + " §7blocks §8| §7terrain: " + this.describeLoadedChunks(entity));
            if (!this.terrainWasLoaded) {
                ChatUtil.addChatMessage("§7The server does not send chunks at that point, they cannot be loaded from the client");
            }
        }
    }

    private String describeLoadedChunks(Entity entity) {
        int chunksInSquare = RegionLoader.chunksInSquare(2);
        int i2 = RegionLoader.loadedChunksAround(entity, 2);
        String text = i2 == chunksInSquare ? "§a" : (i2 == 0 ? "§c" : "§e");
        return text + i2 + "§7/§f" + chunksInSquare + " §7chunks";
    }

    private void printInfo() {
        Entity target = RegionLoader.getTarget();
        if (target == null) {
            ChatUtil.addChatMessage("§7You are not spectating anyone");
        } else {
            ChatUtil.addChatMessage("§7Target: §f" + target.getName().getString() + " §8[" + target.getId() + "]");
            ChatUtil.addChatMessage("§7Distance: §f" + (int)Math.sqrt(mc.player.squaredDistanceTo(target)) + " §8| §7terrain: " + this.describeLoadedChunks(target));
            ChatUtil.addChatMessage("§7Total client-side chunks: §f" + mc.world.getChunkManager().getLoadedChunkCount() + " §8| §7render: §f" + (int)mc.worldRenderer.getViewDistance());
        }
    }

    private void stopSpectating() {
        Entity target = RegionLoader.getTarget();
        RegionLoader.stop();
        ChatUtil.addChatMessage("§7Camera returned" + (target != null ? " from §f" + target.getName().getString() : ""));
    }

    private Entity findTarget(String text) {
        String text2 = text.toLowerCase(Locale.ROOT);

        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player && player.getName().getString().equalsIgnoreCase(text)) {
                return player;
            }
        }

        for (AbstractClientPlayerEntity player2 : mc.world.getPlayers()) {
            if (player2 != mc.player && player2.getName().getString().toLowerCase(Locale.ROOT).startsWith(text2)) {
                return player2;
            }
        }

        try {
            Entity entityById = mc.world.getEntityById(Integer.parseInt(text));
            if (entityById != null && entityById != mc.player) {
                return entityById;
            }
        } catch (NumberFormatException ignored) {
        }

        for (Entity entity : mc.world.getEntities()) {
            if (entity != mc.player && entity.getName().getString().toLowerCase(Locale.ROOT).startsWith(text2)) {
                return entity;
            }
        }

        return null;
    }

    private void cycle(int i) {
        List<Entity> entities = new ArrayList<>(
            mc.world
                .getPlayers()
                .stream()
                .filter(player -> player != mc.player)
                .sorted(Comparator.comparingDouble(player2 -> player2.squaredDistanceTo(mc.player)))
                .collect(Collectors.toList())
        );
        if (entities.isEmpty()) {
            ChatUtil.addChatMessage("§7Nobody nearby");
        } else {
            int i2 = entities.indexOf(RegionLoader.getTarget());
            int i3 = i2 < 0 ? (i > 0 ? 0 : entities.size() - 1) : Math.floorMod(i2 + i, entities.size());
            this.startSpectating(entities.get(i3));
        }
    }
}
