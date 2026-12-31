package zelesta.launcher.core;

import java.util.HashMap;
import java.util.Map;

public final class I18n {
    private static final Map<String, String[]> TRANSLATIONS = new HashMap<>();
    private static boolean polish;

    private I18n() {
    }

    public static void setLanguage(String language) {
        polish = "pl".equals(language);
    }

    public static String t(String text, Object... objects) {
        String[] strings = TRANSLATIONS.get(text);
        if (strings == null) {
            return text;
        } else {
            String text2 = polish ? strings[1] : strings[0];
            return objects.length == 0 ? text2 : String.format(text2, objects);
        }
    }

    private static void register(String text, String text2, String text3) {
        TRANSLATIONS.put(text, new String[]{text2, text3});
    }

    static {
        register("login.title", "Welcome to Zelesta", "Witaj w Zelesta");
        register("login.user", "Username or email", "Nazwa użytkownika lub email");
        register("login.password", "Password", "Hasło");
        register("login.remember", "Remember me", "Zapamiętaj mnie");
        register("login.forgot", "Forgot password?", "Nie pamiętasz hasła?");
        register("login.submit", "Sign in", "Zaloguj");
        register("login.busy", "Signing in...", "Logowanie...");
        register(
            "login.installerRequired",
            "Download your launcher from the website before signing in.",
            "Pobierz swój launcher ze strony przed zalogowaniem."
        );
        register("login.empty", "Enter your login and password.", "Wpisz login i hasło.");
        register("error.credentials", "Wrong username or password.", "Zły login lub hasło.");
        register(
            "error.network",
            "Cannot reach the Zelesta server. Check your internet connection.",
            "Brak połączenia z serwerem Zelesta. Sprawdź internet."
        );
        register("error.rateLimited", "Too many attempts. Try again in 15 minutes.", "Za dużo prób. Spróbuj ponownie za 15 minut.");
        register("error.validation", "Check your login details.", "Sprawdź dane logowania.");
        register("error.suspended", "ACCOUNT SUSPENDED: %s Contact staff on Discord.", "KONTO ZAWIESZONE: %s Napisz na Discordzie.");
        register(
            "error.deviceMismatch",
            "Device Mismatch: This account is registered to another computer. Please request a Device ID (HWID) reset from an Administrator. (Warning %s/3)",
            "Niezgodność urządzenia: To konto jest przypisane do innego komputera. Poproś administratora o reset Device ID (HWID). (Ostrzeżenie %s/3)"
        );
        register(
            "error.installerMismatch",
            "INSTALLER MISMATCH: This Launcher.exe belongs to a different account and cannot be used on this computer. Download your own Launcher.exe from your Account Dashboard. The launcher will now close.",
            "NIEZGODNY INSTALATOR: Ten Launcher.exe należy do innego konta i nie może być używany na tym komputerze. Pobierz własny Launcher.exe z panelu konta. Launcher zostanie zamknięty."
        );
        register(
            "error.installerBlocked",
            "This copy of Launcher.exe was blocked on this computer because it belongs to a different account. Download your own Launcher.exe from your Account Dashboard.",
            "Ta kopia Launcher.exe została zablokowana na tym komputerze, bo należy do innego konta. Pobierz własny Launcher.exe z panelu konta."
        );
        register(
            "error.jvmFlags",
            "Zelesta Launcher was started with debugging or agent flags. This was reported to your account (warning). Start the Launcher normally from ZelestaLauncher.exe.",
            "Zelesta Launcher został uruchomiony z flagami debugowania lub agentami. Zgłoszono to na Twoim koncie (ostrzeżenie). Uruchom Launcher normalnie z ZelestaLauncher.exe."
        );
        register(
            "error.expiredLogin",
            "SUBSCRIPTION EXPIRED: Your plan is not active. Please sign in to your account on our website, redeem a new activation key to extend your plan, and then log back into the Launcher.",
            "SUBSKRYPCJA WYGASŁA: Twój plan nie jest aktywny. Zaloguj się na stronie, aktywuj nowy klucz, aby przedłużyć plan, i wtedy zaloguj się ponownie do Launchera."
        );
        register(
            "error.expired",
            "SUBSCRIPTION EXPIRED: Your 30/90-day plan has ended and you have been logged out of the Launcher. Please sign in to your account on our website, redeem a new activation key to extend your plan, and then log back into the Launcher.",
            "SUBSKRYPCJA WYGASŁA: Twój plan 30/90 dni się skończył i zostałeś wylogowany z Launchera. Zaloguj się na stronie, aktywuj nowy klucz, aby przedłużyć plan, i wtedy zaloguj się ponownie do Launchera."
        );
        register(
            "error.sessionEnded",
            "Your session has ended (password change, device reset or revoked by an administrator). Please sign in again.",
            "Twoja sesja wygasła (zmiana hasła, reset urządzenia lub unieważnienie przez administratora). Zaloguj się ponownie."
        );
        register("error.unknown", "Unexpected error: %s", "Nieoczekiwany błąd: %s");
        register("update.title", "NEW LAUNCHER VERSION AVAILABLE", "DOSTĘPNA NOWA WERSJA LAUNCHERA");
        register(
            "update.body",
            "Please close and delete this Launcher.exe file, download the latest Launcher.exe from your Account Dashboard on our website, and run it. All your login credentials, settings, and configs on your C: drive are saved automatically!",
            "Zamknij i usuń ten plik Launcher.exe, pobierz najnowszy Launcher.exe z panelu konta na naszej stronie i uruchom go. Twoje dane logowania, ustawienia i configi na dysku C: zostają zapisane automatycznie!"
        );
        register("update.version", "Installed: %s   Latest: %s", "Zainstalowana: %s   Najnowsza: %s");
        register("update.open", "Open Account Dashboard", "Otwórz panel konta");
        register("update.close", "Close Launcher", "Zamknij Launcher");
        register("nav.play", "Play", "Graj");
        register("nav.mods", "Mods", "Mody");
        register("nav.settings", "Settings", "Ustawienia");
        register("nav.account", "Account", "Konto");
        register("nav.configs", "Configs", "Configi");
        register("configs.title", "Configs", "Configi");
        register(
            "configs.subtitle",
            "Client configs you can share, import and load in game",
            "Configi klienta do udostępniania, importu i wczytania w grze"
        );
        register("configs.import", "Import file", "Importuj plik");
        register("configs.paste", "Paste from clipboard", "Wklej ze schowka");
        register("configs.openFolder", "Open folder", "Otwórz folder");
        register("configs.dropPrompt", "Drop .txt configs here to import", "Upuść tutaj pliki .txt, aby zaimportować");
        register(
            "configs.empty",
            "No configs yet. Save one in game or import a .txt file.",
            "Brak configów. Zapisz config w grze albo zaimportuj plik .txt."
        );
        register("configs.default", "Built-in, rewritten on every start", "Wbudowany, nadpisywany przy każdym starcie");
        register("configs.meta", "%s  ·  settings: %d", "%s  ·  ustawień: %d");
        register("configs.copy", "Copy to clipboard", "Kopiuj do schowka");
        register(
            "configs.copied",
            "Config '%s' copied. Paste it to a friend or into Import.",
            "Skopiowano config '%s'. Wklej go znajomemu albo w Import."
        );
        register(
            "configs.imported",
            "Imported '%s'. Load it in game from the Configs panel.",
            "Zaimportowano '%s'. Wczytaj go w grze w panelu Configs."
        );
        register("configs.importFailed", "Import failed", "Import nieudany");
        register("configs.clipboardEmpty", "The clipboard has no text.", "Schowek nie zawiera tekstu.");
        register("configs.deleteTitle", "Delete config '%s'?", "Usunąć config '%s'?");
        register(
            "configs.deleteBody",
            "The file is removed from your configs folder. This cannot be undone.",
            "Plik zostanie usunięty z folderu configów. Tej operacji nie można cofnąć."
        );
        register("configs.deleted", "Deleted '%s'", "Usunięto '%s'");
        register("configs.pasteName", "Pasted config", "Wklejony config");
        register("nav.logout", "Log out", "Wyloguj");
        register("mods.title", "Mods Manager", "Menedżer modów");
        register("mods.subtitle", "Drag and drop or toggle mods for your client", "Przeciągaj i włączaj modyfikacje dla swojego klienta");
        register("mods.dropPrompt", "Drag and drop .jar files here to install", "Przeciągnij i upuść pliki .jar tutaj, aby zainstalować");
        register("mods.search", "Search mods...", "Szukaj modów...");
        register("mods.add", "Add mod (.jar)", "Dodaj mod (.jar)");
        register("mods.openFolder", "Open mods folder", "Folder modów");
        register("mods.installed", "Installed mods (%d)", "Zainstalowane mody (%d)");
        register("mods.active", "Active: %d / %d", "Aktywne: %d / %d");
        register(
            "mods.empty",
            "No custom mods installed yet. Drop .jar files above!",
            "Brak zainstalowanych modów. Przeciągnij pliki .jar powyżej!"
        );
        register("mods.system", "System", "System");
        register("mods.custom", "Custom", "Własny");
        register("mods.deleteConfirm", "Delete mod '%s'?", "Usunąć mod '%s'?");
        register("mods.installedSuccess", "Installed %s", "Zainstalowano %s");
        register("mods.deletedSuccess", "Deleted %s", "Usunięto %s");
        register("mods.toggled", "%s %s", "%s: %s");
        register("play.heroTitle", "Zelesta Client", "Zelesta Client");
        register(
            "play.heroSubtitle",
            "Fabric Edition for Minecraft %s • Ready to Launch",
            "Wydanie Fabric dla Minecraft %s • Gotowy do uruchomienia"
        );
        register("play.ready", "Ready to play", "Gotowy do gry");
        register("play.launch", "Launch", "Uruchom");
        register("play.launching", "Launching...", "Uruchamianie...");
        register("play.running", "Game Running", "Gra uruchomiona");
        register("play.channel", "RELEASE CHANNEL", "KANAŁ WYDAŃ");
        register("play.versionBadge", "Fabric • Zelesta Edition", "Fabric • Wydanie Zelesta");
        register("play.ramTitle", "RAM", "PAMIĘĆ RAM");
        register("play.ramSub", "Allocated memory", "Przydzielona pamięć");
        register("play.accountTitle", "ACCOUNT", "KONTO GRY");
        register("play.accountSub", "Active license", "Aktywna licencja");
        register("play.modsTitle", "MODS", "MODYFIKACJE");
        register("play.modsValue", "Manage Mods", "Menedżer modów");
        register("play.modsSub", "Installed modifications", "Zainstalowane mody");
        register("play.folderTitle", "CONFIGS", "FOLDER CONFIGS");
        register("play.folderSub", "Open configs folder", "Folder konfiguracji");
        register(
            "play.nicknameInvalid",
            "Nickname must be 3 to 16 characters: letters, digits, underscore.",
            "Nick musi mieć od 3 do 16 znaków: litery, cyfry, podkreślnik."
        );
        register("play.betaLocked", "BETA requires a BETA or ADMIN role.", "BETA wymaga roli BETA lub ADMIN.");
        register("play.step1", "Verifying Local Game Directory...", "Sprawdzanie lokalnego folderu gry...");
        register("play.step2", "Validating Subscription & Device ID...", "Weryfikacja subskrypcji i Device ID...");
        register("play.step3", "Streaming Cloud Module Package...", "Pobieranie modułu z chmury...");
        register("play.step4", "Starting Minecraft %s...", "Uruchamianie Minecraft %s...");
        register("play.started", "Minecraft is running. Have fun!", "Minecraft działa. Miłej gry!");
        register(
            "play.exited", "Game closed (exit code %s). Log: logs\\latest-game.log", "Gra zamknięta (kod %s). Log: logs\\latest-game.log"
        );
        register("play.maintenance", "MAINTENANCE: %s", "PRZERWA TECHNICZNA: %s");
        register(
            "play.checksum",
            "The cloud module failed its integrity check. Try again.",
            "Moduł z chmury nie przeszedł weryfikacji. Spróbuj ponownie."
        );
        register(
            "play.orphanClosed",
            "A Zelesta game that was still running without the Launcher was closed.",
            "Zamknięto grę Zelesta, która działała bez Launchera."
        );
        register("play.failed", "Launch failed: %s", "Nie udało się uruchomić: %s");
        register("play.modWarning", "Some mods could not be installed: %s", "Nie udało się zainstalować części modów: %s");
        register("account.title", "Account", "Konto");
        register("account.username", "USERNAME", "UŻYTKOWNIK");
        register("account.role", "ROLE", "ROLA");
        register("account.plan", "ACTIVE PLAN", "AKTYWNY PLAN");
        register("account.device", "DEVICE STATUS", "STATUS URZĄDZENIA");
        register("account.verified", "Verified", "Zweryfikowane");
        register("account.remaining", "TIME REMAINING", "POZOSTAŁY CZAS");
        register("account.lifetime", "Lifetime", "Dożywotni");
        register("account.dashboard", "Open Account Dashboard", "Otwórz panel konta");
        register(
            "account.deviceRegistered",
            "This computer is now registered to your account.",
            "Ten komputer został przypisany do Twojego konta."
        );
        register("plan.NONE", "No plan", "Brak planu");
        register("plan.30_DAYS", "30 days", "30 dni");
        register("plan.90_DAYS", "90 days", "90 dni");
        register("plan.LIFETIME", "Lifetime", "Dożywotni");
        register("settings.title", "Settings", "Ustawienia");
        register("settings.systemStatus", "All systems operational", "Wszystkie systemy aktywne");
        register("settings.groupPerformance", "Performance & Memory", "Wydajność i Pamięć");
        register("settings.groupDisplay", "Display & Graphics", "Rozdzielczość i Ekran");
        register("settings.groupPreferences", "Preferences", "Preferencje");
        register("settings.groupStorage", "Storage", "Zarządzanie plikami");
        register("settings.groupDiagnostics", "System & Security Diagnostics", "Diagnostyka Systemu i Zabezpieczenia");
        register("settings.ram", "Memory (RAM)", "Pamięć RAM");
        register("settings.jvmOptimization", "JVM Optimization", "Optymalizacja silnika JVM");
        register("settings.closeOnLaunch", "Close on Launch", "Zamknij po uruchomieniu");
        register("settings.resolution", "Resolution", "Rozdzielczość okna");
        register("settings.nickname", "Nickname", "Nick gracza");
        register("settings.language", "Language", "Język");
        register("settings.folders", "FOLDERS", "FOLDERY");
        register("settings.openConfigs", "Open Configs Folder", "Folder configów");
        register("settings.openMods", "Open Mods Folder", "Folder modów");
        register("settings.openGame", "Open Game Directory", "Folder gry");
        register("settings.openLogs", "Open Logs Folder", "Folder logów");
        register("settings.saved", "Configuration saved", "Konfiguracja zapisana");
        register("toast.settings", "Settings", "Ustawienia");
        register("toast.error", "Error", "Błąd");
        register("toast.info", "Info", "Info");
    }
}
