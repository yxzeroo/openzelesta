package zelesta.topka.features.module.impl.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.other.manager.event_impl.TextReplaceEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Coords Mask",
    category = Category.OTHER,
    desc = "Hides F3 coordinates"
)
@Environment(EnvType.CLIENT)
public class CoordsMask extends Module {
    public final BooleanSetting targeted = new BooleanSetting(this, "Hide targeted info", true);

    public static CoordsMask get() {
        return Instance.get(CoordsMask.class);
    }

    @EventHandler
    public void onText(TextReplaceEvent event) {
        String text = event.getText();
        if (text == null) {
            return;
        }

        if (text.startsWith("XYZ:")) {
            event.setText("XYZ: *** / *** / ***");
        } else if (text.startsWith("Block:")) {
            event.setText("Block: *** *** ***");
        } else if (text.startsWith("Chunk:")) {
            event.setText("Chunk: *** *** ***");
        } else if (this.targeted.getValue() && text.startsWith("Targeted Block:")) {
            event.setText("Targeted Block: ***, ***, ***");
        } else if (this.targeted.getValue() && text.startsWith("Targeted Fluid:")) {
            event.setText("Targeted Fluid: ***, ***, ***");
        }
    }
}
