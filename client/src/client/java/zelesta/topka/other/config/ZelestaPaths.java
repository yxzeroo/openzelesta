package zelesta.topka.other.config;

import java.nio.file.Path;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class ZelestaPaths {
    public static final Path ROOT = resolveConfigRoot();
    public static final Path CONFIGS = ROOT.resolve("configs");
    public static final Path MODULES = ROOT.resolve("modules");
    public static final Path HUD = ROOT.resolve("hud");
    public static final Path NEURO = ROOT.resolve("neuro");
    public static final Path AUTO_GAPPLE_LOG = ROOT.resolve("diagnostics").resolve("auto-gapple.log");
    public static final Path ACCOUNTS = resolveAccountsPath();

    private ZelestaPaths() {
    }

    private static Path resolveAccountsPath() {
        String zlsAccounts = System.getenv("ZLS_ACCOUNTS");
        return zlsAccounts != null && !zlsAccounts.isBlank() ? Path.of(zlsAccounts) : Path.of(System.getProperty("user.home"), ".zelesta", "accounts.dat");
    }

    private static Path resolveConfigRoot() {
        String zlsConfig = System.getenv("ZLS_CONFIG");
        return zlsConfig != null && !zlsConfig.isBlank() ? Path.of(zlsConfig) : Path.of(System.getProperty("user.home"), ".zelesta", "configs");
    }
}
