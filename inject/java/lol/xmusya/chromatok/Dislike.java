package lol.xmusya.chromatok;

public final class Dislike {
    private Dislike() {}

    static final String KEY = "rail_dislike";
    private static volatile int on = -1;

    public static boolean button() {
        int now = on;
        if (now < 0) {
            try {
                now = AccountAppearance.prefs(Margy.context()).getBoolean(KEY, false) ? 1 : 0;
            } catch (Throwable ignored) {
                now = 0;
            }
            on = now;
        }
        HookStatus.bound("not interested", "rail button");
        return now == 1;
    }

    static boolean on() {
        return button();
    }

    static void set(boolean value) {
        on = value ? 1 : 0;
        AccountAppearance.prefs(Margy.context()).edit().putBoolean(KEY, value).apply();
    }
}
