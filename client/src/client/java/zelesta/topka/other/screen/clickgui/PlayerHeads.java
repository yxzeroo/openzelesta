package zelesta.topka.other.screen.clickgui;

import com.mojang.blaze3d.textures.FilterMode;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import zelesta.topka.other.utils.render.Draw2D;

@Environment(EnvType.CLIENT)
final class PlayerHeads {
    private PlayerHeads() {
    }

    static PlayerListEntry online(String profileName) {
        ClientPlayNetworkHandler networkHandler = MinecraftClient.getInstance().getNetworkHandler();
        if (networkHandler == null) {
            return null;
        } else {
            PlayerListEntry playerListEntry = networkHandler.getPlayerListEntry(profileName);
            if (playerListEntry != null) {
                return playerListEntry;
            } else {
                for (PlayerListEntry playerListEntry2 : networkHandler.getPlayerList()) {
                    if (profileName.equalsIgnoreCase(playerListEntry2.getProfile().name())) {
                        return playerListEntry2;
                    }
                }

                return null;
            }
        }
    }

    static Identifier skin(String nickname) {
        return skinTexture(nickname, online(nickname));
    }

    private static Identifier skinTexture(String nickname, PlayerListEntry playerListEntry) {
        return playerListEntry != null
            ? playerListEntry.getSkinTextures().body().texturePath()
            : DefaultSkinHelper.getSkinTextures(Uuids.getOfflinePlayerUuid(nickname)).body().texturePath();
    }

    static void draw(Identifier identifier, float f, float f2, float f3, float f4, float f5) {
        int i = FramePalette.tint(-1, f5);
        Draw2D.texture(identifier, f, f2, f3, f3, 0.125F, 0.125F, 0.25F, 0.25F, i, 1.0F, f4, FilterMode.NEAREST);
        Draw2D.texture(identifier, f, f2, f3, f3, 0.625F, 0.125F, 0.75F, 0.25F, i, 1.0F, f4, FilterMode.NEAREST);
    }

    static void draw(String nickname, PlayerListEntry playerListEntry, float f, float f2, float f3, float f4, float f5) {
        draw(skinTexture(nickname, playerListEntry), f, f2, f3, f4, f5);
    }

    static void draw(String nickname, float f, float f2, float f3, float f4, float f5) {
        draw(skin(nickname), f, f2, f3, f4, f5);
    }
}
