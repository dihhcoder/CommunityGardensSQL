// New household registration (Member 1): search first, then register.

const form = document.getElementById("form");
const check = document.getElementById("check");
const messages = document.getElementById("messages");
let zones = [];

check.addEventListener("submit", async (event) => {
    event.preventDefault();
    const result = document.getElementById("checkResult");
    const data = Object.fromEntries(new FormData(check));
    if (!data.q.trim()) {
        clearMessages(result);
        return;
    }
    try {
        const rows = await api("/api/households" + query(data));
        if (rows.length === 0) {
            showNotice(result, "info", "No matching households found.");
            return;
        }
        result.innerHTML = '<p class="subtitle">Possible existing registrations:</p><div class="table-wrap"><table>'
            + "<thead><tr><th>Number</th><th>Label</th><th>Contact</th><th>Address</th></tr></thead><tbody>"
            + rows.map((h) => "<tr>"
                + '<td><a href="household.html?code=' + encodeURIComponent(h.code) + '"><strong>'
                + esc(h.code) + "</strong></a></td>"
                + "<td>" + esc(h.label) + "</td><td>" + esc(h.contact) + "</td><td>" + esc(h.address) + "</td></tr>")
                .join("")
            + "</tbody></table></div>";
    } catch (e) {
        showError(result, e);
    }
});

// Picking an existing code fills in its current label.
document.getElementById("zoneCode").addEventListener("change", (event) => {
    const z = zones.find((x) => x.code === event.target.value.trim().toUpperCase());
    if (z) document.getElementById("zoneLabel").value = z.name;
});

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    clearMessages(messages);
    const value = (id) => document.getElementById(id).value;
    try {
        const saved = await saveWithReview(messages, (flags) => api("/api/households", {
            method: "POST",
            body: {
                code: value("code"),
                registered: value("registered") || null,
                label: value("label"),
                contact: value("contact"),
                mobile: value("mobile"),
                address: value("address"),
                zoneCode: value("zoneCode"),
                zoneLabel: value("zoneLabel"),
                confirmSimilar: !!flags.confirmSimilar,
                confirmNewZone: !!flags.confirmNewZone,
            },
        }));
        if (saved) location.href = "household.html?code=" + encodeURIComponent(saved.household.code);
    } catch (e) {
        showError(messages, e);
    }
});

(async function init() {
    document.getElementById("registered").max = todayIso();
    try {
        const [fields, zoneList] = await Promise.all([api("/api/households/search-fields"), api("/api/zones")]);
        fillSelect(document.getElementById("field"), fields, (f) => f.code, (f) => f.label);
        document.getElementById("field").value = "ANY";
        zones = zoneList;
        document.getElementById("zoneList").innerHTML = zones
            .map((z) => '<option value="' + esc(z.code) + '">' + esc(z.name) + "</option>").join("");
    } catch (e) {
        showError(messages, e);
    }
})();
