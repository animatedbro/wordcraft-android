# WordCraft Android — Feature Matrix

This matrix maps every user-facing feature discovered in the desktop WordCraft source (`wordcraft-0.20.2`, crates `doc`, `docx`, `formats`, `engine`, `layout`, `pdf`, `ui-egui`) to its Android disposition:

- **PORTED**: Implemented natively on Android with equivalent capability.
- **ADAPTED**: Redesigned for touchscreens, small displays, software keyboards, and Android lifecycle.
- **DEFERRED**: Omitted from v1 due to mobile complexity/scope, with rationale (rare).
- **DROPPED**: Desktop-only concept inapplicable to Android.

## 1. File Formats & I/O
| Feature | Source Crate | Status | Android Implementation / Rationale |
|---|---|---|---|
| `.docx` (ECMA-376 Transitional) read & write | `crates/docx` | PORTED | Custom `ZipInputStream`/`ZipOutputStream` + `XmlPullParser`/`XmlSerializer` in `docx/DocxReader.kt` & `DocxWriter.kt`. Preserves unknown XML parts and unknown attributes (`passthrough` map) for lossless round-trip. |
| `.docx` Strict Open XML read | `crates/docx` | PORTED | Namespace normalization in `DocxReader.kt` maps Strict namespaces to Transitional on read. |
| Plain text (`.txt`) import & export | `crates/formats/src/txt.rs` | PORTED | `PlainTextFormat.kt` reads/writes UTF-8 lines as paragraphs. |
| Markdown (`.md`) import & export | `crates/formats/src/markdown.rs` | PORTED | `MarkdownFormat.kt` supports headings (`#`), bold/italic/strike/code, bullet/numbered lists, horizontal rules, and links. |
| PDF export (selectable text, tables, images) | `crates/pdf` | PORTED | `render/PdfExporter.kt` using `android.graphics.pdf.PdfDocument` honoring page size, margins, fonts, tables, images, and page breaks. |
| Native system printing | `crates/ui-egui/src/printing.rs` | ADAPTED | `render/WordCraftPrintAdapter.kt` integrated with Android `PrintManager`. |
| `.odt`, `.rtf`, `.html`, `.tex` import/export | `crates/formats` | DEFERRED | Deferred to keep v1 APK lean and focused on `.docx`, `.md`, `.txt`, and PDF export. |
| Legacy `.doc` (97–2003 OLE/CFB) import | `crates/doc/src/cfb_guard.rs` | DEFERRED | Legacy binary `.doc` requires a full OLE2 Compound File Binary parser; deferred in favor of `.docx` (per spec). |
| Encrypted/password-protected `.docx` | `crates/docx` | ADAPTED | Detected gracefully on open with a friendly error message instead of crashing. |
| Storage Access Framework & Intents | `crates/ui-egui/src/file_dialogs.rs` | ADAPTED | Replaced desktop file dialogs with `ActivityResultContracts.OpenDocument`, `CreateDocument`, `ACTION_VIEW`/`ACTION_EDIT`/`ACTION_SEND` intent filters, and `FileProvider` sharing. |

## 2. Home, Templates & Document Management
| Feature | Source Crate | Status | Android Implementation / Rationale |
|---|---|---|---|
| Backstage Home (Recent documents, Pin, Search, Sort) | `crates/ui-egui/src/backstage` | ADAPTED | Material 3 Home screen with Room-backed recent documents, first-line preview, size/format badges, search bar, date/name sorting, and pin/unpin. |
| Built-in Templates (Blank, Letter, Resume, Report, Meeting Notes, Essay) | `crates/engine/src/cmd/templates.rs` | PORTED | In-code `Document` builders in `model/Templates.kt`, presented in a Material 3 `ModalBottomSheet`. |
| Autosave & Crash Recovery | `crates/engine/src/recovery.rs` | ADAPTED | Debounced 1.5s autosave + `ON_PAUSE`/`onStop` flush to internal storage + cursor/scroll/zoom persistence; prompts "Recover unsaved changes?" after process death. |

## 3. Text & Character Formatting
| Feature | Source Crate | Status | Android Implementation / Rationale |
|---|---|---|---|
| Bold, Italic, Underline, Strikethrough | `crates/doc/src/props/char_props.rs` | PORTED | `CharProps` + formatting toolbar toggles with active-state reflection and `Ctrl+B/I/U` shortcuts. |
| Subscript & Superscript | `crates/doc/src/props/char_props.rs` | PORTED | `VertAlign` (`Baseline`, `Superscript`, `Subscript`) in `CharProps` and "More formatting" bottom sheet. |
| Font family & Font size | `crates/doc/src/props/char_props.rs` | PORTED | Mapped to `SansSerif`, `Serif`, `Monospace`, `Cursive`, `Default`; original DOCX font name preserved in `CharProps.font` for round-trip. |
| Text color & Highlight color | `crates/doc/src/props/char_props.rs` | PORTED | `TextColor` & `Highlight` palettes in toolbar and bottom sheet. |
| All Caps / Small Caps / Clear Formatting | `crates/engine/src/cmd/font.rs` | PORTED | Supported in `EditorCommand` and More Formatting sheet. |
| Rich Clipboard (HTML + plain text) | `crates/ui-egui/src/system_clipboard.rs` | ADAPTED | `ClipboardHelper.kt` uses Android `ClipData` with HTML + plain text fallback and "Paste plain text". |
| Spell Check | `crates/engine/src/cmd/review/proofing.rs` | ADAPTED | Uses Android's built-in IME/platform spell-checker (`TextServicesManager` / `BasicTextField` suggestions) toggled via Settings, rather than bundling Hunspell dictionaries. |

## 4. Paragraph Formatting, Styles & Lists
| Feature | Source Crate | Status | Android Implementation / Rationale |
|---|---|---|---|
| Alignment (Left/Start, Center, Right/End, Justify) | `crates/doc/src/props/para_props.rs` | PORTED | Logical alignment with RTL awareness (`Align`) in toolbar and paragraph sheet. |
| Indents (Left, Right, First-line / Hanging) & Indent/Outdent | `crates/doc/src/props/para_props.rs` | PORTED | Stepper/slider controls in Paragraph sheet + toolbar Indent/Outdent buttons + `Tab`/`Shift+Tab`. |
| Spacing (Before, After, Line spacing) & Keep-with-next | `crates/doc/src/props/para_props.rs` | PORTED | Preserved in `ParaProps` and editable in Paragraph bottom sheet. |
| Styles (`Normal`, `Title`, `Subtitle`, `Heading 1–6`, `Quote`, `Code`) & `basedOn` inheritance | `crates/doc/src/styles.rs` | PORTED | `StyleSheet` & `StyleResolver.kt` resolve `docDefaults` → `basedOn` chain → paragraph/run overrides. |
| Bulleted & Numbered Lists (multi-level, Enter continuation, Backspace/empty exit) | `crates/doc/src/numbering.rs` | PORTED | `Numbering` model (`AbstractNum`, `Num`, `Level`) with `numbering.xml` read/write and smart Enter/Tab behavior. |

## 5. Tables, Images & Objects
| Feature | Source Crate | Status | Android Implementation / Rationale |
|---|---|---|---|
| Tables (rows, columns, cell text, shading, borders, colSpan/vMerge) | `crates/doc/src/table.rs` | ADAPTED | Tap-to-edit cells, contextual Table bottom sheet (insert/delete row/col, merge/split, shading, borders, column width slider with ≥48dp targets). |
| Images (insert from Photo Picker / Camera, resize, alt text, downscale) | `crates/doc/src/para/inline_object.rs` | ADAPTED | `PickVisualMedia` & `TakePicture` via `FileProvider`; background bitmap downscaling; corner drag/slider resize and alt-text editor. |
| Hyperlinks (insert, tap to open with confirmation chip, long-press to edit) | `crates/doc/src/link.rs` | ADAPTED | Stored in `w:hyperlink` + relationships; tap opens confirmation chip, long-press opens link editor sheet. |
| Page Breaks & Horizontal Rules | `crates/doc/src/para.rs` | PORTED | `Block.PageBreak` and `Block.HorizontalRule` (`o:hr`) with full DOCX round-trip. |
| Shapes, WordArt, SmartArt, Equations, Charts | `crates/doc/src/math.rs`, `smart_art.rs` | DEFERRED | Complex vector/formula editors deferred; unknown DOCX DrawingML/OMML XML parts are preserved in `passthrough` on round-trip. |

## 6. Page Setup, Navigation, Review & Adaptive UI
| Feature | Source Crate | Status | Android Implementation / Rationale |
|---|---|---|---|
| Page Setup (A4, Letter, Legal, Orientation, Margins) | `crates/doc/src/section.rs` | ADAPTED | `SectionProps` (`w:sectPr`) editable in Page Setup bottom sheet with cm/in unit toggle. |
| Headers & Footers | `crates/doc/src/parts.rs` | PORTED | Parsed/written as `header1.xml`/`footer1.xml` parts, editable via Page Setup / Header-Footer sheet, rendered in Print Layout & PDF. |
| Read Mode vs Edit Mode | `crates/ui-egui/src/canvas/reading.rs` | ADAPTED | Opens existing files in Read Mode (pinch-to-zoom 25%–400%, smooth scroll, tap-to-edit) like Google Docs / Word mobile. |
| Print Layout vs Mobile Reflow View | `crates/ui-egui/src/canvas/pages.rs` | ADAPTED | Toggleable between paginated page cards with margins/headers/footers and screen-width reflow; choice persisted. |
| Find & Replace (match case, whole word, next/prev, count, replace/all) | `crates/engine/src/cmd/find_pattern.rs` | ADAPTED | Top in-document bar with match counter and steppers. |
| Document Outline / Navigation Drawer & Page Jump | `crates/ui-egui/src/panes/nav.rs` | ADAPTED | `ModalNavigationDrawer` (or persistent pane on tablets) listing headings and page jump. |
| Word, Character, Page Count & Reading Time | `crates/doc/src/text_walk.rs` | PORTED | `DocumentStats.kt` shown in Statistics bottom sheet. |
| Track Changes, Comments, Mail Merge, Zotero, MCP Server | `crates/engine`, `crates/zotero`, `crates/mcp` | DEFERRED | Deferred for mobile v1; existing comments/revisions XML parts are preserved in `passthrough` on DOCX round-trip. |
| Multi-window desktop tiling, Menu bar, Ribbon tabs, CLI | `apps/wordcraft-cli`, `crates/ui-egui/src/ribbon.rs` | DROPPED | Desktop-only UI paradigms replaced by Material 3 bottom sheets, keyboard-docked toolbar, and `WindowSizeClass` adaptive rail/two-pane layout. |
| Hardware Keyboard Shortcuts | `crates/ui-egui/src/keys/shortcuts.rs` | PORTED | `Ctrl+B/I/U/Z/Y/S/F/P/A`, `Ctrl+Shift+Z`, `Ctrl+Plus/Minus`, `Tab`/`Shift+Tab`, plus Shortcuts Help dialog. |
