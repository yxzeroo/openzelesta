package zelesta.topka.features.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.packet.c2s.play.UpdateSignC2SPacket;
import net.minecraft.network.packet.s2c.play.SignEditorOpenS2CPacket;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "AutoSign",
    desc = "Auto-fills placed signs",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoSign extends Module {
    private static final int MAX_LINE_LENGTH = 90;
    private final StringSetting line1 = new StringSetting(this, "Line 1", "");
    private final StringSetting line2 = new StringSetting(this, "Line 2", "");
    private final StringSetting line3 = new StringSetting(this, "Line 3", "");
    private final StringSetting line4 = new StringSetting(this, "Line 4", "");

    public static AutoSign get() {
        return Instance.get(AutoSign.class);
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend()) {
            if (event.getPacket() instanceof SignEditorOpenS2CPacket signEditorOpenS2CPacket) {
                String[] strings = new String[]{
                    this.truncateLine(this.line1.getValue()),
                    this.truncateLine(this.line2.getValue()),
                    this.truncateLine(this.line3.getValue()),
                    this.truncateLine(this.line4.getValue())
                };
                if (!strings[0].isEmpty() || !strings[1].isEmpty() || !strings[2].isEmpty() || !strings[3].isEmpty()) {
                    event.cancel();
                    mc.execute(
                        () -> {
                            if (this.isEnabled() && mc.player != null && mc.player.networkHandler != null) {
                                mc.player
                                    .networkHandler
                                    .sendPacket(new UpdateSignC2SPacket(signEditorOpenS2CPacket.getPos(), signEditorOpenS2CPacket.isFront(), strings[0], strings[1], strings[2], strings[3]));
                            }
                        }
                    );
                }
            }
        }
    }

    private String truncateLine(String text) {
        return text.length() <= 90 ? text : text.substring(0, 90);
    }
}
