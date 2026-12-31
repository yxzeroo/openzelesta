package zelesta.topka.other.profile;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import zelesta.topka.other.config.ZelestaPaths;
import zelesta.topka.other.utils.logo.Logos;

@Environment(EnvType.CLIENT)
public final class ClientAccount {
    private static final Path ACCOUNT_FILE = ZelestaPaths.ROOT.resolve("account.xml");
    private static final Path PROFILE_DIR = ZelestaPaths.ROOT.resolve("profile");
    private static final Path DISCORD_PICTURE = PROFILE_DIR.resolve("discord.png");
    static final Path CUSTOM_PICTURE = PROFILE_DIR.resolve("custom.png");
    private static final Path CHOICE_FILE = PROFILE_DIR.resolve("avatar.properties");
    private static final Identifier DISCORD_AVATAR_TEXTURE = Identifier.of("client", "profile/discord_avatar");
    private static final Identifier CUSTOM_AVATAR_TEXTURE = Identifier.of("client", "profile/custom_avatar");
    private static ClientAccount clientAccount;
    private String name = "Bonzo";
    private boolean discordAvatarLoaded;
    private boolean customAvatarLoaded;
    private Source source = Source.DISCORD;

    public static ClientAccount get() {
        if (clientAccount == null) {
            clientAccount = new ClientAccount();
            clientAccount.load();
        }

        return clientAccount;
    }

    private ClientAccount() {
    }

    public String name() {
        return this.name;
    }

    public Source source() {
        return this.source;
    }

    public Identifier avatarTexture() {
        if (this.source == Source.CUSTOM && this.customAvatarLoaded) {
            return CUSTOM_AVATAR_TEXTURE;
        } else {
            return this.discordAvatarLoaded ? DISCORD_AVATAR_TEXTURE : null;
        }
    }

    public boolean hasAvatar() {
        return this.avatarTexture() != null;
    }

    public void setDiscordAvatar(BufferedImage discordAvatar) {
        Logos.register(DISCORD_AVATAR_TEXTURE, "client_discord_avatar", discordAvatar, this.discordAvatarLoaded);
        this.discordAvatarLoaded = true;
    }

    void showCustomAvatar(BufferedImage bufferedImage) {
        Logos.register(CUSTOM_AVATAR_TEXTURE, "client_custom_avatar", bufferedImage, this.customAvatarLoaded);
        this.customAvatarLoaded = true;
        this.source = Source.CUSTOM;
    }

    public void useDiscord() {
        this.source = Source.DISCORD;
        Thread.ofPlatform().daemon().name("zelesta-avatar-save").start(() -> saveChoice(Source.DISCORD));
    }

    static void saveChoice(Source source) {
        Properties properties = new Properties();
        properties.setProperty("source", source == Source.CUSTOM ? "custom" : "discord");

        try {
            Files.createDirectories(PROFILE_DIR);
            Path path = PROFILE_DIR.resolve("avatar.properties.tmp");

            try (OutputStream outputStream = Files.newOutputStream(path)) {
                properties.store(outputStream, "Zelesta profile picture: discord or custom");
            }

            Files.move(path, CHOICE_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            System.out.println("[zelesta] profile picture choice not saved: " + exception);
        }
    }

    private void load() {
        Properties properties = new Properties();
        if (Files.isRegularFile(ACCOUNT_FILE)) {
            try (InputStream inputStream = Files.newInputStream(ACCOUNT_FILE)) {
                properties.loadFromXML(inputStream);
            } catch (IOException exception) {
                System.out.println("[zelesta] account load failed: " + exception);
            }
        }

        MinecraftClient client = MinecraftClient.getInstance();
        String text2 = client.getSession() != null ? client.getSession().getUsername() : null;
        this.name = properties.getProperty("name", text2 != null && !text2.isBlank() ? text2 : "Bonzo");
        if (client.getTextureManager() != null) {
            BufferedImage saved = AvatarPicker.readSaved(DISCORD_PICTURE);
            if (saved != null) {
                this.setDiscordAvatar(saved);
            }

            if (readSourceChoice() == Source.CUSTOM) {
                BufferedImage bufferedImage = AvatarPicker.readSaved(CUSTOM_PICTURE);
                if (bufferedImage != null) {
                    this.showCustomAvatar(bufferedImage);
                }
            }
        }
    }

    private static Source readSourceChoice() {
        if (!Files.isRegularFile(CHOICE_FILE)) {
            return Source.DISCORD;
        } else {
            Properties properties = new Properties();

            try (InputStream inputStream = Files.newInputStream(CHOICE_FILE)) {
                properties.load(inputStream);
            } catch (IllegalArgumentException | IOException exception) {
                return Source.DISCORD;
            }

            return "custom".equals(properties.getProperty("source")) ? Source.CUSTOM : Source.DISCORD;
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Source {
        DISCORD,
        CUSTOM;
    }
}
