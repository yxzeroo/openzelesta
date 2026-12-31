package zelesta.topka.other.screen.clickgui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import zelesta.engine.Client;
import zelesta.topka.other.friend.FriendManager;
import zelesta.topka.other.utils.other.GuiSounds;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;
import zelesta.topka.other.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
final class FriendsPage extends FramePage {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final float TABS_HEIGHT = 18.0F;
    private static final float PLAYER_ROW_HEIGHT = 21.0F;
    private static final float MIN_CELL_WIDTH = 108.0F;
    private final Field field = new Field(16);
    private List<Entry> friends = List.of();
    private List<Entry> serverOthers = List.of();
    private List<Entry> shownFriends = List.of();
    private List<Entry> shownOthers = List.of();
    private String query = "";
    private long nextRefreshMillis;
    private long tabSwitchNanos;
    private String selectedName;
    private boolean tabChosen;
    private boolean onServerTab;

    @Override
    String title() {
        return "Friends";
    }

    @Override
    String icon() {
        return "F";
    }

    private FriendManager friendManagerInternal() {
        return Client.get().friendManager();
    }

    @Override
    void opened() {
        super.opened();
        this.field.set("");
        this.query = "";
        this.refresh();
        if (!this.tabChosen) {
            this.onServerTab = this.friends.isEmpty() && !this.serverOthers.isEmpty();
        }
    }

    private void refresh() {
        this.nextRefreshMillis = System.currentTimeMillis() + 1000L;
        this.friends = this.friendManagerInternal()
            .getFriends()
            .stream()
            .map(name -> new Entry(name, PlayerHeads.online(name)))
            .sorted(
                Comparator.<Entry>comparingInt(entry -> entry.entry() == null ? 1 : 0)
                    .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER)
            )
            .toList();
        this.serverOthers = this.serverPlayers();
        this.applyFilter();
        if (this.selectedName == null) {
            this.selectedName = !this.friends.isEmpty() ? this.friends.getFirst().name() : (this.serverOthers.isEmpty() ? null : this.serverOthers.getFirst().name());
        }
    }

    private List<Entry> serverPlayers() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
        if (networkHandler == null) {
            return List.of();
        } else {
            String username = client.getSession().getUsername();
            List<Entry> entries = new ArrayList<>();

            for (PlayerListEntry entry : networkHandler.getPlayerList()) {
                String name = entry.getProfile().name();
                if (name != null
                    && !name.equalsIgnoreCase(username)
                    && USERNAME_PATTERN.matcher(name).matches()
                    && !this.friendManagerInternal().isFriend(name)) {
                    entries.add(new Entry(name, entry));
                }
            }

            entries.sort(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
            return entries;
        }
    }

    private void applyFilter() {
        this.shownFriends = this.matching(this.friends);
        this.shownOthers = this.matching(this.serverOthers);
    }

    private List<Entry> matching(List<Entry> entries) {
        return this.query.isEmpty()
            ? entries
            : entries.stream()
                .filter(entry -> entry.name().toLowerCase(Locale.ROOT).contains(this.query))
                .sorted(Comparator.comparingInt(entry2 -> entry2.name().toLowerCase(Locale.ROOT).startsWith(this.query) ? 0 : 1))
                .toList();
    }

    private static String correctedName(String name) {
        return displayName(new Entry(name, PlayerHeads.online(name)));
    }

    private static String displayName(Entry entry) {
        return entry.entry() == null ? entry.name() : entry.entry().getProfile().name();
    }

    @Override
    protected void draw() {
        if (System.currentTimeMillis() >= this.nextRefreshMillis || this.friends.size() != this.friendManagerInternal().getFriends().size()) {
            this.refresh();
        }

        String query = this.field.text.strip().toLowerCase(Locale.ROOT);
        if (!query.equals(this.query)) {
            this.query = query;
            this.applyFilter();
            this.toTop();
        }

        this.drawHeader();
        FramePalette.panel(this.main, 0.0F, 0.0F, this.scale, this.alpha);
        float f = 4.0F * this.scale;
        Box box = new Box(this.main.x() + f, this.main.y() + f, this.main.w() - f * 2.0F, 18.0F * this.scale);
        this.segmented(
            "people",
            box,
            List.of("Friends  " + this.shownFriends.size(), "On this server  " + this.shownOthers.size()),
            this.onServerTab ? 1 : 0,
            i -> {
                this.onServerTab = i == 1;
                this.tabChosen = true;
                this.tabSwitchNanos = System.nanoTime();
                this.toTop();
            }
        );
        float y = box.bottom() + f;
        this.drawPlayerList(new Box(box.x(), y, box.w(), this.main.bottom() - f - y), this.onServerTab ? this.shownOthers : this.shownFriends);
        this.drawSide();
    }

    private void drawPlayerList(Box beginClip, List<Entry> entries) {
        int i = Math.max(1, (int)(beginClip.w() / (MIN_CELL_WIDTH * this.scale)));
        float f = 2.0F * this.scale;
        float w = (beginClip.w() - f * (i - 1)) / i;
        float h = PLAYER_ROW_HEIGHT * this.scale;
        float offset = this.listOffset(
            new Box(beginClip.x(), beginClip.y(), beginClip.w() - 0.6F * this.scale, beginClip.h()), (entries.size() + i - 1) / i * h
        );
        float f3 = Math.clamp((float)(System.nanoTime() - this.tabSwitchNanos) / 2.2E8F, 0.0F, 1.0F);
        float f4 = 1.0F - (1.0F - f3) * (1.0F - f3) * (1.0F - f3);
        float f5 = (1.0F - f4) * (this.onServerTab ? 14.0F : -14.0F) * this.scale;
        float a = this.alpha;
        this.alpha *= f4;
        this.beginClip(beginClip);
        if (entries.isEmpty()) {
            this.drawEmptyList(new Box(beginClip.x() + f5, beginClip.y(), beginClip.w(), beginClip.h()));
        }

        int i2 = (int)(offset / h) * i;
        int i3 = Math.min(entries.size(), ((int)((offset + beginClip.h()) / h) + 1) * i);

        for (int j = i2; j < i3; j++) {
            this.drawPerson(
                entries.get(j),
                new Box(beginClip.x() + j % i * (w + f) + f5, beginClip.y() + j / i * h - offset, w, h)
            );
        }

        this.endClip();
        this.alpha = a;
    }

    private void drawPerson(Entry entry, Box box) {
        String name = entry.name();
        boolean flag3 = name.equalsIgnoreCase(this.selectedName);
        this.rowFill(name, box, flag3);
        float f = this.hover(name, box);
        float f2 = 13.0F * this.scale;
        float f3 = box.x() + 5.0F * this.scale;
        PlayerHeads.draw(
            name, entry.entry(), f3, box.cy() - f2 / 2.0F, f2, 2.5F * this.scale, this.alpha * (entry.entry() == null ? 0.45F : 1.0F)
        );
        float f4 = f3 + f2 + 6.0F * this.scale;
        float f5 = box.right() - 6.0F * this.scale;
        this.action(box, () -> this.selectPlayer(name));
        if (this.onServerTab) {
            float f6 = Math.max(f, flag3 ? 1.0F : 0.0F);
            Box box2 = new Box(box.right() - 18.0F * this.scale, box.y(), 18.0F * this.scale, box.h());
            if (f6 > 0.02F) {
                IconGlyphs.draw(
                    "#31",
                    box2.cx(),
                    box2.cy(),
                    9.0F * this.scale,
                    FramePalette.tint(FramePalette.mix(-1962934273, -1, this.hovered(box2) ? 1.0F : 0.0F), this.alpha * f6)
                );
                f5 -= 13.0F * this.scale * f6;
            }

            this.action(box2, () -> this.addFriend(name));
        } else {
            String text3 = entry.entry() == null ? "Offline" : entry.entry().getLatency() + " ms";

            FramePalette.right(
                Fonts.sf_regular,
                text3,
                f5,
                box.cy(),
                7.8F * this.scale,
                FramePalette.tint(entry.entry() == null ? 1728053247 : pingColor(entry.entry().getLatency()), this.alpha)
            );
            f5 -= Fonts.sf_regular.getWidth(text3, 7.8F * this.scale) + 4.0F * this.scale;
        }

        int i = entry.entry() == null ? -1962934273 : (flag3 ? -1 : FramePalette.mix(-1107296257, -1, f));
        FramePalette.label(Fonts.sf_medium, displayName(entry), f4, box.cy(), 8.6F * this.scale, f5 - f4, FramePalette.tint(i, this.alpha));
    }

    private void drawEmptyList(Box box) {
        float f = box.y() + box.h() * 0.4F;
        boolean flag3 = MinecraftClient.getInstance().getNetworkHandler() != null;
        String text3;
        if (!this.query.isEmpty()) {
            text3 = "No match for \"" + this.field.text.strip() + "\"";
        } else {
            text3 = !this.onServerTab ? "No friends yet" : (flag3 ? "Nobody else here" : "Not connected");
        }

        String text6 = !this.query.isEmpty()
            ? "Press Enter to add this name as a friend."
            : (
                !this.onServerTab
                    ? "Pick someone on this server or type a name."
                    : (flag3 ? "Other players show up here." : "Join a world to see players.")
            );
        IconGlyphs.draw(this.onServerTab ? "M" : "F", box.cx(), f - 16.0F * this.scale, 12.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
        FramePalette.center(Fonts.sf_medium, text3, box.cx(), f, 8.4F * this.scale, FramePalette.tint(-1107296257, this.alpha));
        FramePalette.center(Fonts.sf_regular, text6, box.cx(), f + 12.0F * this.scale, 7.8F * this.scale, FramePalette.tint(-1962934273, this.alpha));
    }

    private void drawHeader() {
        float w = 15.0F * this.scale;
        Box box = new Box(this.head.right() - w, this.head.cy() - w / 2.0F, w, w);
        Box box2 = new Box(box.x() - 4.0F * this.scale - 128.0F * this.scale, box.y(), 128.0F * this.scale, w);
        this.field(box2, this.field, "Find or add a player", "I", this::submit);
        this.iconButton("add field", box, "#31", this::addTypedFriend);
        this.showStatus(
            new Box(this.side.x() + 10.0F * this.scale, this.side.bottom() - 49.0F * this.scale, this.side.w() - 20.0F * this.scale, 12.0F * this.scale)
        );
    }

    private void drawSide() {
        if (this.selectedName == null) {
            IconGlyphs.draw("F", this.side.cx(), this.side.cy() - 9.0F * this.scale, 12.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
            FramePalette.center(
                Fonts.sf_medium,
                "Pick a player",
                this.side.cx(),
                this.side.cy() + 7.0F * this.scale,
                8.4F * this.scale,
                FramePalette.tint(-1962934273, this.alpha)
            );
        } else {
            String selectedName = this.selectedName;
            boolean friend = this.friendManagerInternal().isFriend(selectedName);
            PlayerListEntry playerListEntry = PlayerHeads.online(selectedName);
            float f = 46.0F * this.scale;
            float f2 = this.side.y() + 20.0F * this.scale;
            FramePalette.card(
                new Box(this.side.cx() - f / 2.0F - 3.0F * this.scale, f2 - 3.0F * this.scale, f + 6.0F * this.scale, f + 6.0F * this.scale),
                1241513984,
                352321535,
                this.scale,
                this.alpha
            );
            PlayerHeads.draw(selectedName, this.side.cx() - f / 2.0F, f2, f, 4.5F * this.scale, this.alpha);
            float w = this.side.w() - 20.0F * this.scale;
            FramePalette.center(
                Fonts.sf_bold,
                Fonts.sf_bold.fit(correctedName(selectedName), 9.0F * this.scale, w),
                this.side.cx(),
                f2 + f + 15.0F * this.scale,
                9.0F * this.scale,
                FramePalette.tint(-1, this.alpha)
            );
            String text4 = friend ? "Friend" : "Not a friend";
            float f3 = f2 + f + 27.0F * this.scale;
            float width = Fonts.sf_regular.getWidth(text4, 7.8F * this.scale);
            if (playerListEntry != null) {
                Draw2D.circle(this.side.cx() - width / 2.0F - 5.0F * this.scale, f3, 2.0F * this.scale, FramePalette.tint(-10826874, this.alpha));
            }

            FramePalette.center(
                Fonts.sf_regular,
                text4,
                this.side.cx() + (playerListEntry != null ? 2.0F * this.scale : 0.0F),
                f3,
                7.8F * this.scale,
                FramePalette.tint(-1962934273, this.alpha)
            );
            float x = this.side.x() + 10.0F * this.scale;
            float y = f3 + 13.0F * this.scale;
            this.sectionLabel("DETAILS", x, y, w);
            y += 6.0F * this.scale;
            this.infoRow("Status", playerListEntry == null ? "Offline" : "Online", new Box(x, y, w, 17.0F * this.scale));
            String text5 = playerListEntry == null ? "-" : playerListEntry.getLatency() + " ms";

            this.infoRow("Ping", text5, new Box(x, y + 17.0F * this.scale, w, 17.0F * this.scale));
            this.infoRow(
                "Game mode",
                playerListEntry != null && playerListEntry.getGameMode() != null ? playerListEntry.getGameMode().getSimpleTranslatableName().getString() : "-",
                new Box(x, y + 34.0F * this.scale, w, 17.0F * this.scale)
            );
            this.infoRow("Distance", playerListEntry == null ? "-" : distanceText(selectedName), new Box(x, y + 51.0F * this.scale, w, 17.0F * this.scale));
            this.infoRow(
                "Server",
                playerListEntry == null ? "-" : serverName(),
                new Box(x, y + 68.0F * this.scale, w, 17.0F * this.scale)
            );
            Box box = new Box(x, y + 92.0F * this.scale, w, 30.0F * this.scale);
            FramePalette.card(box, 1241513984, 352321535, this.scale, this.alpha);
            IconGlyphs.draw("#18", box.x() + 9.0F * this.scale, box.cy(), 8.0F * this.scale, FramePalette.tint(-1962934273, this.alpha));
            FramePalette.label(
                Fonts.sf_regular,
                "Combat modules skip",
                box.x() + 18.0F * this.scale,
                box.cy() - 4.0F * this.scale,
                7.8F * this.scale,
                box.w() - 22.0F * this.scale,
                FramePalette.tint(-1107296257, this.alpha)
            );
            FramePalette.label(
                Fonts.sf_regular,
                "friends on purpose.",
                box.x() + 18.0F * this.scale,
                box.cy() + 4.5F * this.scale,
                7.8F * this.scale,
                box.w() - 22.0F * this.scale,
                FramePalette.tint(-1107296257, this.alpha)
            );
            this.footerLine();
            Box box2 = this.footer(1, 2);
            if (friend) {
                this.button("remove", this.footer(0, 2), "#34", "Remove", Type.DANGER, () -> this.removeFriend(selectedName));
            } else {
                this.button("befriend", this.footer(0, 2), "#31", "Add friend", Type.PRIMARY, () -> this.addFriend(selectedName));
            }

            this.button("copy name", box2, "#1", "Copy name", Type.NORMAL, () -> {
                MinecraftClient.getInstance().keyboard.setClipboard(correctedName(selectedName));
                this.setStatus("Name copied.", false);
            });
        }
    }

    private static int pingColor(int i) {
        if (i < 80) {
            return -10826874;
        } else {
            return i < 180 ? -1522342 : -38045;
        }
    }

    private static String distanceText(String text3) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != null && client.player != null) {
            for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
                if (text3.equalsIgnoreCase(player.getGameProfile().name())) {
                    return Math.round(client.player.distanceTo(player)) + " blocks";
                }
            }

            return "Out of range";
        } else {
            return "-";
        }
    }

    private static String serverName() {
        ServerInfo currentServerEntry = MinecraftClient.getInstance().getCurrentServerEntry();
        return currentServerEntry == null ? "This world" : currentServerEntry.address;
    }

    private void selectPlayer(String selectedName) {
        if (!selectedName.equals(this.selectedName)) {
            this.selectedName = selectedName;
            GuiSounds.button();
        }
    }

    private void submit() {
        List<Entry> entries = this.onServerTab ? this.shownOthers : this.shownFriends;
        boolean flag3 = entries.stream().anyMatch(entry -> entry.name().equalsIgnoreCase(this.query));
        if (!flag3 && !entries.isEmpty()) {
            this.selectPlayer(entries.getFirst().name());
        } else {
            this.addTypedFriend();
        }
    }

    private void addTypedFriend() {
        String selectedName = this.field.text.strip();
        if (!USERNAME_PATTERN.matcher(selectedName).matches()) {
            this.setStatus("Not a valid name.", true);
        } else {
            this.addFriend(selectedName);
        }
    }

    private void addFriend(String selectedName) {
        if (!this.friendManagerInternal().add(selectedName)) {
            this.setStatus("Already a friend.", true);
        } else {
            if (selectedName.equalsIgnoreCase(this.field.text.strip())) {
                this.field.set("");
            }

            this.selectedName = selectedName;
            this.refresh();
            this.setStatus("Friend added.", false);
        }
    }

    private void removeFriend(String statusInternal3) {
        boolean remove = this.friendManagerInternal().remove(statusInternal3);
        this.refresh();
        this.setStatus(remove ? "Friend removed." : "Already removed.", false);
    }

    @Environment(EnvType.CLIENT)
    private record Entry(String name, PlayerListEntry entry) {
    }
}
