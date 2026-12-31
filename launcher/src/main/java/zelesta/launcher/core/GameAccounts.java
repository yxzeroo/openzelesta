package zelesta.launcher.core;

import com.google.gson.Gson;
import com.sun.jna.platform.win32.Crypt32Util;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class GameAccounts {
    public static final String MICROSOFT = "MICROSOFT";
    public static final String OFFLINE = "OFFLINE";
    private static final Gson GSON = new Gson();
    public String selected = "";
    public List<Account> accounts = new ArrayList<>();

    public static Path file(String text) {
        return Dirs.authScopeDir(text).resolve("accounts.dat");
    }

    public static GameAccounts load(String text) {
        Path file2 = file(text);

        try {
            if (Files.exists(file2)) {
                String text2 = new String(Crypt32Util.cryptUnprotectData(Files.readAllBytes(file2)), StandardCharsets.UTF_8);
                GameAccounts gameAccounts = GSON.fromJson(text2, GameAccounts.class);
                if (gameAccounts != null) {
                    return gameAccounts.sanitized();
                }
            }
        } catch (Exception exception) {
            System.err.println("[Launcher] Accounts unreadable: " + exception.getClass().getSimpleName());
        }

        return new GameAccounts();
    }

    public synchronized void save(String text) {
        Path file2 = file(text);

        try {
            Files.createDirectories(file2.getParent());
            Path path2 = file2.resolveSibling("accounts.dat.tmp");
            Files.write(path2, Crypt32Util.cryptProtectData(GSON.toJson(this).getBytes(StandardCharsets.UTF_8)));
            Files.move(path2, file2, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            System.err.println("[Launcher] Accounts not saved: " + exception.getClass().getSimpleName());
        }
    }

    private GameAccounts sanitized() {
        if (this.selected == null) {
            this.selected = "";
        }

        if (this.accounts == null) {
            this.accounts = new ArrayList<>();
        }

        this.accounts
            .removeIf(account -> account == null || account.name == null || account.name.isBlank() || account.uuid == null || account.uuid.isBlank());

        for (Account account2 : this.accounts) {
            if (!MICROSOFT.equals(account2.type)) {
                account2.type = OFFLINE;
            }

            account2.uuid = account2.uuid.replace("-", "");
            if (account2.refreshToken == null) {
                account2.refreshToken = "";
            }

            if (account2.accessToken == null) {
                account2.accessToken = "";
            }

            if (account2.skinUrl == null) {
                account2.skinUrl = "";
            }
        }

        return this;
    }

    public Account selectedAccount() {
        for (Account account : this.accounts) {
            if (account.uuid.equals(this.selected)) {
                return account;
            }
        }

        return this.accounts.isEmpty() ? null : this.accounts.get(0);
    }

    public void put(Account account) {
        for (int i = 0; i < this.accounts.size(); i++) {
            Account account2 = this.accounts.get(i);
            if (account2.uuid.equals(account.uuid) && account2.type.equals(account.type)) {
                this.accounts.set(i, account);
                return;
            }
        }

        this.accounts.add(account);
    }

    public void remove(Account account) {
        this.accounts.remove(account);
        if (account.uuid.equals(this.selected)) {
            this.selected = this.accounts.isEmpty() ? "" : this.accounts.get(0).uuid;
        }
    }

    public void reloadFrom(GameAccounts gameAccounts) {
        this.selected = gameAccounts.selected;
        this.accounts = gameAccounts.accounts;
    }

    public static final class Account {
        public String type = OFFLINE;
        public String name = "";
        public String uuid = "";
        public String refreshToken = "";
        public String accessToken = "";
        public long accessExpiresAt;
        public String skinUrl = "";
        public boolean slim;

        public boolean isMicrosoft() {
            return MICROSOFT.equals(this.type);
        }

        public boolean accessValid() {
            return this.isMicrosoft()
                && this.accessToken != null
                && !this.accessToken.isBlank()
                && System.currentTimeMillis() < this.accessExpiresAt - 60000L;
        }

        public static Account offline(String name) {
            Account account = new Account();
            account.name = name;
            account.uuid = Nickname.offlineUuid(name);
            return account;
        }
    }
}
