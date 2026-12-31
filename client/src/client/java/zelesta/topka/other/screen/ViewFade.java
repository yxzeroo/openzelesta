package zelesta.topka.other.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

@Environment(EnvType.CLIENT)
public final class ViewFade {
    private static final float FADE_MILLIS = 420.0F;
    private static final long STAGGER_MILLIS = 26L;
    private static final long MAX_DELAY_MILLIS = 220L;
    private static final Map<ClickableWidget, Long> FADE_STARTS = new WeakHashMap<>();

    private ViewFade() {
    }

    public static void fadeIn(List<? extends Element> bounds) {
        List<ClickableWidget> clickableWidgets = new ArrayList<>();

        for (Element bound : bounds) {
            if (bound instanceof ClickableWidget clickableWidget) {
                clickableWidgets.add(clickableWidget);
            }
        }

        clickableWidgets.sort(Comparator.comparingInt(ClickableWidget::getY).thenComparingInt(ClickableWidget::getX));
        long measuringTimeMs = Util.getMeasuringTimeMs();

        for (int i = 0; i < clickableWidgets.size(); i++) {
            clickableWidgets.get(i).setAlpha(0.0F);
            FADE_STARTS.put(clickableWidgets.get(i), measuringTimeMs + Math.min(MAX_DELAY_MILLIS, i * STAGGER_MILLIS));
        }
    }

    public static void update() {
        if (!FADE_STARTS.isEmpty()) {
            long measuringTimeMs = Util.getMeasuringTimeMs();
            Iterator<Entry<ClickableWidget, Long>> iterator = FADE_STARTS.entrySet().iterator();

            while (iterator.hasNext()) {
                Entry<ClickableWidget, Long> entry = (Entry)iterator.next();
                float f = MathHelper.clamp((float)(measuringTimeMs - entry.getValue()) / FADE_MILLIS, 0.0F, 1.0F);
                entry.getKey().setAlpha(MainMenuScreen.easeOut(f));
                if (f >= 1.0F) {
                    iterator.remove();
                }
            }
        }
    }
}
