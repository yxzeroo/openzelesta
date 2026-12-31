package zelesta.launcher.core;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.BooleanSupplier;

public final class MicrosoftAuth {
    private static final String CLIENT_ID = System.getProperty("zelesta.msa.clientId", "54fd49e4-2103-4044-9603-2b028c814ec3");
    private static final String REDIRECT_PATH = CLIENT_ID.equals("54fd49e4-2103-4044-9603-2b028c814ec3")
        ? "/in_game_account_switcher_long_enough_uri_to_prevent_accidental_leaks_on_screensharing_even_if_you_have_like_extremely_big_screen_though_it_might_not_mork_but_we_will_try_it_anyway_to_prevent_funny_things_from_happening_or_something"
        : "/signin";
    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();

    private MicrosoftAuth() {
    }

    public static boolean configured() {
        return !CLIENT_ID.isBlank();
    }

    public static BrowserLogin beginBrowser() throws IOException, LoginException {
        requireConfigured();
        return new BrowserLogin();
    }

    public static MicrosoftToken refresh(String text) throws IOException, InterruptedException, LoginException {
        requireConfigured();
        JsonObject jsonObject = postForm(
            "https://login.live.com/oauth20_token.srf",
            Map.of(
                "grant_type",
                "refresh_token",
                "client_id",
                CLIENT_ID,
                "refresh_token",
                text,
                "scope",
                "XboxLive.signin XboxLive.offline_access"
            )
        );
        return parseMicrosoftToken(jsonObject);
    }

    public static Login signIn(MicrosoftToken microsoftToken) throws IOException, InterruptedException, LoginException {
        MinecraftToken minecraftToken = authenticateMinecraft(microsoftToken.accessToken());
        MinecraftProfile minecraftProfile = fetchProfile(minecraftToken.accessToken());
        return new Login(minecraftProfile, new Tokens(microsoftToken.refreshToken(), minecraftToken.accessToken(), minecraftToken.expiresAt()));
    }

    public static GameAccounts.Account account(Login login, String text) {
        GameAccounts.Account account = new GameAccounts.Account();
        account.type = "MICROSOFT";
        account.uuid = login.profile().uuid().replace("-", "");
        account.name = login.profile().username();
        account.skinUrl = login.profile().skinUrl();
        account.slim = login.profile().slim();
        String microsoftRefreshToken = login.tokens().microsoftRefreshToken();
        account.refreshToken = microsoftRefreshToken != null ? microsoftRefreshToken : (text == null ? "" : text);
        account.accessToken = login.tokens().minecraftAccessToken();
        account.accessExpiresAt = login.tokens().minecraftAccessTokenExpiresAt();
        return account;
    }

    public static GameAccounts.Account renew(GameAccounts.Account account2) throws IOException, InterruptedException, LoginException {
        if (account2.refreshToken.isBlank()) {
            throw new LoginException("MICROSOFT_REAUTH_REQUIRED");
        } else {
            try {
                return account(signIn(refresh(account2.refreshToken)), account2.refreshToken);
            } catch (LoginException exception) {
                if ("invalid_grant".equals(exception.getMessage())) {
                    throw new LoginException("MICROSOFT_REAUTH_REQUIRED");
                } else {
                    throw exception;
                }
            }
        }
    }

    private static String urlEncode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static Map<String, String> parseQuery(String text) {
        Map<String, String> map = new HashMap<>();
        int i = text.indexOf(63);
        if (i < 0) {
            return map;
        } else {
            for (String text2 : text.substring(i + 1).split("&")) {
                int i2 = text2.indexOf(61);
                if (i2 > 0) {
                    map.put(
                        URLDecoder.decode(text2.substring(0, i2), StandardCharsets.UTF_8),
                        URLDecoder.decode(text2.substring(i2 + 1), StandardCharsets.UTF_8)
                    );
                }
            }

            return map;
        }
    }

    private static String resultPage(boolean flag) {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>Zelesta</title><style>body{margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:#0e0e11;color:#ececf1;font-family:Segoe UI,system-ui,sans-serif}div{text-align:center}h1{font-size:22px;font-weight:600;margin:0 0 8px}p{margin:0;color:#9a9aa6;font-size:14px}</style></head><body><div><h1>"
            + (flag ? "You're signed in" : "Sign-in didn't finish")
            + "</h1><p>"
            + (flag ? "Go back to Zelesta. You can close this tab." : "Go back to Zelesta and try again.")
            + "</p></div></body></html>";
    }

    private static MicrosoftToken parseMicrosoftToken(JsonObject json) {
        long currentTimeMillis = System.currentTimeMillis();
        return new MicrosoftToken(
            json.get("access_token").getAsString(),
            json.has("refresh_token") ? json.get("refresh_token").getAsString() : null,
            currentTimeMillis + json.get("expires_in").getAsLong() * 1000L
        );
    }

    private static MinecraftToken authenticateMinecraft(String text) throws IOException, InterruptedException, LoginException {
        JsonObject json = postJson(
            "https://user.auth.xboxlive.com/user/authenticate",
            Map.of(
                "Properties",
                Map.of("AuthMethod", "RPS", "SiteName", "user.auth.xboxlive.com", "RpsTicket", "d=" + text),
                "RelyingParty",
                "http://auth.xboxlive.com",
                "TokenType",
                "JWT"
            ),
            false
        );
        String token = json.get("Token").getAsString();
        String uhs = json.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
        JsonObject json2 = postJson(
            "https://xsts.auth.xboxlive.com/xsts/authorize",
            Map.of(
                "Properties",
                Map.of("SandboxId", "RETAIL", "UserTokens", List.<String>of(token)),
                "RelyingParty",
                "rp://api.minecraftservices.com/",
                "TokenType",
                "JWT"
            ),
            true
        );
        if (!json2.has("XErr")) {
            JsonObject json3 = postJson(
                "https://api.minecraftservices.com/authentication/login_with_xbox",
                Map.of("identityToken", "XBL3.0 x=" + uhs + ";" + json2.get("Token").getAsString()),
                false
            );
            long currentTimeMillis = System.currentTimeMillis();
            return new MinecraftToken(
                json3.get("access_token").getAsString(), currentTimeMillis + json3.get("expires_in").getAsLong() * 1000L
            );
        } else {
            long xErr = json2.get("XErr").getAsLong();
            String text5;
            if (xErr == 2148916233L) {
                text5 = "NO_XBOX_ACCOUNT";
            } else if (xErr == 2148916235L) {
                text5 = "XBOX_UNAVAILABLE_IN_REGION";
            } else if (xErr == 2148916236L || xErr == 2148916237L) {
                text5 = "ADULT_VERIFICATION_REQUIRED";
            } else if (xErr == 2148916238L) {
                text5 = "CHILD_ACCOUNT_NEEDS_FAMILY";
            } else {
                text5 = "XSTS_ERROR_" + xErr;
            }

            throw new LoginException(text5);
        }
    }

    private static MinecraftProfile fetchProfile(String text) throws IOException, InterruptedException, LoginException {
        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile"))
            .header("Authorization", "Bearer " + text)
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(15L))
            .GET()
            .build();
        HttpResponse<String> httpResponse = HTTP_CLIENT.send(httpRequest, BodyHandlers.ofString());
        if (httpResponse.statusCode() == 404) {
            throw new LoginException("GAME_NOT_OWNED");
        } else {
            JsonObject json = parseObject(httpResponse.body());
            if (httpResponse.statusCode() >= 400) {
                throw new LoginException(errorCode(json, httpResponse.statusCode()));
            } else {
                String skinUrl = "";
                boolean slim = false;
                if (json.has("skins")) {
                    for (JsonElement jsonElement : json.getAsJsonArray("skins")) {
                        JsonObject json2 = jsonElement.getAsJsonObject();
                        if (json2.has("state") && "ACTIVE".equals(json2.get("state").getAsString()) && json2.has("url")) {
                            skinUrl = json2.get("url").getAsString();
                            slim = json2.has("variant") && "SLIM".equalsIgnoreCase(json2.get("variant").getAsString());
                        }
                    }
                }

                return new MinecraftProfile(json.get("id").getAsString(), json.get("name").getAsString(), skinUrl, slim);
            }
        }
    }

    private static void requireConfigured() throws LoginException {
        if (!configured()) {
            throw new LoginException("MICROSOFT_NOT_CONFIGURED");
        }
    }

    private static JsonObject postJson(String text, Map<String, Object> map, boolean flag) throws IOException, InterruptedException, LoginException {
        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(15L))
            .POST(BodyPublishers.ofString(GSON.toJson(map)))
            .build();
        HttpResponse<String> httpResponse = HTTP_CLIENT.send(httpRequest, BodyHandlers.ofString());
        JsonObject json = parseObject(httpResponse.body());
        if (httpResponse.statusCode() < 400 || flag && json.has("XErr")) {
            return json;
        } else {
            throw new LoginException(errorCode(json, httpResponse.statusCode()));
        }
    }

    private static JsonObject postForm(String text, Map<String, String> map) throws IOException, InterruptedException, LoginException {
        StringBuilder builder = new StringBuilder();

        for (Entry<String, String> entry : map.entrySet()) {
            if (!builder.isEmpty()) {
                builder.append('&');
            }

            builder.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                .append('=')
                .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }

        HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(15L))
            .POST(BodyPublishers.ofString(builder.toString()))
            .build();
        HttpResponse<String> httpResponse = HTTP_CLIENT.send(httpRequest, BodyHandlers.ofString());
        JsonObject json = parseObject(httpResponse.body());
        if (httpResponse.statusCode() >= 400) {
            throw new LoginException(errorCode(json, httpResponse.statusCode()));
        } else {
            return json;
        }
    }

    private static JsonObject parseObject(String text) {
        try {
            JsonElement string = JsonParser.parseString(text);
            return string.isJsonObject() ? string.getAsJsonObject() : new JsonObject();
        } catch (Exception exception) {
            return new JsonObject();
        }
    }

    private static String errorCode(JsonObject json, int i) {
        return json.has("error") && json.get("error").isJsonPrimitive() ? json.get("error").getAsString() : "HTTP_" + i;
    }

    public static final class BrowserLogin implements AutoCloseable {
        private final ServerSocket serverSocket = new ServerSocket(0, 8, InetAddress.getLoopbackAddress());
        private final String state;
        private final String redirectUri;

        private BrowserLogin() throws IOException {
            this.serverSocket.setSoTimeout(500);
            byte[] bytes = new byte[16];
            new SecureRandom().nextBytes(bytes);
            this.state = HexFormat.of().formatHex(bytes);
            this.redirectUri = "http://localhost:" + this.serverSocket.getLocalPort() + MicrosoftAuth.REDIRECT_PATH;
        }

        public String url() {
            return "https://login.live.com/oauth20_authorize.srf?client_id="
                + MicrosoftAuth.urlEncode(MicrosoftAuth.CLIENT_ID)
                + "&response_type=code&scope="
                + MicrosoftAuth.urlEncode("XboxLive.signin XboxLive.offline_access").replace("+", "%20")
                + "&redirect_uri="
                + this.redirectUri
                + "&state="
                + this.state
                + "&prompt=select_account";
        }

        public MicrosoftToken await(BooleanSupplier booleanSupplier) throws IOException, InterruptedException, LoginException {
            long l = System.currentTimeMillis() + 300000L;

            while (System.currentTimeMillis() < l) {
                if (booleanSupplier.getAsBoolean()) {
                    throw new LoginException("CANCELLED");
                }

                Socket socket;
                try {
                    socket = this.serverSocket.accept();
                } catch (SocketTimeoutException exception) {
                    continue;
                }


                Map<String, String> callback;
                try {
                    socket.setSoTimeout(5000);
                    callback = this.readCallback(socket);
                } catch (Throwable throwable) {
                    if (socket != null) {
                        try {
                            socket.close();
                        } catch (Throwable throwable2) {
                            throwable.addSuppressed(throwable2);
                        }
                    }

                    throw throwable;
                }

                if (socket != null) {
                    socket.close();
                }

                if (callback != null) {
                    if (callback.containsKey("error")) {
                        throw new LoginException(callback.get("error"));
                    }

                    String code = callback.get("code");
                    if (code != null && !code.isBlank()) {
                        return MicrosoftAuth.parseMicrosoftToken(
                            MicrosoftAuth.postForm(
                                "https://login.live.com/oauth20_token.srf",
                                Map.of(
                                    "client_id",
                                    MicrosoftAuth.CLIENT_ID,
                                    "code",
                                    code,
                                    "grant_type",
                                    "authorization_code",
                                    "redirect_uri",
                                    this.redirectUri,
                                    "scope",
                                    "XboxLive.signin XboxLive.offline_access"
                                )
                            )
                        );
                    }

                    throw new LoginException("NO_CODE");
                }
            }

            throw new LoginException("expired_token");
        }

        private Map<String, String> readCallback(Socket socket) throws IOException {
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1));
            String line = bufferedReader.readLine();

            String text3;
            do {
                text3 = bufferedReader.readLine();
            } while (text3 != null && !text3.isEmpty());

            String[] strings = line == null ? new String[0] : line.split(" ");
            Map<String, String> map = null;
            if (strings.length >= 2 && strings[0].equals("GET") && strings[1].startsWith(MicrosoftAuth.REDIRECT_PATH)) {
                Map<String, String> map2 = MicrosoftAuth.parseQuery(strings[1]);
                if (this.state.equals(map2.get("state")) && (map2.containsKey("code") || map2.containsKey("error"))) {
                    map = map2;
                }
            }

            boolean flag = map != null && map.containsKey("code");
            String text4 = map == null ? "" : MicrosoftAuth.resultPage(flag);
            String text5 = map == null ? "404 Not Found" : "200 OK";
            byte[] bytes = text4.getBytes(StandardCharsets.UTF_8);
            OutputStream outputStream = socket.getOutputStream();
            outputStream.write(
                ("HTTP/1.1 "
                        + text5
                        + "\r\nContent-Type: text/html; charset=UTF-8\r\nContent-Length: "
                        + bytes.length
                        + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1)
            );
            outputStream.write(bytes);
            outputStream.flush();
            return map;
        }

        @Override
        public void close() throws IOException {
            this.serverSocket.close();
        }
    }

    public record Login(MinecraftProfile profile, Tokens tokens) {
    }

    public static final class LoginException extends Exception {
        public LoginException(String text) {
            super(text);
        }
    }

    public record MicrosoftToken(String accessToken, String refreshToken, long expiresAt) {
    }

    public record MinecraftProfile(String uuid, String username, String skinUrl, boolean slim) {
    }

    public record MinecraftToken(String accessToken, long expiresAt) {
    }

    public record Tokens(String microsoftRefreshToken, String minecraftAccessToken, long minecraftAccessTokenExpiresAt) {
    }
}
