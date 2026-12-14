package com.suvo.aiko.xposed.api.dynamic;

/**
 * Callback for a hooked method or constructor. Override only the phases
 * you need; the defaults do nothing.
 */
public interface HookCallback {
    default void before(HookContext ctx) {
    }

    default void after(HookContext ctx) {
    }
}
