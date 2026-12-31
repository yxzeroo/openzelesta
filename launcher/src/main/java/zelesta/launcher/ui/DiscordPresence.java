package zelesta.launcher.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import zelesta.launcher.core.BuildInfo;
import zelesta.launcher.core.Dirs;

final class DiscordPresence implements Closeable {
    private static final Path PREFS_PATH = Dirs.ROOT.resolve("launcher-discord.properties");
    private static final long POLL_INTERVAL_MS = 5000L;
    private static final long RETRY_DELAY_MS = 20000L;
    private static final int PIPE_SLOTS = 10;
    private static final int OP_HANDSHAKE = 0;
    private static final int OP_FRAME = 1;
    private static final int OP_CLOSE = 2;
    private static final int OP_PING = 3;
    private static final int OP_PONG = 4;
    private static final int MAX_PAYLOAD_BYTES = 65528;
    private final long startEpochSeconds = System.currentTimeMillis() / 1000L;
    private final Consumer<User> userListener;
    private final String minecraftVersion;
    private final Thread thread;
    private volatile boolean enabled;
    private volatile boolean closed;
    private volatile State state = State.LAUNCHER;
    private volatile User user;
    private volatile boolean connected;
    private RandomAccessFile randomAccessFile;
    private String lastSentActivity;
    private String lastError;
    private long retryAtMillis;

    public DiscordPresence(Consumer<User> userListener) {
        this.minecraftVersion = "1.21.11";
        this.userListener = userListener;
        this.thread = Thread.ofPlatform().daemon().name("Zelesta Discord presence").start(this::runLoop);
    }

    static boolean savedEnabled() {
        Properties properties = new Properties();
        if (Files.isRegularFile(PREFS_PATH)) {
            try (InputStream inputStream = Files.newInputStream(PREFS_PATH)) {
                properties.load(inputStream);
            } catch (IOException exception) {
                System.err.println("[Launcher] Discord prefs unreadable: " + exception.getMessage());
            }
        }

        return !"false".equals(properties.getProperty("status"));
    }

    static void saveEnabled(boolean flag2) {
        Properties properties = new Properties();
        properties.setProperty("status", Boolean.toString(flag2));

        try (OutputStream outputStream = Files.newOutputStream(PREFS_PATH)) {
            properties.store(outputStream, "Zelesta launcher Discord status");
        } catch (IOException exception) {
            System.err.println("[Launcher] Discord prefs not saved: " + exception.getMessage());
        }
    }

    boolean enabled() {
        return this.enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        this.retryAtMillis = 0L;
        LockSupport.unpark(this.thread);
    }

    public void setState(State state) {
        this.state = state;
        LockSupport.unpark(this.thread);
    }

    public User user() {
        return this.user;
    }

    public boolean connected() {
        return this.connected;
    }

    @Override
    public void close() {
        this.closed = true;
        LockSupport.unpark(this.thread);
    }

    private void runLoop() {
        for (; !this.closed; LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(POLL_INTERVAL_MS))) {
            if (this.state == State.GAME) {
                this.disconnect();
            } else if (this.enabled) {
                this.refresh(true);
            } else if (this.user == null) {
                this.refresh(false);
            } else {
                this.disconnect();
            }
        }

        this.disconnect();
    }

    private void refresh(boolean flag2) {
        long currentTimeMillis = System.currentTimeMillis();
        if (this.randomAccessFile != null || currentTimeMillis >= this.retryAtMillis) {
            try {
                if (this.randomAccessFile == null) {
                    this.connect();
                }

                if (!flag2) {
                    this.disconnect();
                    return;
                }

                JsonObject jsonObject = this.buildActivity();
                String toString = jsonObject.toString();
                if (!toString.equals(this.lastSentActivity)) {
                    this.sendActivity(jsonObject);
                    this.lastSentActivity = toString;
                }

                this.lastError = null;
            } catch (RuntimeException | IOException exception) {
                if (!String.valueOf(exception.getMessage()).equals(this.lastError)) {
                    System.err.println("[Launcher] Discord presence: " + exception.getMessage());
                }

                this.lastError = String.valueOf(exception.getMessage());
                this.retryAtMillis = currentTimeMillis + RETRY_DELAY_MS;
                this.disconnect();
            }
        }
    }

    private void connect() throws IOException {
        IOException exception = new IOException("Discord is not running");

        for (int i = 0; i < PIPE_SLOTS; i++) {
            try {
                this.randomAccessFile = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
            } catch (IOException exception2) {
                continue;
            }

            try {
                JsonObject json = new JsonObject();
                json.addProperty("v", 1);
                json.addProperty("client_id", "1571320796738097294");
                this.writeFrame(0, json);
                JsonObject frame = this.readFrame();
                checkForError(frame);
                this.updateUser(parseUser(frame));
                this.connected = true;
                return;
            } catch (RuntimeException | IOException exception3) {
                exception = exception3 instanceof IOException exception4 ? exception4 : new IOException("Malformed Discord handshake", exception3);
                this.closePipe();
            }
        }

        throw exception;
    }

    private void updateUser(User user) {
        User user3 = this.user;
        this.user = user;
        if (user != null && !user.equals(user3)) {
            this.userListener.accept(user);
        }
    }

    private static User parseUser(JsonObject json) throws IOException {
        if (json.has("data") && json.get("data").isJsonObject()) {
            JsonObject data = json.getAsJsonObject("data");
            if (data.has("user") && data.get("user").isJsonObject()) {
                JsonObject user = data.getAsJsonObject("user");
                String string = stringOrNull(user, "id");
                if (string != null && string.matches("[1-9][0-9]{0,19}")) {
                    try {
                        Long.parseUnsignedLong(string);
                    } catch (NumberFormatException exception) {
                        throw new IOException("Discord user id exceeds unsigned 64-bit range", exception);
                    }

                    String avatar = stringOrNull(user, "avatar");
                    if (avatar != null && !avatar.matches("(?:a_)?[0-9a-f]{32}")) {
                        throw new IOException("Invalid Discord avatar hash");
                    } else {
                        String string3 = stringOrNull(user, "global_name");
                        if (string3 == null || string3.isBlank()) {
                            string3 = stringOrNull(user, "username");
                        }

                        return new User(string, string3 == null ? "" : string3, avatar);
                    }
                } else {
                    throw new IOException("Invalid Discord user id");
                }
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private static String stringOrNull(JsonObject json, String text4) {
        JsonElement jsonElement = json.get(text4);
        return jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString() ? jsonElement.getAsString() : null;
    }

    private JsonObject buildActivity() {
        JsonObject json = new JsonObject();
        json.addProperty("start", this.startEpochSeconds);
        JsonObject json2 = new JsonObject();
        json2.addProperty("large_image", "https://zelesta.win/brand/logo-chrome.png");
        json2.addProperty("large_text", "Zelesta Client");
        JsonArray jsonArray = new JsonArray();
        jsonArray.add(linkButton("Discord", "https://discord.gg/SBhNesHcrM"));
        jsonArray.add(linkButton("Website", BuildInfo.WEBSITE));
        JsonObject json3 = new JsonObject();
        json3.addProperty("type", 0);
        json3.addProperty("details", this.state == State.LAUNCHING ? "Starting Minecraft" : "In the launcher");
        json3.addProperty("state", "Minecraft " + this.minecraftVersion);
        json3.add("timestamps", json);
        json3.add("assets", json2);
        json3.add("buttons", jsonArray);
        return json3;
    }

    private static JsonObject linkButton(String text4, String text5) {
        JsonObject json = new JsonObject();
        json.addProperty("label", text4);
        json.addProperty("url", text5);
        return json;
    }

    private void sendActivity(JsonObject json) throws IOException {
        JsonObject json2 = new JsonObject();
        json2.addProperty("pid", ProcessHandle.current().pid());
        json2.add("activity", json);
        JsonObject json3 = new JsonObject();
        json3.addProperty("cmd", "SET_ACTIVITY");
        json3.addProperty("nonce", UUID.randomUUID().toString());
        json3.add("args", json2);
        this.writeFrame(1, json3);
        checkForError(this.readFrame());
    }

    private static void checkForError(JsonObject json) throws IOException {
        if (json.has("evt") && json.get("evt").isJsonPrimitive() && "ERROR".equals(json.get("evt").getAsString())) {
            throw new IOException("Discord refused: " + json.get("data"));
        }
    }

    private void writeFrame(int i, JsonObject json) throws IOException {
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_PAYLOAD_BYTES) {
            throw new IOException("Discord frame exceeds payload limit");
        } else {
            ByteBuffer byteBuffer = ByteBuffer.allocate(8 + bytes.length).order(ByteOrder.LITTLE_ENDIAN);
            byteBuffer.putInt(i).putInt(bytes.length).put(bytes);
            this.randomAccessFile.write(byteBuffer.array());
        }
    }

    private JsonObject readFrame() throws IOException {
        while (true) {
            byte[] bytes = new byte[8];
            this.randomAccessFile.readFully(bytes);
            ByteBuffer byteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            int intValue = byteBuffer.getInt();
            int intValue2 = byteBuffer.getInt();
            if (intValue2 < 0 || intValue2 > MAX_PAYLOAD_BYTES) {
                throw new IOException("Invalid Discord frame length: " + intValue2);
            }

            byte[] bytes2 = new byte[intValue2];
            this.randomAccessFile.readFully(bytes2);

            JsonObject json;
            try {
                json = JsonParser.parseString(new String(bytes2, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (RuntimeException exception) {
                throw new IOException("Malformed Discord frame payload", exception);
            }

            switch (intValue) {
                case 2:
                    throw new IOException("Discord closed the connection: " + json);
                case OP_PING:
                    this.writeFrame(OP_PONG, json);
                    break;
                default:
                    return json;
            }
        }
    }

    private void disconnect() {
        if (this.randomAccessFile != null) {
            this.closePipe();
            this.lastSentActivity = null;
        }
    }

    private void closePipe() {
        this.connected = false;

        try {
            this.randomAccessFile.close();
        } catch (IOException exception) {
            System.err.println("[Launcher] Discord presence close failed: " + exception.getMessage());
        }

        this.randomAccessFile = null;
    }

    public static enum State {
        LAUNCHER,
        LAUNCHING,
        GAME;
    }

    public record User(String id, String name, String avatar) {
        public String avatarUrl() {
            if (this.avatar == null) {
                return "https://cdn.discordapp.com/embed/avatars/" + ((Long.parseUnsignedLong(this.id) >>> 22) % 6L) + ".png";
            } else {
                return "https://cdn.discordapp.com/avatars/" + this.id + "/" + this.avatar + ".png?size=256";
            }
        }
    }
}
