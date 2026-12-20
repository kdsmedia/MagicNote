# AGENTS.md

## Project

MagicNote is a **native Android Kotlin note-taking app** with a static web version kept as a companion. The Android app is not a WebView: it uses Android Views, a native rich-text editor, SQLite, and the Storage Access Framework.

## Identity

- App name: `MagicNote`
- Android package / applicationId: `com.altomedia.magicnote`
- Version: `1.0.0` (versionCode `1`)
- Android minSdk `23`, targetSdk `35`, compileSdk `35`
- Release keystore: `android/keystore/ALTOMEDIA.jks`, alias `kdsmedia`, validity 10,000 days
- Certificate DN: `CN=ALTOMEDIA, OU=Developer, O=ALTOMEDIA, L=Karawang, ST=Jawa Barat, C=ID`

## Files

- `android/app/src/main/java/com/altomedia/magicnote/MainActivity.kt` — home list, search, select mode, pin, new note.
- `android/app/src/main/java/com/altomedia/magicnote/EditorActivity.kt` — editor, toolbar, dialogs, autosave, export, delete.
- `android/app/src/main/java/com/altomedia/magicnote/NoteAdapter.kt` — RecyclerView adapter and note cards.
- `android/app/src/main/java/com/altomedia/magicnote/data/Note.kt` — note model.
- `android/app/src/main/java/com/altomedia/magicnote/data/NoteDatabase.kt` — SQLiteOpenHelper CRUD, search, summaries.
- `android/app/src/main/java/com/altomedia/magicnote/util/RichText.kt` — rich-text JSON serialization, spans, links, images.
- `android/app/src/main/java/com/altomedia/magicnote/util/Paper.kt` — paper colors, patterns, tiled background drawable.
- `android/app/src/main/java/com/altomedia/magicnote/util/NoteFont.kt` — bundled TTF font definitions.
- `android/app/src/main/java/com/altomedia/magicnote/util/WindowInsets.kt` — edge-to-edge insets helper.
- `android/app/src/main/res/layout/` — native layouts.
- `android/app/src/main/assets/fonts/` — bundled TTF fonts and licenses.
- `index.html`, `styles.css`, `app.js` — separate static web version.
- `README.md` — user-facing identity, features, build, and storage notes.

## Build and test

```bash
cd android
./gradlew testDebugUnitTest
./gradlew assembleRelease bundleRelease
```

Outputs:

- `android/app/build/outputs/apk/release/app-release.apk`
- `android/app/build/outputs/bundle/release/app-release.aab`

Tests use Robolectric and run on the JVM. They cover SQLite CRUD/search, very long notes, rich-text round trips, links, images, autosave, and launching the editor from the home screen. Add tests for behavior changes; do not rely only on compilation.

## Secrets and ignored files

Never commit:

- `android/keystore.properties` (contains signing passwords)
- `android/local.properties` (machine-specific SDK path)
- `android/build/`, `android/app/build/`, `android/.gradle/`
- Other `*.jks` / `*.keystore` files

Exception: `android/keystore/ALTOMEDIA.jks` is committed at the owner's explicit request. The repository is public, so treat this key as exposed. Do not use it for a new production app. `keystore.properties` remains ignored and must never be committed.

The release signing config reads `android/keystore.properties`. If that file is absent, the release build is unsigned rather than failing with embedded credentials.

## Architecture notes

### Home and selection

- `MainActivity` loads lightweight summaries via `NoteDatabase.getSummaries(query)`. The query uses `substr(plain_text, 1, 240)` for previews and filters with SQL `LIKE`, so opening the home screen does not load full note bodies.
- Sort order is `pinned DESC, updated_at DESC`.
- Select mode is UI state in `MainActivity`; `selectedIds` is a `LinkedHashSet`. Long-press enters select mode, the **Pilih** button toggles it, and the bottom bar handles select-all, edit-one, delete-selected, and cancel.
- A note card click opens the editor; in select mode it toggles selection. The pin button is hidden in select mode.

### Storage

- SQLite database: `magicnote.db`, table `notes`.
- Columns: `id, title, content_json, plain_text, bg_color, bg_pattern, font, pinned, created_at, updated_at`.
- `content_json` stores the rich-text run model. `plain_text` stores the full searchable text.
- There is **no character limit**: no `maxLength`, no `InputFilter.LengthFilter`, no content truncation. SQLite `TEXT` stores the full title and body. Only the home preview is truncated to 240 characters.
- Images are saved as JPEG files under `files/images/` and referenced by absolute path inside `content_json`.

### Rich text

- `RichText.encode()` converts an `Editable` into `{"version":1,"runs":[...]}`. Text runs store bold, italic, underline, strike, color, and link URL. Image runs store the file path.
- `RichText.encode()` uses `nextSpanTransition()` to walk style boundaries instead of checking every character; keep this when editing the serializer.
- `RichText.decode()` rebuilds a `SpannableStringBuilder` with `StyleSpan`, `ForegroundColorSpan`, `UnderlineSpan`, `StrikethroughSpan`, `URLSpan`, and `ImageSpan`.
- Formatting actions use the current selection. If there is no selection, `targetRange()` applies the action to the word at the cursor; if there is no word, the UI asks the user to select text.
- Link insertion replaces the selection with the display text and applies a `URLSpan`, link color, and underline. URL normalization accepts `http`, `https`, `mailto`, and `tel`; other schemes are rejected.
- Image insertion decodes with sampling, scales to at most 1024 px, saves JPEG, and inserts an `ImageSpan`. Guard the selection across the system image picker with `pendingImageSelection`.

### Autosave and lifecycle

- `EditorActivity` watches title and body changes, debounces 650 ms, then saves the full note.
- `onPause()` saves immediately, so moving the app to the background preserves the latest edits.
- `saveNote()` updates `updatedAt`, writes SQLite, and updates the status label and timestamp meta.
- Deleting a note sets `noteDeleted = true` before finishing so `onPause()` cannot save a deleted note again.
- `saveAndFinish()` is used by the back button and the system back callback.

### Export and UI

- Export uses `ActivityResultContracts.CreateDocument("text/plain")` and writes UTF-8, so the user chooses the destination through Android SAF.
- The export text includes title, created/updated timestamps, and the full body; it is not truncated.
- Paper backgrounds use a tiled `BitmapDrawable` (28 dp tile) for lines, grid, or dots; plain uses `ColorDrawable`.
- Dark paper (`night`) changes only the body text/hint colors. The title, meta, and top bar stay on the cream app background and remain ink-colored.
- Edge-to-edge insets are applied on the root view; system bars, display cutout, and IME are padded. MainActivity and EditorActivity both use `applyEdgeToEdge()`.
- External fonts are bundled under `assets/fonts/`. Do not add network font loading or an INTERNET permission.

### Web companion

- The root web app is separate and still uses `localStorage` key `magicnotes.v1`.
- Keep the web version dependency-free; it has no build step.
- Do not reintroduce Google Fonts links in the web app; `fonts/` contains local woff2 files.
- Web and Android data stores are independent; there is no sync.

## UI conventions

- Copy is in Indonesian, casual but concise.
- Keep the warm paper aesthetic, purple accent, rounded cards, and the ruled-paper editor.
- Preserve responsive behavior: the toolbar scrolls horizontally, note cards stack, and the editor uses the full remaining height.
- Prefer native Android Views and Material components. Do not add a WebView.
