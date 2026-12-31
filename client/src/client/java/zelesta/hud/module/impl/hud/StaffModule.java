package zelesta.hud.module.impl.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Identifier;
import zelesta.hud.hud.Anchor;
import zelesta.hud.hud.HudContext;
import zelesta.hud.hud.HudElement;
import zelesta.hud.hud.PieceLayout;
import zelesta.hud.hud.PieceSize;
import zelesta.hud.hud.ZelestaHud;

@Environment(EnvType.CLIENT)
public final class StaffModule extends HudElement {
    private static final float MIN_WIDTH = 106.0F;
    private final PieceLayout pieceLayout;
    private static final List<String> STAFF_KEYWORDS = List.of(
        "admin",
        "mod",
        "owner",
        "helper",
        "staff",
        "support",
        "dev",
        "head",
        "админ",
        "модер",
        "хелп",
        "владел",
        "основател",
        "куратор",
        "стаж",
        "разраб",
        "ютуб"
    );
    private List<Entry> cachedEntries = List.of();
    private long lastScanMillis = 0L;

    public StaffModule() {
        super("staff", false, Anchor.TOP_RIGHT, -8.0F, 8.0F);
        this.pieceLayout = this.pieces()
            .header(PieceLayout.HeaderSide.TOP)
            .icon(PieceLayout.Side.LEFT)
            .swap()
            .merge(PieceLayout.Separator.NONE)
            .mergeRow()
            .mergeHeader()
            .reorderRows()
            .build();
    }

    @Override
    public int icon() {
        return 57814;
    }

    @Override
    protected boolean drawsBackground() {
        return false;
    }

    private static boolean isStaffName(String text) {
        String text2 = text.toLowerCase(Locale.ROOT);

        for (String text3 : STAFF_KEYWORDS) {
            if (text2.contains(text3)) {
                return true;
            }
        }

        return false;
    }

    private List<Entry> collectStaff(HudContext hudContext) {
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastScanMillis < 350L) {
            return this.cachedEntries;
        } else {
            this.lastScanMillis = currentTimeMillis;
            MinecraftClient client = MinecraftClient.getInstance();
            List<Entry> entries = new ArrayList<>();
            if (client.getNetworkHandler() != null) {
                for (PlayerListEntry playerListEntry : client.getNetworkHandler().getPlayerList()) {
                    String name = playerListEntry.getProfile().name();
                    if (name != null && !name.isEmpty()) {
                        boolean isStaffName2 = isStaffName(name);
                        if (!isStaffName2 && playerListEntry.getDisplayName() != null) {
                            isStaffName2 = isStaffName(playerListEntry.getDisplayName().getString());
                        }

                        Team scoreboardTeam = playerListEntry.getScoreboardTeam();
                        if (!isStaffName2 && scoreboardTeam != null) {
                            isStaffName2 = isStaffName(scoreboardTeam.getPrefix().getString()) || isStaffName(scoreboardTeam.getSuffix().getString());
                        }

                        if (isStaffName2) {
                            Identifier texturePath = playerListEntry.getSkinTextures().body().texturePath();
                            entries.add(new Entry(name, texturePath));
                        }
                    }
                }
            }

            if (entries.isEmpty() && hudContext != null && hudContext.preview) {
                Identifier skin = client.player != null ? client.player.getSkin().body().texturePath() : DefaultSkinHelper.getTexture();
                entries.add(new Entry("Admin", skin));
                entries.add(new Entry("Moderator", DefaultSkinHelper.getTexture()));
            }

            this.cachedEntries = entries;
            return entries;
        }
    }

    private List<List<ZelestaHud.Cell>> buildRows(List<Entry> entries) {
        List<List<ZelestaHud.Cell>> helper5s = new ArrayList<>();
        int chipFill = ZelestaHud.chipFill();
        int txtColor = ZelestaHud.txtColor();

        for (Entry entry : this.sortByRowOrder(entries)) {
            ZelestaHud.Cell iconCell = ZelestaHud.iconCell(ZelestaHud.Icon.playerSkin(entry.skin()));
            ZelestaHud.Cell helper = new ZelestaHud.Cell();
            helper.fill = chipFill;
            helper.text = ZelestaHud.clip(entry.name(), 11);
            helper.fontSize = 15.0F;
            helper.fit = true;
            if (this.pieceLayout.joinedLeft(1, 2)) {
                helper.padL = 1.0F;
            }

            if (this.pieceLayout.joinedRight(1, 2)) {
                helper.padR = 1.0F;
            }

            helper.color = txtColor;
            helper5s.add(List.of(iconCell, helper));
        }

        return helper5s;
    }

    private List<Entry> sortByRowOrder(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : entries) {
            texts.add(entry.name());
        }

        List<Entry> entries2 = new ArrayList<>(entries.size());

        for (String text : this.pieceLayout.rowOrder(texts)) {
            for (Entry entry2 : entries) {
                if (entry2.name().equals(text)) {
                    entries2.add(entry2);
                    break;
                }
            }
        }

        return entries2;
    }

    private List<String> orderedNames(List<Entry> entries) {
        List<String> texts = new ArrayList<>(entries.size());

        for (Entry entry : this.sortByRowOrder(entries)) {
            texts.add(entry.name());
        }

        return texts;
    }

    @Override
    protected boolean hasEnoughInfo(HudContext hudContext) {
        return hudContext != null && hudContext.preview || !this.collectStaff(hudContext).isEmpty();
    }

    @Override
    protected PieceSize measure(HudContext hudContext) {
        List<Entry> staff = this.collectStaff(hudContext);
        return !staff.isEmpty() || hudContext != null && hudContext.preview
            ? ZelestaHud.panel(
                null, hudContext, 0.0F, 0.0F, "Staff", 57814, this.buildRows(staff), this.orderedNames(staff), MIN_WIDTH, this.pieceLayout
            )
            : new PieceSize(0.0F, 0.0F);
    }

    @Override
    protected void render(HudContext hudContext, float f, float f2) {
        List<Entry> staff = this.collectStaff(hudContext);
        if (!staff.isEmpty() || hudContext != null && hudContext.preview) {
            ZelestaHud.panel(
                hudContext.penalizedPathLength,
                hudContext,
                0.0F,
                0.0F,
                "Staff",
                57814,
                this.buildRows(staff),
                this.orderedNames(staff),
                MIN_WIDTH,
                this.pieceLayout
            );
        }
    }

    @Environment(EnvType.CLIENT)
    private record Entry(String name, Identifier skin) {
    }
}
