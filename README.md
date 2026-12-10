# WordCraft for Android

**WordCraft** is a native, offline-first Android word processor written in 100% Kotlin with Jetpack Compose and Material 3. It reads and writes `.docx` (ECMA-376 WordprocessingML), Markdown (`.md`), and plain text (`.txt`), and exports print-ready PDFs.

## Features
- **Document Hub**: Recent documents with first-line previews, pinned/starred items, search, sort by date/name, rename, duplicate, share, PDF export, and 6 built-in templates (Blank, Letter, Resume, Report, Meeting Notes, Essay).
- **Android-Native File Access**: Storage Access Framework (`OpenDocument` / `CreateDocument`) with persistable URI permissions, `ACTION_VIEW` / `ACTION_EDIT` / `ACTION_SEND` intent support, and `FileProvider` sharing. No broad storage permissions required.
- **Rich `.docx` Engine**: Custom lightweight OOXML reader/writer supporting paragraphs, runs (bold, italic, underline, strikethrough, sub/superscript, colors, highlights, fonts, sizes), style inheritance (`styles.xml` + `docDefaults`), bulleted & numbered lists (`numbering.xml`), tables (borders, shading, column widths, merges), inline images, hyperlinks, headers/footers, page setup (`w:sectPr`), and passthrough preservation of unknown XML parts.
- **Mobile-First Editor**:
  - **Read Mode** (default on open) with pinch-to-zoom (25%–400%) and tap-to-edit.
  - **Edit Mode** with an IME-docked horizontally scrollable formatting toolbar and Material 3 bottom sheets for formatting, styles, page setup, insert, and table editing.
  - **Print Layout** (real page boundaries, margins, headers/footers) and **Mobile Reflow** view.
  - **Find & Replace** bar, **Document Outline** drawer, **Document Statistics** sheet, and **Hardware Keyboard Shortcuts** (`Ctrl+B/I/U/Z/Y/S/F/P/A`, `Tab`/`Shift+Tab`).
- **Crash-Safe Autosave**: Debounced internal autosave + `onPause`/`onStop` flush + recovery prompt after process death.
- **Adaptive & Accessible**: `WindowSizeClass` support (phone single-pane vs. tablet/foldable navigation rail & top ribbon), Material You dynamic color, light/dark/system themes with optional white paper in dark mode, RTL support, and 48dp touch targets.

## Repository Structure
```
.
├── .github/workflows/android.yml   # GitHub Actions CI (tests, debug APK, optional signed release)
├── app/                            # Android application module (Kotlin + Compose)
├── docs/                           # FEATURE_MATRIX.md, DECISIONS.md, ARCHITECTURE.md
├── gradle/                         # Version catalog (libs.versions.toml) & wrapper properties
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

> **Note on Gradle Wrapper**: `gradle/wrapper/gradle-wrapper.jar` is intentionally omitted so the repository contains no binary files. GitHub Actions uses `gradle/actions/setup-gradle` to invoke `gradle` directly. If you build locally, run `gradle wrapper` once to generate `gradle-wrapper.jar`, or run `gradle assembleDebug`.

## Building with GitHub Actions
1. Push this project to the root of a GitHub repository (`main` or `master` branch).
2. Open the **Actions** tab in GitHub to view the **Android CI** workflow (or trigger it manually via **Run workflow**).
3. Once the **Test & Build Debug APK** job completes, open the workflow run and download the **`app-debug-apk`** artifact.

## Installing the APK on Android
1. Download and unzip `app-debug-apk` on your Android device.
2. Tap the `.apk` file; when prompted, enable **Install unknown apps** for your file manager or browser.
3. Confirm installation.

## Setting Up Release Signing (Optional)
To enable the **Build Signed Release APK** job in `.github/workflows/android.yml`, add these four repository secrets in **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Base64-encoded `.jks`/`.keystore` file (`base64 -w0 release.keystore`)
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: Signing key alias
- `KEY_PASSWORD`: Signing key password

When a `v*` tag is pushed with these secrets configured, the signed release APK is also attached to a GitHub Release automatically.

## Known Limitations
- Legacy binary `.doc` (97–2003), `.odt`, `.rtf`, `.html`, and `.tex` formats are not imported in v1 (`.docx`, `.md`, `.txt`, and PDF export are supported).
- Encrypted/password-protected `.docx` files are detected and refused with a friendly message.
- Complex embedded DrawingML shapes, SmartArt, charts, and OMML equations are not rendered in-editor, though their XML parts are preserved untouched on `.docx` round-trip.
