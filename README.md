# Jomoj · যমজ

Run unlimited independent copies of your apps — each with its own account — and keep the
private ones in a locked Vault. Kotlin + Jetpack Compose, dark blue/purple design, বাংলা + English.

* **Clones** — clone any installed app as many times as you want; custom name, colour badge,
  home‑screen shortcut.
* **Vault** — hide clones, lock with PIN or fingerprint, auto‑lock.
* **Notifications** — per clone: full / “New message” only / nothing, plus mute.

➡️ **Download the latest APK:** https://github.com/canvahme-cell/Jomoj/releases/latest (Android 10+, 64‑bit).

Read **[docs/PLAN.md](docs/PLAN.md)** for architecture, roadmap, engine licenses and the honest list of
limitations (app compatibility, push notifications, account‑ban risk, Play Store policy).

## Build

```bash
# JDK 17+, Android SDK 35, NDK 27.2.12479018, CMake 3.22.1
./gradlew :app:assembleDebug
```

## Licenses

Jomoj's virtualization engine in `engine/` is derived from
[BlackBox](https://github.com/FBlackBox/BlackBox) and
[BlackReflection](https://github.com/CodingGay/BlackReflection), both Apache License 2.0
(see `engine/LICENSE-*` and `NOTICE`). Changes made for Jomoj are marked with `Jomoj:` comments.
