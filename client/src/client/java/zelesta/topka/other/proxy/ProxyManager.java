package zelesta.topka.other.proxy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import zelesta.topka.other.config.ZelestaPaths;

@Environment(EnvType.CLIENT)
public class ProxyManager {
    private static final Path PATH = ZelestaPaths.ROOT.resolve("proxy.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int TIMEOUT_MS = 6000;
    private static final int TEST_THREADS = 8;
    private final List<Proxy> proxies = new CopyOnWriteArrayList<>();
    private final ExecutorService checkExecutor = Executors.newFixedThreadPool(
        TEST_THREADS, Thread.ofVirtual().name("zelesta-ProxyTest-", 0L).factory()
    );
    private final AtomicInteger remainingChecks = new AtomicInteger();
    private String activeKey = "";

    public void init() {
        this.load();
    }

    public List<Proxy> proxies() {
        return this.proxies;
    }

    public Proxy getActive() {
        return this.proxies.stream().filter(proxy -> proxy.key().equals(this.activeKey)).findFirst().orElse(null);
    }

    public boolean isTesting() {
        return this.remainingChecks.get() > 0;
    }

    public boolean add(Proxy proxy) {
        if (proxy != null && !this.isDuplicate(proxy)) {
            this.proxies.add(0, proxy);
            this.sortByFavorite();
            this.save();
            return true;
        } else {
            return false;
        }
    }

    public int[] addAll(List<Proxy> proxies) {
        int i = 0;
        int i2 = 0;

        for (Proxy proxy : proxies) {
            if (this.isDuplicate(proxy)) {
                i2++;
            } else {
                this.proxies.add(0, proxy);
                i++;
            }
        }

        if (i > 0) {
            this.sortByFavorite();
            this.save();
        }

        return new int[]{i, i2};
    }

    public void remove(Proxy proxy) {
        if (this.proxies.remove(proxy)) {
            if (proxy.key().equals(this.activeKey)) {
                this.activeKey = "";
            }

            this.save();
        }
    }

    public int removeFailed() {
        int i = this.proxies.size();
        this.proxies.removeIf(proxy -> !proxy.isFavorite() && proxy.getStatus() == Proxy.Status.FAIL);
        int i2 = i - this.proxies.size();
        if (i2 > 0) {
            if (this.getActive() == null) {
                this.activeKey = "";
            }

            this.save();
        }

        return i2;
    }

    public boolean clear() {
        if (this.proxies.isEmpty()) {
            return false;
        } else {
            this.proxies.clear();
            this.activeKey = "";
            this.save();
            return true;
        }
    }

    public void toggleFavorite(Proxy proxy) {
        proxy.setFavorite(!proxy.isFavorite());
        this.sortByFavorite();
        this.save();
    }

    public void toggleActive(Proxy proxy) {
        this.activeKey = proxy.key().equals(this.activeKey) ? "" : proxy.key();
        this.save();
    }

    public void test(Proxy proxy) {
        if (proxy.getStatus() != Proxy.Status.CHECKING) {
            this.checkExecutor.execute(() -> {
                this.testProxy(proxy);
                this.save();
            });
        }
    }

    public void testAll() {
        if (this.remainingChecks.get() <= 0) {
            List<Proxy> proxies = new ArrayList<>(this.proxies);
            if (!proxies.isEmpty()) {
                this.remainingChecks.set(proxies.size());

                for (Proxy proxy : proxies) {
                    if (proxy.getStatus() == Proxy.Status.CHECKING) {
                        this.remainingChecks.decrementAndGet();
                    } else {
                        this.checkExecutor.execute(() -> {
                            try {
                                this.testProxy(proxy);
                            } finally {
                                if (this.remainingChecks.decrementAndGet() == 0) {
                                    this.save();
                                }
                            }
                        });
                    }
                }
            }
        }
    }

    public int countOnline() {
        return (int)this.proxies.stream().filter(proxy -> proxy.getStatus() == Proxy.Status.OK).count();
    }

    private void testProxy(Proxy proxy) {
        proxy.setStatus(Proxy.Status.CHECKING);
        long currentTimeMillis = System.currentTimeMillis();

        boolean flag;
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(proxy.getHost(), proxy.getPort()), 6000);
            flag = proxy.getType() != Proxy.Type.SOCKS5 || answersSocks5(socket);
        } catch (IOException exception) {
            flag = false;
        }

        proxy.setPing((int)(System.currentTimeMillis() - currentTimeMillis));
        proxy.setStatus(flag ? Proxy.Status.OK : Proxy.Status.FAIL);
    }

    private static boolean answersSocks5(Socket socket) throws IOException {
        socket.setSoTimeout(6000);
        OutputStream outputStream = socket.getOutputStream();
        InputStream inputStream = socket.getInputStream();
        outputStream.write(new byte[]{5, 2, 0, 2});
        outputStream.flush();
        int read = inputStream.read();
        int read2 = inputStream.read();
        return read == 5 && (read2 == 0 || read2 == 2);
    }

    private boolean isDuplicate(Proxy proxy) {
        return this.proxies.stream().anyMatch(proxy2 -> proxy2.sameEndpoint(proxy));
    }

    private void sortByFavorite() {
        this.proxies.sort((proxy, proxy2) -> Boolean.compare(proxy2.isFavorite(), proxy.isFavorite()));
    }

    private synchronized void save() {
        JsonObject json = new JsonObject();
        json.addProperty("active", this.activeKey);
        JsonArray jsonArray = new JsonArray();

        for (Proxy proxy : this.proxies) {
            JsonObject json2 = new JsonObject();
            json2.addProperty("type", proxy.getType().name());
            json2.addProperty("host", proxy.getHost());
            json2.addProperty("port", proxy.getPort());
            json2.addProperty("user", proxy.getUser());
            json2.addProperty("pass", proxy.getPass());
            json2.addProperty("favorite", proxy.isFavorite());
            json2.addProperty("status", proxy.getStatus().name());
            json2.addProperty("ping", proxy.getPing());
            jsonArray.add(json2);
        }

        json.add("proxies", jsonArray);

        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson((JsonElement)json), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    private synchronized void load() {
        if (Files.exists(PATH)) {
            try {
                String string = Files.readString(PATH, StandardCharsets.UTF_8);
                if (string.isBlank()) {
                    return;
                }

                JsonObject json = JsonParser.parseString(string).getAsJsonObject();
                this.activeKey = json.has("active") && !json.get("active").isJsonNull() ? json.get("active").getAsString() : "";
                List<Proxy> proxies = new ArrayList<>();
                if (json.has("proxies") && json.get("proxies").isJsonArray()) {
                    for (JsonElement jsonElement : json.getAsJsonArray("proxies")) {
                        Proxy proxy = this.parseProxy(jsonElement);
                        if (proxy != null) {
                            proxies.add(proxy);
                        }
                    }
                }

                this.proxies.clear();
                this.proxies.addAll(proxies);
            } catch (RuntimeException | IOException exception) {
                exception.printStackTrace();
            }
        }
    }

    private Proxy parseProxy(JsonElement jsonElement) {
        if (jsonElement != null && jsonElement.isJsonObject()) {
            JsonObject json = jsonElement.getAsJsonObject();
            String host = readString(json, "host");
            int port = readInt(json, "port");
            if (!host.isEmpty() && port >= 1 && port <= 65535) {
                Proxy proxy = new Proxy(
                    parseType(readString(json, "type")),
                    host,
                    port,
                    readString(json, "user"),
                    readString(json, "pass")
                );
                proxy.setFavorite(readBoolean(json, "favorite"));
                proxy.setStatus(parseStatus(readString(json, "status")));
                proxy.setPing(readInt(json, "ping"));
                return proxy;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private static String readString(JsonObject json, String text2) {
        return json.has(text2) && json.get(text2).isJsonPrimitive() ? json.get(text2).getAsString() : "";
    }

    private static int readInt(JsonObject json, String text2) {
        return json.has(text2) && json.get(text2).isJsonPrimitive() ? json.get(text2).getAsInt() : 0;
    }

    private static boolean readBoolean(JsonObject json, String text2) {
        return json.has(text2) && json.get(text2).isJsonPrimitive() && json.get(text2).getAsBoolean();
    }

    private static Proxy.Type parseType(String name) {
        try {
            return Proxy.Type.valueOf(name);
        } catch (IllegalArgumentException exception) {
            return Proxy.Type.SOCKS5;
        }
    }

    private static Proxy.Status parseStatus(String name) {
        try {
            return Proxy.Status.valueOf(name);
        } catch (IllegalArgumentException exception) {
            return Proxy.Status.UNKNOWN;
        }
    }
}
