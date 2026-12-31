package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ColorSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventPacket;
import zelesta.topka.other.manager.event_impl.EventRender3D;
import zelesta.topka.other.manager.event_impl.EventTick;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.BoxRenderer;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Logout Spots",
    desc = "Marks logout spots",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class LogoutSpots extends Module {
    public final BooleanSetting labels = new BooleanSetting(this, "Labels", true);
    public final BooleanSetting box = new BooleanSetting(this, "Box", true);
    public final BooleanSetting fill = new BooleanSetting(this, "Fill", true).setVisible(this.box::getValue);
    public final BooleanSetting outline = new BooleanSetting(this, "Outline", true).setVisible(this.box::getValue);
    public final BooleanSetting glow = new BooleanSetting(this, "Glow", true).setVisible(this.box::getValue);
    public final SliderSetting glowRadius = new SliderSetting(this, "Glow radius", 0.45F, 0.05F, 1.0F, 0.05F)
        .setVisible(() -> this.box.getValue() && this.glow.getValue());
    public final SliderSetting glowStrength = new SliderSetting(this, "Glow strength", 1.8F, 0.0F, 4.0F, 0.05F)
        .setVisible(() -> this.box.getValue() && this.glow.getValue());
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "Rainbow", "Custom").setVisible(this.box::getValue);
    public final SliderSetting rainbowSpeed = new SliderSetting(this, "Rainbow speed", 1.0F, 0.1F, 4.0F, 0.1F)
        .setVisible(() -> this.box.getValue() && this.colorMode.is("Rainbow"));
    public final ColorSetting customColor = new ColorSetting(this, "Custom color", -1)
        .setVisible(() -> this.box.getValue() && this.colorMode.is("Custom"));
    public final BooleanSetting autoDelete = new BooleanSetting(this, "Auto delete", false);
    public final SliderSetting deleteAfter = new SliderSetting(this, "Delete after", 60.0F, 5.0F, 600.0F, 5.0F)
        .setVisible(this.autoDelete::getValue);
    public final SliderSetting fontSize = new SliderSetting(this, "Font size", 8.0F, 5.0F, 14.0F, 0.5F);
    private final Map<UUID, LogoutSpot> spots = new ConcurrentHashMap<>();
    private final BufferAllocator bufferAllocator = new BufferAllocator(32768);

    public static LogoutSpots get() {
        return Instance.get(LogoutSpots.class);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.spots.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.spots.clear();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world != null && mc.player != null) {
            Iterator<Entry<UUID, LogoutSpot>> iterator = this.spots.entrySet().iterator();

            while (iterator.hasNext()) {
                Entry entry = (Entry)iterator.next();
                if (this.autoDelete.getValue()
                    && (float)(System.currentTimeMillis() - ((LogoutSpot)entry.getValue()).loggedOutAt)
                        > this.deleteAfter.getValue() * 1000.0F) {
                    iterator.remove();
                } else {
                    for (PlayerEntity player : mc.world.getPlayers()) {
                        if (player.getUuid().equals(entry.getKey())) {
                            iterator.remove();
                            break;
                        }
                    }
                }
            }
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() && event.getPacket() instanceof PlayerRemoveS2CPacket playerRemoveS2CPacket) {
            for (UUID profileId : playerRemoveS2CPacket.profileIds()) {
                PlayerEntity player = this.otherPlayerByUuid(profileId);
                if (player != null) {
                    this.spots.put(profileId, new LogoutSpot(player.getName().getString(), player.getEntityPos()));
                }
            }
        }
    }

    private PlayerEntity otherPlayerByUuid(UUID uuid) {
        if (mc.world != null && mc.player != null) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player && player.getUuid().equals(uuid)) {
                    return player;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (this.labels.getValue() && !this.spots.isEmpty()) {
            if (mc.player != null && mc.world != null) {
                float fontSize = this.fontSize.getValue();

                for (LogoutSpot helper : this.spots.values()) {
                    Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(helper.pos.add(0.0, 2.1, 0.0));
                    if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                        String text = "Logout | " + helper.name;
                        float f2 = Fonts.sf_medium.getWidth(text, fontSize) + 8.0F;
                        float f3 = (float)worldSpaceToScreenSpace.x - f2 / 2.0F;
                        float f4 = (float)worldSpaceToScreenSpace.y - fontSize;
                        int i = this.isFriend(helper.name)
                            ? ColorUtil.getColor(40, 120, 40, 150)
                            : ColorUtil.getColor(0, 0, 0, 130);
                        RenderUtil.Shapes.rect(f3, f4, f2, fontSize + 5.0F, i, 2.0F);
                        Fonts.sf_medium.draw(text, f3 + 4.0F, f4 + 2.5F, fontSize, ColorUtil.getColor(255, 255, 255, 255));
                    }
                }
            }
        }
    }

    @EventHandler
    public void onRender(EventRender3D event) {
        if (this.box.getValue() && !this.spots.isEmpty()) {
            if (mc.player != null && mc.world != null) {
                if (this.fill.getValue() || this.outline.getValue()) {
                    int i2 = switch (this.colorMode.getValue()) {
                        case "Rainbow" -> ColorUtil.getGlobalRainbow(this.rainbowSpeed.getValue());
                        case "Custom" -> this.customColor.getValue();
                        default -> ColorUtil.getClientColor1(1);
                    };
                    List<Box> boxs = new ArrayList<>();
                    List<Box> boxs2 = new ArrayList<>();

                    for (LogoutSpot helper : this.spots.values()) {
                        Box box = new Box(
                            helper.pos.x - 0.3, helper.pos.y, helper.pos.z - 0.3, helper.pos.x + 0.3, helper.pos.y + 1.9, helper.pos.z + 0.3
                        );
                        if (this.isFriend(helper.name)) {
                            boxs2.add(box);
                        } else {
                            boxs.add(box);
                        }
                    }

                    BoxRenderer.draw(
                        event,
                        this.bufferAllocator,
                        boxs,
                        i2,
                        this.fill.getValue(),
                        this.outline.getValue(),
                        this.glow.getValue(),
                        this.glowRadius.getValue(),
                        this.glowStrength.getValue(),
                        60,
                        200
                    );
                    if (!boxs2.isEmpty()) {
                        BoxRenderer.draw(
                            event,
                            this.bufferAllocator,
                            boxs2,
                            ColorUtil.getColor(85, 255, 85, 255),
                            this.fill.getValue(),
                            this.outline.getValue(),
                            this.glow.getValue(),
                            this.glowRadius.getValue(),
                            this.glowStrength.getValue(),
                            60,
                            200
                        );
                    }
                }
            }
        }
    }

    private boolean isFriend(String text) {
        return Client.get().friendManager().isFriend(text);
    }

    @Environment(EnvType.CLIENT)
    private static final class LogoutSpot {
        final String name;
        final Vec3d pos;
        final long loggedOutAt;

        LogoutSpot(String name, Vec3d pos) {
            this.name = name;
            this.pos = pos;
            this.loggedOutAt = System.currentTimeMillis();
        }
    }
}
