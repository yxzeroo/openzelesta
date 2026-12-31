package zelesta.launcher.core;

import java.io.InputStream;
import java.util.Properties;

public final class BuildInfo {
    public static final String VERSION;
    public static final String INSTALLER_PUBLIC_KEY;
    public static final String RELEASE_EPOCH_ID;
    public static final String WEBSITE;
    public static final String API;
    public static final String DISCORD = "https://discord.gg/SBhNesHcrM";

    private BuildInfo() {
    }

    public static boolean isNewer(String text, String text2) {
        if (text != null && !text.isBlank()) {
            String[] strings = text.trim().split("\\.");
            String[] strings2 = text2.trim().split("\\.");

            for (int i = 0; i < Math.max(strings.length, strings2.length); i++) {
                int i2 = i < strings.length ? leadingNumber(strings[i]) : 0;
                int i3 = i < strings2.length ? leadingNumber(strings2[i]) : 0;
                if (i2 != i3) {
                    return i2 > i3;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private static int leadingNumber(String text) {
        String text2 = text.replaceAll("\\D.*$", "");
        return text2.isEmpty() ? 0 : Integer.parseInt(text2);
    }

    static {
        Properties properties = new Properties();

        try (InputStream resourceAsStream = BuildInfo.class.getResourceAsStream("/zelesta/launcher/build.properties")) {
            if (resourceAsStream != null) {
                properties.load(resourceAsStream);
            }
        } catch (Exception ignored) {
        }

        VERSION = properties.getProperty("version", "1.0.0");
        INSTALLER_PUBLIC_KEY = properties.getProperty("installerPublicKey", "");
        boolean isPackaged = InstallerStamp.isPackaged();
        String property = properties.getProperty("releaseEpochId", "release-2026-1");
        RELEASE_EPOCH_ID = isPackaged ? property : System.getProperty("zelesta.epoch.id", property);
        String website = properties.getProperty("website", properties.getProperty("zelesta.site", "https://zelesta-site.vercel.app"));
        String text = isPackaged ? website : System.getProperty("zelesta.site", website);
        if (text.endsWith("/")) {
            text = text.substring(0, text.length() - 1);
        }

        WEBSITE = text;
        String api = properties.getProperty("api", properties.getProperty("zelesta.api", WEBSITE + "/api/v1"));
        String text2 = isPackaged ? api : System.getProperty("zelesta.api", api);
        if (text2.endsWith("/")) {
            text2 = text2.substring(0, text2.length() - 1);
        }

        API = text2;
    }
}
