#!/usr/bin/env python3
"""ChromaTok tunnel watcher.

cloudflared in trycloudflare mode prints a fresh
https://<words>.trycloudflare.com URL every time it (re)starts, and the mod
reads its server address from server-config.json on GitHub. So this loop
watches tunnel.log and, when the URL there differs from the one already
published, pushes the new one to GitHub. The mod picks it up on its own —
no APK rebuild, nothing for the user to do.

Token: fine-grained GitHub PAT (repo xmusya/ChromaTok, Contents read/write)
in gh-token.txt beside this file (chmod 600, never committed). Without it
the watcher only watches and logs.

    python3 tunnel_watch.py     loops forever, checks tunnel.log every 60 s
"""

import base64
import json
import os
import re
import time
import urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
LOG = os.path.join(HERE, "tunnel.log")
STATE = os.path.join(HERE, "tunnel_state.txt")
TOKENF = os.path.join(HERE, "gh-token.txt")
API = "https://api.github.com/repos/xmusya/ChromaTok/contents/server-config.json"
PATTERN = re.compile(r"https://[a-z0-9]+(?:-[a-z0-9]+)*\.trycloudflare\.com")
RETRY = 300  # seconds between push attempts while token/upstream is missing


def current_url():
    try:
        with open(LOG, encoding="utf-8", errors="replace") as handle:
            found = PATTERN.findall(handle.read())
    except OSError:
        return ""
    return found[-1] if found else ""


def state_url():
    try:
        with open(STATE, encoding="utf-8") as handle:
            return handle.read().strip()
    except OSError:
        return ""


def save_state(url):
    with open(STATE, "w", encoding="utf-8") as handle:
        handle.write(url + "\n")


def gh(method, payload=None):
    with open(TOKENF, encoding="utf-8") as handle:
        token = handle.read().strip()
    req = urllib.request.Request(API, method=method)
    req.add_header("Authorization", "Bearer " + token)
    req.add_header("Accept", "application/vnd.github+json")
    data = None
    if payload is not None:
        data = json.dumps(payload).encode()
        req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, data=data, timeout=30) as resp:
        return json.loads(resp.read().decode())


def push_config(url):
    """Publish url as cfg["api"] on GitHub. Returns True if it changed anything."""
    info = gh("GET")
    cfg = json.loads(base64.b64decode(info["content"]).decode())
    if cfg.get("api") == url:
        return False
    cfg["api"] = url
    gh("PUT", {
        "message": "tunnel: new trycloudflare address",
        "content": base64.b64encode(
            (json.dumps(cfg, indent=2) + "\n").encode()).decode(),
        "sha": info["sha"],
        "branch": "main",
    })
    return True


def main():
    print("tunnel watcher up", flush=True)
    announced = ""
    last_attempt = 0.0
    while True:
        url = current_url()
        if url and url != announced:
            announced = url
            print("tunnel url: %s" % url, flush=True)
        now = time.time()
        if url and url != state_url() and now - last_attempt >= RETRY:
            last_attempt = now
            if not os.path.exists(TOKENF):
                print("url not published yet: gh-token.txt missing", flush=True)
            else:
                try:
                    changed = push_config(url)
                    save_state(url)
                    print("published to GitHub: %s (changed=%s)" % (url, changed),
                          flush=True)
                except Exception as exc:  # keep watching whatever happens
                    print("push failed: %r" % (exc,), flush=True)
        time.sleep(60)


if __name__ == "__main__":
    main()
