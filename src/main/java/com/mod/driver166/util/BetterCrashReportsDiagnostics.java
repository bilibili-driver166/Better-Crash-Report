package com.mod.driver166.util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Best-effort hardware information for the fixed report section.
 *
 * <p>Only the JDK is required.  GPU model and VRAM are best-effort: OpenGL is
 * used when available, then the Windows display-adapter registry keys.</p>
 */
public final class BetterCrashReportsDiagnostics {
    private static volatile HardwareInfo HARDWARE_CACHE;

    private BetterCrashReportsDiagnostics() {
    }

    public static synchronized HardwareInfo hardware() {
        HardwareInfo cached = HARDWARE_CACHE;
        if (cached != null) {
            return cached;
        }
        String cpu = null;
        try {
            cpu = cpuName();
        } catch (Throwable ignored) {
        }
        long memoryBytes = 0L;
        try {
            memoryBytes = physicalMemory();
        } catch (Throwable ignored) {
        }
        String gpu = null;
        try {
            gpu = gpuModel();
        } catch (Throwable ignored) {
        }
        String vram = null;
        try {
            vram = gpuMemory();
        } catch (Throwable ignored) {
        }
        HardwareInfo info = new HardwareInfo(
                cpu,
                gpu,
                vram,
                memoryBytes > 0 ? formatBytes(memoryBytes) : null,
                memoryBytes
        );
        HARDWARE_CACHE = info;
        return info;
    }

    public static void warmUp() {
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    hardware();
                } catch (Throwable ignored) {
                }
            }
        }, "bcr-hardware");
        thread.setDaemon(true);
        thread.start();
    }

    public static final class HardwareInfo {
        public final String cpu;
        public final String gpu;
        public final String vram;
        public final String memory;
        public final long memoryBytes;

        private HardwareInfo(String cpu, String gpu, String vram,
                             String memory, long memoryBytes) {
            this.cpu = cpu;
            this.gpu = gpu;
            this.vram = vram;
            this.memory = memory;
            this.memoryBytes = memoryBytes;
        }
    }

    public static String formatBytes(long value) {
        if (value <= 0) {
            return "?";
        }
        double gib = value / 1073741824.0;
        if (gib >= 1.0) {
            return String.format(Locale.ROOT, "%.1f GiB", gib);
        }
        return String.format(Locale.ROOT, "%.0f MiB", value / 1048576.0);
    }

    private static String bytes(long value) {
        return formatBytes(value);
    }

    private static long physicalMemory() {
        try {
            Object os = ManagementFactory.getOperatingSystemMXBean();
            for (String name : new String[]{"getTotalMemorySize", "getTotalPhysicalMemorySize"}) {
                try {
                    Method method = os.getClass().getMethod(name);
                    Object value = method.invoke(os);
                    if (value instanceof Number) {
                        long total = ((Number) value).longValue();
                        if (total > 0) {
                            return total;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return Runtime.getRuntime().maxMemory();
    }

    private static String cpuName() {
        if (isWindows()) {
            String name = regValue(
                    "HKLM\\HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0",
                    "ProcessorNameString"
            );
            if (name != null && !name.trim().isEmpty()) {
                return name.trim();
            }
        }
        String env = System.getenv("PROCESSOR_IDENTIFIER");
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        return System.getProperty("os.arch", "unknown");
    }

    private static String gpuModel() {
        if (isWindows()) {
            Set<String> names = new LinkedHashSet<String>();
            for (String value : regValues(
                    "HKLM\\SYSTEM\\CurrentControlSet\\Control\\Class\\{4d36e968-e325-11ce-bfc1-08002be10318}",
                    "DriverDesc"
            )) {
                if (value != null && !value.trim().isEmpty()) {
                    names.add(value.trim());
                }
            }
            if (!names.isEmpty()) {
                return String.join(" / ", names);
            }
        }
        return null;
    }

    private static String gpuMemory() {
        if (!isWindows()) {
            return null;
        }
        long best = 0L;
        String base = "HKLM\\SYSTEM\\CurrentControlSet\\Control\\Class\\{4d36e968-e325-11ce-bfc1-08002be10318}";
        for (String raw : regValues(base, "HardwareInformation.qwMemorySize")) {
            long value = parseSize(raw);
            if (value > best) {
                best = value;
            }
        }
        if (best <= 0L) {
            for (String raw : regValues(base, "HardwareInformation.MemorySize")) {
                long value = parseBinarySize(raw);
                if (value > best) {
                    best = value;
                }
            }
        }
        return best > 0L ? bytes(best) : null;
    }

    private static long parseSize(String value) {
        if (value == null) {
            return 0L;
        }
        String text = value.trim();
        try {
            long parsed = Long.decode(text);
            return parsed > 0L ? parsed : 0L;
        } catch (Throwable ignored) {
        }
        try {
            long parsed = Long.parseLong(text);
            return parsed > 0L ? parsed : 0L;
        } catch (Throwable ignored) {
        }
        return parseBinarySize(text);
    }

    private static long parseBinarySize(String value) {
        if (value == null) {
            return 0L;
        }
        String hex = value.replaceAll("[^0-9a-fA-F]", "");
        if (hex.isEmpty() || hex.length() % 2 != 0) {
            return 0L;
        }
        try {
            // REG_BINARY is printed as bytes. Interpret the value as a
            // little-endian integer; fall back to the direct value if that is
            // clearly out of range.
            long little = 0L;
            int limit = Math.min(8, hex.length() / 2);
            for (int i = 0; i < limit; i++) {
                int b = Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
                little |= ((long) b) << (8 * i);
            }
            if (little > 0L) {
                return little;
            }
            return Long.parseLong(hex, 16);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "")
                .toLowerCase(Locale.ROOT)
                .contains("windows");
    }

    private static String regValue(String key, String value) {
        List<String> values = regValues(key, value);
        return values.isEmpty() ? null : values.get(0);
    }

    private static List<String> regValues(String key, String value) {
        List<String> result = new ArrayList<String>();
        if (!isWindows()) {
            return result;
        }
        Process process = null;
        try {
            String root = System.getenv("SystemRoot");
            String reg = (root == null ? "C:\\Windows" : root) + "\\System32\\reg.exe";
            ProcessBuilder builder = new ProcessBuilder(
                    reg, "query", key, "/s", "/v", value
            );
            builder.redirectErrorStream(true);
            process = builder.start();
            if (!process.waitFor(2500, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                return result;
            }
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)
            );
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (!trimmed.startsWith(value)) {
                    continue;
                }
                int type = trimmed.indexOf("REG_");
                if (type < 0) {
                    continue;
                }
                String afterType = trimmed.substring(type);
                int space = afterType.indexOf(' ');
                if (space < 0) {
                    continue;
                }
                String data = afterType.substring(space).trim();
                if (!data.isEmpty()) {
                    result.add(data);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
        }
        return result;
    }
}
