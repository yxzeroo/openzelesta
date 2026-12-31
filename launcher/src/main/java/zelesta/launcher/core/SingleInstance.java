package zelesta.launcher.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

public final class SingleInstance {
    private static final int HANDOFF_ATTEMPTS = 40;
    private static final long RETRY_DELAY_MS = 250L;
    private static FileChannel fileChannel;

    private SingleInstance() {
    }

    public static boolean acquire() {
        try {
            Files.createDirectories(Dirs.ROOT);
            FileChannel fileChannel2 = FileChannel.open(Dirs.INSTANCE_LOCK, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            if (fileChannel2.tryLock() != null) {
                fileChannel = fileChannel2;
                Files.deleteIfExists(Dirs.INSTANCE);
                return true;
            }

            fileChannel2.close();
        } catch (IOException exception) {
            System.err.println("[Launcher] Instance lock unavailable: " + exception);
            return true;
        }

        waitForHandOff();
        return false;
    }

    private static void waitForHandOff() {
        for (int i = 0; i < HANDOFF_ATTEMPTS && !requestFocus(); i++) {
            try {
                Thread.sleep(RETRY_DELAY_MS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static boolean requestFocus() {
        try {
            String[] strings = Files.readString(Dirs.INSTANCE).trim().split(" ");
            if (strings.length != 3) {
                return false;
            } else {
                boolean flag;
                try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), Integer.parseInt(strings[0]))) {
                    OutputStream outputStream = socket.getOutputStream();
                    outputStream.write(("FOCUS " + strings[2] + "\n").getBytes(StandardCharsets.US_ASCII));
                    outputStream.flush();
                    flag = true;
                }

                return flag;
            }
        } catch (NumberFormatException | IOException exception) {
            return false;
        }
    }

    public static void listen(Runnable action) throws IOException {
        ServerSocket serverSocket = new ServerSocket(0, 4, InetAddress.getLoopbackAddress());
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        String text = HexFormat.of().formatHex(bytes);
        Files.writeString(Dirs.INSTANCE, serverSocket.getLocalPort() + " " + ProcessHandle.current().pid() + " " + text);
        byte[] bytes2 = ("FOCUS " + text).getBytes(StandardCharsets.US_ASCII);
        Thread thread = new Thread(() -> {
            while (!serverSocket.isClosed()) {
                try (Socket accept = serverSocket.accept()) {
                    accept.setSoTimeout(5000);
                    String line = new BufferedReader(new InputStreamReader(accept.getInputStream(), StandardCharsets.US_ASCII)).readLine();
                    if (line != null && MessageDigest.isEqual(line.getBytes(StandardCharsets.US_ASCII), bytes2)) {
                        action.run();
                    }
                } catch (IOException ignored) {
                }
            }
        }, "zelesta-single-instance");
        thread.setDaemon(true);
        thread.start();
    }

    public static void removeInstanceFile() {
        try {
            if (Files.exists(Dirs.INSTANCE)
                && Files.readString(Dirs.INSTANCE).split(" ")[1].equals(String.valueOf(ProcessHandle.current().pid()))) {
                Files.delete(Dirs.INSTANCE);
            }
        } catch (ArrayIndexOutOfBoundsException | IOException ignored) {
        }
    }
}
