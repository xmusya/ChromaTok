"""Dual badge server merging, clash priority, and MargyT dimming runtime test."""
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]


def build_sources():
    badges_src = (ROOT / 'inject/java/lol/xmusya/chromatok/Badges.java').read_text(encoding='utf-8')
    sources = {
        'lol/xmusya/chromatok/Badges.java': badges_src,
        'android/content/Context.java': '''package android.content;
import java.io.File;
public class Context {
 public static final int MODE_PRIVATE=0;
 public File filesDir;
 public SharedPreferences prefs=new SharedPreferences();
 public Context getApplicationContext(){return this;}
 public File getFilesDir(){return filesDir;}
 public SharedPreferences getSharedPreferences(String n,int m){return prefs;}
}''',
        'android/content/SharedPreferences.java': '''package android.content;
import java.util.*;
public class SharedPreferences {
 public final Map<String,Object> data=new HashMap<>();
 public boolean contains(String k){return data.containsKey(k);}
 public String getString(String k,String d){Object v=data.get(k);if(v!=null&&!(v instanceof String))throw new ClassCastException();return v!=null?(String)v:d;}
 public int getInt(String k,int d){Object v=data.get(k);if(v!=null&&!(v instanceof Integer))throw new ClassCastException();return v!=null?(Integer)v:d;}
 public float getFloat(String k,float d){Object v=data.get(k);if(v!=null&&!(v instanceof Float))throw new ClassCastException();return v!=null?(Float)v:d;}
 public boolean getBoolean(String k,boolean d){Object v=data.get(k);if(v!=null&&!(v instanceof Boolean))throw new ClassCastException();return v!=null?(Boolean)v:d;}
 public Editor edit(){return new Editor();}
 public class Editor {
  public Editor putString(String k,String v){data.put(k,v);return this;}
  public Editor putInt(String k,int v){data.put(k,v);return this;}
  public Editor putFloat(String k,float v){data.put(k,v);return this;}
  public Editor putBoolean(String k,boolean v){data.put(k,v);return this;}
  public Editor remove(String k){data.remove(k);return this;}
  public void apply(){}
 }
}''',
        'android/graphics/Bitmap.java': '''package android.graphics;
public class Bitmap {
 public enum Config{ARGB_8888}
 public int w,h;
 public Bitmap(int w,int h){this.w=w;this.h=h;}
 public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap(w,h);}
 public int getWidth(){return w;}
 public int getHeight(){return h;}
}''',
        'android/graphics/BitmapFactory.java': 'package android.graphics;public class BitmapFactory{public static Bitmap decodeByteArray(byte[] b,int o,int l){return null;}}',
        'android/graphics/ColorFilter.java': 'package android.graphics;public class ColorFilter{}',
        'android/graphics/LightingColorFilter.java': 'package android.graphics;public class LightingColorFilter extends ColorFilter{public int mul,add;public LightingColorFilter(int m,int a){mul=m;add=a;}}',
        'android/graphics/Paint.java': 'package android.graphics;public class Paint{public static final int FILTER_BITMAP_FLAG=2;public ColorFilter filter;public Paint(int f){}public void setColorFilter(ColorFilter f){filter=f;}}',
        'android/graphics/Canvas.java': 'package android.graphics;public class Canvas{public static LightingColorFilter lastFilter;public Canvas(Bitmap b){}public void drawBitmap(Bitmap b,float x,float y,Paint p){if(p!=null&&p.filter instanceof LightingColorFilter)lastFilter=(LightingColorFilter)p.filter;}}',
        'android/os/Looper.java': 'package android.os;public class Looper{public static Looper getMainLooper(){return new Looper();}}',
        'android/os/Handler.java': 'package android.os;public class Handler{public Handler(Looper l){}public boolean post(Runnable r){r.run();return true;}public boolean postDelayed(Runnable r,long d){return true;}}',
        'android/os/SystemClock.java': 'package android.os;public class SystemClock{public static long elapsedRealtime(){return 1000L;}}',
        'android/util/Base64.java': 'package android.util;public class Base64{public static final int DEFAULT=0;public static byte[] decode(String s,int f){return new byte[0];}}',
        'lol/xmusya/chromatok/Margy.java': 'package lol.xmusya.chromatok;public class Margy{public static final String PREFS="mod";public static android.content.Context ctx;public static android.content.Context context(){return ctx;}}',
        'lol/xmusya/chromatok/Watch.java': 'package lol.xmusya.chromatok;class Watch{static Object here(){return null;}}',
        'lol/xmusya/chromatok/Net.java': '''package lol.xmusya.chromatok;import java.io.*;
class Net{
 static class Answer{boolean unchanged;String tag;byte[] body;}
 static byte[] read(File f){return null;}
 static void save(File f,byte[] b){}
 static String text(String u){return null;}
 static byte[] bytes(String u){return null;}
 static Answer fetch(String u,String t){return null;}
 static void away(String n,Runnable r){}
}''',
        'lol/xmusya/chromatok/Diary.java': 'package lol.xmusya.chromatok;class Diary{static void note(String s){}}',
        'lol/xmusya/chromatok/Text.java': 'package lol.xmusya.chromatok;class Text{static final String CLOSE="Close";}',
        'lol/xmusya/chromatok/Account.java': 'package lol.xmusya.chromatok;class Account{static String id(){return "u_me";}}',
        'lol/xmusya/chromatok/Mine.java': 'package lol.xmusya.chromatok;import java.util.*;class Mine{static class Held{String id;boolean shown;}static List<Held> heldList(){return Collections.emptyList();}}',
        'lol/xmusya/chromatok/Emblem.java': 'package lol.xmusya.chromatok;class Emblem{static final String PNG="";}',
        'lol/xmusya/chromatok/Looks.java': 'package lol.xmusya.chromatok;import org.json.*;import java.util.*;class Looks{static final int MOST=64;static Map<String,Boolean> seen=new HashMap<>();static void learn(JSONObject r,boolean m){if(!m)seen.clear();JSONObject g=r.optJSONObject("gradients");if(g!=null){Iterator<String> k=g.keys();while(k.hasNext()){String u=k.next();if(!m||!seen.containsKey(u))seen.put(u,m);}}}}',
        'lol/xmusya/chromatok/Frames.java': 'package lol.xmusya.chromatok;import org.json.*;import java.util.*;class Frames{static Map<String,String> worn=new HashMap<>();static Map<String,Boolean> margyFrames=new HashMap<>();static int trims;static void learn(JSONObject r,boolean m,boolean mg){if(!m){worn.clear();margyFrames.clear();}JSONArray l=r.optJSONArray("frames");if(l!=null)for(int i=0;i<l.length();i++){JSONObject o=l.optJSONObject(i);if(o!=null&&(!m||!margyFrames.containsKey(o.optString("id"))))margyFrames.put(o.optString("id"),mg);}JSONObject w=r.optJSONObject("worn");if(w!=null){Iterator<String> k=w.keys();while(k.hasNext()){String u=k.next();if(!m||!worn.containsKey(u))worn.put(u,w.optString(u));}}}static void trimMemory(){trims++;}}',
        'lol/xmusya/chromatok/NickFonts.java': 'package lol.xmusya.chromatok;import org.json.*;import java.util.*;class NickFonts{static Map<String,String> worn=new HashMap<>();static Map<String,Boolean> margyFonts=new HashMap<>();static void learn(JSONObject r,boolean m,boolean mg){if(!m){worn.clear();margyFonts.clear();}JSONArray l=r.optJSONArray("fonts");if(l!=null)for(int i=0;i<l.length();i++){JSONObject o=l.optJSONObject(i);if(o!=null&&(!m||!margyFonts.containsKey(o.optString("id"))))margyFonts.put(o.optString("id"),mg);}JSONObject w=r.optJSONObject("nick_fonts");if(w!=null){Iterator<String> k=w.keys();while(k.hasNext()){String u=k.next();if(!m||!worn.containsKey(u))worn.put(u,w.optString(u));}}}}',
        'lol/xmusya/chromatok/Badge.java': 'package lol.xmusya.chromatok;class Badge{static android.graphics.Bitmap crop(android.graphics.Bitmap b){return b;}}',
        'org/json/JSONException.java': 'package org.json;public class JSONException extends Exception{public JSONException(String m){super(m);}}',
        'org/json/JSONArray.java': JSON_ARRAY,
        'org/json/JSONObject.java': JSON_OBJECT,
        'lol/xmusya/chromatok/DualServerTest.java': HARNESS,
    }
    return sources


JSON_ARRAY = r'''package org.json;
import java.util.*;
public class JSONArray {
 final List<Object> items = new ArrayList<>();
 public JSONArray() {}
 JSONArray(List<Object> raw) { items.addAll(raw); }
 public JSONArray put(Object v) { items.add(v); return this; }
 public int length() { return items.size(); }
 public Object opt(int i) { return i >= 0 && i < items.size() ? items.get(i) : null; }
 public JSONObject optJSONObject(int i) { Object o = opt(i); return o instanceof JSONObject ? (JSONObject) o : null; }
 public String optString(int i, String d) { Object o = opt(i); return o instanceof String ? (String) o : d; }
 public String optString(int i) { return optString(i, ""); }
 @Override public String toString() {
  StringBuilder sb = new StringBuilder("[");
  for (int i = 0; i < items.size(); i++) {
   if (i > 0) sb.append(',');
   sb.append(JSONObject.encode(items.get(i)));
  }
  return sb.append(']').toString();
 }
}'''

JSON_OBJECT = r'''package org.json;
import java.util.*;
public class JSONObject {
 final Map<String, Object> map = new LinkedHashMap<>();
 public JSONObject() {}
 public JSONObject(String raw) throws JSONException {
  Parser p = new Parser(raw);
  Object parsed = p.value();
  if (!(parsed instanceof JSONObject)) throw new JSONException("not object");
  map.putAll(((JSONObject) parsed).map);
 }
 public JSONObject put(String k, Object v) throws JSONException { map.put(k, v); return this; }
 public Object opt(String k) { return map.get(k); }
 public JSONArray optJSONArray(String k) { Object o = map.get(k); return o instanceof JSONArray ? (JSONArray) o : null; }
 public JSONObject optJSONObject(String k) { Object o = map.get(k); return o instanceof JSONObject ? (JSONObject) o : null; }
 public String optString(String k, String d) { Object o = map.get(k); return o instanceof String ? (String) o : d; }
 public String optString(String k) { return optString(k, ""); }
 public boolean optBoolean(String k, boolean d) { Object o = map.get(k); return o instanceof Boolean ? (Boolean) o : d; }
 public long optLong(String k, long d) { Object o = map.get(k); return o instanceof Number ? ((Number) o).longValue() : d; }
 public double optDouble(String k, double d) { Object o = map.get(k); return o instanceof Number ? ((Number) o).doubleValue() : d; }
 public Iterator<String> keys() { return map.keySet().iterator(); }
 @Override public String toString() {
  StringBuilder sb = new StringBuilder("{");
  boolean first = true;
  for (Map.Entry<String, Object> e : map.entrySet()) {
   if (!first) sb.append(',');
   first = false;
   sb.append(encode(e.getKey())).append(':').append(encode(e.getValue()));
  }
  return sb.append('}').toString();
 }
 static String encode(Object v) {
  if (v == null) return "null";
  if (v instanceof String) return "\"" + ((String) v).replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
  return v.toString();
 }
 static class Parser {
  final String s; int i;
  Parser(String s) { this.s = s; }
  void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
  Object value() throws JSONException {
   ws();
   if (i >= s.length()) throw new JSONException("eof");
   char c = s.charAt(i);
   if (c == '{') return obj();
   if (c == '[') return arr();
   if (c == '"') return str();
   if (c == 't') { i += 4; return Boolean.TRUE; }
   if (c == 'f') { i += 5; return Boolean.FALSE; }
   if (c == 'n') { i += 4; return null; }
   int start = i;
   while (i < s.length() && "0123456789.-".indexOf(s.charAt(i)) >= 0) i++;
   String num = s.substring(start, i);
   return num.contains(".") ? Double.valueOf(num) : Long.valueOf(num);
  }
  JSONObject obj() throws JSONException {
   i++; ws(); JSONObject o = new JSONObject();
   if (s.charAt(i) == '}') { i++; return o; }
   while (true) {
    ws(); String k = str(); ws(); i++;
    o.map.put(k, value());
    ws();
    if (s.charAt(i) == '}') { i++; return o; }
    i++;
   }
  }
  JSONArray arr() throws JSONException {
   i++; ws(); JSONArray a = new JSONArray();
   if (s.charAt(i) == ']') { i++; return a; }
   while (true) {
    a.items.add(value());
    ws();
    if (s.charAt(i) == ']') { i++; return a; }
    i++;
   }
  }
  String str() {
   i++; StringBuilder b = new StringBuilder();
   while (i < s.length()) {
    char c = s.charAt(i++);
    if (c == '"') return b.toString();
    if (c == '\\' && i < s.length()) b.append(s.charAt(i++));
    else b.append(c);
   }
   return b.toString();
  }
 }
}'''

HARNESS = r'''package lol.xmusya.chromatok;
import org.json.*;
import java.nio.charset.StandardCharsets;

 public class DualServerTest {
  static void check(boolean ok, String msg) {
   if (!ok) throw new AssertionError(msg);
  }
  static void resetModeCache() throws Exception {
   java.lang.reflect.Field f = Badges.class.getDeclaredField("cachedMode");
   f.setAccessible(true);
   f.set(null, null);
  }

  public static void main(String[] args) throws Exception {
   android.content.Context ctx = new android.content.Context();
   ctx.prefs.edit().putString("api_url", "https://chroma.example.com").putInt("server_mode", Badges.BOTH).putFloat("margy_dim", 0.85f).apply();
   Margy.ctx = ctx;

   check(Badges.serverMode() == Badges.BOTH, "server_mode key preserved");

   // Legacy string and server_margy values must survive without resetting to Both
   ctx.prefs.edit().putString("server_mode", "chromatok").apply();
   resetModeCache();
   check(Badges.serverMode() == Badges.CHROMATOK, "string chromatok parsed");
   ctx.prefs.edit().putString("server_mode", "margyt").apply();
   resetModeCache();
   check(Badges.serverMode() == Badges.MARGYT, "string margyt parsed");
   ctx.prefs.edit().remove("server_mode").putBoolean("server_margy", false).apply();
   resetModeCache();
   check(Badges.serverMode() == Badges.CHROMATOK, "legacy server_margy=false -> chromatok");
   ctx.prefs.edit().remove("server_mode").putBoolean("server_margy", true).apply();
   resetModeCache();
   check(Badges.serverMode() == Badges.BOTH, "legacy server_margy=true -> both");
   ctx.prefs.edit().putInt("server_mode", Badges.BOTH).apply();
   resetModeCache();
  check(Math.abs(Badges.dimLevel() - 0.85f) < 0.01f, "margy_dim key preserved");
  check(Badges.hasSeparateChromaServer(), "separate chroma server");
  check(Badges.iconUrl("a.png", false).equals("https://chroma.example.com/icon/a.png"), "chroma icon url");
  check(Badges.iconUrl("a.png", true).equals("https://margy.narez.xyz/api/icon/a.png"), "margyt icon url");
  check(Badges.iconUrl("https://cdn.example.com/avatar.jpg", false).equals("https://cdn.example.com/avatar.jpg"), "absolute avatar url");
  check(Badges.fontUrl("f.ttf", true).equals("https://margy.narez.xyz/api/font/f.ttf"), "margyt font url");
  check("ChromaTok + MargyT".equals(Badges.serverModeName()), "server mode name");

  String chromaJson = "{\"badges\":["
   + "{\"id\":\"supporter\",\"image\":\"c.png\",\"colour\":\"00FF00\",\"title\":\"ChromaSup\",\"users\":[\"u1\"]},"
   + "{\"id\":\"chroma_only\",\"image\":\"co.png\",\"colour\":\"112233\",\"users\":[\"u2\"]}"
   + "],\"frames\":[{\"id\":\"f1\",\"image\":\"cf.png\"}],\"worn\":{\"u1\":\"f1\"},"
   + "\"fonts\":[{\"id\":\"mono\",\"file\":\"cm.ttf\"}],\"nick_fonts\":{\"u1\":\"mono\"},"
   + "\"gradients\":{\"u1\":[\"111111\",\"222222\"]},"
   + "\"verdicts\":{\"u1\":{\"good\":true,\"reason\":\"chroma\"}}}";

  String margytJson = "{\"badges\":["
   + "{\"id\":\"supporter\",\"image\":\"m.png\",\"colour\":\"FF0000\",\"title\":\"MargySup\",\"users\":[\"u3\"]},"
   + "{\"id\":\"old\",\"image\":\"old.png\",\"colour\":\"FF0000\",\"title\":\"Old\",\"users\":[\"u1\",\"u3\"]}"
   + "],\"frames\":[{\"id\":\"f1\",\"image\":\"mf.png\"},{\"id\":\"fm\",\"image\":\"m_only.png\"}],"
   + "\"worn\":{\"u1\":\"fm\",\"u3\":\"fm\"},"
   + "\"fonts\":[{\"id\":\"mono\",\"file\":\"mm.ttf\"},{\"id\":\"mfont\",\"file\":\"mf.ttf\"}],"
   + "\"nick_fonts\":{\"u1\":\"mfont\",\"u3\":\"mfont\"},"
   + "\"gradients\":{\"u1\":[\"AAAAAA\",\"BBBBBB\"],\"u3\":[\"333333\",\"444444\"]},"
   + "\"verdicts\":{\"u1\":{\"good\":false,\"reason\":\"margyt\"},\"u3\":{\"good\":true,\"reason\":\"ok\"}}}";

  byte[] cb = chromaJson.getBytes(StandardCharsets.UTF_8);
  byte[] mb = margytJson.getBytes(StandardCharsets.UTF_8);

  Badges.setServerMode(Badges.BOTH);
  check(Badges.apply(cb, mb, true), "apply both");

  // Clash on id 'supporter': ChromaTok wins; u3 from MargyT supporter does not hijack ChromaTok supporter
  Badges.Badge sup = Badges.byId("supporter");
  check(sup != null && !sup.fromMargyt && !sup.margy && "c.png".equals(sup.image), "chroma supporter wins");
  check(sup.colour == 0xFF00FF00, "chroma supporter colour untouched");

  // Non-clashing MargyT badge 'old': preserved, marked fromMargyt, dimmed at default 0.85f
  Badges.Badge old = Badges.byId("old");
  check(old != null && old.fromMargyt && old.margy && old.rawColour == 0xFFFF0000, "old from margyt");
  check(old.colour == Badges.dimColour(0xFFFF0000, 0.85f), "old dimmed 85%");
  check(Badges.ink(old, old.colour) == old.colour, "ink helper matches");

  // Changing dim immediately reshades MargyT badges and trims frames
  int trimsBefore = Frames.trims;
  Badges.setDim(0.55f);
  check(Math.abs(Badges.dimLevel() - 0.55f) < 0.01f, "dimLevel float");
  check(ctx.prefs.getFloat("margy_dim", 0f) == 0.55f, "margy_dim persisted as float");
  check(old.colour == 0xFF8C0000, "old dimmed 55% -> 0xFF8C0000");
  check(sup.colour == 0xFF00FF00, "chroma badge still 0xFF00FF00");
  check(Frames.trims == trimsBefore + 1, "frames trimmed on dim change");

  // Bitmap dimming filter check
  android.graphics.Bitmap dimmed = Badges.dimBitmap(new android.graphics.Bitmap(10, 10), 0.70f);
  check(dimmed.getWidth() == 10 && android.graphics.Canvas.lastFilter != null, "dimBitmap applied LightingColorFilter");

  // Clash on uid for verdicts/gradients/frames/fonts: u1 keeps ChromaTok, u3 gets MargyT
  check("chroma".equals(Badges.verdict("u1").reason), "verdict u1 chroma");
  check("ok".equals(Badges.verdict("u3").reason), "verdict u3 margyt");
  check("f1".equals(Frames.worn.get("u1")) && !Frames.margyFrames.get("f1"), "frame u1 chroma");
  check("fm".equals(Frames.worn.get("u3")) && Frames.margyFrames.get("fm"), "frame u3 margyt");
  check("mono".equals(NickFonts.worn.get("u1")) && !NickFonts.margyFonts.get("mono"), "font u1 chroma");
  check("mfont".equals(NickFonts.worn.get("u3")) && NickFonts.margyFonts.get("mfont"), "font u3 margyt");
  check(!Looks.seen.get("u1") && Looks.seen.get("u3"), "looks u1 chroma u3 margyt");

  // Mode ChromaTok only drops MargyT badge 'old'
  Badges.setServerMode(Badges.CHROMATOK);
  check(ctx.prefs.getInt("server_mode", -1) == Badges.CHROMATOK, "server_mode persisted");
  check(Badges.apply(cb, mb, true), "apply chroma only");
  check(Badges.byId("old") == null && Badges.byId("chroma_only") != null, "chroma only filters margyt");

  // Mode MargyT only loads MargyT badges even if id matches
  Badges.setServerMode(Badges.MARGYT);
  check(Badges.apply(cb, mb, true), "apply margyt only");
  check(Badges.byId("chroma_only") == null && Badges.byId("supporter").fromMargyt, "margyt only loads margyt");
 }
}'''


class BadgesDualServerRuntimeTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK required')
    def test_dual_server_merge_and_dimming(self):
        sources = build_sources()
        with tempfile.TemporaryDirectory() as directory:
            work = pathlib.Path(directory)
            for name, source in sources.items():
                p = work / name
                p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text(source, encoding='utf-8')
            compiled = subprocess.run(
                ['javac', '-encoding', 'UTF-8', '-source', '8', '-target', '8', '-d', str(work)]
                + [str(p) for p in work.rglob('*.java')],
                capture_output=True, text=True)
            self.assertEqual(0, compiled.returncode, compiled.stderr)
            ran = subprocess.run(
                ['java', '-cp', str(work), 'lol.xmusya.chromatok.DualServerTest'],
                capture_output=True, text=True)
            self.assertEqual(0, ran.returncode, ran.stderr)


if __name__ == '__main__':
    unittest.main()
