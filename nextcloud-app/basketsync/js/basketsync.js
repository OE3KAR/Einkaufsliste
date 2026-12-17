(function () {
    'use strict';

    const I18N = {
        en: {
            appTitle: 'Family Groceries',
            liveSync: 'Nextcloud Live',
            syncNow: 'Sync',
            settings: 'Settings',
            tabList: 'Shopping List',
            tabPantry: 'Reusable Items',
            addPlaceholder: 'Add grocery item (e.g., Oat Milk)…',
            addBtn: 'Add',
            allFilter: 'All',
            toBuy: 'To Buy',
            inCart: 'In Cart',
            reuseChecked: 'Reuse',
            clearChecked: 'Clear',
            emptyList: 'Your basket is empty. Add an item above or pick from Reusable Items.',
            pantryTitle: 'Reusable Items',
            pantrySearch: 'Search reusable groceries…',
            pantryEmpty: 'No reusable items match your search.',
            filePathLabel: 'Shared Nextcloud JSON path:',
            savePath: 'Save Path',
            language: 'Language:',
            byAuthor: 'by',
            usedTimes: 'Used {n}x',
            inList: '+1',
            deleteItem: 'Delete',
            categories: {
                PRODUCE: 'Produce',
                DAIRY: 'Dairy & Eggs',
                BAKERY: 'Bakery',
                MEAT: 'Meat & Seafood',
                PANTRY: 'Pantry',
                FROZEN: 'Frozen',
                BEVERAGES: 'Beverages',
                HOUSEHOLD: 'Household',
                PERSONAL: 'Personal Care',
                OTHER: 'Other',
            },
        },
        de: {
            appTitle: 'Familieneinkauf',
            liveSync: 'Nextcloud Live',
            syncNow: 'Sync',
            settings: 'Einstellungen',
            tabList: 'Einkaufsliste',
            tabPantry: 'Vorrat & Favoriten',
            addPlaceholder: 'Artikel hinzufügen (z. B. Hafermilch)…',
            addBtn: 'Hinzufügen',
            allFilter: 'Alle',
            toBuy: 'Zu kaufen',
            inCart: 'Im Wagen',
            reuseChecked: 'Wiederverwenden',
            clearChecked: 'Leeren',
            emptyList: 'Dein Korb ist leer. Füge oben einen Artikel hinzu oder wähle eine Vorlage.',
            pantryTitle: 'Vorrat & Favoriten',
            pantrySearch: 'Gespeicherte Artikel suchen…',
            pantryEmpty: 'Keine passenden Vorlagen gefunden.',
            filePathLabel: 'Geteilter Nextcloud-Dateipfad:',
            savePath: 'Pfad speichern',
            language: 'Sprache:',
            byAuthor: 'von',
            usedTimes: '{n}× genutzt',
            inList: '+1',
            deleteItem: 'Löschen',
            categories: {
                PRODUCE: 'Obst & Gemüse',
                DAIRY: 'Milch & Eier',
                BAKERY: 'Bäckerei',
                MEAT: 'Fleisch & Fisch',
                PANTRY: 'Vorratsschrank',
                FROZEN: 'Tiefkühl',
                BEVERAGES: 'Getränke',
                HOUSEHOLD: 'Haushalt',
                PERSONAL: 'Drogerie',
                OTHER: 'Sonstiges',
            },
        },
    };

    const CATEGORY_ORDER = [
        'PRODUCE', 'DAIRY', 'BAKERY', 'MEAT', 'PANTRY',
        'FROZEN', 'BEVERAGES', 'HOUSEHOLD', 'PERSONAL', 'OTHER',
    ];

    const CATEGORY_RULES = [
        ['PRODUCE', ['apple', 'banana', 'tomato', 'onion', 'garlic', 'potato', 'carrot', 'avocado', 'salad', 'apfel', 'banane', 'tomate', 'zwiebel', 'kartoffel', 'karotte', 'gurke', 'paprika', 'obst', 'gemüse']],
        ['DAIRY', ['milk', 'egg', 'butter', 'cheese', 'yogurt', 'cream', 'milch', 'hafermilch', 'eier', 'käse', 'joghurt', 'sahne', 'quark']],
        ['BAKERY', ['bread', 'sourdough', 'bagel', 'croissant', 'toast', 'brot', 'brötchen', 'semmel', 'brezel']],
        ['MEAT', ['chicken', 'beef', 'pork', 'salmon', 'fish', 'tuna', 'hähnchen', 'fleisch', 'lachs', 'fisch', 'wurst', 'schinken']],
        ['FROZEN', ['ice cream', 'frozen', 'pizza', 'tiefkühl', 'eis', 'pommes']],
        ['BEVERAGES', ['coffee', 'tea', 'juice', 'water', 'beer', 'wine', 'kaffee', 'tee', 'saft', 'wasser', 'bier', 'wein']],
        ['HOUSEHOLD', ['paper towel', 'toilet paper', 'detergent', 'soap', 'küchenrolle', 'toilettenpapier', 'klopapier', 'waschmittel', 'spülmittel']],
        ['PERSONAL', ['shampoo', 'toothpaste', 'deodorant', 'zahnpasta', 'duschgel', 'seife']],
        ['PANTRY', ['pasta', 'rice', 'flour', 'sugar', 'salt', 'oil', 'nudeln', 'reis', 'mehl', 'zucker', 'salz', 'olivenöl', 'müsli']],
    ];

    function guessCategory(name) {
        const lower = (name || '').trim().toLowerCase();
        const tokens = lower.split(/[^a-z0-9äöüß]+/).filter(Boolean);
        for (const [cat, keywords] of CATEGORY_RULES) {
            if (keywords.some((kw) => kw.length <= 3 ? tokens.includes(kw) : lower.includes(kw))) {
                return cat;
            }
        }
        return 'OTHER';
    }

    function escapeHtml(value) {
        return String(value ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatQty(qty, unit) {
        const n = Number(qty) || 1;
        const numStr = Number.isInteger(n) ? String(n) : n.toFixed(2).replace(/0+$/, '').replace(/\.$/, '');
        return unit ? `${numStr} ${unit}` : numStr;
    }

    function uuid() {
        if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
        return 'id_' + Date.now() + '_' + Math.random().toString(16).slice(2);
    }

    function normalizeCatalogId(name) {
        const slug = String(name || '').trim().toLowerCase().replace(/[^a-z0-9äöüß]+/g, '_').replace(/^_+|_+$/g, '');
        return slug ? `item_${slug}` : uuid();
    }

    document.addEventListener('DOMContentLoaded', () => {
        const root = document.getElementById('basketsync-app');
        if (!root) return;

        const userId = root.dataset.userId || '';
        const displayName = root.dataset.displayName || userId || 'Nextcloud';
        const initialLang = (root.dataset.lang || navigator.language || 'en').toLowerCase().startsWith('de') ? 'de' : 'en';

        const state = {
            lang: initialLang,
            filePath: root.dataset.filePath || '/ShoppingList/family-groceries.json',
            mobileTab: 'list',
            showSettings: false,
            categoryFilter: null,
            pantryQuery: '',
            quickName: '',
            quickQty: '1',
            quickUnit: initialLang === 'de' ? 'Stk.' : 'pcs',
            quickCat: 'OTHER',
            doc: { schemaVersion: 1, listName: '', items: [], catalog: [], collaborators: {}, lastModifiedAt: 0 },
            syncing: false,
        };

        function t() {
            return I18N[state.lang] || I18N.en;
        }

        function apiHeaders() {
            const headers = { 'Content-Type': 'application/json' };
            if (window.OC && OC.requestToken) {
                headers['requesttoken'] = OC.requestToken;
            }
            return headers;
        }

        async function fetchList() {
            try {
                const url = OC.generateUrl('/apps/basketsync/api/list');
                const res = await fetch(url, { headers: apiHeaders() });
                if (!res.ok) return;
                const data = await res.json();
                if (data.document) {
                    state.doc = data.document;
                    if (data.filePath) state.filePath = data.filePath;
                    render();
                }
            } catch (err) {
                console.error('BasketSync fetch failed', err);
            }
        }

        async function pushSync() {
            state.syncing = true;
            renderStatusOnly();
            try {
                const url = OC.generateUrl('/apps/basketsync/api/list/sync');
                const res = await fetch(url, {
                    method: 'POST',
                    headers: apiHeaders(),
                    body: JSON.stringify({ document: state.doc }),
                });
                if (res.ok) {
                    const data = await res.json();
                    if (data.document) state.doc = data.document;
                }
            } catch (err) {
                console.error('BasketSync sync failed', err);
            } finally {
                state.syncing = false;
                render();
            }
        }

        async function saveFilePath(newPath) {
            const url = OC.generateUrl('/apps/basketsync/api/config');
            const res = await fetch(url, {
                method: 'POST',
                headers: apiHeaders(),
                body: JSON.stringify({ filePath: newPath }),
            });
            if (res.ok) {
                const data = await res.json();
                state.filePath = data.filePath || newPath;
                state.showSettings = false;
                await fetchList();
            }
        }

        function mutate(fn) {
            const now = Date.now();
            fn(state.doc, now);
            state.doc.lastModifiedAt = now;
            render();
            pushSync();
        }

        function addOrIncrement(name, qty, unit, category) {
            const trimmed = name.trim();
            if (!trimmed) return;
            const normUnit = (unit || (state.lang === 'de' ? 'Stk.' : 'pcs')).trim();
            const cat = category || guessCategory(trimmed);
            const catId = normalizeCatalogId(trimmed);

            mutate((doc, now) => {
                doc.items = doc.items || [];
                doc.catalog = doc.catalog || [];

                const existing = doc.items.find(
                    (it) => !it.deleted && it.name.toLowerCase() === trimmed.toLowerCase() && it.unit.toLowerCase() === normUnit.toLowerCase()
                );
                if (existing) {
                    existing.quantity = existing.checked ? qty : Number(existing.quantity || 1) + qty;
                    existing.checked = false;
                    existing.category = cat;
                    existing.updatedAt = now;
                    existing.updatedBy = displayName;
                } else {
                    doc.items.unshift({
                        id: uuid(),
                        name: trimmed,
                        quantity: qty,
                        unit: normUnit,
                        category: cat,
                        checked: false,
                        note: '',
                        catalogId: catId,
                        updatedAt: now,
                        updatedBy: displayName,
                        deleted: false,
                    });
                }

                const existingCat = doc.catalog.find((c) => c.id === catId || c.name.toLowerCase() === trimmed.toLowerCase());
                if (existingCat) {
                    existingCat.defaultQuantity = qty;
                    existingCat.defaultUnit = normUnit;
                    existingCat.category = cat;
                    existingCat.useCount = Number(existingCat.useCount || 0) + 1;
                    existingCat.lastUsedAt = now;
                    existingCat.updatedAt = now;
                    existingCat.deleted = false;
                } else {
                    doc.catalog.push({
                        id: catId,
                        name: trimmed,
                        defaultQuantity: qty,
                        defaultUnit: normUnit,
                        category: cat,
                        defaultNote: '',
                        isFavorite: false,
                        useCount: 1,
                        lastUsedAt: now,
                        updatedAt: now,
                        deleted: false,
                    });
                }
            });
        }

        function reuseFromCatalog(stapleId) {
            mutate((doc, now) => {
                const staple = (doc.catalog || []).find((c) => c.id === stapleId);
                if (!staple) return;
                doc.items = doc.items || [];
                const existing = doc.items.find(
                    (it) => !it.deleted && (it.catalogId === staple.id || it.name.toLowerCase() === staple.name.toLowerCase())
                );
                if (existing) {
                    existing.quantity = existing.checked ? staple.defaultQuantity : Number(existing.quantity || 1) + Number(staple.defaultQuantity || 1);
                    existing.checked = false;
                    existing.updatedAt = now;
                    existing.updatedBy = displayName;
                } else {
                    doc.items.unshift({
                        id: uuid(),
                        name: staple.name,
                        quantity: staple.defaultQuantity || 1,
                        unit: staple.defaultUnit || 'pcs',
                        category: staple.category || 'OTHER',
                        checked: false,
                        note: staple.defaultNote || '',
                        catalogId: staple.id,
                        updatedAt: now,
                        updatedBy: displayName,
                        deleted: false,
                    });
                }
                staple.useCount = Number(staple.useCount || 0) + 1;
                staple.lastUsedAt = now;
                staple.updatedAt = now;
            });
        }

        function renderStatusOnly() {
            const pill = root.querySelector('.bs-pill-text');
            if (pill) {
                pill.textContent = state.syncing ? '…' : t().liveSync;
            }
        }

        function render() {
            const dict = t();
            const allItems = (state.doc.items || []).filter((i) => !i.deleted);
            const activeItems = allItems
                .filter((i) => !i.checked)
                .filter((i) => !state.categoryFilter || i.category === state.categoryFilter);
            const checkedItems = allItems
                .filter((i) => i.checked)
                .filter((i) => !state.categoryFilter || i.category === state.categoryFilter);

            const activeNames = new Set(allItems.filter((i) => !i.checked).map((i) => i.name.toLowerCase()));
            const catalog = (state.doc.catalog || [])
                .filter((c) => !c.deleted)
                .filter((c) => !state.pantryQuery.trim() || c.name.toLowerCase().includes(state.pantryQuery.trim().toLowerCase()))
                .sort((a, b) => (Number(b.isFavorite) - Number(a.isFavorite)) || (b.useCount - a.useCount) || a.name.localeCompare(b.name));

            const units = state.lang === 'de'
                ? ['Stk.', 'kg', 'g', 'L', 'ml', 'Packung', 'Flasche', 'Beutel', 'Bund', 'Dose', 'Laib']
                : ['pcs', 'kg', 'g', 'L', 'ml', 'pack', 'bottle', 'bag', 'bunch', 'can', 'loaf'];

            const listPaneClass = state.mobileTab === 'list' ? '' : 'bs-pane-hidden-mobile';
            const pantryPaneClass = state.mobileTab === 'pantry' ? '' : 'bs-pane-hidden-mobile';

            root.innerHTML = `
                <div class="bs-shell">
                    <div class="bs-topbar">
                        <div class="bs-title-group">
                            <h1 class="bs-title">${escapeHtml(state.doc.listName || dict.appTitle)}</h1>
                            <div class="bs-status-row">
                                <span class="bs-pill"><span class="bs-dot"></span><span class="bs-pill-text">${escapeHtml(dict.liveSync)}</span></span>
                            </div>
                        </div>
                        <div class="bs-actions">
                            <button type="button" class="bs-btn" data-action="toggle-lang">${state.lang === 'de' ? 'EN / DE' : 'DE / EN'}</button>
                            <button type="button" class="bs-btn" data-action="toggle-settings">${escapeHtml(dict.settings)}</button>
                            <button type="button" class="bs-btn bs-btn-primary" data-action="sync-now">${escapeHtml(dict.syncNow)}</button>
                        </div>
                    </div>

                    ${state.showSettings ? `
                        <form class="bs-settings-panel" id="bs-settings-form">
                            <label for="bs-path-input"><strong>${escapeHtml(dict.filePathLabel)}</strong></label>
                            <input id="bs-path-input" class="bs-input bs-input-grow" type="text" value="${escapeHtml(state.filePath)}" />
                            <button type="submit" class="bs-btn bs-btn-primary">${escapeHtml(dict.savePath)}</button>
                        </form>
                    ` : ''}

                    <div class="bs-mobile-tabs">
                        <button type="button" class="bs-btn ${state.mobileTab === 'list' ? 'bs-btn-primary' : ''}" data-action="tab" data-tab="list">${escapeHtml(dict.tabList)} (${activeItems.length})</button>
                        <button type="button" class="bs-btn ${state.mobileTab === 'pantry' ? 'bs-btn-primary' : ''}" data-action="tab" data-tab="pantry">${escapeHtml(dict.tabPantry)} (${catalog.length})</button>
                    </div>

                    <div class="bs-grid">
                        <section class="bs-card ${listPaneClass}">
                            <form class="bs-quick-add" id="bs-add-form">
                                <input id="bs-quick-name" class="bs-input bs-input-grow" type="text" placeholder="${escapeHtml(dict.addPlaceholder)}" value="${escapeHtml(state.quickName)}" />
                                <input id="bs-quick-qty" class="bs-input" style="width:72px" type="number" step="0.5" min="0.1" value="${escapeHtml(state.quickQty)}" />
                                <select id="bs-quick-unit" class="bs-select">
                                    ${units.map((u) => `<option value="${escapeHtml(u)}" ${u === state.quickUnit ? 'selected' : ''}>${escapeHtml(u)}</option>`).join('')}
                                </select>
                                <select id="bs-quick-cat" class="bs-select">
                                    ${CATEGORY_ORDER.map((c) => `<option value="${c}" ${c === state.quickCat ? 'selected' : ''}>${escapeHtml(dict.categories[c] || c)}</option>`).join('')}
                                </select>
                                <button type="submit" class="bs-btn bs-btn-primary">${escapeHtml(dict.addBtn)}</button>
                            </form>

                            <div class="bs-chips">
                                <button type="button" class="bs-chip ${!state.categoryFilter ? 'active' : ''}" data-action="filter-cat" data-cat="">${escapeHtml(dict.allFilter)} (${allItems.filter((i) => !i.checked).length})</button>
                                ${CATEGORY_ORDER.map((c) => {
                                    const count = allItems.filter((i) => !i.checked && i.category === c).length;
                                    if (!count && state.categoryFilter !== c) return '';
                                    return `<button type="button" class="bs-chip ${state.categoryFilter === c ? 'active' : ''}" data-action="filter-cat" data-cat="${c}">${escapeHtml(dict.categories[c])} (${count})</button>`;
                                }).join('')}
                            </div>

                            ${activeItems.length === 0 && checkedItems.length === 0
                                ? `<div class="bs-empty">${escapeHtml(dict.emptyList)}</div>`
                                : `
                                    ${activeItems.length > 0 ? `<div class="bs-section-header"><span>${escapeHtml(dict.toBuy)} (${activeItems.length})</span></div>` : ''}
                                    <div class="bs-list">
                                        ${activeItems.map((item) => renderItemRow(item, dict)).join('')}
                                    </div>
                                    ${checkedItems.length > 0 ? `
                                        <div class="bs-section-header">
                                            <span>${escapeHtml(dict.inCart)} (${checkedItems.length})</span>
                                            <div class="bs-actions">
                                                <button type="button" class="bs-btn bs-btn-sm" data-action="reuse-checked">${escapeHtml(dict.reuseChecked)}</button>
                                                <button type="button" class="bs-btn bs-btn-sm" data-action="clear-checked">${escapeHtml(dict.clearChecked)}</button>
                                            </div>
                                        </div>
                                        <div class="bs-list">
                                            ${checkedItems.map((item) => renderItemRow(item, dict)).join('')}
                                        </div>
                                    ` : ''}
                                `
                            }
                        </section>

                        <aside class="bs-card ${pantryPaneClass}">
                            <div class="bs-section-header" style="margin-top:0">
                                <span>${escapeHtml(dict.pantryTitle)}</span>
                            </div>
                            <input id="bs-pantry-search" class="bs-input" style="width:100%;margin-bottom:10px" type="search" placeholder="${escapeHtml(dict.pantrySearch)}" value="${escapeHtml(state.pantryQuery)}" />
                            <div class="bs-list">
                                ${catalog.length === 0
                                    ? `<div class="bs-empty">${escapeHtml(dict.pantryEmpty)}</div>`
                                    : catalog.map((staple) => {
                                        const onList = activeNames.has(staple.name.toLowerCase());
                                        const catLabel = dict.categories[staple.category] || staple.category;
                                        const used = dict.usedTimes.replace('{n}', String(staple.useCount || 0));
                                        return `
                                            <div class="bs-row">
                                                <button type="button" class="bs-btn bs-btn-sm" data-action="toggle-fav" data-id="${escapeHtml(staple.id)}">${staple.isFavorite ? '★' : '☆'}</button>
                                                <div class="bs-row-main">
                                                    <div class="bs-row-name">${escapeHtml(staple.name)}</div>
                                                    <div class="bs-row-meta">${escapeHtml(formatQty(staple.defaultQuantity, staple.defaultUnit))} • ${escapeHtml(catLabel)} • ${escapeHtml(used)}</div>
                                                </div>
                                                <button type="button" class="bs-btn bs-btn-sm ${onList ? '' : 'bs-btn-primary'}" data-action="reuse" data-id="${escapeHtml(staple.id)}">${escapeHtml(onList ? dict.inList : dict.addBtn)}</button>
                                            </div>
                                        `;
                                    }).join('')
                                }
                            </div>
                        </aside>
                    </div>
                </div>
            `;

            bindEvents();
        }

        function renderItemRow(item, dict) {
            const catLabel = dict.categories[item.category] || item.category;
            const author = item.updatedBy ? ` • ${dict.byAuthor} ${item.updatedBy}` : '';
            return `
                <div class="bs-row ${item.checked ? 'checked' : ''}">
                    <button type="button" class="bs-check" data-action="toggle-check" data-id="${escapeHtml(item.id)}" aria-label="${escapeHtml(item.name)}">${item.checked ? '✓' : ''}</button>
                    <div class="bs-row-main">
                        <div class="bs-row-name">${escapeHtml(item.name)}</div>
                        <div class="bs-row-meta">${escapeHtml(catLabel)}${escapeHtml(author)}</div>
                    </div>
                    <div class="bs-stepper">
                        <button type="button" class="bs-btn bs-btn-sm" data-action="qty-minus" data-id="${escapeHtml(item.id)}">−</button>
                        <span class="bs-qty-badge">${escapeHtml(formatQty(item.quantity, item.unit))}</span>
                        <button type="button" class="bs-btn bs-btn-sm" data-action="qty-plus" data-id="${escapeHtml(item.id)}">+</button>
                        <button type="button" class="bs-btn bs-btn-sm" data-action="delete-item" data-id="${escapeHtml(item.id)}" title="${escapeHtml(dict.deleteItem)}">✕</button>
                    </div>
                </div>
            `;
        }

        function bindEvents() {
            const addForm = document.getElementById('bs-add-form');
            const nameInput = document.getElementById('bs-quick-name');
            const qtyInput = document.getElementById('bs-quick-qty');
            const unitSelect = document.getElementById('bs-quick-unit');
            const catSelect = document.getElementById('bs-quick-cat');
            const pantrySearch = document.getElementById('bs-pantry-search');
            const settingsForm = document.getElementById('bs-settings-form');

            if (nameInput) {
                nameInput.addEventListener('input', () => {
                    state.quickName = nameInput.value;
                    const guessed = guessCategory(state.quickName);
                    state.quickCat = guessed;
                    if (catSelect) catSelect.value = guessed;
                });
            }
            if (qtyInput) qtyInput.addEventListener('input', () => { state.quickQty = qtyInput.value; });
            if (unitSelect) unitSelect.addEventListener('change', () => { state.quickUnit = unitSelect.value; });
            if (catSelect) catSelect.addEventListener('change', () => { state.quickCat = catSelect.value; });

            if (addForm) {
                addForm.addEventListener('submit', (e) => {
                    e.preventDefault();
                    const qty = Math.max(0.1, parseFloat(String(state.quickQty).replace(',', '.')) || 1);
                    const name = state.quickName;
                    if (!name.trim()) return;
                    state.quickName = '';
                    state.quickQty = '1';
                    addOrIncrement(name, qty, state.quickUnit, state.quickCat);
                });
            }

            if (pantrySearch) {
                pantrySearch.addEventListener('input', () => {
                    state.pantryQuery = pantrySearch.value;
                    render();
                    const refocused = document.getElementById('bs-pantry-search');
                    if (refocused) {
                        refocused.focus();
                        refocused.setSelectionRange(refocused.value.length, refocused.value.length);
                    }
                });
            }

            if (settingsForm) {
                settingsForm.addEventListener('submit', (e) => {
                    e.preventDefault();
                    const input = document.getElementById('bs-path-input');
                    if (input) saveFilePath(input.value);
                });
            }

            root.querySelectorAll('[data-action]').forEach((el) => {
                el.addEventListener('click', () => {
                    const action = el.dataset.action;
                    const id = el.dataset.id;

                    if (action === 'sync-now') fetchList();
                    if (action === 'toggle-settings') { state.showSettings = !state.showSettings; render(); }
                    if (action === 'toggle-lang') {
                        state.lang = state.lang === 'de' ? 'en' : 'de';
                        state.quickUnit = state.lang === 'de' ? 'Stk.' : 'pcs';
                        render();
                    }
                    if (action === 'tab') { state.mobileTab = el.dataset.tab || 'list'; render(); }
                    if (action === 'filter-cat') { state.categoryFilter = el.dataset.cat || null; render(); }
                    if (action === 'reuse' && id) reuseFromCatalog(id);
                    if (action === 'toggle-fav' && id) {
                        mutate((doc, now) => {
                            const c = (doc.catalog || []).find((x) => x.id === id);
                            if (c) { c.isFavorite = !c.isFavorite; c.updatedAt = now; }
                        });
                    }
                    if (action === 'toggle-check' && id) {
                        mutate((doc, now) => {
                            const item = (doc.items || []).find((x) => x.id === id);
                            if (item) { item.checked = !item.checked; item.updatedAt = now; item.updatedBy = displayName; }
                        });
                    }
                    if ((action === 'qty-plus' || action === 'qty-minus') && id) {
                        const delta = action === 'qty-plus' ? 1 : -1;
                        mutate((doc, now) => {
                            const item = (doc.items || []).find((x) => x.id === id);
                            if (item) {
                                item.quantity = Math.max(0.5, Number(item.quantity || 1) + delta);
                                item.updatedAt = now;
                                item.updatedBy = displayName;
                            }
                        });
                    }
                    if (action === 'delete-item' && id) {
                        mutate((doc, now) => {
                            const item = (doc.items || []).find((x) => x.id === id);
                            if (item) { item.deleted = true; item.updatedAt = now; item.updatedBy = displayName; }
                        });
                    }
                    if (action === 'clear-checked') {
                        mutate((doc, now) => {
                            (doc.items || []).forEach((item) => {
                                if (item.checked && !item.deleted) {
                                    item.deleted = true;
                                    item.updatedAt = now;
                                    item.updatedBy = displayName;
                                }
                            });
                        });
                    }
                    if (action === 'reuse-checked') {
                        mutate((doc, now) => {
                            (doc.items || []).forEach((item) => {
                                if (item.checked && !item.deleted) {
                                    item.checked = false;
                                    item.updatedAt = now;
                                    item.updatedBy = displayName;
                                }
                            });
                        });
                    }
                });
            });
        }

        render();
        fetchList();
        window.setInterval(() => {
            if (!state.syncing) fetchList();
        }, 4000);
    });
})();
