package lol.xmusya.chromatok;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The badges, and where they come from.
 *
 * They used to be one account and one picture, written into the code, which
 * meant a new badge was a new build of the mod for everybody. Now they are a
 * file in the repository -- `badges.json` -- read when the app starts and
 * again every five minutes. Adding a badge is editing that file.
 *
 * What arrives is kept on disk as well, so the badge is there on the next
 * start before the network has answered, and stays there if the server is not
 * reachable at all. Nothing waits on the network: the first draw uses whatever
 * is already known, and a refresh that finds something new simply applies from
 * then on.
 *
 * Pictures named by a badge are fetched the same way and cached beside the
 * file, by a name made from the path, so the same picture is never fetched
 * twice.
 */
public final class Badges {

    private Badges() {}

    /**
     * Where the badges live now.
     *
     * They used to be a file in the repository, which worked and cost nothing
     * and had two limits worth leaving it for: granting one meant a commit,
     * and nobody could decide anything about their own. So there is a small
     * service instead, and it answers with the same shape the file had.
     */
    public static final String SERVER = "https://margy.narez.xyz/api";
    public static final int BOTH = 0;
    public static final int CHROMATOK = 1;
    public static final int MARGYT = 2;

    private static final String KEY_MODE = "server_mode";
    private static final String KEY_DIM = "margy_dim";
    private static final float[] DIM_STEPS = {1f, 0.85f, 0.7f, 0.55f};

    /** The light config on GitHub: where the important server lives right now (its tunnel address moves). */
    private static final String CONFIG = "https://raw.githubusercontent.com/xmusya/ChromaTok/main/server-config.json";

    private static volatile String api;
    private static volatile Integer cachedMode;
    private static volatile Float cachedDim;

    /** Where the badge service is: the address from the GitHub config when one was read, else the original server. */
    public static String server() {
        String known = api;
        if (known != null) return known;
        try {
            android.content.Context context = Margy.context();
            String saved = context == null ? null : context.getSharedPreferences(Margy.PREFS,
                    android.content.Context.MODE_PRIVATE).getString("api_url", null);
            if (saved != null && saved.startsWith("https://")) { api = saved; return saved; }
        } catch (Throwable ignored) {}
        return SERVER;
    }

    private static String trimSlash(String url) {
        String out = url == null ? "" : url;
        while (out.endsWith("/")) out = out.substring(0, out.length() - 1);
        return out;
    }

    static boolean hasSeparateChromaServer() {
        return !trimSlash(server()).equals(trimSlash(SERVER));
    }

    public static String iconUrl(String path, boolean fromMargyt) {
        if (path != null && (path.startsWith("http://") || path.startsWith("https://"))) return path;
        return trimSlash(fromMargyt ? SERVER : server()) + "/icon/" + path;
    }

    public static String fontUrl(String bare, boolean fromMargyt) {
        if (bare != null && (bare.startsWith("http://") || bare.startsWith("https://"))) return bare;
        return trimSlash(fromMargyt ? SERVER : server()) + "/font/" + bare;
    }

    public static int serverMode() {
        Integer known = cachedMode;
        if (known != null) return known;
        int mode = BOTH;
        try {
            Context context = Margy.context();
            if (context != null) {
                android.content.SharedPreferences prefs = context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE);
                if (prefs.contains(KEY_MODE)) {
                    mode = readModeValue(prefs, KEY_MODE, BOTH);
                } else if (prefs.contains("badge_server_mode")) {
                    mode = readModeValue(prefs, "badge_server_mode", BOTH);
                    prefs.edit().putInt(KEY_MODE, mode).remove("badge_server_mode").apply();
                } else if (prefs.contains("server_margy")) {
                    mode = readLegacyServerMargy(prefs);
                    prefs.edit().putInt(KEY_MODE, mode).remove("server_margy").apply();
                }
            }
        } catch (Throwable ignored) {}
        if (mode < BOTH || mode > MARGYT) mode = BOTH;
        cachedMode = mode;
        return mode;
    }

    private static int readModeValue(android.content.SharedPreferences prefs, String key, int fallback) {
        try {
            String raw = prefs.getString(key, null);
            if (raw != null) return parseMode(raw, fallback);
        } catch (ClassCastException ignored) {
        }
        try {
            return prefs.getInt(key, fallback);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static int parseMode(String raw, int fallback) {
        if (raw == null) return fallback;
        String v = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("chromatok".equals(v) || "chroma".equals(v) || "1".equals(v)) return CHROMATOK;
        if ("margyt".equals(v) || "margy".equals(v) || "2".equals(v)) return MARGYT;
        if ("both".equals(v) || "0".equals(v)) return BOTH;
        return fallback;
    }

    private static int readLegacyServerMargy(android.content.SharedPreferences prefs) {
        try {
            return prefs.getBoolean("server_margy", false) ? MARGYT : BOTH;
        } catch (ClassCastException ignored) {
        }
        try {
            String raw = prefs.getString("server_margy", null);
            if (raw != null) {
                String v = raw.trim().toLowerCase(java.util.Locale.ROOT);
                if ("chromatok".equals(v) || "chroma".equals(v)) return CHROMATOK;
                if ("true".equals(v) || "1".equals(v) || "yes".equals(v) || "on".equals(v)
                        || "margyt".equals(v) || "margy".equals(v)) {
                    return MARGYT;
                }
                return BOTH;
            }
        } catch (ClassCastException ignored) {
        }
        try {
            return prefs.getInt("server_margy", 0) != 0 ? MARGYT : BOTH;
        } catch (Throwable ignored) {
            return BOTH;
        }
    }

    public static void setServerMode(int mode) {
        if (mode < BOTH || mode > MARGYT) mode = BOTH;
        cachedMode = mode;
        ownFrom = null;
        try {
            Context context = Margy.context();
            if (context != null) {
                context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE)
                        .edit().putInt(KEY_MODE, mode).apply();
                applyCached(context);
                refresh(context);
            }
        } catch (Throwable ignored) {}
        told();
    }

    static String serverModeName() {
        int mode = serverMode();
        if (mode == CHROMATOK) return "ChromaTok";
        if (mode == MARGYT) return "MargyT";
        return "ChromaTok + MargyT";
    }

    static float dimLevel() {
        Float known = cachedDim;
        if (known != null) return known;
        float dim = 0.85f;
        try {
            Context context = Margy.context();
            if (context != null) {
                android.content.SharedPreferences prefs = context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE);
                if (prefs.contains(KEY_DIM)) {
                    try {
                        dim = prefs.getFloat(KEY_DIM, 0.85f);
                    } catch (ClassCastException legacyInt) {
                        dim = prefs.getInt(KEY_DIM, 85) / 100f;
                    }
                } else if (prefs.contains("margyt_dim")) {
                    dim = prefs.getInt("margyt_dim", 85) / 100f;
                    prefs.edit().putFloat(KEY_DIM, normalizeDim(dim)).remove("margyt_dim").apply();
                }
            }
        } catch (Throwable ignored) {}
        dim = normalizeDim(dim);
        cachedDim = dim;
        return dim;
    }

    static void setDim(float level) {
        float dim = normalizeDim(level);
        cachedDim = dim;
        try {
            Context context = Margy.context();
            if (context != null) {
                context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE)
                        .edit().putFloat(KEY_DIM, dim).apply();
            }
        } catch (Throwable ignored) {}
        reapplyDim();
        Frames.trimMemory();
        told();
    }

    private static float normalizeDim(float level) {
        for (float step : DIM_STEPS) {
            if (Math.abs(step - level) < 0.04f) return step;
        }
        return 0.85f;
    }

    static int dimColour(int argb, float level) {
        if (argb == 0 || level >= 0.99f) return argb;
        float f = Math.max(0f, Math.min(1f, level));
        int r = Math.round(((argb >> 16) & 0xFF) * f);
        int g = Math.round(((argb >> 8) & 0xFF) * f);
        int b = Math.round((argb & 0xFF) * f);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    static int ink(Badge badge, int fallback) {
        if (badge == null) return fallback;
        int base = badge.rawColour != 0 ? badge.rawColour : fallback;
        return badge.margy ? dimColour(base, dimLevel()) : base;
    }

    /** Shade an arbitrary colour of a MargyT badge (a gift's backdrop gradient). */
    static int shade(Badge badge, int colour) {
        if (badge == null || !badge.margy || colour == 0) return colour;
        return dimColour(colour, dimLevel());
    }

    static void reloadSettings() {
        cachedMode = null;
        cachedDim = null;
        cached = null;
        ownFrom = null;
        Context context = Margy.context();
        if (context != null) applyCached(context);
        Frames.trimMemory();
        told();
    }

    static Bitmap dimBitmap(Bitmap src, float level) {
        if (src == null || level >= 0.99f) return src;
        int v = Math.max(0, Math.min(255, Math.round(255f * Math.max(0f, Math.min(1f, level)))));
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(out);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
        paint.setColorFilter(new android.graphics.LightingColorFilter((v << 16) | (v << 8) | v, 0));
        canvas.drawBitmap(src, 0, 0, paint);
        return out;
    }

    private static void reapplyDim() {
        float dim = dimLevel();
        for (Badge badge : numbered) {
            if (badge != null && badge.margy && badge.rawColour != 0) {
                badge.colour = dimColour(badge.rawColour, dim);
            }
        }
        synchronized (dimmedPictures) {
            dimmedPictures.clear();
        }
    }

    private static String source() { return server() + "/badges"; }

    private static String margytSource() { return trimSlash(SERVER) + "/badges"; }

    private static void fetchConfig(android.content.Context context) {
        try {
            String text = Net.text(CONFIG);
            if (text == null) return;
            String found = new JSONObject(text).optString("api", "");
            while (found.endsWith("/")) found = found.substring(0, found.length() - 1);
            if (found.startsWith("https://") && !found.equals(api)) {
                api = found;
                tag = null;
                context.getSharedPreferences(Margy.PREFS, android.content.Context.MODE_PRIVATE)
                        .edit().putString("api_url", found).apply();
            }
        } catch (Throwable ignored) {}
    }

    private static final long EVERY = 2 * 60 * 1000L;

    /** One badge, as the file describes it. */
    public static final class Badge {
        public final String id;
        public final String image;
        public volatile int colour;
        public final int rawColour;
        public final boolean margy;
        public final boolean fromMargyt;
        public final String title;
        public final String text;
        public final String button;
        JSONObject gift;
        int giftTop, giftBottom;

        Badge(String id, String image, int colour, String title, String text, String button) {
            this(id, image, colour, title, text, button, false);
        }

        Badge(String id, String image, int colour, String title, String text, String button, boolean fromMargyt) {
            this.id = id;
            this.image = image;
            this.rawColour = colour;
            this.fromMargyt = fromMargyt;
            this.margy = fromMargyt;
            this.colour = fromMargyt && colour != 0 ? dimColour(colour, dimLevel()) : colour;
            this.title = title;
            this.text = text;
            this.button = button;
        }
    }

public static final String KEY = "badges_on";

    private static volatile Boolean cached;

    public static boolean isEnabled() {
        Boolean known = cached;
        if (known != null) return known;
        try {
            android.content.Context context = Margy.context();
            if (context == null) return true;  // on until there is somewhere to read from
            boolean on = context.getSharedPreferences(Margy.PREFS,
                    android.content.Context.MODE_PRIVATE).getBoolean(KEY, true);
            cached = on;
            return on;
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static void setEnabled(boolean enabled) {
        cached = enabled;
        try {
            android.content.Context context = Margy.context();
            if (context == null) return;
            context.getSharedPreferences(Margy.PREFS, android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean(KEY, enabled).apply();
        } catch (Throwable ignored) {
        }
    }

    /**
     * uid -> every badge that account has, in the order the file lists them.
     * Replaced wholesale on a refresh, never edited in place.
     */
    private static volatile Map<String, Badge[]> known = new HashMap<String, Badge[]>();

    /**
     * The same badges by number, because a name has to carry which one it has.
     *
     * The mark left on a name is a single character, and there is nothing else
     * about it that says whose badge it is -- the view that draws it never sees
     * the account. So the character *is* the number: the first badge is
     * U+E000, the second U+E001, and the list here says which is which. They
     * are private-use codepoints, so nothing else can collide with them, and
     * the numbering only has to hold for as long as the app is running.
     */
    private static volatile Badge[] numbered = new Badge[0];

    /** What the administration says about an account: good or not, and why. */
    static final class Verdict {
        final boolean good;
        final String reason;
        Verdict(boolean good, String reason) { this.good = good; this.reason = reason; }
    }

    private static volatile Map<String, Verdict> verdicts = new HashMap<String, Verdict>();

    /** The mark the administration put on an account, or null. */
    static Verdict verdict(String uid) {
        return uid == null ? null : verdicts.get(uid);
    }

    /**
     * Where the marks sit in the private-use area -- and it moves every start.
     *
     * A mark used to be U+E000 plus the badge's number, the same on every
     * phone and every run. Which meant anybody could put that character in
     * their own name and wear somebody else's badge: the drawing code sees a
     * character, not an account.
     *
     * Two things fix that, and this is the second one. The first is that a
     * name is stripped of every private-use character before the mod adds its
     * own, so nothing typed into a name survives. This covers everywhere else
     * -- a comment, a bio, anything that is not a name: the run picks a random
     * place in the private-use area, so a character copied out of somebody's
     * screenshot is not a mark on anybody else's phone, and not on the same
     * phone tomorrow.
     */
    private static final char FIRST = pick();

    private static final int MOST = 64;

    private static char pick() {
        // U+E000..U+F8FF is the private-use area. Room for the badges and for
        // the gradients, which take the block straight after.
        int room = 0xF8FF - 0xE000 - MOST - Looks.MOST;
        return (char) (0xE000 + (int) (Math.random() * room));
    }

    /** Where the gradient marks begin, next door to the badges. */
    static char looksFirst() {
        return (char) (FIRST + MOST);
    }

    /** Anything in the private-use area, ours or not. Names are cleared of it. */
    public static boolean isPrivate(char c) {
        return c >= '\uE000' && c <= '\uF8FF';
    }

    private static volatile boolean started;

    /** The mod's own note, for anything that needs a picture and has none. */
    public static Bitmap note() {
        Bitmap known = ownNote;
        if (known != null) return known;
        try {
            byte[] png = android.util.Base64.decode(Emblem.PNG, android.util.Base64.DEFAULT);
            ownNote = BitmapFactory.decodeByteArray(png, 0, png.length);
        } catch (Throwable error) {
            Diary.note("badge: " + error);
        }
        return ownNote;
    }

    private static volatile Bitmap ownNote;

    /** One badge by the name the server gives it. */
    public static Badge byId(String id) {
        for (Badge badge : numbered) {
            if (badge != null && badge.id.equals(id)) return badge;
        }
        return null;
    }

    /** Every badge the server knows, in its order: what the owner's admin offers to give. */
    static Badge[] all() {
        return numbered.clone();
    }

    public static Badge[] of(String uid) {
        if (uid == null) return null;
        Badge[] held = known.get(uid);
        if (held != null && held.length > 1 && uid.equals(Account.id())) {
            java.util.List<Mine.Held> mine = Mine.heldList();
            if (held == ownFrom && mine == ownBy && ownSorted != null) return ownSorted;
            if (!mine.isEmpty()) {
                JSONArray ids = new JSONArray();
                for (Mine.Held one : mine) if (one.shown) ids.put(one.id);
                java.util.List<Badge> list = new java.util.ArrayList<>(java.util.Arrays.asList(held));
                arrange(list, ids);
                ownFrom = held;
                ownBy = mine;
                ownSorted = list.toArray(new Badge[0]);
                return ownSorted;
            }
        }
        return held;
    }

    private static volatile Badge[] ownFrom, ownSorted;
    private static volatile java.util.List<Mine.Held> ownBy;

    private static void arrange(java.util.List<Badge> list, JSONArray ids) {
        final java.util.Map<String, Integer> rank = new HashMap<>();
        for (int i = 0; i < ids.length(); i++) rank.put(ids.optString(i), i);
        java.util.Collections.sort(list, (a, b) -> {
            Integer x = rank.get(a.id), y = rank.get(b.id);
            return Integer.compare(x == null ? 9999 : x, y == null ? 9999 : y);
        });
    }

    /**
     * The characters that stand for this account's badges, in order.
     *
     * An account can hold several -- one for supporting the mod, one for
     * drawing an icon it ships with -- and each is its own character, so each
     * becomes its own picture and answers its own tap.
     */
    public static String marksFor(String uid) {
        if (!isEnabled()) return "";
        Badge[] held = of(uid);
        if (held == null || held.length == 0) return "";
        Badge[] list = numbered;
        StringBuilder out = new StringBuilder(held.length);
        for (Badge badge : held) {
            for (int i = 0; i < list.length; i++) {
                if (list[i] == badge) {
                    out.append((char) (FIRST + i));
                    break;
                }
            }
        }
        return out.toString();
    }

    /** Whether a character is one of ours, without looking anything up. */
    public static boolean isMark(char c) {
        return c >= FIRST && c < FIRST + MOST;
    }

    public static Badge byMark(char c) {
        Badge[] list = numbered;
        int at = c - FIRST;
        return at >= 0 && at < list.length ? list[at] : null;
    }

    // ------------------------------------------------------------- keeping up

    /**
     * Read what is on disk, then ask the server -- now and every five minutes.
     *
     * Called from the mod's start-up hook, so the first read happens before
     * TikTok has drawn anything.
     */
    public static synchronized void start(Context context) {
        if (started) return;
        started = true;

        applyCached(context);
        prefetch(context);

        final Handler handler = new Handler(Looper.getMainLooper());
        final Context application = context.getApplicationContext();
        handler.post(new Runnable() {
            @Override
            public void run() {
                // a TikTok put away keeps running for hours: nothing is fetched for a screen nobody sees
                if (Watch.here() != null) refresh(application);
                handler.postDelayed(this, EVERY);
            }
        });
    }

    private static void applyCached(Context context) {
        byte[] chroma = Net.read(chromaFile(context));
        if (chroma == null) chroma = Net.read(file(context));
        byte[] margyt = Net.read(margytFile(context));
        if (chroma != null || margyt != null) {
            apply(chroma, margyt, false);
        }
    }

    /** What the server said last time, so it need not say it again. */
    private static volatile String tag;
    private static volatile String margytTag;

    /** Ask the server again now, after something of ours changed there. */
    static void refresh() {
        Context context = Margy.context();
        if (context != null) refresh(context);
    }

    private static void refresh(final Context context) {
        Net.away("badges", new Runnable() {
            @Override
            public void run() {
                // The server answers 304 when nothing has changed, which is
                // most of the time -- so asking every two minutes costs a few
                // hundred bytes rather than the whole list.
                fetchConfig(context);
                int mode = serverMode();
                boolean wantChroma = mode != MARGYT;
                boolean wantMargyt = mode == MARGYT || (mode == BOTH && hasSeparateChromaServer());

                boolean changed = false;
                byte[] chroma = Net.read(chromaFile(context));
                if (chroma == null) chroma = Net.read(file(context));
                if (wantChroma) {
                    Net.Answer said = Net.fetch(source(), tag);
                    if (said != null && !said.unchanged && said.body != null) {
                        tag = said.tag;
                        chroma = said.body;
                        Net.save(chromaFile(context), chroma);
                        Net.save(file(context), chroma);
                        changed = true;
                    }
                }

                byte[] margyt = Net.read(margytFile(context));
                if (wantMargyt) {
                    Net.Answer said = Net.fetch(margytSource(), margytTag);
                    if (said != null && !said.unchanged && said.body != null) {
                        margytTag = said.tag;
                        margyt = said.body;
                        Net.save(margytFile(context), margyt);
                        changed = true;
                    }
                }

                if (!changed && numbered.length > 0) return;
                if (apply(chroma, margyt, changed)) {
                    prefetch(context);
                    Diary.note("badges: " + known.size() + " accounts, "
                            + numbered.length + " badges");
                    told();
                }
            }
        });
    }

    /**
     * Somebody waiting to hear that the list has arrived.
     *
     * The settings screen, and nothing else: it is built from what is known at
     * the moment it opens, and on the first run after an update what is known
     * is a file cached before any of this existed. Without this the free badge
     * would be offered a minute after the screen it is offered on was drawn.
     */
    private static volatile Runnable waiting;

    public static void tell(Runnable then) {
        waiting = then;
    }

    /** The screen that asked to be told is going away: stop holding on to it. */
    public static void stopTelling(Runnable then) {
        if (waiting == then) waiting = null;
    }

    static void tellNow() {
        told();
    }

    private static void told() {
        final Runnable then = waiting;
        if (then == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(then);
    }

    /** When the free badge stops being given out, as the server reckons it. */
    private static volatile long freeUntil;
    private static volatile long serverNow;
    private static volatile long readAt;

    /** Whether the offer is still open, by the server's clock and not ours. */
    public static boolean freeStillOpen() {
        if (serverNow <= 0) return false;
        long since = (android.os.SystemClock.elapsedRealtime() - readAt) / 1000;
        return serverNow + since < freeUntil;
    }

    /**
     * Fetch every badge's picture now rather than when a name needs it.
     *
     * A picture asked for while a name is being drawn cannot be waited on --
     * the badge falls back to the mod's own note and only becomes itself the
     * next time that view is drawn, which is why badges used to appear a beat
     * late or not at all on a profile. There are a handful of pictures and
     * they are cached on disk, so fetching them all at the start costs one
     * round trip on the first run and nothing afterwards.
     */
    private static void prefetch(Context context) {
        try {
            for (Badge badge : numbered) {
                if (badge != null && badge.image.length() > 0) {
                    picture(context, badge);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static JSONObject parseRoot(byte[] json) {
        if (json == null) return null;
        try {
            JSONObject root = new JSONObject(new String(json, "UTF-8"));
            return root.optJSONArray("badges") != null ? root : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Read a list of badges. `live` says whether it just came from the server.
     *
     * The server's own clock only counts when it is fresh: taken off a file
     * written days ago it said the free badge was still being given out long
     * after it was not.
     */
    private static boolean apply(byte[] json, boolean live) {
        return apply(json, null, live);
    }

    static boolean apply(byte[] chromaJson, byte[] margytJson, boolean live) {
        try {
            int mode = serverMode();
            JSONObject chroma = mode == MARGYT ? null : parseRoot(chromaJson);
            JSONObject margyt = (mode == CHROMATOK || (mode == BOTH && !hasSeparateChromaServer()))
                    ? null : parseRoot(margytJson);
            if (chroma == null && margyt == null) return false;

            JSONObject clock = chroma != null ? chroma : margyt;
            long until = clock.optLong("free_until", 0);
            long now = clock.optLong("now", 0);
            if (live && until > 0 && now > 0) {
                freeUntil = until;
                serverNow = now;
                readAt = android.os.SystemClock.elapsedRealtime();
            }

            Map<String, java.util.List<Badge>> built = new HashMap<String, java.util.List<Badge>>();
            java.util.LinkedHashMap<Badge, Boolean> distinct = new java.util.LinkedHashMap<Badge, Boolean>();
            java.util.Set<String> seenIds = new java.util.HashSet<String>();
            Map<String, JSONArray> orders = new HashMap<String, JSONArray>();
            Map<String, Verdict> said = new HashMap<String, Verdict>();

            if (chroma != null) readRoot(chroma, false, false, built, distinct, seenIds, orders, said);
            if (margyt != null) readRoot(margyt, chroma != null, true, built, distinct, seenIds, orders, said);

            Badge[] order = new Badge[Math.min(distinct.size(), MOST)];
            int at = 0;
            for (Badge badge : distinct.keySet()) {
                if (at == order.length) break;
                order[at++] = badge;
            }

            for (Map.Entry<String, JSONArray> entry : orders.entrySet()) {
                java.util.List<Badge> theirs = built.get(entry.getKey());
                if (theirs != null) arrange(theirs, entry.getValue());
            }
            Map<String, Badge[]> settled = new HashMap<String, Badge[]>(built.size());
            for (Map.Entry<String, java.util.List<Badge>> entry : built.entrySet()) {
                settled.put(entry.getKey(), entry.getValue().toArray(new Badge[0]));
            }

            numbered = order;
            known = settled;
            verdicts = said;
            return true;
        } catch (Throwable error) {
            Diary.note("badges: unreadable, keeping the last ones -- " + error);
            return false;
        }
    }

    private static void readRoot(JSONObject root, boolean merge, boolean margy,
                                 Map<String, java.util.List<Badge>> built,
                                 java.util.LinkedHashMap<Badge, Boolean> distinct,
                                 java.util.Set<String> seenIds,
                                 Map<String, JSONArray> orders,
                                 Map<String, Verdict> verdictsOut) {
        Looks.learn(root, merge);
        Frames.learn(root, merge, margy);
        NickFonts.learn(root, merge, margy);

        JSONArray list = root.optJSONArray("badges");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject one = list.optJSONObject(i);
                if (one == null) continue;
                String id = one.optString("id", "badge" + i);
                if (merge && seenIds.contains(id)) continue;
                seenIds.add(id);
                Badge badge = new Badge(
                        id,
                        one.optString("image", ""),
                        colour(one.optString("colour", "")),
                        localised(one, "title"),
                        localised(one, "text"),
                        buttonLabel(one),
                        margy);
                JSONObject gift = one.optJSONObject("present");
                if (gift != null) {
                    badge.gift = gift;
                    JSONArray tones = gift.optJSONArray("backdrop_colours");
                    badge.giftTop = tones != null ? colour(tones.optString(0, "")) | 0xFF000000 : 0xFF8DD1B0;
                    badge.giftBottom = tones != null ? colour(tones.optString(1, "")) | 0xFF000000 : 0xFF3E8F6E;
                }
                JSONArray users = one.optJSONArray("users");
                if (users == null) continue;
                distinct.put(badge, Boolean.TRUE);
                for (int u = 0; u < users.length(); u++) {
                    String uid = users.optString(u, "");
                    if (uid.length() == 0) continue;
                    java.util.List<Badge> theirs = built.get(uid);
                    if (theirs == null) {
                        theirs = new java.util.ArrayList<Badge>(2);
                        built.put(uid, theirs);
                    }
                    if (!theirs.contains(badge)) theirs.add(badge);
                }
            }
        }

        JSONObject rootOrders = root.optJSONObject("order");
        if (rootOrders != null) {
            java.util.Iterator<String> who = rootOrders.keys();
            while (who.hasNext()) {
                String uid = who.next();
                if (merge && orders.containsKey(uid)) continue;
                JSONArray ids = rootOrders.optJSONArray(uid);
                if (ids != null) orders.put(uid, ids);
            }
        }

        JSONObject marks = root.optJSONObject("verdicts");
        if (marks != null) {
            java.util.Iterator<String> keys = marks.keys();
            while (keys.hasNext()) {
                String uid = keys.next();
                if (merge && verdictsOut.containsKey(uid)) continue;
                JSONObject one = marks.optJSONObject(uid);
                if (one != null) verdictsOut.put(uid, new Verdict(one.optBoolean("good", true), one.optString("reason", "")));
            }
        }
    }

    private static String localised(JSONObject one, String field) {
        String language = Locale.getDefault().getLanguage();
        String translated = one.optString(field + "_" + language, "");
        if (translated.length() > 0) return translated;
        return one.optString(field, "");
    }

    private static String buttonLabel(JSONObject one) {
        String language = Locale.getDefault().getLanguage();
        String translated = one.optString("button_" + language, "");
        if (translated.length() > 0) return translated;
        String raw = one.optString("button", "");
        String trimmed = raw.trim();
        if (trimmed.length() == 0 || "Got it".equalsIgnoreCase(trimmed) || "Close".equalsIgnoreCase(trimmed)) {
            return Text.CLOSE;
        }
        return raw;
    }

    private static int colour(String hex) {
        try {
            if (hex.length() == 0) return 0;
            return 0xFF000000 | Integer.parseInt(hex.replace("#", ""), 16);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static File file(Context context) {
        return new File(context.getFilesDir(), "margyt/badges.json");
    }

    private static File chromaFile(Context context) {
        return new File(context.getFilesDir(), "margyt/badges_chroma.json");
    }

    private static File margytFile(Context context) {
        return new File(context.getFilesDir(), "margyt/badges_margyt.json");
    }

    // -------------------------------------------------------- their pictures

    private static final Map<String, Bitmap> pictures = new HashMap<String, Bitmap>();
    private static final Map<String, Bitmap> dimmedPictures = new HashMap<String, Bitmap>();

    /** When each picture was last asked for, so a failure is not forever. */
    private static final Map<String, Long> asked = new HashMap<String, Long>();

    /** How long a picture that did not arrive is left alone. */
    private static final long AGAIN = 60000;

    public static Bitmap picture(final Context context, final Badge badge) {
        if (badge == null || badge.image == null || badge.image.length() == 0) return null;
        return pictureInternal(context, badge.image, badge.fromMargyt);
    }

    /**
     * The picture a badge names, or null for the mod's own note.
     *
     * Answers from memory or from the cache on disk, and never waits: a
     * picture that is not here yet is fetched on a thread, and the badge draws
     * the note until the next time it is drawn.
     *
     * A fetch that fails is tried again a minute later rather than never: the
     * marker used to say "asked for" and nothing ever took it off, so one bad
     * minute of network left a badge as a note until the app was restarted.
     */
    public static Bitmap picture(final Context context, final String path) {
        return pictureInternal(context, path, false);
    }

    private static Bitmap pictureInternal(final Context context, final String path, final boolean fromMargyt) {
        if (path == null || path.length() == 0) return null;
        final String key = (fromMargyt ? "m:" : "c:") + path;
        long now = android.os.SystemClock.elapsedRealtime();
        Bitmap rawBitmap = null;
        synchronized (pictures) {
            rawBitmap = pictures.get(key);
            if (rawBitmap == null) {
                Long when = asked.get(key);
                if (when != null && now - when.longValue() < AGAIN) return null;
                asked.put(key, Long.valueOf(now));
            }
        }
        if (rawBitmap != null) return applyDimIfNeeded(key, rawBitmap, fromMargyt);

        final File cache = new File(context.getFilesDir(),
                "margyt/badges/" + (fromMargyt ? "margyt_" : "") + name(path));
        byte[] have = Net.read(cache);
        if (have != null) {
            Bitmap drawn = remember(key, have);
            if (drawn != null) return applyDimIfNeeded(key, drawn, fromMargyt);
            // a cached file that will not decode is not a picture, and keeping
            // it meant the real one was never fetched again
            cache.delete();
        }

        Net.away("badge picture", new Runnable() {
            @Override
            public void run() {
                byte[] raw = Net.bytes(iconUrl(path, fromMargyt));
                if (raw == null) return;
                Net.save(cache, raw);
                remember(key, raw);
            }
        });
        return null;
    }

    private static Bitmap applyDimIfNeeded(String key, Bitmap raw, boolean fromMargyt) {
        if (!fromMargyt) return raw;
        float dim = dimLevel();
        if (dim >= 0.99f) return raw;
        String dimKey = key + "@" + Math.round(dim * 100);
        synchronized (dimmedPictures) {
            Bitmap cached = dimmedPictures.get(dimKey);
            if (cached != null) return cached;
        }
        Bitmap dimmed = dimBitmap(raw, dim);
        synchronized (dimmedPictures) {
            dimmedPictures.put(dimKey, dimmed);
        }
        return dimmed;
    }

    private static Bitmap remember(String key, byte[] raw) {
        try {
            Bitmap bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.length);
            if (bitmap == null) return null;
            // trimmed the way the mod's own note is trimmed. A badge is drawn
            // into a box the height of the line it sits in, so a picture with
            // empty margin around it comes out smaller than one without --
            // which is why the server's badges looked shrunken beside it.
            // spelled out, because `Badge` inside this class means the one
            // nested in it rather than the class that draws them
            bitmap = lol.xmusya.chromatok.Badge.crop(bitmap);
            synchronized (pictures) {
                pictures.put(key, bitmap);
            }
            return bitmap;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** A file name that is a path's, without being a path. */
    private static String name(String path) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            out.append(Character.isLetterOrDigit(c) || c == '.' ? c : '_');
        }
        String cleaned = out.toString();
        // "." and ".." are not names, they are places
        return cleaned.replace("..", "__");
    }
}
