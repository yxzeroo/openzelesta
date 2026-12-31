package zelesta.hud.module.impl.hud;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.setting.ActionSetting;
import zelesta.hud.util.ArgbUtil;

@Environment(EnvType.CLIENT)
public final class StopwatchModule extends InfoModule {
    private long startedMillis = -1L;
    private long accumulatedMillis;

    public StopwatchModule() {
        super("stopwatch", Anchor.BOTTOM_RIGHT, -6.0F, -92.0F, false);
        this.add(new ActionSetting("reset", 57910, this::reset));
    }

    @Override
    public int icon() {
        return 57824;
    }

    @Override
    protected int valueIcon() {
        return this.isStarted() ? 57660 : 57646;
    }

    private boolean isStarted() {
        return this.startedMillis >= 0L;
    }

    public boolean isRunning() {
        return this.isEnabled() && this.isStarted();
    }

    public String delayMs() {
        long l = this.accumulatedMillis + (this.isStarted() ? System.currentTimeMillis() - this.startedMillis : 0L);
        return String.format(Locale.ROOT, "%02d:%02d.%d", l / 60000L, l / 1000L % 60L, l / 100L % 10L);
    }

    @Override
    public void onKeyBind() {
        if (!this.isEnabled()) {
            this.setState(true);
        }

        if (this.isStarted()) {
            this.accumulatedMillis = this.accumulatedMillis + (System.currentTimeMillis() - this.startedMillis);
            this.startedMillis = -1L;
        } else {
            this.startedMillis = System.currentTimeMillis();
        }
    }

    private void reset() {
        this.accumulatedMillis = 0L;
        this.startedMillis = this.isStarted() ? System.currentTimeMillis() : -1L;
    }

    @Override
    protected String value(HudContext hudContext) {
        return this.delayMs();
    }

    @Override
    protected int tint(HudContext hudContext) {
        return this.isStarted() ? hudContext.accent() : ArgbUtil.fade(hudContext.getName, 0.6F);
    }
}
