package com.suvo.aiko.xposed.api.dynamic;

/**
 * Entry point of a dynamically compiled hook bundle.
 * A compiled bundle contains exactly one public class implementing this
 * interface; that class is the bundle entry class.
 */
public interface DynamicHook {
    void onLoad(DynamicHookApi api);
}
