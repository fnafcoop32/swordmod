package dev.bladecraft;

/** Выносливость считается лениво по игровому времени, поэтому клиент и сервер сходятся без постоянной синхронизации. */
public final class Stamina {
    public static final float MAX = 100f, DODGE_COST = 30f, PARRY_COST = 12f, REGEN = 1.6f;
    public static final int DELAY = 18;

    /** Base stamina costs for a deliberate Souls-like attack cadence. */
    public static float attackCost(StyleSwordItem item, boolean twoHanded, boolean heavy) {
        // Обычные клинки не расходуют выносливость на базовые атаки.
        // Расход оставлен только для тяжёлых сочетаний оружия и хвата.
        boolean heavyWeaponGrip = (item.styleId().equals("rapier") && twoHanded)
                || (item.styleId().equals("longsword") && !twoHanded);
        // Лёгкие комбо любого оружия бесплатны. Запас расходуется только
        // на тяжёлый удар в тяжёлой стойке: рапира 2H или длинный меч 1H.
        if (!heavyWeaponGrip || !heavy) return 0f;
        return 14f;
    }

    public static final class State {
        public float base = MAX;
        public long regenAt = 0;
        public float value(long now) { return Math.min(MAX, base + Math.max(0, now - regenAt) * REGEN); }
        public boolean spend(long now, float cost) {
            if (cost <= 0f) return true;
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
