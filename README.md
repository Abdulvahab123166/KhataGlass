# KhataGlass — 100% Offline Android Khata Book

**KhataGlass** is a minimalist, Apple-style frosted glass ledger (Khata Book) built with **Kotlin, Jetpack Compose, Material 3, and Room Database**.

It is engineered to be **100% offline, ultra-fast, lightweight, and private** — with **zero `INTERNET` permission**, zero ads, zero login/OTP, zero tracking, and zero cloud storage.

## ✨ Key Features

- **Frosted Glass UI (Light & Dark Mode)** — Translucent glass cards, soft ambient aurora backdrop, tabular rupee numerals, smooth spring animations, and full RTL mirroring for Urdu.
- **Customer & Supplier Management** — Add, edit, delete, search, filter (All, You will get, You will give, Settled), and sort (Latest, Highest balance, Name A–Z, Oldest).
- **Exact Money Math (Zero Floating-Point Errors)** — All amounts are stored and calculated in exact integer **paise** (`Long`) with **Indian Rupee (`₹`) Lakh/Crore formatting** (e.g., `₹ 12,34,567.50`). Supports quick `+` billing expressions (e.g., `500+250.50`).
- **Automatic Running Balances** — Deterministic chronological balance calculation across edits, deletes, and backdated entries.
- **Individual Party Ledger** — Grouped date history, notes, quick chips (Cash, UPI, Goods, Bill), exact date & time pickers, collection due dates, call/SMS/share reminders.
- **Receipt Photo Attachments** — Capture via camera or pick from gallery (no broad storage permissions required), compressed and stored locally in app-private storage with pinch-to-zoom full-screen viewer.
- **Offline PDF Reports** — Native `PdfDocument` + `StaticLayout` engine (renders English, Devanagari Hindi, and RTL Urdu crisply) for:
  - Individual Party Statement PDF
  - Overall Business Summary PDF
  - Cashbook Report PDF (Today / Week / Month / All)
- **Local Backup & Restore (with Attachments)** — Export/restore complete database and all receipt photos as a single offline `.zip` archive with SHA-256 integrity check and pre-restore preview.
- **Optional App Lock & Privacy** — 4-digit PIN (PBKDF2-HMAC-SHA256 + Android Keystore AES-256-GCM), Biometric Unlock (Fingerprint / Face), auto-lock timer, and screenshot/recents hiding (`FLAG_SECURE`).
- **Multilingual** — Full **English**, **हिन्दी (Hindi)**, and **اردو (Urdu RTL)** support with live in-app switching.
- **Low-End Phone Friendly** — Zero reflection DI, bounded thumbnail LRU cache, R8 shrinking & resource shrinking in release builds.

## 🔐 Privacy Guarantee

KhataGlass intentionally **does not declare `android.permission.INTERNET`** in `AndroidManifest.xml`. Your financial ledger can never leave your device unless you explicitly save or share a PDF or backup file.

## 🏗️ Architecture

```text
app/src/main/java/com/khataglass/offline/
├── KhataApp.kt                  # Lightweight lazy DI container
├── MainActivity.kt              # Edge-to-edge host, navigation, lifecycle lock, biometric prompt
├── domain/
│   ├── MoneyUtils.kt            # Exact paise math & Indian number grouping
│   ├── LedgerCalculator.kt      # Deterministic running balance & summary engine
│   └── TimeUtils.kt             # Date/time formatting & period boundaries
├── data/
│   ├── db/                      # Room entities, DAOs (SQL aggregate joins), Converters, Database
│   ├── model/                   # Immutable domain models & enums
│   ├── pdf/                     # Native offline PdfDocument report generator (EN/HI/UR)
│   └── repository/              # KhataRepository, ReceiptStorage, BackupManager, SecurityManager, PreferencesManager
└── ui/
    ├── theme/                   # Frosted Porcelain / Obsidian Frost theme, glass primitives & vector icons
    ├── components/              # Party/Transaction sheets, filters, dialogs, zoomable receipt viewer
    ├── screens/                 # HomeScreen, LedgerScreen, ReportsScreen, SettingsScreen, LockScreen
    └── viewmodel/               # MVVM StateFlow ViewModels & offline system intents
```

## 🛠️ Build from Source

Open this folder in **Android Studio** (or build via CLI with JDK 17 + Android SDK 35 + Gradle 8.8):

```bash
gradle testDebugUnitTest
gradle assembleDebug assembleRelease
```

Release builds are pre-signed with the debug keystore for immediate testing/sideloading. For Play Store publishing, configure your own signing keystore in `app/build.gradle.kts`.

## 🚀 GitHub Actions

Every push to `main` runs unit tests and builds both **Debug** and **Release** APKs as workflow artifacts (`.github/workflows/build-apk.yml`). Pushing a `v*` tag automatically publishes the APKs as a GitHub Release.
