package zelesta.launcher.core;

import com.google.gson.JsonObject;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import com.sun.jna.ptr.IntByReference;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import zelesta.boot.NativeGuard;

public final class AntiDebug {
    private static final Set<String> FORBIDDEN_PROCESSES = Set.of(
        "x64dbg.exe",
        "x32dbg.exe",
        "ida.exe",
        "ida64.exe",
        "cheatengine.exe",
        "cheatengine-x86_64.exe",
        "cheatengine-i386.exe",
        "cheatengine-x86_64-sse4-avx2.exe",
        "scylla.exe",
        "scylla_x64.exe",
        "scylla_x86.exe",
        "wireshark.exe",
        "dumpcap.exe",
        "fiddler.exe",
        "charles.exe",
        "httpdebuggerui.exe",
        "httpdebugger.exe",
        "processhacker.exe",
        "ghidra.exe",
        "dnspy.exe",
        "ilspy.exe",
        "recaf.exe",
        "jclasslib.exe",
        "bytecode-viewer.exe",
        "jd-gui.exe",
        "procdump.exe",
        "procdump64.exe",
        "mitmproxy.exe",
        "burpsuite.exe"
    );
    private static final Set<String> SNIFFER_PROCESSES = Set.of(
        "wireshark.exe",
        "dumpcap.exe",
        "fiddler.exe",
        "charles.exe",
        "httpdebuggerui.exe",
        "httpdebugger.exe",
        "mitmproxy.exe",
        "burpsuite.exe"
    );
    private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(action -> {
        Thread thread = new Thread(action, "zelesta-security-watchdog");
        thread.setDaemon(true);
        return thread;
    });
    private static volatile boolean snifferReported = false;

    private AntiDebug() {
    }

    public static void start() {
        // Vendor anti-debug, anti-VM, and security alert telemetry disabled (implementations kept below).
    }

    public static void runStartupChecks() {
        // Vendor startup checks disabled (implementations kept below).
    }

    @SuppressWarnings("unused")
    private static void startVendor() {
        runStartupChecksVendor();
        WATCHDOG.scheduleWithFixedDelay(AntiDebug::runPeriodicChecks, 1500L, 1500L, TimeUnit.MILLISECONDS);
    }

    @SuppressWarnings("unused")
    private static void runStartupChecksVendor() {
        checkNativeGuard();
        checkNativeDebugger();
        checkJvmArguments();
        AntiVm.exitIfVirtualMachine();
        checkProcesses();
        checkSnifferDriver();
        probeVersionEndpoint();
    }

    private static void runPeriodicChecks() {
        checkNativeGuard();
        checkNativeDebugger();
        checkJvmArguments();
        checkProcesses();
        checkSnifferDriver();
    }

    private static void checkSnifferDriver() {
        if (!snifferReported && Platform.isWindows()) {
            try {
                for (String service : new String[]{"npcap", "npf", "npcapwifi"}) {
                    if (Advapi32Util.registryKeyExists(WinReg.HKEY_LOCAL_MACHINE, "SYSTEM\\CurrentControlSet\\Services\\" + service)) {
                        snifferReported = true;
                        Api.postJson(
                            "/launcher/security/alert",
                            Map.of("category", "SNIFFER_DRIVER_PRESENT", "details", "Packet-capture driver service installed: " + service),
                            Api.getSessionToken()
                        );
                        return;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static void checkNativeGuard() {
        if (NativeGuard.isLoaded()) {
            if (!NativeGuard.checkRuntime()) {
                reportAndExit("Launcher native guard check failed", "SELF_TAMPER");
            }
        } else if (InstallerStamp.isPackaged()) {
            reportAndExit("Launcher native guard missing in packaged build", "SELF_TAMPER");
        }
    }

    public static void checkNativeDebugger() {
        if (Platform.isWindows()) {
            try {
                if (WindowsJob.Kernel32.INSTANCE.IsDebuggerPresent()) {
                    reportAndExit("IsDebuggerPresent returned true", "DEBUGGER_DETECTED");
                }

                IntByReference intByReference = new IntByReference();
                if (WindowsJob.Kernel32.INSTANCE.CheckRemoteDebuggerPresent(WindowsJob.Kernel32.INSTANCE.GetCurrentProcess(), intByReference)
                    && intByReference.getValue() != 0) {
                    reportAndExit("CheckRemoteDebuggerPresent returned true", "DEBUGGER_DETECTED");
                }
            } catch (Throwable ignored) {
            }
        }
    }

    static boolean isForbiddenJvmArgument(String text) {
        String text2 = text.toLowerCase(Locale.ROOT);
        return text2.startsWith("-javaagent:")
            || text2.startsWith("-agentlib:")
            || text2.startsWith("-agentpath:")
            || text2.equals("-xdebug")
            || text2.equals("-xrunjdwp")
            || text2.startsWith("-xrunjdwp:")
            || text2.equals("-djava.system.class.loader")
            || text2.startsWith("-djava.system.class.loader=")
            || text2.equals("-xx:-disableattachmechanism")
            || text2.equals("-xx:+enabledynamicagentloading")
            || text2.equals("-xx:+allowredefinitiontoadddeletemethods")
            || text2.equals("-xverify:none");
    }

    public static void checkJvmArguments() {
        try {
            List<String> arguments = ManagementFactory.getRuntimeMXBean().getInputArguments();
            boolean attachDisabled = false;
            boolean agentLoadingDisabled = false;

            for (String argument : arguments) {
                if (isForbiddenJvmArgument(argument)) {
                    reportAndExit("Disallowed JVM argument", "DEBUGGER_DETECTED");
                }

                String lower = argument.toLowerCase(Locale.ROOT);
                if (lower.equals("-xx:+disableattachmechanism")) {
                    attachDisabled = true;
                }

                if (lower.equals("-xx:-enabledynamicagentloading")) {
                    agentLoadingDisabled = true;
                }
            }

            if (Boolean.parseBoolean(System.getProperty("jdk.attach.allowAttachSelf", "false"))) {
                reportAndExit("Self-attach enabled", "DEBUGGER_DETECTED");
            }

            if (InstallerStamp.isPackaged() && (!attachDisabled || !agentLoadingDisabled)) {
                reportAndExit("Missing JVM hardening arguments", "SELF_TAMPER");
            }
        } catch (Throwable throwable) {
            System.err.println("[AntiDebug] JVM argument check inconclusive: " + throwable);
        }
    }

    private static void reportAndExit(String text, String text2) {
        try {
            Api.postJson("/launcher/security/alert", Map.of("category", text2, "details", text), Api.getSessionToken());
        } catch (Throwable ignored) {
        }

        System.err.println("[AntiDebug] Closing launcher.");
        System.err.flush();
        System.exit(0);
    }

    public static void checkProcesses() {
        try {
            String text = ProcessHandle.allProcesses()
                .map(ProcessHandle::info)
                .map(info -> info.command().orElse(""))
                .filter(text2 -> !text2.isEmpty())
                .filter(text3 -> {
                    String text4 = text3;
                    int i = Math.max(text3.lastIndexOf(47), text3.lastIndexOf(92));
                    if (i >= 0 && i + 1 < text3.length()) {
                        text4 = text3.substring(i + 1);
                    }

                    return FORBIDDEN_PROCESSES.contains(text4.toLowerCase(Locale.ROOT));
                })
                .findFirst()
                .orElse(null);
            if (text != null) {
                String text5 = text;
                int i2 = Math.max(text.lastIndexOf(47), text.lastIndexOf(92));
                if (i2 >= 0 && i2 + 1 < text.length()) {
                    text5 = text.substring(i2 + 1);
                }

                String text6 = SNIFFER_PROCESSES.contains(text5.toLowerCase(Locale.ROOT)) ? "SNIFFER_DETECTED" : "DEBUGGER_DETECTED";
                reportAndExit("Disallowed analysis process running: " + text, text6);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void probeVersionEndpoint() {
        try {
            JsonObject json = Api.getJson("/launcher/version");
            if (json == null || !json.has("launcherVersion")) {
                System.err.println("Launcher version endpoint returned an invalid response.");
            }
        } catch (Throwable throwable) {
            System.err.println("Launcher version check unavailable; authenticated actions still require a secure connection.");
        }
    }
}
