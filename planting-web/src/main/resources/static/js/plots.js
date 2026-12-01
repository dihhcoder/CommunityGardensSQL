// Plot search (Member 2).

const form = document.getElementById("search");
const results = document.getElementById("results");
const empty = document.getElementById("empty");
const messages = document.getElementById("messages");

async function search() {
    clearMessages(messages);
    try {
        const rows = await api("/api/plots" + query(Object.fromEntries(new FormData(form))));
        results.innerHTML = rows.map((p) => '<tr class="clickable" data-code="' + esc(p.plotCode) + '">'
            + "<td><strong>" + esc(p.plotCode) + "</strong></td>"
            + "<td>" + esc(p.location) + "</td>"
            + "<td>" + esc(p.plotType) + "</td>"
            + '<td class="num">' + fmtArea(p.area) + "</td>"
            + "</tr>").join("");
        document.getElementById("resultTitle").textContent = rows.length === 1 ? "1 plot" : rows.length + " plots";
        empty.textContent = "No plots matched the selected filters.";
        empty.classList.toggle("hidden", rows.length > 0);
    } catch (e) {
        results.innerHTML = "";
        showError(messages, e);
    }
}

results.addEventListener("click", (event) => {
    const row = event.target.closest("tr[data-code]");
    if (row) location.href = "plot.html?code=" + encodeURIComponent(row.dataset.code);
});

form.addEventListener("submit", (event) => {
    event.preventDefault();
    search();
});
form.addEventListener("reset", () => setTimeout(search, 0));

(async function init() {
    try {
        const types = await loadLookup("plot-types");
        fillSelect(document.getElementById("type"), types, (t) => t.label, (t) => t.label, "All");
    } catch (e) {
        showError(messages, e);
    }
    search();
})();
