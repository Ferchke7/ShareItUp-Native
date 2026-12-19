# ShareItUp Native — Minimalist APS Planner for Desktop & Mobile

Native **Kotlin Multiplatform + Compose Multiplatform (Skia)** client for [ShareItUp](https://progress.duda.uz) (`Ferchke7/shareitup`), built from a single shared codebase for **Android**, **iOS**, **macOS**, **Windows**, and **Linux**.

## Downloads

Pre-built installers and mobile packages are published automatically on [GitHub Releases](https://github.com/Ferchke7/ShareItUp-Native/releases):

| Platform | Package | Description |
| :--- | :--- | :--- |
| **Android** | `ShareItUp-v1.0.0-android.apk` | Direct-installable Android APK (Android 8.0+) |
| **macOS** | `ShareItUp-v1.0.0-macos.dmg` | Native macOS Desktop app bundle |
| **Windows** | `ShareItUp-v1.0.0-windows-x64.msi` | Native Windows x64 MSI installer |
| **Linux** | `ShareItUp-v1.0.0-linux-amd64.deb` | Debian / Ubuntu native `.deb` package |
| **Universal JVM** | `ShareItUp-v1.0.0-desktop-universal.jar` | Portable standalone UberJAR (`java -jar ...`) |
| **Apple iOS** | `ShareItUp-v1.0.0-ios-arm64-framework.zip` | Compiled Kotlin/Native `ComposeApp.framework` + SwiftUI Xcode host (`iosApp/`) |

## Core Capabilities

1. **Minimalist Daily Execution (`Today`)**
   - Translates long books, syllabi, problem sets, or capstone roadmaps into concrete daily targets (e.g., `0 → 26 / 26 pages · ~2.0h`) with 1-click completion and a calm 25-minute focus timer.
2. **3-Way Book & Syllabus Blueprint Importer (`Plan · Books`)**
   - **Curated Blueprints:** 1-click plans for *Designing Data-Intensive Applications (DDIA)*, *OSTEP*, *Concurrency in Go*, *Algorithms 75*, *TOPIK II (4-Week Plan)*, and *Ship Open-Source MVP*.
   - **Paste Table of Contents:** Paste raw chapter lines (`1. Storage Engines - 42p`) in English, Korean (`쪽`), or Russian (`стр`) — auto-extracts sections, unit counts, reading hours, and sequential dependencies.
   - **Auto-Split Any Book:** Enter total pages/problems and chapter count to slice any book into exact sequential ranges (`1–35`, `36–70`, ...).
3. **Deterministic APS & Critical Path (`CPM`)**
   - Real-time topological scheduling across your personal Mon–Sun hour budget, WIP limit, and safety buffer, with 1-click overload fixes (`Move deadline`, `+h / week`).
4. **Cloud Sync + Instant Offline Local Mode**
   - Works immediately in **Local Device Mode** (zero sign-up required) or syncs live with [`https://progress.duda.uz`](https://progress.duda.uz) via Bearer session tokens (`X-Session-Token`), including Markdown notes and trilingual UI (`한국어` · `EN` · `RU`).

## Project Structure

```text
ShareItUp-Native/
├── composeApp/
│   └── src/
│       ├── commonMain/kotlin/uz/duda/shareitup/
│       │   ├── aps/ApsEngine.kt            # Topological CPM scheduler, TOC parser, book splitter
│       │   ├── i18n/Strings.kt             # Trilingual localization (KO / EN / RU)
│       │   ├── model/Models.kt             # Shared serializable domain & API DTOs
│       │   ├── network/ShareItUpApi.kt     # Ktor client for progress.duda.uz
│       │   ├── state/WorkspaceController.kt# Unified Cloud Sync + Offline Local controller
│       │   ├── ui/                         # Obsidian Charcoal & Amethyst adaptive UI
│       │   └── ShareItUpApp.kt             # Responsive Desktop sidebar / Mobile bottom-bar shell
│       ├── commonTest/                     # Unit tests for APS engine & TOC parser
│       ├── androidMain/                    # Android Activity, SharedPreferences store & adaptive icon
│       ├── desktopMain/                    # JVM Window entrypoint & ~/.shareitup store
│       └── iosMain/                        # UIKit ComposeUIViewController & NSUserDefaults store
└── iosApp/                                 # Xcode SwiftUI host project
```

## Building Locally

Requires **JDK 21**:

```bash
# Run shared APS unit tests
./gradlew :composeApp:desktopTest

# Launch Desktop app (Linux / macOS / Windows)
./gradlew :composeApp:run

# Package native Desktop installers
./gradlew :composeApp:packageDeb   # Linux
./gradlew :composeApp:packageDmg   # macOS
./gradlew :composeApp:packageMsi   # Windows

# Build Android APK (requires Android SDK)
./gradlew :composeApp:assembleDebug

# Build iOS framework (macOS with Xcode)
./gradlew :composeApp:linkReleaseFrameworkIosArm64
```
