package zelesta.topka.features.module.impl.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.util.BufferAllocator;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.features.module.impl.utils.cave.CaveHighlights;
import zelesta.topka.features.module.impl.utils.cave.CavePalette;
import zelesta.topka.features.module.impl.utils.cave.CaveRuntime;
import zelesta.topka.other.manager.event_impl.ClientBlockChangeEvent;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Cave Analyzer",
    desc = "Seed cave & tunnel ESP",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public final class CaveAnalyzer extends Module {
    public final BooleanSetting light = new BooleanSetting(this, "Cave Light", true);
    public final ModeSetting source = new ModeSetting(this, "Caves From", "Seed", "Loaded Chunks").setVisible(this.light::getValue);
    public final StringSetting seed = new StringSetting(this, "World Seed", "6608149111735331168").setVisible(this::usesSeed);
    public final SliderSetting range = new SliderSetting(this, "Range (chunks)", 12.0F, 3.0F, 30.0F, 1.0F).setVisible(this.light::getValue);
    public final SliderSetting below = new SliderSetting(this, "From Y", 48.0F, -48.0F, 64.0F, 1.0F).setVisible(this.light::getValue);
    public final SliderSetting above = new SliderSetting(this, "Down To Y", -64.0F, -64.0F, 48.0F, 1.0F).setVisible(this.light::getValue);
    public final BooleanSetting tunnels = new BooleanSetting(this, "Drill Tunnels", true);
    public final BooleanSetting narrow = new BooleanSetting(this, "Narrow Tunnels", false).setVisible(this.tunnels::getValue);
    public final BooleanSetting rooms = new BooleanSetting(this, "Dug Rooms", true);
    public final SliderSetting shortest = new SliderSetting(this, "Shortest Tunnel", 12.0F, 8.0F, 80.0F, 1.0F)
        .setVisible(this.tunnels::getValue);
    public final BooleanSetting alerts = new BooleanSetting(this, "Alerts", true).setVisible(this::findsDugStructures);
    public final BooleanSetting toast = new BooleanSetting(this, "Notifications", true);
    public final BooleanSetting sound = new BooleanSetting(this, "Sound Alert", true).setVisible(this::findsDugStructures);
    public final BooleanSetting log = new BooleanSetting(this, "Log to File", true).setVisible(this::findsDugStructures);
    public final ColorSetting dug = new ColorSetting(this, "Dug Color", -15253).setVisible(this::findsDugStructures);
    public final ModeSetting labels = new ModeSetting(this, "Labels", "When You Look", "Always", "Off");
    public final SliderSetting smallest = new SliderSetting(this, "Smallest Cave", 4.0F, 1.0F, 7.0F, 1.0F)
        .setVisible(() -> !this.labels.is("Off"));
    public final SliderSetting most = new SliderSetting(this, "Labels At Once", 4.0F, 1.0F, 12.0F, 1.0F)
        .setVisible(() -> !this.labels.is("Off"));
    public final BooleanSetting nearest = new BooleanSetting(this, "Nearest Big Cave", true).setVisible(() -> !this.labels.is("Off"));
    public final ModeSetting colours = new ModeSetting(this, "Colours", CavePalette.NAMES);
    public final BooleanSetting behind = new BooleanSetting(this, "Only Behind Rock", true);
    public final SliderSetting strength = new SliderSetting(this, "Strength", 0.6F, 0.15F, 1.0F, 0.05F);
    public final SliderSetting size = new SliderSetting(this, "Size", 1.0F, 0.5F, 2.0F, 0.05F);
    public final SliderSetting maxBoxes = new SliderSetting(this, "Max Boxes", 3000.0F, 500.0F, 12000.0F, 250.0F);
    private final BufferAllocator bufferAllocator = new BufferAllocator(262144);

    public CaveAnalyzer() {
        new ButtonSetting(
            this, "Save last waypoint", () -> FindReporter.saveWaypoint("Dug tunnel", CaveRuntime.lastFinding(), this.dug.getValue())
        );
        new ButtonSetting(this, "Open caves.txt", () -> FindReporter.openLog("caves.txt"));
        ClientChunkEvents.CHUNK_LOAD.register((clientWorld, worldChunk) -> {
            if (this.isEnabled() && clientWorld == mc.world) {
                CaveRuntime.chunkLoaded(worldChunk);
            }
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((clientWorld2, worldChunk2) -> {
            if (clientWorld2 == mc.world) {
                CaveRuntime.chunkUnloaded(worldChunk2);
            }
        });
    }

    public static CaveAnalyzer get() {
        return Instance.get(CaveAnalyzer.class);
    }

    private boolean usesSeed() {
        return this.source.is("Seed") || this.findsDugStructures();
    }

    private boolean findsDugStructures() {
        return this.tunnels.getValue() || this.rooms.getValue();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        CaveRuntime.stop();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        CaveRuntime.stop();
    }

    @EventHandler
    public void onTick(EventTick event) {
        CaveRuntime.tick(this);
    }

    @EventHandler
    public void onBlockChange(ClientBlockChangeEvent event) {
        CaveRuntime.blockChanged(event.pos);
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        CaveRuntime.draw(event, this.bufferAllocator, this);
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        CaveHighlights.render(this);
    }
}
