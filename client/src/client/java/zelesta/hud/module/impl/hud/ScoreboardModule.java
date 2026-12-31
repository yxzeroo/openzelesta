package zelesta.hud.module.impl.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.render.font.RichText;
import zelesta.hud.render.font.SdfFont;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
public final class ScoreboardModule extends HudElement {
    private static final float MIN_WIDTH = 96.0F;
    private static final float SIDE_PADDING = 8.0F;
    private static final float TOP_PADDING = 6.0F;
    private static final float LINE_HEIGHT = 11.0F;
    private static final float TITLE_HEIGHT = 15.0F;
    private static final float LINE_FONT_SIZE = 11.5F;
    private static final float TITLE_FONT_SIZE = 12.5F;
    private static final float SCORE_GAP = 8.0F;
    private static final Comparator<ScoreboardEntry> SCORE_ORDER = Comparator.comparing(ScoreboardEntry::value)
        .reversed()
        .thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER);

    public ScoreboardModule() {
        super("scoreboard", false, Anchor.RIGHT, -8.0F, 0.0F);
    }

    @Override
    public int icon() {
        return 57606;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private ScoreboardObjective sidebarObjective(MinecraftClient client) {
        return !Removals.hides("Scoreboard") && client.world != null && client.world.getScoreboard() != null
            ? client.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR)
            : null;
    }

    private List<Entry> getLines(Scoreboard scoreboard, ScoreboardObjective objective) {
        NumberFormat numberFormatOr = objective.getNumberFormatOr(StyledNumberFormat.RED);
        List<Entry> entries = new ArrayList<>();

        for (ScoreboardEntry scoreboardEntry : scoreboard.getScoreboardEntries(objective)
            .stream()
            .filter(scoreboardEntry2 -> !scoreboardEntry2.hidden())
            .sorted(SCORE_ORDER)
            .limit(15L)
            .toList()) {
            Team scoreHolderTeam = scoreboard.getScoreHolderTeam(scoreboardEntry.owner());
            MutableText name = Team.decorateName(scoreHolderTeam, scoreboardEntry.name());
            boolean flag = scoreboardEntry.numberFormatOverride() == null && objective.getNumberFormat() == null;
            entries.add(new Entry(name, flag ? null : scoreboardEntry.formatted(numberFormatOr)));
        }

        return entries;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return this.sidebarObjective(MinecraftClient.getInstance()) != null;
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        return this.layOut(hudContext, false);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        this.layOut(hudContext, true);
    }

    private PieceSize layOut(HudContext hudContext, boolean flag) {
        MinecraftClient client = MinecraftClient.getInstance();
        ScoreboardObjective scoreboardObjective = this.sidebarObjective(client);
        SdfFont textRenderer = hudContext.medium != null ? hudContext.medium : hudContext.regular;
        SdfFont textRenderer2 = hudContext.semibold != null ? hudContext.semibold : textRenderer;
        if (scoreboardObjective != null && textRenderer != null) {
            Text displayName = scoreboardObjective.getDisplayName();
            List<Entry> lines = this.getLines(scoreboardObjective.getScoreboard(), scoreboardObjective);
            float f = styled(hudContext, textRenderer2, displayName, 0.0F, 0.0F, TITLE_FONT_SIZE, true, false);
            float f2 = f;

            for (Entry line : lines) {
                float f3 = styled(hudContext, textRenderer, line.name(), 0.0F, 0.0F, LINE_FONT_SIZE, false, false);
                if (line.score() != null) {
                    f3 += 8.0F + styled(hudContext, textRenderer, line.score(), 0.0F, 0.0F, LINE_FONT_SIZE, false, false);
                }

                f2 = Math.max(f2, f3);
            }

            float getWidth = Math.max(96.0F, (float)Math.ceil(f2 + 16.0F));
            float getHeight = 27.0F + lines.size() * 11.0F;
            if (!flag) {
                return new PieceSize(getWidth, getHeight);
            } else {
                hudContext.background(0.0F, 0.0F, getWidth, getHeight);
                float f4 = TOP_PADDING;
                float f5 = 11.8125F;
                styled(hudContext, textRenderer2, displayName, (getWidth - f) / 2.0F, textRenderer2.centeredBaseline(f4 + 7.5F, f5), TITLE_FONT_SIZE, true, true);
                f4 += TITLE_HEIGHT;

                for (Entry line2 : lines) {
                    float f6 = textRenderer.centeredBaseline(f4 + 5.5F, 10.8675F);
                    styled(hudContext, textRenderer, line2.name(), 8.0F, f6, LINE_FONT_SIZE, false, true);
                    if (line2.score() != null) {
                        float f7 = styled(hudContext, textRenderer, line2.score(), 0.0F, 0.0F, LINE_FONT_SIZE, false, false);
                        styled(hudContext, textRenderer, line2.score(), getWidth - 8.0F - f7, f6, LINE_FONT_SIZE, false, true);
                    }

                    f4 += 11.0F;
                }

                return new PieceSize(getWidth, getHeight);
            }
        } else {
            return new PieceSize(96.0F, 20.0F);
        }
    }

    private static float styled(
        HudContext hudContext, SdfFont textRenderer, Text text, float f, float f2, float f3, boolean flag, boolean flag2
    ) {
        return RichText.draw(
            flag2 ? hudContext.penalizedPathLength : null,
            textRenderer,
            text,
            f,
            f2,
            f3 * 0.945F,
            hudContext.getName,
            hudContext.getAlpha,
            i -> ensureReadable(i),
            flag,
            (text2, f4, i2) -> hudContext.textAtBaseline(textRenderer, text2, f4, f2, f3, i2)
        );
    }

    private static int ensureReadable(int i) {
        int i2 = i >> 16 & 0xFF;
        int i3 = i >> 8 & 0xFF;
        int i4 = i & 0xFF;
        float f = (0.2126F * i2 + 0.7152F * i3 + 0.0722F * i4) / 255.0F;
        return f < 0.2F ? ArgbUtil.lerp(i, -1, 0.2F - f) : i;
    }

    @Environment(EnvType.CLIENT)
    private record Entry(Text name, Text score) {
    }
}
