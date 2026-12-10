# WordCraft Android Architecture

WordCraft follows a clean, layered single-module architecture (`app`):

```
com.artcraft.wordcraft
├── model/          Pure-Kotlin immutable document model (Document, Block, Paragraph, Table, Styles, Numbering, Section)
├── docx/           OOXML (.docx) Zip + XML reader/writer, StyleResolver, PlainText & Markdown formats
├── editor/         Command-based EditorState, UndoManager (with coalescing), FindReplaceEngine, DocumentStats
├── render/         PagePaginator, PdfExporter (PdfDocument), WordCraftPrintAdapter (PrintManager)
├── data/
│   ├── db/         Room database for RecentDocEntity (URI, title, preview, pinned, size, timestamps)
│   ├── prefs/      DataStore Preferences (theme, paper-in-dark, default font/size/page size, autosave interval, units)
│   └── files/      DocumentRepository (SAF URI I/O + working copy) & AutosaveManager (crash recovery)
├── di/             AppContainer (manual DI)
├── util/           AppLogger (redacts document content), ClipboardHelper, UnitConverter
└── ui/
    ├── theme/      Material 3 dynamic color + fallback palette + typography
    ├── navigation/ WordCraftNavGraph (Home, Editor, Settings)
    ├── home/       Document Hub (Recents, Pinned, Search, Sort, Templates sheet, SAF Open/Create)
    ├── editor/     Adaptive Editor (Read/Edit modes, Print/Reflow layout, Toolbar, BottomSheets, Find/Replace)
    ├── settings/   Settings & About / Open-Source Licenses
    └── components/ Outline drawer & Keyboard Shortcuts dialog
```

## Threading & Lifecycle
- All file I/O, DOCX ZIP/XML parsing/serialization, PDF export, and bitmap downscaling run on `Dispatchers.IO` or `Dispatchers.Default`.
- `EditorViewModel` debounces autosave (configurable, default 1.5s) to an app-private working file (`filesDir/autosave/`) and flushes immediately on `ON_PAUSE` / `onStop`.
- Only document IDs/URIs are passed through Navigation/SavedStateHandle (never document bodies), preventing `TransactionTooLargeException`.

## Skill-Aligned Architectural Guarantees
1. **UDF & Side-Effect Isolation**: ViewModels never expose mutable collections or boolean snackbar flags; one-shot UI events flow through `Channel<UiEffect>(Channel.BUFFERED)`.
2. **Theme & Spacing System**: `ui/theme/Color.kt`, `ui/theme/Spacing.kt`, `ui/theme/Motion.kt`, and `ui/theme/Theme.kt` provide `WordCraftThemeTokens` and `WordCraftMotion` so UI screens remain token-driven and reduced-motion aware.
3. **Adaptive Navigation**: `HomeScreen` switches between compact top-bar + FAB + `LazyColumn` and expanded `NavigationRail` + `LazyVerticalGrid` using `WindowWidthSizeClass`.
