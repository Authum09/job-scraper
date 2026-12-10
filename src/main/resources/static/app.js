"use strict";

const STATUS_LABELS = {
    NEU: "Neu",
    INTERESSANT: "Interessant",
    BEWORBEN: "Beworben",
    ABGESAGT: "Abgesagt",
    KEIN_INTERESSE: "Kein Interesse",
};

const messageEl = document.getElementById("message");
const offersBody = document.getElementById("offers");
const offerCount = document.getElementById("offer-count");
const statusFilter = document.getElementById("status-filter");
const showAll = document.getElementById("show-all");
const searchButton = document.getElementById("search-now");
const profilesBody = document.getElementById("profiles");

const form = document.getElementById("profile-form");
const formTitle = document.getElementById("form-title");
const formSubmit = document.getElementById("form-submit");
const formCancel = document.getElementById("form-cancel");
const fBeruf = document.getElementById("f-beruf");
const fOrt = document.getElementById("f-ort");
const fUmkreis = document.getElementById("f-umkreis");
const fArt = document.getElementById("f-art");
const fPflicht = document.getElementById("f-pflicht");
const fAusschluss = document.getElementById("f-ausschluss");

let editingProfileId = null;
let messageTimer = null;

/* ---------- Hilfsfunktionen ---------- */

// Erzeugt ein Element. Texte werden immer als Text gesetzt (nie als HTML),
// weil die Angebotsdaten von einem fremden Server stammen.
function el(tag, { text, className, attrs } = {}, children = []) {
    const node = document.createElement(tag);
    if (text !== undefined) node.textContent = text;
    if (className) node.className = className;
    if (attrs) {
        for (const [name, value] of Object.entries(attrs)) {
            node.setAttribute(name, value);
        }
    }
    for (const child of children) node.appendChild(child);
    return node;
}

function showMessage(text, isError = false) {
    clearTimeout(messageTimer);
    messageEl.textContent = text;
    messageEl.className = isError ? "message error" : "message";
    messageEl.hidden = false;
    if (!isError) {
        messageTimer = setTimeout(() => { messageEl.hidden = true; }, 4000);
    }
}

function hideMessage() {
    clearTimeout(messageTimer);
    messageEl.hidden = true;
}

// Spring Security legt das CSRF-Token in einem Cookie ab. Ändernde Anfragen müssen es
// als Header zurückschicken, das kann nur eine Seite desselben Ursprungs.
function csrfToken() {
    const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
    return match ? decodeURIComponent(match[1]) : "";
}

function requestHeaders() {
    return {
        "Content-Type": "application/json",
        "Accept": "application/json",
        // Verhindert bei abgelaufener Anmeldung das Passwort-Fenster des Browsers
        "X-Requested-With": "XMLHttpRequest",
        "X-XSRF-TOKEN": csrfToken(),
    };
}

// Ruft die API auf. Fehlerantworten der API ({status, error, fieldErrors})
// werden in eine lesbare Meldung umgewandelt.
async function api(path, options = {}) {
    const response = await fetch(path, {
        headers: requestHeaders(),
        ...options,
    });

    if (response.status === 401) {
        window.location.href = "/login";
        throw new Error("Bitte neu anmelden.");
    }

    if (!response.ok) {
        let text = `Fehler ${response.status}`;
        try {
            const body = await response.json();
            if (body.error) text = body.error;
            const fields = body.fieldErrors ? Object.entries(body.fieldErrors) : [];
            if (fields.length > 0) {
                text += ": " + fields.map(([field, msg]) => `${field} ${msg}`).join(", ");
            }
        } catch (ignored) {
            // Antwort ohne JSON, es bleibt bei der allgemeinen Meldung
        }
        throw new Error(text);
    }

    if (response.status === 204) return null;
    return response.json();
}

function formatDate(isoDate) {
    if (!isoDate) return "–";
    const date = new Date(`${isoDate}T00:00:00`);
    return date.toLocaleDateString("de-DE");
}

function splitList(value) {
    return value
        .split(",")
        .map((part) => part.trim())
        .filter((part) => part.length > 0);
}

function statusBadge(status) {
    return el("span", {
        text: STATUS_LABELS[status] || status,
        className: `badge badge-${String(status).toLowerCase()}`,
    });
}

/* ---------- Angebote ---------- */

async function loadOffers() {
    const params = new URLSearchParams();
    if (statusFilter.value) params.set("status", statusFilter.value);
    if (showAll.checked) params.set("all", "true");

    try {
        const offers = await api(`/api/offers?${params}`);
        // Neueste zuerst, Angebote ohne Datum ans Ende
        offers.sort((a, b) => (b.veroeffentlichtAm || "").localeCompare(a.veroeffentlichtAm || ""));
        renderOffers(offers);
    } catch (error) {
        showMessage(`Angebote konnten nicht geladen werden: ${error.message}`, true);
    }
}

function renderOffers(offers) {
    offersBody.replaceChildren();
    offerCount.textContent = offers.length === 1 ? "1 Angebot" : `${offers.length} Angebote`;

    if (offers.length === 0) {
        const cell = el("td", { text: "Keine Angebote gefunden.", className: "empty", attrs: { colspan: "7" } });
        offersBody.appendChild(el("tr", {}, [cell]));
        return;
    }

    for (const offer of offers) {
        offersBody.appendChild(offerRow(offer));
    }
}

function offerRow(offer) {
    const titleCell = el("td");
    if (offer.link) {
        titleCell.appendChild(el("a", {
            text: offer.titel,
            attrs: { href: offer.link, target: "_blank", rel: "noopener noreferrer" },
        }));
    } else {
        titleCell.textContent = offer.titel;
    }

    const select = el("select", { className: "status-select", attrs: { "aria-label": "Status ändern" } });
    for (const [value, label] of Object.entries(STATUS_LABELS)) {
        const option = el("option", { text: label, attrs: { value } });
        if (value === offer.status) option.selected = true;
        select.appendChild(option);
    }
    select.dataset.previous = offer.status;
    select.addEventListener("change", () => changeStatus(offer.id, select));

    const noteInput = el("input", {
        className: "note-input",
        attrs: { type: "text", maxlength: "500", placeholder: "Notiz …", "aria-label": "Notiz" },
    });
    noteInput.value = offer.notiz || "";
    noteInput.addEventListener("change", () => saveNote(offer.id, select, noteInput));

    // Nur inaktive Angebote dürfen gelöscht werden, die API lehnt aktive mit 409 ab
    const actionCell = el("td");
    if (!offer.aktiv) {
        titleCell.appendChild(el("div", { text: "Nicht mehr in der Suche", className: "hint" }));

        const deleteButton = el("button", { text: "Löschen", className: "danger", attrs: { type: "button" } });
        deleteButton.addEventListener("click", () => deleteOffer(offer));
        actionCell.appendChild(deleteButton);
    }

    return el("tr", {}, [
        titleCell,
        el("td", { text: offer.firma || "–" }),
        el("td", { text: offer.ort || "–" }),
        el("td", { text: formatDate(offer.veroeffentlichtAm) }),
        el("td", {}, [select]),
        el("td", {}, [noteInput]),
        actionCell,
    ]);
}

async function deleteOffer(offer) {
    const confirmed = confirm(`Angebot „${offer.titel}“ von ${offer.firma || "unbekannt"} wirklich löschen?`);
    if (!confirmed) return;

    try {
        await api(`/api/offers/${encodeURIComponent(offer.id)}`, { method: "DELETE" });
        showMessage("Angebot gelöscht.");
        loadOffers();
    } catch (error) {
        showMessage(`Löschen fehlgeschlagen: ${error.message}`, true);
        loadOffers();
    }
}

function updateOffer(id, changes) {
    return api(`/api/offers/${encodeURIComponent(id)}`, {
        method: "PATCH",
        body: JSON.stringify(changes),
    });
}

async function changeStatus(id, select) {
    const newStatus = select.value;
    const changes = { status: newStatus };

    // Das Angebot verschwindet danach aus der Liste, deshalb wird der Grund gleich erfragt
    if (newStatus === "KEIN_INTERESSE") {
        const reason = prompt("Warum kein Interesse? (optional)");
        if (reason === null) {
            select.value = select.dataset.previous;
            return;
        }
        if (reason.trim()) changes.notiz = reason.trim().slice(0, 500);
    }

    try {
        await updateOffer(id, changes);
        select.dataset.previous = newStatus;
        showMessage(`Status auf „${STATUS_LABELS[newStatus]}“ gesetzt.`);
        // Welche Angebote sichtbar sind, entscheidet die API
        loadOffers();
    } catch (error) {
        select.value = select.dataset.previous;
        showMessage(`Status konnte nicht geändert werden: ${error.message}`, true);
    }
}

async function saveNote(id, select, noteInput) {
    try {
        // Die API verlangt immer einen Status, hier bleibt es beim bisherigen
        await updateOffer(id, { status: select.dataset.previous, notiz: noteInput.value.trim() });
        showMessage("Notiz gespeichert.");
    } catch (error) {
        showMessage(`Notiz konnte nicht gespeichert werden: ${error.message}`, true);
    }
}

/* ---------- Suchprofile ---------- */

async function loadProfiles() {
    try {
        const profiles = await api("/api/profiles");
        renderProfiles(profiles);
    } catch (error) {
        showMessage(`Suchprofile konnten nicht geladen werden: ${error.message}`, true);
    }
}

function renderProfiles(profiles) {
    profilesBody.replaceChildren();

    if (profiles.length === 0) {
        const cell = el("td", { text: "Noch keine Suchprofile.", className: "empty", attrs: { colspan: "6" } });
        profilesBody.appendChild(el("tr", {}, [cell]));
        return;
    }

    for (const profile of profiles) {
        const editButton = el("button", { text: "Bearbeiten", attrs: { type: "button" } });
        editButton.addEventListener("click", () => startEditing(profile));

        const deleteButton = el("button", { text: "Löschen", className: "danger", attrs: { type: "button" } });
        deleteButton.addEventListener("click", () => deleteProfile(profile));

        profilesBody.appendChild(el("tr", {}, [
            el("td", { text: profile.berufsbezeichnung }),
            el("td", { text: profile.ort }),
            el("td", { text: `${profile.umkreis} km` }),
            el("td", { text: profile.pflicht.join(", ") || "–" }),
            el("td", { text: profile.ausschluss.join(", ") || "–" }),
            el("td", { className: "actions" }, [editButton, deleteButton]),
        ]));
    }
}

function startEditing(profile) {
    editingProfileId = profile.id;
    fBeruf.value = profile.berufsbezeichnung;
    fOrt.value = profile.ort;
    fUmkreis.value = profile.umkreis;
    fArt.value = String(profile.angebotsart);
    fPflicht.value = profile.pflicht.join(", ");
    fAusschluss.value = profile.ausschluss.join(", ");

    formTitle.textContent = "Suchprofil bearbeiten";
    formSubmit.textContent = "Speichern";
    formCancel.hidden = false;
    form.scrollIntoView({ behavior: "smooth", block: "nearest" });
    fBeruf.focus();
}

function resetForm() {
    editingProfileId = null;
    form.reset();
    fUmkreis.value = 25;
    formTitle.textContent = "Neues Suchprofil";
    formSubmit.textContent = "Anlegen";
    formCancel.hidden = true;
}

async function deleteProfile(profile) {
    const confirmed = confirm(`Suchprofil „${profile.berufsbezeichnung}“ in ${profile.ort} wirklich löschen?`);
    if (!confirmed) return;

    try {
        await api(`/api/profiles/${profile.id}`, { method: "DELETE" });
        if (editingProfileId === profile.id) resetForm();
        showMessage("Suchprofil gelöscht.");
        loadProfiles();
    } catch (error) {
        showMessage(`Löschen fehlgeschlagen: ${error.message}`, true);
    }
}

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    const payload = {
        berufsbezeichnung: fBeruf.value.trim(),
        ort: fOrt.value.trim(),
        umkreis: Number(fUmkreis.value),
        angebotsart: Number(fArt.value),
        pflicht: splitList(fPflicht.value),
        ausschluss: splitList(fAusschluss.value),
    };

    const isEdit = editingProfileId !== null;
    const path = isEdit ? `/api/profiles/${editingProfileId}` : "/api/profiles";

    try {
        await api(path, {
            method: isEdit ? "PUT" : "POST",
            body: JSON.stringify(payload),
        });
        showMessage(isEdit ? "Suchprofil gespeichert." : "Suchprofil angelegt.");
        resetForm();
        loadProfiles();
    } catch (error) {
        showMessage(`Speichern fehlgeschlagen: ${error.message}`, true);
    }
});

formCancel.addEventListener("click", resetForm);

/* ---------- Manuelle Suche ---------- */

async function runSearch() {
    // Während der Suche gesperrt, damit die Arbeitsagentur nicht mehrfach abgefragt wird
    searchButton.disabled = true;
    searchButton.textContent = "Suche läuft …";
    hideMessage();

    try {
        const result = await api("/api/scraping/run", { method: "POST" });
        await loadOffers();
        if (result.success) {
            showMessage("Suche abgeschlossen.");
        } else {
            showMessage("Mindestens eine Suche ist fehlgeschlagen. Details stehen im Log der Anwendung.", true);
        }
    } catch (error) {
        showMessage(`Suche konnte nicht gestartet werden: ${error.message}`, true);
    } finally {
        searchButton.disabled = false;
        searchButton.textContent = "Jetzt suchen";
    }
}

/* ---------- Reiter und Start ---------- */

const tabs = {
    offers: { button: document.getElementById("tab-offers"), panel: document.getElementById("panel-offers"), load: loadOffers },
    profiles: { button: document.getElementById("tab-profiles"), panel: document.getElementById("panel-profiles"), load: loadProfiles },
};

function showTab(name) {
    for (const [key, tab] of Object.entries(tabs)) {
        const active = key === name;
        tab.panel.hidden = !active;
        tab.button.classList.toggle("active", active);
        tab.button.setAttribute("aria-selected", String(active));
    }
    hideMessage();
    tabs[name].load();
}

for (const [name, tab] of Object.entries(tabs)) {
    tab.button.addEventListener("click", () => showTab(name));
}

statusFilter.addEventListener("change", loadOffers);
showAll.addEventListener("change", loadOffers);
document.getElementById("refresh-offers").addEventListener("click", loadOffers);
searchButton.addEventListener("click", runSearch);

document.getElementById("logout").addEventListener("click", async () => {
    try {
        const response = await fetch("/logout", { method: "POST", headers: requestHeaders() });
        if (!response.ok) throw new Error(`Fehler ${response.status}`);
        window.location.href = "/login?logout";
    } catch (error) {
        showMessage(`Abmelden fehlgeschlagen: ${error.message}`, true);
    }
});

showTab("offers");
