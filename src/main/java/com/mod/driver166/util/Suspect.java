package com.mod.driver166.util;

/** A mod that appears in the crash stack, with attribution evidence. */
public final class Suspect {
    public final String id;
    public final int frame;
    public final String className;
    public final boolean explicit;
    public final int priority;
    public final int score;

    public Suspect(String id, int frame, String className,
                   boolean explicit, int priority, int score) {
        this.id = id;
        this.frame = frame;
        this.className = className;
        this.explicit = explicit;
        this.priority = priority;
        this.score = score;
    }

    public String confidenceKey() {
        if (explicit) {
            return "high";
        }
        if (priority != 1) {
            return "low";
        }
        if (frame <= 10) {
            return "high";
        }
        if (frame <= 25) {
            return "medium";
        }
        return "low";
    }
}
