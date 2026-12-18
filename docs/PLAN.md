# Jomoj (যমজ) — Plan

## 1. What we are building

An Android app that runs **unlimited independent copies (clones)** of installed apps (WhatsApp, Facebook,
Messenger…), each with its own account and data, plus a **Vault** to hide and lock clones and
**per‑clone notification control**.

## 2. How app cloning can work on Android — options considered

| Approach | Unlimited clones? | Needs root? | Verdict |
|---|---|---|---|
| **Android Work Profile** (Shelter/Island/Insular style) | ❌ one profile per device (+ Private Space on 15+) | No | Rock solid but max ~2 copies → fails the "10, 15, 20 WhatsApp" requirement |
| **Repackaging the APK** with a new package name (App Cloner style) | ✅ | No | Breaks signature checks, Play Integrity, Google login; legally risky (modifying third‑party apps) |
| **App virtualization** (VirtualApp / BlackBox style: load the guest APK inside our own process and proxy system services) | ✅ | No | Only approach that meets the requirement. **Chosen.** Trade‑off: compatibility work per Android version |

## 3. Open‑source virtualization engines — and their licenses

| Project | License | Android support | Notes |
|---|---|---|---|
| **BlackBox** (FBlackBox, v2.1.0, Apr 2022) | **Apache‑2.0** ✅ | 5.0 – 12 (officially) | Clean, modern Java engine. Author archived the repo. **Our base.** |
| NewBlackbox (fork of BlackBox) | Apache‑2.0 (repo metadata is inconsistent — verify LICENSE file) | claims up to 15 | Good source of Android 13–15 fixes to port. Not yet imported (repo access was not granted in this session). |
| VirtualApp (asLody) — open version | GPL‑3.0 **+ "no commercial use" declaration** | ≤ 9 | Unsuitable: GPL would force Jomoj to be GPL; commercial edition is paid/closed. |
| VirtualXposed | GPL‑3.0 (inherits VirtualApp restrictions) | ≤ 10 | Unsuitable for the same reasons. |
| DroidPlugin (Qihoo 360) | Apache‑2.0 | ≤ 7 | Abandoned. |
| Pine (ART hook, used by BlackBox for Xposed) | Anti‑996 License | — | **Removed** from Jomoj: we don't need Xposed modules and avoid the non‑OSI license. |
| BlackReflection | Apache‑2.0 | — | Annotation processor used by BlackBox. Vendored. |
| LSPosed HiddenApiBypass | Apache‑2.0 | 9 – 16 | Replaces BlackBox's `free_reflection` (dead jcenter artifact). |

Apache‑2.0 lets us modify, ship closed or open, and sell — we must keep the license and attribution
(`engine/LICENSE-*`, in‑app *Settings → Open‑source licenses*).

## 4. Architecture

```
┌──────────── Jomoj APK (one Linux uid) ────────────────────────────────────┐
│ :main  (UI process)                                                       │
│   Jetpack Compose UI ── JomojViewModel ── CloneRepository ── Room (clones)│
│        │                     │                 └── ClonePolicyFile (json) │
│        │                 SettingsStore (DataStore: PIN hash, theme, lang) │
│        └── CloneEngine (wrapper) ──binder──┐                              │
│                                            ▼                              │
│ :black (engine service process)  BlackBox system services                │
│   virtual PackageManager / ActivityManager / Users / Notifications        │
│   └─ JomojEngineConfig.onPostNotification()  ← per‑clone notification     │
│                                                policy (full/generic/none/ │
│                                                mute)                       │
│ :p0 … :p49 (clone processes)   guest app code runs here, with framework   │
│   calls redirected by the engine (binder proxies + native IO redirect)    │
└───────────────────────────────────────────────────────────────────────────┘
```

* **One clone = one virtual user id** inside the engine → separate data dirs, accounts and
  storage. No limit on how many clones exist; up to 50 can be *running* at the same time
  (stub processes `:p0…:p49`, Android kills idle ones long before that).
* Clones are created from the APK already installed on the phone (no APK download).
* **Notification control** happens centrally in the engine's notification service: the policy
  is mirrored from Room to a small JSON file that the `:black` process reads (same uid).
* **Security**: 4‑digit PIN hashed with PBKDF2‑HMAC‑SHA256 (120k iterations, random salt);
  BiometricPrompt (strong/weak) as a shortcut; brute‑force lockout; auto‑lock after N seconds
  in background; optional lock of the whole app on open; per‑clone "require unlock".

### Tech stack
Kotlin 2.1 · Jetpack Compose (Material 3) · Navigation‑Compose · Room · DataStore ·
AndroidX Biometric · Coroutines/Flow · AGP 8.10 / Gradle 8.14 · NDK 27 (engine native hooks) ·
GitHub Actions for signed release builds.

### Why `targetSdk 30`
Virtualization engines inherit the host's target‑SDK behaviour. Targeting 30 avoids Android 12–15
restrictions that break guest apps (exported/PendingIntent rules, foreground‑service types,
Android 14 read‑only dynamic code loading, implicit‑intent limits) while staying above the minimum
installable target on Android 14/15/16 (23/24). Consequence: **not publishable on Google Play**
(Play requires a recent target) — distribution is via GitHub Releases / sideloading.

## 5. Phases

| Phase | Scope | Status |
|---|---|---|
| **0. Foundations** | Repo, Gradle, engine port (AGP 8, NDK 27, arm64 + x86_64), CI release APK | ✅ done |
| **1. MVP** | Onboarding (PIN → fingerprint → first clone), Clones tab, app picker, create/open/delete clone, clone settings (name, colour badge, notifications, mute, vault, lock, shortcut), Vault tab, Settings (theme, language bn/en, security, auto‑lock, battery), Bangla + English | ✅ first build — **needs on‑device testing** |
| **2. Compatibility** | Test matrix (Android 10/11/12/13/14/15/16 × WhatsApp, WA Business, Facebook, Lite, Messenger, Instagram, Telegram, imo). Port NewBlackbox's Android 13–16 fixes. Fix crashes from logs (Settings → Share diagnostic logs) | next |
| **3. Vault hardening** | Encrypt Jomoj's own vault metadata (Keystore AES‑GCM / SQLCipher), hide vault clones from recents, screenshot blocking (FLAG_SECURE) on lock screens | |
| **4. Nice‑to‑have** | Disguise icon (calculator activity‑alias + real calculator UI), intruder selfie (CameraX on N wrong PINs), backup/restore of clone *settings* (JSON export, optional encryption) | |
| **5. Polish** | Per‑clone custom icon, widgets, clone folders, app updates detection, size/R8 optimisation | |

## 6. Honest limits and risks — please read

1. **App compatibility is the #1 risk.** Virtualization rewrites how an app talks to Android.
   Simple apps usually work; large apps (WhatsApp, Facebook) change often and may crash, lose
   features (calls, camera, Google login) or break after an update until the engine is fixed.
   The base engine officially supports up to Android 12; Android 13–16 support needs the porting
   work in Phase 2. Expect bugs on the first builds.
2. **Push notifications.** Clones cannot use Google's push (FCM) as the real app does — FCM
   delivers to the *installed* package, not to a clone. A clone receives messages only while its
   process is alive. Jomoj keeps a small foreground "engine running" notification and asks for
   battery‑optimisation exemption to help, but on aggressive OEM ROMs (Xiaomi, Oppo, Vivo,
   Samsung "deep sleep") messages may be delayed. This affects every cloner app.
3. **Account bans / detection.** WhatsApp, Facebook, banking and game apps can detect virtual
   environments (Play Integrity, root/hook checks, multiple accounts from one device). Their terms
   may forbid unofficial clients; accounts can be limited or banned. Banking/payments apps and apps
   with Play Integrity "strong" checks will generally **not** work. Jomoj cannot guarantee
   anything here.
4. **Google Play policy.** Play's *Device and Network Abuse* and *Malicious Behavior* policies
   restrict apps that execute other apps' code or interfere with other apps; together with the
   low target SDK this means **Jomoj can't realistically be on Google Play**. Sideloaded APKs may
   show a Play Protect warning ("built for an older version of Android") — expected.
5. **"Encrypted vault data".** Android already encrypts all app data at rest (file‑based
   encryption) and the clone data lives in Jomoj's private, sandboxed storage. *Additional*
   transparent encryption of a running app's data (e.g. a 5 GB WhatsApp folder) isn't practical
   without root/FUSE. What we will do: lock access, encrypt Jomoj's own vault metadata, and hide
   vault clones everywhere in the UI (Phase 3).
6. **32‑bit apps.** Jomoj ships for 64‑bit (arm64‑v8a; x86_64 for emulators). Apps that only
   contain 32‑bit native code can't run inside it.
7. **Security of the engine itself.** The engine needs broad permissions and exported stub
   components; it is complex native/reflection code inherited from an archived project. We will
   review and narrow this over time.

## 7. Build & release

* Every push to `main` or the development branch runs `.github/workflows/release.yml`:
  builds `assembleRelease`, signs it, attaches `Jomoj-vX.Y.N.apk` (+ sha256) to a new GitHub
  **pre‑release** and as a workflow artifact.
* Signing: repository secrets `JOMOJ_KEYSTORE_B64`, `JOMOJ_KEYSTORE_PASSWORD`, `JOMOJ_KEY_ALIAS`,
  `JOMOJ_KEY_PASSWORD`. Without them the build is signed with a throw‑away debug key (updates then
  require uninstalling first).
* Local build: JDK 17+, Android SDK 35, NDK 27.2.12479018, CMake 3.22.1 → `./gradlew :app:assembleDebug`.
