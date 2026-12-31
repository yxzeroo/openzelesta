package zelesta.engine.link;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class IpcCipher implements AutoCloseable {
    private static final int KEY_SIZE = 32;
    private static final int IV_PREFIX_SIZE = 4;
    private static final int SEQUENCE_SIZE = 8;
    private static final int TAG_BITS = 128;
    static final int MAX_FRAME_SIZE = 1048576;
    private static final byte[] DEFAULT_SALT = utf8("zelesta-ipc-salt-v1");
    static final int NONCE_SIZE = 32;
    private final byte[] sendKey;
    private final byte[] sendIvPrefix;
    private final byte[] receiveKey;
    private final byte[] receiveIvPrefix;
    private long sendSequence;
    private long receiveSequence;
    private boolean closed;

    static String readMessage(InputStream inputStream, IpcCipher c_a) throws IOException {
        DataInputStream dataInputStream = new DataInputStream(inputStream);
        int intValue = dataInputStream.readInt();
        if (intValue >= 24 && intValue <= MAX_FRAME_SIZE) {
            byte[] bytes = new byte[intValue];
            dataInputStream.readFully(bytes);
            return new String(c_a.open(bytes), StandardCharsets.UTF_8);
        } else {
            throw new IOException("Invalid TCP IPC frame length");
        }
    }

    static void writeMessage(OutputStream outputStream, IpcCipher c_a, String text) throws IOException, GeneralSecurityException {
        outputStream.write(c_a.seal(text.getBytes(StandardCharsets.UTF_8)));
        outputStream.flush();
    }

    IpcCipher(byte[] bytes, boolean flag2) {
        this(bytes, DEFAULT_SALT, flag2);
    }

    IpcCipher(byte[] bytes, byte[] bytes2, boolean flag2) {
        byte[] bytes3 = bytes2 != null && bytes2.length != 0 ? bytes2 : DEFAULT_SALT;
        byte[] sendKey = hkdf(bytes, bytes3, utf8("zelesta-ipc-l2g-v1"), 32);
        byte[] sendIvPrefix = hkdf(bytes, bytes3, utf8("zelesta-ipc-l2g-iv-v1"), 4);
        byte[] receiveKey = hkdf(bytes, bytes3, utf8("zelesta-ipc-g2l-v1"), 32);
        byte[] receiveIvPrefix = hkdf(bytes, bytes3, utf8("zelesta-ipc-g2l-iv-v1"), 4);
        if (flag2) {
            this.sendKey = sendKey;
            this.sendIvPrefix = sendIvPrefix;
            this.receiveKey = receiveKey;
            this.receiveIvPrefix = receiveIvPrefix;
        } else {
            this.sendKey = receiveKey;
            this.sendIvPrefix = receiveIvPrefix;
            this.receiveKey = sendKey;
            this.receiveIvPrefix = sendIvPrefix;
        }

        this.sendSequence = 0L;
        this.receiveSequence = 0L;
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] hkdf(byte[] bytes, byte[] bytes2, byte[] bytes3, int i) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(bytes2 != null && bytes2.length != 0 ? bytes2 : new byte[32], "HmacSHA256"));
            byte[] bytes4 = mac.doFinal(bytes);
            mac.init(new SecretKeySpec(bytes4, "HmacSHA256"));
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bytes5 = new byte[0];

            for (int j = 1; byteArrayOutputStream.size() < i; j++) {
                mac.update(bytes5);
                mac.update(bytes3);
                mac.update((byte)j);
                bytes5 = mac.doFinal();
                byteArrayOutputStream.writeBytes(bytes5);
            }

            return Arrays.copyOf(byteArrayOutputStream.toByteArray(), i);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("hkdf unavailable", exception);
        }
    }

    synchronized byte[] seal(byte[] bytes) throws GeneralSecurityException {
        if (this.closed) {
            throw new GeneralSecurityException("IPC context closed");
        } else {
            long sendSequence = this.sendSequence;
            if (sendSequence < 0L) {
                throw new GeneralSecurityException("IPC sequence exhausted");
            } else {
                byte[] nonce = buildNonce(this.sendIvPrefix, sendSequence);
                byte[] longToBytes2 = longToBytes(sendSequence);
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(1, new SecretKeySpec(this.sendKey, "AES"), new GCMParameterSpec(128, nonce));
                cipher.updateAAD(longToBytes2);
                byte[] bytes4 = cipher.doFinal(bytes);
                this.sendSequence = sendSequence + 1L;
                ByteBuffer byteBuffer = ByteBuffer.allocate(12 + bytes4.length);
                byteBuffer.putInt(8 + bytes4.length);
                byteBuffer.put(longToBytes2);
                byteBuffer.put(bytes4);
                return byteBuffer.array();
            }
        }
    }

    synchronized byte[] open(byte[] bytes) throws SecurityException {
        if (this.closed) {
            throw new SecurityException("IPC context closed");
        } else if (this.receiveSequence < 0L) {
            throw new SecurityException("IPC sequence exhausted");
        } else if (bytes.length < 24) {
            throw new SecurityException("IPC frame too short");
        } else {
            byte[] bytes2 = Arrays.copyOfRange(bytes, 0, 8);
            long longValue = ByteBuffer.wrap(bytes2).getLong();
            if (longValue != this.receiveSequence) {
                throw new SecurityException("IPC sequence violation: expected " + this.receiveSequence + " got " + longValue);
            } else {
                byte[] bytes3 = Arrays.copyOfRange(bytes, 8, bytes.length);
                byte[] nonce = buildNonce(this.receiveIvPrefix, longValue);

                try {
                    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    cipher.init(2, new SecretKeySpec(this.receiveKey, "AES"), new GCMParameterSpec(128, nonce));
                    cipher.updateAAD(bytes2);
                    byte[] bytes5 = cipher.doFinal(bytes3);
                    this.receiveSequence = longValue + 1L;
                    return bytes5;
                } catch (AEADBadTagException exception) {
                    throw new SecurityException("IPC authentication failed (tampered or forged frame)", exception);
                } catch (GeneralSecurityException exception2) {
                    throw new SecurityException("IPC decryption error", exception2);
                }
            }
        }
    }

    private static byte[] buildNonce(byte[] bytes, long l) {
        byte[] bytes2 = new byte[bytes.length + 8];
        System.arraycopy(bytes, 0, bytes2, 0, bytes.length);
        System.arraycopy(longToBytes(l), 0, bytes2, bytes.length, 8);
        return bytes2;
    }

    private static byte[] longToBytes(long l) {
        return ByteBuffer.allocate(8).putLong(l).array();
    }

    @Override
    public synchronized void close() {
        this.closed = true;
        Arrays.fill(this.sendKey, (byte)0);
        Arrays.fill(this.receiveKey, (byte)0);
        Arrays.fill(this.sendIvPrefix, (byte)0);
        Arrays.fill(this.receiveIvPrefix, (byte)0);
    }
}
