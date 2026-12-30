package com.suvo.aiko.nativebridge;

import com.suvo.aiko.core.audio.Pcm;

public final class NativeAudio {

    private NativeAudio() {}

    public static float rms16(short[] samples, int count) {
        if (samples == null || count <= 0) return 0f;
        int n = Math.min(count, samples.length);
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            double v = samples[i];
            sum += v * v;
        }
        return (float) Math.sqrt(sum / n);
    }

    public static float rms16Bytes(byte[] buf, int byteCount) {
        if (buf == null || byteCount < 2) return 0f;
        int samples = Math.min(byteCount, buf.length) / 2;
        if (samples <= 0) return 0f;
        double sum = 0.0;
        for (int i = 0; i < samples; i++) {
            int lo = buf[i * 2] & 0xFF;
            int hi = buf[i * 2 + 1];
            short s = (short) ((hi << 8) | lo);
            double v = s;
            sum += v * v;
        }
        return (float) Math.sqrt(sum / samples);
    }

    public static Pcm resample(Pcm pcm, int targetRate) {
        if (pcm == null) return null;
        return pcm.resample(targetRate);
    }
}
