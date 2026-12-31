package zelesta.topka.features.module.impl.render;

import java.time.LocalTime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Ambience",
    desc = "Time & weather look",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Ambience extends Module {
    public final ModeSetting weather = new ModeSetting(this, "Weather", "Default", "Clear", "Rain", "Snow", "Thunder");
    public final BooleanSetting changeTime = new BooleanSetting(this, "Change time", true);
    public final ModeSetting timeMode = new ModeSetting(
            this, "Time mode", "Slider", "Dawn", "Morning", "Day", "Evening", "Sunset", "Night", "Real time"
        )
        .setVisible(() -> this.changeTime.getValue());
    public final SliderSetting customTime = new SliderSetting(this, "Custom time", 12.0F, 0.0F, 24.0F, 0.5F)
        .setVisible(() -> this.changeTime.getValue() && this.timeMode.is("Slider"));
    private static final int SECONDS_PER_DAY = 86400;

    public static Ambience get() {
        return Instance.get(Ambience.class);
    }

    public long getTicks() {
        return switch (this.timeMode.getValue()) {
            case "Sunset" -> 13000L;
            case "Morning" -> 1000L;
            case "Day" -> 6000L;
            case "Dawn" -> 23000L;
            case "Night" -> 18000L;
            case "Evening" -> 12000L;
            case "Real time" -> this.realTimeOfDayTicks();
            default -> (long)(this.customTime.getValue() * 1000.0F);
        };
    }

    private long realTimeOfDayTicks() {
        LocalTime now = LocalTime.now();
        int i = now.getHour() * 3600 + now.getMinute() * 60 + now.getSecond();
        int i2 = (i - 21600) % SECONDS_PER_DAY;
        if (i2 < 0) {
            i2 += SECONDS_PER_DAY;
        }

        return (long)(i2 / 86400.0 * 24000.0);
    }
}
