package dev.bladecraft;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Все тайминги и позы лежат в resources/bladecraft/moves.json (генерируется tools/gen_assets.py). */
public final class Styles {
    public record GripSet(Pose guard, Pose block, float[] blockFirst, List<Move> combo, Move heavy, Move parry) {
        public Move move(int index) { return index == -2 ? parry : index < 0 ? heavy : combo.get(index % combo.size()); }
    }
    public record Style(int[] color, Pose guard, Pose block, float[] blockFirst, List<Move> combo, Move heavy, Move parry, Carry carry,
                        GripSet oneHanded, GripSet twoHanded) {
        public Move move(int index) { return index == -2 ? parry : index < 0 ? heavy : combo.get(index % combo.size()); }
        public GripSet grip(boolean twoHanded) {
            GripSet selected = twoHanded ? this.twoHanded : this.oneHanded;
            return selected != null ? selected : new GripSet(guard, block, blockFirst, combo, heavy, parry);
        }
    }
    /** Где меч лежит, когда его не держат в бою: hand / hip (ножны) / back (спина). t в пикселях тела, r — повороты по порядку. */
    public record Carry(String mode, float[] t, List<Rot> r, float s) {}
    public record Rot(String a, float d) {}
    public record Move(int duration, int hit, int cancel, float damage, float reach, float arc,
                       float lunge, float knockback, Trail trail, List<Pose> third, List<Frame> first,
                       boolean heavy, boolean off, float side, boolean dual) {}
    public record Trail(String type, float roll, float from, float to, float r0, float r1, float x, float y, float len) {}
    /** Поза: углы рук (r — ведущая, l — вторая), поворот корпуса, кисть ведущей (w) и второй (w2). */
    public record Pose(float t, float[] r, float[] l, float body, float w, float w2) {}
    /** Кадр от первого лица: x, y, z, rx, ry, rz. */
    public record Frame(float t, float[] v) {}

    private static Map<String, Style> styles;

    public static void load() {
        try (Reader in = new InputStreamReader(Styles.class.getResourceAsStream("/bladecraft/moves.json"), StandardCharsets.UTF_8)) {
            styles = new Gson().fromJson(in, new TypeToken<Map<String, Style>>() {}.getType());
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось прочитать moves.json", e);
        }
    }
    public static Style get(String id) { return styles.get(id); }
}
