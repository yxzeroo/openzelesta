package zelesta.topka.features.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.Vec3d;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.ButtonSetting;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.features.module.impl.render.waypoints.WaypointStore;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.theme.ThemeProvider;
import zelesta.topka.other.utils.colors.ColorFormatter;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.math.ChatUtil;
import zelesta.topka.other.utils.math.MathUtil;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Waypoints",
    desc = "Saved world markers",
    category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Waypoints extends Module {
    public final ModeSetting scope = new ModeSetting(this, "Scope", "Server", "Dimension", "All");
    public final SliderSetting maxDistance = new SliderSetting(this, "Max Distance", 512.0F, 64.0F, 2048.0F, 16.0F);
    public final BooleanSetting connector = new BooleanSetting(this, "Connector Line", true);
    public final ButtonSetting addHere = new ButtonSetting(this, "Add Here", this::addWaypointHere);
    private long enabledAtMs;

    @Override
    protected void onEnable() {
        super.onEnable();
        this.enabledAtMs = System.currentTimeMillis();
    }

    private void addWaypointHere() {
        if (mc.player != null && mc.world != null) {
            Vec3d entityPos = mc.player.getEntityPos();
            String text = mc.getCurrentServerEntry() == null ? "" : mc.getCurrentServerEntry().address;
            String toString = mc.world.getRegistryKey().getValue().toString();
            String name = "Point " + (WaypointStore.size() + 1);
            WaypointStore.put(name, entityPos, ColorUtil.getClientColor1(1), text, toString);
            ChatUtil.addChatMessage("§aWaypoint added: §f" + name + " §7(" + (int)entityPos.x + ", " + (int)entityPos.y + ", " + (int)entityPos.z + ")");
        }
    }

    public boolean shows(WaypointStore.StoredWaypoint entry) {
        if (this.scope.is("All")) {
            return true;
        } else if (entry.server().isEmpty() && entry.dim().isEmpty()) {
            return true;
        } else {
            String text = mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
            String text2 = mc.getCurrentServerEntry() == null ? "" : mc.getCurrentServerEntry().address;
            return !entry.server().isEmpty() && !entry.server().equalsIgnoreCase(text2)
                ? false
                : entry.dim().isEmpty() || entry.dim().equalsIgnoreCase(text);
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && mc.world != null && !WaypointStore.isEmpty()) {
            if (!mc.options.hudHidden) {
                ClientFont sf_medium = Fonts.sf_medium;
                float f = 8.0F;
                float f2 = Math.min(this.maxDistance.getValue(), (float)Math.max(64, mc.options.getViewDistance().getValue() * 16 - 16));
                Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
                long l = System.currentTimeMillis() - this.enabledAtMs;
                float f3 = MathUtil.clamp((float)(l / 280.0), 0.0F, 1.0F);

                for (WaypointStore.StoredWaypoint entry : WaypointStore.all()) {
                    if (this.shows(entry)) {
                        float distanceTo = (float)cameraPos.distanceTo(entry.pos());
                        if (!(distanceTo > f2)) {
                            Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(entry.pos());
                            if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                                int i = entry.color() == 0 ? ColorUtil.getClientColor1(1) : entry.color();
                                String text = entry.name()
                                    + " "
                                    + ColorFormatter.getColor(ThemeProvider.getDarkTextColor(1.0F))
                                    + (int)distanceTo
                                    + "m";
                                float f5 = sf_medium.getWidth(text, f) + 16.0F;
                                float f6 = 14.0F;
                                float f7 = (float)worldSpaceToScreenSpace.x - f5 / 2.0F;
                                float f8 = (float)worldSpaceToScreenSpace.y - f6 - 10.0F;
                                RenderUtil.Blur.blur(f7, f8, f5, f6, 1.0F * f3, 4.0F, ColorUtil.getRectColor(1.0F));
                                RenderUtil.Shapes.outline(f7, f8, f5, f6, 0.5F, ThemeProvider.getOutlineColor(1.0F), 4.0F);
                                RenderUtil.Shapes.rect(f7 + 4.0F, f8 + f6 / 2.0F - 2.0F, 4.0F, 4.0F, i, 1.5F);
                                sf_medium.drawCentered(text, f7 + (f5 + 8.0F) / 2.0F, f8 + 1.8F, f, ThemeProvider.getTextColor(1.0F));
                                if (this.connector.getValue()) {
                                    RenderUtil.Shapes.rect((float)worldSpaceToScreenSpace.x - 0.5F, f8 + f6, 1.0F, 6.0F, i & -2130706433, 0.5F);
                                }

                                RenderUtil.Shapes.rect((float)worldSpaceToScreenSpace.x - 1.5F, (float)worldSpaceToScreenSpace.y - 1.5F, 3.0F, 3.0F, i, 1.5F);
                            }
                        }
                    }
                }
            }
        }
    }
}
