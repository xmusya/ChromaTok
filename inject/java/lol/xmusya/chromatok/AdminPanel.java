package lol.xmusya.chromatok;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The panel's powers on somebody's profile, for the owner only.
 *
 * Shown to whoever wears the owner badge, and useless to anybody else: the
 * server asks for the badge, the account's token and a signature from a
 * phone approved with a code from Telegram (AdminDevice). The first time on
 * a phone that code is asked for here.
 */
final class AdminPanel {
    private AdminPanel() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Whether the one looking wears the owner's badge: only then is any of this offered. */
    static boolean owner() {
        try {
            Badges.Badge[] worn = Badges.of(Account.id());
            if (worn != null) for (Badges.Badge one : worn) if (one != null
                    && ("owner".equals(one.id) || "chromaowner".equals(one.id))) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** Everything about one account, then what can be done to it. `block` is redrawn after a change. */
    static void open(final Context c, final String target, final View block) {
        Net.away("admin look", () -> {
            try {
                JSONObject look = AdminDevice.act("look", new JSONObject().put("target", target));
                MAIN.post(() -> sheet(c, target, look, block));
            } catch (AdminDevice.Refused refused) {
                if ("device".equals(refused.why)) approve(c, () -> open(c, target, block));
                else MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin: " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    private static void say(String why) {
        Screen.say("prove".equals(why) ? Text.VERDICT_PROVE : Text.ADMIN_FAILED);
    }

    // ------------------------------------------------------------ the phone

    /** Make this phone the owner's: a code goes to Telegram and is typed in here. */
    private static void approve(final Context c, final Runnable then) {
        Net.away("admin device", () -> {
            try {
                String state = AdminDevice.register();
                if ("approved".equals(state)) { MAIN.post(then); return; }
                MAIN.post(() -> askCode(c, then));
            } catch (AdminDevice.Refused refused) {
                MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin device: " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    private static void askCode(final Context c, final Runnable then) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Text.ADMIN).text(Text.ADMIN_CODE_NOTE);
        final android.widget.EditText code = panel.field(Text.ADMIN_CODE);
        code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        panel.primaryKeepOpen(Text.ADMIN_CONFIRM, () -> {
            final String typed = code.getText().toString().trim();
            panel.busy(true, null);
            Net.away("admin confirm", () -> {
                String trouble = null;
                try {
                    AdminDevice.act("confirm", new JSONObject().put("code", typed));
                } catch (AdminDevice.Refused refused) {
                    trouble = "wrong".equals(refused.why) ? Text.ADMIN_WRONG
                            : "expired".equals(refused.why) ? Text.ADMIN_EXPIRED : Text.ADMIN_FAILED;
                } catch (Throwable error) {
                    Diary.note("admin confirm: " + error);
                    trouble = Text.ADMIN_FAILED;
                }
                final String said = trouble;
                MAIN.post(() -> {
                    if (said != null) { panel.busy(false, said); return; }
                    panel.close();
                    then.run();
                });
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    // ------------------------------------------------------------ the sheet

    private static void sheet(final Context c, final String target, final JSONObject look, final View block) {
        Panel panel = Panel.with(c, Skin.remembered(c), Text.ADMIN);
        String name = look.optString("name", "");
        panel.subtitle((name.length() > 0 ? "@" + name + " · " : "") + target
                + (look.optBoolean("proved") ? "" : " · " + Text.ADMIN_NOT_PROVED));

        Set<String> held = new HashSet<>();
        JSONArray worn = look.optJSONArray("badges");
        if (worn != null) for (int i = 0; i < worn.length(); i++) {
            JSONObject one = worn.optJSONObject(i);
            if (one != null) held.add(one.optString("id"));
        }
        panel.section(Text.ADMIN_BADGES);
        for (final Badges.Badge badge : Badges.all()) {
            if (badge == null) continue;
            // gift badges are handed out by sending a gift, not from this list --
            // with both servers in one list they are most of it by far
            if (badge.id.startsWith("gift")) continue;
            // MargyT-only badges are not in this server's list at all: offering
            // one here would promise what the server then refuses
            if (badge.margy) continue;
            final boolean has = held.contains(badge.id);
            String title = badge.title != null && badge.title.length() > 0 ? badge.title : badge.id;
            panel.option(title, has, false, Badges.picture(c, badge.image),
                    Badges.ink(badge, badge.colour),
                    () -> change(c, target, has ? "take" : "give", "badge", badge.id, block));
        }

        final JSONObject verdict = look.optJSONObject("verdict");
        final Boolean now = verdict == null ? null : verdict.optBoolean("good");
        panel.section(Text.ADMIN_MARK);
        panel.option(Text.VERDICT_GOOD, Boolean.TRUE.equals(now), false, () -> reason(c, target, true, verdict, block));
        panel.option(Text.VERDICT_BAD, Boolean.FALSE.equals(now), false, () -> reason(c, target, false, verdict, block));
        panel.option(Text.ADMIN_NO_MARK, now == null, false, () -> {
            if (now != null) change(c, target, "verdict", null, null, block);
        });

        boolean perk = false;
        JSONArray rights = look.optJSONArray("perks");
        if (rights != null) for (int i = 0; i < rights.length(); i++) perk |= "gradient".equals(rights.optString(i));
        final boolean hasPerk = perk;
        panel.section(Local.of("Доступы"));
        panel.option(Local.of("Градиент ника"), hasPerk, false, () -> change(c, target, "perk", "on", !hasPerk, block));
        panel.item("star", Local.of("Коины: ") + look.optLong("coins"),
                Local.of("выдать или снять"), () -> coinsDialog(c, target, block));

        // our nickname fonts only: a MargyT one is not in this server's list either
        Set<String> heldFonts = new HashSet<>();
        JSONArray fontsWorn = look.optJSONArray("fonts");
        if (fontsWorn != null) for (int i = 0; i < fontsWorn.length(); i++) heldFonts.add(fontsWorn.optString(i));
        panel.section(Local.of("Шрифты ника"));
        for (final NickFonts.Font font : NickFonts.all()) {
            if (font == null || font.id.length() == 0) continue;
            if (font.file != null && font.file.startsWith(Badges.SERVER)) continue;
            final boolean hasFont = heldFonts.contains(font.id);
            panel.option(font.title.length() > 0 ? font.title : font.id, hasFont, false,
                    () -> change(c, target, hasFont ? "fonttake" : "fontgive", "font", font.id, block));
        }

        // avatar frames given by hand; a frame that comes with a badge stays with the badge
        Set<String> heldFrames = new HashSet<>();
        JSONArray framesWorn = look.optJSONArray("frames");
        if (framesWorn != null) for (int i = 0; i < framesWorn.length(); i++) heldFrames.add(framesWorn.optString(i));
        panel.section(Local.of("Рамки аватарки"));
        for (final Frames.Frame frame : Frames.all()) {
            if (frame == null || frame.id.length() == 0) continue;
            if (frame.image != null && frame.image.startsWith(Badges.SERVER)) continue;
            final boolean hasFrame = heldFrames.contains(frame.id);
            panel.option(frame.title.length() > 0 ? frame.title : frame.id, hasFrame, false,
                    () -> change(c, target, hasFrame ? "frametake" : "framegive", "frame", frame.id, block));
        }

        // the tilcayos in the shop: take one away, or mint one in (past the limit)
        final JSONArray owned = look.optJSONArray("presents");
        final JSONArray kinds = look.optJSONArray("tilcayo");
        if ((owned != null && owned.length() > 0) || (kinds != null && kinds.length() > 0)) {
            panel.section(Local.of("Тилкайо в магазине"));
            if (owned != null) for (int i = 0; i < owned.length(); i++) {
                final JSONObject one = owned.optJSONObject(i);
                if (one == null) continue;
                String ownTitle = one.optString("title", one.optString("kind")) + " #" + one.optInt("num");
                panel.item("redeem", ownTitle, Local.of("забрать у пользователя"), "close",
                        () -> confirmDo(c, Local.of("Забрать подарок?"), ownTitle, Local.of("Забрать"),
                                () -> presentAct(c, target, "presenttake",
                                        argsOf("target", target, "present", one.optInt("id")), block)));
            }
            if (kinds != null) for (int i = 0; i < kinds.length(); i++) {
                final JSONObject kind = kinds.optJSONObject(i);
                if (kind == null) continue;
                String kindTitle = kind.optString("title", kind.optString("id"));
                String detail = Local.of("выдать") + " · " + Local.of("цена") + " " + kind.optInt("price")
                        + (kind.optInt("total") > 0 ? " · " + Local.of("осталось") + " " + kind.optInt("left") + "/" + kind.optInt("total")
                                                   : " · " + Local.of("без лимита"));
                panel.item("redeem", kindTitle, detail, "add",
                        () -> confirmDo(c, Local.of("Выдать тилкайо?"), kindTitle + " → " + target, Local.of("Выдать"),
                                () -> presentAct(c, target, "presentgive",
                                        argsOf("target", target, "kind", kind.optString("id")), block)));
            }
            panel.item("redeem", Local.of("Менеджер тилкайо"), Local.of("цены магазина"), "edit",
                    () -> tilcayoManager(c));
        }

        panel.section(null);
        JSONArray current = look.optJSONArray("gradient_colours");
        StringBuilder nowColours = new StringBuilder();
        if (current != null) for (int i = 0; i < current.length(); i++) {
            if (nowColours.length() > 0) nowColours.append(", ");
            nowColours.append(current.optString(i));
        }
        panel.item("format_color_fill", Local.of("Задать градиент"),
                nowColours.length() > 0 ? nowColours.toString() : Local.of("нет"), () -> gradientDialog(c, target, block));
        if (look.optBoolean("gradient")) {
            panel.item("palette", Text.ADMIN_GRADIENT, null, () -> change(c, target, "gradient", null, null, block));
        }
        panel.item("link", Text.ADMIN_COPY_ID, target, () -> {
            android.content.ClipboardManager clip = (android.content.ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clip != null) clip.setPrimaryClip(android.content.ClipData.newPlainText("id", target));
            Screen.say(Text.ADMIN_COPIED);
        });
        panel.quiet(Text.CLOSE, null).show();
    }

    /** A mark needs a reason: asked for, then set. */
    private static void reason(final Context c, final String target, final boolean good, JSONObject verdict, final View block) {
        Panel panel = Panel.with(c, Skin.remembered(c), good ? Text.VERDICT_GOOD : Text.VERDICT_BAD);
        final android.widget.EditText why = panel.field(Text.VERDICT_REASON);
        if (verdict != null) why.setText(verdict.optString("reason", ""));
        panel.primary(Text.ADMIN_CONFIRM, () -> change(c, target, "verdict", "good", good, why.getText().toString(), block));
        panel.quiet(Text.CANCEL, null).show();
    }

    private static void change(Context c, String target, String op, String field, Object value, View block) {
        change(c, target, op, field, value, null, block);
    }

    private static void change(final Context c, final String target, final String op, final String field,
                               final Object value, final String reason, final View block) {
        Net.away("admin " + op, () -> {
            try {
                JSONObject args = new JSONObject().put("target", target);
                if ("perk".equals(op)) args.put("perk", "gradient");
                if (field != null) args.put(field, value);
                if (reason != null) args.put("reason", reason.trim());
                JSONObject look = AdminDevice.act(op, args);
                Badges.refresh();
                MAIN.post(() -> {
                    sheet(c, target, look, block);
                    if (block != null) {
                        // the badges are read again in the background; look once they are in
                        block.postDelayed(() -> ProfileVerdict.apply(block), 1500);
                        block.postDelayed(() -> ProfileVerdict.apply(block), 4000);
                    }
                });
            } catch (AdminDevice.Refused refused) {
                if ("device".equals(refused.why)) approve(c, () -> change(c, target, op, field, value, reason, block));
                else MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin " + op + ": " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    // ---------------------------------------------- coins, gradient, presents

    /** Two arguments as the server asks for them; building one cannot fail here. */
    private static JSONObject argsOf(String k1, Object v1, String k2, Object v2) {
        try {
            return new JSONObject().put(k1, v1).put(k2, v2);
        } catch (Throwable error) {
            return new JSONObject();
        }
    }

    private static boolean validUid(String s) {
        if (s == null || s.length() < 6 || s.length() > 24) return false;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return false;
        return true;
    }

    /** "FF0000, 00FF00" as the server wants it, or null when it is not that. */
    private static JSONArray parseColours(String text) {
        if (text == null) return null;
        JSONArray out = new JSONArray();
        for (String one : text.split("[,\\s]+")) {
            String clean = one.trim().replace("#", "");
            if (clean.length() == 0) continue;
            if (clean.length() != 6) return null;
            for (int i = 0; i < clean.length(); i++) if (Character.digit(clean.charAt(i), 16) < 0) return null;
            out.put(clean.toUpperCase(Locale.ROOT));
        }
        return out.length() >= 2 && out.length() <= 5 ? out : null;
    }

    private static void confirmDo(final Context c, String title, String text, String label, final Runnable then) {
        Panel sure = Panel.with(c, Skin.remembered(c), title).text(text);
        sure.primary(label, () -> { if (then != null) then.run(); });
        sure.quiet(Text.CANCEL, null).show();
    }

    /** One present given or taken; the person's sheet is read again afterwards. */
    private static void presentAct(final Context c, final String target, final String op,
                                   final JSONObject args, final View block) {
        Net.away("admin " + op, () -> {
            try {
                AdminDevice.act(op, args);
                MAIN.post(() -> open(c, target, block));
            } catch (AdminDevice.Refused refused) {
                if ("device".equals(refused.why)) approve(c, () -> presentAct(c, target, op, args, block));
                else MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin " + op + ": " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    private static void coinsDialog(final Context c, final String target, final View block) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Коины"))
                .text(Local.of("Сколько выдать? Минус — снять."));
        final android.widget.EditText amount = panel.field(Local.of("Сумма"));
        amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        panel.primaryKeepOpen(Local.of("Выполнить"), () -> {
            final int many;
            try {
                many = Integer.parseInt(amount.getText().toString().trim());
            } catch (NumberFormatException bad) {
                Screen.say(Local.of("Это не число"));
                return;
            }
            if (many == 0) { Screen.say(Local.of("Ноль не бывает")); return; }
            panel.busy(true, null);
            Net.away("admin coinsgive", () -> {
                try {
                    JSONObject said = AdminDevice.act("coinsgive",
                            new JSONObject().put("target", target).put("amount", many));
                    Badges.refresh();
                    MAIN.post(() -> {
                        panel.close();
                        Screen.say(Local.of("Коины: ") + said.optLong("balance"));
                        open(c, target, block);
                    });
                } catch (AdminDevice.Refused refused) {
                    MAIN.post(() -> {
                        panel.busy(false, null);
                        if ("device".equals(refused.why)) approve(c, () -> coinsDialog(c, target, block));
                        else say(refused.why);
                    });
                } catch (Throwable error) {
                    Diary.note("admin coinsgive: " + error);
                    MAIN.post(() -> { panel.busy(false, Text.ADMIN_FAILED); });
                }
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    private static void gradientDialog(final Context c, final String target, final View block) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Градиент ника"))
                .text(Local.of("Цвета через запятую, по шесть цифр hex: например FF0000, 00FF00. От двух до пяти."));
        final android.widget.EditText colours = panel.field(Local.of("Цвета"));
        panel.primaryKeepOpen(Local.of("Поставить"), () -> {
            final JSONArray parsed = parseColours(colours.getText().toString());
            if (parsed == null) {
                Screen.say(Local.of("Нужно 2–5 цветов hex"));
                return;
            }
            panel.busy(true, null);
            Net.away("admin setgradient", () -> {
                try {
                    AdminDevice.act("setgradient", new JSONObject().put("target", target).put("colours", parsed));
                    Badges.refresh();
                    MAIN.post(() -> { panel.close(); open(c, target, block); });
                } catch (AdminDevice.Refused refused) {
                    MAIN.post(() -> {
                        panel.busy(false, null);
                        if ("device".equals(refused.why)) approve(c, () -> gradientDialog(c, target, block));
                        else say(refused.why);
                    });
                } catch (Throwable error) {
                    Diary.note("admin setgradient: " + error);
                    MAIN.post(() -> { panel.busy(false, Text.ADMIN_FAILED); });
                }
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    // ------------------------------------------------------ the tilcayo shop

    /** The shop's tilcayo kinds and their prices; tap a kind to reprice it. */
    static void tilcayoManager(final Context c) {
        Net.away("admin tilcayo", () -> {
            try {
                JSONObject said = AdminDevice.act("tilcayo", null);
                MAIN.post(() -> sheetKinds(c, said.optJSONArray("kinds")));
            } catch (AdminDevice.Refused refused) {
                if ("device".equals(refused.why)) approve(c, () -> tilcayoManager(c));
                else MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin tilcayo: " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    private static void sheetKinds(final Context c, JSONArray kinds) {
        Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Тилкайо в магазине"));
        panel.section(null);
        panel.item("person_add", Local.of("Выдать по ID"),
                Local.of("подарки, шрифты, коины и градиент человека"), () -> giveById(c));
        if (kinds != null) for (int i = 0; i < kinds.length(); i++) {
            final JSONObject kind = kinds.optJSONObject(i);
            if (kind == null) continue;
            String detail = kind.optString("id") + " · " + Local.of("цена") + " " + kind.optInt("price")
                    + (kind.optInt("total") > 0
                       ? " · " + Local.of("осталось") + " " + kind.optInt("left") + "/" + kind.optInt("total")
                       : " · " + Local.of("без лимита"))
                    + (kind.optBoolean("live") ? "" : " · " + Local.of("снят с продажи"));
            panel.item("redeem", kind.optString("title", kind.optString("id")), detail, "edit",
                    () -> priceDialog(c, kind));
        }
        panel.quiet(Text.CLOSE, null).show();
    }

    private static void priceDialog(final Context c, final JSONObject kind) {
        final String id = kind.optString("id");
        final Panel panel = Panel.with(c, Skin.remembered(c), kind.optString("title", id))
                .text(id + " · " + Local.of("нынешняя цена") + " " + kind.optInt("price"));
        final android.widget.EditText price = panel.field(Local.of("Цена"));
        price.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        price.setText(String.valueOf(kind.optInt("price")));
        panel.primaryKeepOpen(Local.of("Сохранить"), () -> {
            final int many;
            try {
                many = Math.max(0, Integer.parseInt(price.getText().toString().trim()));
            } catch (NumberFormatException bad) {
                Screen.say(Local.of("Это не число"));
                return;
            }
            panel.busy(true, null);
            Net.away("admin kindprice", () -> {
                try {
                    AdminDevice.act("kindprice", new JSONObject().put("kind", id).put("price", many));
                    MAIN.post(() -> { panel.close(); tilcayoManager(c); });
                } catch (AdminDevice.Refused refused) {
                    MAIN.post(() -> {
                        panel.busy(false, null);
                        if ("device".equals(refused.why)) approve(c, () -> tilcayoManager(c));
                        else say(refused.why);
                    });
                } catch (Throwable error) {
                    Diary.note("admin kindprice: " + error);
                    MAIN.post(() -> { panel.busy(false, Text.ADMIN_FAILED); });
                }
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    // --------------------------------------------------- the same, from the page

    /** Coins for an id typed in on the admin page: the sheet needs no profile open. */
    static void coinsById(final Context c) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Коины по ID"))
                .text(Local.of("ID профиля и сумму. Минус — снять."));
        final android.widget.EditText who = panel.field(Local.of("ID профиля"));
        who.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        final android.widget.EditText amount = panel.field(Local.of("Сумма"));
        amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        panel.primaryKeepOpen(Local.of("Выполнить"), () -> {
            String target = who.getText().toString().trim();
            if (!validUid(target)) { Screen.say(Local.of("Это не числовой ID")); return; }
            final int many;
            try {
                many = Integer.parseInt(amount.getText().toString().trim());
            } catch (NumberFormatException bad) {
                Screen.say(Local.of("Это не число"));
                return;
            }
            if (many == 0) { Screen.say(Local.of("Ноль не бывает")); return; }
            panel.busy(true, null);
            Net.away("admin coinsgive", () -> {
                try {
                    JSONObject said = AdminDevice.act("coinsgive",
                            new JSONObject().put("target", target).put("amount", many));
                    Badges.refresh();
                    MAIN.post(() -> {
                        panel.close();
                        Screen.say(Local.of("Коины: ") + said.optLong("balance"));
                    });
                } catch (AdminDevice.Refused refused) {
                    MAIN.post(() -> {
                        panel.busy(false, null);
                        if ("device".equals(refused.why)) approve(c, () -> coinsById(c));
                        else say(refused.why);
                    });
                } catch (Throwable error) {
                    Diary.note("admin coinsgive: " + error);
                    MAIN.post(() -> { panel.busy(false, Text.ADMIN_FAILED); });
                }
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    /** A gradient for an id typed in on the admin page. */
    static void gradientById(final Context c) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Градиент по ID"))
                .text(Local.of("ID профиля и цвета через запятую: FF0000, 00FF00."));
        final android.widget.EditText who = panel.field(Local.of("ID профиля"));
        who.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        final android.widget.EditText colours = panel.field(Local.of("Цвета"));
        panel.primaryKeepOpen(Local.of("Поставить"), () -> {
            String target = who.getText().toString().trim();
            if (!validUid(target)) { Screen.say(Local.of("Это не числовой ID")); return; }
            final JSONArray parsed = parseColours(colours.getText().toString());
            if (parsed == null) { Screen.say(Local.of("Нужно 2–5 цветов hex")); return; }
            panel.busy(true, null);
            Net.away("admin setgradient", () -> {
                try {
                    AdminDevice.act("setgradient", new JSONObject().put("target", target).put("colours", parsed));
                    Badges.refresh();
                    MAIN.post(() -> { panel.close(); Screen.say(Local.of("Градиент поставлен")); });
                } catch (AdminDevice.Refused refused) {
                    MAIN.post(() -> {
                        panel.busy(false, null);
                        if ("device".equals(refused.why)) approve(c, () -> gradientById(c));
                        else say(refused.why);
                    });
                } catch (Throwable error) {
                    Diary.note("admin setgradient: " + error);
                    MAIN.post(() -> { panel.busy(false, Text.ADMIN_FAILED); });
                }
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    /** A nickname font for an id typed in on the admin page. */
    static void fontById(final Context c) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Шрифт по ID"))
                .text(Local.of("ID профиля — дальше список шрифтов."));
        final android.widget.EditText who = panel.field(Local.of("ID профиля"));
        who.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        panel.primaryKeepOpen(Local.of("Далее"), () -> {
            final String target = who.getText().toString().trim();
            if (!validUid(target)) { Screen.say(Local.of("Это не числовой ID")); return; }
            panel.busy(true, null);
            Net.away("admin look", () -> {
                try {
                    JSONObject look = AdminDevice.act("look", new JSONObject().put("target", target));
                    MAIN.post(() -> { panel.close(); fontSheet(c, target, look); });
                } catch (AdminDevice.Refused refused) {
                    MAIN.post(() -> {
                        panel.busy(false, null);
                        if ("device".equals(refused.why)) approve(c, () -> fontById(c));
                        else say(refused.why);
                    });
                } catch (Throwable error) {
                    Diary.note("admin look: " + error);
                    MAIN.post(() -> { panel.busy(false, Text.ADMIN_FAILED); });
                }
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    private static void fontSheet(final Context c, final String target, final JSONObject look) {
        Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Шрифты ника"));
        panel.subtitle(target);
        Set<String> heldFonts = new HashSet<>();
        JSONArray wornFonts = look.optJSONArray("fonts");
        if (wornFonts != null) for (int i = 0; i < wornFonts.length(); i++) heldFonts.add(wornFonts.optString(i));
        panel.section(null);
        for (final NickFonts.Font font : NickFonts.all()) {
            if (font == null || (font.file != null && font.file.startsWith(Badges.SERVER))) continue;
            final boolean hasFont = heldFonts.contains(font.id);
            panel.option(font.title.length() > 0 ? font.title : font.id, hasFont, false, () -> {
                Net.away("admin font", () -> {
                    try {
                        JSONObject fresh = AdminDevice.act(hasFont ? "fonttake" : "fontgive",
                                new JSONObject().put("target", target).put("font", font.id));
                        Badges.refresh();
                        MAIN.post(() -> fontSheet(c, target, fresh));
                    } catch (Throwable error) {
                        Diary.note("admin font: " + error);
                        MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
                    }
                });
            });
        }
        panel.quiet(Text.CLOSE, null).show();
    }

    /** An avatar frame for an id typed in on the admin page. */
    static void frameById(final Context c) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Рамка по ID"))
                .text(Local.of("ID профиля — дальше список рамок."));
        final android.widget.EditText who = panel.field(Local.of("ID профиля"));
        who.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        panel.primaryKeepOpen(Local.of("Далее"), () -> {
            final String target = who.getText().toString().trim();
            if (!validUid(target)) { Screen.say(Local.of("Это не числовой ID")); return; }
            panel.busy(true, null);
            Net.away("admin look", () -> {
                try {
                    JSONObject look = AdminDevice.act("look", new JSONObject().put("target", target));
                    MAIN.post(() -> { panel.close(); frameSheet(c, target, look); });
                } catch (AdminDevice.Refused refused) {
                    MAIN.post(() -> {
                        panel.busy(false, null);
                        if ("device".equals(refused.why)) approve(c, () -> frameById(c));
                        else say(refused.why);
                    });
                } catch (Throwable error) {
                    Diary.note("admin look: " + error);
                    MAIN.post(() -> { panel.busy(false, Text.ADMIN_FAILED); });
                }
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    private static void frameSheet(final Context c, final String target, final JSONObject look) {
        Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Рамки аватарки"));
        panel.subtitle(target);
        Set<String> heldFrames = new HashSet<>();
        JSONArray wornFrames = look.optJSONArray("frames");
        if (wornFrames != null) for (int i = 0; i < wornFrames.length(); i++) heldFrames.add(wornFrames.optString(i));
        panel.section(null);
        for (final Frames.Frame frame : Frames.all()) {
            if (frame == null || (frame.image != null && frame.image.startsWith(Badges.SERVER))) continue;
            final boolean hasFrame = heldFrames.contains(frame.id);
            panel.option(frame.title.length() > 0 ? frame.title : frame.id, hasFrame, false, () -> {
                Net.away("admin frame", () -> {
                    try {
                        JSONObject fresh = AdminDevice.act(hasFrame ? "frametake" : "framegive",
                                new JSONObject().put("target", target).put("frame", frame.id));
                        Badges.refresh();
                        MAIN.post(() -> frameSheet(c, target, fresh));
                    } catch (Throwable error) {
                        Diary.note("admin frame: " + error);
                        MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
                    }
                });
            });
        }
        panel.quiet(Text.CLOSE, null).show();
    }

    // ------------------------------------------------------ the badge maker

    /** What the maker is holding between the form and the picture that arrives. */
    private static volatile String madeId = "";
    private static volatile String madeTitle = "";
    private static volatile byte[] madeIcon;

    static final int PICK_ICON = 0x4342; // "CB" — the icon for a badge being made
    static final int PICK_GIFT = 0x4343; // "CG" — the picture for a gift being made

    /** Make a badge from inside the mod: id, title, and a picture from the phone. */
    static void createBadge(final Context c) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Новый бейдж"));
        panel.text(Local.of("id — латиницей, название — как увидят все."));
        final android.widget.EditText id = panel.field(Local.of("id значка"));
        final android.widget.EditText title = panel.field(Local.of("Название"));
        final android.widget.EditText description = panel.field(Local.of("Описание"));
        final android.widget.EditText picture = panel.field(Local.of("Иконка (фото)"));
        picture.setFocusable(false);
        picture.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                ((Activity) c).startActivityForResult(intent, PICK_ICON);
            } catch (Throwable error) {
                Screen.say(Text.ADMIN_FAILED);
            }
        });
        panel.primaryKeepOpen(Text.ADMIN_CONFIRM, () -> {
            madeId = id.getText().toString().trim().toLowerCase(Locale.ROOT);
            madeTitle = title.getText().toString().trim();
            if (madeIcon == null || madeIcon.length == 0) {
                Screen.say(Local.of("Сначала выбери иконку"));
                return;
            }
            panel.busy(true, null);
            final String givenId = madeId, givenTitle = madeTitle;
            final String givenText = description.getText().toString().trim();
            final byte[] givenIcon = madeIcon;
            Net.away("admin createbadge", () -> {
                String trouble = null;
                boolean device = false;
                try {
                    JSONObject args = new JSONObject()
                            .put("badge", givenId).put("title", givenTitle).put("text", givenText)
                            .put("icon", Base64.encodeToString(givenIcon, Base64.NO_WRAP));
                    AdminDevice.act("createbadge", args);
                    Badges.refresh();
                } catch (AdminDevice.Refused refused) {
                    device = "device".equals(refused.why);
                    trouble = device ? null : Text.ADMIN_FAILED;
                } catch (Throwable error) {
                    Diary.note("admin createbadge: " + error);
                    trouble = Text.ADMIN_FAILED;
                }
                final String said = trouble;
                final boolean deviceNeed = device;
                MAIN.post(() -> {
                    if (deviceNeed) {
                        // the phone is not approved yet: approve it, then make the badge again
                        panel.busy(false, null);
                        approve(c, () -> createBadge(c));
                        return;
                    }
                    if (said != null) { panel.busy(false, said); return; }
                    madeIcon = null;
                    panel.close();
                    Screen.say(Local.of("Бейдж создан: ") + givenId);
                });
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    // ------------------------------------------------------- the gift maker

    /** What the gift maker is holding between the form and the picture that arrives. */
    private static volatile String giftId = "";
    private static volatile String giftTitle = "";
    private static volatile int giftPrice;
    private static volatile byte[] giftIcon;

    /** Make a gift kind from inside the mod: id, title, price, a picture from the phone. */
    static void createGift(final Context c) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Новый подарок"));
        panel.text(Local.of("id — латиницей, название — как увидят все, цена — в коинах."));
        final android.widget.EditText id = panel.field(Local.of("id подарка"));
        final android.widget.EditText title = panel.field(Local.of("Название"));
        final android.widget.EditText price = panel.field(Local.of("Цена"));
        price.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        final android.widget.EditText picture = panel.field(Local.of("Картинка (фото)"));
        picture.setFocusable(false);
        picture.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                ((Activity) c).startActivityForResult(intent, PICK_GIFT);
            } catch (Throwable error) {
                Screen.say(Text.ADMIN_FAILED);
            }
        });
        panel.primaryKeepOpen(Text.ADMIN_CONFIRM, () -> {
            giftId = id.getText().toString().trim().toLowerCase(Locale.ROOT);
            giftTitle = title.getText().toString().trim();
            try {
                giftPrice = Math.max(0, Integer.parseInt(price.getText().toString().trim()));
            } catch (NumberFormatException bad) {
                giftPrice = 0;
            }
            if (giftIcon == null || giftIcon.length == 0) {
                Screen.say(Local.of("Сначала выбери картинку"));
                return;
            }
            panel.busy(true, null);
            final String givenId = giftId, givenTitle = giftTitle;
            final int givenPrice = giftPrice;
            final byte[] givenIcon = giftIcon;
            Net.away("admin creategift", () -> {
                String trouble = null;
                boolean device = false;
                try {
                    JSONObject args = new JSONObject()
                            .put("gift", givenId).put("title", givenTitle).put("price", givenPrice)
                            .put("icon", Base64.encodeToString(givenIcon, Base64.NO_WRAP));
                    AdminDevice.act("creategift", args);
                    // the shop reads kinds with a cache: read them again for the new one
                    Presents.loadKinds(true, null);
                } catch (AdminDevice.Refused refused) {
                    device = "device".equals(refused.why);
                    trouble = device ? null : Text.ADMIN_FAILED;
                } catch (Throwable error) {
                    Diary.note("admin creategift: " + error);
                    trouble = Text.ADMIN_FAILED;
                }
                final String said = trouble;
                final boolean deviceNeed = device;
                MAIN.post(() -> {
                    if (deviceNeed) {
                        // the phone is not approved yet: approve it, then make the gift again
                        panel.busy(false, null);
                        approve(c, () -> createGift(c));
                        return;
                    }
                    if (said != null) { panel.busy(false, said); return; }
                    giftIcon = null;
                    panel.close();
                    Screen.say(Local.of("Подарок создан: ") + givenId);
                });
            });
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    /** The picture is in: square it, shrink it, keep it for the form it came from. */
    static void picked(final Context c, Uri source) {
        picked(c, source, false);
    }

    static void picked(final Context c, Uri source, final boolean gift) {
        Net.away("badge icon", () -> {
            byte[] png = null;
            try (InputStream in = c.getContentResolver().openInputStream(source)) {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(in, null, bounds);
                int sample = 1;
                while (Math.min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 512) sample *= 2;
                BitmapFactory.Options decode = new BitmapFactory.Options();
                decode.inSampleSize = sample;
                Bitmap whole;
                try (InputStream again = c.getContentResolver().openInputStream(source)) {
                    whole = BitmapFactory.decodeStream(again, null, decode);
                }
                if (whole != null) {
                    int side = Math.min(whole.getWidth(), whole.getHeight());
                    Bitmap square = Bitmap.createBitmap(whole, (whole.getWidth() - side) / 2,
                            (whole.getHeight() - side) / 2, side, side);
                    Bitmap small = Bitmap.createScaledBitmap(square, 256, 256, true);
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    small.compress(Bitmap.CompressFormat.PNG, 100, out);
                    png = out.toByteArray();
                }
            } catch (Throwable error) {
                Diary.note("badge icon: " + error);
            }
            if (gift) giftIcon = png;
            else madeIcon = png;
            final byte[] done = png;
            MAIN.post(() -> {
                if (done == null) Screen.say(Text.ADMIN_FAILED);
                else Screen.say(Local.of("Иконка готова"));
            });
        });
    }

    // -------------------------------------------------------- the journal

    /** Everything the owner's phones have done, newest first. */
    static void journal(final Context c) {
        Net.away("admin journal", () -> {
            try {
                JSONObject said = AdminDevice.act("journal", null);
                MAIN.post(() -> sheetJournal(c, said.optJSONArray("journal")));
            } catch (AdminDevice.Refused refused) {
                if ("device".equals(refused.why)) approve(c, () -> journal(c));
                else MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin journal: " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    private static void sheetJournal(final Context c, JSONArray list) {
        Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Журнал админки"));
        panel.section(null);
        if (list != null) for (int i = 0; i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            String text = one.optString("text", "");
            long at = one.optLong("at", 0) * 1000L;
            String when = new java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.getDefault())
                    .format(new java.util.Date(at));
            panel.item("timeline", text.length() > 46 ? text.substring(0, 46) + "…" : text, when, "close", null);
        }
        if (list == null || list.length() == 0) {
            panel.item("timeline", Local.of("Пока пусто"), null, "close", null);
        }
        panel.quiet(Text.CLOSE, null).show();
    }

    // ------------------------------------------------- giving by id, and the people

    /** Give badges without opening the person's profile first: an id in, the sheet out. */
    static void giveById(final Context c) {
        final Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Выдать по ID"));
        panel.text(Local.of("Вставь числовой ID профиля — откроется та же выдача, что и с профиля."));
        final android.widget.EditText who = panel.field(Local.of("ID профиля"));
        who.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        panel.primaryKeepOpen(Local.of("Открыть"), () -> {
            String target = who.getText().toString().trim();
            boolean digits = target.length() >= 6 && target.length() <= 24;
            for (int i = 0; digits && i < target.length(); i++) digits = Character.isDigit(target.charAt(i));
            if (!digits) {
                Screen.say(Local.of("Это не числовой ID"));
                return;
            }
            final String id = target;
            panel.close();
            open(c, id, null);
        });
        panel.quiet(Text.CANCEL, null).show();
    }

    /**
     * The people the server has met, as TikTok lists people: the avatar, the
     * nickname in bold, "@name · id" under it. Tap one and the same sheet as
     * from their profile opens. The avatars are fetched before the sheet is
     * built, so nobody stares at placeholders.
     */
    static void users(final Context c) {
        Net.away("admin users", () -> {
            try {
                JSONObject said = AdminDevice.act("users", null);
                final JSONArray list = said.optJSONArray("users");
                if (list != null) {
                    for (int i = 0; i < list.length(); i++) {
                        JSONObject one = list.optJSONObject(i);
                        if (one == null) continue;
                        String url = one.optString("avatar", "");
                        if (url.length() > 0) Badges.picture(c, url);
                    }
                    long until = System.currentTimeMillis() + 6000;
                    boolean ready = false;
                    while (System.currentTimeMillis() < until && !ready) {
                        ready = true;
                        for (int i = 0; i < list.length(); i++) {
                            JSONObject one = list.optJSONObject(i);
                            if (one == null) continue;
                            String url = one.optString("avatar", "");
                            if (url.length() > 0 && Badges.picture(c, url) == null) ready = false;
                        }
                        if (!ready) {
                            try { Thread.sleep(150); } catch (InterruptedException stop) { break; }
                        }
                    }
                }
                MAIN.post(() -> listUsers(c, list));
            } catch (AdminDevice.Refused refused) {
                if ("device".equals(refused.why)) approve(c, () -> users(c));
                else MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin users: " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    private static void listUsers(final Context c, JSONArray list) {
        Panel panel = Panel.with(c, Skin.remembered(c), Local.of("Пользователи ChromaTok"));
        panel.section(null);
        if (list != null) for (int i = 0; i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            final String uid = one.optString("uid", "");
            if (uid.length() == 0) continue;
            String username = one.optString("username", "");
            String nickname = one.optString("nickname", "");
            String title = nickname.length() > 0 ? nickname
                    : username.length() > 0 ? "@" + username : uid;
            String detail = username.length() > 0 ? "@" + username + " · " + uid : uid;
            String url = one.optString("avatar", "");
            Bitmap face = url.length() == 0 ? null : Badges.picture(c, url);
            panel.person(title, detail, face, () -> open(c, uid, null));
        }
        if (list == null || list.length() == 0) {
            panel.item("people", Local.of("Пока пусто"), null, "close", null);
        }
        panel.quiet(Text.CLOSE, null).show();
    }

    // ---------------------------------------------------------- the phones

    /** The phones that may use the admin, from the settings: any can be struck off. */
    static void devices(final Context c) {
        Net.away("admin devices", () -> {
            try {
                JSONObject said = AdminDevice.act("devices", null);
                MAIN.post(() -> listDevices(c, said.optJSONArray("devices")));
            } catch (AdminDevice.Refused refused) {
                if ("device".equals(refused.why)) approve(c, () -> devices(c));
                else MAIN.post(() -> say(refused.why));
            } catch (Throwable error) {
                Diary.note("admin devices: " + error);
                MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
            }
        });
    }

    private static void listDevices(final Context c, JSONArray list) {
        Panel panel = Panel.with(c, Skin.remembered(c), Text.ADMIN_DEVICES);
        panel.section(null);
        if (list != null) for (int i = 0; i < list.length(); i++) {
            final JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            String detail = one.optBoolean("this") ? Text.ADMIN_THIS
                    : one.optBoolean("approved") ? one.optString("id") : Text.ADMIN_WAITING;
            final String name = one.optString("name", "?");
            panel.item("fingerprint", name, detail, "close", () -> {
                Panel sure = Panel.with(c, Skin.remembered(c), Text.ADMIN_FORGET + "?").text(name);
                sure.primary(Text.ADMIN_FORGET, () -> Net.away("admin forget", () -> {
                    try {
                        AdminDevice.act("forget", new JSONObject().put("which", one.optString("id")));
                        MAIN.post(() -> devices(c));
                    } catch (Throwable error) {
                        Diary.note("admin forget: " + error);
                        MAIN.post(() -> Screen.say(Text.ADMIN_FAILED));
                    }
                }));
                sure.quiet(Text.CANCEL, null).show();
            });
        }
        panel.quiet(Text.CLOSE, null).show();
    }
}
