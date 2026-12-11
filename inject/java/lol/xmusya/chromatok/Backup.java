package lol.xmusya.chromatok;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/**
 * A small, deliberately boring settings backup and appearance preset store.
 *
 * It is an allow-list, not a dump of SharedPreferences: account ids, badge
 * tokens, cached feeds, notification state and any future private key are not
 * something an export should ever learn about. Import is limited to a small
 * JSON document, previewed before it is applied, and writes no unknown keys.
 */
public final class Backup {

    private Backup() {}

    private static final int SCHEMA = 1;
    private static final int MOST_BYTES = 512 * 1024;
    private static final String PRESETS_PREF = "margyt_appearance_presets";
    private static final String PRESETS_KEY = "items";
    private static final int MAX_USER_PRESETS = 12;

    private static final String[] SAFE = {
            Design.KEY, CommentStyle.KEY,
            Accent.KEY, Accent.KEY_MATERIAL, "accent_custom",
            "theme_plexus", "theme_plexus_intensity",
            LikeColors.KEY, "comment_like_color",
            Margy.KEY_ENABLED, Margy.KEY_COUNTRY,
            Themes.KEY_ON, Themes.KEY_MATERIAL, Themes.KEY_TEXT,
            Themes.KEY_BACKGROUND, Themes.KEY_STRENGTH,
            Themes.KEY_GRADIENT, Themes.KEY_PRESET, Themes.KEY_AMOLED,
            Themes.KEY_TEXT + "_dark", Themes.KEY_TEXT + "_light",
            Themes.KEY_BACKGROUND + "_dark", Themes.KEY_BACKGROUND + "_light",
            Fonts.KEY, Fonts.KEY_EMOJI,
            Corners.KEY, Loading.KEY, NavBar.KEY, NavBar.KEY_KEEP,
            Md3.KEY_FEED, Md3.KEY_PROFILE, Md3.KEY_INBOX, Md3.KEY_ICONS, ChatM3.KEY, UiSound.KEY,
            Badges.KEY, "server_mode", "margy_dim",
            MotionBlur.KEY, MotionBlur.STRENGTH,
            TypingAnim.ON, TypingAnim.BLUR, TypingAnim.SLIDE, TypingAnim.SCALE,
            TypingAnim.ROTATE, TypingAnim.GHOST, TypingAnim.CURSOR, TypingAnim.SPEED, TypingAnim.CURVE,
            UiMotion.KEY_PRESS, UiMotion.KEY_FOLLOW, UiMotion.KEY_LISTS, UiMotion.KEY_STRENGTH,
            "profile_gradient_width", "profile_gradient_stop", "profile_gradient_on", "profile_gradient_start", "profile_gradient_end",
            "profile_gradient_middle", "profile_gradient_three", "profile_gradient_direction",
            "profile_nickname_bold", "profile_nickname_glow", "profile_gradient_animated",
            "profile_gradient_speed", "profile_badge_offset_x", "profile_badge_offset_y",
            "profile_badge_size", "profile_crown_offset_x", "profile_crown_offset_y",
            "profile_badge_x", "profile_badge_y", "profile_badge_zoom",
            Feed.KEY, Feed.KEY_LIVE, Feed.KEY_PHOTOS, SimpleFeed.KEY, ShareLinks.KEY,
            "rail_show_like", "rail_show_comment", "rail_show_fav", "rail_show_share",
            "streak_send_minute", "repost_btn", "repost_pos", "profile_layout", "friends_pinned",
            "message_times", "notify_messages", "notify_promos", "notify_other", "notify_no_prompts",
            "dl_quality", "frame_quality", "player_default_speed", "player_seek_step", "player_reverse_rate",
            "feed_blocked_authors", "feed_blocked_cards", Feed.KEY_STORIES, Feed.KEY_SUGGESTIONS,
            Sound.KEY, Seekbar.KEY, Dates.KEY, VideoResume.KEY, "fullscreen_on",
            Dim.KEY_ON, Dim.KEY_HOW,
            SponsorBlock.KEY_ON, SponsorBlock.KEY_SKIP, SponsorBlock.KEY_MARKS, SponsorBlock.KEY_MOBILE, SponsorBlock.KEY_SOUND,
            Download.KEY, Download.KEY_ALWAYS, Avatars.KEY, Stickers.KEY,
            Comments.KEY_COPY,
            Flags.KEY_VOICE, Flags.KEY_BANNER, Flags.KEY_SPEED_LOCK,
            Flags.KEY_COMMENT_REPOST, Flags.KEY_SELF_REPOST, Flags.KEY_NEW_PROFILE, AvatarShape.KEY, AvatarShape.SPIN_KEY,
            Screamer.KEY, Screamer.KEY_SOUND,
            TilcayoRun.KEY, TilcayoRun.SKIN_KEY, FakeLag.KEY, MaterialSlop.KEY, Avariyka.KEY, NoFeed.KEY,
            Streaks.KEY_ON, Streaks.KEY_MODE, Streaks.KEY_TEXT,
            Updater.KEY_REMIND
    };

    private static final String[] PRESET_KEYS = {
            Design.KEY, CommentStyle.KEY,
            Accent.KEY, Accent.KEY_MATERIAL, "accent_custom",
            "theme_plexus", "theme_plexus_intensity",
            LikeColors.KEY, "comment_like_color",
            Themes.KEY_ON, Themes.KEY_MATERIAL, Themes.KEY_TEXT,
            Themes.KEY_BACKGROUND, Themes.KEY_STRENGTH,
            Themes.KEY_GRADIENT, Themes.KEY_PRESET, Themes.KEY_AMOLED,
            Themes.KEY_TEXT + "_dark", Themes.KEY_TEXT + "_light",
            Themes.KEY_BACKGROUND + "_dark", Themes.KEY_BACKGROUND + "_light",
            Fonts.KEY, Fonts.KEY_EMOJI,
            Corners.KEY, Loading.KEY, NavBar.KEY, NavBar.KEY_KEEP,
            Md3.KEY_FEED, Md3.KEY_PROFILE, Md3.KEY_INBOX, Md3.KEY_ICONS, ChatM3.KEY,
            Badges.KEY, "server_mode", "margy_dim",
            MotionBlur.KEY, MotionBlur.STRENGTH,
            TypingAnim.ON, TypingAnim.BLUR, TypingAnim.SLIDE, TypingAnim.SCALE,
            TypingAnim.ROTATE, TypingAnim.GHOST, TypingAnim.CURSOR, TypingAnim.SPEED, TypingAnim.CURVE,
            UiMotion.KEY_PRESS, UiMotion.KEY_FOLLOW, UiMotion.KEY_LISTS, UiMotion.KEY_STRENGTH,
            AvatarShape.KEY, AvatarShape.SPIN_KEY,
            "profile_gradient_width", "profile_gradient_stop", "profile_gradient_on", "profile_gradient_start", "profile_gradient_end",
            "profile_gradient_middle", "profile_gradient_three", "profile_gradient_direction",
            "profile_nickname_bold", "profile_nickname_glow", "profile_gradient_animated", "profile_gradient_speed"
    };

    static String[] settingKeys() { return SAFE.clone(); }

    public static final class Review {
        final android.os.Bundle values;
        final String error;

        Review(android.os.Bundle values, String error) {
            this.values = values;
            this.error = error;
        }

        public boolean fits() { return error == null; }
        public int count() { return values == null ? 0 : values.size(); }
        public String error() { return error; }
    }

    /** A named appearance preset that can be shared or switched in one tap. */
    public static final class Preset {
        public final String id;
        public final String name;
        public final boolean builtIn;
        final org.json.JSONObject settings;

        Preset(String id, String name, boolean builtIn, org.json.JSONObject settings) {
            this.id = id;
            this.name = name;
            this.builtIn = builtIn;
            this.settings = settings;
        }

        public int count() { return settings == null ? 0 : settings.length(); }
    }

    private static org.json.JSONObject buildRoot(Context context, String[] keys) throws org.json.JSONException {
        SharedPreferences prefs = context.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE);
        java.util.Map<String, ?> all = prefs.getAll();
        java.util.Map<String, ?> appearance = AccountAppearance.prefs(context).getAll();
        org.json.JSONObject settings = new org.json.JSONObject();
        for (String key : keys) {
            Object value = AccountAppearance.appearanceKey(key) ? appearance.get(key) : all.get(key);
            if (value instanceof Boolean || value instanceof Integer || value instanceof Long
                    || value instanceof Float || value instanceof String) {
                settings.put(key, value);
            }
        }
        org.json.JSONObject root = new org.json.JSONObject();
        root.put("schema", SCHEMA);
        root.put("settings", settings);
        return root;
    }

    public static boolean write(Context context, Uri where) {
        if (context == null || where == null) return false;
        try {
            byte[] raw = buildRoot(context, SAFE).toString(2).getBytes("UTF-8");
            java.io.OutputStream out = context.getContentResolver().openOutputStream(where, "w");
            if (out == null) return false;
            try {
                out.write(raw);
                out.flush();
            } finally {
                out.close();
            }
            return true;
        } catch (Throwable error) {
            Diary.note("backup export: " + error);
            return false;
        }
    }

    /** Compact JSON text for clipboard sharing, using the same allow-list as file export. */
    public static String exportText(Context context) {
        if (context == null) return null;
        try {
            return buildRoot(context, SAFE).toString();
        } catch (Throwable error) {
            Diary.note("backup export text: " + error);
            return null;
        }
    }

    /** Reads and validates a file without changing a single preference. */
    public static Review review(Context context, Uri source) {
        if (context == null || source == null) return new Review(null, "no file");
        try {
            java.io.InputStream in = context.getContentResolver().openInputStream(source);
            if (in == null) return new Review(null, "cannot read file");
            byte[] raw;
            try {
                raw = readSmall(in);
            } finally {
                in.close();
            }
            return reviewText(context, new String(raw, "UTF-8"));
        } catch (Throwable error) {
            Diary.note("backup import: " + error);
            return new Review(null, "invalid backup");
        }
    }

    /** Validates a JSON backup string without touching any preference. */
    public static Review reviewText(Context context, String raw) {
        if (context == null || raw == null || raw.trim().isEmpty()) return new Review(null, "no text");
        try {
            byte[] bytes = raw.getBytes("UTF-8");
            if (bytes.length > MOST_BYTES) return new Review(null, "backup too large");
            org.json.JSONObject root = new org.json.JSONObject(raw);
            if (root.optInt("schema", -1) != SCHEMA) return new Review(null, "unsupported backup");
            org.json.JSONObject settings = root.optJSONObject("settings");
            return reviewSettings(settings);
        } catch (Throwable error) {
            Diary.note("backup import text: " + error);
            return new Review(null, "invalid backup");
        }
    }

    private static boolean isBooleanKey(String key) {
        return key.startsWith("rail_") || key.startsWith("notify_") || key.startsWith("sb_")
                || key.startsWith("md3_") || key.startsWith("fx_press") || key.equals(UiMotion.KEY_FOLLOW)
                || key.equals(UiMotion.KEY_LISTS) || key.equals("repost_btn") || key.equals("message_times")
                || key.equals(Feed.KEY_STORIES) || key.equals(Feed.KEY_SUGGESTIONS)
                || key.equals(Accent.KEY_MATERIAL) || key.equals(Themes.KEY_GRADIENT) || key.equals(Themes.KEY_AMOLED)
                || key.equals(Corners.KEY) || key.equals(Loading.KEY) || key.equals(NavBar.KEY) || key.equals(NavBar.KEY_KEEP)
                || key.equals(ChatM3.KEY) || key.equals(UiSound.KEY) || key.equals(Badges.KEY)
                || key.equals(MotionBlur.KEY) || key.equals(ShareLinks.KEY) || key.equals(SimpleFeed.KEY)
                || key.equals(VideoResume.KEY) || key.equals("fullscreen_on")
                || key.equals(TilcayoRun.KEY) || key.equals(FakeLag.KEY) || key.equals(MaterialSlop.KEY)
                || key.equals(Avariyka.KEY) || key.equals(NoFeed.KEY)
                || key.equals(TypingAnim.ON) || key.equals(TypingAnim.BLUR) || key.equals(TypingAnim.SLIDE)
                || key.equals(TypingAnim.SCALE) || key.equals(TypingAnim.ROTATE) || key.equals(TypingAnim.GHOST)
                || key.equals(TypingAnim.CURSOR);
    }

    private static Review reviewSettings(org.json.JSONObject settings) throws org.json.JSONException {
        if (settings == null) return new Review(null, "settings missing");
        android.os.Bundle clean = new android.os.Bundle();
        for (String key : SAFE) {
            if (!settings.has(key) || settings.isNull(key)) continue;
            Object value = settings.get(key);
            if (key.equals(Design.KEY) && (!(value instanceof String) || !Design.valid((String) value))) {
                return new Review(null, "invalid interface style");
            }
            if (isBooleanKey(key)) {
                if (!(value instanceof Boolean)) return new Review(null, "invalid boolean: " + key);
            }
            if (key.equals("server_mode")) {
                Integer n = parseServerMode(value);
                if (n == null) return new Review(null, "invalid number: " + key);
                clean.putInt(key, n);
                continue;
            }
            if (key.equals("margy_dim")) {
                if (!(value instanceof Number)) return new Review(null, "invalid float: " + key);
                float dim = ((Number) value).floatValue();
                if (Float.isNaN(dim) || Float.isInfinite(dim) || dim < 0.50f || dim > 1.01f) {
                    return new Review(null, "invalid dim: " + key);
                }
                clean.putFloat(key, dim);
                continue;
            }
            if (key.equals("streak_send_minute")) {
                Integer n = wholeInRange(value, -1, 1439);
                if (n == null) return new Review(null, "invalid schedule");
                clean.putInt(key, n);
                continue;
            }
            if (key.equals("player_default_speed") || key.equals("player_reverse_rate")) {
                if (!(value instanceof Number) || !PlayerTools.validSpeed(((Number) value).floatValue())) {
                    return new Review(null, "invalid speed: " + key);
                }
                clean.putFloat(key, ((Number) value).floatValue());
                continue;
            }
            if (key.equals("dl_quality") || key.equals("frame_quality") || key.equals("player_seek_step")
                    || key.equals("repost_pos") || key.equals("profile_layout")) {
                Integer n = wholeInRange(value, 0, 1080);
                if (n == null) return new Review(null, "invalid number: " + key);
                clean.putInt(key, n);
                continue;
            }
            if (key.equals(MotionBlur.STRENGTH)) {
                Integer n = wholeInRange(value, 0, 100);
                if (n == null) return new Review(null, "invalid number: " + key);
                clean.putInt(key, n);
                continue;
            }
            if (key.equals(TypingAnim.SPEED) || key.equals(UiMotion.KEY_STRENGTH)) {
                Integer n = wholeInRange(value, 0, 2);
                if (n == null) return new Review(null, "invalid number: " + key);
                clean.putInt(key, n);
                continue;
            }
            if (key.equals(TypingAnim.CURVE)) {
                Integer n = wholeInRange(value, 0, 3);
                if (n == null) return new Review(null, "invalid number: " + key);
                clean.putInt(key, n);
                continue;
            }
            if (key.equals(Themes.KEY_PRESET)) {
                Integer n = wholeInRange(value, -1, 16);
                if (n == null) return new Review(null, "invalid number: " + key);
                clean.putInt(key, n);
                continue;
            }
            if (key.equals(TilcayoRun.SKIN_KEY)) {
                if (!(value instanceof String) || ((String) value).length() > 32) {
                    return new Review(null, "invalid skin: " + key);
                }
            }
            if (key.equals("friends_pinned") || key.startsWith("feed_blocked_")) {
                if (!(value instanceof String) || ((String) value).length() > (key.equals("friends_pinned") ? 4096 : 16384)) {
                    return new Review(null, "invalid list: " + key);
                }
            }
            if (value instanceof Boolean) clean.putBoolean(key, ((Boolean) value).booleanValue());
            else if (value instanceof Integer) clean.putInt(key, ((Integer) value).intValue());
            else if (value instanceof Long) clean.putLong(key, ((Long) value).longValue());
            else if (value instanceof Double) clean.putFloat(key, ((Double) value).floatValue());
            else if (value instanceof Float) clean.putFloat(key, ((Float) value).floatValue());
            else if (value instanceof String) clean.putString(key, (String) value);
        }
        return new Review(clean, null);
    }

    private static Integer parseServerMode(Object value) {
        if (value instanceof String) {
            String v = ((String) value).trim().toLowerCase(java.util.Locale.ROOT);
            if ("both".equals(v) || "0".equals(v)) return Badges.BOTH;
            if ("chromatok".equals(v) || "chroma".equals(v) || "1".equals(v)) return Badges.CHROMATOK;
            if ("margyt".equals(v) || "margy".equals(v) || "2".equals(v)) return Badges.MARGYT;
            return null;
        }
        return wholeInRange(value, Badges.BOTH, Badges.MARGYT);
    }

    private static Integer wholeInRange(Object value, int min, int max) {
        if (!(value instanceof Number)) return null;
        double n = ((Number) value).doubleValue();
        if (Double.isNaN(n) || Double.isInfinite(n) || n != Math.rint(n) || n < min || n > max) return null;
        return (int) n;
    }

    /** Applies the exact preview the person already approved. */
    public static boolean apply(Context context, Review review) {
        if (context == null || review == null || !review.fits()) return false;
        try {
            SharedPreferences.Editor global = context.getSharedPreferences(
                    Margy.PREFS, Context.MODE_PRIVATE).edit();
            SharedPreferences.Editor appearance = AccountAppearance.prefs(context).edit();
            for (String key : review.values.keySet()) {
                SharedPreferences.Editor edit = AccountAppearance.appearanceKey(key) ? appearance : global;
                Object value = review.values.get(key);
                if (value instanceof Boolean) edit.putBoolean(key, ((Boolean) value).booleanValue());
                else if (value instanceof Integer) edit.putInt(key, ((Integer) value).intValue());
                else if (value instanceof Long) edit.putLong(key, ((Long) value).longValue());
                else if (value instanceof Float) edit.putFloat(key, ((Float) value).floatValue());
                else if (value instanceof String) edit.putString(key, (String) value);
            }
            global.apply();
            appearance.apply();
            reloadAll();
            return true;
        } catch (Throwable error) {
            Diary.note("backup apply: " + error);
            return false;
        }
    }

    private static void reloadAll() {
        AppearanceColors.reload();
        Design.reload();
        Accent.reload();
        Badges.reloadSettings();
        Corners.reloadSettings();
        Loading.reloadSettings();
        NavBar.reloadSettings();
        FeedRail.reloadSettings();
        AvatarShape.reloadSettings();
        Feed.reloadSettings();
        FeedBlacklist.reload();
        SimpleFeed.reloadSettings();
        NoFeed.reloadSettings();
        MotionBlur.reloadSettings();
        PlayerTools.accountChanged();
        ProfileLayout.reload();
        MessageTimes.reload();
        ModNotifications.reload();
        Repost.reload();
        Dim.reloadSettings();
        Sound.reloadSettings();
        Seekbar.reloadSettings();
        Dates.reloadSettings();
        Download.reloadSettings();
        Avatars.reloadSettings();
        Stickers.reloadSettings();
        Themes.forget();
        Fonts.reload();
        LikeColors.reload();
    }

    // -------------------------------------------------------------- appearance presets

    /** Built-in presets plus user-saved presets stored in a separate small preference file. */
    public static java.util.List<Preset> listPresets(Context context) {
        java.util.List<Preset> list = new java.util.ArrayList<>();
        addBuiltInPresets(list);
        if (context == null) return list;
        try {
            String raw = context.getSharedPreferences(PRESETS_PREF, Context.MODE_PRIVATE)
                    .getString(PRESETS_KEY, null);
            if (raw != null && !raw.isEmpty()) {
                org.json.JSONArray arr = new org.json.JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject item = arr.optJSONObject(i);
                    if (item == null) continue;
                    String id = item.optString("id", "");
                    String name = item.optString("name", "");
                    org.json.JSONObject settings = item.optJSONObject("settings");
                    if (!id.isEmpty() && !name.isEmpty() && settings != null) {
                        list.add(new Preset(id, name, false, settings));
                    }
                }
            }
        } catch (Throwable error) {
            Diary.note("presets read: " + error);
        }
        return list;
    }

    private static void addBuiltInPresets(java.util.List<Preset> out) {
        try {
            out.add(new Preset("builtin_chroma_mint", "Chroma Mint", true, new org.json.JSONObject()
                    .put(Design.KEY, "md3")
                    .put(Accent.KEY, Baked.ACCENT)
                    .put(Accent.KEY_MATERIAL, false)
                    .put(Themes.KEY_ON, false)
                    .put(Themes.KEY_AMOLED, false)
                    .put(Md3.KEY_FEED, true)
                    .put(Md3.KEY_PROFILE, true)
                    .put(Md3.KEY_INBOX, true)
                    .put(Corners.KEY, true)
                    .put("server_mode", Badges.BOTH)
                    .put("margy_dim", 0.85f)));
            out.add(new Preset("builtin_liquid_glass", "Liquid Glass", true, new org.json.JSONObject()
                    .put(Design.KEY, "glass")
                    .put(Themes.KEY_ON, false)
                    .put(Themes.KEY_AMOLED, false)
                    .put(NavBar.KEY, true)
                    .put(Corners.KEY, true)
                    .put(UiMotion.KEY_PRESS, true)
                    .put(UiMotion.KEY_FOLLOW, true)));
            out.add(new Preset("builtin_amoled_pure", "AMOLED Pure", true, new org.json.JSONObject()
                    .put(Design.KEY, "md3")
                    .put(Themes.KEY_ON, true)
                    .put(Themes.KEY_AMOLED, true)
                    .put(Themes.KEY_MATERIAL, false)
                    .put(Themes.KEY_BACKGROUND, 0xFF000000)
                    .put(Themes.KEY_TEXT, 0xFFFFFFFF)
                    .put(Themes.KEY_STRENGTH, 100)));
            out.add(new Preset("builtin_acrylic_fluent", "Acrylic Fluent", true, new org.json.JSONObject()
                    .put(Design.KEY, "fluent")
                    .put(Themes.KEY_ON, false)
                    .put(Themes.KEY_AMOLED, false)
                    .put(MotionBlur.KEY, true)
                    .put(MotionBlur.STRENGTH, 50)
                    .put(TypingAnim.ON, true)
                    .put(TypingAnim.BLUR, true)
                    .put(TypingAnim.CURSOR, true)));
        } catch (org.json.JSONException ignored) {
        }
    }

    /** Captures current appearance keys as a reusable local preset. */
    public static Preset savePreset(Context context, String rawName) {
        if (context == null || rawName == null) return null;
        String name = rawName.trim();
        if (name.isEmpty()) return null;
        if (name.length() > 40) name = name.substring(0, 40);
        try {
            org.json.JSONObject root = buildRoot(context, PRESET_KEYS);
            org.json.JSONObject settings = root.getJSONObject("settings");
            String id = "user_" + System.currentTimeMillis();
            SharedPreferences store = context.getSharedPreferences(PRESETS_PREF, Context.MODE_PRIVATE);
            org.json.JSONArray existing = new org.json.JSONArray(store.getString(PRESETS_KEY, "[]"));
            org.json.JSONArray updated = new org.json.JSONArray();
            org.json.JSONObject entry = new org.json.JSONObject()
                    .put("id", id)
                    .put("name", name)
                    .put("settings", settings);
            updated.put(entry);
            for (int i = 0; i < existing.length() && updated.length() < MAX_USER_PRESETS; i++) {
                org.json.JSONObject old = existing.optJSONObject(i);
                if (old == null || name.equalsIgnoreCase(old.optString("name", ""))) continue;
                updated.put(old);
            }
            store.edit().putString(PRESETS_KEY, updated.toString()).apply();
            return new Preset(id, name, false, settings);
        } catch (Throwable error) {
            Diary.note("preset save: " + error);
            return null;
        }
    }

    /** Validates and applies a saved or built-in preset. */
    public static boolean applyPreset(Context context, Preset preset) {
        if (context == null || preset == null || preset.settings == null) return false;
        try {
            Review review = reviewSettings(preset.settings);
            return review.fits() && apply(context, review);
        } catch (Throwable error) {
            Diary.note("preset apply: " + error);
            return false;
        }
    }

    /** Removes a user preset by id; built-in presets are never removed. */
    public static boolean deletePreset(Context context, String id) {
        if (context == null || id == null || id.startsWith("builtin_")) return false;
        try {
            SharedPreferences store = context.getSharedPreferences(PRESETS_PREF, Context.MODE_PRIVATE);
            String raw = store.getString(PRESETS_KEY, null);
            if (raw == null || raw.isEmpty()) return false;
            org.json.JSONArray existing = new org.json.JSONArray(raw);
            org.json.JSONArray kept = new org.json.JSONArray();
            boolean removed = false;
            for (int i = 0; i < existing.length(); i++) {
                org.json.JSONObject item = existing.optJSONObject(i);
                if (item == null) continue;
                if (id.equals(item.optString("id", ""))) removed = true;
                else kept.put(item);
            }
            if (removed) store.edit().putString(PRESETS_KEY, kept.toString()).apply();
            return removed;
        } catch (Throwable error) {
            Diary.note("preset delete: " + error);
            return false;
        }
    }

    /** Clear one visibly named group, never a hidden preference or account data. */
    public static void reset(Context context, int group) {
        if (context == null) return;
        String[] keys;
        if (group == 1) keys = new String[] {
                Design.KEY, CommentStyle.KEY,
                Accent.KEY, Accent.KEY_MATERIAL, "accent_custom",
                "theme_plexus", "theme_plexus_intensity", LikeColors.KEY, "comment_like_color",
                Themes.KEY_ON, Themes.KEY_MATERIAL, Themes.KEY_TEXT, Themes.KEY_BACKGROUND, Themes.KEY_STRENGTH,
                Themes.KEY_GRADIENT, Themes.KEY_PRESET, Themes.KEY_AMOLED,
                Themes.KEY_TEXT + "_dark", Themes.KEY_TEXT + "_light",
                Themes.KEY_BACKGROUND + "_dark", Themes.KEY_BACKGROUND + "_light",
                Fonts.KEY, Fonts.KEY_EMOJI,
                Corners.KEY, Loading.KEY, NavBar.KEY, NavBar.KEY_KEEP,
                Md3.KEY_FEED, Md3.KEY_PROFILE, Md3.KEY_INBOX, Md3.KEY_ICONS, ChatM3.KEY, UiSound.KEY,
                Badges.KEY, "server_mode", "margy_dim",
                MotionBlur.KEY, MotionBlur.STRENGTH,
                TypingAnim.ON, TypingAnim.BLUR, TypingAnim.SLIDE, TypingAnim.SCALE,
                TypingAnim.ROTATE, TypingAnim.GHOST, TypingAnim.CURSOR, TypingAnim.SPEED, TypingAnim.CURVE,
                UiMotion.KEY_PRESS, UiMotion.KEY_FOLLOW, UiMotion.KEY_LISTS, UiMotion.KEY_STRENGTH,
                Flags.KEY_NEW_PROFILE, AvatarShape.KEY, AvatarShape.SPIN_KEY,
                "profile_layout"
        };
        else if (group == 2) keys = new String[] {
                Sound.KEY, Seekbar.KEY, Dates.KEY, Dim.KEY_ON, Dim.KEY_HOW, VideoResume.KEY, "fullscreen_on",
                "message_times", "friends_pinned", "dl_quality", "frame_quality",
                "player_default_speed", "player_seek_step", "player_reverse_rate",
                SponsorBlock.KEY_ON, SponsorBlock.KEY_SKIP, SponsorBlock.KEY_MARKS, SponsorBlock.KEY_MOBILE, SponsorBlock.KEY_SOUND,
                Download.KEY, Download.KEY_ALWAYS, Avatars.KEY,
                Stickers.KEY, Comments.KEY_COPY, Streaks.KEY_ON, Streaks.KEY_MODE, Streaks.KEY_TEXT
        };
        else if (group == 3) keys = new String[] {
                Feed.KEY, Feed.KEY_LIVE, Feed.KEY_PHOTOS, SimpleFeed.KEY, ShareLinks.KEY,
                Flags.KEY_VOICE, Flags.KEY_BANNER, Flags.KEY_SPEED_LOCK, Flags.KEY_COMMENT_REPOST, Flags.KEY_SELF_REPOST,
                "rail_show_like", "rail_show_comment", "rail_show_fav", "rail_show_share",
                "streak_send_minute", "repost_btn", "repost_pos",
                "notify_messages", "notify_promos", "notify_other", "notify_no_prompts",
                "feed_blocked_authors", "feed_blocked_cards", Feed.KEY_STORIES, Feed.KEY_SUGGESTIONS,
                TilcayoRun.KEY, TilcayoRun.SKIN_KEY, FakeLag.KEY, MaterialSlop.KEY, Avariyka.KEY, NoFeed.KEY,
                Margy.KEY_ENABLED, Margy.KEY_COUNTRY, Updater.KEY_REMIND
        };
        else keys = SAFE;
        SharedPreferences.Editor edit = context.getSharedPreferences(
                Margy.PREFS, Context.MODE_PRIVATE).edit();
        SharedPreferences.Editor appearance = AccountAppearance.prefs(context).edit();
        for (String key : keys) (AccountAppearance.appearanceKey(key) ? appearance : edit).remove(key);
        appearance.apply();
        edit.apply();
        reloadAll();
    }

    private static byte[] readSmall(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (out.size() + read > MOST_BYTES) throw new java.io.IOException("backup too large");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }
}
