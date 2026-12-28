package dev.bladecraft;

/** Выносливость считается лениво по игровому времени, поэтому клиент и сервер сходятся без постоянной синхронизации. */
public final class Stamina {
    public static final float MAX = 100f, DODGE_COST = 30f, PARRY_COST = 12f, REGEN = 1.6f;
    public static final int DELAY = 18;

    /** Base stamina costs for a deliberate Souls-like attack cadence. */
    public static float attackCost(StyleSwordItem item, boolean twoHanded, boolean heavy) {
        float cost = switch (item.styleId()) {
            case "katana" -> heavy ? 21f : 9f;
            case "shortsword" -> heavy ? 17f : 7f;
            case "longsword" -> heavy ? 27f : 13f;
            case "zangetsu" -> heavy ? 31f : 15f;
            case "rapier" -> heavy ? 18f : 7f;
            default -> heavy ? 20f : 9f;
        };
        if (twoHanded && item.styleId().equals("rapier")) cost += 2f;
        if (twoHanded && item.styleId().equals("shortsword")) cost += 2f;
        if (!twoHanded && (item.styleId().equals("longsword") || item.styleId().equals("zangetsu"))) cost += 3f;
        return cost;
    }

    public static final class State {
        public float base = MAX;
        public long regenAt = 0;
        public float value(long now) { return Math.min(MAX, base + Math.max(0, now - regenAt) * REGEN); }
        public boolean spend(long now, float cost) {
            float v = value(now);
            if (v < cost) return false;
            base = v - cost;
            regenAt = now + DELAY;
            return true;
        }
        public void set(float base, long regenAt) { this.base = base; this.regenAt = regenAt; }
    }
    private Stamina() {}
}
