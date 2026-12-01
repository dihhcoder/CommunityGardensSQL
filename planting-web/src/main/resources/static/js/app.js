// Shared helpers for the planting pages: API calls, formatting and messages.

/** Error thrown for any non-2xx API response; carries the server's JSON error body. */
class ApiError extends Error {
    constructor(status, body) {
        super(body && body.error ? body.error : "Request failed (" + status + ").");
        this.status = status;
        this.kind = body && body.kind ? body.kind : "unknown";
        this.details = body && Array.isArray(body.details) ? body.details : [];
        this.confirm = body && body.confirm ? body.confirm : null;
    }
}

async function api(path, options = {}) {
    const init = { method: options.method || "GET", headers: {} };
    if (options.body !== undefined) {
        init.headers["Content-Type"] = "application/json";
        init.body = JSON.stringify(options.body);
    }
    let response;
    try {
        response = await fetch(path, init);
    } catch (e) {
        throw new ApiError(0, { error: "Cannot reach the server. Check that the app is running.", kind: "network" });
    }
    if (response.status === 204) {
        return null;
    }
    const text = await response.text();
    const body = text ? JSON.parse(text) : null;
    if (!response.ok) {
        throw new ApiError(response.status, body);
    }
    return body;
}

/** Builds a query string, leaving out blank values. */
function query(params) {
    const q = new URLSearchParams();
    for (const [key, value] of Object.entries(params)) {
        if (value !== null && value !== undefined && String(value).trim() !== "") {
            q.set(key, String(value).trim());
        }
    }
    const s = q.toString();
    return s ? "?" + s : "";
}

// ---------- Formatting: missing values stay visibly blank, never zero ----------

function esc(value) {
    return String(value)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;");
}

function blank(label = "None") {
    return '<span class="blank">' + esc(label) + "</span>";
}

function fmtDate(value, emptyLabel = "None") {
    return value ? esc(value) : blank(emptyLabel);
}

function fmtArea(value) {
    if (value === null || value === undefined) return blank("Unknown");
    return Number(value).toFixed(2) + " m²";
}

function fmtKg(value) {
    if (value === null || value === undefined) return blank("Unknown");
    return Number(value).toFixed(2) + " kg";
}

function statusBadge(closeDate) {
    return closeDate
        ? '<span class="badge">Closed ' + esc(closeDate) + "</span>"
        : '<span class="badge ongoing">Ongoing</span>';
}

function todayIso() {
    const d = new Date();
    const pad = (n) => String(n).padStart(2, "0");
    return d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate());
}

// ---------- Messages ----------

/** Shows an API error (or any error) in the given container. */
function showError(container, error, onReload) {
    const details = error.details && error.details.length
        ? "<ul>" + error.details.map((d) => "<li>" + esc(d) + "</li>").join("") + "</ul>"
        : "";
    const reload = error.kind === "stale" && onReload
        ? ' <button type="button" class="link" data-reload>Reload latest values</button>'
        : "";
    container.innerHTML = '<div class="notice error"><strong>' + esc(error.message) + "</strong>"
        + reload + details + "</div>";
    const button = container.querySelector("[data-reload]");
    if (button) button.addEventListener("click", onReload);
    container.scrollIntoView({ block: "nearest", behavior: "smooth" });
}

/** Shows a review question (like a console "Continue? [y/N]") and resolves true on Continue. */
function askReview(container, error) {
    const details = error.details.length
        ? "<ul>" + error.details.map((d) => "<li>" + esc(d) + "</li>").join("") + "</ul>"
        : "";
    container.innerHTML = '<div class="notice warn"><strong>' + esc(error.message) + "</strong>" + details
        + '<div class="actions"><button type="button" data-yes>Continue</button>'
        + '<button type="button" class="secondary" data-no>Cancel</button></div></div>';
    container.scrollIntoView({ block: "nearest", behavior: "smooth" });
    return new Promise((resolve) => {
        container.querySelector("[data-yes]").addEventListener("click", () => resolve(true));
        container.querySelector("[data-no]").addEventListener("click", () => {
            clearMessages(container);
            resolve(false);
        });
    });
}

/**
 * Runs a save; each "review" answer is shown to the user and, if they continue,
 * the save is sent again with that confirmation flag set. Returns null if cancelled.
 */
async function saveWithReview(container, send) {
    const flags = {};
    for (;;) {
        try {
            return await send(flags);
        } catch (e) {
            if (e.kind !== "review" || !e.confirm) throw e;
            if (!(await askReview(container, e))) return null;
            flags[e.confirm] = true;
        }
    }
}

function showNotice(container, kind, html) {
    container.innerHTML = '<div class="notice ' + kind + '">' + html + "</div>";
}

function clearMessages(container) {
    container.innerHTML = "";
}

// ---------- Lookups (cached per page load) ----------

const lookups = {};

async function loadLookup(name) {
    if (!lookups[name]) {
        lookups[name] = await api("/api/lookups/" + name);
    }
    return lookups[name];
}

/** Fills a <select> with lookup options; the first option can be an "All" or prompt entry. */
function fillSelect(select, items, valueOf, labelOf, firstLabel) {
    const first = firstLabel === undefined ? "" : '<option value="">' + esc(firstLabel) + "</option>";
    select.innerHTML = first + items
        .map((item) => '<option value="' + esc(valueOf(item)) + '">' + esc(labelOf(item)) + "</option>")
        .join("");
}

// ---------- Navigation ----------

function markActiveNav() {
    const page = location.pathname.split("/").pop() || "index.html";
    document.querySelectorAll(".nav a").forEach((a) => {
        if (a.getAttribute("href") === page) a.classList.add("active");
    });
}

document.addEventListener("DOMContentLoaded", markActiveNav);
