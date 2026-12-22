(() => {
  'use strict';

  const STORAGE_KEY = 'magicnotes.v1';
  const SAVE_DELAY = 500;

  const FONTS = [
    { id: 'lora', name: 'Lora', stack: "'Lora', Georgia, 'Times New Roman', serif", size: '18px' },
    { id: 'caveat', name: 'Tulisan tangan', stack: "'Caveat', 'Segoe Script', 'Bradley Hand', cursive", size: '21px' },
    { id: 'poppins', name: 'Poppins', stack: "'Poppins', system-ui, sans-serif", size: '17px' },
    { id: 'nunito', name: 'Nunito', stack: "'Nunito', system-ui, sans-serif", size: '17.5px' },
    { id: 'merriweather', name: 'Merriweather', stack: "'Merriweather', Georgia, serif", size: '17px' },
    { id: 'courier', name: 'Mesin tik', stack: "'Courier Prime', 'Courier New', monospace", size: '16.5px' },
  ];

  const BG_COLORS = [
    { id: 'cream', name: 'Krem', paper: '#fbf5e6', line: 'rgba(88, 114, 160, .22)' },
    { id: 'white', name: 'Putih', paper: '#fffefb', line: 'rgba(100, 120, 160, .18)' },
    { id: 'sage', name: 'Sage', paper: '#eef3e6', line: 'rgba(84, 116, 92, .22)' },
    { id: 'sky', name: 'Langit', paper: '#e9f2fa', line: 'rgba(76, 118, 156, .22)' },
    { id: 'rose', name: 'Mawar', paper: '#fbeef0', line: 'rgba(160, 92, 108, .2)' },
    { id: 'sand', name: 'Pasir', paper: '#f7ecd9', line: 'rgba(150, 115, 66, .22)' },
    { id: 'lilac', name: 'Lilac', paper: '#f0ecfb', line: 'rgba(116, 96, 168, .2)' },
    { id: 'night', name: 'Malam', paper: '#23252d', line: 'rgba(255, 255, 255, .14)' },
  ];

  const PATTERNS = [
    { id: 'lines', name: 'Garis' },
    { id: 'grid', name: 'Kotak' },
    { id: 'dots', name: 'Titik' },
    { id: 'plain', name: 'Polos' },
  ];

  const TEXT_COLORS = [
    { name: 'Tinta', value: '#2f2b26' },
    { name: 'Merah', value: '#c0392b' },
    { name: 'Jingga', value: '#d97706' },
    { name: 'Kuning', value: '#b8860b' },
    { name: 'Hijau', value: '#1e7d4f' },
    { name: 'Teal', value: '#0f766e' },
    { name: 'Biru', value: '#1d4ed8' },
    { name: 'Indigo', value: '#4f46e5' },
    { name: 'Ungu', value: '#7c3aed' },
    { name: 'Merah muda', value: '#be185d' },
    { name: 'Cokelat', value: '#8b5e3c' },
    { name: 'Abu', value: '#6b7280' },
  ];

  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

  const els = {
    home: $('#view-home'),
    editorView: $('#view-editor'),
    notesGrid: $('#notes-grid'),
    emptyState: $('#empty-state'),
    emptyTitle: $('#empty-title'),
    emptyText: $('#empty-text'),
    btnEmptyNew: $('#btn-empty-new'),
    noteCount: $('#note-count'),
    searchInput: $('#search-input'),
    btnNew: $('#btn-new'),
    btnSelect: $('#btn-select'),
    btnSelectAll: $('#btn-select-all'),
    btnEditSelected: $('#btn-edit-selected'),
    btnDeleteSelected: $('#btn-delete-selected'),
    btnCancelSelect: $('#btn-cancel-select'),
    selectCount: $('#select-count'),
    editor: $('#editor'),
    sheet: $('#sheet'),
    titleInput: $('#note-title'),
    noteCreated: $('#note-created'),
    noteUpdated: $('#note-updated'),
    saveStatus: $('#save-status'),
    fontLabel: $('#font-label'),
    colorDot: $('#color-dot'),
    toolbar: $('#toolbar'),
    btnFont: $('#btn-font'),
    btnColor: $('#btn-color'),
    btnLink: $('#btn-link'),
    btnImage: $('#btn-image'),
    btnBg: $('#btn-bg'),
    btnDate: $('#btn-date'),
    btnBack: $('#btn-back'),
    btnExport: $('#btn-export'),
    btnDeleteNote: $('#btn-delete-note'),
    linkDialog: $('#link-dialog'),
    linkForm: $('#link-form'),
    linkText: $('#link-text'),
    linkUrl: $('#link-url'),
    linkError: $('#link-error'),
    confirmDialog: $('#confirm-dialog'),
    confirmTitle: $('#confirm-title'),
    confirmMessage: $('#confirm-message'),
    confirmOk: $('#confirm-ok'),
    confirmCancel: $('#confirm-cancel'),
    imageInput: $('#image-input'),
    toastStack: $('#toast-stack'),
    popoverLayer: $('#popover-layer'),
  };

  const state = {
    notes: [],
    currentId: null,
    selectMode: false,
    selected: new Set(),
    query: '',
    dirty: false,
    needsPersist: false,
  };

  let saveTimer = null;
  let savedRange = null;
  let activePopover = null;
  let popoverTrigger = null;
  let animateCards = true;
  let storageWarned = false;
  let storageAvailable = true;
  let editorToken = 0;

  const dateFmt = new Intl.DateTimeFormat('id-ID', { day: 'numeric', month: 'short', year: 'numeric' });
  const longDateFmt = new Intl.DateTimeFormat('id-ID', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  const timeFmt = new Intl.DateTimeFormat('id-ID', { hour: '2-digit', minute: '2-digit' });

  /* ==========================================================
     Helpers
     ========================================================== */

  const uid = () =>
    (typeof crypto !== 'undefined' && crypto.randomUUID)
      ? crypto.randomUUID()
      : `n-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 9)}`;

  const escapeHtml = (value) =>
    String(value).replace(/[&<>"']/g, (ch) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
    }[ch]));

  function formatRelative(timestamp) {
    const date = new Date(timestamp);
    const now = new Date();
    const yesterday = new Date(now);
    yesterday.setDate(now.getDate() - 1);
    if (date.toDateString() === now.toDateString()) return `Hari ini, ${timeFmt.format(date)}`;
    if (date.toDateString() === yesterday.toDateString()) return `Kemarin, ${timeFmt.format(date)}`;
    return dateFmt.format(date);
  }

  const formatFull = (timestamp) => `${longDateFmt.format(new Date(timestamp))}, ${timeFmt.format(new Date(timestamp))}`;

  function slugify(value) {
    return String(value)
      .normalize('NFKD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '')
      .slice(0, 60);
  }

  function dateStamp(timestamp) {
    const d = new Date(timestamp);
    const pad = (n) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
  }

  function plainText(html) {
    const template = document.createElement('template');
    template.innerHTML = html || '';
    const holder = template.content;
    $$('img', holder).forEach((img) => img.replaceWith(' [Gambar] '));
    $$('br', holder).forEach((br) => br.replaceWith(' '));
    $$('div, p, li, h1, h2, h3, blockquote', holder)
      .forEach((block) => block.append(document.createTextNode(' ')));
    return (holder.textContent || '').replace(/\u00a0/g, ' ').replace(/\s+/g, ' ').trim();
  }

  function countWords(html) {
    const text = plainText(html);
    return text ? text.split(/\s+/).filter(Boolean).length : 0;
  }

  /* ==========================================================
     Storage
     ========================================================== */

  function normalizeNote(partial = {}) {
    const now = Date.now();
    const font = FONTS.some((f) => f.id === partial.font) ? partial.font : 'lora';
    const bgColor = BG_COLORS.some((c) => c.id === partial.bgColor) ? partial.bgColor : 'cream';
    const bgPattern = PATTERNS.some((p) => p.id === partial.bgPattern) ? partial.bgPattern : 'lines';
    return {
      id: typeof partial.id === 'string' && partial.id ? partial.id : uid(),
      title: typeof partial.title === 'string' ? partial.title : '',
      content: typeof partial.content === 'string' ? partial.content : '',
      bgColor,
      bgPattern,
      font,
      createdAt: Number(partial.createdAt) || now,
      updatedAt: Number(partial.updatedAt) || now,
    };
  }

  function loadNotes() {
    let raw = '';
    try {
      raw = localStorage.getItem(STORAGE_KEY) || '';
      if (!raw) return [];
      const parsed = JSON.parse(raw);
      const list = Array.isArray(parsed) ? parsed : parsed && parsed.notes;
      if (!Array.isArray(list)) return [];
      return list.map(normalizeNote);
    } catch (error) {
      console.warn('MagicNote: gagal membaca penyimpanan', error);
      try {
        if (raw) localStorage.setItem(`${STORAGE_KEY}.corrupt.${Date.now()}`, raw);
      } catch (backupError) {
        console.warn('MagicNote: gagal menyimpan cadangan data rusak', backupError);
      }
      return [];
    }
  }

  function testStorage() {
    try {
      const key = '__magicnotes_test__';
      localStorage.setItem(key, '1');
      localStorage.removeItem(key);
      storageAvailable = true;
    } catch (error) {
      const quota = error && (
        error.name === 'QuotaExceededError' ||
        error.name === 'NS_ERROR_DOM_QUOTA_REACHED' ||
        error.code === 22
      );
      storageAvailable = Boolean(quota);
    }
    return storageAvailable;
  }

  function persist() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ version: 1, notes: state.notes }));
      return true;
    } catch (error) {
      console.error('MagicNote: gagal menyimpan', error);
      if (!storageWarned) {
        storageWarned = true;
        const quota = error && (
          error.name === 'QuotaExceededError' ||
          error.name === 'NS_ERROR_DOM_QUOTA_REACHED' ||
          error.code === 22
        );
        toast(
          quota
            ? 'Penyimpanan penuh. Hapus gambar atau catatan lama agar catatan bisa disimpan.'
            : 'Gagal menyimpan di perangkat ini. Perubahan bisa hilang saat halaman ditutup.',
          'error',
          6000
        );
        setTimeout(() => { storageWarned = false; }, 5000);
      }
      return false;
    }
  }

  /* ==========================================================
     HTML sanitizing (keamanan konten localStorage)
     ========================================================== */

  const ALLOWED_TAGS = new Set([
    'DIV', 'P', 'BR', 'B', 'STRONG', 'I', 'EM', 'U', 'S', 'STRIKE',
    'UL', 'OL', 'LI', 'H1', 'H2', 'H3', 'BLOCKQUOTE', 'A', 'IMG', 'FONT', 'SPAN', 'HR',
  ]);

  const ALLOWED_ATTRS = {
    A: ['href', 'target', 'rel'],
    IMG: ['src', 'alt'],
    FONT: ['color', 'face'],
    SPAN: ['style'],
  };

  const DROP_WITH_CONTENT = new Set(['SCRIPT', 'STYLE', 'IFRAME', 'OBJECT', 'EMBED', 'LINK', 'META']);

  function sanitizeHTML(html) {
    if (!html) return '';
    const template = document.createElement('template');
    template.innerHTML = html;

    const clean = (parent) => {
      Array.from(parent.children).forEach((node) => {
        const tag = node.tagName;

        if (!ALLOWED_TAGS.has(tag)) {
          if (DROP_WITH_CONTENT.has(tag)) {
            node.remove();
            return;
          }
          const fragment = document.createDocumentFragment();
          while (node.firstChild) fragment.append(node.firstChild);
          clean(fragment);
          node.replaceWith(fragment);
          return;
        }

        const allowed = ALLOWED_ATTRS[tag] || [];
        Array.from(node.attributes).forEach((attr) => {
          if (!allowed.includes(attr.name.toLowerCase())) node.removeAttribute(attr.name);
        });

        if (tag === 'A') {
          const href = (node.getAttribute('href') || '').trim();
          if (!/^(https?:|mailto:|tel:|#|\/)/i.test(href)) node.removeAttribute('href');
          node.setAttribute('target', '_blank');
          node.setAttribute('rel', 'noopener noreferrer');
        }

        if (tag === 'IMG') {
          const src = (node.getAttribute('src') || '').trim();
          if (!/^(https?:|data:image\/)/i.test(src)) node.removeAttribute('src');
          if (!node.getAttribute('src')) {
            node.remove();
            return;
          }
          node.setAttribute('alt', node.getAttribute('alt') || 'Gambar');
        }

        if (tag === 'SPAN' && node.hasAttribute('style')) {
          const style = node.style;
          const safe = [];
          ['color', 'background-color', 'font-weight', 'font-style', 'text-decoration', 'text-decoration-line', 'text-decoration-style', 'text-decoration-color', 'font-size', 'font-family']
            .forEach((prop) => {
              const value = style.getPropertyValue(prop);
              if (value) safe.push(`${prop}: ${value}`);
            });
          if (safe.length) node.setAttribute('style', safe.join('; '));
          else node.removeAttribute('style');
        }

        if (tag === 'FONT') {
          const color = node.getAttribute('color');
          if (color && !/^#[0-9a-f]{3,8}$/i.test(color) && !/^rgb/i.test(color)) node.removeAttribute('color');
        }

        clean(node);
      });
    };

    clean(template.content);
    return template.innerHTML;
  }

  /* ==========================================================
     Toast
     ========================================================== */

  function toast(message, type = 'info', duration = 2800) {
    const el = document.createElement('div');
    el.className = `toast ${type}`;
    const icon = type === 'success' ? 'i-check' : type === 'error' ? 'i-close' : 'i-sparkles';
    el.innerHTML = `<svg class="icon" aria-hidden="true"><use href="#${icon}"></use></svg><span></span>`;
    el.querySelector('span').textContent = message;
    els.toastStack.append(el);
    while (els.toastStack.children.length > 3) els.toastStack.firstElementChild.remove();
    setTimeout(() => {
      el.classList.add('is-leaving');
      setTimeout(() => el.remove(), 220);
    }, duration);
  }

  /* ==========================================================
     Views & routing
     ========================================================== */

  function showView(name) {
    const isHome = name === 'home';
    els.home.hidden = !isHome;
    els.editorView.hidden = isHome;
    document.body.classList.toggle('editor-open', !isHome);
  }

  function resetSelectMode() {
    state.selectMode = false;
    state.selected.clear();
    document.body.classList.remove('select-mode');
    els.btnSelect.setAttribute('aria-pressed', 'false');
    const label = els.btnSelect.querySelector('span');
    if (label) label.textContent = 'Pilih';
  }

  function setSelectMode(on) {
    if (!on) {
      resetSelectMode();
      renderHome();
      return;
    }
    state.selectMode = true;
    document.body.classList.add('select-mode');
    els.btnSelect.setAttribute('aria-pressed', 'true');
    const label = els.btnSelect.querySelector('span');
    if (label) label.textContent = 'Batal';
    renderHome();
  }

  function route() {
    if (els.linkDialog.open) els.linkDialog.close();
    if (els.confirmDialog.open) els.confirmDialog.close();

    const hash = location.hash || '#/';
    const match = hash.match(/^#\/note\/(.+)$/);

    if (match) {
      const id = decodeURIComponent(match[1]);
      const note = state.notes.find((n) => n.id === id);
      if (!note) {
        leaveEditor();
        history.replaceState(null, '', '#/');
        resetSelectMode();
        showView('home');
        renderHome();
        return;
      }
      if (state.currentId && state.currentId !== id) saveCurrent(true);
      openNote(note);
      return;
    }

    leaveEditor();
    resetSelectMode();
    closePopover();
    showView('home');
    renderHome();
    document.title = 'MagicNote — Catatan ajaibmu';
  }

  function leaveEditor() {
    if (state.currentId) saveCurrent(true);
    editorToken += 1;
    closePopover();
    state.currentId = null;
    state.dirty = false;
    state.needsPersist = false;
  }

  /* ==========================================================
     Home rendering
     ========================================================== */

  function filteredNotes() {
    const query = state.query.trim().toLowerCase();
    const notes = [...state.notes].sort((a, b) => b.updatedAt - a.updatedAt);
    if (!query) return notes;
    return notes.filter((note) =>
      note.title.toLowerCase().includes(query) ||
      plainText(note.content).toLowerCase().includes(query)
    );
  }

  function createCard(note, index) {
    const font = FONTS.find((f) => f.id === note.font) || FONTS[0];
    const card = document.createElement('article');
    card.className = `note-card bg-${note.bgColor}`;
    card.dataset.id = note.id;
    card.tabIndex = 0;
    card.setAttribute('role', 'button');
    card.setAttribute('aria-pressed', String(state.selected.has(note.id)));
    card.setAttribute('aria-label', `${note.title.trim() || 'Catatan tanpa judul'}, ${formatRelative(note.updatedAt)}`);
    card.style.fontFamily = font.stack;
    card.style.animationDelay = `${Math.min(index, 8) * 35}ms`;
    if (!animateCards) card.style.animation = 'none';

    const check = document.createElement('span');
    check.className = 'note-check';
    check.setAttribute('aria-hidden', 'true');
    check.innerHTML = '<svg class="icon"><use href="#i-check"></use></svg>';

    const title = document.createElement('h2');
    title.className = 'note-card-title';
    title.textContent = note.title.trim() || 'Catatan tanpa judul';
    if (!note.title.trim()) title.classList.add('is-untitled');

    const excerpt = document.createElement('p');
    excerpt.className = 'note-card-excerpt';
    const text = plainText(note.content);
    excerpt.textContent = text.length > 180 ? `${text.slice(0, 180).trimEnd()}…` : text;

    const foot = document.createElement('div');
    foot.className = 'note-card-foot';

    const date = document.createElement('span');
    date.className = 'note-card-date';
    date.innerHTML = '<svg class="icon" aria-hidden="true"><use href="#i-calendar"></use></svg>';
    date.append(document.createTextNode(formatRelative(note.updatedAt)));

    foot.append(date);

    const words = countWords(note.content);
    if (words > 0) {
      const flag = document.createElement('span');
      flag.className = 'note-card-flag';
      flag.textContent = `${words} kata`;
      foot.append(flag);
    }

    if (state.selected.has(note.id)) card.classList.add('selected');
    card.append(check, title, excerpt, foot);
    return card;
  }

  function renderHome() {
    const notes = filteredNotes();
    els.notesGrid.textContent = '';

    notes.forEach((note, index) => els.notesGrid.append(createCard(note, index)));

    const query = state.query.trim();
    if (query) {
      els.noteCount.textContent = `${notes.length} hasil untuk “${query}”`;
    } else {
      els.noteCount.textContent = state.notes.length === 0
        ? 'Belum ada catatan'
        : `${state.notes.length} catatan tersimpan`;
    }

    const isEmpty = notes.length === 0;
    els.notesGrid.hidden = isEmpty;
    els.emptyState.hidden = !isEmpty;

    if (isEmpty) {
      const searching = state.query.trim().length > 0;
      els.emptyTitle.textContent = searching ? 'Tidak ada yang cocok' : 'Mulai catatan pertamamu';
      els.emptyText.textContent = searching
        ? 'Coba kata kunci lain, atau buat catatan baru untuk ide barumu.'
        : 'Tulis ide, tempel gambar, warnai teks, dan biarkan MagicNote menyimpannya untukmu.';
      els.btnEmptyNew.hidden = searching;
    }

    animateCards = false;
    updateSelectionUI();
  }

  function updateSelectionUI() {
    const count = state.selected.size;
    els.selectCount.textContent = `${count} dipilih`;
    els.btnEditSelected.disabled = count !== 1;
    els.btnDeleteSelected.disabled = count === 0;

    const visible = filteredNotes();
    const allSelected = visible.length > 0 && visible.every((n) => state.selected.has(n.id));
    els.btnSelectAll.textContent = allSelected ? 'Kosongkan' : 'Pilih semua';

    $$('.note-card', els.notesGrid).forEach((card) => {
      const selected = state.selected.has(card.dataset.id);
      card.classList.toggle('selected', selected);
      card.setAttribute('aria-pressed', String(selected));
    });
  }

  function toggleSelect(id) {
    if (state.selected.has(id)) state.selected.delete(id);
    else state.selected.add(id);
    updateSelectionUI();
  }

  function createNote() {
    state.query = '';
    els.searchInput.value = '';
    const now = Date.now();
    const note = normalizeNote({ createdAt: now, updatedAt: now });
    state.notes.unshift(note);
    if (!persist()) {
      state.notes = state.notes.filter((n) => n.id !== note.id);
      toast('Gagal membuat catatan baru.', 'error');
      return;
    }
    animateCards = true;
    location.hash = `#/note/${encodeURIComponent(note.id)}`;
  }

  /* ==========================================================
     Editor
     ========================================================== */

  const currentNote = () => state.notes.find((n) => n.id === state.currentId) || null;

  function openNote(note) {
    resetSelectMode();
    editorToken += 1;
    state.currentId = note.id;
    state.dirty = false;
    state.needsPersist = false;
    savedRange = null;
    clearTimeout(saveTimer);

    els.titleInput.value = note.title;
    els.editor.innerHTML = sanitizeHTML(note.content);
    updateEmptyState();
    applyPaper(note);
    updateEditorMeta(note);
    setSaveStatus('saved', 'Tersimpan otomatis');

    showView('editor');
    document.title = `${note.title.trim() || 'Catatan tanpa judul'} — MagicNote`;
    updateFormatState();
    window.scrollTo(0, 0);
  }

  function applyPaper(note) {
    const font = FONTS.find((f) => f.id === note.font) || FONTS[0];
    els.sheet.className = `sheet bg-${note.bgColor} pattern-${note.bgPattern}`;
    els.sheet.style.setProperty('--note-font', font.stack);
    els.sheet.style.setProperty('--note-size', font.size);
    els.fontLabel.textContent = font.name;
  }

  function updateEditorMeta(note) {
    els.noteCreated.textContent = `Dibuat ${dateFmt.format(new Date(note.createdAt))}`;
    els.noteUpdated.textContent = `Diperbarui ${formatRelative(note.updatedAt)}`;
  }

  function setSaveStatus(status, text) {
    els.saveStatus.dataset.state = status;
    els.saveStatus.textContent = text || (status === 'saving' ? 'Menyimpan…' : status === 'error' ? 'Gagal menyimpan' : 'Tersimpan otomatis');
  }

  function markDirty() {
    state.dirty = true;
    setSaveStatus('saving', 'Menyimpan…');
    clearTimeout(saveTimer);
    saveTimer = setTimeout(() => saveCurrent(), SAVE_DELAY);
  }

  function saveCurrent(force = false) {
    clearTimeout(saveTimer);
    const note = currentNote();
    if (!note) return true;
    if (!state.dirty && !force && !state.needsPersist) return true;

    const title = els.titleInput.value;
    const content = sanitizeHTML(els.editor.innerHTML);
    if (title === note.title && content === note.content) {
      if (state.needsPersist) {
        if (!persist()) {
          setSaveStatus('error', 'Gagal menyimpan');
          return false;
        }
        state.needsPersist = false;
        updateEditorMeta(note);
      }
      state.dirty = false;
      setSaveStatus('saved', `Tersimpan ${timeFmt.format(new Date(note.updatedAt))}`);
      return true;
    }

    const previous = { title: note.title, content: note.content, updatedAt: note.updatedAt };
    note.title = title;
    note.content = content;
    note.updatedAt = Date.now();

    if (!persist()) {
      Object.assign(note, previous);
      state.dirty = true;
      state.needsPersist = true;
      setSaveStatus('error', 'Gagal menyimpan');
      return false;
    }

    state.dirty = false;
    state.needsPersist = false;
    setSaveStatus('saved', `Tersimpan ${timeFmt.format(new Date(note.updatedAt))}`);
    updateEditorMeta(note);
    document.title = `${title.trim() || 'Catatan tanpa judul'} — MagicNote`;
    return true;
  }

  function updateNoteMeta(patch) {
    const note = currentNote();
    if (!note) return;
    note.title = els.titleInput.value;
    note.content = sanitizeHTML(els.editor.innerHTML);
    Object.assign(note, patch);
    note.updatedAt = Date.now();
    state.dirty = false;
    clearTimeout(saveTimer);

    if (persist()) {
      state.needsPersist = false;
      setSaveStatus('saved', `Tersimpan ${timeFmt.format(new Date(note.updatedAt))}`);
      updateEditorMeta(note);
    } else {
      state.dirty = true;
      state.needsPersist = true;
      setSaveStatus('error', 'Gagal menyimpan');
    }
  }

  function updateEmptyState() {
    const empty = !els.editor.textContent.trim() && !els.editor.querySelector('img');
    els.editor.dataset.empty = String(empty);
  }

  function ensureEditorFocus() {
    if (document.activeElement === els.editor) return;
    const selection = window.getSelection();
    const range = selection.rangeCount ? selection.getRangeAt(0).cloneRange() : null;
    els.editor.focus();
    if (range && els.editor.contains(range.startContainer)) {
      selection.removeAllRanges();
      selection.addRange(range);
    }
  }

  function placeCaretAtEnd() {
    const range = document.createRange();
    range.selectNodeContents(els.editor);
    range.collapse(false);
    const selection = window.getSelection();
    selection.removeAllRanges();
    selection.addRange(range);
  }

  function captureSelection() {
    const selection = window.getSelection();
    if (selection.rangeCount && els.editor.contains(selection.anchorNode)) {
      savedRange = selection.getRangeAt(0).cloneRange();
      return selection.toString();
    }
    savedRange = null;
    return '';
  }

  function restoreSavedRange() {
    els.editor.focus();
    if (savedRange && !els.editor.contains(savedRange.startContainer)) savedRange = null;
    if (!savedRange) {
      placeCaretAtEnd();
      return;
    }
    const selection = window.getSelection();
    selection.removeAllRanges();
    selection.addRange(savedRange);
  }

  /* ==========================================================
     Formatting
     ========================================================== */

  function updateFormatState() {
    const selection = window.getSelection();
    const inEditor = document.activeElement === els.editor ||
      (selection.anchorNode && els.editor.contains(selection.anchorNode));
    if (!inEditor) {
      $$('.tool[data-cmd]').forEach((button) => {
        button.classList.remove('active');
        button.setAttribute('aria-pressed', 'false');
      });
      return;
    }

    $$('.tool[data-cmd]').forEach((button) => {
      let active = false;
      try {
        active = document.queryCommandState(button.dataset.cmd);
      } catch (error) {
        active = false;
      }
      button.classList.toggle('active', active);
      button.setAttribute('aria-pressed', String(active));
    });

    try {
      const color = document.queryCommandValue('foreColor');
      if (color) els.colorDot.style.background = color;
    } catch (error) {
      /* biarkan warna terakhir */
    }
  }

  function applyTextColor(color) {
    if (document.activeElement !== els.editor && savedRange) {
      const selection = window.getSelection();
      selection.removeAllRanges();
      selection.addRange(savedRange);
    }
    ensureEditorFocus();
    document.execCommand('styleWithCSS', false, true);
    document.execCommand('foreColor', false, color);
    els.colorDot.style.background = color;
    markDirty();
  }

  function insertLink(text, url, range = savedRange) {
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.target = '_blank';
    anchor.rel = 'noopener noreferrer';

    if (range && !range.collapsed) {
      const selectedText = range.toString().trim();
      if (!text || text === selectedText) {
        anchor.append(range.extractContents());
      } else {
        range.deleteContents();
        anchor.textContent = text;
      }
    } else {
      anchor.textContent = text || url;
    }

    if (range) {
      range.insertNode(anchor);
    } else {
      els.editor.append(anchor);
    }

    const caret = document.createRange();
    caret.setStartAfter(anchor);
    caret.collapse(true);
    const selection = window.getSelection();
    selection.removeAllRanges();
    selection.addRange(caret);

    savedRange = null;
    els.editor.focus();
    markDirty();
    updateEmptyState();
  }

  function insertPlainText(text) {
    ensureEditorFocus();
    const html = escapeHtml(text).replace(/\r\n?/g, '\n').replace(/\n/g, '<br>');
    document.execCommand('insertHTML', false, html);
    markDirty();
    updateEmptyState();
  }

  /* ==========================================================
     Images
     ========================================================== */

  function compressImage(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onerror = () => reject(new Error('Gagal membaca gambar.'));
      reader.onload = () => {
        const image = new Image();
        image.onerror = () => reject(new Error('Gagal memuat gambar.'));
        image.onload = () => {
          const maxSide = 1024;
          const scale = Math.min(1, maxSide / Math.max(image.width, image.height));
          const width = Math.max(1, Math.round(image.width * scale));
          const height = Math.max(1, Math.round(image.height * scale));
          const canvas = document.createElement('canvas');
          canvas.width = width;
          canvas.height = height;
          const context = canvas.getContext('2d');
          context.fillStyle = '#ffffff';
          context.fillRect(0, 0, width, height);
          context.drawImage(image, 0, 0, width, height);
          resolve(canvas.toDataURL('image/jpeg', 0.8));
        };
        image.src = reader.result;
      };
      reader.readAsDataURL(file);
    });
  }

  async function insertImageFile(file) {
    if (!file || !file.type.startsWith('image/')) return;
    if (file.size > 15 * 1024 * 1024) {
      toast('Gambar terlalu besar. Maksimal 15 MB.', 'error');
      return;
    }
    const token = editorToken;
    const noteId = state.currentId;
    if (!noteId) return;

    try {
      const dataUrl = await compressImage(file);
      if (token !== editorToken || state.currentId !== noteId) {
        toast('Gambar tidak ditambahkan karena catatan sudah berpindah.', 'error');
        return;
      }
      restoreSavedRange();
      document.execCommand('insertHTML', false,
        `<img src="${dataUrl}" alt="${escapeHtml(file.name || 'Gambar')}"><div><br></div>`);
      savedRange = null;
      markDirty();
      updateEmptyState();
      toast('Gambar ditambahkan.', 'success', 1800);
    } catch (error) {
      console.error(error);
      toast('Gagal menambahkan gambar.', 'error');
    }
  }

  /* ==========================================================
     Popovers
     ========================================================== */

  function closePopover() {
    if (!activePopover) return;
    activePopover.remove();
    activePopover = null;
    if (popoverTrigger) {
      popoverTrigger.setAttribute('aria-expanded', 'false');
      popoverTrigger = null;
    }
  }

  function positionPopover(popover, trigger, align = 'start') {
    const rect = trigger.getBoundingClientRect();
    const width = popover.offsetWidth;
    const height = popover.offsetHeight;
    let left = align === 'end' ? rect.right - width : rect.left;
    left = Math.max(10, Math.min(left, window.innerWidth - width - 10));
    let top = rect.bottom + 8;
    if (top + height > window.innerHeight - 10) top = Math.max(10, rect.top - height - 8);
    popover.style.left = `${left}px`;
    popover.style.top = `${top}px`;
  }

  function openPopover(trigger, content, options = {}) {
    if (activePopover && popoverTrigger === trigger) {
      closePopover();
      return;
    }
    closePopover();

    const popover = document.createElement('div');
    popover.className = 'popover';
    popover.setAttribute('role', 'menu');
    if (options.width) popover.style.width = `${options.width}px`;
    popover.append(content);
    popover.addEventListener('mousedown', (event) => {
      if (event.target.closest('button')) event.preventDefault();
    });

    els.popoverLayer.append(popover);
    activePopover = popover;
    popoverTrigger = trigger;
    trigger.setAttribute('aria-expanded', 'true');
    positionPopover(popover, trigger, options.align);
  }

  function buildFontPopover() {
    const note = currentNote();
    if (!note) return null;

    const wrapper = document.createElement('div');
    const title = document.createElement('div');
    title.className = 'popover-title';
    title.textContent = 'Font catatan';
    const list = document.createElement('div');
    list.className = 'font-list';

    FONTS.forEach((font) => {
      const button = document.createElement('button');
      button.type = 'button';
      button.className = `font-option${note.font === font.id ? ' is-active' : ''}`;
      button.style.fontFamily = font.stack;
      button.innerHTML = `<span>${escapeHtml(font.name)}</span><svg class="icon" aria-hidden="true"><use href="#i-check"></use></svg>`;
      button.addEventListener('click', () => {
        updateNoteMeta({ font: font.id });
        applyPaper(currentNote());
        closePopover();
      });
      list.append(button);
    });

    wrapper.append(title, list);
    return wrapper;
  }

  function buildColorPopover() {
    const wrapper = document.createElement('div');
    const title = document.createElement('div');
    title.className = 'popover-title';
    title.textContent = 'Warna teks';
    const grid = document.createElement('div');
    grid.className = 'swatch-grid';

    TEXT_COLORS.forEach((color) => {
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'swatch';
      button.style.background = color.value;
      button.title = color.name;
      button.setAttribute('aria-label', `Warnai teks ${color.name}`);
      button.addEventListener('click', () => {
        applyTextColor(color.value);
        closePopover();
      });
      grid.append(button);
    });

    wrapper.append(title, grid);
    return wrapper;
  }

  function buildBackgroundPopover() {
    const note = currentNote();
    if (!note) return null;

    const wrapper = document.createElement('div');
    const colorTitle = document.createElement('div');
    colorTitle.className = 'popover-title';
    colorTitle.textContent = 'Warna kertas';

    const colorGrid = document.createElement('div');
    colorGrid.className = 'bg-swatches';

    BG_COLORS.forEach((color) => {
      const button = document.createElement('button');
      button.type = 'button';
      button.className = `bg-swatch${note.bgColor === color.id ? ' is-active' : ''}`;
      button.innerHTML = `<span class="bg-swatch-color" style="background:${color.paper}"></span><span>${escapeHtml(color.name)}</span>`;
      button.addEventListener('click', () => {
        updateNoteMeta({ bgColor: color.id });
        applyPaper(currentNote());
        closePopover();
      });
      colorGrid.append(button);
    });

    const patternTitle = document.createElement('div');
    patternTitle.className = 'popover-title';
    patternTitle.textContent = 'Motif';

    const patternGrid = document.createElement('div');
    patternGrid.className = 'pattern-grid';
    const activeColor = BG_COLORS.find((c) => c.id === note.bgColor) || BG_COLORS[0];

    PATTERNS.forEach((pattern) => {
      const button = document.createElement('button');
      button.type = 'button';
      button.className = `pattern-option${note.bgPattern === pattern.id ? ' is-active' : ''}`;
      button.innerHTML = `<span class="pattern-mini" data-pattern="${pattern.id}"></span><span>${escapeHtml(pattern.name)}</span>`;
      const mini = button.querySelector('.pattern-mini');
      mini.style.setProperty('--mini-paper', activeColor.paper);
      mini.style.setProperty('--mini-line', activeColor.line);
      button.addEventListener('click', () => {
        updateNoteMeta({ bgPattern: pattern.id });
        applyPaper(currentNote());
        closePopover();
      });
      patternGrid.append(button);
    });

    wrapper.append(colorTitle, colorGrid, patternTitle, patternGrid);
    return wrapper;
  }

  /* ==========================================================
     Link dialog
     ========================================================== */

  function openLinkDialog() {
    const selected = captureSelection();
    els.linkText.value = selected;
    els.linkUrl.value = '';
    els.linkError.hidden = true;
    els.linkDialog.showModal();
    requestAnimationFrame(() => {
      (selected ? els.linkUrl : els.linkText).focus();
    });
  }

  function normalizeUrl(value) {
    let url = value.trim();
    if (!url) return null;
    if (!/^[a-z][a-z0-9+.-]*:/i.test(url)) url = `https://${url}`;
    try {
      const parsed = new URL(url);
      if (!['http:', 'https:', 'mailto:', 'tel:'].includes(parsed.protocol)) return null;
      return parsed.href;
    } catch (error) {
      return null;
    }
  }

  /* ==========================================================
     Export .txt
     ========================================================== */

  function htmlToText(root) {
    let output = '';

    const walk = (node) => {
      if (node.nodeType === Node.TEXT_NODE) {
        output += node.nodeValue.replace(/\u00a0/g, ' ');
        return;
      }
      if (node.nodeType !== Node.ELEMENT_NODE) return;

      const tag = node.tagName;
      if (tag === 'BR') {
        output += '\n';
        return;
      }
      if (tag === 'IMG') {
        if (output && !output.endsWith('\n')) output += '\n';
        output += '[Gambar]\n';
        return;
      }
      if (tag === 'A') {
        const text = node.textContent.replace(/\s+/g, ' ').trim();
        const href = node.getAttribute('href') || '';
        output += text || href;
        if (href && href !== text && !text.includes(href)) output += ` (${href})`;
        return;
      }

      const isBlock = ['DIV', 'P', 'H1', 'H2', 'H3', 'BLOCKQUOTE', 'LI', 'UL', 'OL'].includes(tag);
      if (isBlock && output && !output.endsWith('\n')) output += '\n';
      if (tag === 'LI') output += '• ';
      if (tag === 'HR') {
        output += '\n---\n';
        return;
      }

      Array.from(node.childNodes).forEach(walk);

      if (isBlock && !output.endsWith('\n')) output += '\n';
    };

    Array.from(root.childNodes).forEach(walk);
    return output.replace(/[ \t]+\n/g, '\n').replace(/\n{3,}/g, '\n\n').trim();
  }

  function exportTxt() {
    const note = currentNote();
    if (!note) return;
    saveCurrent(true);

    const title = note.title.trim() || 'Catatan tanpa judul';
    const body = htmlToText(els.editor);
    const header = [
      title,
      '='.repeat(Math.min(60, Math.max(12, title.length))),
      `Dibuat: ${formatFull(note.createdAt)}`,
      `Diperbarui: ${formatFull(note.updatedAt)}`,
      '',
    ].join('\n');
    const text = `${header}\n${body || '(Catatan kosong)'}\n`;

    const filename = `${slugify(title) || 'catatan'}-${dateStamp(note.updatedAt)}.txt`;
    if (window.AndroidBridge && typeof window.AndroidBridge.exportText === 'function') {
      try {
        window.AndroidBridge.exportText(filename, text);
        return;
      } catch (error) {
        console.warn('MagicNote: gagal memanggil ekspor Android', error);
      }
    }

    const blob = new Blob([text], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1500);
    toast('File .txt berhasil diunduh.', 'success');
  }

  /* ==========================================================
     Confirm dialog
     ========================================================== */

  function askConfirm({ title, message, confirmText = 'Hapus' }) {
    return new Promise((resolve) => {
      els.confirmTitle.textContent = title;
      els.confirmMessage.textContent = message;
      els.confirmOk.textContent = confirmText;
      let settled = false;

      const finish = (value) => {
        if (settled) return;
        settled = true;
        els.confirmOk.removeEventListener('click', onConfirm);
        els.confirmCancel.removeEventListener('click', onCancel);
        els.confirmDialog.removeEventListener('cancel', onCancel);
        els.confirmDialog.removeEventListener('close', onClose);
        if (els.confirmDialog.open) els.confirmDialog.close();
        resolve(value);
      };

      const onConfirm = () => finish(true);
      const onCancel = (event) => {
        if (event) event.preventDefault();
        finish(false);
      };
      const onClose = () => finish(false);

      els.confirmOk.addEventListener('click', onConfirm);
      els.confirmCancel.addEventListener('click', onCancel);
      els.confirmDialog.addEventListener('cancel', onCancel);
      els.confirmDialog.addEventListener('close', onClose);

      els.confirmDialog.showModal();
      els.confirmCancel.focus();
    });
  }

  async function deleteCurrentNote() {
    const note = currentNote();
    if (!note) return;
    const title = note.title.trim() || 'Catatan tanpa judul';
    const ok = await askConfirm({
      title: 'Hapus catatan ini?',
      message: `“${title}” akan dihapus permanen dari perangkat ini dan tidak bisa dikembalikan.`,
      confirmText: 'Hapus catatan',
    });
    if (!ok) return;

    const snapshot = state.notes;
    state.currentId = null;
    state.dirty = false;
    state.notes = state.notes.filter((n) => n.id !== note.id);
    if (!persist()) {
      state.notes = snapshot;
      state.currentId = note.id;
      toast('Catatan gagal dihapus. Coba lagi.', 'error');
      return;
    }
    state.needsPersist = false;
    animateCards = true;
    toast('Catatan dihapus.', 'success', 2000);
    location.hash = '#/';
  }

  async function deleteSelectedNotes() {
    const ids = new Set(state.selected);
    if (!ids.size) return;
    const count = ids.size;
    const ok = await askConfirm({
      title: `Hapus ${count} catatan?`,
      message: `${count} catatan terpilih akan dihapus permanen dari perangkat ini.`,
      confirmText: `Hapus ${count} catatan`,
    });
    if (!ok) return;

    const snapshot = state.notes;
    state.notes = state.notes.filter((note) => !ids.has(note.id));
    if (!persist()) {
      state.notes = snapshot;
      toast('Catatan gagal dihapus. Coba lagi.', 'error');
      return;
    }
    state.needsPersist = false;
    resetSelectMode();
    animateCards = true;
    renderHome();
    toast(`${count} catatan dihapus.`, 'success', 2000);
  }

  /* ==========================================================
     Events
     ========================================================== */

  function bindEvents() {
    /* Home */
    els.btnNew.addEventListener('click', createNote);
    els.btnEmptyNew.addEventListener('click', createNote);

    els.btnSelect.addEventListener('click', () => setSelectMode(!state.selectMode));
    els.btnCancelSelect.addEventListener('click', () => setSelectMode(false));

    els.searchInput.addEventListener('input', () => {
      state.query = els.searchInput.value;
      if (state.selectMode) state.selected.clear();
      renderHome();
    });

    els.notesGrid.addEventListener('click', (event) => {
      const card = event.target.closest('.note-card');
      if (!card) return;
      if (state.selectMode) {
        toggleSelect(card.dataset.id);
      } else {
        location.hash = `#/note/${encodeURIComponent(card.dataset.id)}`;
      }
    });

    els.notesGrid.addEventListener('keydown', (event) => {
      if (event.key !== 'Enter' && event.key !== ' ') return;
      const card = event.target.closest('.note-card');
      if (!card) return;
      event.preventDefault();
      card.click();
    });

    els.btnSelectAll.addEventListener('click', () => {
      const visible = filteredNotes();
      const allSelected = visible.length > 0 && visible.every((note) => state.selected.has(note.id));
      if (allSelected) state.selected.clear();
      else visible.forEach((note) => state.selected.add(note.id));
      updateSelectionUI();
    });

    els.btnEditSelected.addEventListener('click', () => {
      if (state.selected.size !== 1) return;
      const [id] = state.selected;
      resetSelectMode();
      location.hash = `#/note/${encodeURIComponent(id)}`;
    });

    els.btnDeleteSelected.addEventListener('click', deleteSelectedNotes);

    /* Editor header */
    els.btnBack.addEventListener('click', () => {
      saveCurrent(true);
      if (location.hash && location.hash !== '#/') location.hash = '#/';
      else route();
    });

    els.btnExport.addEventListener('click', exportTxt);
    els.btnDeleteNote.addEventListener('click', deleteCurrentNote);

    els.titleInput.addEventListener('input', () => {
      markDirty();
      document.title = `${els.titleInput.value.trim() || 'Catatan tanpa judul'} — MagicNote`;
    });

    els.titleInput.addEventListener('keydown', (event) => {
      if (event.key === 'Enter') {
        event.preventDefault();
        els.editor.focus();
        placeCaretAtEnd();
      }
    });

    /* Editor content */
    els.editor.addEventListener('input', () => {
      updateEmptyState();
      markDirty();
    });

    els.editor.addEventListener('contextmenu', (event) => {
      const link = event.target.closest('a');
      if (!link || !window.AndroidBridge || typeof window.AndroidBridge.openLink !== 'function') return;
      event.preventDefault();
      window.AndroidBridge.openLink(link.href);
    });

    els.editor.addEventListener('focus', () => {
      document.execCommand('styleWithCSS', false, true);
    });

    els.editor.addEventListener('paste', (event) => {
      const clipboard = event.clipboardData;
      if (!clipboard) return;
      const imageItem = Array.from(clipboard.items).find((item) => item.type.startsWith('image/'));
      if (imageItem) {
        event.preventDefault();
        const file = imageItem.getAsFile();
        if (file) insertImageFile(file);
        return;
      }
      const text = clipboard.getData('text/plain');
      if (text) {
        event.preventDefault();
        insertPlainText(text);
      }
    });

    els.editor.addEventListener('dragover', (event) => {
      if (Array.from(event.dataTransfer.types).includes('Files')) event.preventDefault();
    });

    els.editor.addEventListener('drop', (event) => {
      const files = Array.from(event.dataTransfer.files || []);
      if (!files.length) return;
      event.preventDefault();
      const file = files.find((f) => f.type.startsWith('image/'));
      if (file) insertImageFile(file);
      else toast('Hanya file gambar yang bisa disisipkan.', 'error');
    });

    els.editor.addEventListener('click', (event) => {
      const anchor = event.target.closest('a[href]');
      if (anchor && (event.ctrlKey || event.metaKey)) {
        event.preventDefault();
        window.open(anchor.href, '_blank', 'noopener');
      }
    });

    /* Toolbar */
    els.toolbar.addEventListener('mousedown', (event) => {
      if (event.target.closest('button')) event.preventDefault();
    });

    els.toolbar.addEventListener('click', (event) => {
      const commandButton = event.target.closest('[data-cmd]');
      if (!commandButton) return;
      ensureEditorFocus();
      document.execCommand('styleWithCSS', false, true);
      document.execCommand(commandButton.dataset.cmd, false, null);
      markDirty();
      updateFormatState();
    });

    els.btnFont.addEventListener('click', () => {
      const content = buildFontPopover();
      if (content) openPopover(els.btnFont, content, { width: 230 });
    });

    els.btnColor.addEventListener('click', () => {
      captureSelection();
      openPopover(els.btnColor, buildColorPopover(), { width: 228 });
    });

    els.btnBg.addEventListener('click', () => {
      const content = buildBackgroundPopover();
      if (content) openPopover(els.btnBg, content, { width: 286 });
    });

    els.btnLink.addEventListener('click', openLinkDialog);

    els.btnImage.addEventListener('click', () => {
      captureSelection();
      els.imageInput.value = '';
      els.imageInput.click();
    });

    els.imageInput.addEventListener('change', () => {
      const file = els.imageInput.files && els.imageInput.files[0];
      if (file) insertImageFile(file);
    });

    els.btnDate.addEventListener('click', () => {
      captureSelection();
      restoreSavedRange();
      document.execCommand('insertText', false, longDateFmt.format(new Date()));
      markDirty();
    });

    /* Link dialog */
    els.linkForm.addEventListener('submit', (event) => {
      event.preventDefault();
      const text = els.linkText.value.trim();
      const url = normalizeUrl(els.linkUrl.value);
      if (!url) {
        els.linkError.hidden = false;
        els.linkUrl.focus();
        return;
      }
      const range = savedRange;
      els.linkDialog.close();
      insertLink(text, url, range);
    });

    els.linkUrl.addEventListener('input', () => { els.linkError.hidden = true; });

    $$('[data-close]', els.linkDialog).forEach((button) => {
      button.addEventListener('click', () => els.linkDialog.close());
    });

    els.linkDialog.addEventListener('close', () => {
      els.linkError.hidden = true;
      savedRange = null;
    });

    els.linkDialog.addEventListener('click', (event) => {
      if (event.target !== els.linkDialog) return;
      const rect = els.linkDialog.getBoundingClientRect();
      const outside = event.clientX < rect.left || event.clientX > rect.right ||
        event.clientY < rect.top || event.clientY > rect.bottom;
      if (outside) els.linkDialog.close();
    });

    /* Global */
    document.addEventListener('selectionchange', () => {
      if (!els.editorView.hidden && document.activeElement === els.editor) updateFormatState();
    });

    document.addEventListener('pointerdown', (event) => {
      if (!activePopover) return;
      if (activePopover.contains(event.target)) return;
      if (popoverTrigger && popoverTrigger.contains(event.target)) return;
      closePopover();
    });

    document.addEventListener('keydown', (event) => {
      const modifier = event.metaKey || event.ctrlKey;
      if (modifier && event.key.toLowerCase() === 's') {
        event.preventDefault();
        if (!state.currentId) return;
        const ok = saveCurrent(true);
        toast(ok ? 'Catatan tersimpan.' : 'Gagal menyimpan catatan.', ok ? 'success' : 'error', 1600);
        return;
      }
      if (event.key === 'Escape' && activePopover) closePopover();
    });

    window.addEventListener('resize', closePopover);
    window.addEventListener('scroll', closePopover, true);
    window.addEventListener('hashchange', route);

    const flush = () => {
      if (state.currentId) saveCurrent(true);
    };
    window.addEventListener('beforeunload', flush);
    window.addEventListener('pagehide', flush);
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'hidden') flush();
    });
  }

  /* ==========================================================
     Init
     ========================================================== */

  function init() {
    const available = testStorage();
    state.notes = loadNotes();

    document.execCommand('defaultParagraphSeparator', false, 'div');
    document.execCommand('styleWithCSS', false, true);

    bindEvents();

    if (!available) {
      toast('Penyimpanan browser tidak tersedia. Catatan hanya bertahan selama halaman terbuka.', 'error', 7000);
    }

    setInterval(() => {
      if (state.currentId && state.dirty) saveCurrent();
    }, 4000);

    route();
  }

  init();
})();
