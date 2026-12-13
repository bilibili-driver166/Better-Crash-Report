package com.mod.driver166.util;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Translates the English labels emitted by Minecraft's System Details section.
 *
 * <p>Minecraft builds that section from hard-coded strings, so it cannot be
 * localised through the normal language files.  This class only replaces the
 * keys (the part before the colon); values such as CPU/GPU models, paths and
 * JVM flags are kept exactly as Minecraft wrote them.</p>
 */
public final class SystemDetailsLocalizer {
    private static final Map<String, String> LABELS = new HashMap<String, String>();
    private static final Map<String, String> GPU_FIELDS = new HashMap<String, String>();
    private static final Map<String, String> MEMORY_FIELDS = new HashMap<String, String>();

    private static final Pattern GPU = Pattern.compile(
            "^Graphics card #(\\d+) (name|vendor|VRAM \\(MiB\\)|deviceId|versionInfo):(.*)$");
    private static final Pattern MEMORY = Pattern.compile(
            "^Memory slot #(\\d+) (capacity \\(MiB\\)|clockSpeed \\(GHz\\)|type):(.*)$");
    private static final Pattern STORAGE = Pattern.compile(
            "^Space in storage for (.*) \\(MiB\\):(.*)$");
    private static final Pattern JVM_FLAGS = Pattern.compile(
            "^JVM Flags: (\\d+) total;(.*)$");

    private SystemDetailsLocalizer() {
    }

    public static String localize(String text, boolean chinese) {
        if (!chinese || text == null || text.isEmpty()) {
            return text;
        }
        String[] lines = text.split("\\r?\\n", -1);
        StringBuilder out = new StringBuilder(text.length() + 128);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(localizeLine(lines[i]));
        }
        return out.toString();
    }

    private static String localizeLine(String line) {
        int indentEnd = 0;
        while (indentEnd < line.length()
                && (line.charAt(indentEnd) == ' ' || line.charAt(indentEnd) == '\t')) {
            indentEnd++;
        }
        String indent = line.substring(0, indentEnd);
        String body = line.substring(indentEnd);

        if ("-- System Details --".equals(body.trim())) {
            return indent + LABELS.get("-- System Details --");
        }

        Matcher gpu = GPU.matcher(body);
        if (gpu.matches()) {
            return indent + "\u663e\u5361 #" + gpu.group(1) + " "
                    + GPU_FIELDS.get(gpu.group(2)) + ":" + gpu.group(3);
        }

        Matcher memory = MEMORY.matcher(body);
        if (memory.matches()) {
            return indent + "\u5185\u5b58\u63d2\u69fd #" + memory.group(1) + " "
                    + MEMORY_FIELDS.get(memory.group(2)) + ":" + memory.group(3);
        }

        Matcher storage = STORAGE.matcher(body);
        if (storage.matches()) {
            return indent + storage.group(1) + " \u6240\u5728\u5b58\u50a8\u7a7a\u95f4 (MiB)" + ":" + storage.group(2);
        }

        Matcher jvm = JVM_FLAGS.matcher(body);
        if (jvm.matches()) {
            return indent + "JVM \u53c2\u6570: \u5171 " + jvm.group(1) + " \u9879;" + jvm.group(2);
        }

        int colon = body.indexOf(':');
        if (colon > 0) {
            String label = body.substring(0, colon);
            String translated = LABELS.get(label);
            if (translated != null) {
                return indent + translated + body.substring(colon);
            }
        }
        return line;
    }

    static {
        LABELS.put("-- System Details --", "-- \u7cfb\u7edf\u8be6\u7ec6\u4fe1\u606f --");
        LABELS.put("Details", "\u8be6\u7ec6\u4fe1\u606f");
        LABELS.put("Minecraft Version", "Minecraft \u7248\u672c");
        LABELS.put("Minecraft Version ID", "Minecraft \u7248\u672c ID");
        LABELS.put("Operating System", "\u64cd\u4f5c\u7cfb\u7edf");
        LABELS.put("Java Version", "Java \u7248\u672c");
        LABELS.put("Java VM Version", "Java \u865a\u62df\u673a\u7248\u672c");
        LABELS.put("Memory", "\u5185\u5b58");
        LABELS.put("CPUs", "CPU \u6570\u91cf");
        LABELS.put("Processor Vendor", "\u5904\u7406\u5668\u5382\u5546");
        LABELS.put("Processor Name", "\u5904\u7406\u5668\u540d\u79f0");
        LABELS.put("Identifier", "\u6807\u8bc6\u7b26");
        LABELS.put("Microarchitecture", "\u5fae\u67b6\u6784");
        LABELS.put("Frequency (GHz)", "\u9891\u7387 (GHz)");
        LABELS.put("Number of physical packages", "\u7269\u7406\u5c01\u88c5\u6570\u91cf");
        LABELS.put("Number of physical CPUs", "\u7269\u7406 CPU \u6570\u91cf");
        LABELS.put("Number of logical CPUs", "\u903b\u8f91 CPU \u6570\u91cf");
        LABELS.put("Virtual memory max (MiB)", "\u865a\u62df\u5185\u5b58\u4e0a\u9650 (MiB)");
        LABELS.put("Virtual memory used (MiB)", "\u865a\u62df\u5185\u5b58\u5df2\u7528 (MiB)");
        LABELS.put("Swap memory total (MiB)", "\u4ea4\u6362\u5185\u5b58\u603b\u91cf (MiB)");
        LABELS.put("Swap memory used (MiB)", "\u4ea4\u6362\u5185\u5b58\u5df2\u7528 (MiB)");
        LABELS.put("JVM Flags", "JVM \u53c2\u6570");
        LABELS.put("Fabric Mods", "Fabric \u6a21\u7ec4");

        GPU_FIELDS.put("name", "\u540d\u79f0");
        GPU_FIELDS.put("vendor", "\u5382\u5546");
        GPU_FIELDS.put("VRAM (MiB)", "\u663e\u5b58 (MiB)");
        GPU_FIELDS.put("deviceId", "\u8bbe\u5907 ID");
        GPU_FIELDS.put("versionInfo", "\u9a71\u52a8\u7248\u672c");

        MEMORY_FIELDS.put("capacity (MiB)", "\u5bb9\u91cf (MiB)");
        MEMORY_FIELDS.put("clockSpeed (GHz)", "\u9891\u7387 (GHz)");
        MEMORY_FIELDS.put("type", "\u7c7b\u578b");
    }
}
