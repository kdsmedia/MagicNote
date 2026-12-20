# AGENTS.md

## Project

MagicNotes is a dependency-free static web app (Indonesian UI) for writing notes with rich formatting, paper themes, images, links, and automatic localStorage persistence.

## Files

- `index.html` — home list view + editor view, icon sprite, link/confirm dialogs.
- `styles.css` — paper patterns/colors, cards, toolbar, popovers, dialogs, responsive layout.
- `app.js` — all behavior, wrapped in one IIFE.
- `README.md` — user-facing feature and run instructions.

## Run

```bash
python3 -m http.server 12000
```

Open `http://localhost:12000`. No build step, bundler, or package manager is used.

## Architecture notes

- Hash routing: `#/` shows the home list, `#/note/<id>` opens the editor. `route()` flushes the current note before switching views.
- All notes live under localStorage key `magicnotes.v1` as `{ version: 1, notes: [...] }`.
- Note model: `id, title, content (HTML), bgColor, bgPattern, font, createdAt, updatedAt`.
- Autosave: input events set `state.dirty`, debounce 500 ms, plus a 4 s interval while dirty, plus flush on back, `visibilitychange`, `pagehide`, and `beforeunload`.
- `saveCurrent()` tracks `state.needsPersist` so failed writes (e.g. quota full) are retried even when title/content are unchanged. Failed writes must not be treated as saved.
- `sanitizeHTML()` runs before content is injected into the editor or saved. Allowlist tags/attrs only. Use `<template>` (inert document) when parsing untrusted HTML, never a live `<div>`, to avoid image `onerror` execution.
- Image uploads are resized to max 1024 px and encoded as JPEG data URLs. Guard async image insertion with `editorToken` so a note switch cannot insert into the wrong note.
- Toolbar buttons call `preventDefault()` on `mousedown` to preserve the editor selection; popover buttons do the same. Keep this behavior when adding controls.
- Editor formatting uses `document.execCommand` with `styleWithCSS` enabled. Sanitizer must keep `<span style>` color/weight/decoration values, `<a>`, `<img>`, lists, and `<font>`.
- Export builds plain text by walking the editor DOM (`htmlToText`), not by stripping tags with regex.

## UI conventions

- Copy is in Indonesian, casual but concise.
- Keep the warm paper aesthetic and the ruled-paper editor as the default.
- Preserve responsive behavior: toolbar wraps on mobile, editor metadata moves to its own row, home header is static on small screens.
- Keep zero runtime dependencies. Google Fonts is the only external resource; system fallbacks are required.
