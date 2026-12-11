package lol.xmusya.chromatok;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Fat tilcayos running and jumping along a rolling wavy line at the bottom of
 * TikTok's screens. Mostly they jump; now and then a scene plays: a hug, a
 * kiss, a triple salute with fireworks, or one enormous leap.
 *
 * And they are alive to a finger. A tap pets one (it blushes and purrs), a
 * long press strokes it (hearts), two taps feed it (a fish falls, it catches
 * it and goes round for a while), a drag picks it up and a flick throws it
 * (it flies, bounces, lands in a puff and laughs), and a lot of quick taps
 * tickle it (it giggles and shakes).
 *
 * The cats come from the home screen made for the television (TVHome,
 * CatRunway), the same picture and the same moves. Over TikTok they are a
 * layer that takes a touch only when it lands on a cat: everything else goes
 * through to TikTok as before. Drawing follows the display's own frame rate
 * and only what moves is drawn again. Off by default, kept on once switched on.
 */
final class TilcayoRun {

    private TilcayoRun() {}

    static final String KEY = "fun_tilcayo_run";
    static final String SKIN_KEY = "fun_tilcayo_skin";
    /** Every skin allowed to run at once, comma-joined; absent means the one old skin above. */
    static final String SKINS_KEY = "fun_tilcayo_skins";
    static final String COUNT_KEY = "fun_tilcayo_count";
    static final String SPEED_KEY = "fun_tilcayo_speed";
    static final String KISS_KEY = "fun_tilcayo_kiss";
    static final String SAY_KEY = "fun_tilcayo_say";
    static final String MSG_PURR_KEY = "fun_tilcayo_msg_purr";
    static final String MSG_NOM_KEY = "fun_tilcayo_msg_nom";
    static final String MSG_HEHE_KEY = "fun_tilcayo_msg_hehe";
    static final String MSG_WHEE_KEY = "fun_tilcayo_msg_whee";
    static final String MSG_DRAG_KEY = "fun_tilcayo_msg_drag";
    static final String MSG_MISS_KEY = "fun_tilcayo_msg_miss";
    /** The skins (assets/make_tilcayo_skins.py), all by narezany; gold only for those who supported ChromaTok. */
    static final String[] SKINS = {"classic", "alien", "gold", "crown", "anime", "taco", "watermelon", "sausage", "santa", "rapper", "snow", "musya", "kuzya"};
    /** Who made each skin, "" for nobody in particular; shown under it in the settings. */
    static final String[] AUTHORS = {"narezany", "narezany", "narezany", "narezany", "квукато^^", "alowka812", "", "Losos", "sh_krytoi", "Рэп", "k1chigey", "xmusya", "Sander"};
    /** Where the cheeks are in each picture, as parts of its width (left, right) and height. */
    private static final float[][] CHEEKS = {
            {0.69f, 0.955f, 0.585f}, {0.69f, 0.955f, 0.585f}, {0.69f, 0.955f, 0.585f}, {0.69f, 0.955f, 0.585f},
            {0.64f, 0.90f, 0.56f}, {0.67f, 0.92f, 0.59f}, {0.58f, 0.80f, 0.55f}, {0.62f, 0.82f, 0.54f},
            {0.63f, 0.88f, 0.52f}, {0.56f, 0.80f, 0.50f}, {0.62f, 0.86f, 0.56f},
            {0.69f, 0.955f, 0.585f}, {0.69f, 0.955f, 0.585f}};

    static final String CUSTOM = "custom";

    private static java.io.File customFile(Context context) {
        return new java.io.File(context.getFilesDir(), "tilcayo_custom.png");
    }

    static boolean hasCustom(Context context) {
        return context != null && customFile(context).isFile();
    }

    static boolean takeCustom(Context context, android.net.Uri source) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (java.io.InputStream in = context.getContentResolver().openInputStream(source)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;
            BitmapFactory.Options read = new BitmapFactory.Options();
            read.inSampleSize = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (read.inSampleSize * 2) >= 512) read.inSampleSize *= 2;
            Bitmap picture;
            try (java.io.InputStream in = context.getContentResolver().openInputStream(source)) {
                picture = BitmapFactory.decodeStream(in, null, read);
            }
            if (picture == null) return false;
            float scale = Math.min(1f, 512f / Math.max(picture.getWidth(), picture.getHeight()));
            if (scale < 1f) picture = Bitmap.createScaledBitmap(picture, Math.max(1, Math.round(picture.getWidth() * scale)),
                    Math.max(1, Math.round(picture.getHeight() * scale)), true);
            java.io.File out = customFile(context);
            try (java.io.FileOutputStream file = new java.io.FileOutputStream(out)) {
                picture.compress(Bitmap.CompressFormat.PNG, 100, file);
            }
            sprite = null;
            spriteSkin = null;
            setSkin(context, CUSTOM);
            return true;
        } catch (Throwable error) {
            Diary.note("tilcayo custom picture: " + error);
            return false;
        }
    }

    static float[] cheeks() { return cheeks(spriteSkin); }

    static float[] cheeks(String worn) {
        if (CUSTOM.equals(worn)) return null;
        for (int i = 0; i < SKINS.length; i++) if (SKINS[i].equals(worn)) return CHEEKS[i];
        return CHEEKS[0];
    }
    static final String GOLD = "gold";
    private static final int TAG = 0x7e0c033e;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Bitmap sprite;

    static boolean isOn(Context context) {
        SharedPreferences prefs = prefs(context);
        return prefs != null && prefs.getBoolean(KEY, false);
    }

    static void set(Activity settings, boolean on) {
        SharedPreferences prefs = prefs(settings);
        if (prefs != null) prefs.edit().putBoolean(KEY, on).apply();
        if (!on) MAIN.post(TilcayoRun::removeAll);
    }

    private static SharedPreferences prefs(Context context) {
        Context base = context != null ? context : Margy.context();
        return base == null ? null : base.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE);
    }

    private static final List<java.lang.ref.WeakReference<Runway>> SHOWN = new ArrayList<>();

    /** A TikTok screen came up: the cats go on it, if they are wanted. */
    static void resumed(Activity activity) {
        if (activity == null || activity.getClass().getName().startsWith("lol.xmusya.chromatok.")) return;
        if (!isOn(activity)) return;
        MAIN.postDelayed(() -> attach(activity), 300L);
    }

    private static void attach(Activity activity) {
        try {
            if (activity.isFinishing() || !isOn(activity)) return;
            View decor = activity.getWindow().getDecorView();
            if (!(decor instanceof FrameLayout) || !decor.isAttachedToWindow()) return;
            FrameLayout screen = (FrameLayout) decor;
            for (int i = 0; i < screen.getChildCount(); i++) if (screen.getChildAt(i).getTag(TAG) != null) return;
            Runway runway = new Runway(activity, true);
            runway.setTag(TAG, Boolean.TRUE);
            screen.addView(runway, new FrameLayout.LayoutParams(-1, -1));
            runway.setElevation(999f);
            synchronized (SHOWN) { SHOWN.add(new java.lang.ref.WeakReference<>(runway)); }
        } catch (Throwable error) {
            Diary.note("tilcayo run: " + error);
        }
    }

    private static void removeAll() {
        synchronized (SHOWN) {
            for (java.lang.ref.WeakReference<Runway> held : SHOWN) {
                Runway runway = held.get();
                if (runway != null && runway.getParent() instanceof FrameLayout)
                    ((FrameLayout) runway.getParent()).removeView(runway);
            }
            SHOWN.clear();
        }
    }

    private static boolean allowedSkin(Context context, String skin) {
        if (CUSTOM.equals(skin)) return hasCustom(context);
        if (GOLD.equals(skin)) return Mine.holds(Tester.SUPPORTER);
        for (String one : SKINS) if (one.equals(skin)) return true;
        return false;
    }

    /**
     * Every skin allowed to be on screen together. The old single choice is
     * still honoured when the list has never been written, and gold falls
     * back to the classic for anybody who is not a supporter.
     */
    static List<String> chosenSkins(Context context) {
        List<String> out = new ArrayList<>();
        SharedPreferences prefs = prefs(context);
        if (prefs != null) {
            String saved = prefs.getString(SKINS_KEY, null);
            if (saved != null) {
                for (String one : saved.split(",")) {
                    String skin = one.trim();
                    if (skin.length() > 0 && allowedSkin(context, skin) && !out.contains(skin)) out.add(skin);
                }
            }
            if (out.isEmpty()) {
                String legacy = prefs.getString(SKIN_KEY, SKINS[0]);
                if (allowedSkin(context, legacy)) out.add(legacy);
            }
        }
        if (out.isEmpty()) out.add(SKINS[0]);
        return out;
    }

    /** The first chosen skin: what one-picture places (the settings cat, thanks) wear. */
    static String skin(Context context) {
        return chosenSkins(context).get(0);
    }

    static void setChosenSkins(Context context, List<String> skins) {
        List<String> clean = new ArrayList<>();
        for (String one : skins) {
            if (one != null && allowedSkin(context, one) && !clean.contains(one)) clean.add(one);
        }
        if (clean.isEmpty()) clean.add(SKINS[0]);
        SharedPreferences prefs = prefs(context);
        if (prefs != null) {
            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < clean.size(); i++) {
                if (i > 0) joined.append(',');
                joined.append(clean.get(i));
            }
            prefs.edit().putString(SKINS_KEY, joined.toString()).putString(SKIN_KEY, clean.get(0)).apply();
        }
    }

    /** One skin only, as before: a freshly picked own picture, and old callers. */
    static void setSkin(Context context, String skin) {
        List<String> one = new ArrayList<>();
        one.add(skin);
        setChosenSkins(context, one);
    }

    /** Tap a skin in the settings: in, or back out -- but never leave the runway empty. */
    static void toggleSkin(Context context, String skin) {
        if (!allowedSkin(context, skin)) return;
        List<String> chosen = chosenSkins(context);
        if (chosen.contains(skin)) {
            if (chosen.size() > 1) chosen.remove(skin);
        } else {
            chosen.add(skin);
        }
        setChosenSkins(context, chosen);
    }

    static int count(Context context) {
        SharedPreferences prefs = prefs(context);
        int value = prefs == null ? 3 : prefs.getInt(COUNT_KEY, 3);
        return Math.max(1, Math.min(8, value));
    }

    static void setCount(Context context, int value) {
        SharedPreferences prefs = prefs(context);
        if (prefs != null) prefs.edit().putInt(COUNT_KEY, Math.max(1, Math.min(8, value))).apply();
    }

    /** Running speed as a percentage of the cats' own pace. */
    static int speed(Context context) {
        SharedPreferences prefs = prefs(context);
        int value = prefs == null ? 100 : prefs.getInt(SPEED_KEY, 100);
        return Math.max(25, Math.min(300, value));
    }

    static float speedFactor(Context context) { return speed(context) / 100f; }

    static void setSpeed(Context context, int value) {
        SharedPreferences prefs = prefs(context);
        if (prefs != null) prefs.edit().putInt(SPEED_KEY, Math.max(25, Math.min(300, value))).apply();
    }

    /** How often two cats that meet kiss instead of hug, in percent. */
    static int kissChance(Context context) {
        SharedPreferences prefs = prefs(context);
        int value = prefs == null ? 50 : prefs.getInt(KISS_KEY, 50);
        return Math.max(0, Math.min(100, value));
    }

    static void setKissChance(Context context, int value) {
        SharedPreferences prefs = prefs(context);
        if (prefs != null) prefs.edit().putInt(KISS_KEY, Math.max(0, Math.min(100, value))).apply();
    }

    static boolean messagesOn(Context context) {
        SharedPreferences prefs = prefs(context);
        return prefs == null || prefs.getBoolean(SAY_KEY, true);
    }

    static void setMessagesOn(Context context, boolean on) {
        SharedPreferences prefs = prefs(context);
        if (prefs != null) prefs.edit().putBoolean(SAY_KEY, on).apply();
    }

    /** A word for one moment; an emptied field means that moment stays quiet. */
    static String message(Context context, String key, String fallback) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null || !prefs.contains(key)) return fallback;
        String value = prefs.getString(key, fallback);
        return value == null ? "" : value;
    }

    static void setMessage(Context context, String key, String value) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null) return;
        String clean = value == null ? "" : value.trim();
        if (clean.length() > 32) clean = clean.substring(0, 32);
        prefs.edit().putString(key, clean).apply();
    }

    static void resetMessages(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null) return;
        prefs.edit().remove(MSG_PURR_KEY).remove(MSG_NOM_KEY).remove(MSG_HEHE_KEY)
                .remove(MSG_WHEE_KEY).remove(MSG_DRAG_KEY).remove(MSG_MISS_KEY).apply();
    }

    private static volatile String spriteSkin;

    /** The picture of a skin, once: a fat tilcayo cut out of its background. */
    static Bitmap picture(Context context, String skin) {
        if (CUSTOM.equals(skin)) {
            return hasCustom(context) ? BitmapFactory.decodeFile(customFile(context).getAbsolutePath()) : null;
        }
        String file = "classic".equals(skin) ? "margyt/tilcayo_run.png" : "margyt/tilcayo_run_" + skin + ".png";
        try (java.io.InputStream in = context.getAssets().open(file)) {
            return BitmapFactory.decodeStream(in);
        } catch (Throwable error) {
            Diary.note("tilcayo run picture " + skin + ": " + error);
            return null;
        }
    }

    /** The picture of the skin worn now; the cats on screen pick up a change at their next frame. */
    static Bitmap sprite(Context context) {
        String skin = skin(context);
        Bitmap known = sprite;
        if (known != null && skin.equals(spriteSkin)) return known;
        known = picture(context, skin);
        if (known == null && !"classic".equals(skin)) known = picture(context, "classic");
        sprite = known;
        spriteSkin = skin;
        return known;
    }

    // ------------------------------------------------------------ the cats

    private static final class Cat {
        final float h, speed;
        String skin;
        float x, phase, air = -1f, airDur, airH, rest, tx, lean, sx = 1f, sy = 1f, lifted, sceneRot;
        int dir;
        boolean spin, busy, still;
        /** Picked up by a finger, or thrown and in the air: then fy is its centre and it falls freely. */
        boolean held, flying;
        float fy, vx, vy, angle, turn;
        /** How red its cheeks are, 0 to 1; how long it laughs, how long it is round from a meal. */
        float blush, laugh, full;
        /** A word over its head, and how long it stays. */
        String say;
        float sayLeft;

        Cat(float h, int dir, float speed, Random random, String skin) {
            this.h = h;
            this.dir = dir;
            this.speed = speed;
            this.skin = skin;
            phase = random.nextFloat();
        }

        boolean free() { return held || flying; }
    }

    private static final class Part {
        float x, y, vx, vy, life;
        final float max, size;
        final int colour;
        final boolean heart;

        Part(float x, float y, float vx, float vy, float life, int colour, boolean heart, float size) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.life = life; this.max = life; this.colour = colour; this.heart = heart; this.size = size;
        }
    }

    /** A fish falling to a cat that was fed. */
    private static final class Treat {
        float x, y, vy, turn;
        final Cat to;
        boolean gone;

        Treat(float x, float y, Cat to) { this.x = x; this.y = y; this.to = to; }
    }

    private abstract static class Scene {
        float t;
        abstract boolean update(float dt);
        abstract boolean has(Cat cat);
    }

    /**
     * The strip with the cats. Over TikTok it fills the screen and takes only the
     * touches that land on a cat; in the settings it is the picture of itself, in a card.
     */
    static final class Runway extends View {
        private final boolean overTikTok;
        private final Map<String, Bitmap> pictures = new HashMap<>();
        private final float dp1, amp, wave, catScale;
        private float aspect = 1f;
        private float speedFactor = 1f;
        private int kissChance = 50;
        private String skinsSignature = "";
        private long lastSync;
        private final Random random = new Random();
        private final List<Cat> cats = new ArrayList<>();
        private final ArrayList<Part> parts = new ArrayList<>();
        private final ArrayList<Treat> treats = new ArrayList<>();
        private Scene scene;
        private float nextScene = 7f, clock;
        private long last;
        private final Paint bmp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint groundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint partPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cheek = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bubble = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint words = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fish = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path heart = new Path(), ground = new Path(), fishShape = new Path();
        private final Rect dirty = new Rect(), lastDirty = new Rect(), box = new Rect();
        private final RectF place = new RectF(), round = new RectF();
        private final int[] sparks;

        // the finger
        private Cat grabbed;
        private boolean dragging, stroking;
        private float downX, downY, lastX, lastY, velX, velY, nextHeart;
        private long downAt, lastAt;
        private Cat lastTapped;
        private long lastTapAt;
        private int taps;

        Runway(Context context, boolean overTikTok) {
            super(context);
            this.overTikTok = overTikTok;
            dp1 = context.getResources().getDisplayMetrics().density;
            amp = dp1 * 7;
            wave = dp1 * 150;
            catScale = overTikTok ? 1f : 0.8f;
            speedFactor = TilcayoRun.speedFactor(context);
            kissChance = TilcayoRun.kissChance(context);
            for (int i = 0; i < TilcayoRun.count(context); i++) addCat(i);
            int accent = Accent.colour();
            sparks = new int[]{accent, 0xFFFF7EB6, 0xFFFFC857, 0xFF8B7CFF, 0xFFFFFFFF};
            groundPaint.setStyle(Paint.Style.STROKE);
            groundPaint.setStrokeCap(Paint.Cap.ROUND);
            groundPaint.setStrokeWidth(dp1 * 3);
            groundPaint.setColor((0x66 << 24) | (accent & 0x00FFFFFF));
            heart.moveTo(0f, 0.9f);
            heart.cubicTo(-1.5f, -0.2f, -0.7f, -1.3f, 0f, -0.45f);
            heart.cubicTo(0.7f, -1.3f, 1.5f, -0.2f, 0f, 0.9f);
            heart.close();
            // a little fish, a unit long, nose to the right
            fishShape.moveTo(0.5f, 0f);
            fishShape.cubicTo(0.3f, -0.32f, -0.2f, -0.3f, -0.28f, 0f);
            fishShape.lineTo(-0.5f, -0.22f);
            fishShape.lineTo(-0.45f, 0f);
            fishShape.lineTo(-0.5f, 0.22f);
            fishShape.lineTo(-0.28f, 0f);
            fishShape.cubicTo(-0.2f, 0.3f, 0.3f, 0.32f, 0.5f, 0f);
            fishShape.close();
            cheek.setColor(0xFFFF6F91);
            bubble.setColor(0xF2FFFFFF);
            words.setColor(0xFF2B2B2B);
            words.setTextSize(dp1 * 12);
            words.setTextAlign(Paint.Align.CENTER);
            words.setFakeBoldText(true);
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setWillNotDraw(false);
        }

        private Bitmap bitmapFor(String skin) {
            if (pictures.containsKey(skin)) return pictures.get(skin);
            Bitmap bitmap = TilcayoRun.picture(getContext(), skin);
            if (bitmap == null && !SKINS[0].equals(skin)) bitmap = TilcayoRun.picture(getContext(), SKINS[0]);
            pictures.put(skin, bitmap);
            return bitmap;
        }

        private float aspectOf(Cat cat) {
            Bitmap bitmap = bitmapFor(cat.skin);
            return bitmap == null || bitmap.getHeight() == 0 ? aspect : bitmap.getWidth() / (float) bitmap.getHeight();
        }

        private void addCat(int index) {
            float[] heights = {54f, 42f, 34f, 46f, 38f, 50f, 36f, 44f};
            float[] speeds = {70f, 104f, 58f, 86f, 64f, 96f, 74f, 82f};
            int slot = Math.min(index, heights.length - 1);
            List<String> chosen = TilcayoRun.chosenSkins(getContext());
            Cat cat = new Cat(dp1 * heights[slot] * catScale, index % 2 == 0 ? 1 : -1,
                    dp1 * speeds[slot], random, chosen.get(index % chosen.size()));
            cat.x = getWidth() > 0 ? getWidth() * (0.15f + 0.6f * random.nextFloat()) : dp1 * (80 + index * 70);
            cats.add(cat);
        }

        /** The settings are live: count, pace, kiss chance and the mix of skins follow them. */
        private void syncSettings() {
            Context context = getContext();
            speedFactor = TilcayoRun.speedFactor(context);
            kissChance = TilcayoRun.kissChance(context);
            List<String> chosen = TilcayoRun.chosenSkins(context);
            StringBuilder signature = new StringBuilder();
            for (int i = 0; i < chosen.size(); i++) {
                if (i > 0) signature.append(',');
                signature.append(chosen.get(i));
            }
            if (!signature.toString().equals(skinsSignature)) {
                skinsSignature = signature.toString();
                for (int i = 0; i < cats.size(); i++) cats.get(i).skin = chosen.get(i % chosen.size());
            }
            int wanted = TilcayoRun.count(context);
            while (cats.size() < wanted) addCat(cats.size());
            while (cats.size() > wanted) {
                int remove = -1;
                for (int i = cats.size() - 1; i >= 0; i--) {
                    Cat cat = cats.get(i);
                    if (cat == grabbed || cat.busy || cat.free()) continue;
                    if (scene != null && scene.has(cat)) continue;
                    boolean feeding = false;
                    for (Treat treat : treats) if (treat.to == cat) feeding = true;
                    if (!feeding) { remove = i; break; }
                }
                if (remove < 0) break;
                cats.remove(remove);
            }
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            for (int i = 0; i < cats.size(); i++) cats.get(i).x = w * (0.2f + 0.3f * i);
            lastDirty.set(0, 0, w, h);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            last = 0L;
            invalidate();
        }

        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (visibility == VISIBLE) { last = 0L; invalidate(); }
        }

        /** Over TikTok the line runs above the navigation bar, not under it. */
        private float baseY() {
            float inset = 0;
            if (overTikTok) {
                try {
                    android.view.WindowInsets insets = getRootWindowInsets();
                    if (insets != null) inset = insets.getSystemWindowInsetBottom();
                } catch (Throwable ignored) {}
            }
            return getHeight() - inset - dp1 * 18;
        }

        private float groundY(float x) { return baseY() + amp * (float) Math.sin(x / wave * 2f * Math.PI - clock * 1.2f); }

        private float slope(float x) { return amp * 2f * (float) Math.PI / wave * (float) Math.cos(x / wave * 2f * Math.PI - clock * 1.2f); }

        private static float smooth(float v) {
            float k = Math.max(0f, Math.min(1f, v));
            return k * k * (3f - 2f * k);
        }

        // ---------- the finger ----------

        /** The middle of a cat as drawn, wherever it is. */
        private float centreY(Cat cat) {
            return cat.free() ? cat.fy : groundY(cat.x) - lift(cat) - cat.h / 2f;
        }

        private Cat hit(float x, float y) {
            List<Cat> order = new ArrayList<>(cats);
            Collections.sort(order, (a, b) -> Float.compare(a.h, b.h));
            Cat found = null;
            // the one drawn last is on top: the biggest
            for (Cat cat : order) {
                float halfW = cat.h * aspectOf(cat) / 2f + dp1 * 10, halfH = cat.h / 2f + dp1 * 10;
                if (Math.abs(x - cat.x) <= halfW && Math.abs(y - centreY(cat)) <= halfH) found = cat;
            }
            return found;
        }

        // a touch is taken only when it lands on a cat; everything else is TikTok's
        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            float x = event.getX(), y = event.getY();
            long now = event.getEventTime();
            if (action == MotionEvent.ACTION_DOWN) {
                Cat cat = hit(x, y);
                if (cat == null) return false;
                grab(cat, x, y, now);
                return true;
            }
            if (grabbed == null) return false;
            if (action == MotionEvent.ACTION_MOVE) move(x, y, now);
            else if (action == MotionEvent.ACTION_UP) letGo(now);
            else if (action == MotionEvent.ACTION_CANCEL) drop();
            return true;
        }

        @Override public boolean onTouchEvent(MotionEvent event) { return false; }

        private void grab(Cat cat, float x, float y, long now) {
            if (scene != null && scene.has(cat)) { releaseAll(); scene = null; nextScene = 8f; }
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            grabbed = cat;
            cat.fy = centreY(cat);
            cat.busy = true;
            cat.air = -1f;
            cat.rest = 0f;
            dragging = false;
            stroking = false;
            downX = lastX = x;
            downY = lastY = y;
            downAt = lastAt = now;
            velX = velY = 0f;
            nextHeart = 0f;
            invalidate();
        }

        private void move(float x, float y, long now) {
            Cat cat = grabbed;
            if (!dragging && Math.hypot(x - downX, y - downY) > dp1 * 10) {
                dragging = true;
                stroking = false;
                cat.held = true;
                cat.flying = false;
                cat.angle = 0f;
                say(cat, word(MSG_DRAG_KEY, "!"), 0.6f);
            }
            if (dragging) {
                float dt = Math.max(1, now - lastAt) / 1000f;
                // the speed the finger has at the end is the throw
                velX = velX * 0.5f + (x - lastX) / dt * 0.5f;
                velY = velY * 0.5f + (y - lastY) / dt * 0.5f;
                float halfW = cat.h * aspectOf(cat) / 2f;
                cat.x = Math.max(halfW, Math.min(getWidth() - halfW, x));
                cat.fy = Math.max(cat.h / 2f, Math.min(groundY(cat.x) - cat.h / 2f, y));
            }
            lastX = x;
            lastY = y;
            lastAt = now;
        }

        private void letGo(long now) {
            Cat cat = grabbed;
            grabbed = null;
            if (dragging) {
                // a flick: off it goes, spinning the way it was thrown
                float most = dp1 * 2600;
                cat.held = false;
                cat.flying = true;
                cat.vx = Math.max(-most, Math.min(most, velX));
                cat.vy = Math.max(-most, Math.min(most, velY));
                cat.turn = cat.vx * 0.35f / dp1;
                if (Math.hypot(cat.vx, cat.vy) > dp1 * 500) say(cat, word(MSG_WHEE_KEY, Text.TILCAYO_WHEE), 1.1f);
                return;
            }
            cat.busy = false;
            if (stroking) {
                say(cat, word(MSG_PURR_KEY, Text.TILCAYO_PURR), 1.2f);
                return;
            }
            // a tap: petted; two quick ones: fed; a lot of them: tickled
            boolean twice = cat == lastTapped && now - lastTapAt < 320;
            taps = cat == lastTapped && now - lastTapAt < 600 ? taps + 1 : 1;
            lastTapped = cat;
            lastTapAt = now;
            if (taps >= 4) {
                cat.laugh = 2.2f;
                cat.blush = Math.min(1f, cat.blush + 0.5f);
                say(cat, word(MSG_HEHE_KEY, Text.TILCAYO_HEHE), 1.6f);
                taps = 0;
            } else if (twice) {
                feed(cat);
            } else {
                cat.blush = Math.min(1f, cat.blush + 0.6f);
                heartAt(cat.x, centreY(cat) - cat.h * 0.7f, false);
                say(cat, word(MSG_PURR_KEY, Text.TILCAYO_PURR), 1f);
                if (cat.air < 0) {
                    cat.air = 0f;
                    cat.airDur = 0.35f;
                    cat.airH = dp1 * 10;
                    cat.spin = false;
                }
            }
        }

        private void drop() {
            Cat cat = grabbed;
            grabbed = null;
            if (cat == null) return;
            cat.busy = false;
            if (cat.held) { cat.held = false; cat.flying = true; cat.vx = 0; cat.vy = 0; cat.turn = 0; }
        }

        private void say(Cat cat, String text, float seconds) {
            if (!TilcayoRun.messagesOn(getContext()) || text == null || text.trim().length() == 0) {
                cat.say = null;
                cat.sayLeft = 0f;
                return;
            }
            cat.say = text;
            cat.sayLeft = seconds;
        }

        private String word(String key, String fallback) {
            return TilcayoRun.message(getContext(), key, fallback);
        }

        /** A fish falls from above; the cat looks up, hops and catches it. */
        private void feed(Cat cat) {
            float from = Math.max(dp1 * 10, groundY(cat.x) - cat.h - dp1 * 170);
            treats.add(new Treat(cat.x + cat.dir * cat.h * aspectOf(cat) * 0.3f, from, cat));
            cat.rest = 2.5f;
        }

        private void stroke(float dt) {
            Cat cat = grabbed;
            if (cat == null || dragging) return;
            if (!stroking && android.os.SystemClock.uptimeMillis() - downAt > 420) {
                stroking = true;
                say(cat, word(MSG_PURR_KEY, Text.TILCAYO_PURR), 30f);
            }
            if (!stroking) return;
            cat.blush = Math.min(1f, cat.blush + dt * 0.8f);
            cat.phase += dt * 0.5f;
            nextHeart -= dt;
            if (nextHeart <= 0f) {
                nextHeart = 0.35f;
                heartAt(cat.x + (random.nextFloat() - 0.5f) * cat.h * 0.6f, centreY(cat) - cat.h * 0.6f, random.nextFloat() < 0.3f);
            }
        }

        // ---------- the air ----------

        private void fly(Cat cat, float dt) {
            float g = dp1 * 1500, w = cat.h * aspectOf(cat) / 2f;
            cat.vy += g * dt;
            cat.x += cat.vx * dt;
            cat.fy += cat.vy * dt;
            cat.angle += cat.turn * dt;
            cat.turn *= 0.995f;
            if (cat.x < w) { cat.x = w; cat.vx = -cat.vx * 0.55f; cat.turn = -cat.turn * 0.6f; }
            if (cat.x > getWidth() - w) { cat.x = getWidth() - w; cat.vx = -cat.vx * 0.55f; cat.turn = -cat.turn * 0.6f; }
            if (cat.fy < cat.h / 2f) { cat.fy = cat.h / 2f; cat.vy = Math.abs(cat.vy) * 0.4f; }
            float floor = groundY(cat.x) - cat.h / 2f;
            if (cat.fy >= floor && cat.vy > 0) {
                cat.fy = floor;
                if (cat.vy > dp1 * 380) {
                    // a bounce, and a little dust each time
                    cat.vy = -cat.vy * 0.38f;
                    cat.vx *= 0.7f;
                    dust(cat.x, groundY(cat.x));
                } else {
                    cat.flying = false;
                    cat.busy = false;
                    cat.vx = cat.vy = 0f;
                    cat.angle = 0f;
                    cat.air = -1f;
                    cat.rest = 0.6f;
                    dust(cat.x, groundY(cat.x));
                    cat.laugh = 1.6f;
                    cat.blush = Math.min(1f, cat.blush + 0.3f);
                    say(cat, word(MSG_HEHE_KEY, Text.TILCAYO_HEHE), 1.4f);
                }
            }
        }

        private void treats(float dt) {
            Iterator<Treat> it = treats.iterator();
            while (it.hasNext()) {
                Treat treat = it.next();
                treat.vy += dp1 * 900 * dt;
                treat.y += treat.vy * dt;
                treat.turn += dt * 6f;
                Cat cat = treat.to;
                float mouth = centreY(cat) - cat.h * 0.05f;
                boolean near = !cat.free() && Math.abs(treat.x - cat.x) < cat.h * aspectOf(cat) * 0.6f;
                // the cat hops up to meet it
                if (near && cat.air < 0 && treat.y > mouth - cat.h * 1.1f) {
                    cat.air = 0f;
                    cat.airDur = 0.45f;
                    cat.airH = dp1 * 22;
                    cat.spin = false;
                }
                if (near && treat.y >= mouth - cat.h * 0.25f) {
                    // caught
                    for (int i = 0; i < 7; i++)
                        parts.add(new Part(treat.x, treat.y, (random.nextFloat() - 0.5f) * dp1 * 120, -dp1 * (20 + random.nextFloat() * 60),
                                0.5f, 0xFFF2A65A, false, dp1 * 2.4f));
                    cat.full = 8f;
                    cat.blush = Math.min(1f, cat.blush + 0.7f);
                    cat.rest = 0.8f;
                    heartAt(cat.x, centreY(cat) - cat.h * 0.8f, true);
                    say(cat, word(MSG_NOM_KEY, Text.TILCAYO_NOM), 1.3f);
                    it.remove();
                } else if (treat.y > groundY(treat.x)) {
                    // missed: it lies there a moment and is gone
                    say(cat, word(MSG_MISS_KEY, "?"), 0.9f);
                    cat.rest = 0f;
                    it.remove();
                }
            }
        }

        // ---------- ordinary life: mostly jumping ----------

        private void jump(Cat cat, boolean bigOne) {
            cat.air = 0f;
            cat.airDur = 0.6f + random.nextFloat() * 0.3f;
            cat.airH = bigOne ? dp1 * (85 + random.nextFloat() * 35) : dp1 * (30 + random.nextFloat() * 42);
            if (bigOne) cat.airDur += 0.25f;
            cat.spin = random.nextFloat() < 0.25f;
        }

        private void live(Cat cat, float dt) {
            float margin = cat.h;
            if (cat.rest > 0) {
                cat.rest -= dt;
                cat.phase += dt * 0.6f;
                if (cat.air >= 0) { cat.air += dt; if (cat.air >= cat.airDur) cat.air = -1f; }
                return;
            }
            if (cat.air >= 0) {
                cat.air += dt;
                cat.x += cat.dir * cat.speed * speedFactor * 0.9f * dt;
                if (cat.air >= cat.airDur) cat.air = -1f;
            } else {
                cat.x += cat.dir * cat.speed * speedFactor * dt;
                cat.phase += dt * cat.speed * speedFactor / (cat.h * 1.1f);
                float roll = random.nextFloat();
                if (roll < dt * 0.65f) jump(cat, random.nextFloat() < 0.15f);
                else if (roll < dt * 0.69f) cat.rest = 1f + random.nextFloat() * 1.5f;
                else if (roll < dt * 0.75f) cat.dir = -cat.dir;
            }
            if (cat.x < margin) { cat.x = margin; cat.dir = 1; }
            else if (cat.x > getWidth() - margin) { cat.x = getWidth() - margin; cat.dir = -1; }
        }

        // ---------- scenes ----------

        private boolean walk(Cat cat, float dt) {
            float d = cat.tx - cat.x;
            if (Math.abs(d) < 3f) { cat.x = cat.tx; cat.still = true; return true; }
            cat.still = false;
            cat.dir = d > 0 ? 1 : -1;
            cat.x += cat.dir * Math.min(cat.speed * speedFactor * 1.5f * dt, Math.abs(d));
            cat.phase += dt * cat.speed * speedFactor / (cat.h * 1.1f);
            return false;
        }

        private static void release(Cat... group) {
            for (Cat cat : group) {
                cat.busy = false; cat.still = false; cat.lean = 0f;
                cat.sx = 1f; cat.sy = 1f; cat.lifted = 0f; cat.sceneRot = 0f;
            }
        }

        private void releaseAll() {
            for (Cat cat : cats) if (!cat.free()) release(cat);
        }

        private void heartAt(float x, float y, boolean big) {
            parts.add(new Part(x, y, 0f, 0f, 1.5f, 0xFFFF5C8A, true, dp1 * (big ? 13 : 7)));
        }

        private void burst(float x, float y, int colour) {
            for (int i = 0; i < 18; i++) {
                double a = i * 2 * Math.PI / 18 + random.nextFloat() * 0.3f;
                float speed = dp1 * (70 + random.nextFloat() * 110);
                parts.add(new Part(x, y, (float) Math.cos(a) * speed, (float) Math.sin(a) * speed, 1.2f, colour, false, dp1 * 3.2f));
            }
        }

        private void dust(float x, float y) {
            for (int i = 0; i < 9; i++) {
                int dir = i % 2 == 0 ? 1 : -1;
                parts.add(new Part(x, y, dir * dp1 * (20 + random.nextFloat() * 50), -dp1 * (10 + random.nextFloat() * 30), 0.6f, 0xFFE6E0D4, false, dp1 * 3f));
            }
        }

        /** Two cats meet in the middle: a hug, or a kiss with hearts. */
        private final class Duo extends Scene {
            final Cat left, right;
            final boolean kiss;
            final float total;
            int phase;
            float hold, nextHeart = 0.5f;

            Duo(Cat a, Cat b, boolean kiss) {
                this.kiss = kiss;
                left = a.x <= b.x ? a : b;
                right = left == a ? b : a;
                total = kiss ? 2.1f : 2.9f;
                float gap = (left.h * aspectOf(left) + right.h * aspectOf(right)) * 0.5f * (kiss ? 0.80f : 0.70f);
                float mx = getWidth() * (0.25f + random.nextFloat() * 0.5f);
                left.tx = mx - gap / 2;
                right.tx = mx + gap / 2;
                left.busy = true;
                right.busy = true;
            }

            @Override boolean has(Cat cat) { return cat == left || cat == right; }

            @Override boolean update(float dt) {
                t += dt;
                if (phase == 0) {
                    boolean l = walk(left, dt), r = walk(right, dt);
                    if (l && r) { phase = 1; left.dir = 1; right.dir = -1; }
                    else if (t > 10f) { release(left, right); return true; }
                    return false;
                }
                hold += dt;
                float ease = smooth(hold / 0.45f) * smooth((total - hold) / 0.35f);
                float lean = (kiss ? 11f : 7f) * ease;
                left.lean = lean;
                right.lean = -lean;
                float top = Math.max(left.h, right.h);
                if (kiss) {
                    float off = left.h * 0.12f * ease;
                    left.x = left.tx + off;
                    right.x = right.tx - off;
                    left.lifted = left.h * 0.05f * ease;
                    right.lifted = right.h * 0.05f * ease;
                    left.blush = Math.max(left.blush, ease);
                    right.blush = Math.max(right.blush, ease);
                    if (hold > 0.75f && nextHeart > 0f) {
                        nextHeart = -1f;
                        float mid = (left.x + right.x) / 2;
                        heartAt(mid, groundY(mid) - top * 1.25f, true);
                        heartAt(mid - dp1 * 22, groundY(mid) - top * 1.0f, false);
                        heartAt(mid + dp1 * 22, groundY(mid) - top * 1.05f, false);
                    }
                } else {
                    float sq = 1f + 0.045f * ease * (float) Math.sin(hold * 8f);
                    left.sx = sq;
                    left.sy = 1f / sq;
                    right.sx = 1f + 0.045f * ease * (float) Math.sin(hold * 8f + 1.5f);
                    right.sy = 1f / right.sx;
                    if (hold > nextHeart) {
                        nextHeart += 0.5f;
                        float mid = (left.x + right.x) / 2 + (random.nextFloat() - 0.5f) * dp1 * 30;
                        heartAt(mid, groundY(mid) - top * 1.2f, false);
                    }
                }
                if (hold >= total) {
                    release(left, right);
                    left.dir = -1;
                    right.dir = 1;
                    return true;
                }
                return false;
            }
        }

        /** All three in a row: two rolling waves of jumps, then one together, and fireworks. */
        private final class Salute extends Scene {
            final List<Cat> trio;
            int phase;
            boolean fired;

            Salute(List<Cat> group) {
                trio = new ArrayList<>(group);
                Collections.sort(trio, (a, b) -> Float.compare(a.x, b.x));
                float spacing = 0;
                for (Cat cat : trio) spacing += cat.h * aspectOf(cat);
                spacing = spacing / trio.size() * 0.95f;
                float mx = getWidth() * (0.3f + random.nextFloat() * 0.4f);
                for (int i = 0; i < trio.size(); i++) {
                    trio.get(i).tx = mx + (i - 1) * spacing;
                    trio.get(i).busy = true;
                }
            }

            @Override boolean has(Cat cat) { return trio.contains(cat); }

            private float lift(int i) {
                for (int r = 0; r <= 1; r++) {
                    float start = r * 0.8f + i * 0.12f, u = (t - start) / 0.62f;
                    if (u >= 0f && u <= 1f) return 4f * dp1 * 52 * u * (1f - u);
                }
                float u = (t - 1.75f) / 0.85f;
                return u >= 0f && u <= 1f ? 4f * dp1 * 100 * u * (1f - u) : 0f;
            }

            @Override boolean update(float dt) {
                if (phase == 0) {
                    t += dt;
                    boolean done = true;
                    for (Cat cat : trio) done &= walk(cat, dt);
                    if (done) {
                        phase = 1;
                        t = 0f;
                        trio.get(0).dir = 1;
                        trio.get(1).dir = 1;
                        trio.get(2).dir = -1;
                    } else if (t > 10f) {
                        release(trio.toArray(new Cat[0]));
                        return true;
                    }
                    return false;
                }
                t += dt;
                for (int i = 0; i < trio.size(); i++) trio.get(i).lifted = lift(i);
                if (!fired && t > 1.75f + 0.425f) {
                    fired = true;
                    for (int i = 0; i < trio.size(); i++) {
                        Cat cat = trio.get(i);
                        burst(cat.x, groundY(cat.x) - cat.lifted - cat.h * 1.6f - dp1 * 18, sparks[(i * 2) % sparks.length]);
                    }
                }
                if (t > 3.1f) {
                    release(trio.toArray(new Cat[0]));
                    return true;
                }
                return false;
            }
        }

        /** One cat crouches, flies up spinning twice and lands in a puff of dust. */
        private final class Leap extends Scene {
            final Cat cat;
            final float peak;
            int phase;

            Leap(Cat cat) {
                this.cat = cat;
                peak = Math.max(cat.h, Math.min(dp1 * 250, baseY() - cat.h * 1.7f - dp1 * 30));
                cat.busy = true;
                cat.still = true;
            }

            @Override boolean has(Cat other) { return other == cat; }

            @Override boolean update(float dt) {
                t += dt;
                if (phase == 0) {
                    float k = smooth(t / 0.5f);
                    cat.sy = 1f - 0.3f * k;
                    cat.sx = 1f / cat.sy;
                    if (t >= 0.5f) { phase = 1; t = 0f; }
                } else if (phase == 1) {
                    float u = Math.max(0f, Math.min(1f, t / 1.8f));
                    cat.lifted = 4f * peak * u * (1f - u);
                    cat.sceneRot = -cat.dir * 720f * u;
                    cat.sy = 1f + 0.12f * (float) Math.sin(u * Math.PI);
                    cat.sx = 1f / cat.sy;
                    if (t >= 1.8f) {
                        phase = 2;
                        t = 0f;
                        cat.lifted = 0f;
                        cat.sceneRot = 0f;
                        dust(cat.x, groundY(cat.x));
                    }
                } else {
                    float k = smooth(t / 0.4f);
                    cat.sy = 0.7f + 0.3f * k;
                    cat.sx = 1f / cat.sy;
                    if (t >= 0.4f) { release(cat); return true; }
                }
                return false;
            }
        }

        private void startScene() {
            List<Cat> free = new ArrayList<>();
            for (Cat cat : cats) if (!cat.busy && !cat.free() && cat.air < 0 && cat.rest <= 0) free.add(cat);
            Collections.shuffle(free, random);
            int pick = random.nextInt(4);
            if (pick <= 1) scene = free.size() >= 2 ? new Duo(free.get(0), free.get(1), random.nextFloat() * 100f < kissChance) : null;
            else if (pick == 2) scene = free.size() >= 3 ? new Salute(free) : null;
            else scene = free.isEmpty() ? null : new Leap(free.get(0));
            nextScene = scene == null ? 1.5f : 10f + random.nextFloat() * 15f;
        }

        // ---------- frame ----------

        private float lift(Cat cat) {
            float laugh = cat.laugh > 0 ? Math.abs((float) Math.sin(cat.laugh * 18f)) * cat.h * 0.06f : 0f;
            if (cat.air >= 0) {
                float u = cat.air / cat.airDur;
                return 4f * cat.airH * u * (1f - u) + laugh;
            }
            if (cat.still || cat.rest > 0) return cat.lifted + laugh;
            return Math.abs((float) Math.sin(cat.phase * Math.PI)) * cat.h * 0.12f + cat.lifted + laugh;
        }

        private void updateParts(float dt) {
            Iterator<Part> it = parts.iterator();
            while (it.hasNext()) {
                Part p = it.next();
                p.life -= dt;
                if (p.life <= 0f) { it.remove(); continue; }
                if (p.heart) {
                    p.y -= dp1 * 38 * dt;
                    p.x += (float) Math.sin(p.life * 5f) * dp1 * 12 * dt;
                } else {
                    p.vy += dp1 * 130 * dt;
                    p.x += p.vx * dt;
                    p.y += p.vy * dt;
                }
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            if (getWidth() == 0) return;
            long syncNow = android.os.SystemClock.uptimeMillis();
            if (syncNow - lastSync > 250L) {
                lastSync = syncNow;
                syncSettings();
            }
            long now = System.nanoTime();
            float dt = last == 0L ? 0f : Math.min(0.1f, (now - last) / 1e9f);
            last = now;
            clock += dt;

            if (scene != null) {
                if (scene.update(dt)) scene = null;
            } else {
                nextScene -= dt;
                if (nextScene <= 0f) startScene();
            }
            for (Cat cat : cats) {
                if (cat.flying) fly(cat, dt);
                else if (!cat.busy) live(cat, dt);
                cat.blush = Math.max(0f, cat.blush - dt * 0.25f);
                cat.laugh = Math.max(0f, cat.laugh - dt);
                cat.full = Math.max(0f, cat.full - dt);
                if (cat.sayLeft > 0) cat.sayLeft -= dt;
            }
            stroke(dt);
            treats(dt);
            updateParts(dt);

            ground.rewind();
            for (float x = 0f; x <= getWidth(); x += dp1 * 6) {
                float y = groundY(x);
                if (x == 0f) ground.moveTo(x, y); else ground.lineTo(x, y);
            }
            canvas.drawPath(ground, groundPaint);

            dirty.set(0, (int) (baseY() - amp - dp1 * 6), getWidth(), getHeight());
            List<Cat> order = new ArrayList<>(cats);
            Collections.sort(order, (a, b) -> Float.compare(a.h, b.h));
            for (Cat cat : order) drawCat(canvas, cat);
            for (Treat treat : treats) drawTreat(canvas, treat);
            for (Part p : parts) drawPart(canvas, p);
            for (Cat cat : order) if (cat.sayLeft > 0 && cat.say != null) drawWords(canvas, cat);

            // on until the screen goes: a window out of sight stops the frames by itself
            if (isShown() && getWindowVisibility() == VISIBLE) {
                box.set(dirty);
                box.union(lastDirty);
                lastDirty.set(dirty);
                postInvalidateOnAnimation(box.left, box.top, box.right, box.bottom);
            }
        }

        private void drawCat(Canvas canvas, Cat cat) {
            Bitmap bitmap = bitmapFor(cat.skin);
            if (bitmap == null) return;
            float w = cat.h * aspectOf(cat);
            float breathe = (float) Math.sin(cat.phase * 2f * Math.PI * (cat.rest > 0 || cat.still ? 0.5f : 1f));
            float plump = 1f + 0.12f * smooth(cat.full / 1.5f);
            float sy = (1f + 0.05f * breathe) * cat.sy;
            float sx = cat.sx / (1f + 0.05f * breathe) * plump;
            float cy, rot;
            if (cat.free()) {
                cy = cat.fy;
                // held, it dangles and wriggles
                rot = cat.held ? (float) Math.sin(clock * 14f) * 9f : cat.angle;
            } else {
                cy = groundY(cat.x) - lift(cat) - cat.h / 2f;
                rot = cat.lean + cat.sceneRot;
                if (!cat.still) rot += (float) Math.toDegrees(Math.atan(slope(cat.x))) + (float) Math.sin(cat.phase * 2f * Math.PI) * 3f;
                if (cat.air >= 0 && cat.spin) rot += -cat.dir * 360f * (cat.air / cat.airDur);
            }
            if (cat.laugh > 0) rot += (float) Math.sin(cat.laugh * 36f) * 7f * Math.min(1f, cat.laugh);
            canvas.save();
            canvas.translate(cat.x, cy);
            canvas.rotate(rot);
            canvas.scale(cat.dir * sx, sy);
            place.set(-w / 2, -cat.h / 2, w / 2, cat.h / 2);
            canvas.drawBitmap(bitmap, null, place, bmp);
            if (cat.blush > 0.02f) {
                // the cheeks either side of the nose, where the picture has them
                cheek.setAlpha(Math.round(150 * Math.min(1f, cat.blush)));
                float r = cat.h * 0.055f;
                float[] where = cheeks(cat.skin);
                if (where != null) {
                    cheekAt(canvas, -w / 2 + w * where[0], -cat.h / 2 + cat.h * where[2], r);
                    cheekAt(canvas, -w / 2 + w * where[1], -cat.h / 2 + cat.h * where[2], r);
                }
            }
            canvas.restore();
            int reach = (int) (Math.max(w, cat.h) * 0.8f);
            dirty.union((int) (cat.x - reach), (int) (cy - reach), (int) (cat.x + reach), (int) (cy + reach));
        }

        private void cheekAt(Canvas canvas, float x, float y, float r) {
            round.set(x - r * 1.4f, y - r, x + r * 1.4f, y + r);
            canvas.drawOval(round, cheek);
        }

        private void drawTreat(Canvas canvas, Treat treat) {
            float size = treat.to.h * 0.42f;
            canvas.save();
            canvas.translate(treat.x, treat.y);
            canvas.rotate((float) Math.sin(treat.turn) * 25f);
            canvas.scale(size, size);
            fish.setColor(0xFF7EB8E8);
            canvas.drawPath(fishShape, fish);
            fish.setColor(0xFF2B2B2B);
            canvas.drawCircle(0.28f, -0.04f, 0.045f, fish);
            canvas.restore();
            int reach = (int) size;
            dirty.union((int) treat.x - reach, (int) treat.y - reach, (int) treat.x + reach, (int) treat.y + reach);
        }

        private void drawWords(Canvas canvas, Cat cat) {
            float a = Math.min(1f, cat.sayLeft / 0.3f);
            float cy = centreY(cat) - cat.h * 0.75f - dp1 * 12;
            float width = words.measureText(cat.say) + dp1 * 16, height = dp1 * 22;
            bubble.setAlpha(Math.round(242 * a));
            words.setAlpha(Math.round(255 * a));
            round.set(cat.x - width / 2, cy - height / 2, cat.x + width / 2, cy + height / 2);
            canvas.drawRoundRect(round, height / 2, height / 2, bubble);
            canvas.drawText(cat.say, cat.x, cy + words.getTextSize() * 0.36f, words);
            dirty.union((int) round.left - 2, (int) round.top - 2, (int) round.right + 2, (int) round.bottom + 2);
        }

        private void drawPart(Canvas canvas, Part p) {
            float a = Math.max(0f, Math.min(1f, p.life / (p.max * 0.45f)));
            partPaint.setColor((p.colour & 0x00FFFFFF) | ((int) (255 * a) << 24));
            if (p.heart) {
                canvas.save();
                canvas.translate(p.x, p.y);
                canvas.scale(p.size, p.size);
                canvas.drawPath(heart, partPaint);
                canvas.restore();
            } else {
                canvas.drawCircle(p.x, p.y, p.size * (0.5f + 0.5f * a), partPaint);
            }
            int r = (int) (p.size * 2f + dp1 * 4);
            dirty.union((int) (p.x - r), (int) (p.y - r), (int) (p.x + r), (int) (p.y + r));
        }
    }
}
