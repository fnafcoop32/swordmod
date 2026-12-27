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
    public record Style(int[] color, Pose guard, List<Move> combo, Move heavy) {
        /** index == -1 означает тяжёлый удар. */
        public Move move(int index) { return index < 0 ? heavy : combo.get(index % combo.size()); }
    }
    public record Move(int duration, int hit, int cancel, float damage, float reach, float arc,
                       float lunge, float knockback, Trail trail, List<Pose> third, List<Frame> first, boolean heavy) {}
    public record Trail(String type, float roll, float from, float to, float r0, float r1, float x, float y, float len) {}
    /** Поза игрока: углы рук и поворот корпуса в градусах. */
    public record Pose(float t, float[] r, float[] l, float body, float w) {}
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
