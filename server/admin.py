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
from urllib.parse import parse_qs, urlparse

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


def token(pw):
    return hmac.new(pw.encode(), b"chromatok-admin", hashlib.sha256).hexdigest()


def esc(text):
    return html.escape(str(text or ""), quote=True)


PAGE = """<!doctype html><meta charset="utf-8"><title>ChromaTok badges</title>
<style>
body{font-family:system-ui,sans-serif;background:#14121c;color:#eee;margin:24px auto;max-width:860px;padding:0 16px}
h1{font-size:22px} h2{font-size:17px;margin-top:28px}
.card{background:#221e31;border-radius:14px;padding:16px;margin:14px 0}
input,select,textarea{background:#17141f;color:#eee;border:1px solid #4b4468;border-radius:9px;padding:8px;margin:3px;width:100%;box-sizing:border-box}
button{background:#7c5cf0;color:#fff;border:0;border-radius:9px;padding:9px 16px;cursor:pointer;margin:3px}
button.bad{background:#b33}
table{border-collapse:collapse;width:100%} td,th{padding:6px 8px;border-bottom:1px solid #38304d;text-align:left}
.said{background:#2c4a2e;border-radius:9px;padding:10px 14px}
.small{color:#b7b0cf;font-size:13px} form.row{display:flex;gap:8px;align-items:end} form.row>*{flex:1}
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

    def authed(self):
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
        query = parse_qs(urlparse(self.path).query)
        said = query.get("said", [""])[0]
        db = service.connect()
        try:
            badges = db.execute(
                "SELECT b.id, b.title_ru, b.title, b.colour, COUNT(h.uid)"
                " FROM badge b LEFT JOIN held h ON h.badge = b.id"
                " GROUP BY b.id ORDER BY b.id").fetchall()
            holders = {}
            for badge_id, uid in db.execute("SELECT badge, uid FROM held ORDER BY badge, uid"):
                holders.setdefault(badge_id, []).append(uid)
        finally:
            db.close()

        options = "".join('<option value="%s">%s</option>' % (esc(b[0]), esc(b[0])) for b in badges)
        rows = ""
        for badge_id, title_ru, title, colour, count in badges:
            uids = " ".join(esc(u) for u in holders.get(badge_id, []))
            rows += ("<tr><td><b>%s</b></td><td>%s</td><td>#%s</td><td>%d</td>"
                     "<td class=small>%s</td>"
                     '<td><form method="post" action="/deletebadge" style="display:inline">'
                     '<input type="hidden" name="badge" value="%s">'
                     '<button class="bad">Удалить бейдж</button></form></td></tr>'
                     % (esc(badge_id), esc(title_ru or title), esc(colour), count, uids, esc(badge_id)))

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
<label>Картинка <input type="file" name="picture"> <span class="small">или имя готового файла:</span>
<input name="image" placeholder="sigma.png"></label>
<button>Создать</button></form></div>

<h2>Все бейджи</h2>
<div class="card"><table><tr><th>id</th><th>название</th><th>цвет</th><th>есть у</th><th>UID</th><th></th></tr>
%(rows)s</table></div>
<form method="post" action="/logout"><button>Выйти</button></form>
""" % {"options": options, "rows": rows}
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
                    return self.send_page("", "нет бейджа %s" % badge)
                done = 0
                for uid in uids:
                    if uid.isdigit():
                        db.execute("INSERT OR IGNORE INTO held (uid, badge, given_at) VALUES (?, ?, ?)",
                                   (uid, badge, now))
                        done += 1
                db.commit()
                return self.send_page("", "выдано: %d (бейдж %s)" % (done, badge))
            if path == "/take":
                badge = self.field(form, "badge")
                uids = re.split(r"[\s,;]+", self.field(form, "uids"))
                done = 0
                for uid in uids:
                    if uid.isdigit():
                        db.execute("DELETE FROM held WHERE uid = ? AND badge = ?", (uid, badge))
                        done += 1
                db.commit()
                return self.send_page("", "отобрано у: %d (бейдж %s)" % (done, badge))
            if path == "/create":
                badge_id = self.field(form, "id").lower()
                if not re.fullmatch(r"[a-z0-9_-]{1,40}", badge_id):
                    return self.send_page("", "id: только латиница, цифры, _ и -")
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
                    " text, text_ru, text_uk, button, claimable) VALUES (?, ?, ?, ?, ?, ?, '', ?, '', '', 0)",
                    (badge_id, self.field(form, "colour").lstrip("#"), image,
                     self.field(form, "title"), self.field(form, "title_ru"),
                     self.field(form, "title_uk"), self.field(form, "text_ru")))
                db.commit()
                return self.send_page("", "бейдж создан: %s" % badge_id)
            if path == "/deletebadge":
                badge = self.field(form, "badge")
                db.execute("DELETE FROM held WHERE badge = ?", (badge,))
                db.execute("DELETE FROM badge WHERE id = ?", (badge,))
                db.commit()
                return self.send_page("", "бейдж удалён: %s" % badge)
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
