package zelesta.topka.features.module.impl.player;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import org.joml.Vector4d;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.MultiBooleanSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.event_impl.EventUpdate;
import zelesta.topka.other.manager.event_impl.WorldLoadEvent;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.other.UseCooldown;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.ClientFont;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "Use World Tracker",
    desc = "Player item cooldowns",
    category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class UseWorldTracker extends Module {
    private static final float FONT_SIZE = 6.0F;
    private static final float TEXT_PADDING = 3.5F;
    private static final float ENTRY_SPACING = 4.0F;
    private static final float BAR_HEIGHT = 12.0F;
    public final MultiBooleanSetting items = new MultiBooleanSetting(
        this,
        "Items",
        new BooleanSetting(UseCooldown.Consumable.NOTCH.label, true),
        new BooleanSetting(UseCooldown.Consumable.GAPPLE.label, true),
        new BooleanSetting(UseCooldown.Consumable.HEAL.label, true),
        new BooleanSetting(UseCooldown.Consumable.NAUSEA.label, true),
        new BooleanSetting(UseCooldown.Consumable.CHORUS.label, true),
        new BooleanSetting(UseCooldown.Consumable.KELP.label, false),
        new BooleanSetting(UseCooldown.Consumable.SCRAP.label, false)
    );
    public final BooleanSetting names = new BooleanSetting(this, "Names", true);
    public final BooleanSetting background = new BooleanSetting(this, "Background", true);
    public final BooleanSetting blur = new BooleanSetting(this, "Background blur", true).setVisible(() -> this.background.getValue());
    public final BooleanSetting debug = new BooleanSetting(this, "Detect logs", false)
        .onAction(() -> UseCooldown.debug = get().debug.getValue());

    public static UseWorldTracker get() {
        return Instance.get(UseWorldTracker.class);
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        UseCooldown.tick(event);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        UseCooldown.clear();
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.world != null && mc.player != null) {
            float partialTicks = event.getPartialTicks();

            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player && player.isAlive() && !UseCooldown.of(player.getUuid()).isEmpty()) {
                    Vector4d vector4D = ProjectionUtil.getVector4D(player, partialTicks);
                    if (!ProjectionUtil.cantSee(vector4D)) {
                        float f = (float)((vector4D.x + vector4D.z) * 0.5);
                        float f2 = (float)vector4D.y - 14.0F;
                        this.render(event.getDrawContext(), player, f, f2);
                    }
                }
            }
        }
    }

    @Override
    protected void onDisable() {
        UseCooldown.debug = false;
    }

    @Override
    protected void onEnable() {
        UseCooldown.debug = this.debug.getValue();
    }

    public void render(DrawContext context, PlayerEntity player, float f, float f2) {
        if (this.isEnabled()) {
            List<UseCooldown.Consumable> type2s = new ArrayList<>();

            for (UseCooldown.Consumable type : UseCooldown.of(player.getUuid()).keySet()) {
                if (this.items.getValue(type.label)) {
                    type2s.add(type);
                }
            }

            if (!type2s.isEmpty()) {
                ClientFont sf_regular = Fonts.sf_regular;
                List<String> texts = new ArrayList<>();
                List<String> texts2 = new ArrayList<>();
                float f3 = 3.0F;

                for (UseCooldown.Consumable type22 : type2s) {
                    String text = this.names.getValue() ? type22.label + " " : "";
                    String text2 = UseCooldown.format(UseCooldown.remaining(player.getUuid(), type22));
                    texts.add(text);
                    texts2.add(text2);
                    f3 += sf_regular.getWidth(text, 6.0F) + sf_regular.getWidth(text2, 6.0F) + 4.0F;
                }

                float f4 = f - f3 / 2.0F;
                float f5 = f2 - 12.0F - 2.0F;
                if (this.background.getValue() && this.blur.getValue()) {
                    RenderUtil.Blur.blur(f4, f5, f3, 12.0F, 1.0F, 4.0F, ColorUtil.multAlpha(ColorUtil.getColor(0), 0.2F));
                } else if (this.background.getValue()) {
                    RenderUtil.Shapes.rect(f4, f5, f3, 12.0F, ColorUtil.multAlpha(ColorUtil.getColor(0), 0.4F), 4.0F);
                }

                Client.get().render2D().flushAll();
                float f6 = f4 + TEXT_PADDING;
                float f7 = f5 + 6.0F - 3.65F;

                for (int i = 0; i < type2s.size(); i++) {
                    String text3 = texts.get(i);
                    String text4 = texts2.get(i);
                    if (!text3.isEmpty()) {
                        sf_regular.draw(text3, f6, f7, 6.0F, ColorUtil.getColor(220));
                        f6 += sf_regular.getWidth(text3, 6.0F);
                    }

                    sf_regular.draw(text4, f6, f7, 6.0F, ColorUtil.client());
                    f6 += sf_regular.getWidth(text4, 6.0F) + 4.0F;
                }
            }
        }
    }
}
