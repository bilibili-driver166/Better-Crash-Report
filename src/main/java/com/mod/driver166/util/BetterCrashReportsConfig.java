package com.mod.driver166.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Small configuration file for Better Crash Reports.
 *
 * <p>The report layout is fixed.  The options are optional header/footer text,
 * memory analysis thresholds, and the comment list.</p>
 */
public final class BetterCrashReportsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "better-crash-reports.json";

    public int version = 3;
    public CustomText customText = new CustomText();
    public MemoryAnalysis memoryAnalysis = new MemoryAnalysis();
    public Comments comments = new Comments();

    public static BetterCrashReportsConfig load() {
        Path path = configPath();
        if (!Files.isRegularFile(path)) {
            return new BetterCrashReportsConfig();
        }
        try {
            String json = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            if (!json.isEmpty() && json.charAt(0) == (char) 0xFEFF) {
                json = json.substring(1);
            }
            BetterCrashReportsConfig config =
                    GSON.fromJson(json, BetterCrashReportsConfig.class);
            if (config == null) {
                config = new BetterCrashReportsConfig();
            }
            config.sanitize();
            return config;
        } catch (Throwable error) {
            System.err.println("[better-crash-reports] Could not read " + path
                    + "; using defaults");
            error.printStackTrace();
            return new BetterCrashReportsConfig();
        }
    }

    public static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static void ensureDefaultFile() {
        Path path = configPath();
        if (Files.isRegularFile(path)) {
            return;
        }
        try {
            Files.createDirectories(path.getParent());
            byte[] json = (GSON.toJson(new BetterCrashReportsConfig()) + "\n")
                    .getBytes(StandardCharsets.UTF_8);
            Files.write(path, json);
        } catch (Throwable error) {
            System.err.println("[better-crash-reports] Could not create " + path);
            error.printStackTrace();
        }
    }

    public void sanitize() {
        if (customText == null) {
            customText = new CustomText();
        }
        if (memoryAnalysis == null) {
            memoryAnalysis = new MemoryAnalysis();
        }
        if (comments == null) {
            comments = new Comments();
        }
        customText.sanitize();
        memoryAnalysis.sanitize();
        comments.sanitize();
    }

    public static class CustomText {
        public String header = "";
        public String footer = "";

        public void sanitize() {
            if (header == null) {
                header = "";
            }
            if (footer == null) {
                footer = "";
            }
        }
    }

    public static class MemoryAnalysis {
        public boolean enabled = false;
        public int minimumMb = 2048;
        public int recommendedMb = 4096;

        public void sanitize() {
            if (minimumMb <= 0) {
                minimumMb = 2048;
            }
            if (recommendedMb <= 0) {
                recommendedMb = 4096;
            }
            if (recommendedMb < minimumMb) {
                recommendedMb = minimumMb;
            }
        }
    }

    public static class Comments {
        public String type = "original";
        public List<Comment> values = new ArrayList<Comment>();

        public void sanitize() {
            if (type == null) {
                type = "original";
            }
            type = type.trim().toLowerCase(Locale.ROOT);
            if (!"original".equals(type) && !"addition".equals(type)
                    && !"overwrite".equals(type) && !"off".equals(type)) {
                type = "original";
            }
            if (values == null) {
                values = new ArrayList<Comment>();
            }
            for (int i = values.size() - 1; i >= 0; i--) {
                Comment comment = values.get(i);
                if (comment == null) {
                    values.remove(i);
                    continue;
                }
                comment.sanitize();
                if (comment.zh_cn.isEmpty() && comment.en_us.isEmpty()) {
                    values.remove(i);
                }
            }
        }

        public boolean isOff() {
            return "off".equals(type);
        }

        public boolean useOriginal() {
            return !"overwrite".equals(type) && !"off".equals(type);
        }

        /**
         * Comments that have a value in the requested language.  A comment that
         * lacks zh_cn or en_us is simply not loaded for that language.
         */
        public List<String> customForLanguage(boolean chinese) {
            List<String> result = new ArrayList<String>();
            if ("original".equals(type) || "off".equals(type)) {
                return result;
            }
            for (Comment comment : values) {
                String value = chinese ? comment.zh_cn : comment.en_us;
                if (value != null && !value.isEmpty()) {
                    result.add(value);
                }
            }
            return result;
        }
    }

    public static class Comment {
        public String zh_cn = "";
        public String en_us = "";

        public void sanitize() {
            zh_cn = normalize(zh_cn);
            en_us = normalize(en_us);
        }

        private static String normalize(String value) {
            if (value == null) {
                return "";
            }
            return value.replace("\r\n", " ")
                    .replace('\n', ' ')
                    .replace('\r', ' ')
                    .trim();
        }
    }
}
