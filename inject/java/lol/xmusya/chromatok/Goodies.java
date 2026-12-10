package lol.xmusya.chromatok;

import android.content.Context;

final class Goodies {
    private Goodies() {}

    private static final String KEY = "goodies_on";
    private static volatile Boolean cached;

    static boolean on() {
        if (Version.LITE) return false;
        Boolean have = cached;
        if (have != null) return have;
        Context context = Margy.context();
        boolean value = context != null && context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true);
        if (context != null) cached = value;
        return value;
    }

    static void set(boolean value) {
        cached = value;
        Context context = Margy.context();
        if (context != null) context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply();
    }
}
