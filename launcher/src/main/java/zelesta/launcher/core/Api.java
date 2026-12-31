package zelesta.launcher.core;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpClient.Version;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Callable;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

public final class Api {
    private static volatile String sessionToken;
    private static final Gson GSON = new Gson();
    private static final HttpClient DOWNLOAD_CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10L))
        .followRedirects(Redirect.NORMAL)
        .build();
    private static final HttpClient PINNED_CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10L))
        .followRedirects(Redirect.NORMAL)
        .sslContext(createPinnedSslContext())
        .build();

    public static void setSessionToken(String sessionToken2) {
        sessionToken = sessionToken2;
    }

    public static String getSessionToken() {
        return sessionToken;
    }

    private Api() {
    }

    private static SSLContext createPinnedSslContext() {
        try {
            SSLContext sslContext;
            try (InputStream resourceAsStream = Api.class.getResourceAsStream("/zelesta/launcher/pinned-roots.pem")) {
                KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
                keyStore.load(null, null);
                int i = 0;

                for (Certificate generateCertificate : CertificateFactory.getInstance("X.509").generateCertificates(resourceAsStream)) {
                    keyStore.setCertificateEntry("root" + i++, generateCertificate);
                }

                if (i == 0) {
                    throw new IllegalStateException("no pinned roots");
                }

                TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                trustManagerFactory.init(keyStore);
                SSLContext sslContext2 = SSLContext.getInstance("TLS");
                sslContext2.init(null, trustManagerFactory.getTrustManagers(), null);
                sslContext = sslContext2;
            }

            return sslContext;
        } catch (Exception exception) {
            throw new IllegalStateException("pinned TLS roots unavailable", exception);
        }
    }

    public static String errorCode(Exception exception) {
        return exception instanceof ApiException exception2 ? exception2.code : "";
    }

    public static JsonObject postAuthorized(String text2, Map<String, ?> map, String text3) throws ApiException, IOException, InterruptedException {
        return postJson(text2, map, text3);
    }

    public static <T> T retryOnIoError(Callable<T> callable) throws Exception {
        int i = 1;

        while (true) {
            try {
                return callable.call();
            } catch (IOException exception) {
                if (i == 5) {
                    throw exception;
                }

                Thread.sleep(500L << i);
                i++;
            }
        }
    }

    public static HttpClient downloadClient() {
        return DOWNLOAD_CLIENT;
    }

    public static JsonObject getJson(String text2) throws ApiException, IOException, InterruptedException {
        return sendForJson(apiRequest(text2).GET().build());
    }

    public static JsonObject postJson(String text2, Map<String, ?> map, String text3) throws ApiException, IOException, InterruptedException {
        return postJsonWithTimeout(text2, map, text3, Duration.ofSeconds(20L));
    }

    public static JsonObject postJsonWithTimeout(String text2, Map<String, ?> map, String text3, Duration duration) throws ApiException, IOException, InterruptedException {
        Builder builder = apiRequest(text2)
            .timeout(duration)
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString(GSON.toJson(map)));
        if (text3 != null) {
            builder.header("Authorization", "Bearer " + text3);
        }

        return sendForJson(builder.build());
    }

    public static Builder requestBuilder(String text2) {
        Builder builder = HttpRequest.newBuilder(URI.create(text2));
        if (text2.startsWith("http://")) {
            builder.version(Version.HTTP_1_1);
        }

        return builder;
    }

    private static Builder apiRequest(String text2) {
        return requestBuilder(BuildInfo.API + text2).timeout(Duration.ofSeconds(20L)).header("User-Agent", "ZelestaLauncher/" + BuildInfo.VERSION)
            .header("X-Release-Epoch", BuildInfo.RELEASE_EPOCH_ID)
            .header("Accept", "application/json");
    }

    private static JsonObject sendForJson(HttpRequest request) throws ApiException, IOException, InterruptedException {
        // Vendor API network calls disabled (implementation kept below).
        throw new IOException("Vendor API disabled: " + request.uri());
    }

    @SuppressWarnings("unused")
    private static JsonObject sendForJsonVendor(HttpRequest request) throws ApiException, IOException, InterruptedException {
        HttpResponse<String> response = PINNED_CLIENT.send(request, BodyHandlers.ofString());

        JsonObject body;
        try {
            JsonElement element = JsonParser.parseString(response.body());
            body = element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
        } catch (Exception exception) {
            body = new JsonObject();
        }

        if (response.statusCode() >= 400) {
            String code = body.has("error") ? body.get("error").getAsString() : "HTTP_" + response.statusCode();
            throw new ApiException(response.statusCode(), code, body);
        }

        return body;
    }

    public static final class ApiException extends Exception {
        public final int status;
        public final String code;
        public final JsonObject body;

        ApiException(int status, String code, JsonObject body) {
            super(status + " " + code);
            this.status = status;
            this.code = code;
            this.body = body;
        }

        public String text(String text2) {
            JsonElement jsonElement = this.body.get(text2);
            return jsonElement != null && !jsonElement.isJsonNull() ? jsonElement.getAsString() : "";
        }
    }
}
