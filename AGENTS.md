# AGENTS.md

## Project

MagicNote is an Indonesian note-taking app with a dependency-free static web frontend and a minimal Android WebView wrapper. Notes support rich formatting, paper themes, local fonts, images, links, and automatic localStorage persistence.

## Identity

- App name: `MagicNote`
- Android package / applicationId: `com.altomedia.magicnote`
- Version: `1.0.0` (versionCode `1`)
- Android minSdk `23`, targetSdk `35`, compileSdk `35`
- Release keystore: `android/keystore/ALTOMEDIA.jks`, alias `kdsmedia`, validity 10,000 days
- Certificate DN: `CN=ALTOMEDIA, OU=Developer, O=ALTOMEDIA, L=Karawang, ST=Jawa Barat, C=ID`

## Files

- `index.html` — home list view + editor view, icon sprite, link/confirm dialogs.
- `styles.css` — paper patterns/colors, cards, toolbar, popovers, dialogs, responsive layout.
- `app.js` — all behavior, wrapped in one IIFE.
- `fonts.css`, `fonts/` — bundled Google Fonts (SIL OFL) used by the web app and Android assets.
- `manifest.webmanifest`, `icons/` — PWA identity and install icons.
- `android/` — Android Gradle project. `MainActivity.java` hosts the WebView.
- `README.md` — user-facing feature, identity, and build instructions.

## Run web

```bash
python3 -m http.server 12000
```

Open `http://localhost:12000`. No build step, bundler, or package manager is used.

## Build Android

```bash
cd android
./gradlew assembleRelease bundleRelease
```

Outputs:

- `android/app/build/outputs/apk/release/app-release.apk`
- `android/app/build/outputs/bundle/release/app-release.aab`

The `syncWebAssets` Gradle task copies the web files into `android/app/src/main/assets/www` before every build. Do not edit generated assets there.

## Secrets and ignored files

Never commit:

- `android/keystore/` (contains `ALTOMEDIA.jks`)
- `android/keystore.properties` (contains signing passwords)
- `android/local.properties` (machine-specific SDK path)
- `android/app/src/main/assets/www/` (generated from web sources)
- `android/build/`, `android/app/build/`, `android/.gradle/`
- `dist/`, `*.apk`, `*.aab`, `*.jks`, `*.keystore`

The release signing config reads `android/keystore.properties`. If that file is absent, the release build is unsigned rather than failing with embedded credentials.

## Architecture notes

- Hash routing: `#/` shows the home list, `#/note/<id>` opens the editor. `route()` flushes the current note before switching views.
- All notes live under localStorage key `magicnotes.v1` as `{ version: 1, notes: [...] }`. Keep this key for data compatibility even though the brand is now singular.
- Note model: `id, title, content (HTML), bgColor, bgPattern, font, createdAt, updatedAt`.
- Autosave: input events set `state.dirty`, debounce 500 ms, plus a 4 s interval while dirty, plus flush on back, `visibilitychange`, `pagehide`, and `beforeunload`.
- `saveCurrent()` tracks `state.needsPersist` so failed writes (e.g. quota full) are retried even when title/content are unchanged. Failed writes must not be treated as saved.
- `sanitizeHTML()` runs before content is injected into the editor or saved. Allowlist tags/attrs only. Use `<template>` (inert document) when parsing untrusted HTML, never a live `<div>`, to avoid image `onerror` execution.
- Image uploads are resized to max 1024 px and encoded as JPEG data URLs. Guard async image insertion with `editorToken` so a note switch cannot insert into the wrong note.
- Toolbar buttons call `preventDefault()` on `mousedown` to preserve the editor selection; popover buttons do the same. Keep this behavior when adding controls.
- Editor formatting uses `document.execCommand` with `styleWithCSS` enabled. Sanitizer must keep `<span style>` color/weight/decoration values, `<a>`, `<img>`, lists, and `<font>`.
- Export builds plain text by walking the editor DOM (`htmlToText`), not by stripping tags with regex. In Android, `exportTxt()` delegates to `AndroidBridge.exportText()` so the system file picker writes the `.txt`; in the browser it uses a Blob download.
- Android WebView loads local assets from `https://magicnote.local` through `MainActivity.LocalWebViewClient.shouldInterceptRequest()`. This gives localStorage a stable origin and keeps file access disabled. Unknown paths return 404; path traversal is rejected.
- External `http`, `https`, `mailto`, and `tel` links open in the system browser/app via `openExternal()`. Other schemes are ignored. Long-pressing a link in the editor calls `AndroidBridge.openLink()`.
- `AndroidBridge` exposes only `exportText(filename, text)` and `openLink(url)`. Do not add file-system or arbitrary-intent methods.
- Android back handling: close an open dialog, cancel select mode, clear search, return to home from the editor, then exit. API 33+ uses `OnBackInvokedDispatcher`; older APIs use `onBackPressed()`.
- Android edge-to-edge: API 30+ uses `setDecorFitsSystemWindows(false)` and a root `OnApplyWindowInsetsListener` that pads for system bars, display cutout, and IME.
- The WebView disables file access, mixed content, automatic window creation, and algorithmic darkening. It enables DOM storage and content access (needed for the image file chooser). Fonts are local, so no runtime network is required for the UI.

## UI conventions

- Copy is in Indonesian, casual but concise.
- Keep the warm paper aesthetic and the ruled-paper editor as the default.
- Preserve responsive behavior: toolbar wraps on mobile, editor metadata moves to its own row, home header is static on small screens.
- Keep zero runtime dependencies. All fonts are bundled under `fonts/`; do not reintroduce Google Fonts links or other external runtime resources.
