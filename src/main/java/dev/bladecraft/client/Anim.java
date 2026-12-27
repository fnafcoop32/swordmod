package dev.bladecraft.client;

import dev.bladecraft.Styles;
import java.util.List;

public final class Anim {
    private static float ease(float x) { return x * x * (3 - 2 * x); }
    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }
    private static float[] lerp(float[] a, float[] b, float k) {
        float[] out = new float[a.length];
        for (int i = 0; i < a.length; i++) out[i] = lerp(a[i], b[i], k);
        return out;
    }
    public static Styles.Pose pose(List<Styles.Pose> keys, float t) {
        int i = 0;
        while (i < keys.size() - 2 && t > keys.get(i + 1).t()) i++;
        var a = keys.get(i); var b = keys.get(i + 1);
        float k = ease(Math.clamp((t - a.t()) / Math.max(0.001f, b.t() - a.t()), 0f, 1f));
        return new Styles.Pose(t, lerp(a.r(), b.r(), k), lerp(a.l(), b.l(), k), lerp(a.body(), b.body(), k), lerp(a.w(), b.w(), k));
    }
    public static float[] frame(List<Styles.Frame> keys, float t) {
        int i = 0;
        while (i < keys.size() - 2 && t > keys.get(i + 1).t()) i++;
        var a = keys.get(i); var b = keys.get(i + 1);
        return lerp(a.v(), b.v(), ease(Math.clamp((t - a.t()) / Math.max(0.001f, b.t() - a.t()), 0f, 1f)));
    }
}
