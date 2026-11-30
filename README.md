<div align="center">

<img src="app/src/main/res/drawable/ic_finora_logo.png" alt="Finora Logo" width="120" />

# Finora

**Smart Personal Finance, Budgeting, Assets Portfolio, Bank SMS Auto-Tracking & Visual Analytics for Android**

<p>
  <a href="./README.fa.md">
    <img src="https://img.shields.io/badge/🇮🇷_نسخه_فارسی_(Persian_README)-مطالعه_به_فارسی-0A8754?style=for-the-badge" alt="نسخه فارسی README" />
  </a>
  <a href="https://ishantia.ir">
    <img src="https://img.shields.io/badge/Website-ishantia.ir-1E293B?style=for-the-badge&logo=googlechrome&logoColor=white" alt="ishantia.ir" />
  </a>
  <a href="https://github.com/ishantia">
    <img src="https://img.shields.io/badge/GitHub-@ishantia-181717?style=for-the-badge&logo=github&logoColor=white" alt="GitHub @ishantia" />
  </a>
</p>

> 🇮🇷 **کاربران فارسی‌زبان و ایرانی:** برای مطالعه راهنمای کامل فارسی امکانات، نحوه استفاده و بیلد برنامه روی [**نسخه فارسی README (README.fa.md)**](./README.fa.md) کلیک کنید.

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Firebase](https://img.shields.io/badge/Firebase-Firestore%20%26%20AI%20Logic-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)](https://firebase.google.com)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A8754?style=for-the-badge)](https://developer.android.com/about/versions/nougat)
[![Version](https://img.shields.io/badge/Version-1.7.0-FFB82E?style=for-the-badge)](app/src/main/assets/release-notes.json)
[![License: MIT](https://img.shields.io/badge/License-MIT-0EA5E9?style=for-the-badge)](LICENSE)

</div>

---

## Overview

**Finora** (`ir.ishantia.finora`) is a full-featured native Android personal finance application built with **Kotlin** and **Jetpack Compose (Material 3)** by [**@ishantia**](https://github.com/ishantia) ([ishantia.ir](https://ishantia.ir)). Crafted with an obsidian-emerald and warm gold aesthetic, Finora brings together everyday expense tracking, Iranian bank SMS auto-parsing, debts/installments/checks reminders, gold & FX investment portfolio tracking, recurring transaction automation, group split-bill settlement, PIN & biometric lock, a live Android home screen widget, and interactive analytics—with seamless **Persian (RTL / Jalali)** and **English (LTR)** support.

---

## Key Features

### Financial Tracking & Multi-Account Ledger
- **Net Worth Dashboard**: Live total net balance, monthly income vs. expense summary, savings rate badge, quick-add shortcuts, and a horizontal **Smart Financial Tools** bar.
- **Multiple Wallets & Accounts**: Manage bank cards, cash wallets, savings accounts, and credit cards with customizable colors and real-time balance calculations.
- **Custom Categories & Receipt Photos**: Create unlimited custom expense/income categories with your chosen icon & color, and attach receipt/invoice photos via Android's zero-permission **Photo Picker** (`PickVisualMedia`), stored privately on-device.
- **Delete Confirmation Safeguards**: Every destructive delete action prompts a confirmation dialog to prevent accidental data loss.
- **Jalali (Shamsi) Calendar Support**: Complete Persian calendar month navigation and localized date/number formatting.

### Smart Financial Tools Hub (`v1.7.0`)
- **Debts, Installments & Checks Tracker**: Manage money you owe, receivables, multi-month loan installments, issued checks, and received checks with progress bars, partial/full payment recording (with optional auto-transaction creation), and proactive WorkManager due-date notifications.
- **Assets & Investment Portfolio (Gold, Coins, FX, Funds, Crypto)**: Track holdings by quantity and buy price, update market unit prices in 1 tap, monitor live profit/loss, and see your **Real Combined Net Worth** (Accounts + Assets).
- **Automated Recurring Transactions**: Schedule weekly, monthly, or yearly income/expenses (rent, salary, subscriptions) with background auto-recording or reminder-only mode, plus instant "Run Now".
- **Split Bill Calculator (Group Trips)**: Add participants and shared expenses to compute the **minimum number of bank transfers** needed to settle up, then log your share as an Expense or save receivables straight into the Debts tracker.
- **Live Home Screen Widget**: Displays Total Net Balance (respecting Privacy Mode), Monthly Income, Monthly Expense, and a 1-tap **`+ Add Expense`** button that opens directly into the transaction editor.

### Automatic Bank SMS Transaction Tracking
- **Iranian Bank SMS Parser**: Add your bank's SMS sender (BluBank, Mellat, Melli, Saman, Pasargad, Saderat, Tejarat, Sepah, Keshavarzi, Maskan, Refah, Parsian, and custom rules) to automatically detect deposits/withdrawals, convert Rial to Toman when needed, and record transactions hands-free.
- **Built-In SMS Tester**: Paste any real bank SMS message to verify parsing accuracy and import manually before enabling auto-tracking.

### Security, Privacy & Personalization
- **App Security Lock (PIN + Biometrics)**: Protect Finora with a salted SHA-256 **4-digit PIN** and native Android **BiometricPrompt** (fingerprint/face unlock) with automatic lock when leaving the app.
- **Privacy Mode**: Mask all balances across the Dashboard, Accounts, and Home Screen Widget as `••••••` with one tap.
- **Bilingual UI (`فارسی` / `English`) & Multi-Currency**: Switch live between Persian (RTL) and English (LTR) and between **Toman**, **Rial**, **USD ($)**, and **EUR (€)**.
- **5 Accent Palettes & Dynamic Shapes**: *Finora Emerald*, *Ocean Sapphire*, *Royal Amethyst*, *Sunset Amber*, and *Rose Ruby* across System/Light/Dark modes and Modern/Soft/Crisp corner styles.

### AI Coach, Cloud Sync, Backups & Smart Updates
- **Daily AI Financial Coach & Q&A**: Powered by Firebase AI Logic (`Firebase.ai`) for signed-in users to deliver personalized spending insights and answer financial questions.
- **Google Sign-In + Cloud Firestore + Persistent Guest Mode**: Sign in with Google via Jetpack Credential Manager for real-time cloud sync, or use Finora completely offline in Guest Mode with one-tap cloud migration later.
- **Automatic Midnight Backup (SAF / Google Drive) & CSV Export**: Schedule automatic daily 00:15 JSON backups or export UTF-8 BOM CSV reports for Excel & Google Sheets.
- **Localized Update & Post-Update "What's New" System**: Automatically matches your phone's CPU architecture (`arm64-v8a` / `armeabi-v7a` / `universal`), shows clear Persian/English feature descriptions before downloading, and displays a "What's New" changelog right after updating.

---

## Tech Stack & Architecture

Finora follows a modular **MVVM** architecture with unidirectional data flow (`StateFlow` / `SharedFlow` + `collectAsStateWithLifecycle`) and a unified `FinanceDataSource` abstraction supporting both Cloud Firestore (`FinanceRepository`) and offline storage (`LocalGuestFinanceRepository`).

| Layer | Technologies |
| :--- | :--- |
| **Language** | Kotlin 2.x |
| **UI Framework** | Jetpack Compose, Material Design 3, Compose Animation API |
| **Navigation** | Jetpack Navigation Compose (`NavHost`, adaptive `NavigationBar` / `NavigationRail`) |
| **Background & Widgets** | WorkManager (`FinoraAutomationWorker`, midnight backups), Android `AppWidgetProvider` |
| **Security & Media** | Salted SHA-256 PIN, Android `BiometricPrompt`, Zero-Permission `PickVisualMedia` Photo Picker |
| **Cloud & AI** | Firebase Auth + Credential Manager, Cloud Firestore (zero-trust rules), Firebase AI Logic + App Check |
| **Typography** | Bundled static Vazirmatn font family |
| **CI/CD** | GitHub Actions (ABI-split APK builds, localized GitHub Releases & Telegram delivery) |

---

## Project Structure

```text
.
├── .github/workflows/
│   └── build-apk.yml                 # Automated ABI-split APK builds, Releases & Telegram delivery
├── README.md                         # English documentation
├── README.fa.md                      # Persian documentation (نسخه فارسی)
├── app/
│   ├── build.gradle.kts              # App module config (applicationId: ir.ishantia.finora)
│   └── src/main/
│       ├── AndroidManifest.xml       # Permissions, SMS receiver & Home Screen Widget registration
│       ├── assets/release-notes.json # Bilingual Persian/English changelog catalog
│       ├── java/com/example/
│       │   ├── MainActivity.kt       # Root entry, App Lock overlay, Widget deep links & wiring
│       │   ├── ai/                   # Firebase AI Logic coach & App Check setup
│       │   ├── auth/                 # Credential Manager Google Sign-In & Firebase Auth
│       │   ├── backup/               # SAF / Google Drive midnight JSON backup & restore
│       │   ├── data/                 # Repositories, Debts, Assets, Recurring, Categories, Receipts, SplitBill
│       │   ├── model/                # Domain models, Dynamic CategoryCatalog, Currencies & Analytics
│       │   ├── navigation/           # FinoraNavHost, Routes & FinancialToolsScreen routing
│       │   ├── security/             # AppLockManager (salted SHA-256 PIN + BiometricPrompt)
│       │   ├── sms/                  # Iranian bank SMS parser, BroadcastReceiver & rule store
│       │   ├── ui/
│       │   │   ├── components/       # Lock overlay, Debts, Assets, Recurring, SplitBill, Charts, Sheets
│       │   │   ├── screens/          # Auth, Dashboard, Transactions, Reports, Pie, Budgets, FinancialTools
│       │   │   └── theme/            # Color palettes, Dynamic Shapes, Typography, FinoraTheme
│       │   ├── update/               # ABI-aware GitHub Release checker & localized changelog parser
│       │   ├── util/                 # Localization, Jalali calendar, CSV exporter, Notifications
│       │   ├── viewmodel/            # FinanceViewModel & reactive UI state computation
│       │   ├── widget/               # FinoraSummaryWidgetProvider (Home Screen Widget)
│       │   └── worker/               # FinoraAutomationWorker (Recurring auto-record & Debt reminders)
│       └── res/                      # Adaptive icons, widget layouts/drawables, Vazirmatn fonts
├── firestore.rules                   # Hardened zero-trust per-user Firestore security rules
└── gradle/libs.versions.toml         # Centralized Gradle Version Catalog
```

---

## Getting Started

### Prerequisites
- **JDK 21**
- **Android SDK** (Compile SDK 36, Min SDK 24)
- **Gradle 9.x** (or Android Studio Ladybug / Meerkat+)

### Firebase Configuration (Optional — Required for Google Sign-In, Cloud Sync & AI Coach)
1. Create or open your project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name **`ir.ishantia.finora`** and add your signing keystore's **SHA-1** and **SHA-256** fingerprints.
3. Enable **Google** under **Authentication → Sign-in method**.
4. Download `google-services.json` into `app/google-services.json`.
5. Deploy `firestore.rules` to your Firestore database.

### Building & Testing Locally
```bash
# Build Debug APK
gradle :app:assembleDebug

# Run JVM / Robolectric Unit Tests
gradle :app:testDebugUnitTest
```
The compiled APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Automated CI/CD (GitHub Actions & Telegram Delivery)

Every push to `main` (or manual `workflow_dispatch`) triggers `.github/workflows/build-apk.yml`, building ABI-optimized APKs (`arm64-v8a`, `armeabi-v7a`, `universal`), publishing localized Persian/English GitHub Releases from `app/src/main/assets/release-notes.json`, and optionally delivering APKs to Telegram.

| Secret Name | Required | Description |
| :--- | :---: | :--- |
| `GOOGLE_SERVICES_JSON` | For Cloud/Auth | Raw JSON (or base64) content of `app/google-services.json` |
| `DEBUG_KEYSTORE_BASE64` | For Signing | Base64-encoded keystore whose SHA-1 matches Firebase |
| `TELEGRAM_BOT_TOKEN` | Optional | Bot token from [@BotFather](https://t.me/BotFather) |
| `TELEGRAM_CHAT_ID` | Optional | Target Telegram chat/channel ID |

---

## Developer & Credits

Designed and developed by **Shantia (`@ishantia`)**:

- **Website**: [https://ishantia.ir](https://ishantia.ir)
- **GitHub**: [https://github.com/ishantia](https://github.com/ishantia)

---

## License & Open-Source Attributions

This project is licensed under the **MIT License** — see [`LICENSE`](LICENSE) for details.

| Component | License |
| :--- | :--- |
| [AndroidX / Jetpack Compose / Navigation / WorkManager / Credential Manager](https://developer.android.com/jetpack) | Apache License 2.0 |
| [Kotlin & Kotlinx Coroutines](https://github.com/JetBrains/kotlin) | Apache License 2.0 |
| [Firebase Android SDK](https://github.com/firebase/firebase-android-sdk) | Apache License 2.0 |
| [Material Design Icons](https://github.com/google/material-design-icons) | Apache License 2.0 |
| [Vazirmatn Font](https://github.com/rastikerdar/vazirmatn) | SIL Open Font License 1.1 (OFL-1.1) |

---

<div align="center">
  <sub>Crafted with care by <a href="https://github.com/ishantia">@ishantia</a> • <a href="https://ishantia.ir">ishantia.ir</a> • <a href="./README.fa.md">🇮🇷 نسخه فارسی</a></sub>
</div>
