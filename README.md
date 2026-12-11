<div align="center">

<img src="assets/banner.png" alt="ChromaTok" width="640">

**A TikTok mod for Android.**
Built from the official TikTok 47.9.3 apk with the patches in this repository.

[![release](https://img.shields.io/badge/release-2.5.3-8DD1B0?style=flat-square)](https://github.com/xmusya/ChromaTok/releases)
[![tiktok](https://img.shields.io/badge/TikTok-47.9.3-8DD1B0?style=flat-square)](#building-it-yourself)
[![patcher](https://img.shields.io/badge/patcher-ChromaTok%20Patcher-8DD1B0?style=flat-square)](https://github.com/xmusya/ChromaTok/releases/latest/download/chromatok-patcher.apk)
[![licence](https://img.shields.io/badge/licence-GPL--3.0%20%2B%20terms-8DD1B0?style=flat-square)](#licence)

</div>

---

ChromaTok keeps TikTok's own package, `com.zhiliaoapp.musically`, so it goes in
**instead of** the official app rather than beside it: uninstall TikTok first,
then install this. arm64 only. No root.

It is a fork built on top of [MargyT](https://github.com/narezany) 2.5.2: the
modding framework, the settings screens and most systems come from there,
rebadged and reworked here. Everything the mod adds lives under
**Settings and privacy → ChromaTok**, and a long press on **Home** opens its
quick settings. There is no second icon on the home screen.

## Installing

The easy way is the patcher, so the 500 MB mod does not have to be downloaded
whole:

1. Install the official **TikTok 47.9.3** (arm64) from wherever you trust.
2. Install **[ChromaTok Patcher](https://github.com/xmusya/ChromaTok/releases/latest/download/chromatok-patcher.apk)**
   (`cat.narezany.patcher`) from the releases page.
3. In the patcher, pick the stock TikTok and apply **ChromaTok 2.5.3**
   (an ~89 MB `.mpatch`). The phone patches the apk itself and installs it.
4. The patcher also checks for new mod versions and offers the update the
   same way.

A finished full apk is not published: the patch is the release. Building one
from source is below.

## What it adds

**Two badge servers at once.** Badges, avatar frames, nickname fonts and name
gradients can come from ChromaTok, from MargyT, or from both in one list —
choose in **Settings → Badges → Server badges**. ChromaTok's own win on a
clash; MargyT's pictures can be darkened (**MargyT dimming** 100/85/70/55 %,
the colour itself is shaded too) so the two families are told apart at a
glance, in profiles included.

**Chroma coins and the gift economy.** Coins come from daily and weekly
quests, a tapper and promo codes — nothing is sold for money. They buy gifts
in the profile gift tab and the market, including numbered collectible
tilcayos. Gifts can be pinned, worn as badges, upgraded, traded and gifted
on. Switched on under **Fun → Gifts and chroma coins**.

**The tilcayos.** They run along the bottom of the screen (also in comments),
with skins: classic, alien, gold, crowned, anime, taco, watermelon, sausage,
Santa, a rapper, snow — and **Musya** and **Kuzya** (by Sander), the author's
own cats.

**An owner admin page.** Whoever wears the `owner` / `chromaowner` badge gets
a separate **Admin** page in the settings (and the same powers on people's
profiles): issue and take badges, nickname fonts, gradients and coins, give
and take shop tilcayos, change their prices, create badges and gifts from the
phone, see the list of mod users as profiles, manage the phones allowed to
use the panel, and read the journal. The server checks three things every
time: the owner badge, the account token, and a signature from a phone
approved with a code sent to the owner's Telegram.

**The rest of the mod** comes with the framework: Material Design 3 and M3
Expressive themes, glass/fluent surfaces, app-icon and avatar shapes, feed
and profile customisation, SponsorBlock, downloads, ghost mode, region and
country tools, music with lyrics, plugins and UI styles (see `docs/`), a
diary of what the mod saw that copies out in one tap, and bug reporting.

Nothing here is hidden from the person using it: every switch says what it
does and what it does not reach, and the parts that cannot work are written
down rather than quietly left broken.

## Building it yourself

You need the stock apk to patch:

```sh
# TikTok 47.9.3, arm64 (package com.zhiliaoapp.musically)
cd main
TMPDIR=/home/pasha/tmp-build PYTHONUNBUFFERED=1 ./build.sh "<stock apk>"
# -> build/chromatok.apk
```

Requirements: Python 3 with `bsdiff4==1.2.1` (other versions produce patches
the phone cannot apply — `margyt/delta.py` checks for this), a JDK, and the
Android build tools, which the build downloads into `main/tools/`.
Give the build room: point `TMPDIR` at a real disk, not a small tmpfs.

Making the release patch from a built apk:

```sh
cd main
TMPDIR=/home/pasha/tmp-build python3 -m margyt.delta make "<stock apk>" \
    build/chromatok.apk -o chromatok-2.5.3.mpatch
```

The patcher (`main/patcher/`, Kotlin/Compose) builds with Gradle:
`gradle :app:assembleDebug`.

## Repository layout

- `inject/` — the mod's code, patched into the stock apk's dex.
- `margyt/` — the build machinery (dex patching, signer, delta patches).
- `patcher/` — ChromaTok Patcher, the on-phone patcher app.
- `server/` — the backend: badges, frames, fonts, gradients, coins, gifts,
  verdicts and the owner panel API (`admin_mod.py`, `badges.py`).
- `docs/` — plugins and UI-style documentation.
- `catalog.json` / `version.json` — what the patcher and the mod read to
  offer patches and updates.

## Licence

GPL-3.0, plus the additional terms in `ADDITIONAL-TERMS.md` inherited from
the upstream MargyT base. ChromaTok is a fork of MargyT by narezany;
the ChromaTok changes, servers and patcher are by xmusya.
Not affiliated with TikTok or ByteDance.
