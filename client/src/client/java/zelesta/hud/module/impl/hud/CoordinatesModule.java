package zelesta.hud.module.impl.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.Attachable;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.setting.BooleanSetting;

@Environment(EnvType.CLIENT)
public final class CoordinatesModule extends HudElement implements Attachable {
    private final BooleanSetting showIcon = this.add(new BooleanSetting("show_icon", true));
    private final PieceLayout pieceLayout;
    private int lastX = Integer.MIN_VALUE;
    private int lastY = Integer.MIN_VALUE;
    private int lastZ = Integer.MIN_VALUE;
    private String cachedText = "211, 62, 137";

    public CoordinatesModule() {
        super("coordinates", false, Anchor.TOP_LEFT, 8.0F, 54.0F);
        this.pieceLayout = this.pieces().icon(PieceLayout.Side.LEFT).build();
    }

    @Override
    public int icon() {
        return 57617;
    }

    @Override
    public int dockIcon() {
        return 57617;
    }

    @Override
    public String dockText(HudContext hudContext) {
        return this.coordinatesText();
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private String coordinatesText() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) {
            return "211, 62, 137";
        } else {
            int lastX = (int)Math.floor(player.getX());
            int lastY = (int)Math.floor(player.getY());
            int lastZ = (int)Math.floor(player.getZ());
            if (lastX != this.lastX || lastY != this.lastY || lastZ != this.lastZ) {
                this.lastX = lastX;
                this.lastY = lastY;
                this.lastZ = lastZ;
                this.cachedText = lastX + ", " + lastY + ", " + lastZ;
            }

            return this.cachedText;
        }
    }

    private ZelestaHud.Cell buildCell(float f) {
        float f2 = this.showIcon.isOn() ? 18.0F : 0.0F;
        ZelestaHud.Cell helper = new ZelestaHud.Cell();
        helper.x = 0.0F;
        helper.y = 0.0F;
        helper.height = 20.0F;
        helper.radius = 8.0F;
        helper.fill = -16777216;
        helper.text = this.coordinatesText();
        helper.color = -1250062;
        helper.padL = 6.0F + f2 * (1.0F - f);
        helper.padR = 6.0F + f2 * f;
        helper.fontSize = 15.0F;
        return helper;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        return ZelestaHud.el(null, hudContext, this.buildCell(0.0F));
    }

    @Override
    protected void render(HudContext hudContext, float w, float f) {
        float f2 = hudContext.animate("coords:side", this.pieceLayout.iconRight() ? 1.0F : 0.0F, 0.34, 0.9);
        ZelestaHud.Cell cell = this.buildCell(f2);
        cell.width = w;
        ZelestaHud.el(hudContext.penalizedPathLength, hudContext, cell);
        if (this.showIcon.isOn()) {
            float f3 = 6.0F + (w - 12.0F - 12.0F) * f2;
            ZelestaHud.ico(
                hudContext.penalizedPathLength, hudContext, ZelestaHud.Icon.lucide(57617, 12.0F, ZelestaHud.A()), f3, f / 2.0F, 12.0F
            );
            this.pieceLayout.piece(hudContext, "icon", f3 - 3.0F, 0.0F, 18.0F, f);
        }
    }
}
