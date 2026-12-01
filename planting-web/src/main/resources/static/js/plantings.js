// Planting search page.

const form = document.getElementById("search");
const results = document.getElementById("results");
const empty = document.getElementById("empty");
const messages = document.getElementById("messages");
const resultTitle = document.getElementById("resultTitle");

function rowHtml(p) {
    return '<tr class="clickable" data-code="' + esc(p.plantCode) + '">'
        + "<td><strong>" + esc(p.plantCode) + "</strong></td>"
        + "<td>" + esc(p.householdLabel) + '<span class="sub">' + esc(p.householdCode) + "</span></td>"
        + "<td>" + esc(p.plotCode) + "</td>"
        + "<td>" + esc(p.cropName) + '<span class="sub">' + esc(p.cropCode) + " · " + esc(p.variety) + "</span></td>"
        + "<td>" + esc(p.plantDate) + "</td>"
        + "<td>" + esc(p.methodLabel) + "</td>"
        + '<td class="num">' + fmtArea(p.plantArea) + "</td>"
        + "<td>" + statusBadge(p.closeDate) + "</td>"
        + "</tr>";
}

async function search() {
    clearMessages(messages);
    const data = Object.fromEntries(new FormData(form));
    try {
        const rows = await api("/api/plantings" + query(data));
        results.innerHTML = rows.map(rowHtml).join("");
        resultTitle.textContent = rows.length === 1 ? "1 batch" : rows.length + " batches";
        if (rows.length === 0) {
            const ongoingNote = data.status === "ONGOING"
                ? " Closed batches are hidden by the Ongoing filter; they still exist."
                : "";
            empty.textContent = "No planting batches match these filters." + ongoingNote;
            empty.classList.remove("hidden");
        } else {
            empty.classList.add("hidden");
        }
    } catch (e) {
        results.innerHTML = "";
        empty.classList.add("hidden");
        showError(messages, e);
    }
}

results.addEventListener("click", (event) => {
    const row = event.target.closest("tr[data-code]");
    if (row) {
        location.href = "detail.html?code=" + encodeURIComponent(row.dataset.code);
    }
});

form.addEventListener("submit", (event) => {
    event.preventDefault();
    search();
});

form.addEventListener("reset", () => setTimeout(search, 0));

(async function init() {
    try {
        const [methods, crops] = await Promise.all([loadLookup("methods"), loadLookup("crops")]);
        fillSelect(document.getElementById("method"), methods, (m) => m.code, (m) => m.label, "All methods");
        document.getElementById("cropList").innerHTML = crops
            .map((c) => '<option value="' + esc(c.code) + '">' + esc(c.name + " · " + c.variety) + "</option>")
            .join("");
    } catch (e) {
        showError(messages, e);
    }
    search();
})();
