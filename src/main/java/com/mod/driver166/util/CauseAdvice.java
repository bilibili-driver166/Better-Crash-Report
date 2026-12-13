package com.mod.driver166.util;

/** Result of matching a crash cause against the built-in knowledge base. */
public final class CauseAdvice {
    public final String reason;
    public final String action;
    public final String link;

    public CauseAdvice(String reason, String action, String link) {
        this.reason = reason;
        this.action = action;
        this.link = link;
    }
}
