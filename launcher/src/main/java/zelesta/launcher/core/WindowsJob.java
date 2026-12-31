package zelesta.launcher.core;

import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.BaseTSD.SIZE_T;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;

public final class WindowsJob {
    private static final int JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE = 8192;
    private static final int JOB_OBJECT_EXTENDED_LIMIT_INFORMATION_CLASS = 9;
    private static final int PROCESS_SET_QUOTA = 256;
    private static final int PROCESS_TERMINATE = 1;
    private static final HANDLE JOB = Platform.isWindows() ? createKillOnCloseJob() : null;

    private WindowsJob() {
    }

    private static HANDLE createKillOnCloseJob() {
        try {
            Kernel32 kernel = Kernel32.INSTANCE;
            HANDLE handle = kernel.CreateJobObjectW(null, null);
            if (handle != null && !WinNT.INVALID_HANDLE_VALUE.equals(handle)) {
                boolean flag = false;

                HANDLE handle2;
                try {
                    JOBOBJECT_EXTENDED_LIMIT_INFORMATION jobobjectExtendedLimitInformation = new JOBOBJECT_EXTENDED_LIMIT_INFORMATION();
                    jobobjectExtendedLimitInformation.BasicLimitInformation.LimitFlags = JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;
                    flag = kernel.SetInformationJobObject(handle, JOB_OBJECT_EXTENDED_LIMIT_INFORMATION_CLASS, jobobjectExtendedLimitInformation, jobobjectExtendedLimitInformation.size());
                    if (!flag) {
                        System.err.println("[WindowsJob] SetInformationJobObject failed: " + Native.getLastError());
                        return null;
                    }

                    handle2 = handle;
                } finally {
                    if (!flag) {
                        kernel.CloseHandle(handle);
                    }
                }

                return handle2;
            } else {
                System.err.println("[WindowsJob] CreateJobObjectW failed: " + Native.getLastError());
                return null;
            }
        } catch (LinkageError | RuntimeException throwable) {
            System.err.println("[WindowsJob] Failed to initialize job object: " + throwable.getMessage());
            return null;
        }
    }

    public static boolean isAvailable() {
        return JOB != null && !WinNT.INVALID_HANDLE_VALUE.equals(JOB);
    }

    public static boolean assign(Process process) {
        if (!isAvailable() || process == null) {
            return false;
        }

        long pid = process.pid();

        try {
            HANDLE handle = Kernel32.INSTANCE.OpenProcess(257, false, (int)pid);
            if (handle == null || WinNT.INVALID_HANDLE_VALUE.equals(handle)) {
                System.err.println("[WindowsJob] OpenProcess failed for pid " + pid + ": " + Native.getLastError());
                return false;
            }

            try {
                boolean assigned = Kernel32.INSTANCE.AssignProcessToJobObject(JOB, handle);
                if (!assigned) {
                    System.err.println("[WindowsJob] AssignProcessToJobObject failed for pid " + pid + ": " + Native.getLastError());
                }

                return assigned;
            } finally {
                Kernel32.INSTANCE.CloseHandle(handle);
            }
        } catch (LinkageError | RuntimeException throwable) {
            System.err.println("[WindowsJob] assign failed for pid " + pid + ": " + throwable.getMessage());
            return false;
        }
    }

    public static class IO_COUNTERS extends Structure {
        public long ReadOperationCount;
        public long WriteOperationCount;
        public long OtherOperationCount;
        public long ReadTransferCount;
        public long WriteTransferCount;
        public long OtherTransferCount;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                "ReadOperationCount",
                "WriteOperationCount",
                "OtherOperationCount",
                "ReadTransferCount",
                "WriteTransferCount",
                "OtherTransferCount"
            );
        }
    }

    public static class JOBOBJECT_BASIC_LIMIT_INFORMATION extends Structure {
        public long PerProcessUserTimeLimit;
        public long PerJobUserTimeLimit;
        public int LimitFlags;
        public SIZE_T MinimumWorkingSetSize;
        public SIZE_T MaximumWorkingSetSize;
        public int ActiveProcessLimit;
        public ULONG_PTR Affinity;
        public int PriorityClass;
        public int SchedulingClass;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                "PerProcessUserTimeLimit",
                "PerJobUserTimeLimit",
                "LimitFlags",
                "MinimumWorkingSetSize",
                "MaximumWorkingSetSize",
                "ActiveProcessLimit",
                "Affinity",
                "PriorityClass",
                "SchedulingClass"
            );
        }
    }

    public static class JOBOBJECT_EXTENDED_LIMIT_INFORMATION extends Structure {
        public JOBOBJECT_BASIC_LIMIT_INFORMATION BasicLimitInformation = new JOBOBJECT_BASIC_LIMIT_INFORMATION();
        public IO_COUNTERS IoInfo = new IO_COUNTERS();
        public SIZE_T ProcessMemoryLimit;
        public SIZE_T JobMemoryLimit;
        public SIZE_T PeakProcessMemoryLimit;
        public SIZE_T PeakJobMemoryLimit;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                "BasicLimitInformation", "IoInfo", "ProcessMemoryLimit", "JobMemoryLimit", "PeakProcessMemoryLimit", "PeakJobMemoryLimit"
            );
        }
    }

    public interface Kernel32 extends StdCallLibrary {
        Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class);

        HANDLE CreateJobObjectW(Pointer pointer, String text);

        boolean SetInformationJobObject(HANDLE handle, int i, Structure structure, int i2);

        boolean AssignProcessToJobObject(HANDLE handle, HANDLE handle2);

        HANDLE OpenProcess(int i, boolean flag, int i2);

        HANDLE GetCurrentProcess();

        boolean CloseHandle(HANDLE handle);

        boolean IsDebuggerPresent();

        boolean CheckRemoteDebuggerPresent(HANDLE handle, IntByReference intByReference);
    }
}
