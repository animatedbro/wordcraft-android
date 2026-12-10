# Architectural & Product Decisions

## 1. App Identity & SDK Targets
- **App Name**: `WordCraft`
- **Package / applicationId**: `com.artcraft.wordcraft` (debug suffix `.debug`)
- **Min SDK**: `26` (Android 8.0) — provides `android.graphics.pdf.PdfDocument`, adaptive icons, `WindowInsets`, and modern `java.nio` / `java.util.zip`.
- **Compile & Target SDK**: `35` (Android 15) — enables edge-to-edge, predictive back (`enableOnBackInvokedCallback`), and latest Material 3 / Compose APIs.
- **Languages**: 100% Kotlin, zero Java source files.

## 2. Dependency Injection: Manual `AppContainer`
- **Choice**: Manual constructor injection via `AppContainer` in `WordCraftApp` and `ViewModelProvider.Factory` helpers.
- **Rationale**: Zero annotation-processing or Hilt/JavaPoet version-skew risk in CI, faster clean builds, and explicit dependency graph for a single-module app.

## 3. Toolchain & Library Versions
- **Gradle**: `8.11.1`
- **Android Gradle Plugin (AGP)**: `8.7.3`
- **Kotlin**: `2.1.0` (with `org.jetbrains.kotlin.plugin.compose` `2.1.0`)
- **KSP**: `2.1.0-1.0.29` (exact match for Kotlin `2.1.0`)
- **Compose BOM**: `2024.12.01` (Material 3, `material3-window-size-class`, `material-icons-extended`)
- **Navigation Compose**: `2.8.5`
- **Lifecycle**: `2.8.7`
- **Room**: `2.6.1` (via KSP)
- **DataStore Preferences**: `1.1.1`
- **Coroutines**: `1.9.0`
- **JUnit**: `4.13.2`

## 4. Custom OOXML Engine (No Apache POI / docx4j)
- Implemented directly with `java.util.zip.ZipInputStream` / `ZipOutputStream` and Android's `XmlPullParser` / `XmlSerializer` (with a pure-JVM `XmlPullParserFactory` fallback for unit tests).
- Preserves unknown ZIP parts (charts, SmartArt, themes, customXml, macros, comments) in `Document.passthrough` so round-tripping MS Word files never destroys unsupported content.

## 5. Document Model & Editor Engine
- Immutable `Document`, `SectionProps`, `Block` (`Paragraph`, `Table`, `ImageBlock`, `PageBreak`, `HorizontalRule`), and `TextRun` (`CharProps`) data classes enable O(1) structural sharing in the `UndoManager` (capped at 100 steps, with typing coalescing).
- Virtualized `LazyColumn` of blocks using `BasicTextField` with `TextFieldValue` and `AnnotatedString` span mapping, keeping keystrokes localized to the edited paragraph so 100+ page documents scroll and type smoothly.
- Cross-paragraph selection/copy/delete and Enter/Backspace paragraph split/merge are handled directly through `EditorState` commands.

## 6. Fonts & Offline Privacy
- Uses Android system `FontFamily` (`SansSerif`, `Serif`, `Monospace`, `Cursive`, `Default`) and maps common DOCX font names (Calibri, Aptos, Arial, Times New Roman, Georgia, Courier New, Consolas) to the closest family while preserving the original font name string in `CharProps.font` for lossless DOCX export.
- Zero `INTERNET` permission, zero analytics, zero Play Services dependencies.

## 8. Engineering, Compose, Motion, and Architecture Skills Applied
The Android implementation adheres to patterns synthesized from the 14 reference skill repositories:
- **Unidirectional Data Flow & One-Shot Effects** (`rcosteira79/android-skills`, `dpconde/claude-android-skill`, `chrisbanes/skills`): `HomeViewModel`, `EditorViewModel`, and `SettingsViewModel` expose `StateFlow` state collected via `collectAsStateWithLifecycle()` and emit one-shot navigation, snackbar, share, and permission-recovery events through `Channel(Channel.BUFFERED)` (`receiveAsFlow()`) collected inside `repeatOnLifecycle(Lifecycle.State.STARTED)`.
- **Compose Stability & Phase-Correct Performance** (`hamen/compose_skill`, `aldefy/compose-skill`, `chrisbanes/skills`): Domain and UI models (`Document`, `Block`, `Paragraph`, `Table`, `SectionProps`, `StyleSheet`, `Numbering`, `UserSettings`, `RecentDocEntity`, `ActiveTableCell`, `HomeUiState`) are annotated with `@Immutable`; `DocId` uses `@JvmInline value class`; every `LazyColumn` and `LazyVerticalGrid` provides both `key` and `contentType`; formatting toggle animations pipe scale into `Modifier.graphicsLayer` without layout relayout or cross-phase back-writes.
- **Material 3 Motion & Reduced-Motion Accessibility** (`LottieFiles/motion-design-skill`, `Rkj0123/motion-ui-skill`, `iart-ai/motion-skills`, `nolangz/pixel2motion`): `WordCraftMotion` centralizes M3 easing and duration tokens, while `rememberReducedMotionEnabled()` checks `Settings.Global.ANIMATOR_DURATION_SCALE` so all transitions collapse cleanly when system animations are disabled.
- **Adaptive Layouts, Theme Tokens & Review Hygiene** (`android/skills`, `Drjacky/claude-android-ninja`, `pluginagentmarketplace/custom-plugin-android`, `liuyi0808/android-review`): `HomeScreen` adapts with a `NavigationRail` + `LazyVerticalGrid` on `Medium`/`Expanded` window sizes; `WordCraftSpacing` enforces an 8dp grid; `WordCraftThemeTokens` centralizes paper, ink, grid, and highlight colors (`Color(0x...)` is confined to `ui/theme/Color.kt`); `DataStore` recovers from `IOException` via `emptyPreferences()`; and `SettingsRepository` / `AppLogger` never leak document text.
