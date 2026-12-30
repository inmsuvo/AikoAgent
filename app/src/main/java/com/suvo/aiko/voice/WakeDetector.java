package com.suvo.aiko.voice;

public interface WakeDetector {
    boolean feed(short[] samples, int count);
    boolean finish();
    void reset();
    void close();
}
