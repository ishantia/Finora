<div align="center">

<img src="app/src/main/res/drawable/ic_finora_logo.png" alt="Finora Logo" width="120" />

# Finora

**Modern Personal Finance, Monthly Budgeting & Visual Expense Analytics for Android**

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Firebase](https://img.shields.io/badge/Firebase-Firestore%20%26%20Auth-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)](https://firebase.google.com)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A8754?style=for-the-badge)](https://developer.android.com/about/versions/nougat)
[![License: MIT](https://img.shields.io/badge/License-MIT-FFB82E?style=for-the-badge)](LICENSE)

</div>

---

## Overview

**Finora** (`ir.ishantia.finora`) is a native Android personal finance application built with **Kotlin** and **Jetpack Compose (Material 3)**. Designed around an obsidian-emerald and warm gold aesthetic, Finora helps users track daily income and expenses across multiple accounts, set monthly spending caps with proactive alerts, explore interactive visual charts, export ledgers to CSV, and customize the interface to match their language, currency, and visual style.

---

## Key Features

### Financial Tracking & Multi-Account Ledger
- **Net Worth Dashboard**: Live total net balance, monthly income vs. expense summary, savings rate badge, and quick-add shortcuts for expenses, income, and account-to-account transfers.
- **Multiple Wallets & Accounts**: Manage bank cards, cash wallets, savings accounts, and credit cards with customizable colors and real-time balance calculations.
- **Smart Transaction History**: Filter transactions by search query, type (Income / Expense), and category with support for recurring entries and notes.
- **Jalali Calendar Support**: Full Persian (Shamsi) calendar month navigation and date formatting alongside localized formatting.

### Monthly Budget Goals & Proactive Alerts
- **Overall Monthly Budget Cap**: Define a total monthly spending target with daily safe-spend guidance and remaining days calculation.
- **Category-Level Budgets**: Track progress per spending category (Food, Groceries, Transport, Housing, Bills, Shopping, Health, etc.).
- **Configurable Threshold Warnings**: Receive visual warning banners, in-app alert dialogs, and Android system notifications (`POST_NOTIFICATIONS`) when spending approaches or exceeds your configured threshold.

### Visual Analytics & Data Export
- **Interactive Pie & Donut Chart Screen**: Switch between Full Pie and Donut views, tap slices to explode and inspect category percentages, and drill down directly into each category's transactions.
- **6-Month Trends & Insights**: Compare income vs. expense trends, daily spending averages, top spending categories, and month-over-month deltas.
- **CSV Export (SAF)**: Export either the selected month or all-time transaction history as a UTF-8 BOM CSV file (Excel & Google Sheets compatible) using Android's zero-permission Storage Access Framework.
- **Shareable Monthly Summary**: Share a formatted monthly financial report via any messaging or email app.

### Personalization, Bilingual UI & Privacy
- **Onboarding Setup**: Choose your preferred **Language** and **Currency** directly on the welcome screen before signing in—applied automatically to your profile.
- **Live Bilingual Support (`فارسی` / `English`)**: Switch seamlessly between Persian (RTL) and English (LTR) with dynamic layout direction and localized currency/digit formatting.
- **Multi-Currency**: Supports **Toman**, **Rial**, **USD ($)**, and **EUR (€)** with live switching from Settings.
- **Theme Customization**:
  - **5 Accent Palettes**: *Finora Emerald* (default), *Ocean Sapphire*, *Royal Amethyst*, *Sunset Amber*, and *Rose Ruby*.
  - **Appearance Modes**: System, Light, and Dark.
  - **Card Corner Styles**: Modern (Rounded), Soft, and Crisp (Sharp).
- **Privacy Mode**: Mask balances across the Dashboard and Accounts as `••••••` with a single tap on the hero card or from Settings.

### Cloud Sync & Offline Guest Mode
- **Google Sign-In + Cloud Firestore**: Authenticate securely via Jetpack **Credential Manager** (`GetSignInWithGoogleOption`) to sync accounts, transactions, and budgets across devices in real time.
- **Guest Mode**: Use the complete app locally without signing in; data is persisted privately on-device.

### Adaptive UI & Smooth Navigation
- **Animated `NavHost`**: Powered by Jetpack Navigation Compose and Compose Animation API with directional RTL/LTR horizontal slide-and-fade tab transitions and vertical slide-and-scale detail transitions.
- **Adaptive Layouts**: Automatically switches from bottom `NavigationBar` on phones to a side `NavigationRail` on tablets and foldables (`>= 600dp`), with full edge-to-edge inset handling.

---

## Tech Stack & Architecture

Finora follows a clean **MVVM** architecture with unidirectional data flow (`StateFlow` / `SharedFlow` + `collectAsStateWithLifecycle`) and repository abstraction (`FinanceDataSource`) supporting both cloud (`FinanceRepository`) and offline (`LocalGuestFinanceRepository`) backends.

| Layer | Technologies |
| :--- | :--- |
| **Language** | Kotlin |
| **UI Framework** | Jetpack Compose, Material Design 3, Compose Animation API |
| **Navigation** | Jetpack Navigation Compose (`NavHost`, state-preserving tab navigation) |
| **State & Concurrency** | ViewModel, Kotlin Coroutines, StateFlow, SharedFlow |
| **Authentication** | Firebase Authentication, Jetpack Credential Manager, Google Identity (`googleid`) |
| **Cloud Database** | Cloud Firestore with strict per-user zero-trust security rules (`firestore.rules`) |
| **Local Storage** | SharedPreferences (App customization, alert thresholds, Guest Mode store) |
| **Typography** | Bundled static Vazirmatn font family (Regular, Medium, SemiBold, Bold) |
| **CI/CD** | GitHub Actions (automated APK build, artifact upload & Telegram delivery) |

---

## Project Structure

```text
.
├── .github/workflows/
│   └── build-apk.yml               # Automated Debug APK build & Telegram delivery
├── app/
│   ├── build.gradle.kts            # App module config (applicationId: ir.ishantia.finora)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/
│       │   ├── MainActivity.kt     # Root entry, Auth gating, Customization wiring
│       │   ├── auth/               # Credential Manager Google Sign-In & Firebase Auth
│       │   ├── data/               # FinanceDataSource, Firestore & Local Guest repos
│       │   ├── model/              # Domain models, Categories, Currencies & Analytics
│       │   ├── navigation/         # FinoraNavHost, Routes & animated transitions
│       │   ├── ui/
│       │   │   ├── components/     # Charts, Budget cards, Bottom sheets, CSV sheet
│       │   │   ├── screens/        # Auth, Dashboard, Transactions, Reports, Pie, Settings
│       │   │   └── theme/          # Color palettes, Dynamic Shapes, Typography, FinoraTheme
│       │   ├── util/               # Localization, Preferences, Jalali calendar, CSV, Notifier
│       │   └── viewmodel/          # FinanceViewModel & reactive UI state computation
│       └── res/                    # Adaptive icons, drawables, Vazirmatn fonts, strings
├── firestore.rules                 # Hardened zero-trust per-user Firestore security rules
├── firestore.test.js               # Firestore Security Rules emulator test suite
└── gradle/libs.versions.toml       # Centralized Gradle Version Catalog
```

---

## Getting Started

### Prerequisites
- **JDK 21**
- **Android SDK** (Compile SDK 36, Min SDK 24)
- **Gradle 9.3.1** (or Android Studio Ladybug / Meerkat+)

### Firebase Configuration (Required for Google Sign-In & Cloud Sync)
1. Create or open your project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name **`ir.ishantia.finora`** and add your signing keystore's **SHA-1** and **SHA-256** fingerprints.
3. Enable **Google** as a Sign-In provider under **Authentication → Sign-in method**.
4. Download `google-services.json` and place it in `app/google-services.json`.
5. Deploy `firestore.rules` to your Firestore database.

### Building Locally
```bash
# Build Debug APK
gradle :app:assembleDebug

# Run JVM / Robolectric Unit Tests
gradle :app:testDebugUnitTest
```
The compiled APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Automated CI/CD (GitHub Actions & Telegram Delivery)

Every push to the repository (or manual `workflow_dispatch`) triggers `.github/workflows/build-apk.yml`, which builds a signed `Finora-v<version>.apk`, uploads it to **GitHub Actions Artifacts**, and optionally sends the `.apk` file directly to a Telegram chat.

Configure the following **Repository Secrets** under `Settings → Secrets and variables → Actions → Repository secrets`:

| Secret Name | Required | Description |
| :--- | :---: | :--- |
| `GOOGLE_SERVICES_JSON` | For Google Sign-In | Raw JSON (or base64) content of `app/google-services.json` |
| `DEBUG_KEYSTORE_BASE64` | For Google Sign-In | Base64-encoded debug keystore whose SHA-1 matches Firebase |
| `TELEGRAM_BOT_TOKEN` | Optional | Bot token from [@BotFather](https://t.me/BotFather) for automatic APK delivery |
| `TELEGRAM_CHAT_ID` | Optional | Target Telegram user/chat ID (send `/start` to your bot once first) |

---

## Security & Privacy

- **Zero-Trust Firestore Rules**: All user collections (`/users/{userId}/accounts`, `/transactions`, `/budgets`) enforce strict owner-only access (`request.auth.uid == userId`), field whitelisting, type/range validation, and server timestamp checks.
- **No Hardcoded Credentials**: API configs, keystores, and bot tokens are never committed to source control and are injected strictly via CI secrets or local build configuration.
- **Offline Privacy**: Guest Mode keeps 100% of financial data stored locally on the device without external network transmission.

---

## License & Open-Source Attributions

This project is licensed under the **MIT License** — see the [`LICENSE`](LICENSE) file for full details.

### Third-Party Libraries & Assets
Finora builds on the following open-source libraries and assets, each governed by its respective license:

| Component | License |
| :--- | :--- |
| [AndroidX / Jetpack Compose / Navigation / Credential Manager](https://developer.android.com/jetpack) | Apache License 2.0 |
| [Kotlin & Kotlinx Coroutines](https://github.com/JetBrains/kotlin) | Apache License 2.0 |
| [Firebase Android SDK](https://github.com/firebase/firebase-android-sdk) | Apache License 2.0 |
| [Material Design Icons](https://github.com/google/material-design-icons) | Apache License 2.0 |
| [Vazirmatn Font](https://github.com/rastikerdar/vazirmatn) | SIL Open Font License 1.1 (OFL-1.1) |

---

<div align="center">
  <sub>Built with care using Kotlin, Jetpack Compose & Material Design 3.</sub>
</div>
