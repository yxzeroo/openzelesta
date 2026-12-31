package zelesta.engine.link;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import zelesta.engine.PreLaunch;
import zelesta.topka.other.boot.BootState;
import zelesta.topka.other.boot.FarewellOverlay;

@Environment(EnvType.CLIENT)
public final class LauncherLink {
    private static final Pattern SESSION_ID_PATTERN = Pattern.compile("[0-9a-f]{64}");
    private static final long INITIAL_TICKET_GRACE_NANOS = TimeUnit.MINUTES.toNanos(3L);
    private static final long MAX_TICKET_LIFETIME_NANOS = TimeUnit.MINUTES.toNanos(15L);
    private static final long HEARTBEAT_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(45L);
    private static final long WAIT_TIMEOUT_SECONDS = 30L;
    private static final long LOADED_AT_NANOS = System.nanoTime();
    private static final CountDownLatch TICKET_ACCEPTED = new CountDownLatch(1);
    private static final CountDownLatch HANDSHAKE_READ = new CountDownLatch(1);
    private static final CountDownLatch ENTITLEMENTS_RECEIVED = new CountDownLatch(1);
    private static final AtomicLong LAST_WATCHDOG_TICK = new AtomicLong(System.nanoTime());
    private static final AtomicLong LAST_RENDER_PULSE = new AtomicLong(System.nanoTime());
    private static final AtomicLong MAX_RENDER_GAP = new AtomicLong();
    private static volatile boolean renderLoopStarted = false;
    private static volatile long ticketDeadline = LOADED_AT_NANOS + INITIAL_TICKET_GRACE_NANOS;
    private static volatile long lastHeartbeat = System.nanoTime();
    private static volatile byte[] entitlements;
    private static volatile String nativePath;
    private static volatile String nativeSha256;
    private static final Pattern PATH_WITH_HASH_PATTERN = Pattern.compile("(.*)\\s([0-9a-fA-F]{64})$");
    private static volatile boolean linkConnected;
    private static final AtomicBoolean STOP_DISPATCHED = new AtomicBoolean();
    private static final AtomicBoolean LOOP_STOP_CONSUMED = new AtomicBoolean();
    private static volatile boolean stopRequested;
    private static volatile String stopReason = "";
    private static volatile String stopPhase = "NONE";
    private static volatile long stopStartedNanos;
    private static volatile long lastStopProgressNanos;
    private static volatile Thread stopWatchdogThread;
    private static volatile boolean started;
    private static volatile TcpLink tcpLink;
    private static volatile PipeClient pipeClient;
    private static volatile IpcCipher ipcCipher;
    private static final AtomicLong HEALTH_SEQUENCE = new AtomicLong();

    private LauncherLink() {
    }

    public static void start() {
        // Vendor launcher IPC disabled (startConnection and protocol implementation kept below).
    }

    public static void startAndAwaitTicket() {
        // Vendor launcher IPC/ticket wait disabled.
    }

    @SuppressWarnings("unused")
    private static synchronized void startConnection() {
        if (!started) {
            started = true;
            String zlsLinkPort = System.getenv("ZLS_LINK_PORT");
            if (zlsLinkPort == null || zlsLinkPort.isBlank()) {
                zlsLinkPort = System.getProperty("zelesta.link");
            }

            String zlsLinkPipe = System.getenv("ZLS_LINK_PIPE");
            if (zlsLinkPipe == null || zlsLinkPipe.isBlank()) {
                zlsLinkPipe = System.getProperty("zelesta.linkPipe");
            }

            byte[] bytes = null;
            String property = System.getProperty("zelesta.linkKey");
            if (property != null && !property.isBlank()) {
                bytes = property.getBytes(StandardCharsets.US_ASCII);
            } else {
                String[] handshake = readHandshake();
                if (handshake != null) {
                    if (handshake[0].startsWith("\\\\.\\pipe\\")) {
                        zlsLinkPipe = handshake[0];
                    } else {
                        zlsLinkPort = handshake[0];
                    }

                    bytes = handshake[1].getBytes(StandardCharsets.US_ASCII);
                }
            }

            if ((zlsLinkPort != null || zlsLinkPipe != null) && bytes != null && bytes.length != 0) {
                String text7 = zlsLinkPipe;
                String text8 = zlsLinkPort;
                byte[] bytes2 = bytes;
                Thread thread = new Thread(() -> {
                    if (text7 != null && !text7.isBlank()) {
                        try {
                            listenPipe(text7, bytes2);
                            return;
                        } catch (IOException exception) {
                            System.err.println("[zelesta] E202");
                        }
                    }

                    if (text8 != null && !text8.isBlank()) {
                        runTcpLink(parsePort(text8), bytes2);
                    }
                }, "zelesta-launcher-link");
                thread.setDaemon(true);
                thread.start();
                LAST_WATCHDOG_TICK.set(System.nanoTime());
                Executors.newSingleThreadScheduledExecutor(action -> {
                    Thread thread3 = new Thread(action, "zelesta-ticket-watchdog");
                    thread3.setDaemon(true);
                    return thread3;
                }).scheduleAtFixedRate(LauncherLink::checkWatchdogs, 5L, 5L, TimeUnit.SECONDS);
            } else {
                throw new IllegalStateException("E201");
            }
        }
    }

    public static void requireTicket() {
        // Vendor ticket gate disabled (awaitTicket kept below).
    }

    private static String[] readHandshake() {
        try {
            String handshakeNative = PreLaunch.readHandshakeNative();
            if (handshakeNative != null && !handshakeNative.isBlank()) {
                String[] strings = handshakeNative.trim().split("\\s+");
                if (strings.length >= 2) {
                    HANDSHAKE_READ.countDown();
                    return new String[]{strings[0], strings[1]};
                }
            }
        } catch (Throwable throwable) {
            System.err.println("[zelesta] E203");
        }

        return null;
    }

    public static String awaitNativePath(long l) {
        if (nativePath != null) {
            return nativePath;
        } else {
            long l2 = System.nanoTime() + TimeUnit.SECONDS.toNanos(l);

            while (System.nanoTime() < l2) {
                String nativePath2 = nativePath;
                if (nativePath2 != null) {
                    return nativePath2;
                }

                try {
                    Thread.sleep(50L);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }

            return nativePath;
        }
    }

    public static String getNativeSha256() {
        return nativeSha256;
    }

    private static void receiveNativePath(String text5) {
        String text6 = text5;
        String text7 = null;
        Matcher matcher = PATH_WITH_HASH_PATTERN.matcher(text5);
        if (matcher.matches()) {
            text6 = matcher.group(1).trim();
            text7 = matcher.group(2);
        }

        if (text6.indexOf(63) >= 0) {
            text6 = Paths.get(System.getProperty("user.home"), ".zelesta", "minecraft", "natives", text6.substring(text6.lastIndexOf(92) + 1))
                .toString();
        }

        if (text6.endsWith(".dll") && text6.length() < 512 && text6.indexOf("..") < 0) {
            Path path = Paths.get(text6);
            if (Files.isRegularFile(path)) {
                nativePath = path.toAbsolutePath().toString();
                nativeSha256 = text7;
            }
        }
    }

    public static void sendHealthProof(long l) {
        // Vendor health proof reporting disabled.
    }

    public static void sendNextHealthProof() {
        // Vendor health proof reporting disabled.
    }

    @SuppressWarnings("unused")
    private static void sendHealthProofVendor(long l) {
        if (linkConnected) {
            try {
                byte[] healthProof = PreLaunch.healthProof(l);
                if (healthProof == null) {
                    return;
                }

                StringBuilder builder = new StringBuilder(healthProof.length * 2);

                for (int b : healthProof) {
                    builder.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
                }

                send("HEALTH " + builder);
            } catch (Throwable throwable) {
                System.err.println("[zelesta] E204");
            }
        }
    }

    private static synchronized void send(String text5) {
        if (pipeClient != null && ipcCipher != null) {
            try {
                pipeClient.sendMessage(ipcCipher, text5);
                return;
            } catch (Exception exception) {
                System.err.println("[zelesta] LauncherLink pipe write failed: " + exception.getMessage());
            }
        }

        TcpLink data = tcpLink;
        if (data != null) {
            try {
                IpcCipher.writeMessage(data.socket().getOutputStream(), data.crypto(), text5);
            } catch (GeneralSecurityException | IOException exception2) {
                PrintStream err = System.err;
                err.println("[zelesta] LauncherLink write failed: " + exception2.getMessage());

                try {
                    data.socket().close();
                } catch (IOException exception3) {
                    err = System.err;
                    err.println("[zelesta] LauncherLink TCP close failed: " + exception3.getMessage());
                }
            }
        }
    }

    public static void pulseRenderHeartbeat() {
        // Vendor render-stall watchdog disabled.
    }

    @SuppressWarnings("unused")
    private static void pulseRenderHeartbeatVendor() {
        long nanoTime = System.nanoTime();
        long andSet = LAST_RENDER_PULSE.getAndSet(nanoTime);
        long l = nanoTime - andSet;
        if (renderLoopStarted && l >= TimeUnit.SECONDS.toNanos(1L)) {
            MAX_RENDER_GAP.accumulateAndGet(l, Math::max);
        }

        renderLoopStarted = true;
        long l2 = nanoTime - LAST_WATCHDOG_TICK.get();
        if (l2 > TimeUnit.SECONDS.toNanos(35L)) {
            stopGame("RENDER_PULSE_WATCHDOG_SKEW");
        }
    }

    public static boolean consumeStopRequest() {
        return false;
    }

    public static void markStopProgress(String stopPhase2) {
        // Vendor stop watchdog disabled.
    }

    public static void onClientClosed() {
        // Vendor shutdown exit/purge disabled (original logic kept below).
    }

    @SuppressWarnings("unused")
    private static void onClientClosedVendor() {
        if (stopRequested) {
            stopPhase = "CLOSED";
            lastStopProgressNanos = System.nanoTime();
            Thread thread = stopWatchdogThread;
            if (thread != null) {
                thread.interrupt();
            }

            String stopReason2 = stopReason;
            if (!isLauncherStop(stopReason2)) {
                try {
                    PreLaunch.purgeOwnJar();
                } catch (Throwable ignored) {
                }

                System.exit(13);
            }
        }
    }

    private static boolean isLauncherStop(String text5) {
        return "LAUNCHER_STOP_TCP".equals(text5) || "LAUNCHER_STOP_PIPE".equals(text5);
    }

    public static boolean awaitHandshake(long l) {
        return true;
    }

    public static byte[] awaitEntitlements(long l) {
        return null;
    }

    public static boolean isTicketValid() {
        return true;
    }

    private static int parsePort(String text) {
        try {
            int port = Integer.parseInt(text);
            if (port > 0 && port <= 65535) {
                return port;
            }
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("E201", exception);
        }

        throw new IllegalStateException("E201");
    }

    private static void awaitTicket() {
        try {
            if (!TICKET_ACCEPTED.await(30L, TimeUnit.SECONDS)) {
                throw new IllegalStateException("E201");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("E201", exception);
        }
    }

    private static void runTcpLink(int i, byte[] bytes) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), i), 5000);
            socket.setSoTimeout(5000);
            byte[] nBytes = socket.getInputStream().readNBytes(32);
            if (nBytes.length != 32) {
                throw new IOException("E205");
            }

            try (IpcCipher crypto = new IpcCipher(bytes, nBytes, false)) {
                Arrays.fill(bytes, (byte)0);
                IpcCipher.writeMessage(socket.getOutputStream(), crypto, "HELLO " + ProcessHandle.current().pid());
                String string = IpcCipher.readMessage(socket.getInputStream(), crypto);
                socket.setSoTimeout(0);
                linkConnected = true;
                lastHeartbeat = System.nanoTime();
                tcpLink = new TcpLink(socket, crypto);

                try {
                    listenTcpFrames(socket, crypto, string);
                } finally {
                    clearTcpLink();
                }
            }
        } catch (EOFException exception) {
            System.err.println("[zelesta] Launcher TCP link ended");
        } catch (GeneralSecurityException | InterruptedException | SecurityException | IOException exception2) {
            if (exception2 instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }

            System.err.println("[zelesta] Launcher link closed: " + exception2.getMessage());
        } finally {
            Arrays.fill(bytes, (byte)0);
            linkConnected = false;
            stopGame("LINK_CLOSED_TCP");
        }
    }

    private static synchronized void clearTcpLink() {
        tcpLink = null;
    }

    private static void listenTcpFrames(Socket socket, IpcCipher c_a2, String text5) throws IOException, GeneralSecurityException, InterruptedException {
        byte[] bytes = null;
        String message = text5;

        while (!message.equals("STOP")) {
            if (message.equals("LOCKDOWN")) {
                stopGame("LAUNCHER_LOCKDOWN_TCP");
                return;
            }

            if (message.startsWith("PING ")) {
                lastHeartbeat = System.nanoTime();
                send("PONG " + message.substring(5).trim());
                if (bytes != null) {
                    sendHealthProof(HEALTH_SEQUENCE.incrementAndGet());
                }
            } else if (message.equals("HEARTBEAT")) {
                lastHeartbeat = System.nanoTime();
            } else if (message.startsWith("ENTITLE ")) {
                String text8 = message.substring(8).trim();
                if (text8.length() >= 16
                    && text8.length() <= 8192
                    && text8.chars()
                        .allMatch(
                            i -> i >= 48 && i <= 57
                                || i >= 97 && i <= 122
                                || i >= 65 && i <= 90
                                || i == 45
                                || i == 95
                                || i == 46
                        )) {
                    try {
                        int i2 = text8.indexOf(46);
                        if (i2 > 0 && i2 < text8.length() - 1) {
                            byte[] bytes2 = Base64.getUrlDecoder().decode(text8.substring(0, i2));
                            byte[] bytes3 = Base64.getUrlDecoder().decode(text8.substring(i2 + 1));
                            byte[] entitlements2 = new byte[bytes2.length + bytes3.length];
                            System.arraycopy(bytes2, 0, entitlements2, 0, bytes2.length);
                            System.arraycopy(bytes3, 0, entitlements2, bytes2.length, bytes3.length);
                            entitlements = entitlements2;
                            ENTITLEMENTS_RECEIVED.countDown();
                        }
                    } catch (IllegalArgumentException exception) {
                        System.err.println("[zelesta] E206");
                    }
                } else {
                    System.err.println("[zelesta] E207");
                }
            } else if (message.startsWith("NATIVE ")) {
                receiveNativePath(message.substring(7).trim());
            } else {
                if (message.startsWith("TICKET ") && !PreLaunch.isNativeLoaded()) {
                    for (int j = 0; j < 400 && !PreLaunch.isNativeLoaded(); j++) {
                        Thread.sleep(50L);
                    }

                    if (!PreLaunch.isNativeLoaded()) {
                        System.err.println("[zelesta] Natives not ready for ticket verification");
                        stopGame("NATIVES_NOT_READY_TCP");
                        return;
                    }
                }

                if (bytes == null && message.startsWith("SESSION ") && SESSION_ID_PATTERN.matcher(message.substring(8)).matches()) {
                    bytes = sha256(message.substring(8).getBytes(StandardCharsets.US_ASCII));
                } else if (bytes != null && message.startsWith("TICKET ") && acceptTicket(message.substring(7), bytes)) {
                    sendHealthProof(HEALTH_SEQUENCE.incrementAndGet());
                    TICKET_ACCEPTED.countDown();
                }
            }

            message = IpcCipher.readMessage(socket.getInputStream(), c_a2);
        }

        stopGame("LAUNCHER_STOP_TCP");
    }

    private static void listenPipe(String text5, byte[] bytes) throws IOException {
        PipeClient c_b2 = PipeClient.connect(text5, 5000);
        IpcCipher c_a2 = null;

        try {
            c_a2 = new IpcCipher(bytes, false);
            pipeClient = c_b2;
            ipcCipher = c_a2;
            linkConnected = true;
            lastHeartbeat = System.nanoTime();
            Arrays.fill(bytes, (byte)0);
            byte[] bytes2 = null;

            while (true) {
                String string = c_b2.readMessage(c_a2);
                if (string == null) {
                    return;
                }

                if (string.equals("STOP")) {
                    stopGame("LAUNCHER_STOP_PIPE");
                    return;
                }

                if (string.equals("LOCKDOWN")) {
                    stopGame("LAUNCHER_LOCKDOWN_PIPE");
                    return;
                }

                if (string.startsWith("PING ")) {
                    lastHeartbeat = System.nanoTime();
                    send("PONG " + string.substring(5).trim());
                    if (bytes2 != null) {
                        sendHealthProof(HEALTH_SEQUENCE.incrementAndGet());
                    }
                } else if (string.equals("HEARTBEAT")) {
                    lastHeartbeat = System.nanoTime();
                } else if (string.startsWith("ENTITLE ")) {
                    String text7 = string.substring(8).trim();
                    if (text7.length() >= 16
                        && text7.length() <= 8192
                        && text7.chars()
                            .allMatch(
                                i -> i >= 48 && i <= 57
                                    || i >= 97 && i <= 122
                                    || i >= 65 && i <= 90
                                    || i == 45
                                    || i == 95
                                    || i == 46
                            )) {
                        try {
                            int i2 = text7.indexOf(46);
                            if (i2 > 0 && i2 < text7.length() - 1) {
                                byte[] bytes3 = Base64.getUrlDecoder().decode(text7.substring(0, i2));
                                byte[] bytes4 = Base64.getUrlDecoder().decode(text7.substring(i2 + 1));
                                byte[] entitlements2 = new byte[bytes3.length + bytes4.length];
                                System.arraycopy(bytes3, 0, entitlements2, 0, bytes3.length);
                                System.arraycopy(bytes4, 0, entitlements2, bytes3.length, bytes4.length);
                                entitlements = entitlements2;
                                ENTITLEMENTS_RECEIVED.countDown();
                            }
                        } catch (IllegalArgumentException exception) {
                            System.err.println("[zelesta] Rejected launcher entitlement blob: " + exception.getMessage());
                        }
                    } else {
                        System.err.println("[zelesta] Rejected launcher entitlement blob (format)");
                    }
                } else if (string.startsWith("NATIVE ")) {
                    receiveNativePath(string.substring(7).trim());
                } else {
                    if (string.startsWith("TICKET ") && !PreLaunch.isNativeLoaded()) {
                        for (int j = 0; j < 400 && !PreLaunch.isNativeLoaded(); j++) {
                            Thread.sleep(50L);
                        }

                        if (!PreLaunch.isNativeLoaded()) {
                            System.err.println("[zelesta] Natives not ready for ticket verification");
                            stopGame("NATIVES_NOT_READY_PIPE");
                            return;
                        }
                    }

                    if (bytes2 == null && string.startsWith("SESSION ") && SESSION_ID_PATTERN.matcher(string.substring(8)).matches()) {
                        bytes2 = sha256(string.substring(8).getBytes(StandardCharsets.US_ASCII));
                    } else if (bytes2 != null && string.startsWith("TICKET ") && acceptTicket(string.substring(7), bytes2)) {
                        sendHealthProof(HEALTH_SEQUENCE.incrementAndGet());
                        TICKET_ACCEPTED.countDown();
                    }
                }
            }
        } catch (GeneralSecurityException | InterruptedException | RuntimeException | IOException exception2) {
            System.err.println("[zelesta] Launcher link pipe closed: " + exception2);
        } finally {
            Arrays.fill(bytes, (byte)0);
            linkConnected = false;
            pipeClient = null;
            if (c_a2 != null) {
                c_a2.close();
                ipcCipher = null;
            }

            if (c_b2 != null) {
                c_b2.close();
            }

            stopGame("LINK_CLOSED_PIPE");
        }
    }

    private static void checkWatchdogs() {
        LAST_WATCHDOG_TICK.set(System.nanoTime());
        boolean flag5 = System.nanoTime() - ticketDeadline > 0L;
        if (flag5 || System.nanoTime() - lastHeartbeat > HEARTBEAT_TIMEOUT_NANOS) {
            stopGame(flag5 ? "TICKET_EXPIRED" : "HEARTBEAT_TIMEOUT");
        }

        if (renderLoopStarted && System.nanoTime() - LAST_RENDER_PULSE.get() > TimeUnit.SECONDS.toNanos(30L)) {
            stopGame("RENDER_STALL");
        }

        long andSet = MAX_RENDER_GAP.getAndSet(0L);
        if (andSet != 0L) {
            System.err.println("[zelesta] renderLoopGapMs=" + TimeUnit.NANOSECONDS.toMillis(andSet));
        }
    }

    private static boolean acceptTicket(String text5, byte[] bytes) {
        try {
            int i = text5.indexOf(46);
            if (i < 0) {
                return false;
            } else {
                byte[] bytes2 = Base64.getUrlDecoder().decode(text5.substring(0, i));
                byte[] bytes3 = Base64.getUrlDecoder().decode(text5.substring(i + 1));
                if (bytes2.length != 0 && bytes3.length == 64) {
                    JsonObject json = JsonParser.parseString(new String(bytes2, StandardCharsets.UTF_8)).getAsJsonObject();
                    long nanoTime = System.nanoTime();
                    long l = Math.subtractExact(Math.multiplyExact(json.get("exp").getAsLong(), 1000L), System.currentTimeMillis());
                    if (l <= 0L) {
                        return false;
                    } else {
                        long ticketDeadline2 = nanoTime + Math.min(TimeUnit.MILLISECONDS.toNanos(l), MAX_TICKET_LIFETIME_NANOS);
                        byte[] ticket = PreLaunch.openTicket(bytes2, bytes3, bytes);
                        if (ticket == null) {
                            System.err.println("[zelesta] Rejected launcher ticket: native verification failed");
                            return false;
                        } else {
                            ticketDeadline = ticketDeadline2;
                            Arrays.fill(ticket, (byte)0);
                            return true;
                        }
                    }
                } else {
                    return false;
                }
            }
        } catch (RuntimeException exception) {
            System.err.println("[zelesta] Rejected launcher ticket: " + exception.getMessage());
            return false;
        }
    }

    private static byte[] sha256(byte[] bytes) throws GeneralSecurityException {
        return MessageDigest.getInstance("SHA-256").digest(bytes);
    }

    private static void stopGame(String stopReason2) {
        if (STOP_DISPATCHED.compareAndSet(false, true)) {
            long nanoTime = System.nanoTime();
            stopReason = stopReason2;
            stopStartedNanos = nanoTime;
            lastStopProgressNanos = nanoTime;
            stopPhase = "DISPATCHED";
            stopRequested = true;
            boolean isLauncherStop2 = isLauncherStop(stopReason2);
            PrintStream err = System.err;
            err.println(
                "[zelesta] stopGame reason="
                    + stopReason2
                    + " thread="
                    + Thread.currentThread().getName()
                    + " ticketLeftMs="
                    + ((ticketDeadline - nanoTime) / 1000000L)
                    + " heartbeatAgeMs="
                    + ((nanoTime - lastHeartbeat) / 1000000L)
                    + " renderAgeMs="
                    + ((nanoTime - LAST_RENDER_PULSE.get()) / 1000000L)
                    + " renderLoopStarted="
                    + renderLoopStarted
            );

            try {
                final MinecraftClient client = MinecraftClient.getInstance();
                if (client != null) {
                    long l7 = isLauncherStop2 ? 12000L : 4000L;
                    long l8 = isLauncherStop2 ? 30000L : 24000L;
                    Thread thread = new Thread(
                        () -> {
                            while (!"CLOSED".equals(stopPhase)) {
                                try {
                                    Thread.sleep(250L);
                                } catch (InterruptedException exception) {
                                    return;
                                }

                                long nanoTime2 = System.nanoTime();
                                long l9 = (nanoTime2 - stopStartedNanos) / 1000000L;
                                long l10 = (nanoTime2 - lastStopProgressNanos) / 1000000L;
                                String stopPhase2 = stopPhase;
                                long l11 = "STOP_ENTERED".equals(stopPhase2) ? 18000L : l7;
                                if (l10 >= l11 || l9 >= l8) {
                                    try {
                                        PreLaunch.purgeOwnJar();
                                    } catch (Throwable ignored) {
                                    }

                                    System.err
                                        .println(
                                            "[zelesta] Shutdown progress stalled reason="
                                                + stopReason2
                                                + " phase="
                                                + stopPhase2
                                                + " elapsedMs="
                                                + l9
                                                + " sinceProgressMs="
                                                + l10
                                        );
                                    Runtime.getRuntime().halt(2);
                                    return;
                                }
                            }
                        },
                        "zelesta-stop-watchdog"
                    );
                    thread.setDaemon(true);
                    stopWatchdogThread = thread;
                    thread.start();
                    BootState.skipFarewell();
                    client.execute(new Runnable() {
                        @Override
                        public void run() {
                            if (client.getOverlay() instanceof FarewellOverlay) {
                                client.setOverlay(null);
                            }

                            BootState.skipFarewell();
                            if (LauncherLink.LOOP_STOP_CONSUMED.compareAndSet(false, true)) {
                                LauncherLink.markStopProgress("LOOP_CONSUMED");
                            }

                            client.scheduleStop();
                        }
                    });
                    if (renderLoopStarted) {
                        try {
                            GLFW.glfwPostEmptyEvent();
                        } catch (Throwable ignored2) {
                        }
                    }

                    return;
                }
            } catch (Throwable throwable) {
                err = System.err;
                err.println("[zelesta] stopGame dispatch failed: " + throwable);
            }

            try {
                PreLaunch.purgeOwnJar();
            } catch (Throwable ignored3) {
            }

            System.exit(isLauncherStop2 ? 0 : 13);
        }
    }

    @Environment(EnvType.CLIENT)
    private record TcpLink(Socket socket, IpcCipher crypto) {
    }
}
