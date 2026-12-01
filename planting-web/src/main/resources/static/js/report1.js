// Report 1: Household Planting Participation (Member 1).

const form = document.getElementById("reportForm");
const messages = document.getElementById("messages");
const output = document.getElementById("output");

function facts(pairs) {
    return pairs.map(([label, value]) => "<dt>" + esc(label) + "</dt><dd>" + value + "</dd>").join("");
}

function render(report) {
    document.getElementById("reportTitle").textContent = report.title;
    const filters = Object.entries(report.filters).map(([k, v]) => esc(k) + ": " + esc(v)).join(" · ");
    document.getElementById("reportFacts").innerHTML = facts([
        ["Responsible member", esc(report.responsibleMember)],
        ["Period (inclusive)", esc(report.from) + " to " + esc(report.to)],
        ["Filters", filters],
        ["Minimum batch count", esc(report.minimumBatches)],
    ]);

    document.getElementById("rows").innerHTML = report.rows.map((r) => "<tr>"
        + "<td><strong>" + esc(r.householdCode) + "</strong></td>"
        + "<td>" + esc(r.householdLabel) + "</td>"
        + "<td>" + esc(r.contact) + "</td>"
        + '<td class="num">' + esc(r.batches) + "</td>"
        + '<td class="num">' + esc(r.distinctPlots) + "</td>"
        + "</tr>").join("");

    const noRows = document.getElementById("noRows");
    noRows.textContent = report.message || "";
    noRows.classList.toggle("hidden", report.rows.length > 0);
    const note = document.getElementById("note");
    note.textContent = report.note ? "Note: " + report.note : "";
    note.classList.toggle("hidden", !report.note);
    output.classList.remove("hidden");
}

async function run() {
    clearMessages(messages);
    const params = query(Object.fromEntries(new FormData(form)));
    // Keep the filters in the address bar so a report can be bookmarked or shared.
    history.replaceState(null, "", "report1.html" + params);
    try {
        render(await api("/api/reports/household-participation" + params));
    } catch (e) {
        output.classList.add("hidden");
        showError(messages, e);
    }
}

form.addEventListener("submit", (event) => {
    event.preventDefault();
    run();
});

/** Restores filters from the URL; returns true when a period was given. */
function restoreFromUrl() {
    const params = new URLSearchParams(location.search);
    for (const [key, value] of params) {
        const input = form.elements.namedItem(key);
        if (input) input.value = value;
    }
    return params.has("from") && params.has("to");
}

(async function init() {
    const year = new Date().getFullYear();
    document.getElementById("from").value = year + "-01-01";
    document.getElementById("to").value = todayIso();
    if (restoreFromUrl()) {
        run();
    }
})();
