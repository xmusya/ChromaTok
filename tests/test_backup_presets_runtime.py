"""Backup allow-list coverage, validation, clipboard text round-trip, and presets runtime test."""
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]


JSON_ARRAY = r'''package org.json;
import java.util.*;
public class JSONArray {
 public final List<Object> list = new ArrayList<>();
 public JSONArray() {}
 public JSONArray(String s) throws JSONException {
  int[] p = {0};
  skipWs(s, p);
  if (p[0] >= s.length() || s.charAt(p[0]) != '[') throw new JSONException("array");
  p[0]++;
  skipWs(s, p);
  if (p[0] < s.length() && s.charAt(p[0]) == ']') { p[0]++; return; }
  while (p[0] < s.length()) {
   list.add(JSONObject.readVal(s, p));
   skipWs(s, p);
   if (p[0] < s.length() && s.charAt(p[0]) == ',') { p[0]++; continue; }
   if (p[0] < s.length() && s.charAt(p[0]) == ']') { p[0]++; return; }
   throw new JSONException("array sep at " + p[0]);
  }
 }
 static void skipWs(String s, int[] p) { while (p[0] < s.length() && Character.isWhitespace(s.charAt(p[0]))) p[0]++; }
 public int length() { return list.size(); }
 public JSONArray put(Object v) { list.add(v); return this; }
 public JSONObject optJSONObject(int i) { Object v = i >= 0 && i < list.size() ? list.get(i) : null; return v instanceof JSONObject ? (JSONObject) v : null; }
 public String toString() {
  StringBuilder sb = new StringBuilder("[");
  for (int i = 0; i < list.size(); i++) {
   if (i > 0) sb.append(',');
   sb.append(JSONObject.encodeVal(list.get(i)));
  }
  return sb.append(']').toString();
 }
}'''

JSON_OBJECT = r'''package org.json;
import java.util.*;
public class JSONObject {
 public final Map<String, Object> map = new LinkedHashMap<>();
 public JSONObject() {}
 public JSONObject(String s) throws JSONException {
  int[] p = {0};
  JSONArray.skipWs(s, p);
  if (p[0] >= s.length() || s.charAt(p[0]) != '{') throw new JSONException("obj");
  p[0]++;
  JSONArray.skipWs(s, p);
  if (p[0] < s.length() && s.charAt(p[0]) == '}') { p[0]++; return; }
  while (p[0] < s.length()) {
   JSONArray.skipWs(s, p);
   String k = readStr(s, p);
   JSONArray.skipWs(s, p);
   if (p[0] >= s.length() || s.charAt(p[0]) != ':') throw new JSONException("colon");
   p[0]++;
   map.put(k, readVal(s, p));
   JSONArray.skipWs(s, p);
   if (p[0] < s.length() && s.charAt(p[0]) == ',') { p[0]++; continue; }
   if (p[0] < s.length() && s.charAt(p[0]) == '}') { p[0]++; return; }
   throw new JSONException("obj sep at " + p[0]);
  }
 }
 static Object readVal(String s, int[] p) throws JSONException {
  JSONArray.skipWs(s, p);
  if (p[0] >= s.length()) throw new JSONException("eof");
  char c = s.charAt(p[0]);
  if (c == '"') return readStr(s, p);
  if (c == '{') {
   JSONObject o = new JSONObject(s.substring(p[0]));
   p[0] = advanceObj(s, p[0]);
   return o;
  }
  if (c == '[') {
   JSONArray a = new JSONArray(s.substring(p[0]));
   p[0] = advanceArr(s, p[0]);
   return a;
  }
  if (s.startsWith("true", p[0])) { p[0] += 4; return Boolean.TRUE; }
  if (s.startsWith("false", p[0])) { p[0] += 5; return Boolean.FALSE; }
  if (s.startsWith("null", p[0])) { p[0] += 4; return null; }
  int start = p[0];
  while (p[0] < s.length() && "0123456789.-+eE".indexOf(s.charAt(p[0])) >= 0) p[0]++;
  String num = s.substring(start, p[0]);
  if (num.indexOf('.') >= 0 || num.indexOf('e') >= 0 || num.indexOf('E') >= 0) return Double.valueOf(num);
  long lv = Long.parseLong(num);
  if (lv >= Integer.MIN_VALUE && lv <= Integer.MAX_VALUE) return Integer.valueOf((int) lv);
  return Long.valueOf(lv);
 }
 static int advanceObj(String s, int i) {
  int d = 0; boolean q = false, esc = false;
  for (; i < s.length(); i++) {
   char c = s.charAt(i);
   if (esc) { esc = false; continue; }
   if (c == '\\' && q) { esc = true; continue; }
   if (c == '"') { q = !q; continue; }
   if (q) continue;
   if (c == '{') d++;
   else if (c == '}') { d--; if (d == 0) return i + 1; }
  }
  return i;
 }
 static int advanceArr(String s, int i) {
  int d = 0; boolean q = false, esc = false;
  for (; i < s.length(); i++) {
   char c = s.charAt(i);
   if (esc) { esc = false; continue; }
   if (c == '\\' && q) { esc = true; continue; }
   if (c == '"') { q = !q; continue; }
   if (q) continue;
   if (c == '[') d++;
   else if (c == ']') { d--; if (d == 0) return i + 1; }
  }
  return i;
 }
 static String readStr(String s, int[] p) throws JSONException {
  if (s.charAt(p[0]) != '"') throw new JSONException("str");
  p[0]++;
  StringBuilder sb = new StringBuilder();
  while (p[0] < s.length()) {
   char c = s.charAt(p[0]++);
   if (c == '"') return sb.toString();
   if (c == '\\' && p[0] < s.length()) {
    char n = s.charAt(p[0]++);
    sb.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
   } else sb.append(c);
  }
  throw new JSONException("unterminated");
 }
 public boolean has(String k) { return map.containsKey(k); }
 public boolean isNull(String k) { return !map.containsKey(k) || map.get(k) == null; }
 public Object get(String k) throws JSONException { if (!map.containsKey(k)) throw new JSONException(k); return map.get(k); }
 public int optInt(String k, int d) { Object v = map.get(k); return v instanceof Number ? ((Number) v).intValue() : d; }
 public String optString(String k, String d) { Object v = map.get(k); return v == null ? d : String.valueOf(v); }
 public JSONObject optJSONObject(String k) { Object v = map.get(k); return v instanceof JSONObject ? (JSONObject) v : null; }
 public JSONObject getJSONObject(String k) throws JSONException { JSONObject o = optJSONObject(k); if (o == null) throw new JSONException(k); return o; }
 public JSONObject put(String k, Object v) throws JSONException { map.put(k, v); return this; }
 public JSONObject put(String k, int v) throws JSONException { map.put(k, Integer.valueOf(v)); return this; }
 public JSONObject put(String k, double v) throws JSONException { map.put(k, Double.valueOf(v)); return this; }
 public JSONObject put(String k, boolean v) throws JSONException { map.put(k, Boolean.valueOf(v)); return this; }
 public int length() { return map.size(); }
 public String toString(int indent) { return toString(); }
 static String encodeVal(Object v) {
  if (v == null) return "null";
  if (v instanceof Boolean || v instanceof Number || v instanceof JSONObject || v instanceof JSONArray) return String.valueOf(v);
  String s = String.valueOf(v).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t");
  return "\"" + s + "\"";
 }
 public String toString() {
  StringBuilder sb = new StringBuilder("{");
  boolean first = true;
  for (Map.Entry<String, Object> e : map.entrySet()) {
   if (!first) sb.append(',');
   first = false;
   sb.append(encodeVal(e.getKey())).append(':').append(encodeVal(e.getValue()));
  }
  return sb.append('}').toString();
 }
}'''

HARNESS = r'''package lol.xmusya.chromatok;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.*;

public class BackupPresetsTest {
 public static void main(String[] args) throws Exception {
  Context ctx = new Context();
  ctx.filesDir = File.createTempFile("ct_backup", "");
  ctx.filesDir.delete();
  ctx.filesDir.mkdirs();
  Margy.ctx = ctx;

  SharedPreferences global = ctx.getSharedPreferences(Margy.PREFS, Context.MODE_PRIVATE);
  SharedPreferences app = AccountAppearance.prefs(ctx);

  global.edit()
    .putInt("server_mode", Badges.MARGYT)
    .putFloat("margy_dim", 0.55f)
    .putBoolean(MotionBlur.KEY, true)
    .putInt(MotionBlur.STRENGTH, 75)
    .putBoolean(TypingAnim.ON, true)
    .putInt(TypingAnim.SPEED, 2)
    .putBoolean(NoFeed.KEY, true)
    .putBoolean(ShareLinks.KEY, false)
    .putBoolean(TilcayoRun.KEY, true)
    .putString(TilcayoRun.SKIN_KEY, "kuzya")
    .apply();
  app.edit()
    .putBoolean(Accent.KEY_MATERIAL, false)
    .putBoolean(SponsorBlock.KEY_ON, true)
    .putBoolean(SponsorBlock.KEY_MOBILE, true)
    .apply();

  String exported = Backup.exportText(ctx);
  if (exported == null || !exported.contains("server_mode") || !exported.contains("sb_mobile")) {
   throw new AssertionError("missing keys in exportText: " + exported);
  }

  if (Backup.reviewText(ctx, "{\"schema\":1,\"settings\":{\"server_mode\":9}}").fits())
   throw new AssertionError("server_mode out of range must fail");
  Backup.Review strMode = Backup.reviewText(ctx, "{\"schema\":1,\"settings\":{\"server_mode\":\"margyt\"}}");
  if (!strMode.fits() || !Integer.valueOf(Badges.MARGYT).equals(strMode.values.get("server_mode")))
   throw new AssertionError("string server_mode must parse to MARGYT");
  if (Backup.reviewText(ctx, "{\"schema\":1,\"settings\":{\"margy_dim\":0.2}}").fits())
   throw new AssertionError("margy_dim out of range must fail");
  if (Backup.reviewText(ctx, "{\"schema\":1,\"settings\":{\"motion_blur_strength\":150}}").fits())
   throw new AssertionError("motion_blur_strength out of range must fail");

  Backup.Preset saved = Backup.savePreset(ctx, "Kuzya Neon");
  if (saved == null || saved.builtIn || saved.count() < 5)
   throw new AssertionError("savePreset failed");

  Backup.reset(ctx, 4);
  if (global.contains("server_mode") || app.contains(Accent.KEY_MATERIAL) || app.contains(SponsorBlock.KEY_ON))
   throw new AssertionError("reset did not clear all keys");

  Backup.Review rev = Backup.reviewText(ctx, exported);
  if (!rev.fits()) throw new AssertionError("reviewText failed: " + rev.error());
  if (!Backup.apply(ctx, rev)) throw new AssertionError("apply failed");

  if (global.getInt("server_mode", -1) != Badges.MARGYT) throw new AssertionError("server_mode lost");
  if (Math.abs(global.getFloat("margy_dim", 0f) - 0.55f) > 0.01f) throw new AssertionError("margy_dim lost");
  if (!"kuzya".equals(global.getString(TilcayoRun.SKIN_KEY, ""))) throw new AssertionError("skin lost");
  if (!app.getBoolean(SponsorBlock.KEY_MOBILE, false)) throw new AssertionError("sb_mobile must route to AccountAppearance");
  if (global.contains(SponsorBlock.KEY_MOBILE)) throw new AssertionError("sb_mobile leaked to global prefs");
  if (app.getBoolean(Accent.KEY_MATERIAL, true)) throw new AssertionError("accent_material lost");

  List<Backup.Preset> presets = Backup.listPresets(ctx);
  Backup.Preset amoled = null;
  for (Backup.Preset p : presets) if ("builtin_amoled_pure".equals(p.id)) amoled = p;
  if (amoled == null || !Backup.applyPreset(ctx, amoled))
   throw new AssertionError("amoled preset apply failed");
  if (!app.getBoolean(Themes.KEY_AMOLED, false) || app.getInt(Themes.KEY_BACKGROUND, 0) != 0xFF000000)
   throw new AssertionError("amoled preset values missing");

  if (!Backup.applyPreset(ctx, saved)) throw new AssertionError("saved preset apply failed");
  if (global.getInt("server_mode", -1) != Badges.MARGYT) throw new AssertionError("saved preset did not restore server_mode");
  if (Backup.deletePreset(ctx, "builtin_amoled_pure")) throw new AssertionError("built-in preset deleted");
  if (!Backup.deletePreset(ctx, saved.id)) throw new AssertionError("user preset delete failed");
  System.out.println("BACKUP_PRESETS_OK");
 }
}'''


def build_sources():
    backup_src = (ROOT / 'inject/java/lol/xmusya/chromatok/Backup.java').read_text(encoding='utf-8')
    acc_src = (ROOT / 'inject/java/lol/xmusya/chromatok/AccountAppearance.java').read_text(encoding='utf-8')
    return {
        'lol/xmusya/chromatok/Backup.java': backup_src,
        'lol/xmusya/chromatok/AccountAppearance.java': acc_src,
        'android/net/Uri.java': 'package android.net;public class Uri{}',
        'android/content/ContentResolver.java': 'package android.content;import java.io.*;import android.net.Uri;public class ContentResolver{public InputStream openInputStream(Uri u){return null;}public OutputStream openOutputStream(Uri u,String m){return null;}}',
        'android/content/Context.java': '''package android.content;
import java.io.File;import java.util.*;
public class Context {
 public static final int MODE_PRIVATE=0;
 public File filesDir;
 public Map<String,SharedPreferences> prefsMap=new HashMap<>();
 public Context getApplicationContext(){return this;}
 public File getFilesDir(){return filesDir;}
 public ContentResolver getContentResolver(){return new ContentResolver();}
 public SharedPreferences getSharedPreferences(String n,int m){return prefsMap.computeIfAbsent(n,k->new SharedPreferences());}
}''',
        'android/content/SharedPreferences.java': '''package android.content;
import java.util.*;
public class SharedPreferences {
 public final Map<String,Object> data=new HashMap<>();
 public Map<String,?> getAll(){return new HashMap<>(data);}
 public boolean contains(String k){return data.containsKey(k);}
 public String getString(String k,String d){Object v=data.get(k);return v instanceof String?(String)v:d;}
 public int getInt(String k,int d){Object v=data.get(k);return v instanceof Integer?(Integer)v:d;}
 public float getFloat(String k,float d){Object v=data.get(k);return v instanceof Float?(Float)v:d;}
 public boolean getBoolean(String k,boolean d){Object v=data.get(k);return v instanceof Boolean?(Boolean)v:d;}
 public Editor edit(){return new Editor();}
 public class Editor {
  public Editor putString(String k,String v){data.put(k,v);return this;}
  public Editor putInt(String k,int v){data.put(k,v);return this;}
  public Editor putLong(String k,long v){data.put(k,v);return this;}
  public Editor putFloat(String k,float v){data.put(k,v);return this;}
  public Editor putBoolean(String k,boolean v){data.put(k,v);return this;}
  public Editor remove(String k){data.remove(k);return this;}
  public void apply(){}
 }
}''',
        'android/os/Bundle.java': '''package android.os;
import java.util.*;
public class Bundle {
 private final Map<String,Object> m=new LinkedHashMap<>();
 public int size(){return m.size();}
 public Set<String> keySet(){return m.keySet();}
 public Object get(String k){return m.get(k);}
 public void putBoolean(String k,boolean v){m.put(k,v);}
 public void putInt(String k,int v){m.put(k,v);}
 public void putLong(String k,long v){m.put(k,v);}
 public void putFloat(String k,float v){m.put(k,v);}
 public void putString(String k,String v){m.put(k,v);}
}''',
        'android/os/Looper.java': 'package android.os;public class Looper{public static Looper getMainLooper(){return new Looper();}}',
        'android/os/Handler.java': 'package android.os;public class Handler{public Handler(Looper l){}public boolean post(Runnable r){r.run();return true;}}',
        'android/app/Activity.java': 'package android.app;public class Activity{}',
        'lol/xmusya/chromatok/Margy.java': 'package lol.xmusya.chromatok;public class Margy{public static final String PREFS="mod";public static final String KEY_ENABLED="region_enabled";public static final String KEY_COUNTRY="region_country";public static android.content.Context ctx;public static android.content.Context context(){return ctx;}}',
        'lol/xmusya/chromatok/Account.java': 'package lol.xmusya.chromatok;public class Account{public static final String KEY_ID="account_id";}',
        'lol/xmusya/chromatok/Ids.java': 'package lol.xmusya.chromatok;class Ids{static boolean uid(String s){return s!=null&&!s.isEmpty();}}',
        'lol/xmusya/chromatok/Diary.java': 'package lol.xmusya.chromatok;class Diary{static void note(String s){}}',
        'lol/xmusya/chromatok/Baked.java': 'package lol.xmusya.chromatok;class Baked{static final int ACCENT=0xFF8DD1B0;}',
        'lol/xmusya/chromatok/Design.java': 'package lol.xmusya.chromatok;class Design{static final String KEY="ui_design";static boolean valid(String s){return "md3".equals(s)||"glass".equals(s)||"fluent".equals(s);}static void reload(){}}',
        'lol/xmusya/chromatok/CommentStyle.java': 'package lol.xmusya.chromatok;class CommentStyle{static final String KEY="design_comments";}',
        'lol/xmusya/chromatok/Accent.java': 'package lol.xmusya.chromatok;public class Accent{public static final String KEY="accent";public static final String KEY_MATERIAL="accent_material";static void reload(){}static void refreshLikeViews(){}}',
        'lol/xmusya/chromatok/LikeColors.java': 'package lol.xmusya.chromatok;public class LikeColors{public static final String KEY="like_color";static void reload(){}}',
        'lol/xmusya/chromatok/Themes.java': 'package lol.xmusya.chromatok;public class Themes{public static final String KEY_ON="theme_on",KEY_MATERIAL="theme_material",KEY_TEXT="theme_text",KEY_BACKGROUND="theme_background",KEY_STRENGTH="theme_strength",KEY_GRADIENT="theme_gradient",KEY_PRESET="theme_preset",KEY_AMOLED="theme_amoled";static void forget(){}static void repaintVisible(){}}',
        'lol/xmusya/chromatok/Fonts.java': 'package lol.xmusya.chromatok;public class Fonts{public static final String KEY="font",KEY_EMOJI="font_emoji";static void reload(){}}',
        'lol/xmusya/chromatok/Corners.java': 'package lol.xmusya.chromatok;public class Corners{public static final String KEY="round_cards";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Loading.java': 'package lol.xmusya.chromatok;public class Loading{public static final String KEY="loading_shapes";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/NavBar.java': 'package lol.xmusya.chromatok;class NavBar{static final String KEY="nav_capsule",KEY_KEEP="nav_keep_dimmed";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Md3.java': 'package lol.xmusya.chromatok;class Md3{static final String KEY_FEED="md3_feed",KEY_PROFILE="md3_profile",KEY_INBOX="md3_inbox",KEY_ICONS="md3_icons";}',
        'lol/xmusya/chromatok/ChatM3.java': 'package lol.xmusya.chromatok;class ChatM3{static final String KEY="chat_m3";}',
        'lol/xmusya/chromatok/UiSound.java': 'package lol.xmusya.chromatok;class UiSound{static final String KEY="ui_sounds";}',
        'lol/xmusya/chromatok/Badges.java': 'package lol.xmusya.chromatok;public class Badges{public static final String KEY="badges_on";public static final int BOTH=0,CHROMATOK=1,MARGYT=2;static void reloadSettings(){}}',
        'lol/xmusya/chromatok/MotionBlur.java': 'package lol.xmusya.chromatok;public class MotionBlur{static final String KEY="motion_blur",STRENGTH="motion_blur_strength";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/TypingAnim.java': 'package lol.xmusya.chromatok;public class TypingAnim{static final String ON="typing_anim",BLUR="typing_anim_blur",SLIDE="typing_anim_slide",SCALE="typing_anim_scale",ROTATE="typing_anim_rotate",GHOST="typing_anim_ghost",CURSOR="typing_anim_cursor",SPEED="typing_anim_speed",CURVE="typing_anim_curve";}',
        'lol/xmusya/chromatok/UiMotion.java': 'package lol.xmusya.chromatok;class UiMotion{static final String KEY_PRESS="fx_press",KEY_FOLLOW="fx_follow",KEY_LISTS="fx_lists",KEY_STRENGTH="fx_strength";}',
        'lol/xmusya/chromatok/Feed.java': 'package lol.xmusya.chromatok;public class Feed{public static final String KEY="hide_ads",KEY_LIVE="hide_live",KEY_PHOTOS="hide_photos",KEY_STORIES="hide_stories",KEY_SUGGESTIONS="hide_suggestions";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/SimpleFeed.java': 'package lol.xmusya.chromatok;class SimpleFeed{static final String KEY="simple_feed";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/ShareLinks.java': 'package lol.xmusya.chromatok;public class ShareLinks{static final String KEY="clean_links";}',
        'lol/xmusya/chromatok/Sound.java': 'package lol.xmusya.chromatok;public class Sound{public static final String KEY="sound_available";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Seekbar.java': 'package lol.xmusya.chromatok;public class Seekbar{public static final String KEY="seekbar_always";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Dates.java': 'package lol.xmusya.chromatok;public class Dates{public static final String KEY="always_date";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/VideoResume.java': 'package lol.xmusya.chromatok;class VideoResume{static final String KEY="resume_video";}',
        'lol/xmusya/chromatok/Dim.java': 'package lol.xmusya.chromatok;public class Dim{public static final String KEY_ON="dim_on",KEY_HOW="dim_how";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/SponsorBlock.java': 'package lol.xmusya.chromatok;class SponsorBlock{static final String KEY_ON="sb_on",KEY_SKIP="sb_skip",KEY_MARKS="sb_marks",KEY_MOBILE="sb_mobile",KEY_SOUND="sb_sound";}',
        'lol/xmusya/chromatok/Download.java': 'package lol.xmusya.chromatok;public class Download{public static final String KEY="download_no_watermark",KEY_ALWAYS="download_always";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Avatars.java': 'package lol.xmusya.chromatok;public class Avatars{public static final String KEY="save_avatars";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Stickers.java': 'package lol.xmusya.chromatok;public class Stickers{public static final String KEY="save_stickers";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Comments.java': 'package lol.xmusya.chromatok;public class Comments{public static final String KEY_COPY="comment_copy";}',
        'lol/xmusya/chromatok/Flags.java': 'package lol.xmusya.chromatok;public class Flags{public static final String KEY_VOICE="flag_voice",KEY_BANNER="flag_profile_banner",KEY_SPEED_LOCK="flag_speed_lock",KEY_COMMENT_REPOST="flag_comment_repost",KEY_SELF_REPOST="flag_self_repost",KEY_NEW_PROFILE="flag_new_profile";}',
        'lol/xmusya/chromatok/AvatarShape.java': 'package lol.xmusya.chromatok;class AvatarShape{static final String KEY="avatar_shape",SPIN_KEY="avatar_spin";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Screamer.java': 'package lol.xmusya.chromatok;class Screamer{static final String KEY="screamers",KEY_SOUND="screamers_sound";}',
        'lol/xmusya/chromatok/TilcayoRun.java': 'package lol.xmusya.chromatok;class TilcayoRun{static final String KEY="fun_tilcayo_run",SKIN_KEY="fun_tilcayo_skin";}',
        'lol/xmusya/chromatok/FakeLag.java': 'package lol.xmusya.chromatok;class FakeLag{static final String KEY="fun_lag";}',
        'lol/xmusya/chromatok/MaterialSlop.java': 'package lol.xmusya.chromatok;class MaterialSlop{static final String KEY="fun_material_slop";}',
        'lol/xmusya/chromatok/Avariyka.java': 'package lol.xmusya.chromatok;class Avariyka{static final String KEY="fun_avariyka";}',
        'lol/xmusya/chromatok/NoFeed.java': 'package lol.xmusya.chromatok;class NoFeed{static final String KEY="fun_no_feed";static void reloadSettings(){}}',
        'lol/xmusya/chromatok/Streaks.java': 'package lol.xmusya.chromatok;public class Streaks{public static final String KEY_ON="streak_auto",KEY_MODE="streak_mode",KEY_TEXT="streak_text";}',
        'lol/xmusya/chromatok/Updater.java': 'package lol.xmusya.chromatok;public class Updater{public static final String KEY_REMIND="update_remind";}',
        'lol/xmusya/chromatok/AppearanceColors.java': 'package lol.xmusya.chromatok;class AppearanceColors{static void reload(){}}',
        'lol/xmusya/chromatok/FeedRail.java': 'package lol.xmusya.chromatok;class FeedRail{static void reloadSettings(){}}',
        'lol/xmusya/chromatok/FeedBlacklist.java': 'package lol.xmusya.chromatok;class FeedBlacklist{static void reload(){}}',
        'lol/xmusya/chromatok/PlayerTools.java': 'package lol.xmusya.chromatok;class PlayerTools{static void accountChanged(){}static boolean validSpeed(float f){return f>=0.25f&&f<=4f;}}',
        'lol/xmusya/chromatok/ProfileLayout.java': 'package lol.xmusya.chromatok;class ProfileLayout{static void reload(){}}',
        'lol/xmusya/chromatok/MessageTimes.java': 'package lol.xmusya.chromatok;class MessageTimes{static void reload(){}}',
        'lol/xmusya/chromatok/ModNotifications.java': 'package lol.xmusya.chromatok;class ModNotifications{static void reload(){}}',
        'lol/xmusya/chromatok/Repost.java': 'package lol.xmusya.chromatok;class Repost{static void reload(){}}',
        'lol/xmusya/chromatok/VideoActions.java': 'package lol.xmusya.chromatok;class VideoActions{static void accountChanged(){}}',
        'lol/xmusya/chromatok/Plugins.java': 'package lol.xmusya.chromatok;class Plugins{static void accountChanged(String u){}}',
        'lol/xmusya/chromatok/Screen.java': 'package lol.xmusya.chromatok;class Screen{static android.app.Activity now(){return null;}}',
        'lol/xmusya/chromatok/SettingsActivity.java': 'package lol.xmusya.chromatok;public class SettingsActivity extends android.app.Activity{void accountAppearanceChanged(){}}',
        'org/json/JSONException.java': 'package org.json;public class JSONException extends Exception{public JSONException(String m){super(m);}}',
        'org/json/JSONArray.java': JSON_ARRAY,
        'org/json/JSONObject.java': JSON_OBJECT,
        'lol/xmusya/chromatok/BackupPresetsTest.java': HARNESS,
    }


class BackupPresetsRuntimeTest(unittest.TestCase):
    def test_backup_presets_runtime(self):
        if shutil.which('javac') is None or shutil.which('java') is None:
            self.skipTest('JDK not available')
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            src = root / 'src'
            out = root / 'out'
            out.mkdir()
            files = []
            for rel, content in build_sources().items():
                p = src / rel
                p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text(content, encoding='utf-8')
                files.append(str(p))
            subprocess.run(['javac', '-encoding', 'UTF-8', '-source', '8', '-target', '8', '-d', str(out), *files], check=True)
            res = subprocess.run(['java', '-cp', str(out), 'lol.xmusya.chromatok.BackupPresetsTest'], check=True, capture_output=True, text=True)
            self.assertIn('BACKUP_PRESETS_OK', res.stdout)


if __name__ == '__main__':
    unittest.main()
