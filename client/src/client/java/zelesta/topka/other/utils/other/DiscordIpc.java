package zelesta.topka.other.utils.other;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class DiscordIpc implements Closeable {
    private static final int OP_HANDSHAKE = 0;
    private static final int OP_FRAME = 1;
    private static final int OP_CLOSE = 2;
    private static final int OP_PING = 3;
    private static final int OP_PONG = 4;
    private static final int PIPE_COUNT = 10;
    private static final int MAX_PAYLOAD_BYTES = 65528;
    private final Callback callback;
    private JsonObject user;

    private DiscordIpc(Callback callback) {
        this.callback = callback;
    }

    public static DiscordIpc open(String text) throws IOException {
        IOException exception = new IOException("Discord is not running");

        for (int i = 0; i < PIPE_COUNT; i++) {
            Callback pipe;
            try {
                pipe = openPipe(i);
            } catch (IOException exception2) {
                continue;
            }

            DiscordIpc discordIpc = new DiscordIpc(pipe);

            try {
                JsonObject json = new JsonObject();
                json.addProperty("v", 1);
                json.addProperty("client_id", text);
                discordIpc.writeFrame(0, json);
                JsonObject jsonObject = discordIpc.readMessage();
                discordIpc.checkForError(jsonObject);
                if (jsonObject.has("data") && jsonObject.get("data").isJsonObject() && jsonObject.getAsJsonObject("data").has("user")) {
                    discordIpc.user = jsonObject.getAsJsonObject("data").getAsJsonObject("user");
                }

                return discordIpc;
            } catch (RuntimeException | IOException exception3) {
                exception = exception3 instanceof IOException exception4 ? exception4 : new IOException("Malformed Discord handshake", exception3);
                discordIpc.close();
            }
        }

        throw exception;
    }

    public JsonObject user() {
        return this.user;
    }

    public void setActivity(JsonObject activity) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("pid", ProcessHandle.current().pid());
        json.add("activity", activity);
        JsonObject json2 = new JsonObject();
        json2.addProperty("cmd", "SET_ACTIVITY");
        json2.addProperty("nonce", UUID.randomUUID().toString());
        json2.add("args", json);
        this.writeFrame(1, json2);
        this.checkForError(this.readMessage());
    }

    @Override
    public void close() throws IOException {
        this.callback.close();
    }

    private void checkForError(JsonObject json) throws IOException {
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
            this.callback.write(byteBuffer.array());
        }
    }

    private JsonObject readMessage() throws IOException {
        while (true) {
            byte[] bytes = new byte[8];
            this.callback.readFully(bytes);
            ByteBuffer byteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            int intValue = byteBuffer.getInt();
            int intValue2 = byteBuffer.getInt();
            if (intValue2 < 0 || intValue2 > MAX_PAYLOAD_BYTES) {
                throw new IOException("Invalid Discord frame length: " + intValue2);
            }

            byte[] bytes2 = new byte[intValue2];
            this.callback.readFully(bytes2);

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

    private static Callback openPipe(int i) throws IOException {
        String text = "discord-ipc-" + i;
        if (System.getProperty("os.name", "").startsWith("Windows")) {
            return new WindowsPipe(new RandomAccessFile("\\\\.\\pipe\\" + text, "rw"));
        } else {
            for (String text2 : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
                String text3 = System.getenv(text2);
                if (text3 != null && Files.exists(Path.of(text3, text))) {
                    return UnixSocketPipe.open(Path.of(text3, text));
                }
            }

            return UnixSocketPipe.open(Path.of("/tmp", text));
        }
    }

    @Environment(EnvType.CLIENT)
    private interface Callback extends Closeable {
        void write(byte[] bytes) throws IOException;

        void readFully(byte[] bytes) throws IOException;
    }

    @Environment(EnvType.CLIENT)
    private record UnixSocketPipe(SocketChannel channel) implements Callback {
        static UnixSocketPipe open(Path path) throws IOException {
            SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);

            try {
                channel.connect(UnixDomainSocketAddress.of(path));
            } catch (IOException exception) {
                channel.close();
                throw exception;
            }

            return new UnixSocketPipe(channel);
        }

        @Override
        public void write(byte[] bytes) throws IOException {
            ByteBuffer byteBuffer = ByteBuffer.wrap(bytes);

            while (byteBuffer.hasRemaining()) {
                this.channel.write(byteBuffer);
            }
        }

        @Override
        public void readFully(byte[] bytes) throws IOException {
            ByteBuffer byteBuffer = ByteBuffer.wrap(bytes);

            while (byteBuffer.hasRemaining()) {
                if (this.channel.read(byteBuffer) < 0) {
                    throw new EOFException("Discord pipe closed");
                }
            }
        }

        @Override
        public void close() throws IOException {
            this.channel.close();
        }
    }

    @Environment(EnvType.CLIENT)
    private record WindowsPipe(RandomAccessFile file) implements Callback {
        @Override
        public void write(byte[] bytes) throws IOException {
            this.file.write(bytes);
        }

        @Override
        public void readFully(byte[] bytes) throws IOException {
            this.file.readFully(bytes);
        }

        @Override
        public void close() throws IOException {
            this.file.close();
        }
    }
}
