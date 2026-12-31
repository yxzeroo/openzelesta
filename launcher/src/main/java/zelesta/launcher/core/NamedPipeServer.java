package zelesta.launcher.core;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinBase.OVERLAPPED;
import com.sun.jna.platform.win32.WinBase.SECURITY_ATTRIBUTES;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;

final class NamedPipeServer implements AutoCloseable {
    private static final int PIPE_ACCESS_DUPLEX = 3;
    private static final int FILE_FLAG_FIRST_PIPE_INSTANCE = 524288;
    private static final int FILE_FLAG_OVERLAPPED = 1073741824;
    private static final int PIPE_TYPE_BYTE = 0;
    private static final int PIPE_READMODE_BYTE = 0;
    private static final int PIPE_WAIT = 0;
    private static final int PIPE_REJECT_REMOTE_CLIENTS = 8;
    private static final int BUFFER_SIZE = 65536;
    private static final int ERROR_PIPE_CONNECTED = 535;
    private static final int ERROR_IO_PENDING = 997;
    private static final int ERROR_OPERATION_ABORTED = 995;
    private static final int INT_NEG_2147483648 = Integer.MIN_VALUE;
    private static final int OPEN_EXISTING = 3;
    private final String name;
    private final HANDLE handle;
    private final HANDLE connectEvent;
    private final HANDLE readEvent;
    private final HANDLE writeEvent;
    private final Memory memory = new Memory(65536L);
    private final Memory writeBuffer = new Memory(65536L);
    private final Object readLock = new Object();
    private final Object writeLock = new Object();
    private volatile boolean connected;
    private volatile boolean closed;

    private NamedPipeServer(String name, HANDLE handle, HANDLE connectEvent, HANDLE readEvent, HANDLE writeEvent) {
        this.name = name;
        this.handle = handle;
        this.connectEvent = connectEvent;
        this.readEvent = readEvent;
        this.writeEvent = writeEvent;
    }

    static String randomPipeName() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return "\\\\.\\pipe\\zelesta-" + HexFormat.of().formatHex(bytes);
    }

    static NamedPipeServer create(String name) throws IOException {
        SECURITY_ATTRIBUTES securityAttributes = createSecurityAttributes();
        HANDLE handle = Kernel32.INSTANCE.CreateNamedPipeW(name, 1074266115, 8, 1, BUFFER_SIZE, BUFFER_SIZE, 0, securityAttributes);
        if (handle != null && !WinBase.INVALID_HANDLE_VALUE.equals(handle)) {
            HANDLE connectEvent = Kernel32.INSTANCE.CreateEventW(null, true, false, null);
            HANDLE readEvent = Kernel32.INSTANCE.CreateEventW(null, true, false, null);
            HANDLE writeEvent = Kernel32.INSTANCE.CreateEventW(null, true, false, null);
            if (connectEvent != null && readEvent != null && writeEvent != null) {
                return new NamedPipeServer(name, handle, connectEvent, readEvent, writeEvent);
            }

            Kernel32.INSTANCE.CloseHandle(handle);
            if (connectEvent != null) {
                Kernel32.INSTANCE.CloseHandle(connectEvent);
            }

            if (readEvent != null) {
                Kernel32.INSTANCE.CloseHandle(readEvent);
            }

            if (writeEvent != null) {
                Kernel32.INSTANCE.CloseHandle(writeEvent);
            }

            throw new IOException("CreateEventW failed (error " + Kernel32.INSTANCE.GetLastError() + ")");
        } else {
            throw new IOException("CreateNamedPipeW failed (error " + Kernel32.INSTANCE.GetLastError() + "); pipe squatted or already exists: " + name);
        }
    }

    private static SECURITY_ATTRIBUTES createSecurityAttributes() throws IOException {
        String text3 = "D:(A;;GA;;;" + Advapi32Util.getAccountByName(System.getProperty("user.name")).sidString + ")S:(ML;;NW;;;ME)";
        PointerByReference pointerByReference = new PointerByReference();
        boolean flag3 = Advapi32.INSTANCE.ConvertStringSecurityDescriptorToSecurityDescriptorW(text3, 1, pointerByReference, null);
        if (!flag3) {
            throw new IOException("ConvertStringSecurityDescriptorToSecurityDescriptorW failed (error " + Kernel32.INSTANCE.GetLastError() + ")");
        } else {
            SECURITY_ATTRIBUTES securityAttributes = new SECURITY_ATTRIBUTES();
            securityAttributes.dwLength = new DWORD(securityAttributes.size());
            securityAttributes.lpSecurityDescriptor = pointerByReference.getValue();
            securityAttributes.bInheritHandle = false;
            return securityAttributes;
        }
    }

    String getName() {
        return this.name;
    }

    int acceptClient() throws IOException {
        OVERLAPPED overlapped = newOverlapped(this.connectEvent);
        Kernel32.INSTANCE.ResetEvent(this.connectEvent);
        if (!Kernel32.INSTANCE.ConnectNamedPipe(this.handle, overlapped)) {
            int i = Kernel32.INSTANCE.GetLastError();
            if (i != ERROR_PIPE_CONNECTED) {
                if (i != ERROR_IO_PENDING) {
                    throw new IOException("ConnectNamedPipe failed (error " + i + ")");
                }

                IntByReference intByReference = new IntByReference();
                if (!Kernel32.INSTANCE.GetOverlappedResult(this.handle, overlapped, intByReference, true)) {
                    throw new IOException("ConnectNamedPipe failed (error " + Kernel32.INSTANCE.GetLastError() + ")");
                }
            }
        }

        if (this.closed) {
            throw new IOException("NamedPipeServer closed while waiting for connection");
        } else {
            this.connected = true;
            IntByReference intByReference2 = new IntByReference();
            if (!Kernel32.INSTANCE.GetNamedPipeClientProcessId(this.handle, intByReference2)) {
                throw new IOException("GetNamedPipeClientProcessId failed (error " + Kernel32.INSTANCE.GetLastError() + ")");
            } else {
                return intByReference2.getValue();
            }
        }
    }

    void disconnect() {
        Kernel32.INSTANCE.DisconnectNamedPipe(this.handle);
    }

    private static OVERLAPPED newOverlapped(HANDLE hEvent) {
        OVERLAPPED overlapped = new OVERLAPPED();
        overlapped.hEvent = hEvent;
        overlapped.setAutoSynch(false);
        overlapped.write();
        return overlapped;
    }

    byte[] readBytes(int length) throws IOException {
        synchronized (this.readLock) {
            if (this.closed) {
                throw new IOException("NamedPipeServer is closed");
            }

            byte[] bytes = new byte[length];
            int offset = 0;
            OVERLAPPED overlapped = newOverlapped(this.readEvent);

            while (offset < length) {
                int chunk = Math.min(length - offset, (int)this.memory.size());
                IntByReference transferred = new IntByReference();
                Kernel32.INSTANCE.ResetEvent(this.readEvent);
                boolean done = Kernel32.INSTANCE.ReadFile(this.handle, this.memory, chunk, null, overlapped);
                if (!done) {
                    int error = Kernel32.INSTANCE.GetLastError();
                    if (error != ERROR_IO_PENDING) {
                        throw new IOException("ReadFile failed/pipe closed (error " + error + ")");
                    }
                }

                if (!Kernel32.INSTANCE.GetOverlappedResult(this.handle, overlapped, transferred, true)) {
                    throw new IOException("ReadFile overlapped failed (error " + Kernel32.INSTANCE.GetLastError() + ")");
                }

                int read = transferred.getValue();
                if (read <= 0) {
                    throw new IOException("ReadFile returned 0 bytes (peer closed)");
                }

                this.memory.read(0L, bytes, offset, read);
                offset += read;
            }

            return bytes;
        }
    }

    void writeBytes(byte[] bytes) throws IOException {
        synchronized (this.writeLock) {
            if (this.closed) {
                throw new IOException("NamedPipeServer is closed");
            }

            int offset = 0;
            OVERLAPPED overlapped = newOverlapped(this.writeEvent);

            while (offset < bytes.length) {
                int chunk = Math.min(bytes.length - offset, (int)this.writeBuffer.size());
                this.writeBuffer.write(0L, bytes, offset, chunk);
                IntByReference transferred = new IntByReference();
                Kernel32.INSTANCE.ResetEvent(this.writeEvent);
                boolean done = Kernel32.INSTANCE.WriteFile(this.handle, this.writeBuffer, chunk, null, overlapped);
                if (!done) {
                    int error = Kernel32.INSTANCE.GetLastError();
                    if (error != ERROR_IO_PENDING) {
                        throw new IOException("WriteFile failed (error " + error + ")");
                    }
                }

                if (!Kernel32.INSTANCE.GetOverlappedResult(this.handle, overlapped, transferred, true)) {
                    throw new IOException("WriteFile overlapped failed (error " + Kernel32.INSTANCE.GetLastError() + ")");
                }

                int written = transferred.getValue();
                if (written <= 0) {
                    throw new IOException("WriteFile wrote 0 bytes");
                }

                offset += written;
            }
        }
    }

    void sendMessage(IpcCrypto ipcCrypto, String text2) throws IOException, GeneralSecurityException {
        synchronized (this.writeLock) {
            byte[] bytes = ipcCrypto.encrypt(text2.getBytes(StandardCharsets.UTF_8));
            this.writeBytes(bytes);
        }
    }

    String receiveMessage(IpcCrypto ipcCrypto) throws IOException {
        byte[] bytes = this.readBytes(4);
        int intValue = ByteBuffer.wrap(bytes).getInt();
        if (intValue >= 8 && intValue <= 1048576) {
            byte[] bytes2 = this.readBytes(intValue);
            byte[] bytes3 = ipcCrypto.decrypt(bytes2);
            return new String(bytes3, StandardCharsets.UTF_8);
        } else {
            throw new IOException("Invalid IPC frame length: " + intValue);
        }
    }

    @Override
    public void close() {
        if (!this.closed) {
            this.closed = true;

            try {
                Kernel32.INSTANCE.CancelIoEx(this.handle, null);
            } catch (Throwable ignored) {
            }

            Kernel32.INSTANCE.DisconnectNamedPipe(this.handle);
            Kernel32.INSTANCE.CloseHandle(this.handle);
            if (this.connectEvent != null) {
                Kernel32.INSTANCE.CloseHandle(this.connectEvent);
            }

            if (this.readEvent != null) {
                Kernel32.INSTANCE.CloseHandle(this.readEvent);
            }

            if (this.writeEvent != null) {
                Kernel32.INSTANCE.CloseHandle(this.writeEvent);
            }
        }
    }

    private interface Advapi32 extends StdCallLibrary {
        Advapi32 INSTANCE = Native.load("advapi32", Advapi32.class, W32APIOptions.UNICODE_OPTIONS);

        boolean ConvertStringSecurityDescriptorToSecurityDescriptorW(String text2, int i, PointerByReference pointerByReference, IntByReference intByReference);
    }

    private interface Kernel32 extends StdCallLibrary {
        Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class, W32APIOptions.UNICODE_OPTIONS);

        HANDLE CreateNamedPipeW(String text2, int i, int i2, int i3, int i4, int i5, int i6, SECURITY_ATTRIBUTES securityAttributes);

        HANDLE CreateEventW(Pointer pointer, boolean flag3, boolean flag4, String text2);

        boolean ResetEvent(HANDLE handle);

        HANDLE CreateFileW(String text2, int i, int i2, Pointer pointer, int i3, int i4, HANDLE handle);

        boolean ConnectNamedPipe(HANDLE handle, OVERLAPPED overlapped);

        boolean DisconnectNamedPipe(HANDLE handle);

        boolean ReadFile(HANDLE handle, Pointer pointer, int i, IntByReference intByReference, OVERLAPPED overlapped);

        boolean WriteFile(HANDLE handle, Pointer pointer, int i, IntByReference intByReference, OVERLAPPED overlapped);

        boolean GetOverlappedResult(HANDLE handle, OVERLAPPED overlapped, IntByReference intByReference, boolean flag3);

        boolean CancelIoEx(HANDLE handle, Pointer pointer);

        boolean CloseHandle(HANDLE handle);

        boolean GetNamedPipeClientProcessId(HANDLE handle, IntByReference intByReference);

        int GetLastError();
    }
}
