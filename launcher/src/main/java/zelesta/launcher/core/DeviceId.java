package zelesta.launcher.core;

import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import zelesta.boot.NativeGuard;

public final class DeviceId {
    private static String cachedDeviceId;

    private DeviceId() {
    }

    public static synchronized String deviceId() throws Exception {
        // Vendor HWID / TPM device fingerprinting disabled (original logic kept below).
        return "LOCAL";
    }

    public static DeviceProof signChallenge(String text2, String text3, String text4, String text5) {
        // Vendor device challenge signing disabled (original logic kept below).
        return new DeviceProof("", "", "disabled");
    }

    @SuppressWarnings("unused")
    private static synchronized String deviceIdVendor() throws Exception {
        if (cachedDeviceId == null) {
            String text2 = Advapi32Util.registryGetStringValue(WinReg.HKEY_LOCAL_MACHINE, "SOFTWARE\\Microsoft\\Cryptography", "MachineGuid");
            StringBuilder builder = new StringBuilder(text2.trim().toLowerCase()).append('|').append(readHardwareSerials());
            if (NativeGuard.isLoaded()) {
                String orCreateDeviceKeyPublic = NativeGuard.getOrCreateDeviceKeyPublic();
                if (orCreateDeviceKeyPublic != null && !orCreateDeviceKeyPublic.isBlank()) {
                    builder.append('|').append(orCreateDeviceKeyPublic.trim());
                }
            }

            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(builder.toString().getBytes(StandardCharsets.UTF_8));
            cachedDeviceId = "ZL1-" + HexFormat.of().formatHex(bytes);
        }

        return cachedDeviceId;
    }

    @SuppressWarnings("unused")
    private static DeviceProof signChallengeVendor(String text2, String text3, String text4, String text5) {
        if (!NativeGuard.isLoaded()) {
            throw new SecurityException("Launcher native security guard is not loaded");
        } else {
            String orCreateDeviceKeyPublic = NativeGuard.getOrCreateDeviceKeyPublic();
            if (orCreateDeviceKeyPublic != null && !orCreateDeviceKeyPublic.isBlank()) {
                byte[] bytes = ("ZLS-DEVICE-AUTH-V1|" + text2 + "|" + text3 + "|" + text4 + "|" + text5).getBytes(StandardCharsets.UTF_8);
                byte[] bytes2 = NativeGuard.signDeviceChallenge(bytes);
                if (bytes2 != null && bytes2.length == 64) {
                    String deviceKeyProvider = NativeGuard.getDeviceKeyProvider();
                    return new DeviceProof(
                        orCreateDeviceKeyPublic.trim(), Base64.getEncoder().encodeToString(bytes2), deviceKeyProvider != null && !deviceKeyProvider.isBlank() ? deviceKeyProvider.trim() : "unknown"
                    );
                } else {
                    throw new SecurityException("Device challenge signing failed");
                }
            } else {
                throw new SecurityException("Device key unavailable");
            }
        }
    }

    private static String readHardwareSerials() throws Exception {
        Process start = new ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-Command",
                "$ErrorActionPreference='SilentlyContinue';$b=(Get-CimInstance Win32_BaseBoard).SerialNumber;$c=(Get-CimInstance Win32_Processor | Select-Object -First 1).ProcessorId;$d=(Get-Partition -DriveLetter C | Get-Disk).SerialNumber;Write-Output \"$b|$c|$d\""
            )
            .redirectErrorStream(true)
            .start();
        start.getOutputStream().close();
        String text2 = new String(start.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!start.waitFor(20L, TimeUnit.SECONDS)) {
            start.destroyForcibly();
        }

        return text2.trim().replaceAll("\\s+", "");
    }

    public record DeviceProof(String publicKey, String signature, String provider) {
    }
}
