package zelesta.launcher.core;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class JvmGuard {
    private static final List<String> SUSPICIOUS_PREFIXES = List.of(
        "-javaagent",
        "-agentlib",
        "-agentpath",
        "-xdebug",
        "-xrunjdwp",
        "-xbootclasspath",
        "-djava.system.class.loader",
        "-xx:+enabledynamicagentloading",
        "-xx:-disableattachmechanism",
        "-djdk.attach.allowattachtoself",
        "-xshare:dump",
        "--patch-module"
    );
    private static final List<String> SCRUBBED_ENV_VARS = List.of(
        "JAVA_TOOL_OPTIONS",
        "JDK_JAVA_OPTIONS",
        "_JAVA_OPTIONS",
        "CLASSPATH",
        "ZLS_CONFIG",
        "ZLS_LINK_PORT",
        "ZLS_LINK_PIPE",
        "ZLS_NATIVE",
        "ZELESTA_SITE_HOST",
        "ZELESTA_SITE_URL",
        "ZELESTA_API_URL"
    );
    private static final List<String> BLOCKED_PROPERTY_PREFIXES = List.of(
        "java.",
        "javax.",
        "jdk.",
        "sun.",
        "com.sun.",
        "user.",
        "os.",
        "file.",
        "fabric.",
        "sponge.",
        "mixin.",
        "zelesta.",
        "org.lwjgl.",
        "log4j",
        "jna."
    );
    private static final Pattern ALLOWED_OPTION_PATTERN = Pattern.compile(
        "-X(?:ms|mx|ss)[1-9][0-9]*[kKmMgG]?|-XX:[+-](?:UseG1GC|UseZGC|UseParallelGC|UseSerialGC|ParallelRefProcEnabled|UseStringDeduplication)|-XX:(?:MaxGCPauseMillis|ActiveProcessorCount|ParallelGCThreads|ConcGCThreads)=[1-9][0-9]*"
    );

    private JvmGuard() {
    }

    public static List<String> suspiciousArguments() {
        return suspicious(ManagementFactory.getRuntimeMXBean().getInputArguments());
    }

    static List<String> suspicious(List<String> texts) {
        return texts.stream().filter(text -> {
            if (text.startsWith("@")) {
                return true;
            } else {
                String text2 = text.toLowerCase(Locale.ROOT);
                return SUSPICIOUS_PREFIXES.stream().anyMatch(text2::startsWith);
            }
        }).toList();
    }

    public static void scrub(ProcessBuilder processBuilder) {
        processBuilder.environment().keySet().removeIf(text -> SCRUBBED_ENV_VARS.contains(text.toUpperCase(Locale.ROOT)));
    }

    static boolean isAllowedArgument(String text) {
        if (ALLOWED_OPTION_PATTERN.matcher(text).matches()) {
            return true;
        } else if (text.startsWith("-D") && text.indexOf(34) < 0) {
            int i = text.indexOf(61, 2);
            String text2 = text.substring(2, i < 0 ? text.length() : i).toLowerCase(Locale.ROOT);
            return text2.equals("file.encoding") ? true : !text2.isBlank() && BLOCKED_PROPERTY_PREFIXES.stream().noneMatch(text2::startsWith);
        } else {
            return false;
        }
    }

    public static final class BlockedOptionsException extends Exception {
        public BlockedOptionsException(String text) {
            super(text);
        }
    }
}
