#!/usr/bin/env python3
"""ChromaTok badge admin: a small panel to hand out and take back badges.

    python3 admin.py            listens on 127.0.0.1:8081

The password lives in admin.txt beside this file (created on first run with
a random one, printed to the log). Put a tunnel in front of the port to
reach it from outside; the panel is the only thing on that address.

Granting a badge is the same row badgectl writes: INSERT OR IGNORE INTO
held (uid, badge, given_at).
"""

import hashlib
import hmac
import html
import os
import re
import secrets
import sqlite3
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, quote, unquote, urlparse

import badges as service

HERE = os.path.dirname(os.path.abspath(__file__))
DBPASS = os.path.join(HERE, "admin.txt")
PORT = 8081


def password():
    try:
        with open(DBPASS, encoding="utf-8") as handle:
            current = handle.read().strip()
    except OSError:
        current = ""
    if not current:
        current = secrets.token_urlsafe(18)
        with open(DBPASS, "w", encoding="utf-8") as handle:
            handle.write(current + "\n")
        os.chmod(DBPASS, 0o600)
        print("admin password (also in admin.txt): %s" % current, flush=True)
    return current


def nopass():
    """Local-only mode: admin.txt contains just "nopass" — no login, the SSH
    tunnel (or the phone itself) is the only way in, and that is the auth."""
    try:
        with open(DBPASS, encoding="utf-8") as handle:
            return handle.read().strip() == "nopass"
    except OSError:
        return False


def token(pw):
    return hmac.new(pw.encode(), b"chromatok-admin", hashlib.sha256).hexdigest()


def esc(text):
    return html.escape(str(text or ""), quote=True)


PAGE = """<!doctype html><meta charset="utf-8"><title>ChromaTok badges</title>
<style>
*{box-sizing:border-box}
body{font-family:system-ui,sans-serif;background:linear-gradient(180deg,#17142a,#100e1a);color:#ece9f7;margin:0;padding:28px 16px 48px}
main{max-width:920px;margin:0 auto}
h1{font-size:24px;margin:0 0 4px;background:linear-gradient(90deg,#b7a6ff,#7dd3fc);-webkit-background-clip:text;background-clip:text;color:transparent}
h2{font-size:17px;margin:30px 0 4px}
.card{background:#221e31;border:1px solid #37304f;border-radius:16px;padding:16px;margin:12px 0;box-shadow:0 6px 20px #0006}
input,select,textarea{background:#17141f;color:#eee;border:1px solid #4b4468;border-radius:10px;padding:9px;margin:3px;width:100%}
input:focus,select:focus,textarea:focus{outline:2px solid #7c5cf0;border-color:transparent}
label{display:block;margin:8px 0}
button{background:linear-gradient(135deg,#8b5cf0,#6d5bff);color:#fff;border:0;border-radius:10px;padding:10px 18px;cursor:pointer;margin:4px 0;font-weight:600}
button:hover{filter:brightness(1.15)} button.bad{background:linear-gradient(135deg,#e05252,#c22e3f)}
.said{background:#1f4031;border:1px solid #35654c;border-radius:12px;padding:10px 14px;margin:12px 0}
.small{color:#a99fd0;font-size:13px} form.row{display:flex;gap:8px;align-items:end;flex-wrap:wrap} form.row>*{flex:1;min-width:180px}
.badges{display:grid;grid-template-columns:repeat(auto-fill,minmax(250px,1fr));gap:14px;margin:12px 0}
.badge{background:#221e31;border:1px solid #37304f;border-radius:16px;padding:16px;box-shadow:0 6px 20px #0006}
.badge .icon{width:60px;height:60px;object-fit:contain;background:#17141f;border-radius:14px;padding:6px}
.badge .noimg{width:60px;height:60px;display:flex;align-items:center;justify-content:center;background:#17141f;border-radius:14px;font-size:26px;color:#6a5f96}
.badge .id{font-weight:700;font-size:16px;margin-top:8px;overflow-wrap:anywhere}
.badge .title{color:#cbc3ea;margin:2px 0 8px}
.badge .uids{font-family:ui-monospace,monospace;font-size:11px;color:#9d93c4;overflow-wrap:anywhere;max-height:64px;overflow:auto;margin:8px 0}
.chip{display:inline-flex;align-items:center;gap:6px;border:1px solid #4b4468;border-radius:999px;padding:2px 10px;font-size:12px;color:#d8d2f2;text-decoration:none}
.chip i{width:10px;height:10px;border-radius:50%;display:inline-block}
.count{color:#8ee6b0;font-weight:600}
</style>
<h1>ChromaTok — бейджи</h1>
%(said)s
%(body)s
"""


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    # ------------------------------------------------------------ plumbing

    def send_page(self, body, said="", code=200, cookie=None):
        said_html = ('<p class="said">%s</p>' % esc(said)) if said else ""
        raw = PAGE.replace("%(said)s", said_html).replace("%(body)s", body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        if cookie:
            self.send_header("Set-Cookie", cookie)
        self.end_headers()
        self.wfile.write(raw)

    def go(self, said):
        """PRG: after a POST, bounce to the panel with the message in the URL,
        so a refresh or back-button never replays the action."""
        self.send_response(303)
        self.send_header("Location", "/?said=" + quote(said))
        self.send_header("Content-Length", "0")
        self.end_headers()

    def send_icon(self, name):
        name = os.path.basename(name)
        path = os.path.join(HERE, "icons", name)
        try:
            with open(path, "rb") as handle:
                raw = handle.read()
        except OSError:
            return self.send_page("", "нет файла %s" % name, code=404)
        types = {".png": "image/png", ".jpg": "image/jpeg", ".jpeg": "image/jpeg",
                 ".gif": "image/gif", ".webp": "image/webp", ".svg": "image/svg+xml"}
        ctype = types.get(os.path.splitext(name)[1].lower(), "application/octet-stream")
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Cache-Control", "private, max-age=300")
        self.end_headers()
        self.wfile.write(raw)

    def authed(self):
        if nopass():
            return True
        for piece in (self.headers.get("Cookie") or "").split(";"):
            name, _, value = piece.strip().partition("=")
            if name == "adm" and hmac.compare_digest(value, token(password())):
                return True
        return False

    def form(self):
        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length) if length else b""
        ctype = self.headers.get("Content-Type", "")
        if "multipart/form-data" in ctype:
            import cgi
            return cgi.FieldStorage(fp=_Bytes(body), headers=self.headers,
                                    environ={"REQUEST_METHOD": "POST", "CONTENT_TYPE": ctype})
        values = parse_qs(body.decode("utf-8", "replace"))
        return {name: vals[0] for name, vals in values.items()}

    def field(self, form, name):
        if isinstance(form, dict):
            return (form.get(name) or "").strip()
        try:
            return (form.getfirst(name) or "").strip()
        except Exception:
            return ""

    # ------------------------------------------------------------ the panel

    def do_GET(self):
        if not self.authed():
            return self.send_page(
                '<form method="post" class="card"><p>Пароль админки</p>'
                '<input type="password" name="password" autofocus>'
                '<button>Войти</button></form>')
        path = urlparse(self.path).path
        if path.startswith("/icon/"):
            return self.send_icon(unquote(path[len("/icon/"):]))
        query = parse_qs(urlparse(self.path).query)
        said = query.get("said", [""])[0]
        db = service.connect()
        try:
            badges = db.execute(
                "SELECT b.id, b.title_ru, b.title, b.colour, b.image, COUNT(h.uid)"
                " FROM badge b LEFT JOIN held h ON h.badge = b.id"
                " GROUP BY b.id ORDER BY b.id").fetchall()
            holders = {}
            for badge_id, uid in db.execute("SELECT badge, uid FROM held ORDER BY badge, uid"):
                holders.setdefault(badge_id, []).append(uid)
        finally:
            db.close()

        options = "".join('<option value="%s">%s</option>' % (esc(b[0]), esc(b[0])) for b in badges)
        cards = ""
        for badge_id, title_ru, title, colour, image, count in badges:
            uids = " ".join(esc(u) for u in holders.get(badge_id, []))
            if image:
                pic = '<img class="icon" src="/icon/%s" alt="">' % quote(image, safe="")
            else:
                pic = '<div class="noimg">?</div>'
            dot = ""
            if re.fullmatch(r"[0-9a-fA-F]{3,8}", colour or ""):
                dot = ' style="background:#%s"' % colour
            cards += ('<div class="badge">%s'
                      '<div class="id">%s</div>'
                      '<div class="title">%s</div>'
                      '<span class="chip"><i%s></i>#%s</span> '
                      '<span class="count">есть у: %d</span>'
                      '<div class="uids">%s</div>'
                      '<form method="post" action="/deletebadge" '
                      'onsubmit="return confirm(\'Удалить бейдж %s и все его выдачи? '
                      'Действие нельзя отменить.\')">'
                      '<input type="hidden" name="badge" value="%s">'
                      '<button class="bad">Удалить бейдж</button></form></div>'
                      % (pic, esc(badge_id), esc(title_ru or title), dot,
                         esc(colour), count, uids, esc(badge_id), esc(badge_id)))

        body = """
<h2>Выдать бейдж</h2>
<div class="card"><form method="post" action="/grant">
<p class="small">UID аккаунтов TikTok — по одному на строку, через запятую или пробел.</p>
<textarea name="uids" rows="3" placeholder="7551880794956989495"></textarea>
<label>Бейдж <select name="badge">%(options)s</select></label>
<button>Выдать</button></form></div>

<h2>Отобрать бейдж</h2>
<div class="card"><form method="post" action="/take" class="row">
<div><label>UID <input name="uids"></label></div>
<div><label>Бейдж <select name="badge">%(options)s</select></label></div>
<button class="bad">Отобрать</button></form></div>

<h2>Создать бейдж</h2>
<div class="card"><form method="post" action="/create" enctype="multipart/form-data">
<label>id (латиница, без пробелов) <input name="id" required placeholder="hero"></label>
<label>Название RU <input name="title_ru" required></label>
<label>Название EN <input name="title"></label>
<label>Название UK <input name="title_uk"></label>
<label>Цвет hex без # <input name="colour" placeholder="40E0D0"></label>
<label>Описание RU <input name="text_ru"></label>
<label>Описание EN <input name="text"></label>
<label>Картинка <input type="file" name="picture"> <span class="small">или имя готового файла:</span>
<input name="image" placeholder="sigma.png"></label>
<button>Создать</button></form></div>

<h2>Все бейджи</h2>
<div class="badges">%(cards)s</div>
<form method="post" action="/logout"><button>Выйти</button></form>
""" % {"options": options, "cards": cards}
        self.send_page(body, said)

    def do_POST(self):
        path = urlparse(self.path).path
        if path == "/login":
            form = self.form()
            if hmac.compare_digest(self.field(form, "password"), password()):
                cookie = "adm=%s; HttpOnly; Path=/; SameSite=Lax" % token(password())
                return self.send_page("<p>Входим…</p><script>location='/'</script>", cookie=cookie)
            return self.send_page('<p>Неверный пароль.</p><form method="post"><input type="password" name="password" autofocus><button>Войти</button></form>', code=403)
        if not self.authed():
            return self.send_page("<p>Сначала войди.</p>", code=401)
        if path == "/logout":
            return self.send_page("<p>Вышел.</p>", cookie="adm=; HttpOnly; Path=/; Max-Age=0")

        form = self.form()
        db = service.connect()
        try:
            now = int(time.time())
            if path == "/grant":
                badge = self.field(form, "badge")
                uids = re.split(r"[\s,;]+", self.field(form, "uids"))
                if not db.execute("SELECT 1 FROM badge WHERE id = ?", (badge,)).fetchone():
                    return self.go("нет бейджа %s" % badge)
                done = 0
                for uid in uids:
                    if uid.isdigit():
                        db.execute("INSERT OR IGNORE INTO held (uid, badge, given_at) VALUES (?, ?, ?)",
                                   (uid, badge, now))
                        done += 1
                db.commit()
                return self.go("выдано: %d (бейдж %s)" % (done, badge))
            if path == "/take":
                badge = self.field(form, "badge")
                uids = re.split(r"[\s,;]+", self.field(form, "uids"))
                done = 0
                for uid in uids:
                    if uid.isdigit():
                        db.execute("DELETE FROM held WHERE uid = ? AND badge = ?", (uid, badge))
                        done += 1
                db.commit()
                return self.go("отобрано у: %d (бейдж %s)" % (done, badge))
            if path == "/create":
                badge_id = self.field(form, "id").lower()
                if not re.fullmatch(r"[a-z0-9_-]{1,40}", badge_id):
                    return self.go("id: только латиница, цифры, _ и -")
                image = self.field(form, "image")
                try:
                    item = form["picture"]
                    if item is not None and getattr(item, "filename", None):
                        name = os.path.basename(item.filename)
                        with open(os.path.join(HERE, "icons", name), "wb") as handle:
                            handle.write(item.file.read())
                        image = name
                except Exception:
                    pass
                db.execute(
                    "INSERT OR REPLACE INTO badge (id, colour, image, title, title_ru, title_uk,"
                    " text, text_ru, text_uk, button, claimable) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, '', 0)",
                    (badge_id, self.field(form, "colour").lstrip("#"), image,
                     self.field(form, "title"), self.field(form, "title_ru"),
                     self.field(form, "title_uk"), self.field(form, "text"),
                     self.field(form, "text_ru"), ""))
                db.commit()
                return self.go("бейдж создан: %s" % badge_id)
            if path == "/deletebadge":
                badge = self.field(form, "badge")
                db.execute("DELETE FROM held WHERE badge = ?", (badge,))
                db.execute("DELETE FROM badge WHERE id = ?", (badge,))
                db.commit()
                return self.go("бейдж удалён: %s" % badge)
        finally:
            db.close()
        return self.send_page("", "не понял запрос", code=404)


class _Bytes:
    """read(n) over a bytes body, for the cgi shim's FieldStorage."""

    def __init__(self, body):
        self.body = body
        self.at = 0

    def read(self, size=-1):
        if size is None or size < 0:
            size = len(self.body) - self.at
        piece = self.body[self.at:self.at + size]
        self.at += len(piece)
        return piece


if __name__ == "__main__":
    password()
    print("chromatok admin on 127.0.0.1:%d" % PORT, flush=True)
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
