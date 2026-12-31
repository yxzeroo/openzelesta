package zelesta.hud.module.impl.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.Attachable;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceSize;

@Environment(EnvType.CLIENT)
public final class WatermarkPartModule extends HudElement implements Attachable {
    private final WatermarkModule watermarkModule;
    private final String itemKey;

    public WatermarkPartModule(WatermarkModule watermarkModule, String itemKey) {
        super(idFor(itemKey), false, Anchor.TOP_LEFT, 8.0F, 38.0F);
        this.watermarkModule = watermarkModule;
        this.itemKey = itemKey;
    }

    static String idFor(String text) {
        return "watermark_" + text;
    }

    String itemKey() {
        return this.itemKey;
    }

    @Override
    public int icon() {
        return WatermarkModule.builtInIcon(this.itemKey);
    }

    @Override
    public int dockIcon() {
        return this.icon();
    }

    @Override
    public String dockText(HudContext hudContext) {
        return this.watermarkModule.itemText(hudContext, this.itemKey);
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        return new PieceSize(this.watermarkModule.chipWidth(hudContext, this.itemKey), 22.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        this.watermarkModule.drawChip(hudContext, this.itemKey, f);
    }
}
