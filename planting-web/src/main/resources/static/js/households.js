// Household search and neighborhood labels (Member 1).

const form = document.getElementById("search");
const results = document.getElementById("results");
const empty = document.getElementById("empty");
const messages = document.getElementById("messages");
const zoneForm = document.getElementById("zoneForm");
const zoneMessages = document.getElementById("zoneMessages");
let zones = [];
let editingZone = null;

function rowHtml(h) {
    return '<tr class="clickable" data-code="' + esc(h.code) + '">'
        + "<td><strong>" + esc(h.code) + "</strong></td>"
        + "<td>" + esc(h.label) + "</td>"
        + "<td>" + esc(h.contact) + "</td>"
        + "<td>" + (h.mobile ? esc(h.mobile) : blank("Not available")) + "</td>"
        + "<td>" + esc(h.address) + "</td>"
        + "<td>" + esc(h.zone) + " · " + esc(h.zoneName) + "</td>"
        + "</tr>";
}

async function search() {
    clearMessages(messages);
    try {
        const rows = await api("/api/households" + query(Object.fromEntries(new FormData(form))));
        results.innerHTML = rows.map(rowHtml).join("");
        document.getElementById("resultTitle").textContent =
            rows.length === 1 ? "1 household" : rows.length + " households";
        empty.textContent = "No matching households were found.";
        empty.classList.toggle("hidden", rows.length > 0);
    } catch (e) {
        results.innerHTML = "";
        showError(messages, e);
    }
}

async function loadZones() {
    zones = await api("/api/zones");
    document.getElementById("zones").innerHTML = zones.map((z) => "<tr>"
        + "<td><strong>" + esc(z.code) + "</strong></td>"
        + "<td>" + esc(z.name) + "</td>"
        + '<td class="num">' + esc(z.households) + "</td>"
        + '<td class="num"><button type="button" class="link" data-zone="' + esc(z.code) + '">Correct label</button></td>'
        + "</tr>").join("");
}

document.getElementById("zones").addEventListener("click", (event) => {
    const button = event.target.closest("[data-zone]");
    if (!button) return;
    editingZone = zones.find((z) => z.code === button.dataset.zone);
    document.getElementById("zoneTitle").textContent = "Correct label for " + editingZone.code;
    document.getElementById("zoneName").value = editingZone.name;
    clearMessages(zoneMessages);
    zoneForm.classList.remove("hidden");
});

document.getElementById("cancelZone").addEventListener("click", () => zoneForm.classList.add("hidden"));

zoneForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const name = document.getElementById("zoneName").value;
    try {
        const saved = await saveWithReview(zoneMessages, (flags) => api("/api/zones/" + encodeURIComponent(editingZone.code), {
            method: "PUT",
            body: { name, revNo: editingZone.revNo, confirmAll: !!flags.confirmAll },
        }));
        if (saved === null) return;
        zoneForm.classList.add("hidden");
        await loadZones();
        showNotice(zoneMessages, "ok", "Label corrected; all households now show the same label.");
        search();
    } catch (e) {
        showError(zoneMessages, e, async () => {
            await loadZones();
            clearMessages(zoneMessages);
            zoneForm.classList.add("hidden");
        });
    }
});

results.addEventListener("click", (event) => {
    const row = event.target.closest("tr[data-code]");
    if (row) location.href = "household.html?code=" + encodeURIComponent(row.dataset.code);
});

form.addEventListener("submit", (event) => {
    event.preventDefault();
    search();
});
form.addEventListener("reset", () => setTimeout(() => {
    document.getElementById("field").value = "ANY";
    search();
}, 0));

(async function init() {
    try {
        const fields = await api("/api/households/search-fields");
        fillSelect(document.getElementById("field"), fields, (f) => f.code, (f) => f.label);
        document.getElementById("field").value = "ANY";
        await loadZones();
    } catch (e) {
        showError(messages, e);
    }
    search();
})();
