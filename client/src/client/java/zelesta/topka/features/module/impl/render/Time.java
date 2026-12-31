package zelesta.topka.features.module.impl.render;

import java.time.LocalTime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Time",
    desc = "World time control",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Time extends Module {
    public final ModeSetting mode = new ModeSetting(
        this, "Mode", "Slider", "Dawn", "Morning", "Day", "Evening", "Sunset", "Night", "Real time"
    );
    public final SliderSetting time = new SliderSetting(this, "Time", 12.0F, 0.0F, 24.0F, 0.5F).setVisible(() -> this.mode.is("Slider"));
    private static final int SECONDS_PER_DAY = 86400;

    public static Time get() {
        return Instance.get(Time.class);
    }

    public long getTicks() {
        return switch (this.mode.getValue()) {
            case "Sunset" -> 13000L;
            case "Morning" -> 1000L;
            case "Day" -> 6000L;
            case "Dawn" -> 23000L;
            case "Night" -> 18000L;
            case "Evening" -> 12000L;
            case "Real time" -> this.realTimeTicks();
            default -> (long)(this.time.getValue() * 1000.0F);
        };
    }

    private long realTimeTicks() {
        LocalTime now = LocalTime.now();
        int i = now.getHour() * 3600 + now.getMinute() * 60 + now.getSecond();
        int i2 = (i - 21600) % SECONDS_PER_DAY;
        if (i2 < 0) {
            i2 += SECONDS_PER_DAY;
        }

        return (long)(i2 / 86400.0 * 24000.0);
    }
}
