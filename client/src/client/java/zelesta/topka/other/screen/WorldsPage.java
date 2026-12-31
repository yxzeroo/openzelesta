package zelesta.topka.other.screen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.EditWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.screen.world.WorldIcon;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.path.SymlinkValidationException;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelStorage.LevelList;
import net.minecraft.world.level.storage.LevelStorage.Session;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import zelesta.topka.other.utils.colors.ColorUtil;
import zelesta.topka.other.utils.render.Draw2D;
import zelesta.topka.other.utils.render.IconGlyphs;

@Environment(EnvType.CLIENT)
final class WorldsPage extends CardListPage<LevelSummary> {
    private static final Logger LOGGER = LoggerFactory.getLogger("client/MainMenu");
    private static final int ICON_SIZE = 64;
    private final Map<String, Optional<WorldIcon>> iconCache = new HashMap<>();
    private int loadGeneration;

    WorldsPage(MainMenuScreen mainMenu) {
        super(mainMenu, "Singleplayer");
    }

    @Override
    String subtitle() {
        return this.items.size() + (this.items.size() == 1 ? " world" : " worlds");
    }

    @Override
    List<CreateAction> headerActions() {
        return List.of(
            new CreateAction(
                "Open folder", () -> Util.getOperatingSystem().open(this.client.getLevelStorage().getSavesDirectory())
            )
        );
    }

    @Override
    void open() {
        this.close();
        int i = ++this.loadGeneration;
        LevelStorage levelStorage = this.client.getLevelStorage();

        LevelList levels;
        try {
            levels = levelStorage.getLevelList();
        } catch (LevelStorageException exception) {
            LOGGER.warn("Failed to list worlds for the main menu", exception);
            return;
        }

        levelStorage.loadSummaries(levels).thenAcceptAsync(levelSummaries -> {
            if (i == this.loadGeneration) {
                this.setItems(levelSummaries.stream().sorted().toList());
            }
        }, this.client).exceptionally(throwable -> {
            LOGGER.warn("Failed to load world summaries for the main menu", throwable);
            return null;
        });
    }

    @Override
    void close() {
        this.iconCache.values().forEach(optional -> optional.ifPresent(WorldIcon::destroy));
        this.iconCache.clear();
    }

    @Override
    float cardHeight() {
        return 98.0F;
    }

    @Override
    CreateAction createAction() {
        return new CreateAction("New world", () -> CreateWorldScreen.show(this.client, () -> this.client.setScreen(this.menu)));
    }

    void renderCard(DrawContext context, LevelSummary levelSummary, MainMenuScreen.Area area, float f) {
        Optional<WorldIcon> ifAbsent = this.iconCache.computeIfAbsent(levelSummary.getName(), text -> this.loadIcon(levelSummary));
        if (ifAbsent.isPresent()) {
            float f2 = 0.5F * area.h() / area.w();
            Draw2D.texture(
                ifAbsent.get().getTextureId(),
                area.x(),
                area.y(),
                area.w(),
                area.h(),
                0.0F,
                0.5F - f2,
                1.0F,
                0.5F + f2,
                MainMenuScreen.fade(-1, f),
                1.0F,
                12.0F
            );
        } else {
            int client = ColorUtil.client();
            Draw2D.gradientRect(
                area.x(),
                area.y(),
                area.w(),
                area.h(),
                new int[]{
                    MainMenuScreen.fade(ColorUtil.replAlpha(client, 0.35F), f),
                    MainMenuScreen.fade(285212671, f),
                    MainMenuScreen.fade(285212671, f),
                    MainMenuScreen.fade(ColorUtil.replAlpha(client, 0.12F), f)
                },
                12.0F
            );
            IconGlyphs.draw("N", area.x() + area.w() - 26.0F, area.y() + 26.0F, 28.0F, MainMenuScreen.fade(822083583, f));
        }

        int i = MainMenuScreen.fade(-805306368, f);
        Draw2D.gradientRect(area.x(), area.y(), area.w(), area.h(), new int[]{0, 0, i, i}, 12.0F);
        String timeAgo = MainMenuScreen.timeAgo(levelSummary.getLastPlayed());
        float f3 = REGULAR.getWidth(timeAgo, 8.5F) + 12.0F;
        Draw2D.rect(area.x() + 8.0F, area.y() + 8.0F, f3, 15.0F, MainMenuScreen.fade(1879048192, f), 7.5F);
        REGULAR.draw(timeAgo, area.x() + 14.0F, area.y() + 11.5F, 8.5F, MainMenuScreen.fade(-1711276033, f));
        float f4 = area.w() - 20.0F;
        BOLD.draw(
            MainMenuScreen.ellipsize(BOLD, levelSummary.getDisplayName(), 12.0F, f4),
            area.x() + 10.0F,
            area.y() + area.h() - 32.0F,
            12.0F,
            MainMenuScreen.fade(-1, f)
        );
        String text3 = MainMenuScreen.ellipsize(REGULAR, levelSummary.getDetails().getString(), 9.0F, f4);
        REGULAR.draw(
            text3, area.x() + 10.0F, area.y() + area.h() - 16.0F, 9.0F, MainMenuScreen.fade(levelSummary.isUnavailable() ? -38037 : -1711276033, f)
        );
    }

    private Optional<WorldIcon> loadIcon(LevelSummary levelSummary) {
        Path iconPath = levelSummary.getIconPath();
        if (iconPath != null && Files.isRegularFile(iconPath)) {
            WorldIcon worldIcon = WorldIcon.forWorld(this.client.getTextureManager(), levelSummary.getName());

            try (InputStream stream = Files.newInputStream(iconPath)) {
                NativeImage image = NativeImage.read(stream);
                if (image.getWidth() == 64 && image.getHeight() == 64) {
                    worldIcon.load(image);
                    return Optional.of(worldIcon);
                } else {
                    image.close();
                    worldIcon.destroy();
                    return Optional.empty();
                }
            } catch (IOException exception) {
                LOGGER.warn("Failed to load icon for world {}", levelSummary.getName(), exception);
                worldIcon.destroy();
                return Optional.empty();
            }
        } else {
            return Optional.empty();
        }
    }

    List<CreateAction> itemActions(LevelSummary levelSummary) {
        List<CreateAction> createActions = new ArrayList<>(3);
        createActions.add(new CreateAction("Play", () -> this.activate(levelSummary)));
        if (levelSummary.isEditable()) {
            createActions.add(new CreateAction("Edit", () -> this.edit(levelSummary)));
        }

        if (levelSummary.isDeletable()) {
            createActions.add(new CreateAction("Delete", () -> this.confirmDelete(levelSummary), true));
        }

        return createActions;
    }

    void activate(LevelSummary levelSummary) {
        if (!levelSummary.isUnavailable()) {
            if (!levelSummary.isImmediatelyLoadable()) {
                this.client.setScreen(new SelectWorldScreen(this.menu));
            } else {
                this.client.createIntegratedServerLoader().start(levelSummary.getName(), () -> this.client.setScreen(this.menu));
            }
        }
    }

    private void edit(LevelSummary levelSummary) {
        String name = levelSummary.getName();

        Session session;
        try {
            session = this.client.getLevelStorage().createSession(name);
        } catch (SymlinkValidationException | IOException exception) {
            LOGGER.error("Failed to access world {}", name, exception);
            SystemToast.addWorldAccessFailureToast(this.client, name);
            this.open();
            return;
        }

        try {
            this.client.setScreen(EditWorldScreen.create(this.client, session, flag -> {
                session.tryClose();
                this.client.setScreen(this.menu);
            }));
        } catch (IOException exception2) {
            session.tryClose();
            LOGGER.error("Failed to open world editor for {}", name, exception2);
            SystemToast.addWorldAccessFailureToast(this.client, name);
            this.open();
        }
    }

    private void confirmDelete(LevelSummary levelSummary) {
        this.client
            .setScreen(
                new ConfirmScreen(
                    flag -> {
                        if (flag) {
                            this.removeSessionLock(levelSummary.getName());
                        }

                        this.client.setScreen(this.menu);
                    },
                    Text.translatable("selectWorld.deleteQuestion"),
                    Text.translatable("selectWorld.deleteWarning", levelSummary.getDisplayName()),
                    Text.translatable("selectWorld.deleteButton"),
                    ScreenTexts.CANCEL
                )
            );
    }

    private void removeSessionLock(String directoryName) {
        try (Session sessionWithoutSymlinkCheck = this.client.getLevelStorage().createSessionWithoutSymlinkCheck(directoryName)) {
            sessionWithoutSymlinkCheck.deleteSessionLock();
        } catch (IOException exception) {
            LOGGER.warn("Failed to delete world {}", directoryName, exception);
            SystemToast.addWorldDeleteFailureToast(this.client, directoryName);
        }
    }
}
