package com.mod.driver166.mixin;

import com.google.common.collect.Lists;
import com.mod.driver166.util.BetterCrashReportsLang;
import com.mod.driver166.util.BetterCrashReportsConfig;
import com.mod.driver166.util.Suspect;
import com.mod.driver166.util.SystemDetailsLocalizer;
import com.mod.driver166.util.CauseAdvice;
import com.mod.driver166.util.BetterCrashReportsDiagnostics;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportType;
import net.minecraft.SystemReport;
import net.minecraft.network.chat.Component;
import org.apache.commons.lang3.ArrayUtils;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Mixin(CrashReport.class)
public abstract class CrashReportMixin {
    /**
     * Translates {@code key}, falling back to the hard-coded en_us / zh_cn
     * text when Minecraft's language manager is not ready (for example when a
     * mod crashes during onInitialize, where every key would otherwise be
     * printed as-is).
     */
    @Unique
    private static String tr(String key, Object... args) {
        try {
            String translated = Component.translatable(key, args).getString();
            if (translated != null && !translated.isEmpty() && !translated.equals(key)) {
                return translated;
            }
        } catch (Throwable ignored) {
            // Language manager is not available yet - use the hard-coded text below.
        }
        return BetterCrashReportsLang.get(key, args);
    }

    @Shadow
    public abstract String getTitle();

    @Shadow
    private final List<CrashReportCategory> details = Lists.newArrayList();

    @Shadow
    private StackTraceElement[] uncategorizedStackTrace = new StackTraceElement[0];

    @Shadow
    public abstract String getExceptionMessage();

    @Shadow
    private final SystemReport systemReport = new SystemReport();

    @Unique
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT);

    @Unique
    private static final String[] WITTY_COMMENT_KEYS = new String[]{
            "crash.better-crash-report.comment.0",
            "crash.better-crash-report.comment.1",
            "crash.better-crash-report.comment.2",
            "crash.better-crash-report.comment.3",
            "crash.better-crash-report.comment.4",
            "crash.better-crash-report.comment.5",
            "crash.better-crash-report.comment.6",
            "crash.better-crash-report.comment.7",
            "crash.better-crash-report.comment.8",
            "crash.better-crash-report.comment.9",
            "crash.better-crash-report.comment.10",
            "crash.better-crash-report.comment.11",
            "crash.better-crash-report.comment.12",
            "crash.better-crash-report.comment.13",
            "crash.better-crash-report.comment.14",
            "crash.better-crash-report.comment.15",
            "crash.better-crash-report.comment.16",
            "crash.better-crash-report.comment.17",
            "crash.better-crash-report.comment.18",
            "crash.better-crash-report.comment.19",
            "crash.better-crash-report.comment.20",
            "crash.better-crash-report.comment.21",
            "crash.better-crash-report.comment.22",
            "crash.better-crash-report.comment.23",
            "crash.better-crash-report.comment.24",
            "crash.better-crash-report.comment.25",
            "crash.better-crash-report.comment.26",
            "crash.better-crash-report.comment.27",
            "crash.better-crash-report.comment.28",
            "crash.better-crash-report.comment.29",
            "crash.better-crash-report.comment.30",
            "crash.better-crash-report.comment.31",
            "crash.better-crash-report.comment.32",
            "crash.better-crash-report.comment.33"
    };

    @Unique
    private static String generateWittyComment(BetterCrashReportsConfig config) {
        if (config == null || config.comments == null || config.comments.isOff()) {
            return "";
        }
        boolean chinese = BetterCrashReportsLang.isChinese();
        List<String> pool = new ArrayList<String>();
        if (config.comments.useOriginal()) {
            for (String key : WITTY_COMMENT_KEYS) {
                pool.add(tr(key));
            }
        }
        pool.addAll(config.comments.customForLanguage(chinese));
        if (pool.isEmpty()) {
            return "";
        }
        return pool.get(RANDOM.nextInt(pool.size()));
    }

    @Unique
    private static final Random RANDOM = new Random();

    @Unique
    private static final Map<String, String> CLASS_MOD_CACHE =
            new java.util.concurrent.ConcurrentHashMap<String, String>();

    @Unique
    private static volatile Set<String> MOD_ID_CACHE;

    @Unique
    private static Set<String> getModIdSet() {
        if (MOD_ID_CACHE == null) {
            Set<String> ids = new LinkedHashSet<String>();
            try {
                for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
                    ids.add(mod.getMetadata().getId());
                }
            } catch (Throwable ignored) {
            }
            MOD_ID_CACHE = ids;
        }
        return MOD_ID_CACHE;
    }

    @Unique
    public List<String> get_mod_list() {
        return new ArrayList<String>(getModIdSet());
    }

    @Unique
    public boolean mods_contains_modid(String modid) {
        return modid != null && getModIdSet().contains(modid);
    }

    @Unique
    private static String getModName(String modId) {
        try {
            Optional<ModContainer> optionalContainer = FabricLoader.getInstance().getModContainer(modId);
            if (optionalContainer.isPresent()) {
                return optionalContainer.get().getMetadata().getName();
            }
        } catch (Throwable ignored) {
        }
        return modId;
    }

    @Unique
    private static String normalizeModToken(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "").replace(".", "");
    }

    @Unique
    private static boolean isNonModClass(String className) {
        return className.startsWith("java.")
                || className.startsWith("javax.")
                || className.startsWith("jdk.")
                || className.startsWith("sun.")
                || className.startsWith("org.lwjgl")
                || className.startsWith("io.netty")
                || className.startsWith("com.google")
                || className.startsWith("org.apache")
                || className.startsWith("org.spongepowered")
                || className.startsWith("it.unimi");
    }

    @Unique
    private static int suspectPriority(String id) {
        if ("minecraft".equals(id) || "fabricloader".equals(id)
                || "fabric-api".equals(id) || "mixinextras".equals(id)
                || id.startsWith("fabric-")) {
            return 2;
        }
        return 1;
    }

    @Unique
    private static String findModForClass(String className) {
        if (className == null || className.isEmpty() || isNonModClass(className)) {
            return null;
        }
        if (className.startsWith("net.minecraft") || className.startsWith("com.mojang")) {
            return "minecraft";
        }
        String cached = CLASS_MOD_CACHE.get(className);
        if (cached != null) {
            return cached.isEmpty() ? null : cached;
        }
        String found = null;
        try {
            String resource = className.replace('.', '/') + ".class";
            for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
                try {
                    if (mod.findPath(resource).isPresent()) {
                        found = mod.getMetadata().getId();
                        break;
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        if (found == null) {
            String normalizedClass = normalizeModToken(className);
            for (String id : getModIdSet()) {
                String normalizedId = normalizeModToken(id);
                if (normalizedId.length() >= 3 && normalizedClass.contains(normalizedId)) {
                    found = id;
                    break;
                }
            }
        }
        CLASS_MOD_CACHE.put(className, found == null ? "" : found);
        return found;
    }

    @Unique
    private static String findModForMixinMethod(String methodName) {
        if (methodName == null || methodName.indexOf('$') < 0) {
            return null;
        }
        try {
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("^(?:handler|redirect|wrapOperation|modifyVariable|modifyArg|modifyArgs|modifyConstant|modifyReturnValue|modifyExpressionValue|localcapture|transform)\\$[^$]+\\$([A-Za-z0-9_.-]+)\\$")
                    .matcher(methodName);
            if (matcher.find()) {
                String candidate = matcher.group(1);
                if (getModIdSet().contains(candidate)) {
                    return candidate;
                }
            }
        } catch (Throwable ignored) {
        }
        for (String token : methodName.split("\\$")) {
            if (getModIdSet().contains(token)) {
                return token;
            }
        }
        return null;
    }

    @Unique
    private static String findExplicitMod(String cause) {
        try {
            java.util.regex.Matcher provided = java.util.regex.Pattern
                    .compile("provided by '?([a-z0-9_.-]+)'?")
                    .matcher(cause);
            if (provided.find() && !"java".equals(provided.group(1))
                    && getModIdSet().contains(provided.group(1))) {
                return provided.group(1);
            }
            for (String line : cause.split("\n")) {
                String lower = line.toLowerCase(Locale.ROOT);
                if (!lower.contains("mixin")
                        || (!lower.contains("apply") && !lower.contains("config"))) {
                    continue;
                }
                java.util.regex.Matcher matcher = java.util.regex.Pattern
                        .compile("(?:from mod|apply for mod|\\bmod) '?([a-z0-9_.-]+)'?")
                        .matcher(lower);
                if (matcher.find() && !"java".equals(matcher.group(1))
                        && getModIdSet().contains(matcher.group(1))) {
                    return matcher.group(1);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Unique
    private static List<Suspect> collectSuspects(String cause) {
        Map<String, Suspect> found = new LinkedHashMap<String, Suspect>();
        String explicit = findExplicitMod(cause);
        if (explicit != null) {
            found.put(explicit, new Suspect(
                    explicit, -1, null, true, suspectPriority(explicit), 1000
            ));
        }
        int frames = 0;
        for (String line : cause.split("\n")) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("at ")) {
                continue;
            }
            if (++frames > 60) {
                break;
            }
            int paren = trimmed.indexOf('(');
            if (paren <= 3) {
                continue;
            }
            String method = trimmed.substring(3, paren).trim();
            int dot = method.lastIndexOf('.');
            if (dot <= 0) {
                continue;
            }
            String className = method.substring(0, dot);
            String methodName = method.substring(dot + 1);
            String mixinMod = findModForMixinMethod(methodName);
            String modId = mixinMod != null ? mixinMod : findModForClass(className);
            if (modId != null) {
                int priority = suspectPriority(modId);
                int score = (mixinMod != null ? 300 : (priority == 1 ? 200 : 80))
                        - Math.min(frames, 60);
                String displayClass = mixinMod == null
                        ? className
                        : className + "." + methodName;
                Suspect previous = found.get(modId);
                if (previous == null || score > previous.score) {
                    found.put(modId, new Suspect(
                            modId, frames, displayClass, false, priority, score
                    ));
                }
                if (found.size() >= 16) {
                    break;
                }
            }
        }

        List<Suspect> ordered = new ArrayList<Suspect>(found.values());
        Collections.sort(ordered, new Comparator<Suspect>() {
            @Override
            public int compare(Suspect left, Suspect right) {
                if (left.explicit != right.explicit) {
                    return left.explicit ? -1 : 1;
                }
                if (left.score != right.score) {
                    return right.score - left.score;
                }
                if (left.priority != right.priority) {
                    return left.priority - right.priority;
                }
                return left.frame - right.frame;
            }
        });
        return ordered;
    }

    @Unique
    private static String firstLine(String cause) {
        int newline = cause.indexOf('\n');
        return newline >= 0 ? cause.substring(0, newline) : cause;
    }

    @Unique
    private static String findRootCauseLine(String cause) {
        String root = null;
        for (String line : cause.split("\n")) {
            if (line.startsWith("Caused by: ")) {
                root = line;
            }
        }
        return root != null ? root : firstLine(cause);
    }

    @Unique
    private static final String LINK_MEMORY = "https://help.minecraft.net/hc/en-us";
    @Unique
    private static final String LINK_JAVA = "https://adoptium.net/";
    @Unique
    private static final String LINK_FABRIC = "https://wiki.fabricmc.net/";
    @Unique
    private static final String LINK_MODRINTH = "https://modrinth.com/mods";
    @Unique
    private static final String LINK_MIXIN = "https://github.com/SpongePowered/Mixin/wiki";

    @Unique
    private static String extractMissingClass(String cause) {
        try {
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("(?:NoClassDefFoundError|ClassNotFoundException):\\s*([^\\s]+)")
                    .matcher(cause);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Unique
    private static CauseAdvice analyzeCause(String cause) {
        if (cause == null || cause.isEmpty()) {
            return null;
        }
        String lower = cause.toLowerCase(Locale.ROOT);
        String detail = shorten(firstLine(findRootCauseLine(cause)), 180);

        if (lower.contains("outofmemoryerror")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.out_of_memory.reason"),
                    tr("crash.better-crash-reports.cause.out_of_memory.action"),
                    LINK_MEMORY
            );
        }
        if (lower.contains("unsupportedclassversionerror")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.unsupported_java.reason", detail),
                    tr("crash.better-crash-reports.cause.unsupported_java.action"),
                    LINK_JAVA
            );
        }
        if (lower.contains("modresolutionexception")
                || lower.contains("incompatible mod set")
                || lower.contains("incompatible mods")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.mod_resolution.reason", detail),
                    tr("crash.better-crash-reports.cause.mod_resolution.action"),
                    LINK_FABRIC
            );
        }
        if (lower.contains("mixinapplyerror")
                || lower.contains("mixinexception")
                || lower.contains("invalidmixinexception")
                || lower.contains("mixin apply")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.mixin.reason", detail),
                    tr("crash.better-crash-reports.cause.mixin.action"),
                    LINK_MIXIN
            );
        }
        if (lower.contains("noclassdeffounderror") || lower.contains("classnotfoundexception")) {
            String missing = extractMissingClass(cause);
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.missing_class.reason",
                            missing == null ? detail : missing),
                    tr("crash.better-crash-reports.cause.missing_class.action"),
                    LINK_MODRINTH
            );
        }
        if (lower.contains("nosuchmethoderror")
                || lower.contains("nosuchfielderror")
                || lower.contains("abstractmethoderror")
                || lower.contains("incompatibleclasschangeerror")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.version_mismatch.reason", detail),
                    tr("crash.better-crash-reports.cause.version_mismatch.action"),
                    LINK_MODRINTH
            );
        }
        if (lower.contains("stackoverflowerror")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.stack_overflow.reason"),
                    tr("crash.better-crash-reports.cause.stack_overflow.action"),
                    LINK_FABRIC
            );
        }
        if (lower.contains("unsatisfiedlinkerror")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.native.reason", detail),
                    tr("crash.better-crash-reports.cause.native.action"),
                    LINK_MEMORY
            );
        }
        if (lower.contains("opengl") || lower.contains("glfw")
                || lower.contains("glstate") || lower.contains("pixel format")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.opengl.reason", detail),
                    tr("crash.better-crash-reports.cause.opengl.action"),
                    LINK_MEMORY
            );
        }
        if (lower.contains("exceptionininitializererror")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.init_error.reason", detail),
                    tr("crash.better-crash-reports.cause.init_error.action"),
                    LINK_FABRIC
            );
        }
        if (lower.contains("accessdeniedexception")
                || lower.contains("access denied")
                || lower.contains("securityexception")
                || lower.contains("filesystemexception")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.access_denied.reason", detail),
                    tr("crash.better-crash-reports.cause.access_denied.action"),
                    LINK_MEMORY
            );
        }
        if (lower.contains("verifyerror")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.verify_error.reason", detail),
                    tr("crash.better-crash-reports.cause.verify_error.action"),
                    LINK_MODRINTH
            );
        }
        if (lower.contains("concurrentmodificationexception")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.concurrent_modification.reason"),
                    tr("crash.better-crash-reports.cause.concurrent_modification.action"),
                    LINK_MODRINTH
            );
        }
        if (lower.contains("watchdog")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.watchdog.reason"),
                    tr("crash.better-crash-reports.cause.watchdog.action"),
                    LINK_FABRIC
            );
        }
        if (lower.contains("region file") || lower.contains("chunk file")
                || lower.contains("corrupted chunk") || lower.contains("corrupt chunk")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.world_corruption.reason", detail),
                    tr("crash.better-crash-reports.cause.world_corruption.action"),
                    LINK_MEMORY
            );
        }
        if (lower.contains("zipexception") || lower.contains("invalid mod jar")
                || lower.contains("zip file")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.corrupt_jar.reason", detail),
                    tr("crash.better-crash-reports.cause.corrupt_jar.action"),
                    LINK_MODRINTH
            );
        }
        if (lower.contains("exception ticking entity")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.entity_tick.reason", detail),
                    tr("crash.better-crash-reports.cause.entity_tick.action"),
                    LINK_MEMORY
            );
        }
        if (lower.contains("exception ticking block")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.block_tick.reason", detail),
                    tr("crash.better-crash-reports.cause.block_tick.action"),
                    LINK_MEMORY
            );
        }
        if (lower.contains("decoderexception") || lower.contains("internal exception")
                || lower.contains("packet")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.network.reason", detail),
                    tr("crash.better-crash-reports.cause.network.action"),
                    LINK_FABRIC
            );
        }
        if (lower.contains("classcastexception")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.class_cast.reason", detail),
                    tr("crash.better-crash-reports.cause.class_cast.action"),
                    LINK_MODRINTH
            );
        }
        if (lower.contains("missing registry") || lower.contains("unknown registry")
                || lower.contains("registry entry")) {
            return new CauseAdvice(
                    tr("crash.better-crash-reports.cause.registry.reason", detail),
                    tr("crash.better-crash-reports.cause.registry.action"),
                    LINK_MEMORY
            );
        }
        return null;
    }

    @Unique
    private static boolean isInitCrash(String cause) {
        return cause.contains("onInitialize")
                || cause.contains("ModInitializer")
                || cause.contains("Initializing mod");
    }

    @Unique
    private static String sectionDetail(String text, String key) {
        String prefix = "\n\t" + key + ":";
        int start = text.indexOf(prefix);
        if (start < 0) {
            return null;
        }
        start += prefix.length();
        while (start < text.length() && text.charAt(start) == ' ') {
            start++;
        }
        int end = text.indexOf('\n', start);
        if (end < 0) {
            end = text.length();
        }
        String value = text.substring(start, end).trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > 200) {
            value = value.substring(0, 200) + "...";
        }
        return value;
    }

    @Unique
    private static String sectionTitle(String text) {
        int newline = text.indexOf('\n');
        String first = newline >= 0 ? text.substring(0, newline) : text;
        if (first.startsWith("--")) {
            first = first.substring(2);
        }
        if (first.endsWith(" --")) {
            first = first.substring(0, first.length() - 3);
        }
        return first.trim();
    }

    @Unique
    private List<String> collectCrashContext() {
        List<String> lines = new ArrayList<String>();
        boolean blockAdded = false;
        boolean entityAdded = false;
        boolean dimensionAdded = false;
        try {
            for (CrashReportCategory section : this.details) {
                StringBuilder sectionText = new StringBuilder();
                section.getDetails(sectionText);
                String text = sectionText.toString();
                int stack = text.indexOf("\nStacktrace:");
                if (stack >= 0) {
                    text = text.substring(0, stack);
                }

                if (!blockAdded) {
                    String blockType = sectionDetail(text, "Block type");
                    if (blockType != null) {
                        String location = sectionDetail(text, "Block location");
                        if (location != null) {
                            blockType = blockType + " @ " + location;
                        }
                        lines.add(tr("crash.better-crash-reports.context.block", blockType));
                        blockAdded = true;
                    }
                }
                if (!entityAdded) {
                    String entityType = sectionDetail(text, "Entity type");
                    if (entityType != null) {
                        String name = sectionDetail(text, "Entity name");
                        if (name != null) {
                            entityType = entityType + " (" + name + ")";
                        }
                        lines.add(tr("crash.better-crash-reports.context.entity", entityType));
                        entityAdded = true;
                    }
                }
                if (!dimensionAdded) {
                    String dimension = sectionDetail(text, "Dimension");
                    if (dimension != null) {
                        lines.add(tr("crash.better-crash-reports.context.dimension", dimension));
                        dimensionAdded = true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return lines;
    }

    @Unique
    private static String shorten(String text, int max) {
        if (text == null) {
            return "";
        }
        String value = text.replace('\n', ' ')
                .replace('\r', ' ')
                .replaceAll("<[^>]+>", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (value.length() > max) {
            value = value.substring(0, max) + "...";
        }
        return value;
    }

    @Unique
    private static String getHomepage(ModMetadata metadata) {
        try {
            Optional<String> homepage = metadata.getContact().get("homepage");
            if (homepage.isPresent() && !homepage.get().trim().isEmpty()) {
                return homepage.get().trim();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Unique
    private void genAdvA(StringBuilder stringBuilder, Suspect suspect) {
        String[] advises = new String[]{
                "crash.better-crash-reports.adv_a.1",
                "crash.better-crash-reports.adv_a.2",
                "crash.better-crash-reports.adv_a.3",
                "crash.better-crash-reports.adv_a.4",
                "crash.better-crash-reports.adv_a.5"
        };
        String modId = suspect.id;
        ModMetadata metadata = getModMetadata(modId);
        String modName = getModName(modId);
        stringBuilder.append(tr(advises[RANDOM.nextInt(advises.length)], modName));
        ensureBlankLine(stringBuilder);
        stringBuilder.append(tr(
                "crash.better-crash-reports.advice.confidence",
                tr("crash.better-crash-reports.confidence." + suspect.confidenceKey())
        )).append("\n");
        String evidence = suspect.explicit
                ? tr("crash.better-crash-reports.evidence.explicit")
                : tr("crash.better-crash-reports.evidence.frame",
                        String.valueOf(suspect.frame),
                        shorten(suspect.className == null ? "?" : suspect.className, 120));
        stringBuilder.append(tr(
                "crash.better-crash-reports.advice.evidence",
                evidence
        )).append("\n");
        if (metadata != null) {
            ensureBlankLine(stringBuilder);
            stringBuilder.append("--- ").append(tr("crash.better-crash-reports.mod_info")).append(" ---\n");
            stringBuilder.append(tr("crash.better-crash-reports.mod_info.name")).append(modName).append("\n");
            stringBuilder.append(tr("crash.better-crash-reports.mod_info.mod_id")).append(metadata.getId()).append("\n");
            stringBuilder.append(tr("crash.better-crash-reports.mod_info.version")).append(metadata.getVersion()).append("\n");
            stringBuilder.append(tr("crash.better-crash-reports.mod_info.author")).append(getAuthorInString(metadata)).append("\n");
            String description = shorten(metadata.getDescription(), 300);
            if (!description.isEmpty()) {
                stringBuilder.append(tr("crash.better-crash-reports.mod_info.description")).append(description).append("\n");
            }
            String homepage = getHomepage(metadata);
            if (homepage != null) {
                stringBuilder.append(tr("crash.better-crash-reports.mod_info.homepage")).append(homepage).append("\n");
            }
        }
    }

    @Unique
    private static @Nullable ModMetadata getModMetadata(String modId) {
        try {
            Optional<ModContainer> optionalContainer = FabricLoader.getInstance().getModContainer(modId);
            return optionalContainer.map(ModContainer::getMetadata).orElse(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Unique
    private static String getAuthorInString(ModMetadata metadata) {
        List<String> authors = new ArrayList<String>();
        try {
            for (Person person : metadata.getAuthors()) {
                authors.add(person.getName());
            }
        } catch (Throwable ignored) {
        }
        if (authors.isEmpty()) {
            return "?";
        }
        return String.join(", ", authors);
    }

    @Unique
    private void generate_advise(StringBuilder stringBuilder) {
        try {
            String cause = getExceptionMessage();
            if (cause == null) {
                cause = "";
            }

            stringBuilder.append("\n").append(tr("crash.better-crash-reports.adv")).append("\n");
            ensureBlankLine(stringBuilder);

            if (cause.contains("Manually triggered debug crash")) {
                stringBuilder.append(tr("crash.better-crash-reports.adv_b"));
                return;
            }

            CauseAdvice causeMatch = analyzeCause(cause);
            if (causeMatch != null) {
                stringBuilder.append(tr("crash.better-crash-reports.cause.reason_label"))
                        .append(": ").append(causeMatch.reason).append("\n");
                ensureBlankLine(stringBuilder);
                stringBuilder.append(tr("crash.better-crash-reports.cause.action_label"))
                        .append(":\n").append(causeMatch.action).append("\n");
                ensureBlankLine(stringBuilder);
                stringBuilder.append(tr("crash.better-crash-reports.cause.link_label"))
                        .append(": ").append(causeMatch.link).append("\n");
            }

            boolean initCrash = isInitCrash(cause);
            if (initCrash) {
                ensureBlankLine(stringBuilder);
                stringBuilder.append(tr("crash.better-crash-reports.init")).append("\n");
            }

            List<Suspect> suspects = collectSuspects(cause);
            if (!suspects.isEmpty()) {
                ensureBlankLine(stringBuilder);
                Suspect primary = suspects.get(0);
                genAdvA(stringBuilder, primary);
                if (suspects.size() > 1) {
                    StringBuilder names = new StringBuilder();
                    int count = 0;
                    for (Suspect suspect : suspects) {
                        if (suspect.id.equals(primary.id)) {
                            continue;
                        }
                        if (count >= 4) {
                            break;
                        }
                        if (names.length() > 0) {
                            names.append(", ");
                        }
                        names.append(getModName(suspect.id)).append(" (")
                                .append(suspect.id).append(")");
                        count++;
                    }
                    if (names.length() > 0) {
                        ensureBlankLine(stringBuilder);
                        stringBuilder.append(tr(
                                "crash.better-crash-reports.also_suspects", names.toString())).append("\n");
                    }
                }
            } else if (causeMatch == null && !initCrash) {
                stringBuilder.append(tr("crash.better-crash-reports.unknown")).append("\n");
            }

            for (String context : collectCrashContext()) {
                ensureBlankLine(stringBuilder);
                stringBuilder.append(context).append("\n");
            }
        } catch (Throwable ignored) {
            stringBuilder.append(tr("crash.better-crash-reports.unknown"));
        }
    }

    @Inject(
            at = @At("HEAD"),
            method = "getFriendlyReport(Lnet/minecraft/ReportType;Ljava/util/List;)Ljava/lang/String;",
            cancellable = true
    )
    public void getFriendlyReport(ReportType reportType, List<String> extraComments, CallbackInfoReturnable<String> cir) {
        BetterCrashReportsConfig config = BetterCrashReportsConfig.load();
        StringBuilder sb = new StringBuilder();
        appendCustomText(sb, config.customText.header, true);
        sb.append("---- ").append(tr("crash.better-crash-reports.title")).append(" ---\n");
        String comment = generateWittyComment(config);
        if (!comment.isEmpty()) {
            sb.append("// ").append(comment).append("\n");
        }
        sb.append("\n");
        sb.append(tr("crash.better-crash-reports.time"));
        sb.append(DATE_TIME_FORMATTER.format(ZonedDateTime.now()));
        sb.append("\n");
        sb.append(tr("crash.better-crash-reports.description"));
        sb.append(getTitle());
        sb.append("\n\n");
        sb.append(tr("crash.better-crash-reports.thread"))
                .append(Thread.currentThread().getName()).append("\n");
        sb.append(tr("crash.better-crash-reports.stacktrace"));
        sb.append("\n");
        sb.append(getModifiedExceptionMessage());
        sb.append("\n\n");
        sb.append(tr("crash.better-crash-reports.mod_used")).append("\n");
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            sb.append("\t- ").append(mod).append("\n");
        }
        generate_advise(sb);
        appendHardware(sb);
        appendMemoryAnalysis(sb, config);
        appendOtherInfo(sb);
        StringBuilder systemDetails = new StringBuilder();
        this.systemReport.appendToCrashReportString(systemDetails);
        sb.append(SystemDetailsLocalizer.localize(systemDetails.toString(),
                BetterCrashReportsLang.isChinese()));
        appendCustomText(sb, config.customText.footer, false);
        cir.setReturnValue(sb.toString());
    }

    @Unique
    private void appendOtherInfo(StringBuilder sb) {
        ensureBlankLine(sb);
        sb.append(tr("crash.better-crash-reports.other_infos")).append("\n");
        for (int i = 0; i < 87; i++) {
            sb.append('-');
        }
        sb.append("\n\n");
        if ((this.uncategorizedStackTrace == null || this.uncategorizedStackTrace.length == 0)
                && !this.details.isEmpty()) {
            this.uncategorizedStackTrace = ArrayUtils.subarray(
                    this.details.get(0).getStacktrace(), 0, 1);
        }
        for (CrashReportCategory section : this.details) {
            StringBuilder sectionText = new StringBuilder();
            section.getDetails(sectionText);
            sb.append(sectionText);
            sb.append("\n\n");
        }
    }

    @Unique
    private static void appendCustomText(StringBuilder sb, String text, boolean header) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        if (!header) {
            if (sb.length() > 0 && !sb.toString().endsWith("\n")) {
                sb.append("\n");
            }
            if (sb.length() > 0 && !sb.toString().endsWith("\n\n")) {
                sb.append("\n");
            }
        }
        sb.append(text);
        if (!text.endsWith("\n")) {
            sb.append("\n");
        }
        if (header) {
            sb.append("\n");
        }
    }

    @Unique
    private static void ensureBlankLine(StringBuilder sb) {
        if (sb.length() == 0) {
            return;
        }
        if (sb.charAt(sb.length() - 1) != '\n') {
            sb.append('\n');
        }
        if (sb.length() < 2 || sb.charAt(sb.length() - 2) != '\n') {
            sb.append('\n');
        }
    }

    @Unique
    private static void appendHardware(StringBuilder sb) {
        BetterCrashReportsDiagnostics.HardwareInfo info =
                BetterCrashReportsDiagnostics.hardware();
        String unavailable = tr("crash.better-crash-reports.unavailable");
        ensureBlankLine(sb);
        sb.append(tr("crash.better-crash-reports.hardware")).append("\n");
        sb.append(tr("crash.better-crash-reports.hardware.cpu",
                info.cpu == null ? unavailable : info.cpu)).append("\n");
        sb.append(tr("crash.better-crash-reports.hardware.gpu",
                info.gpu == null ? unavailable : info.gpu)).append("\n");
        sb.append(tr("crash.better-crash-reports.hardware.vram",
                info.vram == null ? unavailable : info.vram)).append("\n");
        sb.append(tr("crash.better-crash-reports.hardware.memory",
                info.memory == null ? unavailable : info.memory)).append("\n");
        String javaVersion = System.getProperty("java.version", "?");
        String javaVendor = System.getProperty("java.vendor", "?");
        sb.append(tr("crash.better-crash-reports.hardware.java", javaVersion, javaVendor))
                .append("\n");
    }

    @Unique
    private static void appendMemoryAnalysis(StringBuilder sb, BetterCrashReportsConfig config) {
        if (config.memoryAnalysis == null || !config.memoryAnalysis.enabled) {
            return;
        }
        long maxBytes = Runtime.getRuntime().maxMemory();
        long maxMb = maxBytes / 1048576L;
        int minimumMb = config.memoryAnalysis.minimumMb;
        int recommendedMb = config.memoryAnalysis.recommendedMb;
        BetterCrashReportsDiagnostics.HardwareInfo hardware =
                BetterCrashReportsDiagnostics.hardware();
        ensureBlankLine(sb);
        sb.append(tr("crash.better-crash-reports.memory_analysis")).append("\n");
        sb.append(tr("crash.better-crash-reports.memory_analysis.allocated",
                BetterCrashReportsDiagnostics.formatBytes(maxBytes))).append("\n");
        sb.append(tr("crash.better-crash-reports.memory_analysis.minimum",
                BetterCrashReportsDiagnostics.formatBytes(minimumMb * 1048576L))).append("\n");
        sb.append(tr("crash.better-crash-reports.memory_analysis.recommended",
                BetterCrashReportsDiagnostics.formatBytes(recommendedMb * 1048576L))).append("\n");
        String result;
        if (maxMb < minimumMb) {
            result = tr("crash.better-crash-reports.memory_analysis.low");
        } else if (maxMb < recommendedMb) {
            result = tr("crash.better-crash-reports.memory_analysis.below_recommended");
        } else if (hardware.memoryBytes > 0 && maxBytes > hardware.memoryBytes) {
            result = tr("crash.better-crash-reports.memory_analysis.over_allocated");
        } else if (hardware.memoryBytes > 0
                && hardware.memoryBytes < recommendedMb * 1048576L) {
            result = tr("crash.better-crash-reports.memory_analysis.system_low");
        } else {
            result = tr("crash.better-crash-reports.memory_analysis.ok");
        }
        sb.append(tr("crash.better-crash-reports.memory_analysis.result", result)).append("\n");
    }

    @Unique
    private String joinListWithSeparator(List<String> list, @Nullable String separator) {
        StringBuilder stringBuilder = new StringBuilder();
        for (String element : list) {
            stringBuilder.append(element);
            if (!element.equals(list.get(list.size() - 1))) {
                stringBuilder.append(separator);
            }
        }
        return stringBuilder.toString();
    }

    @Unique
    private String getModifiedExceptionMessage() {
        String cause = getExceptionMessage();
        if (cause == null) {
            return "";
        }
        try {
            int newline = cause.indexOf(10);
            String first = newline >= 0 ? cause.substring(0, newline) : cause;
            String rest = newline >= 0 ? cause.substring(newline) : "";
            int separator = first.indexOf(": ");
            String exceptionName = separator >= 0 ? first.substring(0, separator) : first;
            String message = separator >= 0 ? first.substring(separator) : "";
            String translated = tr(exceptionName);
            String modified = translated.equals(exceptionName)
                    ? exceptionName
                    : exceptionName + "(" + translated + ")";
            return modified + message + rest;
        } catch (Throwable ignored) {
            return cause;
        }
    }
}
