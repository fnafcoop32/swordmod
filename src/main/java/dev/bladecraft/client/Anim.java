package dev.bladecraft.client;

import dev.bladecraft.Styles;
import java.util.List;

/** Плавная интерполяция боевых поз и первого лица с мягкими дугами между ключевыми кадрами. */
public final class Anim {
    private static float ease(float x) {
        x = Math.clamp(x, 0f, 1f);
        return x * x * x * (x * (x * 6f - 15f) + 10f);
    }

    private static float catmull(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5f * ((2f * p1) + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2
                + (-p0 + 3f * p1 - 3f * p2 + p3) * t3);
    }

    private static float[] curve(List<Styles.Pose> keys, int index, float t, boolean left) {
        float[] out = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            float p0 = value(keys, index - 1, axis, t, left);
            float p1 = value(keys, index, axis, t, left);
            float p2 = value(keys, index + 1, axis, t, left);
            float p3 = value(keys, index + 2, axis, t, left);
            out[axis] = catmull(p0, p1, p2, p3, t);
        }
        return out;
    }

    private static float value(List<Styles.Pose> keys, int index, int axis, float ignored, boolean left) {
        int i = Math.clamp(index, 0, keys.size() - 1);
        return (left ? keys.get(i).l() : keys.get(i).r())[axis];
    }

    private static float scalar(List<Styles.Pose> keys, int index, boolean body, boolean second, float t) {
        int i = Math.clamp(index, 0, keys.size() - 1);
        Styles.Pose p = keys.get(i);
        return body ? p.body() : second ? p.w2() : p.w();
    }

    private static float[] frameCurve(List<Styles.Frame> keys, int index, float t) {
        float[] out = new float[6];
        for (int axis = 0; axis < out.length; axis++) {
            float p0 = frameValue(keys, index - 1, axis);
            float p1 = frameValue(keys, index, axis);
            float p2 = frameValue(keys, index + 1, axis);
            float p3 = frameValue(keys, index + 2, axis);
            out[axis] = catmull(p0, p1, p2, p3, t);
        }
        return out;
    }

    private static float frameValue(List<Styles.Frame> keys, int index, int axis) {
        return keys.get(Math.clamp(index, 0, keys.size() - 1)).v()[axis];
    }

    public static Styles.Pose pose(List<Styles.Pose> keys, float time) {
        if (keys.size() < 2) return keys.get(0);
        int i = 0;
        while (i < keys.size() - 2 && time > keys.get(i + 1).t()) i++;
        var a = keys.get(i);
        var b = keys.get(i + 1);
        float k = ease(Math.clamp((time - a.t()) / Math.max(0.001f, b.t() - a.t()), 0f, 1f));
        float[] r = curve(keys, i, k, false);
        float[] l = curve(keys, i, k, true);
        return new Styles.Pose(time, r, l,
                catmull(scalar(keys, i - 1, true, false, k), scalar(keys, i, true, false, k), scalar(keys, i + 1, true, false, k), scalar(keys, i + 2, true, false, k), k),
                catmull(scalar(keys, i - 1, false, false, k), scalar(keys, i, false, false, k), scalar(keys, i + 1, false, false, k), scalar(keys, i + 2, false, false, k), k),
                catmull(scalar(keys, i - 1, false, true, k), scalar(keys, i, false, true, k), scalar(keys, i + 1, false, true, k), scalar(keys, i + 2, false, true, k), k));
    }

    public static float[] frame(List<Styles.Frame> keys, float time) {
        if (keys.size() < 2) return keys.get(0).v().clone();
        int i = 0;
        while (i < keys.size() - 2 && time > keys.get(i + 1).t()) i++;
        var a = keys.get(i);
        var b = keys.get(i + 1);
        float k = ease(Math.clamp((time - a.t()) / Math.max(0.001f, b.t() - a.t()), 0f, 1f));
        return frameCurve(keys, i, k);
    }
}
