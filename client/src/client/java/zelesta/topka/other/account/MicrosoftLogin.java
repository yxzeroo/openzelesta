package zelesta.topka.other.account;

import com.google.gson.JsonArray;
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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class MicrosoftLogin {
    private static final String CLIENT_ID = System.getProperty("zelesta.msa.clientId", "54fd49e4-2103-4044-9603-2b028c814ec3");
    private static final String REDIRECT_PATH = CLIENT_ID.equals("54fd49e4-2103-4044-9603-2b028c814ec3")
        ? "/in_game_account_switcher_long_enough_uri_to_prevent_accidental_leaks_on_screensharing_even_if_you_have_like_extremely_big_screen_though_it_might_not_mork_but_we_will_try_it_anyway_to_prevent_funny_things_from_happening_or_something"
        : "/signin";
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();

    private MicrosoftLogin() {
    }

    public static Begin begin() throws IOException {
        return new Begin();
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

    public static Account renew(Account account) throws IOException, InterruptedException, LoginException {
        if (account.refreshToken().isBlank()) {
            throw new LoginException("MICROSOFT_REAUTH_REQUIRED");
        } else {
            try {
                MsTokens data = readTokens(
                    postForm(
                        "https://login.live.com/oauth20_token.srf",
                        Map.of(
                            "grant_type",
                            "refresh_token",
                            "client_id",
                            CLIENT_ID,
                            "refresh_token",
                            account.refreshToken(),
                            "scope",
                            "XboxLive.signin XboxLive.offline_access"
                        )
                    )
                );
                return signInToMinecraft(data, account.refreshToken());
            } catch (LoginException exception) {
                if ("invalid_grant".equals(exception.getMessage())) {
                    throw new LoginException("MICROSOFT_REAUTH_REQUIRED");
                } else {
                    throw exception;
                }
            }
        }
    }

    public static String describe(String text) {
        switch (text == null ? "" : text) {
            case "GAME_NOT_OWNED":
                return "This Microsoft account doesn't own Minecraft.";
            case "NETWORK":
                return "Couldn't reach Microsoft. Check your connection.";
            case "ADULT_VERIFICATION_REQUIRED":
                return "Microsoft needs age verification for this account.";
            case "access_denied":
            case "authorization_declined":
                return "Sign-in was declined in the browser.";
            case "MICROSOFT_REAUTH_REQUIRED":
                return "This saved sign-in expired. Remove the account and add it again.";
            case "CHILD_ACCOUNT_NEEDS_FAMILY":
                return "A parent must add this account to a Microsoft family group.";
            case "expired_token":
                return "Sign-in took too long. Try again.";
            case "NO_XBOX_ACCOUNT":
                return "This Microsoft account has no Xbox profile. Create one at xbox.com.";
            case "XBOX_UNAVAILABLE_IN_REGION":
                return "Xbox Live isn't available in this account's country.";
        }

        return "Microsoft sign-in failed (" + text + ").";
    }

    private static MsTokens readTokens(JsonObject json) {
        return new MsTokens(
            json.get("access_token").getAsString(), json.has("refresh_token") ? json.get("refresh_token").getAsString() : ""
        );
    }

    private static Account signInToMinecraft(MsTokens data, String text) throws IOException, InterruptedException, LoginException {
        JsonObject json = new JsonObject();
        json.addProperty("AuthMethod", "RPS");
        json.addProperty("SiteName", "user.auth.xboxlive.com");
        json.addProperty("RpsTicket", "d=" + data.access());
        JsonObject json2 = new JsonObject();
        json2.add("Properties", json);
        json2.addProperty("RelyingParty", "http://auth.xboxlive.com");
        json2.addProperty("TokenType", "JWT");
        JsonObject json3 = postJson("https://user.auth.xboxlive.com/user/authenticate", json2, false);
        String token = json3.get("Token").getAsString();
        String uhs = json3.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
        JsonArray jsonArray = new JsonArray();
        jsonArray.add(token);
        JsonObject json4 = new JsonObject();
        json4.addProperty("SandboxId", "RETAIL");
        json4.add("UserTokens", jsonArray);
        JsonObject json5 = new JsonObject();
        json5.add("Properties", json4);
        json5.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        json5.addProperty("TokenType", "JWT");
        JsonObject json6 = postJson("https://xsts.auth.xboxlive.com/xsts/authorize", json5, true);
        if (json6.has("XErr")) {
            long xErr = json6.get("XErr").getAsLong();
            throw new LoginException(
                xErr == 2148916233L
                    ? "NO_XBOX_ACCOUNT"
                    : (
                        xErr == 2148916235L
                            ? "XBOX_UNAVAILABLE_IN_REGION"
                            : (
                                xErr != 2148916236L && xErr != 2148916237L
                                    ? (xErr == 2148916238L ? "CHILD_ACCOUNT_NEEDS_FAMILY" : "XSTS_ERROR_" + xErr)
                                    : "ADULT_VERIFICATION_REQUIRED"
                            )
                    )
            );
        } else {
            JsonObject json7 = new JsonObject();
            json7.addProperty("identityToken", "XBL3.0 x=" + uhs + ";" + json6.get("Token").getAsString());
            JsonObject json8 = postJson("https://api.minecraftservices.com/authentication/login_with_xbox", json7, false);
            String accessToken = json8.get("access_token").getAsString();
            long accessExpiresAt = System.currentTimeMillis() + json8.get("expires_in").getAsLong() * 1000L;
            HttpResponse<String> httpResponse = send(
                HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile"))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(15L))
                    .GET()
                    .build()
            );
            if (httpResponse.statusCode() == 404) {
                throw new LoginException("GAME_NOT_OWNED");
            } else {
                JsonObject json9 = parseObject(httpResponse.body());
                if (httpResponse.statusCode() >= 400) {
                    throw new LoginException(errorCode(json9, httpResponse.statusCode()));
                } else {
                    String skinUrl = "";
                    boolean slim = false;
                    if (json9.has("skins")) {
                        for (JsonElement jsonElement : json9.getAsJsonArray("skins")) {
                            JsonObject json10 = jsonElement.getAsJsonObject();
                            if (json10.has("state") && "ACTIVE".equals(json10.get("state").getAsString()) && json10.has("url")) {
                                skinUrl = json10.get("url").getAsString();
                                slim = json10.has("variant") && "SLIM".equalsIgnoreCase(json10.get("variant").getAsString());
                            }
                        }
                    }

                    String text5 = json9.get("id").getAsString().replace("-", "");
                    UUID uuid = new UUID(
                        Long.parseUnsignedLong(text5.substring(0, 16), 16), Long.parseUnsignedLong(text5.substring(16), 16)
                    );
                    String refreshToken = data.refresh().isBlank() ? text : data.refresh();
                    return new Account(true, json9.get("name").getAsString(), uuid, refreshToken, accessToken, accessExpiresAt, skinUrl, slim);
                }
            }
        }
    }

    private static JsonObject postJson(String text, JsonObject json, boolean flag) throws IOException, InterruptedException, LoginException {
        HttpResponse<String> httpResponse = send(
            HttpRequest.newBuilder(URI.create(text))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(15L))
                .POST(BodyPublishers.ofString(json.toString()))
                .build()
        );
        JsonObject json2 = parseObject(httpResponse.body());
        if (httpResponse.statusCode() < 400 || flag && json2.has("XErr")) {
            return json2;
        } else {
            throw new LoginException(errorCode(json2, httpResponse.statusCode()));
        }
    }

    private static JsonObject postForm(String text, Map<String, String> map) throws IOException, InterruptedException, LoginException {
        Map<String, String> map2 = new LinkedHashMap<>(map);
        StringBuilder builder = new StringBuilder();

        for (Entry<String, String> entry : map2.entrySet()) {
            if (!builder.isEmpty()) {
                builder.append('&');
            }

            builder.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                .append('=')
                .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }

        HttpResponse<String> httpResponse = send(
            HttpRequest.newBuilder(URI.create(text))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(15L))
                .POST(BodyPublishers.ofString(builder.toString()))
                .build()
        );
        JsonObject json = parseObject(httpResponse.body());
        if (httpResponse.statusCode() >= 400) {
            throw new LoginException(errorCode(json, httpResponse.statusCode()));
        } else {
            return json;
        }
    }

    private static HttpResponse<String> send(HttpRequest httpRequest) throws InterruptedException, LoginException {
        try {
            return HTTP_CLIENT.send(httpRequest, BodyHandlers.ofString());
        } catch (IOException exception) {
            throw new LoginException("NETWORK");
        }
    }

    private static JsonObject parseObject(String text) {
        try {
            JsonElement string = JsonParser.parseString(text);
            return string.isJsonObject() ? string.getAsJsonObject() : new JsonObject();
        } catch (RuntimeException exception) {
            return new JsonObject();
        }
    }

    private static String errorCode(JsonObject json, int i) {
        return json.has("error") && json.get("error").isJsonPrimitive() ? json.get("error").getAsString() : "HTTP_" + i;
    }

    @Environment(EnvType.CLIENT)
    public static final class Begin implements AutoCloseable {
        private final ServerSocket serverSocket = new ServerSocket(0, 8, InetAddress.getLoopbackAddress());
        private final String state;
        private final String redirectUri;

        private Begin() throws IOException {
            this.serverSocket.setSoTimeout(500);
            byte[] bytes = new byte[16];
            new SecureRandom().nextBytes(bytes);
            this.state = HexFormat.of().formatHex(bytes);
            this.redirectUri = "http://localhost:" + this.serverSocket.getLocalPort() + MicrosoftLogin.REDIRECT_PATH;
        }

        public String url() {
            return "https://login.live.com/oauth20_authorize.srf?client_id="
                + URLEncoder.encode(MicrosoftLogin.CLIENT_ID, StandardCharsets.UTF_8)
                + "&response_type=code&scope="
                + URLEncoder.encode("XboxLive.signin XboxLive.offline_access", StandardCharsets.UTF_8).replace("+", "%20")
                + "&redirect_uri="
                + this.redirectUri
                + "&state="
                + this.state
                + "&prompt=select_account";
        }

        public Account finish(BooleanSupplier booleanSupplier) throws IOException, InterruptedException, LoginException {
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
                try (socket) {
                    socket.setSoTimeout(5000);
                    callback = this.readCallback(socket);
                }

                if (callback != null) {
                    if (callback.containsKey("error")) {
                        throw new LoginException(callback.get("error"));
                    }

                    String code = callback.get("code");
                    if (code != null && !code.isBlank()) {
                        Map<String, String> map2 = new LinkedHashMap<>();
                        map2.put("client_id", MicrosoftLogin.CLIENT_ID);
                        map2.put("code", code);
                        map2.put("grant_type", "authorization_code");
                        map2.put("redirect_uri", this.redirectUri);
                        map2.put("scope", "XboxLive.signin XboxLive.offline_access");
                        return MicrosoftLogin.signInToMinecraft(
                            MicrosoftLogin.readTokens(
                                MicrosoftLogin.postForm("https://login.live.com/oauth20_token.srf", map2)
                            ),
                            ""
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
            if (strings.length >= 2 && strings[0].equals("GET") && strings[1].startsWith(MicrosoftLogin.REDIRECT_PATH)) {
                Map<String, String> map2 = MicrosoftLogin.parseQuery(strings[1]);
                if (this.state.equals(map2.get("state")) && (map2.containsKey("code") || map2.containsKey("error"))) {
                    map = map2;
                }
            }

            boolean flag = map != null && map.containsKey("code");
            byte[] bytes = (map == null ? "" : MicrosoftLogin.resultPage(flag)).getBytes(StandardCharsets.UTF_8);
            OutputStream outputStream = socket.getOutputStream();
            outputStream.write(
                ("HTTP/1.1 "
                        + (map == null ? "404 Not Found" : "200 OK")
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

    @Environment(EnvType.CLIENT)
    private record MsTokens(String access, String refresh) {
    }

    @Environment(EnvType.CLIENT)
    public static final class LoginException extends Exception {
        public LoginException(String text) {
            super(text);
        }
    }
}
