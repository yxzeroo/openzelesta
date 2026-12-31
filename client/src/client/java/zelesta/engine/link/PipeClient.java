package zelesta.engine.link;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinBase.OVERLAPPED;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class PipeClient implements AutoCloseable {
    private static final int INT_NEG_2147483648 = Integer.MIN_VALUE;
    private static final int GENERIC_WRITE = 1073741824;
    private static final int OPEN_EXISTING = 3;
    private static final int FILE_FLAG_OVERLAPPED = 1073741824;
    private static final int ERROR_PIPE_BUSY = 231;
    private static final int ERROR_IO_PENDING = 997;
    private static final int BUFFER_SIZE = 65536;
    private final HANDLE handle;
    private final HANDLE readEvent;
    private final HANDLE writeEvent;
    private final Memory memory = new Memory(65536L);
    private final Memory writeBuffer = new Memory(65536L);
    private final Object readLock = new Object();
    private final Object writeLock = new Object();
    private volatile boolean closed;

    private PipeClient(HANDLE handle, HANDLE readEvent, HANDLE writeEvent) {
        this.handle = handle;
        this.readEvent = readEvent;
        this.writeEvent = writeEvent;
    }

    public static PipeClient connect(String text, int i) throws IOException {
        long l = System.currentTimeMillis() + i;

        while (System.currentTimeMillis() <= l) {
            HANDLE handle = Callback.INSTANCE.CreateFileW(text, -1073741824, 0, null, OPEN_EXISTING, 1073741824, null);
            if (handle != null && !WinBase.INVALID_HANDLE_VALUE.equals(handle)) {
                HANDLE readEvent = Callback.INSTANCE.CreateEventW(null, true, false, null);
                HANDLE writeEvent = Callback.INSTANCE.CreateEventW(null, true, false, null);
                if (readEvent != null && writeEvent != null) {
                    return new PipeClient(handle, readEvent, writeEvent);
                }

                Callback.INSTANCE.CloseHandle(handle);
                if (readEvent != null) {
                    Callback.INSTANCE.CloseHandle(readEvent);
                }

                if (writeEvent != null) {
                    Callback.INSTANCE.CloseHandle(writeEvent);
                }

                throw new IOException("CreateEventW failed (error " + Callback.INSTANCE.GetLastError() + ")");
            }

            int i3 = Callback.INSTANCE.GetLastError();
            if (i3 == ERROR_PIPE_BUSY) {
                Callback.INSTANCE.WaitNamedPipeW(text, 500);
            } else {
                try {
                    Thread.sleep(50L);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while waiting for named pipe", exception);
                }
            }
        }

        throw new IOException("Timed out connecting to named pipe: " + text);
    }

    private static OVERLAPPED newOverlapped(HANDLE hEvent) {
        OVERLAPPED overlapped = new OVERLAPPED();
        overlapped.hEvent = hEvent;
        overlapped.setAutoSynch(false);
        overlapped.write();
        return overlapped;
    }

    public byte[] readFully(int length) throws IOException {
        synchronized (this.readLock) {
            if (this.closed) {
                throw new IOException("Pipe client is closed");
            }

            byte[] bytes = new byte[length];
            int offset = 0;
            OVERLAPPED overlapped = newOverlapped(this.readEvent);

            while (offset < length) {
                int chunk = Math.min(length - offset, (int)this.memory.size());
                IntByReference transferred = new IntByReference();
                Callback.INSTANCE.ResetEvent(this.readEvent);
                boolean done = Callback.INSTANCE.ReadFile(this.handle, this.memory, chunk, null, overlapped);
                if (!done) {
                    int error = Callback.INSTANCE.GetLastError();
                    if (error != ERROR_IO_PENDING) {
                        throw new IOException("ReadFile failed, pipe closed or broken (error " + error + ")");
                    }
                }

                if (!Callback.INSTANCE.GetOverlappedResult(this.handle, overlapped, transferred, true)) {
                    int error = Callback.INSTANCE.GetLastError();
                    throw new IOException("ReadFile overlapped failed (error " + error + ")");
                }

                int read = transferred.getValue();
                if (read <= 0) {
                    throw new IOException("ReadFile returned 0 bytes (pipe closed by server)");
                }

                this.memory.read(0L, bytes, offset, read);
                offset += read;
            }

            return bytes;
        }
    }

    public void writeFully(byte[] bytes) throws IOException {
        synchronized (this.writeLock) {
            if (this.closed) {
                throw new IOException("Pipe client is closed");
            }

            int offset = 0;
            OVERLAPPED overlapped = newOverlapped(this.writeEvent);

            while (offset < bytes.length) {
                int chunk = Math.min(bytes.length - offset, (int)this.writeBuffer.size());
                this.writeBuffer.write(0L, bytes, offset, chunk);
                IntByReference transferred = new IntByReference();
                Callback.INSTANCE.ResetEvent(this.writeEvent);
                boolean done = Callback.INSTANCE.WriteFile(this.handle, this.writeBuffer, chunk, null, overlapped);
                if (!done) {
                    int error = Callback.INSTANCE.GetLastError();
                    if (error != ERROR_IO_PENDING) {
                        throw new IOException("WriteFile failed (error " + error + ")");
                    }
                }

                if (!Callback.INSTANCE.GetOverlappedResult(this.handle, overlapped, transferred, true)) {
                    int error = Callback.INSTANCE.GetLastError();
                    throw new IOException("WriteFile overlapped failed (error " + error + ")");
                }

                int written = transferred.getValue();
                if (written <= 0) {
                    throw new IOException("WriteFile wrote 0 bytes");
                }

                offset += written;
            }
        }
    }

    public void sendMessage(IpcCipher c_a, String text) throws IOException, GeneralSecurityException {
        byte[] seal = c_a.seal(text.getBytes(StandardCharsets.UTF_8));
        this.writeFully(seal);
    }

    public String readMessage(IpcCipher c_a) throws IOException {
        byte[] fully = this.readFully(4);
        int intValue = ByteBuffer.wrap(fully).getInt();
        if (intValue >= 8 && intValue <= 1048576) {
            byte[] fully2 = this.readFully(intValue);
            byte[] bytes3 = c_a.open(fully2);
            return new String(bytes3, StandardCharsets.UTF_8);
        } else {
            throw new IOException("Invalid IPC frame length: " + intValue);
        }
    }

    @Override
    public synchronized void close() {
        if (!this.closed) {
            this.closed = true;

            try {
                Callback.INSTANCE.CancelIoEx(this.handle, null);
            } catch (Throwable ignored) {
            }

            Callback.INSTANCE.CloseHandle(this.handle);
            if (this.readEvent != null) {
                Callback.INSTANCE.CloseHandle(this.readEvent);
            }

            if (this.writeEvent != null) {
                Callback.INSTANCE.CloseHandle(this.writeEvent);
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private interface Callback extends StdCallLibrary {
        Callback INSTANCE = Native.load("kernel32", Callback.class, W32APIOptions.UNICODE_OPTIONS);

        HANDLE CreateFileW(String text, int i, int i2, Pointer pointer, int i3, int i4, HANDLE handle);

        HANDLE CreateEventW(Pointer pointer, boolean flag2, boolean flag3, String text);

        boolean ResetEvent(HANDLE handle);

        boolean WaitNamedPipeW(String text, int i);

        boolean ReadFile(HANDLE handle, Pointer pointer, int i, IntByReference intByReference, OVERLAPPED overlapped);

        boolean WriteFile(HANDLE handle, Pointer pointer, int i, IntByReference intByReference, OVERLAPPED overlapped);

        boolean GetOverlappedResult(HANDLE handle, OVERLAPPED overlapped, IntByReference intByReference, boolean flag2);

        boolean CancelIoEx(HANDLE handle, Pointer pointer);

        boolean CloseHandle(HANDLE handle);

        int GetLastError();
    }
}
