package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import zelesta.hud.module.impl.hud.CarDashModule;
import zelesta.hud.music.NowPlaying;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BindSetting;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.cars.CompositeHelper;
import zelesta.topka.features.module.impl.render.cars.EngineSound;
import zelesta.topka.features.module.impl.render.cars.NamesHelper;
import zelesta.topka.features.module.impl.render.cars.SpecHelper;
import zelesta.topka.other.manager.event_impl.EventKey;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Realistic Cars",
    desc = "Drivable cars & bikes",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public final class RealisticCars extends Module {
    private static boolean renderHookRegistered;
    private final BindSetting summonKey = new BindSetting(this, "Summon key", 82, false);
    private final BindSetting boardOrLeaveKey = new BindSetting(this, "Board or leave key", 86, false);
    private final BindSetting actionKey = new BindSetting(this, "Action key", 71, false);
    private final BindSetting hornKey = new BindSetting(this, "Horn key", 72, false);
    private final BindSetting shiftUpKey = new BindSetting(this, "Shift up key", 61, false);
    private final BindSetting shiftDownKey = new BindSetting(this, "Shift down key", 45, false);
    private final ModeSetting ride = new ModeSetting(this, "Ride", NamesHelper.names().toArray(new String[0]));
    private final SliderSetting carScale = new SliderSetting(this, "Car scale", 1.05F, 0.85F, 1.25F, 0.01F);
    private final BooleanSetting customPaint = new BooleanSetting(this, "Custom paint", false);
    private final ColorSetting paint = new ColorSetting(this, "Paint", -4802880).setVisible(this.customPaint::getValue);
    private final ColorSetting cabinLight = new ColorSetting(this, "Cabin light", -5465116);
    private final BooleanSetting lights = new BooleanSetting(this, "Lights", true);
    private final BooleanSetting exhaustAndEffects = new BooleanSetting(this, "Exhaust and effects", true);
    private final ModeSetting renderQuality = new ModeSetting(this, "Render quality", "Quality", "Performance");
    private final BooleanSetting progressiveThrottle = new BooleanSetting(this, "Progressive throttle", true);
    private final SliderSetting takeOffTime = new SliderSetting(this, "Take-off time", 2.0F, 0.6F, 4.0F, 0.1F)
        .setVisible(this.progressiveThrottle::getValue);
    private final ModeSetting gearbox = new ModeSetting(this, "Gearbox", "Auto", "Manual");
    private final BooleanSetting firstPersonOnEntry = new BooleanSetting(this, "First person on entry", true);
    private final SliderSetting cameraDistance = new SliderSetting(this, "Camera distance", 6.0F, 4.0F, 8.0F, 0.25F);
    private final BooleanSetting boardingPrompt = new BooleanSetting(this, "Boarding prompt", true);
    private final BooleanSetting rideSounds = new BooleanSetting(this, "Ride sounds", true);
    private final SliderSetting rideVolume = new SliderSetting(this, "Ride volume", 0.4F, 0.0F, 1.0F, 0.05F)
        .setVisible(this.rideSounds::getValue);
    private final BooleanSetting mediaTrack = new BooleanSetting(this, "Media Track", false);

    public RealisticCars() {
        if (!renderHookRegistered) {
            renderHookRegistered = true;
            WorldRenderEvents.BEFORE_TRANSLUCENT.register(CompositeHelper::render);
        }
    }

    public static RealisticCars get() {
        return Instance.get(RealisticCars.class);
    }

    public float carScale() {
        return this.carScale.getValue();
    }

    public static HudData dash(float f) {
        RealisticCars realisticCars = get();
        if (realisticCars != null && realisticCars.isEnabled() && SpecHelper.mounted()) {
            String track = null;
            if (realisticCars.mediaTrack.getValue()) {
                NowPlaying.Track nowPlaying = NowPlaying.selection(NowPlaying.Source.ANY);
                if (nowPlaying.present()) {
                    track = nowPlaying.message();
                }
            }

            int dashboardGear = SpecHelper.dashboardGear();
            String gear = dashboardGear < 0 ? "R" : (dashboardGear == 0 ? "N" : Integer.toString(dashboardGear));
            return new HudData(SpecHelper.speedKmh(f), Math.clamp(SpecHelper.rpm(f), 0.0F, 1.0F), gear, track);
        } else {
            return null;
        }
    }

    @Override
    public void onEnable() {
        super.onEnable();
        CarDashModule.sync(true);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        SpecHelper.clear();
        EngineSound.stop();
        CarDashModule.sync(false);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        SpecHelper.clear();
        CarDashModule.sync(true);
    }

    @EventHandler
    public void onTick(EventTick event) {
        SpecHelper.tick(MinecraftClient.getInstance());
    }

    @EventHandler
    public void onKey(EventKey event) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (SpecHelper.controlsAvailable(client)) {
            int i = event.getKey();
            if (i != -1) {
                if (i != this.boardOrLeaveKey.getValue() || i == this.summonKey.getValue() && !SpecHelper.mounted() && !SpecHelper.canEnter()) {
                    if (i == this.summonKey.getValue()) {
                        SpecHelper.keyAction();
                    } else if (i == this.actionKey.getValue()) {
                        SpecHelper.action();
                    } else if (i == this.hornKey.getValue()) {
                        SpecHelper.horn();
                    } else if (i == this.shiftUpKey.getValue()) {
                        SpecHelper.shift(1);
                    } else if (i == this.shiftDownKey.getValue()) {
                        SpecHelper.shift(-1);
                    }
                } else {
                    SpecHelper.boardAction();
                }
            }
        }
    }

    public String style() {
        return this.ride.getValue();
    }

    public void nextStyle() {
        int i = (this.ride.values.indexOf(this.ride.getValue()) + 1) % this.ride.values.size();
        this.ride.set(this.ride.values.get(i));
    }

    public int paintArgb(NamesHelper.Spec spec) {
        return this.customPaint.getValue() ? this.paint.getValue() | 0xFF000000 : spec.paints().getFirst().color();
    }

    public int cabinLightArgb() {
        return this.cabinLight.getValue() | 0xFF000000;
    }

    public int boardKey() {
        return this.boardOrLeaveKey.getValue();
    }

    public boolean lights() {
        return this.lights.getValue();
    }

    public boolean particles() {
        return this.exhaustAndEffects.getValue();
    }

    public boolean performance() {
        return this.renderQuality.getValue().equals("Performance");
    }

    public boolean smoothThrottle() {
        return this.progressiveThrottle.getValue();
    }

    public float acceleration() {
        return this.takeOffTime.getValue();
    }

    public boolean manualGearbox() {
        return this.gearbox.getValue().equals("Manual");
    }

    public void manualGearbox(boolean flag2) {
        this.gearbox.set(flag2 ? "Manual" : "Auto");
    }

    public boolean autoCamera() {
        return this.firstPersonOnEntry.getValue();
    }

    public float cameraDistance() {
        return this.cameraDistance.getValue();
    }

    public boolean hud() {
        return this.boardingPrompt.getValue();
    }

    public boolean sounds() {
        return this.rideSounds.getValue();
    }

    public float volume() {
        return this.rideVolume.getValue();
    }

    @Environment(EnvType.CLIENT)
    public record HudData(float kmh, float rpm, String gear, String track) {
    }
}
