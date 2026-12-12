package com.abdel.prism.feature;

/** Сервер шлёт время мира раз в 20 тиков: по интервалу считаем TPS. */
public final class TpsMeter {
    private static final float[] SAMPLES = new float[8];
    private static int count, index;
    private static long last;
    private static Object world;

    public static void onTimePacket(Object currentWorld) {
        long now = System.nanoTime();
        if (currentWorld != world) { world = currentWorld; count = 0; index = 0; last = 0; }
        if (last != 0) {
            float seconds = (now - last) / 1.0e9f;
            if (seconds > 0.2f) {
                SAMPLES[index] = Math.min(20f, 20f / seconds);
                index = (index + 1) % SAMPLES.length;
                count = Math.min(SAMPLES.length, count + 1);
            }
        }
        last = now;
    }

    public static float tps() {
        if (count == 0) return 20f;
        float sum = 0;
        for (int i = 0; i < count; i++) sum += SAMPLES[i];
        return sum / count;
    }
}
