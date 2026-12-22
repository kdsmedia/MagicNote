# AGENTS.md

## Project

MagicNote is a **native Android Kotlin note-taking app** with a static web version kept as a companion. All note screens use Android Views, a native rich-text editor, SQLite, and the Storage Access Framework. MagicNaskah is the one WebView screen: it loads the bundled `MagicNaskah.html` so its UI and features match the standalone HTML exactly.

## Identity

- App name: `MagicNote`
- Android package / applicationId: `com.altomedia.magicnotes`
- Version: `1.4.14` (versionCode `28`)
- Android minSdk `23`, targetSdk `36`, compileSdk `36` (Android 16)
- Build: AGP `8.10.1`, Gradle `8.11.1`, build-tools `36.0.0`, JDK 17+
- Release keystore: `android/keystore/ALTOMEDIA.jks`, alias `kdsmedia`, validity 10,000 days
- Certificate DN: `CN=ALTOMEDIA, OU=Developer, O=ALTOMEDIA, L=Karawang, ST=Jawa Barat, C=ID`

## Files

- `android/app/src/main/java/com/altomedia/magicnotes/MainActivity.kt` — home list, search, filters, sort, select mode, trash, backup/restore, text import, share intent, app lock, Google sign-in dialog, admin auto-open.
- `android/app/src/main/java/com/altomedia/magicnotes/EditorActivity.kt` — editor, toolbar, dialogs, autosave, reminders, voice/OCR, export, soft delete.
- `android/app/src/main/java/com/altomedia/magicnotes/TutorialActivity.kt` — scrollable, card-based in-app tutorial opened from **Lainnya → Tutorial** and the empty-state **Lihat tutorial** button.
- `android/app/src/main/java/com/altomedia/magicnotes/NaskahActivity.kt` — WebView host for the bundled `MagicNaskah.html` film-script studio. Serves assets through `WebViewAssetLoader`, exposes `AltoNative` for Google sign-in, clipboard, downloads, notifications, external links, and generation state, and bridges the native Firebase session into the HTML client.
- `android/app/src/main/java/com/altomedia/magicnotes/AdminActivity.kt` — in-app admin panel: users, account status, logout, ALTO enable/disable; admin-only.
- `android/app/src/main/java/com/altomedia/magicnotes/NoteAdapter.kt` — RecyclerView adapter and note cards.
- `android/app/src/main/java/com/altomedia/magicnotes/data/Note.kt` — note model.
- `android/app/src/main/java/com/altomedia/magicnotes/data/NoteDatabase.kt` — SQLiteOpenHelper CRUD, search, summaries, folders, tags, trash, reminders; user-facing queries are scoped by `owner_uid`. `getAllContentJsonAnyOwner()` is the internal exception used by image cleanup so files referenced by another account are never deleted.
- `android/app/src/main/java/com/altomedia/magicnotes/data/NoteOwner.kt` — resolves the active note scope (Firebase UID or device-local guest).
- `android/app/src/main/java/com/altomedia/magicnotes/util/RichText.kt` — rich-text JSON serialization, spans, links, images, code style.
- `android/app/src/main/java/com/altomedia/magicnotes/util/Paper.kt` — paper colors, patterns, tiled background drawable.
- `android/app/src/main/java/com/altomedia/magicnotes/util/NoteFont.kt` — bundled TTF font definitions.
- `android/app/src/main/java/com/altomedia/magicnotes/util/WindowInsets.kt` — edge-to-edge insets helper.
- `android/app/src/main/java/com/altomedia/magicnotes/util/BackupManager.kt` — ZIP backup/restore of notes and images.
- `android/app/src/main/java/com/altomedia/magicnotes/util/NoteImageStore.kt` — removes orphaned JPEGs after permanent note deletion while preserving images referenced by any owner.
- `android/app/src/main/java/com/altomedia/magicnotes/util/TagUtils.kt` — tag normalization and display.
- `android/app/src/main/java/com/altomedia/magicnotes/util/Reminders.kt` — WorkManager scheduling and notifications.
- `android/app/src/main/java/com/altomedia/magicnotes/util/ReminderWorker.kt` — reminder worker.
- `android/app/src/main/java/com/altomedia/magicnotes/util/AppLock.kt` — biometric/device-credential lock.
- `android/app/src/main/java/com/altomedia/magicnotes/util/NoteTemplates.kt` — built-in note templates.
- `android/app/src/main/java/com/altomedia/magicnotes/util/TextImport.kt` — `.txt`/`.md` import title/body normalization.
- `android/app/src/main/java/com/altomedia/magicnotes/util/NoteStats.kt` — word, character, and reading-time counts.
- `android/app/src/main/java/com/altomedia/magicnotes/util/TextSearch.kt` — plain-text find/replace matching.
- `android/app/src/main/java/com/altomedia/magicnotes/util/EditorLinkMovementMethod.kt` — keeps cursor/selection editing while making URL spans tappable.
- `android/app/src/main/java/com/altomedia/magicnotes/util/SearchHighlightSpan.kt` — temporary find-result highlight.
- `android/app/src/main/java/com/altomedia/magicnotes/util/NoteImageExporter.kt` — renders a note to a 1080 px PNG.
- `android/app/src/main/java/com/altomedia/magicnotes/widget/MagicNoteWidgetProvider.kt` — home-screen widget.
- `android/app/src/main/java/com/altomedia/magicnotes/util/UpdateManager.kt` — OTA manifest, download, SHA-256/signature verification, installer.
- `android/app/src/main/java/com/altomedia/magicnotes/util/AuthManager.kt` — Google Sign-In via Credential Manager and Firebase Authentication.
- `android/app/src/main/java/com/altomedia/magicnotes/util/CloudStore.kt` — Firestore profile and disabled-account check. No Firebase Storage.
- `android/app/src/main/java/com/altomedia/magicnotes/util/AltoAssistant.kt` — ALTO prompt builder, Firestore config/key rotation, Gemini REST client with JSON mode and inline images.
- `android/app/src/main/java/com/altomedia/magicnotes/util/NaskahEngine.kt` — legacy native MagicNaskah engine retained for offline tests and fallback work; the shipped Naskah screen uses the HTML client.
- `android/app/src/main/java/com/altomedia/magicnotes/util/NaskahStyles.kt` — 31 visual-style presets and cinematography options used by the legacy native engine and tests.
- `android/app/src/main/java/com/altomedia/magicnotes/util/AdminStore.kt` — admin email check, user listing, disable/clear profile, ALTO config read/write.
- `ALTOMEDIA/latest.json` and `ALTOMEDIA/SHA256SUMS.txt` — OTA metadata. `ALTOMEDIA/MagicNote-*.apk` is the committed primary OTA payload; GitHub Release assets are the fallback and Play Store artifact.
- `ALTOMEDIA/admin/index.html` — optional GitHub Pages admin panel backup: users, profile status, ALTO enable/disable. The primary panel is `AdminActivity`.
- `ALTOMEDIA/gemini-keys.json` — legacy public key list; the current panel uses Firestore `config/altoPublic` and `config/altoSecrets` instead.
- `firestore.rules`, `firebase.json`, `.firebaserc` — Firebase security rules and project config. Firebase Storage is not used.
- `android/app/src/main/res/layout/` — native layouts.
- `android/app/src/main/assets/MagicNaskah.html` — bundled standalone MagicNaskah UI (the reference UI).
- `android/app/src/main/assets/tailwind.js` — offline Tailwind runtime used by MagicNaskah.
- `android/app/src/main/assets/firebase-config.js` — Firebase Web app config for project `magicnotes-32d73` and native default-key handoff for MagicNaskah. It must stay on the same project as `google-services.json`; `NaskahLayoutTest` asserts this.
- `android/app/src/main/assets/fonts/` — bundled TTF fonts and licenses.
- `index.html`, `styles.css`, `app.js` — separate static web version.
- `README.md` — user-facing identity, features, build, and storage notes.

## Build and test

```bash
cd android
./gradlew testDebugUnitTest
./gradlew assembleRelease        # direct APK with OTA
./gradlew bundlePlayRelease      # Play AAB without OTA/install permission
```

Outputs:

- `android/app/build/outputs/apk/release/app-release.apk`
- `android/app/build/outputs/bundle/playRelease/app-playRelease.aab`

Tests use Robolectric and run on the JVM. They cover SQLite CRUD/search, folders/tags, trash, reminders, app-lock preference, backup/restore, OTA manifest parsing and SHA-256, very long notes, rich-text round trips including code style, links, images, autosave, live stats, text search, text import, PNG rendering, launching the editor from the home screen, ALTO prompt construction, and blocking non-admin access to `AdminActivity`. Add tests for behavior changes; do not rely only on compilation. The current audit suite has 84 tests, all passing; lint has 0 errors.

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

- `MainActivity` loads lightweight summaries via `NoteDatabase.getSummaries(query, ...)`. The query uses `substr(plain_text, 1, 240)` for previews and filters with SQL `LIKE`, so opening the home screen does not load full note bodies.
- Filters: all, pinned, trash, folder, and tag. Sorts: newest, oldest, title A–Z, title Z–A. Trash is excluded from normal lists and shown only in the trash filter.
- Select mode is UI state in `MainActivity`; `selectedIds` is a `LinkedHashSet`. Long-press enters select mode, the **Pilih** button toggles it, and the bottom bar handles select-all, edit-one, trash/restore, permanent delete, and cancel.
- A note card click opens the editor; in select mode it toggles selection. In trash, a card opens a restore/permanent-delete dialog. The pin button is hidden in select mode and trash.

### Storage

- SQLite database: `magicnote.db`, table `notes`, schema version 3. Every row has `owner_uid`; signed-in notes use the Firebase UID and signed-out notes use the `local` scope. All reads and mutations are owner-scoped.
- Columns: `id, owner_uid, title, content_json, plain_text, bg_color, bg_pattern, font, pinned, created_at, updated_at, folder, tags, deleted_at, reminder_at, is_private`.
- `onUpgrade` adds v2 columns without dropping notes, then adds `owner_uid` in v3 and assigns legacy rows to the active owner. `deleted_at` is soft-delete; `reminder_at` stores reminder time; `is_private` is reserved for future private-note filtering.
- `content_json` stores the rich-text run model. `plain_text` stores the full searchable text.
- There is **no character limit**: no `maxLength`, no `InputFilter.LengthFilter`, no content truncation. SQLite `TEXT` stores the full title and body. Only the home preview is truncated to 240 characters.
- Images are saved as JPEG files under `files/images/` and referenced by absolute path inside `content_json`.
- The repository `STORAGE/` folder is documentation only; the Android app never reads or writes it. Real runtime storage is the SQLite database, `files/images/`, and SharedPreferences inside the app sandbox. `STORAGE/.gitignore` blocks user data from being committed. Notes are not cloud-synced; only profile metadata goes to Firestore.

### Rich text

- `RichText.encode()` converts an `Editable` into `{"version":1,"runs":[...]}`. Text runs store bold, italic, underline, strike, code, color, and link URL. Image runs store the file path.
- Code style is serialized as `"code":true` and restored as `TypefaceSpan("monospace")` plus a soft background.
- `RichText.encode()` uses `nextSpanTransition()` to walk style boundaries instead of checking every character; keep this when editing the serializer. Partial span removal splits a covering span into left/right pieces so unrelated formatting is not lost.
- `RichText.decode()` rebuilds a `SpannableStringBuilder` with `StyleSpan`, `ForegroundColorSpan`, `UnderlineSpan`, `StrikethroughSpan`, `URLSpan`, and `ImageSpan`. It only restores `http`, `https`, `mailto`, and `tel` links and only loads images under `files/images/`, so a crafted backup cannot inject unsafe links or read arbitrary files.
- Formatting actions use the current selection. If there is no selection, `targetRange()` applies the action to the word at the cursor; if there is no word, the UI asks the user to select text. Bold, italic, underline, strike, and code toggles remove only the requested style and preserve other spans in the same range.
- Link insertion replaces the selection with the display text and applies a `URLSpan`, link color, and underline. URL normalization accepts `http`, `https`, `mailto`, and `tel`; other schemes are rejected. Re-linking a selection removes only overlapping link/underline spans. `EditorLinkMovementMethod` opens tapped links without taking over normal cursor/selection touch handling. Text exports include `label (url)` so renamed links keep their destination.
- Image insertion decodes with sampling, scales to at most 1024 px, saves JPEG, and inserts an `ImageSpan`. The selection is captured in `pendingImageSelectionStart`/`pendingImageSelectionEnd` across the system picker, and a non-empty selection is replaced by the image.

### Autosave and lifecycle

- `EditorActivity` watches title and body changes, debounces 650 ms, then saves the full note. Loading a note suppresses these watchers.
- `onPause()` saves only when the note is dirty, so opening and closing an unchanged note does not rewrite it.
- `saveNote()` updates `updatedAt` only when content changed, writes SQLite, and updates the status label and timestamp meta. A failed write keeps the dirty flag set so the next autosave or `onPause()` retries.
- Deleting a note sets `noteDeleted = true`, cancels its reminder, moves it to trash (`deleted_at`), and returns `EXTRA_DELETED_ID` so the home screen can offer undo.
- `saveAndFinish()` is used by the back button and the system back callback.

### Tutorial

- `TutorialActivity` renders twelve numbered cards from `tutorial_step_*` strings. Keep the steps short, action-oriented, and aligned with the real editor controls.
- The tutorial is the first item in the **Lainnya** menu and is also linked from the empty home state so new users can find it without opening the overflow menu.

### Distribution variants

- `release` builds the direct/OTA APK: `BuildConfig.ENABLE_OTA = true`, and `REQUEST_INSTALL_PACKAGES` is present.
- `playRelease` builds the Play AAB: `BuildConfig.ENABLE_OTA = false`, the update menu/check is skipped, and `src/playRelease/AndroidManifest.xml` removes `REQUEST_INSTALL_PACKAGES`.
- Use `assembleRelease` for the GitHub/direct channel and `bundlePlayRelease` for Play Console. Do not upload the direct APK to Play.

### Ads

- AdMob is configured with the app ID in `AndroidManifest.xml` and the banner unit in `activity_main.xml`; the interstitial unit lives in `AdsManager`.
- The banner sits above the selection bar and is hidden in selection mode or when no fill arrives. The interstitial is preloaded, only attempted after leaving the editor, and throttled to once every three minutes.

### Export and UI

- Export uses `ActivityResultContracts.CreateDocument` per MIME type and writes UTF-8/PDF bytes, so the user chooses the destination through Android SAF.
- Formats: TXT, Markdown, HTML, PDF, Word-compatible `.doc`, PNG image, and Android share. The export includes title, timestamps, folder, tags, and the full body; it is not truncated.
- PDF export uses `NotePdfExporter` with a `StaticLayout` over the editor spans, so bold/italic/color/link formatting and embedded images are preserved. Images are scaled to the A4 content width/height before rendering, and long notes continue on additional pages.
- PNG export renders a 1080 px-wide layout with paper background, title, metadata, body spans, and scaled images. Notes taller than 12,000 px are rejected with a suggestion to use PDF.
- The editor has live word/character/reading-time stats, find/replace with highlighted matches, focus mode, and duplicate-note action in the overflow menu.
- Text import reads `.txt`/`.md` through the Storage Access Framework, derives a title from a Markdown heading, file name, or first line, and opens the new note in the editor.
- Local summary is extractive (sentence frequency), not a cloud AI call. It can be copied or inserted.
- OCR uses bundled ML Kit text recognition; voice input uses the device `RecognizerIntent`. Both are optional and degrade with a toast when unavailable.
- Paper backgrounds use a tiled `BitmapDrawable` (28 dp tile) for dots; plain uses `ColorDrawable`. Lines and grid are drawn by `PaperRenderer` from `Layout` baselines (`baseline + 5dp`) so they follow font metrics instead of crossing glyphs. `PaperEditText` and `PaperTextView` use the renderer in the editor and PNG export.
- Dark paper (`night`) changes body, hint, title, and meta colors so text stays readable.
- Edge-to-edge insets are applied on the root view; system bars, display cutout, and IME are padded. MainActivity and EditorActivity both use `applyEdgeToEdge()`.
- Note-editor fonts are bundled under `assets/fonts/`; do not add network font loading for the native editor. MagicNaskah keeps its reference Google Fonts link and uses bundled `tailwind.js` for styling.

### Google login and cloud profile

- `AuthManager` uses Credential Manager + Google ID token, then exchanges it with `FirebaseAuth.signInWithCredential`.
- `google-services.json` must contain both the Android OAuth client (release SHA-1 `2ab439cc0744df9836bb02d7361714d7b92a135f`) and the web client used as `serverClientId`.
- Native and MagicNaskah use the same Firebase project (`magicnotes-32d73`) but different app registrations: the Android app for native and the Web app for the HTML client. Firebase Auth users and UIDs are project-wide, so the same Google account produces the same UID in both. `NaskahLayoutTest` verifies the project IDs and Web app ID match.
- Login is optional. Notes remain local SQLite; Firestore stores the user profile, admin/ALTO configuration, and MagicNaskah cloud projects/API-key data under `artifacts/{appId}`.
- Notes are isolated by `owner_uid`: the Firebase UID when signed in, or `local` when signed out. Lists, search, folders, tags, trash, widget, reminders, profile note counts, and ZIP backups only read the active owner; MagicNaskah cloud projects are scoped separately by Firebase UID. Switching accounts reloads the list and clears account-scoped selections, filters, and reminder notifications.
- `CloudStore.ensureProfile()` writes `users/{uid}` and refuses disabled accounts. There is no Firebase Storage backup; local ZIP export/import remains in **Backup**. ZIP backups include only images referenced by the active owner's notes.
- `MainActivity.onResume()` syncs the profile in the background.
- The home screen exposes a visible **Profil** button in the filter row and a **Profil akun** entry in **Lainnya**. Signed-in users see name/email plus **Keluar** in the profile dialog; signed-out users are sent to the Google sign-in dialog. Both dialogs include **Tentang Aplikasi**, **Kebijakan Privasi**, **Disclaimer**, and **Syarat & Ketentuan** rows from `view_profile_legal.xml`, backed by the `profile_*_body` strings. `updateAccountButton()` keeps the label/state in sync after login, logout, and disabled-account handling.
- Firestore rules allow the owner and admin email `appsidhanie@gmail.com` (verified). Native and MagicNaskah use the same Google UID: native keeps its profile at `users/{uid}`, while MagicNaskah keeps its profile/projects at `artifacts/{appId}/users/{uid}`. Owners may update only profile metadata (`uid`, `email`, `displayName`, `photoUrl`, `photoURL`, `lastSeenAt`, `noteCount`, `createdAt`, `isAnonymous`); `disabled` and other admin fields are admin-only. `artifacts/{appId}/config/defaultApiKeys` is readable by signed-in app users. `config/altoPublic` and legacy `config/alto` are readable by signed-in users; `config/altoSecrets` is admin-only. Deploy with `firebase deploy --only firestore:rules`.
- Admin panel can disable a user or clear the profile. Deleting the Firebase Auth account itself requires Admin SDK/Cloud Functions.
- Widget rows and reminder notifications route through `MainActivity` (`EXTRA_OPEN_NOTE`). App lock is checked on a cold start; the main list stays hidden until biometric authentication succeeds. The current implementation does not re-lock an already-unlocked process when it returns from the background, so do not claim stronger enforcement than that.

### ALTO

- The editor toolbar has **ALTO** and **LIRIK** buttons. `AltoMode` supports `CONTINUE`, `IMPROVE`, `SUMMARIZE`, `TITLE`, `TAGS`, `ASK`, and `LYRICS`.
- LIRIK takes the note text plus BPM and genre, then asks Gemini for a complete song lyric using the embedded master example and strict rhyme/beat rules. The result preview replaces the whole note after the user confirms, even when text was selected.
- MagicNaskah is a WebView screen (`NaskahActivity`) opened from the home header icon or **Lainnya → MagicNaskah**. It loads the bundled `MagicNaskah.html` from `https://appassets.androidplatform.net/assets/MagicNaskah.html`; do not reimplement its UI natively.
- The HTML client covers the production form, 31 visual styles, up to 50 cast photos, episode/scene generation, poster thumbnail, per-scene image/video, project history, ALTO chat, admin panel, and `.TXT` downloads. Keep it visually identical to the reference file.
- `AltoNative` bridges Google sign-in, clipboard, text/data-URL downloads, notification permission/settings, external links, and background-generation notifications. The native Google ID token is cached in memory for up to 50 minutes and passed silently to `window.onAltoGoogleSignIn`; native default Gemini keys are cached in `SharedPreferences` and injected into the HTML. When the native session is absent, `window.onAltoNativeSignedOut` clears the HTML Google session. One Google login is shared by the native app and every MagicNaskah feature; never persist the Google ID token.
- MagicNaskah has no login/logout controls. Authentication is owned by the front app; `NaskahActivity` only mirrors the native Firebase session silently. If signed out, show `Silakan login di halaman utama aplikasi` and do not launch a login flow from the WebView. On sign-out/session reset, keep device-local projects/preferences, drop projects marked `syncedCloud` so another account cannot see them, and never clear all of `localStorage`.
- All destructive MagicNaskah confirmations use the custom `magicConfirmModal` / `window.showMagicConfirm` dialog. Do not add browser `confirm()`, `alert()`, or `prompt()` calls to the bundled HTML.
- Image, video, and thumbnail failures show the generic `Gagal membuat ... Coba lagi.` text and never expose provider error messages or URLs. Log technical details to the console only.
- The HTML client stores cloud projects under `artifacts/{appId}/users/{uid}/projects` and admin data under `artifacts/{appId}/config` and `artifacts/{appId}/adminLogs`. Owners may read their own `private/apiKeys` but only admins may write it; do not broaden that rule. Local project storage keeps every saved project; if `localStorage` quota is exhausted, surface a warning instead of silently dropping older projects.
- `NaskahEngine` and `NaskahStyles` are retained for offline tests and fallback work, but the shipped Naskah screen uses the HTML client.
- ALTO sends title, note body (truncated to 12,000 chars), and selected text (truncated to 4,000 chars) to Gemini. Results are previewed; the user inserts, replaces, copies, or cancels.
- `AltoAssistant` reads public settings from `config/altoPublic` (`enabled`, `model`, `systemPrompt`). Gemini keys are read from admin-only `config/altoSecrets` (`keys` with `id`, `label`, `key`, `active`). `config/alto` is a legacy document kept readable for 1.4.8 clients and synced without keys after migration. After deploying rules, an admin must press **Simpan ALTO** once to move old keys out of `config/alto`; once all clients are 1.4.9+, restrict its read access to admins.
- The default Gemini key is injected at build time from the gitignored `android/local.properties` property `gemini.api.key` into `BuildConfig.DEFAULT_GEMINI_API_KEY`; never commit the key. `AltoAssistant` and `NaskahActivity` use it before any Firestore keys.
- Active keys are tried in order; 400/401/403/429/5xx falls through to the next key. Do not log note content or API keys.
- Admin panels only toggle ALTO; manual key add/edit/delete controls are hidden. The key is extractable from the APK because the app calls Gemini directly; restrict it to the Android package/SHA-1 and consider a Cloud Functions proxy for production.
- ALTO works without Google login using the embedded default key; MagicNaskah cloud projects and admin features still require Google login. ALTO needs network access; local-only features continue to work offline.

### OTA updates

- `MainActivity` checks `https://raw.githubusercontent.com/kdsmedia/MagicNote/main/ALTOMEDIA/latest.json` on resume (throttled to 1 hour) and via **Cek pembaruan**. Release builds only; debug builds skip the automatic check so Robolectric tests do not hit the network.
- `latest.json` must contain `versionCode`, `versionName`, `apkUrl`, `sha256`, `size`, `changelog`, and `mandatory`.
- The app compares `versionCode`, shows **Update Aplikasi**, downloads from `apkUrl` and retries `apkUrlFallback` on failure, verifies exact size, SHA-256, and the APK signing certificate, then opens the Android installer through `FileProvider`.
- Android always asks the user to confirm sideloaded APK installation; silent install is not possible without device-owner/root privileges.
- Manifest needs `INTERNET`, `ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES`, and the `${applicationId}.fileprovider` provider with `res/xml/file_paths.xml`.

### Admin panel and Firebase

- `ALTOMEDIA/admin/index.html` is a dependency-free static panel deployed by GitHub Pages.
- Login uses Firebase Authentication with the Google provider and accepts only `appsidhanie@gmail.com` with a verified email; Firebase browser-session persistence keeps the login tab-scoped.
- `ALTOMEDIA/admin/firebase-config.js` holds the same public Firebase Web app config used by MagicNaskah for project `magicnotes-32d73`. The Firebase Auth authorized domains must include `kdsmedia.github.io`.
- The panel reads `users` from Firestore and `config/altoPublic` / `config/alto` / `config/altoSecrets` to manage ALTO. Manual ALTO key controls are hidden in the native panel; the default key is embedded in the Android build. It no longer needs a GitHub token.
- Firestore rules enforce the admin email for writes and allow owners to read/write their own `users/{uid}` subtree. The same Google UID is used by native and web clients, so profile fields from either client must stay within the owner whitelist; admin-only fields are never writable by owners.
- The Firebase/Google gate is client-side for UI; Firestore/Storage rules are the real authorization boundary.
- Firebase Android config lives at `android/app/google-services.json` and matches package `com.altomedia.magicnotes`; the `com.google.gms.google-services` Gradle plugin is applied. The admin web panel uses the separate `ALTOMEDIA/admin/firebase-config.js`.
- The repository is public. Do not commit service-account JSON, private keys, GitHub tokens, or production Gemini keys.

### Reminders, lock, widget, templates

- Reminders use WorkManager with a unique work name per note; notifications open the editor. Deleting a note cancels its reminder.
- `POST_NOTIFICATIONS` is requested on Android 13+ when a reminder is first set.
- App lock is a SharedPreferences flag; `BiometricPrompt` allows weak biometric or device credential. If the device cannot authenticate, the app shows a message and does not lock the user out.
- The home-screen widget shows the three most recent active notes for the current owner plus a new-note button; it is refreshed after home/editor changes and routes note taps through `MainActivity` so the app-lock prompt runs on a cold start.
- `MainActivity` accepts `ACTION_SEND` text/plain and `EXTRA_NEW_NOTE` quick-capture intents.
- Templates insert a title and starter body into a new note.

### Web companion

- The root web app is separate and still uses `localStorage` key `magicnotes.v1`.
- Keep the web version dependency-free; it has no build step.
- Do not reintroduce Google Fonts links in the web app; `fonts/` contains local woff2 files.
- Web and Android data stores are independent; there is no sync.

## UI conventions

- Copy is in Indonesian, casual but concise.
- Keep the warm paper aesthetic, purple accent, rounded cards, and the ruled-paper editor.
- Preserve responsive behavior: the toolbar scrolls horizontally, note cards stack, and the editor uses the full remaining height.
- Prefer native Android Views and Material components. The only WebView is the MagicNaskah HTML host; do not add WebViews elsewhere.
