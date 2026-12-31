package zelesta.topka.features.module.impl.utils;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.impl.networking.CommonRegisterPayload;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.network.packet.BrandCustomPayload;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.c2s.common.CustomPayloadC2SPacket;
import net.minecraft.util.Identifier;
import zelesta.engine.Client;
import zelesta.topka.features.module.api.Category;
import zelesta.topka.features.module.api.Module;
import zelesta.topka.features.module.api.ModuleInfo;
import zelesta.topka.features.module.api.settings.impl.ModeSetting;
import zelesta.topka.features.module.api.settings.impl.StringSetting;
import zelesta.topka.other.utils.other.Instance;

@ModuleInfo(
    name = "Client Spoofer",
    desc = "Servers see another client, rejoin to apply",
    category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class ClientSpoofer extends Module {
    private static final ClientProfile VANILLA_PROFILE = new ClientProfile("vanilla", null, Mod.NONE);
    public final ModeSetting client = new ModeSetting(this, "Client", "Lunar", "Feather / Dawn", "LabyMod", "Fabric", "Custom");
    public final StringSetting name = new StringSetting(this, "Name", "vanilla").setVisible(() -> this.client.is("Custom"));

    public static ClientSpoofer get() {
        return Client.get() != null && Client.get().moduleManager() != null ? Instance.get(ClientSpoofer.class) : null;
    }

    public static CustomPayloadC2SPacket show(CustomPayloadC2SPacket customPayloadC2SPacket) {
        ClientSpoofer clientSpoofer = get();
        ClientProfile data = clientSpoofer != null && clientSpoofer.isEnabled() ? clientSpoofer.getSelectedProfile() : VANILLA_PROFILE;
        CustomPayload payload = customPayloadC2SPacket.payload();
        if (payload instanceof BrandCustomPayload) {
            return new CustomPayloadC2SPacket(new BrandCustomPayload(data.brand()));
        } else if (payload instanceof RegistrationPayload registrationPayload) {
            boolean flag = registrationPayload.id().equals(RegistrationPayload.REGISTER);
            Set<Identifier> set = data.channels(registrationPayload.channels(), flag);
            return set.isEmpty() ? null : new CustomPayloadC2SPacket(new RegistrationPayload(registrationPayload.id(), List.copyOf(set)));
        } else if (!data.has(payload.getId().id())) {
            return null;
        } else {
            return payload instanceof CommonRegisterPayload commonRegisterPayload
                ? new CustomPayloadC2SPacket(new CommonRegisterPayload(commonRegisterPayload.version(), commonRegisterPayload.phase(), data.channels(commonRegisterPayload.channels(), true)))
                : customPayloadC2SPacket;
        }
    }

    private ClientProfile getSelectedProfile() {
        return switch (this.client.getValue()) {
            case "Lunar" -> new ClientProfile(
                "lunarclient:v2.21.5-2540,fabric", Identifier.of("lunar", "apollo"), Mod.FABRIC_API
            );
            case "Feather / Dawn" -> new ClientProfile("Feather Fabric", Identifier.of("feather", "client"), Mod.FABRIC_API);
            case "LabyMod" -> new ClientProfile("labymod", Identifier.of("labymod", "neo"), Mod.NONE);
            case "Fabric" -> new ClientProfile("fabric", null, Mod.ALL);
            default -> new ClientProfile(this.name.getValue().isBlank() ? VANILLA_PROFILE.brand() : this.name.getValue(), null, Mod.NONE);
        };
    }

    @Environment(EnvType.CLIENT)
    private record ClientProfile(String brand, Identifier channel, Mod mods) {
        boolean has(Identifier identifier) {
            return switch (this.mods) {
                case NONE -> false;
                case FABRIC_API -> identifier.getNamespace().equals("c") || identifier.getNamespace().startsWith("fabric");
                case ALL -> true;
            };
        }

        Set<Identifier> channels(Collection<Identifier> identifiers, boolean flag) {
            Set<Identifier> set = new LinkedHashSet<>();
            if (flag && this.channel != null) {
                set.add(this.channel);
            }

            for (Identifier identifier : identifiers) {
                if (this.has(identifier)) {
                    set.add(identifier);
                }
            }

            return set;
        }
    }

    @Environment(EnvType.CLIENT)
    private static enum Mod {
        NONE,
        FABRIC_API,
        ALL;
    }
}
