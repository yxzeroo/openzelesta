package zelesta.topka.other.screen;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.AddServerScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.DirectConnectScreen;
import net.minecraft.client.gui.screen.world.WorldIcon;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.network.ServerInfo.ServerType;
import net.minecraft.client.network.ServerInfo.Status;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.network.NetworkingBackend;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;

@Environment(EnvType.CLIENT)
final class ServersPage extends CardListPage<ServerInfo> {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/MainMenu");
    private static final int INT_NEG_9508960 = -9508960;
    private static final int INT_NEG_11930 = -11930;
    private static final int INT_NEG_34182 = -34182;
    private static final int MAX_MOTD_LINES = 3;
    private static final float PILL_HEIGHT = 16.0F;
    private static final float PILL_TEXT_SIZE = 8.5F;
    private static final float PILL_PADDING = 12.0F;
    private final Map<ServerInfo, CachedIcon> iconCache = new HashMap<>();
    private final ServerCardText serverCardText = new ServerCardText(this.client.textRenderer, BOLD, 11.5F);
    private final ServerCardText motdText = new ServerCardText(this.client.textRenderer, REGULAR, 9.0F);
    private ServerList serverList;
    private MultiplayerServerListPinger multiplayerServerListPinger;

    ServersPage(MainMenuScreen mainMenu) {
        super(mainMenu, "Multiplayer");
    }

    @Override
    String subtitle() {
        return this.items.size() + (this.items.size() == 1 ? " server" : " servers");
    }

    @Override
    List<CreateAction> headerActions() {
        CreateAction createAction = new CreateAction("Direct connect", this::direct);
        CreateAction createAction2 = new CreateAction("Refresh", this::open);
        return FabricLoader.getInstance().isModLoaded("viafabricplus")
            ? List.of(new CreateAction("ViaFabricPlus", this::openProtocolSelection), createAction, createAction2)
            : List.of(createAction, createAction2);
    }

    @Override
    float cardHeight() {
        return 112.0F;
    }

    @Override
    CreateAction createAction() {
        return new CreateAction("Add server", this::add);
    }

    @Override
    void open() {
        this.close();
        this.multiplayerServerListPinger = new MultiplayerServerListPinger();
        this.serverList = new ServerList(this.client);
        this.serverList.loadFile();
        List<ServerInfo> serverInfos = new ArrayList<>(this.serverList.size());

        for (int i = 0; i < this.serverList.size(); i++) {
            ServerInfo serverInfo = this.serverList.get(i);
            serverInfos.add(serverInfo);
            this.ping(serverInfo, this.multiplayerServerListPinger);
        }

        this.setItems(serverInfos);
    }

    private void ping(ServerInfo serverInfo, MultiplayerServerListPinger multiplayerServerListPinger2) {
        serverInfo.setStatus(Status.PINGING);
        serverInfo.label = ScreenTexts.EMPTY;
        serverInfo.playerCountLabel = ScreenTexts.EMPTY;
        NetworkingBackend backend = NetworkingBackend.remote(this.client.options.shouldUseNativeTransport());
        Util.getDownloadWorkerExecutor().execute(() -> {
            try {
                multiplayerServerListPinger2.add(serverInfo, () -> this.client.execute(this.serverList::saveFile), () -> markPinged(serverInfo), backend);
            } catch (UnknownHostException exception) {
                serverInfo.setStatus(Status.UNREACHABLE);
                serverInfo.label = Text.translatable("multiplayer.status.cannot_resolve");
            } catch (Exception exception2) {
                serverInfo.setStatus(Status.UNREACHABLE);
                serverInfo.label = Text.translatable("multiplayer.status.cannot_connect");
            }
        });
    }

    static void markPinged(ServerInfo serverInfo) {
        serverInfo.setStatus(serverInfo.protocolVersion == SharedConstants.getGameVersion().protocolVersion() ? Status.SUCCESSFUL : Status.INCOMPATIBLE);
    }

    @Override
    void tick() {
        if (this.multiplayerServerListPinger != null) {
            this.multiplayerServerListPinger.tick();
        }
    }

    @Override
    void close() {
        if (this.multiplayerServerListPinger != null) {
            this.multiplayerServerListPinger.cancel();
            this.multiplayerServerListPinger = null;
        }

        this.iconCache.values().forEach(data -> data.icon().destroy());
        this.iconCache.clear();
    }

    void renderCard(DrawContext context, ServerInfo serverInfo, MainMenuScreen.Area area, float f) {
        float f2 = 9.0F;
        float f3 = 42.0F;
        float f4 = area.x() + f2;
        float f5 = area.y() + f2;
        float f6 = f5 + f3 / 2.0F;
        float f7 = area.x() + area.w() / 2.0F;
        float f8 = area.w() - 2.0F * f2;
        WorldIcon worldIcon = this.serverIcon(serverInfo);
        if (worldIcon != null) {
            Draw2D.texture(worldIcon.getTextureId(), f4, f5, f3, f3, 1.0F, 9.0F, MainMenuScreen.fade(-1, f));
        } else {
            Draw2D.rect(f4, f5, f3, f3, MainMenuScreen.fade(352321535, f), 9.0F);
            IconGlyphs.draw("M", f4 + f3 / 2.0F, f6, 20.0F, MainMenuScreen.fade(-1711276033, f));
        }

        int pingColor2 = pingColor(serverInfo);
        float f9 = area.x() + area.w() - f2 - 6.0F;
        float f10 = f6 - 3.0F;
        Draw2D.glow(f9, f10, 6.0F, 6.0F, MainMenuScreen.fade(ColorUtil.replAlpha(pingColor2, 0.5F), f), 3.0F, 6.0F, 0.8F);
        Draw2D.rect(f9, f10, 6.0F, 6.0F, MainMenuScreen.fade(pingColor2, f), 3.0F);
        float f11 = f4 + f3 + 8.0F;
        float f12 = f9 - 8.0F;
        MainMenuScreen.Area settingsOverlayBox = this.menu.settingsOverlayBox();
        MutableText mutableText = Text.literal(serverInfo.name).formatted(Formatting.BOLD);

        for (OrderedText line : this.serverCardText.lines(mutableText, f12 - f11, 1)) {
            this.serverCardText.draw(context, settingsOverlayBox, line, (f11 + f12) / 2.0F, f6, MainMenuScreen.fade(-1, f));
        }

        float f13 = area.y() + area.h() - f2 - 16.0F;
        Object stringVisitable = serverInfo.getStatus() == Status.PINGING ? Text.literal("Pinging...") : serverInfo.label;
        List<OrderedText> orderedTexts = this.motdText.lines((StringVisitable)stringVisitable, f8, MAX_MOTD_LINES);
        boolean flag = serverInfo.getStatus() == Status.UNREACHABLE;
        int i2 = MainMenuScreen.fade(flag ? -38037 : -1711276033, f);
        float f14 = 11.0F;
        float f15 = (f5 + f3 + f13 - (orderedTexts.size() - 1) * f14) / 2.0F;

        for (OrderedText orderedText : orderedTexts) {
            this.motdText.draw(context, settingsOverlayBox, orderedText, f7, f15, i2);
            f15 += f14;
        }

        boolean hasResponded2 = hasResponded(serverInfo);
        String text = hasResponded2 ? serverInfo.ping + " ms" : (serverInfo.getStatus() == Status.PINGING ? "..." : "Offline");
        text = REGULAR.fit(text, 8.5F, f8 - 12.0F);
        if (!text.isEmpty()) {
            float f16 = 5.0F;
            float f17 = REGULAR.getWidth(text, 8.5F) + 12.0F;
            String text2 = hasResponded2 ? REGULAR.fit(serverInfo.playerCountLabel.getString() + " online", 8.5F, f8 - f17 - f16 - 12.0F) : "";
            float f18 = text2.isEmpty() ? 0.0F : REGULAR.getWidth(text2, 8.5F) + 12.0F;
            float f19 = f17 + (text2.isEmpty() ? 0.0F : f16 + f18);
            float f20 = f7 - f19 / 2.0F;
            drawPill(f20, f13, f17, text, pingColor2, f);
            if (!text2.isEmpty()) {
                drawPill(f20 + f17 + f16, f13, f18, text2, -1711276033, f);
            }
        }
    }

    private static void drawPill(float f, float f2, float f3, String text, int i, float f4) {
        Draw2D.rect(f, f2, f3, 16.0F, MainMenuScreen.fade(620756991, f4), 8.0F);
        REGULAR.drawCentered(text, f + f3 / 2.0F, f2 + 8.0F - REGULAR.getInkCenterY(text, 8.5F), 8.5F, MainMenuScreen.fade(i, f4));
    }

    private static boolean hasResponded(ServerInfo serverInfo) {
        return serverInfo.getStatus() == Status.SUCCESSFUL || serverInfo.getStatus() == Status.INCOMPATIBLE;
    }

    private static int pingColor(ServerInfo serverInfo) {
        if (!hasResponded(serverInfo)) {
            return serverInfo.getStatus() == Status.PINGING ? -1996488705 : -34182;
        } else {
            return serverInfo.ping < 80L ? -9508960 : (serverInfo.ping < 200L ? -11930 : -34182);
        }
    }

    private WorldIcon serverIcon(ServerInfo serverInfo) {
        byte[] favicon = serverInfo.getFavicon();
        CachedIcon data = this.iconCache.get(serverInfo);
        if (data != null && data.bytes() == favicon) {
            return data.icon();
        } else {
            if (data != null) {
                data.icon().destroy();
                this.iconCache.remove(serverInfo);
            }

            if (favicon == null) {
                return null;
            } else {
                WorldIcon icon = WorldIcon.forServer(this.client.getTextureManager(), serverInfo.address);

                try {
                    icon.load(NativeImage.read(favicon));
                } catch (IOException exception) {
                    LOGGER.warn("Invalid favicon for server {}", serverInfo.name, exception);
                    icon.destroy();
                    serverInfo.setFavicon(null);
                    return null;
                }

                this.iconCache.put(serverInfo, new CachedIcon(favicon, icon));
                return icon;
            }
        }
    }

    List<CreateAction> itemActions(ServerInfo serverInfo) {
        return List.of(
            new CreateAction("Join", () -> this.activate(serverInfo)),
            new CreateAction("Edit", () -> this.edit(serverInfo)),
            new CreateAction("Delete", () -> this.confirmDelete(serverInfo), true)
        );
    }

    void activate(ServerInfo info) {
        ConnectScreen.connect(this.menu, this.client, ServerAddress.parse(info.address), info, false, null);
    }

    private static ServerInfo newServerInfo() {
        return new ServerInfo(I18n.translate("selectServer.defaultName"), "", ServerType.OTHER);
    }

    private void add() {
        ServerInfo serverInfo = newServerInfo();
        this.client.setScreen(new AddServerScreen(this.menu, Text.translatable("manageServer.add.title"), flag -> {
            if (flag) {
                ServerInfo tryUnhide = this.serverList.tryUnhide(serverInfo.address);
                if (tryUnhide != null) {
                    tryUnhide.copyWithSettingsFrom(serverInfo);
                } else {
                    this.serverList.add(serverInfo, false);
                }

                this.serverList.saveFile();
            }

            this.client.setScreen(this.menu);
        }, serverInfo));
    }

    private void edit(ServerInfo serverInfo) {
        ServerInfo serverInfo2 = new ServerInfo(serverInfo.name, serverInfo.address, ServerType.OTHER);
        serverInfo2.copyWithSettingsFrom(serverInfo);
        this.client.setScreen(new AddServerScreen(this.menu, Text.translatable("manageServer.edit.title"), flag -> {
            if (flag) {
                serverInfo.copyWithSettingsFrom(serverInfo2);
                this.serverList.saveFile();
            }

            this.client.setScreen(this.menu);
        }, serverInfo2));
    }

    private void direct() {
        ServerInfo server = newServerInfo();
        this.client.setScreen(new DirectConnectScreen(this.menu, flag -> {
            if (flag) {
                this.activate(server);
            } else {
                this.client.setScreen(this.menu);
            }
        }, server));
    }

    private void openProtocolSelection() {
        try {
            Method method = Class.forName("com.viaversion.viafabricplus.ViaFabricPlus").getMethod("getImpl");
            Method method2 = method.getReturnType().getMethod("openProtocolSelectionScreen", Screen.class);
            method2.invoke(method.invoke(null), this.menu);
        } catch (LinkageError | ReflectiveOperationException throwable) {
            LOGGER.warn("Could not open ViaFabricPlus protocol selection", throwable);
            this.client
                .setScreen(
                    new NoticeScreen(
                        () -> this.client.setScreen(this.menu),
                        Text.literal("ViaFabricPlus"),
                        Text.literal("Could not open the protocol selector.")
                    )
                );
        }
    }

    private void confirmDelete(ServerInfo serverInfo) {
        this.client
            .setScreen(
                new ConfirmScreen(
                    flag -> {
                        if (flag) {
                            this.serverList.remove(serverInfo);
                            this.serverList.saveFile();
                        }

                        this.client.setScreen(this.menu);
                    },
                    Text.translatable("selectServer.deleteQuestion"),
                    Text.translatable("selectServer.deleteWarning", serverInfo.name),
                    Text.translatable("selectServer.deleteButton"),
                    ScreenTexts.CANCEL
                )
            );
    }

    @Environment(EnvType.CLIENT)
    private record CachedIcon(byte[] bytes, WorldIcon icon) {
    }
}
