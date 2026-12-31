package zelesta.launcher.core;

import com.sun.jna.NativeLibrary;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import java.io.File;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AntiVm {
    private static final List<String> VM_MAC_PREFIXES = List.of("08:00:27", "00:05:69", "00:0c:29", "00:50:56", "52:54:00");
    private static final List<String> VM_DRIVER_FILES = List.of(
        "System32\\drivers\\VBoxMouse.sys",
        "System32\\drivers\\VBoxGuest.sys",
        "System32\\drivers\\VBoxSF.sys",
        "System32\\drivers\\vmmouse.sys",
        "System32\\drivers\\qemu-ga.sys"
    );
    private static final List<String> SANDBOX_USERNAMES = List.of("sandbox", "virus", "malware", "currentuser", "runner", "sample");

    private AntiVm() {
    }

    public static boolean exitIfVirtualMachine() {
        // Vendor VM detection and telemetry disabled (detectVirtualMachine/reportAndExit kept below).
        return false;
    }

    @SuppressWarnings("unused")
    private static boolean exitIfVirtualMachineVendor() {
        String string = detectVirtualMachine();
        if (string != null) {
            reportAndExit(string);
            return true;
        } else {
            return false;
        }
    }

    public static String detectVirtualMachine() {
        String windir = System.getenv("WINDIR");
        if (windir != null && !windir.isBlank()) {
            List<CharSequence> charSequences = new ArrayList<>();

            for (String text2 : VM_DRIVER_FILES) {
                File file = new File(windir, text2);
                if (file.exists()) {
                    charSequences.add(text2);
                }
            }

            if (charSequences.size() >= 2) {
                return "Driver files: " + String.join(", ", charSequences);
            }
        }

        try {
            NativeLibrary nativeLibrary = NativeLibrary.getInstance("ntdll");

            try {
                nativeLibrary.getFunction("wine_get_version");
                return "Wine emulator detected";
            } catch (UnsatisfiedLinkError ignored) {
            }
        } catch (Throwable ignored2) {
        }

        try {
            if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
                return null;
            }

            String biosKey = "HARDWARE\\Description\\System\\BIOS";
            if (!Advapi32Util.registryKeyExists(WinReg.HKEY_LOCAL_MACHINE, biosKey)) {
                return null;
            }

            String manufacturer = Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, biosKey, "SystemManufacturer");
            String product = Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, biosKey, "SystemProductName");
            if (!isVirtualBios(manufacturer, product)) {
                return null;
            }

            return "VM BIOS: " + ((manufacturer == null ? "" : manufacturer) + " " + (product == null ? "" : product)).trim();
        } catch (Throwable throwable) {
            return null;
        }
    }

    static boolean isVirtualBios(String text, String text2) {
        String text3 = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        String text4 = text2 == null ? "" : text2.trim().toLowerCase(Locale.ROOT);
        if (text3.contains("innotek") && text4.contains("virtualbox")) {
            return true;
        } else if (text3.equals("virtualbox") || text4.equals("virtualbox")) {
            return true;
        } else if (text3.contains("vmware") || text4.startsWith("vmware")) {
            return true;
        } else if (text3.contains("qemu") || text4.contains("standard pc (i440fx") || text4.contains("standard pc (q35")) {
            return true;
        } else if (text3.contains("parallels software") || text4.contains("parallels virtual")) {
            return true;
        } else if (text3.contains("microsoft corporation") && text4.equals("virtual machine")) {
            return true;
        } else if (text3.equals("bochs") || text4.equals("bochs")) {
            return true;
        } else {
            return text3.equals("bhyve") || text4.equals("bhyve") ? true : text3.equals("xen") || text4.contains("hvm domu");
        }
    }

    public static List<String> collectWeakSigns() {
        List<String> signs = new ArrayList<>();

        for (String variable : List.of("VBOX_MSI_INSTALL_PATH", "VBOX_INSTALL_PATH", "VMWARE_PROGRAMS")) {
            if (System.getenv(variable) != null) {
                signs.add("Environment variable: " + variable);
            }
        }

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                for (NetworkInterface networkInterface : Collections.list(interfaces)) {
                    byte[] mac = networkInterface.getHardwareAddress();
                    if (mac != null && mac.length >= 3) {
                        String prefix = String.format("%02x:%02x:%02x", mac[0], mac[1], mac[2]).toLowerCase(Locale.ROOT);
                        if (VM_MAC_PREFIXES.contains(prefix)) {
                            signs.add("Virtual MAC: " + prefix + " (" + networkInterface.getName() + ")");
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        String user = System.getProperty("user.name", "").toLowerCase(Locale.ROOT);
        if (SANDBOX_USERNAMES.contains(user)) {
            signs.add("Sandbox-like username: " + user);
        }

        return signs;
    }

    private static void reportAndExit(String text) {
        try {
            Api.postJson("/launcher/security/alert", Map.of("category", "VM_DETECTED", "details", text), Api.getSessionToken());
        } catch (Throwable ignored) {
        }

        System.err.println("[zelesta] E350");
        System.exit(0);
    }
}
