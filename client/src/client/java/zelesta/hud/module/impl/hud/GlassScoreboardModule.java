package zelesta.hud.module.impl.hud;

import java.util.Comparator;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import zelesta.hud.glass.HudGlass;
import zelesta.hud.hud.ZelestaHud;
import zelesta.hud.module.HudCategory;
import zelesta.hud.module.HudModule;
import zelesta.hud.render.Backdrop;
import zelesta.hud.render.LiquidGlass;
import zelesta.hud.render.ShapeBatch;
import zelesta.hud.render.Theme;
import zelesta.hud.render.style.Corners;
import zelesta.hud.render.style.GlassStyle;
import zelesta.hud.render.style.Paint;
import zelesta.hud.render.style.Shadow;
import zelesta.hud.setting.BooleanSetting;
import zelesta.hud.util.ArgbUtil;
import zelesta.topka.features.module.impl.render.Removals;

@Environment(EnvType.CLIENT)
public final class GlassScoreboardModule extends HudModule {
    private static final Comparator<ScoreboardEntry> SCORE_ORDER = Comparator.comparing(ScoreboardEntry::value)
        .reversed()
        .thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER);
    private static final float FONT_SIZE = 10.0F;
    private final BooleanSetting numbers = this.add(new BooleanSetting("numbers", true));

    public GlassScoreboardModule() {
        super("glass_scoreboard", HudCategory.HUD, false);
    }

    @Override
    public int icon() {
        return 58463;
    }

    public void render(DrawContext context, ScoreboardObjective objective) {
        if (!Removals.hides("Scoreboard")) {
            Scoreboard scoreboard = objective.getScoreboard();
            NumberFormat numberFormatOr = objective.getNumberFormatOr(StyledNumberFormat.YELLOW);
            List<Entry> entries = scoreboard.getScoreboardEntries(objective)
                .stream()
                .filter(scoreboardEntry -> !scoreboardEntry.hidden())
                .sorted(SCORE_ORDER)
                .limit(15L)
                .map(scoreboardEntry2 -> {
                    Team scoreHolderTeam = scoreboard.getScoreHolderTeam(scoreboardEntry2.owner());
                    MutableText name = Team.decorateName(scoreHolderTeam, scoreboardEntry2.name());
                    MutableText score = scoreboardEntry2.formatted(numberFormatOr);
                    boolean flag = scoreboardEntry2.numberFormatOverride() == null && objective.getNumberFormat() == null;
                    return new Entry(name, score, this.numbers.isOn() && !flag ? textWidth(score) : 0);
                })
                .toList();
            Text displayName = objective.getDisplayName();
            int i = (int)Math.ceil(ZelestaHud.styledTitle(null, displayName, 0.0F, 0.0F, 10.0F, -1));
            int textWidth2 = textWidth(Text.literal(": "));
            int i3 = i;

            for (Entry entry : entries) {
                i3 = Math.max(i3, textWidth(entry.name()) + (entry.scoreWidth() > 0 ? textWidth2 + entry.scoreWidth() : 0));
            }

            int i4 = entries.size();
            int b = 10;
            int i5 = context.getScaledWindowHeight() / 2 + i4 * b / 3;
            int i6 = context.getScaledWindowWidth() - 6;
            int i7 = i6 - i3;
            int i8 = i5 - i4 * b;
            float f = i7 - 6;
            float f2 = i8 - b - 8;
            float f3 = i3 + 12;
            float f4 = i5 - f2 + 5.0F;
            if (ZelestaHud.isLiquidGlass()) {
                HudGlass.request(context, f, f2, f3, f4, Corners.round(8.0F));
            } else {
                Backdrop.handleEvents();
                GlassStyle glassStyle = Theme.glass().copy();
                glassStyle.tint = Paint.solid(-1710223340);
                Corners corners = Corners.themed(11.0F);
                ShapeBatch.shadow(context, f, f2 + 2.0F, f3, f4, corners, new Shadow(1157627904, 9.0F, 0.0F, 0.0F, 3.0F), 1.0F);
                LiquidGlass.renderPreparedDraws(context, f, f2, f3, f4, corners, glassStyle, 1.0F);
            }

            int accent = Theme.accent();
            ShapeBatch.fill(
                context,
                f + 8.0F,
                i8 - 3.5F,
                f3 - 16.0F,
                0.8F,
                Corners.NONE,
                ArgbUtil.withAlpha(accent, 0),
                ArgbUtil.withAlpha(accent, 192),
                ArgbUtil.withAlpha(accent, 192),
                ArgbUtil.withAlpha(accent, 0),
                1.0F
            );
            ZelestaHud.styledTitle(context, displayName, i7 + (i3 - i) / 2.0F, (f2 + i8 - 3.5F) / 2.0F, 10.0F, -1);

            for (int j = 0; j < i4; j++) {
                Entry entry2 = entries.get(j);
                int i9 = i5 - (i4 - j) * b;
                ZelestaHud.styledText(context, entry2.name(), i7, i9 + b / 2.0F, 10.0F, -1);
                if (entry2.scoreWidth() > 0) {
                    ZelestaHud.styledText(context, entry2.score(), i6 - entry2.scoreWidth(), i9 + b / 2.0F, 10.0F, -1);
                }
            }
        }
    }

    private static int textWidth(Text text) {
        return (int)Math.ceil(ZelestaHud.styledText(null, text, 0.0F, 0.0F, 10.0F, -1));
    }

    @Environment(EnvType.CLIENT)
    private record Entry(Text name, Text score, int scoreWidth) {
    }
}
