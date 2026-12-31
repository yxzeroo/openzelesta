package zelesta.launcher.core;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class GameLink implements AutoCloseable {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final ServerSocket serverSocket;
    private final NamedPipeServer namedPipeServer;
    private final String pipeName;
    private final byte[] secret;
    private final String sessionSecret;
    private final ScheduledExecutorService heartbeatExecutor;
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile Connection connection;
    private volatile IpcCrypto ipcCrypto;
    private volatile boolean pipeConnected;
    private volatile OutputStream processInput;
    private volatile InputStream errorStream;
    private final AtomicLong ticketSequence = new AtomicLong();
    private volatile String currentTicket;
    private volatile String latestTicket;
    private String previousTicket;
    private boolean stopRequested;
    private volatile String pendingPayloadKey;
    private volatile String entitlement;
    private volatile String nativePath;
    private volatile String nativeSha256;
    private volatile HealthProof healthProof;
    private long lastProofSequence;
    private final CountDownLatch childPidLatch = new CountDownLatch(1);
    private final boolean requiresChildPid;
    private volatile long childPid;
    private volatile long lastResponseNanos = System.nanoTime();
    private volatile Runnable onConnected;

    public void attachProcess(Process process) {
        if (process != null) {
            this.processInput = process.getOutputStream();
            this.errorStream = process.getErrorStream();
            Thread thread = new Thread(this::pipeReadLoop, "zelesta-pipe-reader");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private void pipeReadLoop() {
        if (this.errorStream != null) {
            String text10;
            try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(this.errorStream, StandardCharsets.UTF_8))) {
                while ((text10 = bufferedReader.readLine()) != null) {
                    text10 = text10.trim();
                    if (text10.startsWith("ZLS_PROOF ")) {
                        String[] strings = text10.split("\\s+");
                        if (strings.length >= 3
                            && strings[2].length() == 160
                            && strings[2].chars().allMatch(i -> i >= 48 && i <= 57 || i >= 97 && i <= 102)
                            && this.recordHealthProof(strings[2])) {
                            this.lastResponseNanos = System.nanoTime();
                        }
                    } else if (text10.startsWith("ZLS_PONG ")) {
                        this.lastResponseNanos = System.nanoTime();
                    } else if (!text10.isBlank()) {
                        System.err.println("[GameNative] " + text10);
                    }
                }
            } catch (IOException ignored) {
            }
        }
    }

    public synchronized void writeToProcess(String text10) {
        if (this.processInput != null) {
            try {
                this.processInput.write((text10 + "\n").getBytes(StandardCharsets.US_ASCII));
                this.processInput.flush();
            } catch (IOException exception) {
                System.err.println("[GameLink] pipe write failed: " + exception.getMessage());
            }
        }
    }

    public GameLink() throws IOException {
        this(false);
    }

    public GameLink(boolean requiresChildPid) throws IOException {
        this.requiresChildPid = requiresChildPid;
        this.serverSocket = new ServerSocket(0, 4, InetAddress.getLoopbackAddress());
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        this.secret = HexFormat.of().formatHex(bytes).getBytes(StandardCharsets.US_ASCII);
        Arrays.fill(bytes, (byte)0);
        this.sessionSecret = randomHex(32);
        NamedPipeServer namedPipeServer = null;
        String pipeName = null;
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            try {
                pipeName = NamedPipeServer.randomPipeName();
                namedPipeServer = NamedPipeServer.create(pipeName);
            } catch (Throwable throwable) {
                System.err.println("[GameLink] NamedPipeServer creation failed: " + throwable.getMessage());
                namedPipeServer = null;
                pipeName = null;
            }
        }

        this.namedPipeServer = namedPipeServer;
        this.pipeName = pipeName;
        if (this.namedPipeServer != null) {
            Thread thread = new Thread(this::acceptPipeLoop, "zelesta-game-link-pipe");
            thread.setDaemon(true);
            thread.start();
        }

        this.heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(action -> {
            Thread thread2 = new Thread(action, "zelesta-gamelink-heartbeat");
            thread2.setDaemon(true);
            return thread2;
        });
        this.heartbeatExecutor.scheduleAtFixedRate(this::sendHeartbeat, 15L, 15L, TimeUnit.SECONDS);
        Thread thread3 = new Thread(this::acceptTcpLoop, "zelesta-game-link");
        thread3.setDaemon(true);
        thread3.start();
    }

    public String getPipeName() {
        return this.pipeName;
    }

    private static String randomHex(int i) {
        byte[] bytes = new byte[i];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public int port() {
        return this.serverSocket.getLocalPort();
    }

    public void setNativeLibrary(String nativePath, String text11) {
        this.nativePath = nativePath;
        this.nativeSha256 = text11;
        if ((this.connection != null || this.pipeConnected) && nativePath != null && !nativePath.isBlank()) {
            this.send(nativeCommand(nativePath, text11));
        }
    }

    public String getNativePath() {
        return this.nativePath;
    }

    public String getNativeSha256() {
        return this.nativeSha256;
    }

    private static String nativeCommand(String text10, String text11) {
        return text11 != null && !text11.isBlank() ? "NATIVE " + text10 + " " + text11 : "NATIVE " + text10;
    }

    public HealthProof getHealthProof() {
        return this.healthProof;
    }

    public String healthProofValue() {
        HealthProof healthProof = this.healthProof;
        return healthProof == null ? null : healthProof.value();
    }

    public String healthProofTicket() {
        HealthProof healthProof = this.healthProof;
        return healthProof == null ? null : healthProof.ticket();
    }

    private synchronized boolean recordHealthProof(String value) {
        if (value.length() != 160) {
            System.err.println("[zelesta] recordHealthProof: bad length=" + value.length());
            return false;
        } else {
            byte[] bytes;
            try {
                bytes = HexFormat.of().parseHex(value);
            } catch (IllegalArgumentException exception) {
                System.err.println("[zelesta] recordHealthProof: not valid hex");
                return false;
            }

            if (bytes[0] == 90
                && bytes[1] == 72
                && bytes[2] == 80
                && bytes[3] == 3
                && (bytes[4] & 128) == 0
                && (bytes[4] & 6) == 6
                && bytes[5] == -91) {
                long longValue = ByteBuffer.wrap(bytes, 6, 8).getLong();
                if (longValue <= this.lastProofSequence) {
                    System.err.println("[zelesta] recordHealthProof: stale seq=" + longValue + " lastProofSequence=" + this.lastProofSequence);
                    return false;
                } else {
                    if (proofMatchesTicket(bytes, this.currentTicket)) {
                        this.healthProof = new HealthProof(this.currentTicket, value);
                    } else {
                        if (!proofMatchesTicket(bytes, this.previousTicket) || this.healthProof != null && Objects.equals(this.healthProof.ticket(), this.currentTicket)) {
                            System.err
                                .println(
                                    "[zelesta] recordHealthProof: proof does not match ticket or previousTicket (ticket present="
                                        + (this.currentTicket != null)
                                        + ")"
                                );
                            return false;
                        }

                        this.healthProof = new HealthProof(this.previousTicket, value);
                    }

                    this.lastProofSequence = longValue;
                    System.err.println("[zelesta] recordHealthProof: accepted seq=" + longValue);
                    return true;
                }
            } else {
                System.err
                    .println(
                        "[zelesta] recordHealthProof: bad header bytes="
                            + bytes[0]
                            + ","
                            + bytes[1]
                            + ","
                            + bytes[2]
                            + ","
                            + bytes[3]
                            + ","
                            + bytes[4]
                            + ","
                            + bytes[5]
                    );
                return false;
            }
        }
    }

    private static boolean proofMatchesTicket(byte[] bytes, String text10) {
        if (text10 == null) {
            return false;
        } else {
            int i = text10.indexOf(46);
            if (i < 0) {
                return false;
            } else {
                try {
                    byte[] bytes2 = Base64.getUrlDecoder().decode(text10.substring(i + 1));
                    if (bytes2.length != 64) {
                        return false;
                    }

                    byte[] bytes3 = MessageDigest.getInstance("SHA-256").digest(bytes2);
                    if (bytes[14] == bytes3[0] && bytes[15] == bytes3[1]) {
                        return true;
                    }
                } catch (NoSuchAlgorithmException | IllegalArgumentException exception) {
                    return false;
                }

                return false;
            }
        }
    }

    public String lastTicket() {
        return this.latestTicket;
    }

    public byte[] copySecret() {
        return Arrays.copyOf(this.secret, this.secret.length);
    }

    public String secretText() {
        return new String(this.secret, StandardCharsets.US_ASCII);
    }

    public void setPayloadKey(String payloadKey) {
        this.pendingPayloadKey = payloadKey;
        if ((this.connection != null || this.pipeConnected) && payloadKey != null) {
            this.sendPayloadKey();
        }
    }

    public void setChildPid(long childPid) {
        if (childPid <= 0L) {
            throw new IllegalArgumentException("Invalid child PID");
        } else {
            this.childPid = childPid;
            this.childPidLatch.countDown();
        }
    }

    public void setOnConnected(Runnable onConnected) {
        this.onConnected = onConnected;
        if ((this.connection != null || this.pipeConnected) && onConnected != null) {
            try {
                onConnected.run();
            } catch (Exception ignored) {
            }
        }
    }

    public String sessionHash() {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(this.sessionSecret.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public synchronized void requestStop() {
        this.stopRequested = true;
        this.send("STOP");
    }

    public synchronized void publishTicket(String currentTicket) {
        this.updateTicket(currentTicket);
        this.writeToProcess("TICKET " + this.ticketSequence.incrementAndGet() + " " + currentTicket);
        if ((this.connection != null || this.pipeConnected) && this.pendingPayloadKey != null) {
            this.sendPayloadKey();
        }
    }

    public void queueTicketRefresh(String currentTicket) {
        try {
            this.heartbeatExecutor.execute(() -> this.updateTicket(currentTicket));
        } catch (RejectedExecutionException ignored) {
        }
    }

    private synchronized void updateTicket(String currentTicket) {
        if (currentTicket != null && !currentTicket.isBlank() && !currentTicket.equals(this.currentTicket)) {
            this.previousTicket = this.currentTicket;
            this.currentTicket = currentTicket;
            this.latestTicket = currentTicket;
            this.send("TICKET " + currentTicket);
        }
    }

    public void setEntitlement(String entitlement) {
        this.entitlement = entitlement;
        if ((this.connection != null || this.pipeConnected) && entitlement != null && !entitlement.isBlank()) {
            this.send("ENTITLE " + entitlement.trim());
        }
    }

    private synchronized void sendPayloadKey() {
        if ((this.connection != null || this.pipeConnected) && this.pendingPayloadKey != null) {
            String key = this.pendingPayloadKey;
            if (this.currentTicket != null && this.currentTicket.contains(".")) {
                try {
                    String signature = this.currentTicket.substring(this.currentTicket.indexOf(46) + 1);
                    byte[] signatureBytes = Base64.getUrlDecoder().decode(signature);
                    byte[] mask = MessageDigest.getInstance("SHA-256").digest(signatureBytes);
                    byte[] keyBytes = HexFormat.of().parseHex(key);
                    byte[] masked = new byte[32];

                    for (int i = 0; i < 32; i++) {
                        masked[i] = (byte)(keyBytes[i] ^ mask[i]);
                    }

                    Arrays.fill(keyBytes, (byte)0);
                    this.send("PAYLOAD_MASKED " + HexFormat.of().formatHex(masked));
                    this.pendingPayloadKey = null;
                    return;
                } catch (Exception exception) {
                    System.err.println("[GameLink] Payload masking failed: " + exception.getMessage());
                }
            }

            this.send("PAYLOAD " + key);
            this.pendingPayloadKey = null;
        }
    }

    private synchronized boolean attach(Connection connection) {
        if (!this.closed.get() && !this.pipeConnected && !this.serverSocket.isClosed()) {
            Connection connection3 = this.connection;
            this.connection = connection;
            if (this.closed.get()) {
                this.connection = connection3;
                return false;
            } else {
                if (connection3 != null) {
                    closeQuietly(connection3.socket());
                }

                this.lastResponseNanos = System.nanoTime();
                Thread thread = new Thread(() -> this.readLoop(connection), "zelesta-gamelink-reader");
                thread.setDaemon(true);
                thread.start();
                if (this.nativePath != null && !this.nativePath.isBlank()) {
                    this.send(nativeCommand(this.nativePath, this.nativeSha256));
                }

                this.send("SESSION " + this.sessionSecret);
                if (this.pendingPayloadKey != null) {
                    this.sendPayloadKey();
                }

                if (this.currentTicket != null) {
                    this.send("TICKET " + this.currentTicket);
                }

                if (this.entitlement != null && !this.entitlement.isBlank()) {
                    this.send("ENTITLE " + this.entitlement.trim());
                }

                if (this.stopRequested) {
                    this.send("STOP");
                }

                Runnable onConnected = this.onConnected;
                if (onConnected != null && !this.closed.get()) {
                    try {
                        onConnected.run();
                    } catch (Exception ignored) {
                    }
                }

                return true;
            }
        } else {
            return false;
        }
    }

    private void readLoop(Connection connection) {
        try (Socket socket = connection.socket()) {
            while (true) {
                String string = IpcCrypto.readMessage(socket.getInputStream(), connection.crypto());
                synchronized (this) {
                    if (this.connection != connection) {
                        return;
                    }

                    if (string.startsWith("PONG ")) {
                        this.lastResponseNanos = System.nanoTime();
                    }

                    if (string.startsWith("HEALTH ")) {
                        this.recordHealthProof(string.substring(7));
                    }
                }
            }
        } catch (EOFException exception) {
            return;
        } catch (SecurityException | IOException exception2) {
            if (!this.serverSocket.isClosed()) {
                System.err.println("[GameLink] TCP link closed: " + exception2.getMessage());
            }
        } finally {
            synchronized (this) {
                if (this.connection == connection) {
                    this.connection = null;
                }

                connection.crypto().close();
            }
        }
    }

    private synchronized void send(String text10) {
        if (!this.closed.get()) {
            if (this.pipeConnected && this.namedPipeServer != null && this.ipcCrypto != null) {
                try {
                    this.namedPipeServer.sendMessage(this.ipcCrypto, text10);
                    return;
                } catch (Exception exception) {
                    System.err.println("[GameLink] pipe send failed: " + exception.getMessage());
                }
            }

            Connection connection = this.connection;
            if (connection != null) {
                try {
                    IpcCrypto.writeMessage(connection.socket().getOutputStream(), connection.crypto(), text10);
                } catch (GeneralSecurityException | IOException exception2) {
                    closeQuietly(connection.socket());
                    System.err.println("[GameLink] send failed: " + exception2.getMessage());
                }
            }
        }
    }

    private void acceptPipeLoop() {
        if (this.namedPipeServer != null) {
            try {
                while (true) {
                    int acceptClient = this.namedPipeServer.acceptClient();
                    if (this.awaitChildPid() && (this.childPid == 0L || acceptClient == this.childPid)) {
                        IpcCrypto ipcCrypto = new IpcCrypto(this.secret, true);
                        synchronized (this) {
                            if (this.closed.get() || this.connection != null || this.serverSocket.isClosed()) {
                                ipcCrypto.close();
                                this.namedPipeServer.disconnect();
                                return;
                            }

                            this.ipcCrypto = ipcCrypto;
                            this.pipeConnected = true;
                            if (this.closed.get()) {
                                this.pipeConnected = false;
                                this.ipcCrypto = null;
                                ipcCrypto.close();
                                this.namedPipeServer.disconnect();
                                return;
                            }

                            this.lastResponseNanos = System.nanoTime();
                            if (this.nativePath != null && !this.nativePath.isBlank()) {
                                this.send(nativeCommand(this.nativePath, this.nativeSha256));
                            }

                            this.send("SESSION " + this.sessionSecret);
                            if (this.pendingPayloadKey != null) {
                                this.sendPayloadKey();
                            }

                            if (this.currentTicket != null) {
                                this.send("TICKET " + this.currentTicket);
                            }

                            if (this.entitlement != null && !this.entitlement.isBlank()) {
                                this.send("ENTITLE " + this.entitlement.trim());
                            }

                            if (this.stopRequested) {
                                this.send("STOP");
                            }
                        }

                        Runnable onConnected = this.onConnected;
                        if (onConnected != null && !this.closed.get()) {
                            try {
                                onConnected.run();
                            } catch (Exception ignored) {
                            }
                        }

                        Thread thread = new Thread(
                            () -> {
                                try {
                                    while (this.pipeConnected) {
                                        String receiveMessage = this.namedPipeServer.receiveMessage(ipcCrypto);
                                        if (receiveMessage.startsWith("PONG ")) {
                                            this.lastResponseNanos = System.nanoTime();
                                        } else if (receiveMessage.startsWith("HEALTH ")) {
                                            String text14 = receiveMessage.substring(7).trim();
                                            if (text14.length() == 160 && text14.chars().allMatch(i2 -> i2 >= 48 && i2 <= 57 || i2 >= 97 && i2 <= 102)) {
                                                this.recordHealthProof(text14);
                                            }
                                        }
                                    }
                                } catch (Exception exception) {
                                    if (this.pipeConnected) {
                                        System.err.println("[GameLink] pipe reader closed: " + exception.getMessage());
                                    }
                                } finally {
                                    this.pipeConnected = false;
                                }
                            },
                            "zelesta-gamelink-pipe-reader"
                        );
                        thread.setDaemon(true);
                        thread.start();
                        break;
                    }

                    System.err.println("[GameLink] Rejected pipe client PID " + acceptClient + ", expected " + this.childPid);
                    this.namedPipeServer.disconnect();
                    if (this.closed.get() || this.serverSocket.isClosed()) {
                        return;
                    }
                }
            } catch (IOException exception2) {
                if (this.pipeConnected || this.namedPipeServer != null) {
                    System.err.println("[GameLink] Pipe accept error: " + exception2.getMessage());
                }
            }
        }
    }

    public void sendLockdown() {
        this.send("LOCKDOWN");
        this.writeToProcess("LOCKDOWN");
    }

    private void sendHeartbeat() {
        this.send("PING " + System.currentTimeMillis());
        this.writeToProcess("PING " + System.currentTimeMillis());
        this.send("HEARTBEAT");
    }

    private boolean awaitChildPid() {
        if (this.requiresChildPid && this.childPid <= 0L) {
            try {
                if (this.childPidLatch.await(5L, TimeUnit.SECONDS) && this.childPid > 0L) {
                    return true;
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return false;
            }

            return false;
        } else {
            return true;
        }
    }

    private static byte[] readExactly(Socket socket, int i, long l) throws IOException {
        byte[] bytes = new byte[i];
        InputStream inputStream = socket.getInputStream();

        for (int j = 0; j < i; j++) {
            long l2 = l - System.nanoTime();
            if (l2 <= 0L) {
                throw new SocketTimeoutException("TCP IPC handshake timed out");
            }

            socket.setSoTimeout((int)Math.max(1L, TimeUnit.NANOSECONDS.toMillis(l2)));
            int read = inputStream.read();
            if (read < 0) {
                throw new EOFException("Incomplete TCP IPC handshake");
            }

            bytes[j] = (byte)read;
        }

        return bytes;
    }

    private boolean verifyHello(Socket socket, IpcCrypto ipcCrypto, long l) throws IOException {
        int intValue = ByteBuffer.wrap(readExactly(socket, 4, l)).getInt();
        if (intValue >= 24 && intValue <= 64) {
            byte[] exactly = readExactly(socket, intValue, l);
            String text10 = new String(ipcCrypto.decrypt(exactly), StandardCharsets.UTF_8);
            if (text10.matches("HELLO [1-9][0-9]{0,18}") && this.awaitChildPid()) {
                try {
                    long longValue = Long.parseLong(text10.substring(6));
                    if (this.childPid != 0L && longValue != this.childPid) {
                        return false;
                    }
                } catch (NumberFormatException exception) {
                    return false;
                }

                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private void acceptTcpLoop() {
        while (!this.serverSocket.isClosed()) {
            Socket socket = null;
            IpcCrypto crypto = null;

            try {
                socket = this.serverSocket.accept();
                byte[] nonce = new byte[32];
                SECURE_RANDOM.nextBytes(nonce);
                OutputStream output = socket.getOutputStream();
                output.write(nonce);
                output.flush();
                crypto = new IpcCrypto(this.secret, nonce, true);
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
                if (!this.verifyHello(socket, crypto, deadline)) {
                    continue;
                }

                socket.setSoTimeout(0);
                if (!this.attach(new Connection(socket, crypto))) {
                    continue;
                }

                socket = null;
                crypto = null;
            } catch (SecurityException | EOFException ignored) {
            } catch (IOException exception) {
                if (!this.serverSocket.isClosed()) {
                    System.err.println("[GameLink] " + exception.getMessage());
                }
            } finally {
                if (socket != null) {
                    closeQuietly(socket);
                }

                if (crypto != null) {
                    crypto.close();
                }
            }
        }
    }

    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException exception) {
            System.err.println("[GameLink] close failed: " + exception.getMessage());
        }
    }

    @Override
    public void close() {
        if (this.closed.compareAndSet(false, true)) {
            this.pendingPayloadKey = null;
            Arrays.fill(this.secret, (byte)0);
            this.heartbeatExecutor.shutdownNow();
            this.pipeConnected = false;
            if (this.ipcCrypto != null) {
                this.ipcCrypto.close();
                this.ipcCrypto = null;
            }

            if (this.namedPipeServer != null) {
                this.namedPipeServer.close();
            }

            if (this.processInput != null) {
                try {
                    this.processInput.close();
                } catch (IOException ignored) {
                }
            }

            try {
                this.serverSocket.close();
                Connection connection = this.connection;
                if (connection != null) {
                    connection.socket().close();
                }
            } catch (IOException exception) {
                System.err.println("[GameLink] close failed: " + exception.getMessage());
            }
        }
    }

    private record Connection(Socket socket, IpcCrypto crypto) {
    }

    public record HealthProof(String ticket, String value) {
    }
}
