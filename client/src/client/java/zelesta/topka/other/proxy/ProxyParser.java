package zelesta.topka.other.proxy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class ProxyParser {
    private static final Pattern SCHEME_PATTERN = Pattern.compile("^([a-zA-Z][a-zA-Z0-9+.\\-]*)://");
    private static final Pattern PORT_PATTERN = Pattern.compile("^\\d+$");
    private static final Pattern HOST_PATTERN = Pattern.compile("^[a-zA-Z0-9._\\-]+$");

    private ProxyParser() {
    }

    public static Proxy parse(String text) {
        if (text == null) {
            return null;
        } else {
            String text2 = text.trim();
            if (!text2.isEmpty() && !text2.startsWith("#")) {
                String user = "";
                String pass = "";
                Matcher matcher = SCHEME_PATTERN.matcher(text2);
                String text5 = "";
                if (matcher.find()) {
                    text5 = matcher.group(1).toLowerCase(Locale.ROOT);
                    text2 = text2.substring(matcher.end());
                }

                int i = text2.lastIndexOf(64);
                if (i >= 0) {
                    String text6 = text2.substring(0, i);
                    text2 = text2.substring(i + 1);
                    int i2 = text6.indexOf(58);
                    if (i2 >= 0) {
                        user = text6.substring(0, i2);
                        pass = text6.substring(i2 + 1);
                    } else {
                        user = text6;
                    }
                }

                int i3 = text2.indexOf(47);
                if (i3 >= 0) {
                    text2 = text2.substring(0, i3);
                }

                int i4 = text2.indexOf(63);
                if (i4 >= 0) {
                    text2 = text2.substring(0, i4);
                }

                text2 = text2.trim();
                List<String> texts = new ArrayList<>();

                for (String text7 : text2.split(":")) {
                    String text8 = text7.trim();
                    if (!text8.isEmpty()) {
                        texts.add(text8);
                    }
                }

                if (texts.size() < 2) {
                    return null;
                } else {
                    String host = texts.get(0);
                    String text10 = texts.get(1);
                    if (!host.isEmpty() && PORT_PATTERN.matcher(text10).matches() && HOST_PATTERN.matcher(host).matches()) {
                        int port;
                        try {
                            port = Integer.parseInt(text10);
                        } catch (NumberFormatException exception) {
                            return null;
                        }

                        if (port >= 1 && port <= 65535) {
                            if (texts.size() >= 4 && user.isEmpty()) {
                                user = texts.get(2);
                                pass = String.join(":", texts.subList(3, texts.size()));
                            }

                            return new Proxy(parseScheme(text5), host, port, user, pass);
                        } else {
                            return null;
                        }
                    } else {
                        return null;
                    }
                }
            } else {
                return null;
            }
        }
    }

    private static Proxy.Type parseScheme(String text) {
        return switch (text) {
            case "socks4" -> Proxy.Type.SOCKS4;
            case "http", "https" -> Proxy.Type.HTTP;
            default -> Proxy.Type.SOCKS5;
        };
    }
}
