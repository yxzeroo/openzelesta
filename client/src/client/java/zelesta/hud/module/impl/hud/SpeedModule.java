package zelesta.hud.module.impl.hud;

import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;

@Environment(EnvType.CLIENT)
public final class SpeedModule extends HudElement {
    private static final float PANEL_WIDTH = 106.0F;
    private static final int HISTORY_SIZE = 64;
    private final float[] speedHistory = new float[64];
    private final float[] orderedSpeeds = new float[64];
    private int historyIndex = 0;
    private float averageSpeed = 0.0F;
    private float displayedSpeed = 0.0F;
    private double lastX = 0.0;
    private double lastZ = 0.0;
    private boolean hasLastPosition = false;
    private final PieceLayout pieceLayout;
    private final float[] speedSamples = new float[10];
    private int sampleIndex = 0;

    public SpeedModule() {
        super("speed", false, Anchor.TOP_RIGHT, -8.0F, 234.0F);
        this.pieceLayout = this.pieces()
            .header(PieceLayout.HeaderSide.BOTTOM)
            .icon(PieceLayout.Side.RIGHT)
            .merge()
            .mergeHeader()
            .build();

        for (int i = 0; i < 64; i++) {
            this.speedHistory[i] = 0.1F;
        }
    }

    @Override
    public int icon() {
        return 57776;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    @Override
    public void onTick() {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            this.hasLastPosition = false;
        } else {
            if (!this.hasLastPosition) {
                this.lastX = player.getX();
                this.lastZ = player.getZ();
                this.hasLastPosition = true;
            }

            double d = Math.hypot(player.getX() - this.lastX, player.getZ() - this.lastZ) * 20.0;
            this.lastX = player.getX();
            this.lastZ = player.getZ();
            this.speedSamples[this.sampleIndex++ % this.speedSamples.length] = d < 150.0 ? (float)d : 0.0F;
            float f = 0.0F;

            for (float speedSample : this.speedSamples) {
                f += speedSample;
            }

            this.averageSpeed = f / this.speedSamples.length;
            this.displayedSpeed = this.averageSpeed;
            this.speedHistory[this.historyIndex % 64] = Math.max(0.05F, this.displayedSpeed);
            this.historyIndex++;
        }
    }

    private float headerGap() {
        return this.pieceLayout.merged() ? 0.0F : 4.0F;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        return new PieceSize(106.0F, this.pieceLayout.headerHidden() ? 20.0F : 20.0F + this.headerGap() + 34.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        String text = String.format(Locale.ROOT, "%.1f BPS", this.displayedSpeed);
        boolean merged = this.pieceLayout.merged();
        boolean headerMerged = this.pieceLayout.headerMerged();
        boolean flag2 = !this.pieceLayout.headerHidden();
        boolean flag3 = flag2 && !this.pieceLayout.headerBottom();
        float f3 = hudContext.animate("speed:gap", this.headerGap(), 0.34, 0.9);
        float f4 = flag2 ? 20.0F + f3 + 34.0F : 20.0F;
        float y = hudContext.animate("speed:textY", flag3 ? 34.0F + f3 : 0.0F, 0.34, 0.9);
        float f5 = hudContext.animate("speed:graphY", flag3 ? 0.0F : 20.0F + f3, 0.34, 0.9);
        if (merged) {
            ZelestaHud.drawHudGlass(hudContext, 0.0F, 0.0F, 106.0F, f4, 8.0F);
            ZelestaHud.rr(hudContext.penalizedPathLength, 0.0F, 0.0F, 106.0F, f4, 8.0F, ZelestaHud.tileFill());
        } else if (headerMerged) {
            ZelestaHud.drawHudGlass(hudContext, 0.0F, y, 106.0F, 20.0F, 8.0F);
            ZelestaHud.rr(hudContext.penalizedPathLength, 0.0F, y, 106.0F, 20.0F, 8.0F, ZelestaHud.tileFill());
        }

        boolean iconRight = this.pieceLayout.iconRight();
        float f6 = hudContext.animate("speed:side", iconRight ? 1.0F : 0.0F, 0.34, 0.9);
        float f7 = hudContext.animate("speed:split", headerMerged ? 0.0F : 1.0F, 0.34, 0.9);
        float f8 = 4.0F * f7;
        float f9 = 22.0F;
        float w = f9 + (20.0F - f9) * f7;
        float width = 106.0F - w - f8;
        float x2 = (106.0F - w) * f6;
        float x3 = (w + f8) * (1.0F - f6);
        float f10 = Math.clamp(f6, 0.0F, 1.0F);
        float f11 = (float)Math.sin(Math.PI * f10);
        float f12 = ZelestaHud.measureText(hudContext, text, 15.0F, true);
        float f13 = width - 6.0F - f12;
        float getAlpha = hudContext.getAlpha;
        ZelestaHud.Cell helper = new ZelestaHud.Cell();
        helper.x = x3;
        helper.y = y;
        helper.width = width;
        helper.height = 20.0F;
        helper.fill = headerMerged ? 0 : -16777216;
        helper.text = text;
        helper.fontSize = 15.0F;
        helper.bold = true;
        helper.color = -1250062;
        helper.align = 0;
        helper.padL = f13 + (6.0F - f13) * f6;
        helper.padR = 0.0F;
        ZelestaHud.el(hudContext.penalizedPathLength, hudContext, helper);
        if (!headerMerged) {
            ZelestaHud.Cell helper52 = new ZelestaHud.Cell();
            helper52.x = x2;
            helper52.y = y;
            helper52.width = w;
            helper52.height = 20.0F;
            helper52.fill = -16777216;
            helper52.fillAlpha = 1.0F - 0.55F * f11;
            ZelestaHud.el(hudContext.penalizedPathLength, hudContext, helper52);
        }

        float f14 = x2 + w / 2.0F;
        hudContext.getAlpha = getAlpha * (1.0F - 0.85F * f11);
        hudContext.icon(57776, f14, y + 10.0F, 12.0F * (1.0F - 0.45F * f11), ZelestaHud.A());
        hudContext.getAlpha = getAlpha;
        this.pieceLayout.piece(hudContext, "icon", x2, y, w, 20.0F);
        this.pieceLayout.piece(hudContext, "body", x3, y, width, 20.0F);
        float f15 = iconRight ? x3 + width : x2 + w;
        this.pieceLayout.piece(hudContext, "sep:header", f15 + f8 / 2.0F - 4.0F, y, 8.0F, 20.0F);
        if (flag2) {
            float tickProgress = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);

            for (int i = 0; i < 64; i++) {
                this.orderedSpeeds[i] = this.speedHistory[(this.historyIndex + i) % 64];
            }

            for (int j = 0; j < 4; j++) {
                float f16 = this.orderedSpeeds[0];
                float f17 = this.orderedSpeeds[0];

                for (int k = 0; k < 64; k++) {
                    float f18 = this.orderedSpeeds[k];
                    float f19 = this.orderedSpeeds[Math.min(k + 1, 63)];
                    float f20 = this.orderedSpeeds[Math.min(k + 2, 63)];
                    this.orderedSpeeds[k] = (f16 + 4.0F * f17 + 6.0F * f18 + 4.0F * f19 + f20) / 16.0F;
                    f16 = f17;
                    f17 = f18;
                }
            }

            if (!merged) {
                ZelestaHud.drawHudGlass(hudContext, 0.0F, f5, 106.0F, 34.0F, 8.0F);
                ZelestaHud.rr(hudContext.penalizedPathLength, 0.0F, f5, 106.0F, 34.0F, 8.0F, ZelestaHud.tileFill());
            }

            ZelestaHud.graph(
                hudContext.penalizedPathLength, 0.0F, f5, 106.0F, 34.0F, merged ? 0.0F : f5, merged ? f4 : 34.0F, this.orderedSpeeds, tickProgress
            );
            this.pieceLayout.piece(hudContext, "header", 0.0F, f5, 106.0F, 34.0F);
            float f21 = flag3 ? f5 + 34.0F : y + 20.0F;
            this.pieceLayout.piece(hudContext, "sep:graph", 26.5F, f21 + f3 / 2.0F - 4.0F, 53.0F, 8.0F);
        }
    }
}
