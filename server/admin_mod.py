"""The panel's powers from inside TikTok, for the owner, on a phone he approved.

Three things have to agree before anything is done:

- the account: proved by writing into its bio (``vouched``) and wearing the
  owner badge, the same as the old ``/verdict`` asked;
- the device: a key made in the phone's keystore, which never leaves it,
  shown to the server once and approved with a code sent to the owner's
  Telegram;
- the request: signed by that key, made in the last two minutes and never
  seen before.

A stolen token alone does nothing, and neither does a copied request. A lost
phone is struck off in the panel, or from another approved phone.
"""

import base64
import hashlib
import json
import os
import re
import secrets
import threading
import time

from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

#: how old a signed request may be, either way, in seconds
FRESH = 120
#: how long a code from Telegram is good for
CODE_LIVES = 600
#: wrong codes before a new one has to be asked for
CODE_TRIES = 5
#: at most one code a minute, so asking does not flood the chat
CODE_EVERY = 60

#: filled in by badges.py: connect, vouched, sane, telegram, owner_tg
use = {}


def prepare(db):
    db.executescript("""
        CREATE TABLE IF NOT EXISTS admin_device (
            id        TEXT PRIMARY KEY,
            uid       TEXT NOT NULL,
            key       TEXT NOT NULL,
            name      TEXT NOT NULL DEFAULT '',
            made      INTEGER NOT NULL,
            approved  INTEGER NOT NULL DEFAULT 0,
            code      TEXT NOT NULL DEFAULT '',
            code_made INTEGER NOT NULL DEFAULT 0,
            tries     INTEGER NOT NULL DEFAULT 0,
            last      INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE IF NOT EXISTS admin_nonce (
            nonce TEXT PRIMARY KEY,
            at    INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS admin_log (
            id     INTEGER PRIMARY KEY AUTOINCREMENT,
            user   TEXT NOT NULL DEFAULT '',
            action TEXT NOT NULL DEFAULT '',
            detail TEXT NOT NULL DEFAULT '',
            amount INTEGER NOT NULL DEFAULT 0,
            at     INTEGER NOT NULL DEFAULT 0
        );
    """)


def device_id(der):
    return hashlib.sha256(der).hexdigest()[:24]


def _tell(text):
    """A line to the owner's Telegram, without making the phone wait for it."""
    def send():
        try:
            use["telegram"]("sendMessage", chat_id=use["owner_tg"], text=text, parse_mode="HTML")
        except Exception:
            pass
    threading.Thread(target=send, daemon=True).start()


def _owner(db, uid):
    return db.execute("SELECT 1 FROM held WHERE uid = ? AND badge IN ('owner', 'chromaowner')", (uid,)).fetchone() is not None


def _escape(text):
    return str(text).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def device(body):
    """A phone asks to be the owner's: remembered, and a code goes to Telegram."""
    db = use["connect"]()
    try:
        uid = use["vouched"](db, body)
        if not uid:
            return 403, {"error": "prove"}
        if not _owner(db, uid):
            return 403, {"error": "owner only"}
        try:
            der = base64.b64decode(body.get("key", ""), validate=True)
            key = serialization.load_der_public_key(der)
        except Exception:
            return 400, {"error": "key"}
        if not isinstance(key, ec.EllipticCurvePublicKey) or key.curve.name != "secp256r1":
            return 400, {"error": "key"}
        which = device_id(der)
        name = " ".join(str(body.get("name") or "").split())[:60] or "?"
        now = int(time.time())
        row = db.execute("SELECT uid, approved, code_made FROM admin_device WHERE id = ?", (which,)).fetchone()
        if row and row[0] == uid and row[1]:
            return 200, {"state": "approved", "device": which}
        if row and row[0] != uid:
            return 403, {"error": "owner only"}
        if row and now - row[2] < CODE_EVERY:
            return 200, {"state": "code", "device": which}
        code = "%06d" % secrets.randbelow(1000000)
        db.execute("INSERT INTO admin_device (id, uid, key, name, made, code, code_made, tries)"
                   " VALUES (?, ?, ?, ?, ?, ?, ?, 0)"
                   " ON CONFLICT(id) DO UPDATE SET name=excluded.name, code=excluded.code,"
                   " code_made=excluded.code_made, tries=0",
                   (which, uid, base64.b64encode(der).decode(), name, now, code, now))
        db.commit()
        _tell("Админка ChromaTok просит устройство <b>%s</b>.\nКод: <code>%s</code>\n\n"
              "Если это не ты, никому его не показывай." % (_escape(name), code))
        return 200, {"state": "code", "device": which}
    finally:
        db.close()


def _signed(db, body):
    """The request inside, if the account, the device and the signature all agree."""
    text, sig = body.get("signed"), body.get("sig")
    if not isinstance(text, str) or not isinstance(sig, str) or len(text) > 400000:
        return None, None, (400, {"error": "signed"})
    try:
        said = json.loads(text)
    except ValueError:
        return None, None, (400, {"error": "signed"})
    if not isinstance(said, dict):
        return None, None, (400, {"error": "signed"})
    # an icon rides along only on the ops that make a badge or a gift; every
    # other request stays small, signature or not
    if said.get("op") not in ("createbadge", "creategift") and len(text) > 4096:
        return None, None, (400, {"error": "signed"})
    uid = use["vouched"](db, said)
    if not uid:
        return None, None, (403, {"error": "prove"})
    if not _owner(db, uid):
        return None, None, (403, {"error": "owner only"})
    row = db.execute("SELECT id, uid, key, approved, code, code_made, tries, name FROM admin_device WHERE id = ?",
                     (str(said.get("device", "")),)).fetchone()
    if not row or row[1] != uid:
        return None, None, (403, {"error": "device"})
    now = int(time.time())
    at = said.get("at")
    if not isinstance(at, int) or abs(now - at) > FRESH:
        return None, None, (403, {"error": "late"})
    try:
        key = serialization.load_der_public_key(base64.b64decode(row[2]))
        key.verify(base64.b64decode(sig), text.encode("utf-8"), ec.ECDSA(hashes.SHA256()))
    except (InvalidSignature, ValueError, TypeError):
        return None, None, (403, {"error": "signature"})
    nonce = str(said.get("nonce", ""))
    if not 16 <= len(nonce) <= 64:
        return None, None, (400, {"error": "nonce"})
    db.execute("DELETE FROM admin_nonce WHERE at < ?", (now - 2 * FRESH,))
    try:
        db.execute("INSERT INTO admin_nonce (nonce, at) VALUES (?, ?)", (nonce, now))
    except Exception:
        return None, None, (403, {"error": "again"})
    db.execute("UPDATE admin_device SET last = ? WHERE id = ?", (now, row[0]))
    db.commit()
    return said, row, None


#: profile pages read off TikTok, kept a while so the people list is one
#: slow pass and then fast: (when, profile-or-None) by account id
_WHO = {}
_WHO_LIVES = 12 * 3600


def _who(uid, name):
    """A public profile behind an id (nickname, @name, avatar), or None."""
    known = _WHO.get(uid)
    if known and time.time() - known[0] < _WHO_LIVES:
        return known[1]
    who = None
    try:
        import tiktok
        found = tiktok.profile(name, patience=10) if name else None
        if not found or str(found.get("uid")) != uid:
            found = tiktok.behind(uid, patience=10)
        if found and str(found.get("uid")) == uid:
            who = found
    except Exception:
        pass
    if len(_WHO) > 1000:
        _WHO.clear()
    _WHO[uid] = (time.time(), who)
    return who


def _tilcayo_kinds(db):
    """The tilcayo kinds in the shop: what they cost and how many are left."""
    import presents
    out = []
    for r in db.execute("SELECT id, title, price, total, live FROM present_kind"
                        " WHERE id LIKE '%tilcayo%' ORDER BY price, id"):
        made = presents.made_count(db, r[0])
        out.append({"id": r[0], "title": r[1], "price": r[2], "total": r[3],
                    "live": bool(r[4]), "made": made,
                    "left": (r[3] - made if r[3] > 0 else 0)})
    return out


def _presents_of(db, uid):
    """What somebody owns from the shop, newest first."""
    return [{"id": r[0], "kind": r[1], "num": r[2], "got_at": r[3],
             "title": r[4] or r[1], "price": r[5]} for r in db.execute(
        "SELECT p.id, p.kind, p.num, p.got_at, k.title, k.price FROM present p"
        " LEFT JOIN present_kind k ON k.id = p.kind WHERE p.owner = ?"
        " ORDER BY p.got_at DESC LIMIT 50", (uid,))]


def _log(db, user, action, detail):
    """One line in the journal the panel shows: who did what to whom."""
    db.execute("INSERT INTO admin_log (user, action, detail, amount, at) VALUES (?, ?, ?, 0, ?)",
               (user, action, detail, int(time.time())))


def act(body):
    """One signed request from an owner's phone."""
    db = use["connect"]()
    try:
        said, row, refused = _signed(db, body)
        if refused:
            return refused
        op = said.get("op")
        if op == "confirm":
            code, out = _confirm(db, row, str(said.get("code", "")))
            if code == 200:
                _log(db, row[1], "confirm", "устройство подтверждено: %s" % row[7])
                db.commit()
            return code, out
        if not row[3]:
            return 403, {"error": "device"}
        target = str(said.get("target", ""))
        if op in ("look", "give", "take", "verdict", "gradient", "perk", "presentgive",
                  "presenttake", "coinsgive", "fontgive", "fonttake", "setgradient", "presentsof",
                  "framegive", "frametake") \
                and not use["sane"](target):
            return 400, {"error": "target"}
        device_name = row[7]
        if op == "look":
            return 200, _look(db, target)
        if op == "give" or op == "take":
            badge = str(said.get("badge", ""))
            if not db.execute("SELECT 1 FROM badge WHERE id = ?", (badge,)).fetchone():
                return 400, {"error": "badge"}
            if op == "give":
                db.execute("INSERT OR IGNORE INTO held (uid, badge, given_at) VALUES (?, ?, ?)",
                           (target, badge, int(time.time())))
                if use.get("granted"):
                    use["granted"](db, target, badge)
            else:
                db.execute("DELETE FROM held WHERE uid = ? AND badge = ?", (target, badge))
            db.commit()
            _log(db, row[1], op, "%s значок %s → %s" % ("выдан" if op == "give" else "снят", badge, target))
            db.commit()
            _tell("Админка (%s): %s значок <b>%s</b> → <code>%s</code>"
                  % (_escape(device_name), "выдан" if op == "give" else "снят", _escape(badge), target))
            return 200, _look(db, target)
        if op == "verdict":
            good = said.get("good")
            if good is None:
                db.execute("DELETE FROM verdict WHERE uid = ?", (target,))
            else:
                reason = " ".join(str(said.get("reason") or "").split())[:300]
                db.execute("INSERT INTO verdict (uid, good, reason, at) VALUES (?, ?, ?, ?)"
                           " ON CONFLICT(uid) DO UPDATE SET good=excluded.good,"
                           " reason=excluded.reason, at=excluded.at",
                           (target, 1 if good else 0, reason, int(time.time())))
            db.commit()
            _log(db, row[1], "verdict",
                 "метка снята → %s" % target if good is None else
                 "%s → %s: %s" % ("хороший" if good else "плохой", target,
                                  " ".join(str(said.get("reason") or "").split())[:80]))
            db.commit()
            return 200, _look(db, target)
        if op == "perk":
            perk = str(said.get("perk", ""))
            if perk != "gradient":
                return 400, {"error": "perk"}
            if said.get("on"):
                db.execute("INSERT OR IGNORE INTO perk (uid, perk, given_at) VALUES (?,?,?)", (target, perk, int(time.time())))
            else:
                db.execute("DELETE FROM perk WHERE uid = ? AND perk = ?", (target, perk))
            db.commit()
            _log(db, row[1], "perk", "доступ к градиенту %s → %s" % ("выдан" if said.get("on") else "снят", target))
            db.commit()
            _tell("Админка (%s): доступ к градиенту %s → <code>%s</code>"
                  % (_escape(device_name), "выдан" if said.get("on") else "снят", target))
            return 200, _look(db, target)
        if op == "gradient":
            db.execute("DELETE FROM gradient WHERE uid = ?", (target,))
            db.commit()
            _log(db, row[1], "gradient", "градиент очищен → %s" % target)
            db.commit()
            return 200, _look(db, target)
        if op == "devices":
            rows = db.execute("SELECT id, name, approved, made, last FROM admin_device WHERE uid = ?"
                              " ORDER BY made", (row[1],)).fetchall()
            return 200, {"devices": [{"id": r[0], "name": r[1], "approved": bool(r[2]), "made": r[3],
                                      "last": r[4], "this": r[0] == row[0]} for r in rows]}
        if op == "forget":
            gone = str(said.get("which", ""))
            db.execute("DELETE FROM admin_device WHERE id = ? AND uid = ?", (gone, row[1]))
            db.commit()
            _log(db, row[1], "forget", "устройство отключено: %s" % gone)
            db.commit()
            _tell("Админка: устройство <code>%s</code> отключено с %s" % (_escape(gone), _escape(device_name)))
            return 200, {"ok": True}
        if op == "journal":
            rows = db.execute("SELECT action, detail, at FROM admin_log ORDER BY id DESC LIMIT 60").fetchall()
            return 200, {"journal": [{"at": r[2], "text": "%s · %s" % (r[0], r[1])} for r in rows]}
        if op == "users":
            # people who actually use the mod: a proved account, or one the
            # server has met since -- earning coins, holding a present, given
            # a badge by hand. The seed's own rows (one shared given_at, from
            # the old file) are not people here. Public bits only: the
            # profile page says the nickname, the @name and the avatar.
            batch = db.execute("SELECT given_at, COUNT(*) AS c FROM held"
                               " GROUP BY given_at ORDER BY c DESC LIMIT 1").fetchone()
            seed_at = batch[0] if batch and batch[1] >= 10 else 0
            rows = db.execute(
                "SELECT u.uid, o.name, o.proved FROM ("
                " SELECT uid FROM owner WHERE proved = 1"
                " UNION SELECT uid FROM coin_day"
                " UNION SELECT uid FROM coin_ledger"
                " UNION SELECT uid FROM present_face"
                " UNION SELECT uid FROM gradient"
                " UNION SELECT uid FROM perk"
                " UNION SELECT uid FROM held WHERE given_at != ?"
                ") u LEFT JOIN owner o ON o.uid = u.uid"
                " ORDER BY COALESCE(o.proved, 0) DESC, COALESCE(o.proved_at, 0) DESC, u.uid"
                " LIMIT 200", (seed_at,)).fetchall()
            heldmap = {uid: [b for (b,) in db.execute(
                "SELECT badge FROM held WHERE uid = ? ORDER BY place, given_at", (uid,))]
                for uid, _n, _p in rows}

            def build(item):
                uid, name, proved = item
                who = _who(uid, name or "") or {}
                return {"uid": uid, "proved": bool(proved), "badges": heldmap.get(uid, []),
                        "nickname": who.get("nickname") or "",
                        "username": who.get("username") or name or "",
                        "avatar": who.get("avatar") or ""}

            from concurrent.futures import ThreadPoolExecutor
            with ThreadPoolExecutor(max_workers=6) as pool:
                people = list(pool.map(build, rows))
            _log(db, row[1], "users", "список пользователей (%d)" % len(people))
            db.commit()
            return 200, {"users": people}
        if op == "tilcayo":
            return 200, {"kinds": _tilcayo_kinds(db)}
        if op == "kindprice":
            kind = str(said.get("kind") or "")
            try:
                price = max(0, min(1000000, int(said.get("price"))))
            except (TypeError, ValueError):
                return 400, {"error": "price"}
            if not db.execute("SELECT 1 FROM present_kind WHERE id = ?"
                              " AND id LIKE '%tilcayo%'", (kind,)).fetchone():
                return 400, {"error": "kind"}
            db.execute("UPDATE present_kind SET price = ? WHERE id = ?", (price, kind))
            db.commit()
            _log(db, row[1], "kindprice", "цена %s → %d" % (kind, price))
            db.commit()
            _tell("Админка (%s): цена %s → <b>%d</b>" % (_escape(device_name), _escape(kind), price))
            return 200, {"kinds": _tilcayo_kinds(db)}
        if op == "presentgive":
            kind = str(said.get("kind") or "")
            if not db.execute("SELECT 1 FROM present_kind WHERE id = ?"
                              " AND id LIKE '%tilcayo%'", (kind,)).fetchone():
                return 400, {"error": "kind"}
            import presents
            made = presents.mint(db, kind, target, "admin", "", beyond=True)
            if not made:
                return 400, {"error": "kind"}
            db.commit()
            _log(db, row[1], "presentgive", "выдан %s #%d → %s" % (kind, made["num"], target))
            db.commit()
            _tell("Админка (%s): выдан <b>%s #%d</b> → <code>%s</code>"
                  % (_escape(device_name), _escape(kind), made["num"], target))
            return 200, {"ok": True, "present": made, "presents": _presents_of(db, target)}
        if op == "presenttake":
            try:
                pid = int(said.get("present"))
            except (TypeError, ValueError):
                return 400, {"error": "present"}
            found = db.execute("SELECT kind, num FROM present WHERE id = ? AND owner = ?",
                               (pid, target)).fetchone()
            if not found:
                return 400, {"error": "present"}
            import presents
            presents.log(db, pid, "admin_take", target, "")
            db.execute("DELETE FROM present WHERE id = ?", (pid,))
            db.commit()
            _log(db, row[1], "presenttake", "забран %s #%d ← %s" % (found[0], found[1], target))
            db.commit()
            _tell("Админка (%s): забран <b>%s #%d</b> ← <code>%s</code>"
                  % (_escape(device_name), _escape(found[0]), found[1], target))
            return 200, {"ok": True, "presents": _presents_of(db, target)}
        if op == "presentsof":
            return 200, {"presents": _presents_of(db, target)}
        if op == "coinsgive":
            try:
                amount = int(said.get("amount"))
            except (TypeError, ValueError):
                return 400, {"error": "amount"}
            if amount == 0 or abs(amount) > 1000000:
                return 400, {"error": "amount"}
            import coins
            coins.add(db, target, amount, "admin", "админка ChromaTok")
            db.commit()
            _log(db, row[1], "coinsgive", "%+d коинов → %s" % (amount, target))
            db.commit()
            _tell("Админка (%s): <b>%+d</b> коинов → <code>%s</code>"
                  % (_escape(device_name), amount, target))
            return 200, {"ok": True, "balance": coins.balance(db, target)}
        if op == "fontgive" or op == "fonttake":
            import fonts
            font = str(said.get("font") or "")
            if op == "fontgive":
                if not fonts.give(db, target, font):
                    return 400, {"error": "font"}
            else:
                fonts.take(db, target, font)
            db.commit()
            _log(db, row[1], op, "шрифт %s %s → %s" % (font, "выдан" if op == "fontgive" else "снят", target))
            db.commit()
            return 200, _look(db, target)
        if op == "framegive" or op == "frametake":
            frame = str(said.get("frame") or "")
            if not db.execute("SELECT 1 FROM frame WHERE id = ?", (frame,)).fetchone():
                return 400, {"error": "frame"}
            if op == "framegive":
                db.execute("INSERT OR IGNORE INTO frame_given (uid, frame, given_at)"
                           " VALUES (?,?,?)", (target, frame, int(time.time())))
            else:
                db.execute("DELETE FROM frame_given WHERE uid = ? AND frame = ?", (target, frame))
            db.commit()
            _log(db, row[1], op, "рамка %s %s → %s" % (frame, "выдана" if op == "framegive" else "снята", target))
            db.commit()
            return 200, _look(db, target)
        if op == "setgradient":
            asked = said.get("colours")
            if not isinstance(asked, list) or not 2 <= len(asked) <= 5:
                return 400, {"error": "colours"}
            colours = []
            for one in asked:
                clean = str(one).strip().lstrip("#").upper()
                if not re.fullmatch(r"[0-9A-F]{6}", clean):
                    return 400, {"error": "colours"}
                colours.append(clean)
            db.execute("INSERT INTO gradient (uid, colours, changed) VALUES (?,?,?)"
                       " ON CONFLICT(uid) DO UPDATE SET colours = excluded.colours,"
                       " changed = excluded.changed", (target, ",".join(colours), int(time.time())))
            db.execute("INSERT OR IGNORE INTO perk (uid, perk, given_at) VALUES (?, 'gradient', ?)",
                       (target, int(time.time())))
            db.commit()
            _log(db, row[1], "setgradient", "градиент %s → %s" % (",".join(colours), target))
            db.commit()
            return 200, _look(db, target)
        if op == "createbadge":
            badge_id = str(said.get("badge") or "").lower()
            title = " ".join(str(said.get("title") or "").split())[:60]
            if not re.fullmatch(r"[a-z0-9][a-z0-9_-]{1,39}", badge_id) or not title:
                return 400, {"error": "badge"}
            # one description, written into every language until it is translated
            text = " ".join(str(said.get("text") or "").split())[:300]
            try:
                raw = base64.b64decode(str(said.get("icon") or ""), validate=True)
            except Exception:
                return 400, {"error": "icon"}
            if len(raw) > 300000 or not raw.startswith(b"\x89PNG\r\n\x1a\n"):
                return 400, {"error": "icon"}
            icons = os.path.join(os.path.dirname(os.path.abspath(__file__)), "icons")
            with open(os.path.join(icons, badge_id + ".png"), "wb") as handle:
                handle.write(raw)
            db.execute(
                "INSERT OR REPLACE INTO badge (id, colour, image, title, title_ru, title_uk,"
                " text, text_ru, text_uk, button, claimable) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, '', 0)",
                (badge_id, "8DD1B0", badge_id + ".png", title, title, title, text, text, text))
            _log(db, row[1], "createbadge", "создан значок %s (%s)" % (badge_id, title))
            db.commit()
            _tell("Админка (%s): создан значок <b>%s</b> (%s)"
                  % (_escape(device_name), _escape(badge_id), _escape(title)))
            return 200, {"ok": True, "badge": badge_id}
        if op == "creategift":
            gift_id = str(said.get("gift") or "").lower()
            title = " ".join(str(said.get("title") or "").split())[:60]
            if not re.fullmatch(r"[a-z0-9][a-z0-9._-]{1,39}", gift_id) or not title:
                return 400, {"error": "gift"}
            try:
                price = max(0, int(said.get("price") or 0))
            except (TypeError, ValueError):
                return 400, {"error": "price"}
            try:
                raw = base64.b64decode(str(said.get("icon") or ""), validate=True)
            except Exception:
                return 400, {"error": "icon"}
            if len(raw) > 300000 or not raw.startswith(b"\x89PNG\r\n\x1a\n"):
                return 400, {"error": "icon"}
            colour = str(said.get("colour") or "").strip().lstrip("#").upper()
            if not re.fullmatch(r"[0-9A-F]{6}", colour):
                colour = "8DD1B0"
            import presents
            icons = os.path.join(os.path.dirname(os.path.abspath(__file__)), "icons")
            fields = {"id": gift_id, "title": title, "title_ru": title, "title_uk": title,
                      "colour": colour, "price": str(price), "total": "0", "collectible": ""}
            told = presents.save_kind(db, fields, raw, icons)
            if not str(told).startswith("подарок"):
                return 400, {"error": "gift"}
            _log(db, row[1], "creategift", "создан подарок %s (%s), %d коинов" % (gift_id, title, price))
            db.commit()
            _tell("Админка (%s): создан подарок <b>%s</b> (%s, %d коинов)"
                  % (_escape(device_name), _escape(gift_id), _escape(title), price))
            return 200, {"ok": True, "gift": gift_id}
        if str(op or "").startswith("mail_"):
            import mail
            code, out = mail.admin(db, op, said)
            if op == "mail_send" and code == 200:
                _tell("Админка (%s): письмо <b>%s</b> → %s" % (_escape(device_name), _escape(str(said.get("title") or "без заголовка")),
                      _escape(str(said.get("to") or "всем"))))
            return code, out
        return 400, {"error": "op"}
    finally:
        db.close()


def _confirm(db, row, code):
    if row[3]:
        return 200, {"state": "approved"}
    now = int(time.time())
    if not row[4] or now - row[5] > CODE_LIVES or row[6] >= CODE_TRIES:
        return 403, {"error": "expired"}
    if not secrets.compare_digest(row[4], code.strip()):
        db.execute("UPDATE admin_device SET tries = tries + 1 WHERE id = ?", (row[0],))
        db.commit()
        return 403, {"error": "wrong"}
    db.execute("UPDATE admin_device SET approved = 1, code = '' WHERE id = ?", (row[0],))
    db.commit()
    _tell("Админка ChromaTok: устройство <b>%s</b> подтверждено." % _escape(row[7]))
    return 200, {"state": "approved"}


def _look(db, target):
    held = [{"id": r[0], "shown": bool(r[1])} for r in
            db.execute("SELECT badge, shown FROM held WHERE uid = ? ORDER BY place, given_at", (target,))]
    verdict = db.execute("SELECT good, reason FROM verdict WHERE uid = ?", (target,)).fetchone()
    gradient = db.execute("SELECT colours FROM gradient WHERE uid = ?", (target,)).fetchone()
    colours = gradient[0].split(",") if gradient and gradient[0] else []
    owner = db.execute("SELECT proved, name FROM owner WHERE uid = ?", (target,)).fetchone()
    try:
        import coins
        balance = coins.balance(db, target)
    except Exception:
        balance = 0
    try:
        import fonts
        held_fonts = fonts.holds(db, target)
    except Exception:
        held_fonts = []
    return {
        "uid": target,
        "badges": held,
        "verdict": None if not verdict else {"good": bool(verdict[0]), "reason": verdict[1]},
        "gradient": bool(colours),
        "gradient_colours": colours,
        "perks": [p for (p,) in db.execute("SELECT perk FROM perk WHERE uid = ?", (target,))],
        "proved": bool(owner and owner[0]),
        "name": owner[1] if owner else "",
        "coins": balance,
        "fonts": held_fonts,
        "frames": [f for (f,) in db.execute(
            "SELECT frame FROM frame_given WHERE uid = ? ORDER BY given_at", (target,))],
        "presents": _presents_of(db, target),
        "tilcayo": _tilcayo_kinds(db),
    }


# ------------------------------------------------------------- the panel

def devices_all(db):
    return db.execute("SELECT id, uid, name, approved, made, last FROM admin_device ORDER BY made").fetchall()


def forget(db, which):
    db.execute("DELETE FROM admin_device WHERE id = ?", (which,))
    db.commit()
