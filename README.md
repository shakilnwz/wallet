# Wallet — Local-First Finance Tracker (Native Android Kotlin + Go Desktop)

A local-first personal expense tracker with **native Android (Kotlin + Jetpack Compose)** in `android/` and a **Go + Gio UI desktop client** at the repository root — sharing the exact same integer-paisa SQLite data model and `/sync/v2` local Wi-Fi P2P sync protocol.

---

## 🌟 Key Features

- **📱 Native Android UI (`android/`, Kotlin + Jetpack Compose + Material 3)**:
  - **Material You Dynamic Color** (Android 12+) with System / Light / Dark and **OLED Pure Black (`#090A0F`)** toggles.
  - **Tactile Keypad & Smart IME Handoff**: Haptic numeric keypad (`+100`, `+500`, `+1k`, `+5k`, `AC`) that collapses smoothly when typing payee/notes, plus native Material 3 `DatePickerDialog`.
  - **Bank / MFS ⇄ Cash Transfers**: Atomic linked transfer pairs that keep account balances accurate without distorting income/expense insights.
  - **Interactive Visual Insights**: Animated Donut chart, daily/monthly cashflow trend bars with touch scrubbing, savings rate, and tap-to-filter Ledger drill-down.
  - **Home Screen Glance Widget & Shortcuts**: Live balance & `+ Add` home screen widget (`Glance`) and launcher long-press shortcuts.
  - **Security & Privacy**: Optional Biometric/PIN lock (`BiometricPrompt`), `FLAG_SECURE` Recents hiding, and one-tap balance masking.
  - **Seamless Upgrade from Gio**: Automatically migrates existing Gio SQLite data (`config/wallet/wallet.db`), tombstones, and `device_id` on first launch.

- **🔄 Zero-Config P2P Wi-Fi Sync (`/sync/v2`)**:
  - Wire-compatible between the Kotlin Android app (`Ktor` Foreground Service) and the Go desktop app.
  - Android `NsdManager` (`_wallet-sync._tcp.`) local discovery + CameraX/ZXing QR code pairing (100% offline, no Play Services).
  - UUID v4 + Last-Write-Wins (LWW) conflict resolution with soft-delete tombstones.

- **💻 Go Desktop Companion (`cmd/wallet`)**:
  - Cross-platform Linux/macOS/Windows desktop app backed by `modernc.org/sqlite` (zero CGO).

---

## 🚀 Quick Start

### 1. Android App (Kotlin + Jetpack Compose)

Prerequisites: JDK 21 (pinned in `android/.mise.toml`) and Android SDK 35 (`ANDROID_HOME`).

Build the release APK:
```bash
./scripts/build-android.sh
```
This outputs `wallet.apk` in the repository root.

Install and launch on a connected Android phone via ADB:
```bash
./scripts/install-phone.sh
```

Run Android unit & sync integration tests:
```bash
cd android && ./gradlew :app:testDebugUnitTest
```

### 2. Desktop Client (Go + Gio UI)

Run directly on Linux / macOS / Windows:
```bash
go run ./cmd/wallet
```

Run all Go tests:
```bash
CGO_CFLAGS="-I$PWD/include" go test -v ./...
```

---

## 📦 Releases & Signing

Pushing a git tag (`v1.0.0`, etc.) triggers [.github/workflows/release.yml](file:///home/shakilnwz/code/wallet/.github/workflows/release.yml) to run both Go and Android test suites and publish:
- **`wallet-android.apk`** (signed Release APK)
- **`wallet-linux-amd64.tar.gz`**
- **`wallet-windows-amd64.zip`**

Release APKs sign with `~/.local/share/wallet-signing/wallet-release.p12` locally (overridable via `WALLET_KEYSTORE` / `WALLET_KEYSTORE_PASS_FILE` / `WALLET_KEYSTORE_PASS`) and `ANDROID_KEYSTORE_BASE64` / `ANDROID_KEYSTORE_PASSWORD` in GitHub Actions so updates preserve local data cleanly.
