package zelesta.topka.features.module.impl.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector2f;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.BooleanSetting;
import zelesta.topka.features.module.api.settings.impl.DraggableSetting;
import zelesta.topka.features.module.api.settings.impl.SliderSetting;
import zelesta.topka.other.manager.event_impl.EventDisplay;
import zelesta.topka.other.manager.events.orbit.EventHandler;
import zelesta.topka.other.utils.colors.ColorChoice;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.other.Instance;
import zelesta.topka.other.utils.other.ProjectionUtil;
import zelesta.topka.other.utils.render.ItemRender;
import zelesta.topka.other.utils.render.RenderUtil;
import zelesta.topka.other.utils.render.font.Fonts;

@ModuleInfo(
    name = "TNT Timer",
    category = Category.RENDER,
    desc = "TNT fuse countdown"
)
@Environment(EnvType.CLIENT)
public class TNTTimer extends Module {
    private final SliderSetting range = new SliderSetting(this, "Range", 32.0F, 8.0F, 64.0F, 1.0F);
    private final SliderSetting fontSize = new SliderSetting(this, "Font size", 8.0F, 5.0F, 14.0F, 0.5F);
    private final SliderSetting heightOffset = new SliderSetting(this, "Height offset", 0.35F, 0.0F, 2.0F, 0.05F);
    private final BooleanSetting scaleWithDistance = new BooleanSetting(this, "Scale with distance", false);
    private final BooleanSetting background = new BooleanSetting(this, "Background", false);
    private final ColorChoice colorChoice = new ColorChoice(this, "Text color", "Custom text color", -1).defaultTo("Custom");
    private final BooleanSetting colorByTime = new BooleanSetting(this, "Color by time", true);
    private final BooleanSetting showDamage = new BooleanSetting(this, "Show damage", false);
    private final BooleanSetting panel = new BooleanSetting(this, "Panel", false);
    private final BooleanSetting icon = new BooleanSetting(this, "Icon", true).setVisible(() -> this.panel.getValue());
    private final DraggableSetting panelPosition = new DraggableSetting(this, "Panel position", new Vector2f(10.0F, 10.0F))
        .setVisible(() -> this.panel.getValue());

    public static TNTTimer get() {
        return Instance.get(TNTTimer.class);
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.player != null && mc.world != null) {
            List<TntEntity> tntEntities = new ArrayList<>();

            for (TntEntity tntEntity : mc.world
                .getEntitiesByClass(TntEntity.class, mc.player.getBoundingBox().expand(this.range.getValue().floatValue()), tntEntity2 -> true)) {
                double distanceTo = mc.player.getEntityPos().distanceTo(tntEntity.getEntityPos());
                if (!(distanceTo > this.range.getValue().floatValue())) {
                    tntEntities.add(tntEntity);
                }
            }

            if (this.panel.getValue()) {
                this.renderPanel(event, tntEntities);
            }

            for (TntEntity tntEntity3 : tntEntities) {
                int i = Math.max(tntEntity3.getFuse(), 0);
                double distanceTo2 = mc.player.getEntityPos().distanceTo(tntEntity3.getEntityPos());
                Vec3d worldSpaceToScreenSpace = ProjectionUtil.worldSpaceToScreenSpace(
                    tntEntity3.getEntityPos().add(0.0, tntEntity3.getHeight() + this.heightOffset.getValue().doubleValue(), 0.0)
                );
                if (!(worldSpaceToScreenSpace.z <= 0.0) && !(worldSpaceToScreenSpace.z >= 1.0)) {
                    float f = (float)Math.min(1.0, Math.max(0.15, 1.5 - distanceTo2 / this.range.getValue().floatValue()));
                    float fontSize = this.fontSize.getValue();
                    if (this.scaleWithDistance.getValue()) {
                        fontSize *= (float)MathHelper.clamp(6.0 / Math.max(1.0, distanceTo2), 0.45, 1.0);
                    }

                    String text = String.format("%.1fs", i / 20.0);
                    float width = Fonts.sf_bold.getWidth(text, fontSize);
                    float f3 = (float)worldSpaceToScreenSpace.x - width / 2.0F;
                    float f4 = (float)worldSpaceToScreenSpace.y - fontSize;
                    int i2 = this.colorByTime.getValue() && i <= 20
                        ? ColorUtil.getColor(255, 80, 80, (int)(255.0F * f))
                        : ColorUtil.replAlpha(this.colorChoice.get(), f);
                    if (this.background.getValue()) {
                        RenderUtil.Shapes.rect(
                            f3 - 3.0F, f4 - 1.0F, width + 6.0F, fontSize + 2.0F, ColorUtil.getColor(0, 0, 0, (int)(90.0F * f)), 2.5F
                        );
                        Client.get().render2D().flushAll();
                    }

                    Fonts.sf_bold.draw(text, f3, f4, fontSize, i2);
                    if (this.showDamage.getValue()) {
                        double estimateExplosionDamage = this.estimateExplosionDamage(tntEntity3);
                        if (estimateExplosionDamage > 0.0) {
                            boolean flag = mc.player.getHealth() + mc.player.getAbsorptionAmount() < estimateExplosionDamage;
                            String text2 = flag ? "Lethal!" : String.format("%.0f dmg", estimateExplosionDamage);
                            float width2 = Fonts.sf_bold.getWidth(text2, fontSize);
                            int i3 = flag
                                ? ColorUtil.getColor(255, 60, 60, (int)(255.0F * f))
                                : ColorUtil.getColor(255, 200, 90, (int)(255.0F * f));
                            if (this.background.getValue()) {
                                RenderUtil.Shapes.rect(
                                    (float)worldSpaceToScreenSpace.x - width2 / 2.0F - 3.0F,
                                    f4 + fontSize + 2.0F,
                                    width2 + 6.0F,
                                    fontSize + 2.0F,
                                    ColorUtil.getColor(0, 0, 0, (int)(90.0F * f)),
                                    2.5F
                                );
                                Client.get().render2D().flushAll();
                            }

                            Fonts.sf_bold.draw(text2, (float)worldSpaceToScreenSpace.x - width2 / 2.0F, f4 + fontSize + 3.0F, fontSize, i3);
                        }
                    }
                }
            }
        }
    }

    private double estimateExplosionDamage(TntEntity tntEntity) {
        double d = 4.0;
        double d2 = Math.sqrt(mc.player.squaredDistanceTo(tntEntity.getX(), tntEntity.getY(), tntEntity.getZ()));
        if (d2 > d) {
            return 0.0;
        } else {
            Vec3d vec = tntEntity.getEntityPos().add(0.0, 0.0625, 0.0);
            Vec3d eyePos = mc.player.getEyePos();
            Vec3d vec2 = eyePos.subtract(vec);
            double d3 = vec2.length();
            if (d3 == 0.0) {
                d3 = 1.0;
            }

            Vec3d vec3 = vec2.multiply(1.0 / d3);
            int i = 0;
            int i2 = 0;

            for (double value = 0.0; value < d3; value += 0.3) {
                BlockPos ofFloored = BlockPos.ofFloored(vec.add(vec3.multiply(value)));
                if (!mc.world.getBlockState(ofFloored).getCollisionShape(mc.world, ofFloored).isEmpty()) {
                    i++;
                    i2++;
                }
            }

            if (i2 == 0) {
                i2 = 1;
            }

            double d4 = 1.0 - (double)i / i2;
            double d5 = (1.0 - d2 / d) * d4;
            return d5 <= 0.0 ? 0.0 : (d5 * d5 + d5) / 2.0 * 7.0 * d * 2.0 + 1.0;
        }
    }

    private void renderPanel(EventDisplay event, List<TntEntity> tntEntities) {
        if (tntEntities.isEmpty()) {
            this.panelPosition.size.set(0.0F, 0.0F);
        } else {
            float f = 4.0F;
            float f2 = 12.0F;
            float f3 = 9.0F;
            float f4 = this.icon.getValue() ? 16.0F : 0.0F;
            float f5 = 0.0F;
            List<String> texts = new ArrayList<>();

            for (TntEntity tntEntity : tntEntities) {
                int i = Math.max(tntEntity.getFuse(), 0);
                texts.add(String.format("%.1fs", i / 20.0));
            }

            texts.sort(Comparator.comparingDouble(text -> Float.parseFloat(text.substring(0, text.length() - 1))));

            for (String text2 : texts) {
                float width = Fonts.sf_regular.getWidth(text2, f3);
                if (width > f5) {
                    f5 = width;
                }
            }

            float f6 = f4 + (f4 > 0.0F ? 3.0F : 0.0F) + f5 + f * 2.0F;
            float f7 = texts.size() * f2 + f * 2.0F;
            float x = this.panelPosition.position.x;
            float y = this.panelPosition.position.y;
            this.panelPosition.size.set(f6, f7);
            RenderUtil.Shapes.rect(x, y, f6, f7, ColorUtil.getColor(0, 140), 6.0F);
            int i2 = 0;

            for (String text3 : texts) {
                float f8 = y + f + i2 * f2;
                float f9 = x + f;
                if (this.icon.getValue()) {
                    ItemRender.drawItem(new ItemStack(Items.TNT), f9, f8 - 1.0F, 0.625F, 1.0F);
                    f9 += f4 + 3.0F;
                }

                Fonts.sf_regular.draw(text3, f9, f8 + 1.0F, f3, ColorUtil.getColor(255, 255, 255));
                i2++;
            }

            Client.get().render2D().flushAll();
        }
    }
}
